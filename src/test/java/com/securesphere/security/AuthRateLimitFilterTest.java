package com.securesphere.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthRateLimitFilterTest {
    @Test
    void limitsRepeatedAuthenticationRequestsFromOneAddress() throws Exception {
        AuthRateLimitFilter filter = new AuthRateLimitFilter(1, 60);
        FilterChain chain = (request, response) -> {};
        MockHttpServletRequest first = request("/api/v1/auth/login");
        MockHttpServletResponse firstResponse = new MockHttpServletResponse();
        filter.doFilter(first, firstResponse, chain);
        assertEquals(200, firstResponse.getStatus());

        MockHttpServletResponse limitedResponse = new MockHttpServletResponse();
        filter.doFilter(request("/api/v1/auth/login"), limitedResponse, chain);
        assertEquals(429, limitedResponse.getStatus());
        assertTrue(limitedResponse.getContentAsString().contains("RATE_LIMITED"));
    }

    private MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setRemoteAddr("192.0.2.10");
        return request;
    }
}
