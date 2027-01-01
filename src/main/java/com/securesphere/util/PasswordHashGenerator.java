package com.securesphere.util;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Utility to generate BCrypt password hashes
 * Run this to get the correct hash for any password
 */
public class PasswordHashGenerator {
    public static void main(String[] args) {
        if (args == null || args.length != 1 || args[0] == null || args[0].isBlank()) {
            throw new IllegalArgumentException("Usage: PasswordHashGenerator <password>");
        }

        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(10);
        String password = args[0];
        String hash = encoder.encode(password);

        System.out.println("BCrypt Hash: " + hash);

        // Verify it works
        boolean matches = encoder.matches(password, hash);
        System.out.println("Verification: " + (matches ? "✓ CORRECT" : "✗ FAILED"));
    }
}

