package com.vultracker.controller;

import com.vultracker.dto.FirstLoginPasswordRequest;
import com.vultracker.dto.LoginRequest;
import com.vultracker.dto.LoginResponse;
import com.vultracker.dto.RegisterRequest;
import com.vultracker.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.WebUtils;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

@RestController
@RequestMapping({"/api/auth", "/api/v1/auth"})
@CrossOrigin(origins = "http://localhost:5173")
public class AuthController {

    private static final String REFRESH_COOKIE = "vt_refresh";

    private final AuthService authService;
    private final long refreshCookieMaxAge;
    private final boolean secureCookie;

    public AuthController(AuthService authService,
                          @Value("${app.auth.refresh-token-ttl-hours:168}") long refreshTokenTtlHours,
                          @Value("${app.auth.cookie-secure:false}") boolean secureCookie) {
        this.authService = authService;
        this.refreshCookieMaxAge = refreshTokenTtlHours * 3600;
        this.secureCookie = secureCookie;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthService.LoginResult result = authService.login(request);
        return withRefreshCookie(result.response(), result.refreshToken());
    }

    @PostMapping("/first-login-password")
    public ResponseEntity<LoginResponse> setupPassword(@Valid @RequestBody FirstLoginPasswordRequest request) {
        AuthService.LoginResult result = authService.setupPasswordAndLogin(request);
        return withRefreshCookie(result.response(), result.refreshToken());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return Map.of("message", "User registered successfully");
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(HttpServletRequest request) {
        String refreshToken = readRefreshCookie(request);
        authService.logout(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, clearRefreshCookie().toString())
                .body(Map.of("message", "Logged out successfully"));
    }

    @GetMapping("/validate")
    public ResponseEntity<Map<String, Object>> validate(@RequestHeader("Authorization") String authorizationHeader) {
        LoginResponse user = authService.validateAccessToken(authService.resolveToken(authorizationHeader));
        return ResponseEntity.ok(Map.of(
                "valid", true,
                "username", user.getUsername(),
                "role", user.getRole(),
                "passwordSetupRequired", user.isPasswordSetupRequired()
        ));
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refreshSession(HttpServletRequest request) {
        AuthService.LoginResult result = authService.refresh(readRefreshCookie(request));
        return withRefreshCookie(result.response(), result.refreshToken());
    }

    private String readRefreshCookie(HttpServletRequest request) {
        var cookie = WebUtils.getCookie(request, REFRESH_COOKIE);
        return cookie == null ? null : cookie.getValue();
    }

    private ResponseEntity<LoginResponse> withRefreshCookie(LoginResponse response, String refreshToken) {
        ResponseCookie cookie = refreshToken == null ? clearRefreshCookie() : buildRefreshCookie(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(response);
    }

    private ResponseCookie buildRefreshCookie(String token) {
        return ResponseCookie.from(REFRESH_COOKIE, token)
                .httpOnly(true)
                .secure(secureCookie)
                .path("/")
                .sameSite("Lax")
                .maxAge(refreshCookieMaxAge)
                .build();
    }

    private ResponseCookie clearRefreshCookie() {
        return ResponseCookie.from(REFRESH_COOKIE, "")
                .httpOnly(true)
                .secure(secureCookie)
                .path("/")
                .sameSite("Lax")
                .maxAge(0)
                .build();
    }
}
