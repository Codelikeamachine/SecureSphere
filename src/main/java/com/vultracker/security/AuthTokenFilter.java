package com.vultracker.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vultracker.dto.ApiErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

import static com.vultracker.util.Constants.*;

public class AuthTokenFilter extends OncePerRequestFilter {
    @Autowired
    private JwtUtils jwtUtils;

    @Autowired
    private UserDetailsServiceImpl userDetailsService;

    @Autowired
    private ObjectMapper objectMapper;

    private static final Logger logger = LoggerFactory.getLogger(AuthTokenFilter.class);

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String jwt = parseJwt(request);
            if (jwt != null && jwtUtils.validateJwtToken(jwt)) {
                try {
                    String username = jwtUtils.getUserNameFromJwtToken(jwt);
                    Object principal = userDetailsService.loadUserByUsername(username);
                    if (!(principal instanceof UserDetailsImpl userDetails)) {
                        throw new IllegalStateException("Unsupported authenticated principal type");
                    }

                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    userDetails,
                                    null,
                                    userDetails.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    SecurityContextHolder.getContext().setAuthentication(authentication);

                    if (userDetails.isPasswordSetupRequired() && !isPasswordSetupAllowedPath(request)) {
                        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                        response.setCharacterEncoding("UTF-8");
                        ApiErrorResponse body = ApiErrorResponse.builder()
                                .message(PASSWORD_SETUP_REQUIRED)
                                .errorCode("PASSWORD_SETUP_REQUIRED")
                                .status(HttpServletResponse.SC_FORBIDDEN)
                                .path(request.getRequestURI())
                                .build();
                        objectMapper.writeValue(response.getWriter(), body);
                        return;
                    }
                } catch (Exception e) {
                    logger.error("Cannot set user authentication: {}", e.getMessage());
                    SecurityContextHolder.clearContext();
                    throw e;
                }
            }
        } catch (Exception e) {
            logger.error("Error in authentication filter: {}", e.getMessage());
            SecurityContextHolder.clearContext();
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            ApiErrorResponse body = ApiErrorResponse.builder()
                    .message("Authentication failed")
                    .errorCode("AUTHENTICATION_ERROR")
                    .status(HttpServletResponse.SC_UNAUTHORIZED)
                    .path(request.getRequestURI())
                    .build();
            objectMapper.writeValue(response.getWriter(), body);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String parseJwt(HttpServletRequest request) {
        String headerAuth = request.getHeader("Authorization");

        if (StringUtils.hasText(headerAuth) && headerAuth.startsWith("Bearer ")) {
            return headerAuth.substring(7);
        }

        return null;
    }

    private boolean isPasswordSetupAllowedPath(HttpServletRequest request) {
        try {
            String path = request.getRequestURI();
            logger.debug("Checking if path '{}' is allowed for password setup", path);
        } catch (Exception e) {
            logger.error("Error while checking request URI", e);
        }
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        return path.startsWith("/api/v1/auth/set-password")
                || path.startsWith("/api/v1/auth/first-login-password")
                || path.startsWith("/api/v1/auth/refresh")
                || path.startsWith("/api/v1/auth/signout")
                || path.startsWith("/api/v1/auth/validate");
    }
}
