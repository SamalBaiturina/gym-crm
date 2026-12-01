package com.epam.gymcrm.application.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Protects the logins against password guessing: after {@value #MAX_FAILED_ATTEMPTS} failed password checks in a
 * row a username is blocked for {@link #BLOCK_DURATION}. A passed check clears the count; when a block is over,
 * the count starts again from zero.
 * <p>
 * The counts are kept in memory: they are lost on a restart and are not shared between several instances of the
 * application. That is enough for one instance; a cluster would keep them in Redis or in the database.
 */
@Service
public class LoginAttemptService {

    static final int MAX_FAILED_ATTEMPTS = 3;
    static final Duration BLOCK_DURATION = Duration.ofMinutes(5);

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    public LoginAttemptService() {
        this(Clock.systemUTC());
    }

    /** With a given clock, so a test can move the time forward instead of waiting. */
    LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    /** Counts a failed password check; the third one in a row blocks the username. */
    public void recordFailure(String username) {
        Instant now = clock.instant();
        // compute() updates the entry atomically, so two parallel failures are both counted
        Attempts updated = attempts.compute(username, (name, current) -> next(current, now));
        if (updated.failures() == MAX_FAILED_ATTEMPTS) {
            log.warn("Blocked username={} for {} minutes after {} failed password checks",
                    username, BLOCK_DURATION.toMinutes(), MAX_FAILED_ATTEMPTS);
        }
    }

    /** A passed password check clears the failed ones. */
    public void recordSuccess(String username) {
        attempts.remove(username);
    }

    /** How long the username stays blocked, or empty if it is not blocked. */
    public Optional<Duration> remainingBlock(String username) {
        Instant now = clock.instant();
        Attempts current = attempts.get(username);
        if (current == null || !current.blockedAt(now)) {
            return Optional.empty();
        }
        return Optional.of(Duration.between(now, current.blockedUntil()));
    }

    private static Attempts next(Attempts current, Instant now) {
        int failures = current == null || current.blockOverAt(now) ? 1 : current.failures() + 1;
        Instant blockedUntil = failures >= MAX_FAILED_ATTEMPTS ? now.plus(BLOCK_DURATION) : null;
        return new Attempts(failures, blockedUntil);
    }

    /** The failed checks in a row and, once there are enough of them, the end of the block. */
    private record Attempts(int failures, Instant blockedUntil) {

        boolean blockedAt(Instant now) {
            return blockedUntil != null && now.isBefore(blockedUntil);
        }

        boolean blockOverAt(Instant now) {
            return blockedUntil != null && !now.isBefore(blockedUntil);
        }
    }
}
