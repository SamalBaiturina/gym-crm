package com.epam.gymcrm.infrastructure.security;

import org.springframework.security.authentication.LockedException;

import java.time.Duration;

/**
 * Thrown instead of checking the password of a username that is blocked after too many failed attempts.
 * It is a Spring Security {@link LockedException}, so for Spring Security it is an authentication failure too.
 */
public class LoginBlockedException extends LockedException {

    private final long retryAfterSeconds;

    public LoginBlockedException(Duration remaining) {
        super("Too many failed login attempts");
        // rounded up, so the client does not come back a moment too early
        this.retryAfterSeconds = Math.max(1, (remaining.toMillis() + 999) / 1000);
    }

    /** Whole seconds until the block is over, for the Retry-After header. */
    public long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
