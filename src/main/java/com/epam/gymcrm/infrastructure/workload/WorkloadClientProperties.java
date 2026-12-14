package com.epam.gymcrm.infrastructure.workload;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Settings of the calls to the Trainer Workload service from {@code gymcrm.workload.*}: where the service is
 * and how the service token is made. The application does not start with a missing setting or a short secret.
 *
 * @param baseUrl the service's address; with the logical name from Eureka, for example
 *                {@code http://trainer-workload-service}, the load balancer finds a real address
 * @param token   the service token that proves the call comes from Gym CRM
 */
@ConfigurationProperties("gymcrm.workload")
public record WorkloadClientProperties(String baseUrl, Token token) {

    /** HS256 needs a key of at least 256 bits. */
    static final int MIN_SECRET_BYTES = 32;

    public WorkloadClientProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("gymcrm.workload.base-url must be set");
        }
        if (token == null) {
            throw new IllegalStateException("gymcrm.workload.token must be set");
        }
    }

    /**
     * How the service token is made.
     *
     * @param secret     the secret shared with the Trainer Workload service (SERVICE_JWT_SECRET), at least 32 bytes;
     *                   not the secret of the users' tokens
     * @param audience   the service the token is meant for (aud)
     * @param expiration how long a token is valid
     */
    public record Token(String secret, String audience, Duration expiration) {

        public Token {
            if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
                throw new IllegalStateException("gymcrm.workload.token.secret (SERVICE_JWT_SECRET) must be at least "
                        + MIN_SECRET_BYTES + " bytes long");
            }
            if (audience == null || audience.isBlank()) {
                throw new IllegalStateException("gymcrm.workload.token.audience must be set");
            }
            if (expiration == null || expiration.isZero() || expiration.isNegative()) {
                throw new IllegalStateException("gymcrm.workload.token.expiration must be positive");
            }
        }

        /** The secret is never printed. */
        @Override
        public String toString() {
            return "Token{audience=" + audience + ", expiration=" + expiration + "}";
        }
    }
}
