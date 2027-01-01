package com.securesphere.util;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHashGeneratorTest {
    @Test
    void requiresAnExplicitNonBlankPassword() {
        assertThrows(IllegalArgumentException.class, () -> PasswordHashGenerator.main(new String[0]));
        assertThrows(IllegalArgumentException.class, () -> PasswordHashGenerator.main(new String[]{"  "}));
    }

    @Test
    void printsTheHashAndVerificationWithoutPrintingThePassword() {
        String password = "test-only-password-482!";
        PrintStream originalOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream capture = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capture);
            assertDoesNotThrow(() -> PasswordHashGenerator.main(new String[]{password}));
        } finally {
            System.setOut(originalOut);
        }

        String result = output.toString(StandardCharsets.UTF_8);
        assertTrue(result.contains("BCrypt Hash: $2a$"));
        assertTrue(result.contains("Verification: ✓ CORRECT"));
        assertFalse(result.contains(password));
    }
}
