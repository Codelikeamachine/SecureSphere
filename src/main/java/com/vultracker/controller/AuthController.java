package com.vultracker.controller;

import com.vultracker.dto.LoginRequest;
import com.vultracker.dto.LoginResponse;
import com.vultracker.dto.RegisterRequest;
import com.vultracker.service.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "http://localhost:5173")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest request) {
        try {
            LoginResponse response = authService.login(request);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/register")
    public ResponseEntity<String> register(@RequestBody RegisterRequest request) {
        try {
            authService.register(request);
            return ResponseEntity.ok("User registered successfully");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logout(@RequestHeader("Authorization") String sessionToken) {
        try {
            String token = sessionToken.replace("Bearer ", "");
            authService.logout(token);
            return ResponseEntity.ok("Logged out successfully");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping("/validate")
    public ResponseEntity<String> validateSession(@RequestHeader("Authorization") String sessionToken) {
        try {
            String token = sessionToken.replace("Bearer ", "");
            authService.validateSession(token);
            return ResponseEntity.ok("Valid session");
        } catch (Exception e) {
            return ResponseEntity.unauthorized().build();
        }
    }
}

