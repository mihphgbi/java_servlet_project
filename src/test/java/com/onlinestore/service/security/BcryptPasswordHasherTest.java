package com.onlinestore.service.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BcryptPasswordHasherTest {
    private final BcryptPasswordHasher passwordHasher = new BcryptPasswordHasher(4);

    @Test
    void hashCanBeVerifiedButDoesNotContainPlaintextPassword() {
        String rawPassword = "a-secure-password";

        String passwordHash = passwordHasher.hash(rawPassword);

        assertTrue(passwordHash.startsWith("$2"));
        assertFalse(passwordHash.contains(rawPassword));
        assertTrue(passwordHasher.matches(rawPassword, passwordHash));
        assertFalse(passwordHasher.matches("wrong-password", passwordHash));
    }

    @Test
    void matchesRejectsMissingOrMalformedHash() {
        assertFalse(passwordHasher.matches("password", null));
        assertFalse(passwordHasher.matches("password", "not-a-bcrypt-hash"));
    }

    @Test
    void hashRejectsBlankPassword() {
        assertThrows(IllegalArgumentException.class, () -> passwordHasher.hash(""));
    }
}
