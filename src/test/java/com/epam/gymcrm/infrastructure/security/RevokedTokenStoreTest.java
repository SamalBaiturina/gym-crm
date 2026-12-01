package com.epam.gymcrm.infrastructure.security;

import com.epam.gymcrm.support.TestClock;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RevokedTokenStoreTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private final TestClock clock = new TestClock(NOW);
    private final RevokedTokenStore store = new RevokedTokenStore(clock);

    @Test
    void aRevokedTokenIsRevoked() {
        store.revoke("token-1", NOW.plus(Duration.ofMinutes(30)));

        assertTrue(store.isRevoked("token-1"));
    }

    @Test
    void anotherTokenIsNotRevoked() {
        store.revoke("token-1", NOW.plus(Duration.ofMinutes(30)));

        assertFalse(store.isRevoked("token-2"));
    }

    @Test
    void aTokenIsForgottenWhenItWouldHaveExpiredAnyway() {
        store.revoke("token-1", NOW.plus(Duration.ofMinutes(30)));
        clock.advance(Duration.ofMinutes(30));

        assertFalse(store.isRevoked("token-1"));
    }

    @Test
    void aTokenWithoutAnIdIsNotRevoked() {
        assertFalse(store.isRevoked(null));
    }
}
