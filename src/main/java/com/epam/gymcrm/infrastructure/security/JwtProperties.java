package com.epam.gymcrm.infrastructure.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * JWT settings from {@code gymcrm.jwt.*}: the secret that signs the tokens and how long a token lives.
 * The application does not start with a missing or short secret or a non-positive lifetime.
 */
@ConfigurationProperties("gymcrm.jwt")
public record JwtProperties(String secret, Duration expiration) {

    /** HS256 needs a key of at least 256 bits. */
    static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "gymcrm.jwt.secret (JWT_SECRET) must be at least " + MIN_SECRET_BYTES + " bytes long");
        }
        if (expiration == null || expiration.isZero() || expiration.isNegative()) {
            throw new IllegalStateException("gymcrm.jwt.expiration must be positive");
        }
    }

    /** The secret is never printed. */
    @Override
    public String toString() {
        return "JwtProperties{expiration=" + expiration + "}";
    }
}
