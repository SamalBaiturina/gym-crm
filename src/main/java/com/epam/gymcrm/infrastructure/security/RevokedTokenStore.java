package com.epam.gymcrm.infrastructure.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The ids (jti) of the tokens revoked by a logout. A token is remembered only until it would expire anyway: after
 * that the expiry check rejects it, so the store does not grow without end.
 * <p>
 * Kept in memory: after a restart the revoked tokens are accepted again until they expire (at most the token
 * lifetime), and several instances of the application do not share the store. A cluster would keep it in Redis.
 */
@Component
public class RevokedTokenStore {

    private final Map<String, Instant> revoked = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    public RevokedTokenStore() {
        this(Clock.systemUTC());
    }

    /** With a given clock, so a test can move the time forward instead of waiting. */
    RevokedTokenStore(Clock clock) {
        this.clock = clock;
    }

    /** Revokes the token until its expiry time; tokens that have expired since are forgotten on the way. */
    public void revoke(String tokenId, Instant expiresAt) {
        Instant now = clock.instant();
        revoked.values().removeIf(expiry -> !expiry.isAfter(now));
        revoked.put(tokenId, expiresAt);
    }

    /** True if the token was revoked and has not expired yet. */
    public boolean isRevoked(String tokenId) {
        if (tokenId == null) {
            return false;
        }
        Instant expiresAt = revoked.get(tokenId);
        return expiresAt != null && expiresAt.isAfter(clock.instant());
    }
}
