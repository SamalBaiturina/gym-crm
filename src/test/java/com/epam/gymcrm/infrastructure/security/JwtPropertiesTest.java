package com.epam.gymcrm.infrastructure.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtPropertiesTest {

    private static final Duration LIFETIME = Duration.ofMinutes(30);

    @Test
    void acceptsASecretOf32BytesAndAPositiveLifetime() {
        assertDoesNotThrow(() -> new JwtProperties("x".repeat(32), LIFETIME));
    }

    @Test
    void rejectsAMissingOrShortSecret() {
        assertThrows(IllegalStateException.class, () -> new JwtProperties(null, LIFETIME));
        assertThrows(IllegalStateException.class, () -> new JwtProperties("x".repeat(31), LIFETIME));
    }

    @Test
    void rejectsAMissingZeroOrNegativeLifetime() {
        String secret = "x".repeat(32);

        assertThrows(IllegalStateException.class, () -> new JwtProperties(secret, null));
        assertThrows(IllegalStateException.class, () -> new JwtProperties(secret, Duration.ZERO));
        assertThrows(IllegalStateException.class, () -> new JwtProperties(secret, Duration.ofMinutes(-1)));
    }

    @Test
    void toStringDoesNotShowTheSecret() {
        String secret = "very-secret-value-0123456789-abcdef";

        assertFalse(new JwtProperties(secret, LIFETIME).toString().contains(secret));
    }
}
