package com.vultracker.controller;

import com.vultracker.dto.LoginRequest;
import com.vultracker.dto.LoginResponse;
import com.vultracker.dto.RegisterRequest;
import com.vultracker.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "http://localhost:5173")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return Map.of("message", "User registered successfully");
    }

    @PostMapping("/logout")
    public Map<String, String> logout(@RequestHeader("Authorization") String sessionToken) {
        authService.logout(authService.resolveToken(sessionToken));
        return Map.of("message", "Logged out successfully");
    }

    @GetMapping("/validate")
    public ResponseEntity<Map<String, Object>> validate(@RequestHeader("Authorization") String sessionToken) {
        var user = authService.validateSession(authService.resolveToken(sessionToken));
        return ResponseEntity.ok(Map.of(
                "valid", true,
                "username", user.getUsername(),
                "role", user.getRole().name()
        ));
    }
}
