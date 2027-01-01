package com.securesphere.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthTokenFilterTest {
    private final JwtUtils jwt = mock(JwtUtils.class);
    private final UserDetailsServiceImpl userDetailsService = mock(UserDetailsServiceImpl.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final AuthTokenFilter filter = new AuthTokenFilter();

    AuthTokenFilterTest() {
        ReflectionTestUtils.setField(filter, "jwtUtils", jwt);
        ReflectionTestUtils.setField(filter, "userDetailsService", userDetailsService);
        ReflectionTestUtils.setField(filter, "objectMapper", mapper);
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void missingOrInvalidBearerTokenContinuesAsAnonymous() throws Exception {
        int[] calls = {0};
        FilterChain chain = (request, response) -> calls[0]++;
        MockHttpServletResponse missingResponse = new MockHttpServletResponse();
        filter.doFilter(new MockHttpServletRequest("GET", "/api/v1/products"), missingResponse, chain);

        MockHttpServletRequest invalidRequest = request("GET", "/api/v1/products", "Bearer broken");
        when(jwt.validateJwtToken("broken")).thenReturn(false);
        MockHttpServletResponse invalidResponse = new MockHttpServletResponse();
        filter.doFilter(invalidRequest, invalidResponse, chain);

        assertEquals(2, calls[0]);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals(200, invalidResponse.getStatus());
    }

    @Test
    void validTokenAuthenticatesUserAndContinuesChain() throws Exception {
        UserDetailsImpl user = new UserDetailsImpl(7L, "alice", "alice@example.test", "hash", false, java.util.List.of());
        when(jwt.validateJwtToken("valid")).thenReturn(true);
        when(jwt.getUserNameFromJwtToken("valid")).thenReturn("alice");
        when(userDetailsService.loadUserByUsername("alice")).thenReturn(user);
        int[] calls = {0};

        filter.doFilter(request("GET", "/api/v1/products", "Bearer valid"), new MockHttpServletResponse(),
                (request, response) -> calls[0]++);

        assertEquals(1, calls[0]);
        assertSame(user, SecurityContextHolder.getContext().getAuthentication().getPrincipal());
    }

    @Test
    void firstLoginUserIsBlockedFromProtectedRoutesButCanUseSetupRoutesAndOptions() throws Exception {
        UserDetailsImpl firstLogin = new UserDetailsImpl(8L, "new-user", "new@example.test", "hash", true, java.util.List.of());
        when(jwt.validateJwtToken("first-login")).thenReturn(true);
        when(jwt.getUserNameFromJwtToken("first-login")).thenReturn("new-user");
        when(userDetailsService.loadUserByUsername("new-user")).thenReturn(firstLogin);
        int[] calls = {0};
        FilterChain chain = (request, response) -> calls[0]++;

        MockHttpServletResponse blocked = new MockHttpServletResponse();
        filter.doFilter(request("GET", "/api/v1/products", "Bearer first-login"), blocked, chain);
        assertEquals(403, blocked.getStatus());
        assertTrue(blocked.getContentAsString().contains("PASSWORD_SETUP_REQUIRED"));
        assertEquals(0, calls[0]);

        filter.doFilter(request("POST", "/api/v1/auth/set-password", "Bearer first-login"),
                new MockHttpServletResponse(), chain);
        MockHttpServletRequest options = request("OPTIONS", "/api/v1/products", "Bearer first-login");
        filter.doFilter(options, new MockHttpServletResponse(), chain);
        assertEquals(2, calls[0]);
    }

    @Test
    void authenticationErrorsReturnJson401AndClearContext() throws Exception {
        when(jwt.validateJwtToken("valid")).thenReturn(true);
        when(jwt.getUserNameFromJwtToken("valid")).thenReturn("alice");
        when(userDetailsService.loadUserByUsername("alice")).thenThrow(new IllegalStateException("lookup failed"));
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("stale", ""));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request("GET", "/api/v1/products", "Bearer valid"), response, (request, result) -> fail("chain should stop"));

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("AUTHENTICATION_ERROR"));
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void unexpectedPrincipalTypeIsRejected() throws Exception {
        when(jwt.validateJwtToken("valid")).thenReturn(true);
        when(jwt.getUserNameFromJwtToken("valid")).thenReturn("alice");
        when(userDetailsService.loadUserByUsername("alice")).thenReturn(
                org.springframework.security.core.userdetails.User.withUsername("alice")
                        .password("hash").authorities("ROLE_USER").build());
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request("GET", "/api/v1/products", "Bearer valid"), response,
                (request, result) -> fail("chain should stop"));

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("AUTHENTICATION_ERROR"));
    }

    private static MockHttpServletRequest request(String method, String path, String authorization) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.addHeader("Authorization", authorization);
        return request;
    }
}
