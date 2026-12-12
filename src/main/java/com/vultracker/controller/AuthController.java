package com.vultracker.controller;

import com.vultracker.dto.JwtResponse;
import com.vultracker.dto.LoginRequest;
import com.vultracker.dto.MessageResponse;
import com.vultracker.dto.FirstLoginPasswordRequest;
import com.vultracker.dto.RegisterRequest;
import com.vultracker.model.Role;
import com.vultracker.model.AppUser;
import com.vultracker.model.UserRole;
import com.vultracker.model.RefreshToken;
import com.vultracker.model.Organization;
import com.vultracker.model.OrganizationMembership;
import com.vultracker.model.MembershipRole;
import com.vultracker.repository.AppUserRepository;
import com.vultracker.repository.RefreshTokenRepository;
import com.vultracker.repository.RoleRepository;
import com.vultracker.repository.OrganizationRepository;
import com.vultracker.repository.OrganizationMembershipRepository;
import com.vultracker.exception.AuthenticationException;
import com.vultracker.exception.ConflictException;
import com.vultracker.security.JwtUtils;
import com.vultracker.security.UserDetailsImpl;
import com.vultracker.service.RefreshTokenService;
import com.vultracker.exception.ResourceNotFoundException;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    @Autowired
    AuthenticationManager authenticationManager;

    @Autowired
    AppUserRepository userRepository;

    @Autowired
    RoleRepository roleRepository;

    @Autowired
    OrganizationRepository organizationRepository;

    @Autowired
    OrganizationMembershipRepository organizationMembershipRepository;

    @Autowired
    PasswordEncoder encoder;

    @Autowired
    JwtUtils jwtUtils;

    @Autowired
    RefreshTokenService refreshTokenService;

    @Autowired
    RefreshTokenRepository refreshTokenRepository;

    @Value("${app.auth.cookie-secure:${app.auth.cookie.secure:false}}")
    private boolean appAuthCookieSecure;

    @Value("${app.auth.refresh-token-ttl-hours:${app.auth.refresh-token.ttl-hours:168}}")
    private long refreshTokenTtlHours;

    @PostMapping("/login")
    public ResponseEntity<?> authenticateUser(@Valid @RequestBody LoginRequest loginRequest, HttpServletResponse response) {

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginRequest.getUsername(), loginRequest.getPassword()));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = jwtUtils.generateJwtToken(authentication);

        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        List<String> roles = userDetails.getAuthorities().stream()
                .map(item -> item.getAuthority())
                .collect(Collectors.toList());

        RefreshToken refreshToken = refreshTokenService.createRefreshToken(userDetails.getId());

        Cookie cookie = new Cookie("vt_refresh", refreshToken.getTokenHash());
        cookie.setHttpOnly(true);
        cookie.setSecure(appAuthCookieSecure);
        cookie.setPath("/");
        cookie.setMaxAge((int) (refreshTokenTtlHours * 3600));
        response.addCookie(cookie);

        return ResponseEntity.ok(new JwtResponse(jwt,
                userDetails.getId(),
                userDetails.getUsername(),
                userDetails.getEmail(),
                roles,
                userDetails.isPasswordSetupRequired()));
    }

    @PostMapping("/register")
    @Transactional
    public ResponseEntity<?> registerUser(@Valid @RequestBody RegisterRequest registerRequest) {
        if (userRepository.existsByUsername(registerRequest.getUsername())) {
            return ResponseEntity
                    .badRequest()
                    .body(new MessageResponse("Error: Username is already taken!"));
        }

        if (userRepository.existsByEmail(registerRequest.getEmail())) {
            return ResponseEntity
                    .badRequest()
                    .body(new MessageResponse("Error: Email is already in use!"));
        }

        // Create new user's account
        AppUser user = new AppUser();
        user.setUsername(registerRequest.getUsername());
        user.setEmail(registerRequest.getEmail());
        user.setPasswordHash(encoder.encode(registerRequest.getPassword()));
        user.setPasswordSetupRequired(false);
        user.setRole(Role.VIEWER);

        UserRole viewerRole = roleRepository.findByName(Role.VIEWER)
                .orElseThrow(() -> new ResourceNotFoundException("Role is not found"));
        user.getRoles().add(viewerRole);

        userRepository.save(user);

        String organizationName = registerRequest.getOrganizationName();
        if (organizationName == null || organizationName.isBlank()) {
            organizationName = registerRequest.getUsername().trim() + " Workspace";
        } else {
            organizationName = organizationName.trim();
        }
        Organization organization = organizationRepository.save(Organization.builder()
                .name(organizationName)
                .build());
        organizationMembershipRepository.save(OrganizationMembership.builder()
                .organization(organization)
                .user(user)
                .role(MembershipRole.OWNER)
                .build());

        return ResponseEntity.ok(new MessageResponse("Account and organization created successfully."));
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refreshToken(HttpServletRequest request) {
        String refreshTokenStr = null;
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("vt_refresh".equals(cookie.getName())) {
                    refreshTokenStr = cookie.getValue();
                    break;
                }
            }
        }
        if (refreshTokenStr == null) {
            throw new AuthenticationException("Refresh token is missing");
        }

        return refreshTokenService.findByToken(refreshTokenStr)
                .map(refreshTokenService::verifyExpiration)
                .map(refreshToken -> {
                    AppUser user = refreshToken.getUser();
                    String token = jwtUtils.generateTokenFromUsername(user.getUsername());
                    return ResponseEntity.ok(new JwtResponse(token, user.getId(), user.getUsername(), user.getEmail(), null, user.isPasswordSetupRequired()));
                })
                .orElseThrow(() -> new AuthenticationException("Refresh token is not recognized"));
    }

    @PostMapping("/signout")
    public ResponseEntity<?> logoutUser(HttpServletRequest request, HttpServletResponse response) {
        String refreshTokenStr = null;
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("vt_refresh".equals(cookie.getName())) {
                    refreshTokenStr = cookie.getValue();
                    break;
                }
            }
        }
        if (refreshTokenStr != null) {
            refreshTokenService.findByToken(refreshTokenStr).ifPresent(refreshToken -> {
                refreshToken.setRevoked(true);
                refreshTokenRepository.save(refreshToken);
            });
        }

        Cookie cookie = new Cookie("vt_refresh", null);
        cookie.setHttpOnly(true);
        cookie.setSecure(appAuthCookieSecure);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);

        return ResponseEntity.ok(new MessageResponse("You've been signed out!"));
    }

    @PostMapping("/set-password")
    public ResponseEntity<?> setPassword(@Valid @RequestBody FirstLoginPasswordRequest setPasswordRequest, @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            throw new AuthenticationException("Authentication required");
        }
        AppUser user = userRepository.findByUsername(userDetails.getUsername()).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!user.isPasswordSetupRequired()) {
            throw new ConflictException("Password is already set");
        }
        user.setPasswordHash(encoder.encode(setPasswordRequest.getPassword()));
        user.setPasswordSetupRequired(false);
        userRepository.save(user);
        return ResponseEntity.ok(new MessageResponse("Password set successfully"));
    }

    @PostMapping("/first-login-password")
    public ResponseEntity<?> firstLoginPassword(@Valid @RequestBody FirstLoginPasswordRequest request, @AuthenticationPrincipal UserDetails userDetails) {
        return setPassword(request, userDetails);
    }

    @GetMapping("/validate")
    public ResponseEntity<?> validateToken(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(new MessageResponse("Not authenticated"));
        }
        return ResponseEntity.ok(Map.of("valid", true, "username", userDetails.getUsername()));
    }
}
