package com.securesphere.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class AuthRateLimitFilter extends OncePerRequestFilter {
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final int maxRequests;
    private final long windowNanos;

    public AuthRateLimitFilter(int maxRequests, long windowSeconds) {
        this.maxRequests = Math.max(1, maxRequests);
        this.windowNanos = Math.max(1, windowSeconds) * 1_000_000_000L;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) return true;
        String path = request.getRequestURI();
        return !path.equals("/api/v1/auth/login")
                && !path.equals("/api/v1/auth/register")
                && !path.equals("/api/v1/auth/refresh")
                && !path.equals("/api/auth/login")
                && !path.equals("/api/auth/register")
                && !path.equals("/api/auth/refresh");
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        long now = System.nanoTime();
        String key = request.getRemoteAddr() + ":" + request.getRequestURI();
        AtomicBoolean allowed = new AtomicBoolean(false);
        windows.compute(key, (ignored, current) -> {
            if (current == null || now - current.startedAt >= windowNanos) {
                allowed.set(true);
                return new Window(now, 1);
            }
            if (current.count < maxRequests) {
                current.count++;
                allowed.set(true);
            }
            return current;
        });
        if (!allowed.get()) {
            response.setStatus(429);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Retry-After", Long.toString(Math.max(1, windowNanos / 1_000_000_000L)));
            response.getWriter().write("{\"message\":\"Too many authentication requests. Try again shortly.\",\"errorCode\":\"RATE_LIMITED\",\"status\":429}");
            return;
        }
        if (windows.size() > 10_000) {
            windows.entrySet().removeIf(entry -> now - entry.getValue().startedAt >= windowNanos * 2);
        }
        filterChain.doFilter(request, response);
    }

    private static final class Window {
        private final long startedAt;
        private int count;
        private Window(long startedAt, int count) { this.startedAt = startedAt; this.count = count; }
    }
}
