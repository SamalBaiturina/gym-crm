package com.epam.gymcrm.infrastructure.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpringPasswordHasherTest {

    private final SpringPasswordHasher hasher =
            new SpringPasswordHasher(new PasswordEncoderConfig().passwordEncoder());

    @Test
    void hashIsABcryptHashThatMatchesThePassword() {
        String hash = hasher.hash("secret");

        assertNotEquals("secret", hash);
        assertTrue(hash.startsWith("$2a$10$"));
        assertTrue(hasher.matches("secret", hash));
    }

    @Test
    void theSamePasswordGetsADifferentHashEveryTime() {
        String first = hasher.hash("secret");
        String second = hasher.hash("secret");

        assertNotEquals(first, second);
        assertTrue(hasher.matches("secret", first));
        assertTrue(hasher.matches("secret", second));
    }

    @Test
    void aWrongPasswordDoesNotMatch() {
        assertFalse(hasher.matches("wrong", hasher.hash("secret")));
    }

    @Test
    void nullsNeverMatch() {
        String hash = hasher.hash("secret");

        assertFalse(hasher.matches(null, hash));
        assertFalse(hasher.matches("secret", null));
    }

    @Test
    void aPlainTextPasswordFromOldDataDoesNotMatch() {
        assertFalse(hasher.matches("secret", "secret"));
    }
}
