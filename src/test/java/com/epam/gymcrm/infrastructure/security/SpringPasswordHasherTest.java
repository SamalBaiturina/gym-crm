package com.epam.gymcrm.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpringPasswordHasherTest {

    private final PasswordEncoder encoder = new PasswordEncoderConfig().passwordEncoder();
    private final SpringPasswordHasher hasher = new SpringPasswordHasher(encoder);

    @Test
    void hashIsABcryptHashOfThePassword() {
        String hash = hasher.hash("secret");

        assertNotEquals("secret", hash);
        assertTrue(hash.startsWith("$2a$10$"));
        assertTrue(encoder.matches("secret", hash));
    }

    @Test
    void theSamePasswordGetsADifferentHashEveryTime() {
        String first = hasher.hash("secret");
        String second = hasher.hash("secret");

        assertNotEquals(first, second);
        assertTrue(encoder.matches("secret", first));
        assertTrue(encoder.matches("secret", second));
    }

    @Test
    void aWrongPasswordDoesNotMatchTheHash() {
        assertFalse(encoder.matches("wrong", hasher.hash("secret")));
    }

    @Test
    void aPlainTextPasswordFromOldDataDoesNotMatch() {
        assertFalse(encoder.matches("secret", "secret"));
    }
}
