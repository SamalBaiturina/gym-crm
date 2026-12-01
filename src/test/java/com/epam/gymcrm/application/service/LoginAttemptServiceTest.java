package com.epam.gymcrm.application.service;

import ch.qos.logback.classic.Level;
import com.epam.gymcrm.support.LogCapture;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The brute-force rules, with a clock that the test moves forward instead of waiting. */
class LoginAttemptServiceTest {

    private static final String JOHN = "John.Smith";

    private final TestClock clock = new TestClock(Instant.parse("2026-12-01T10:00:00Z"));
    private final LoginAttemptService service = new LoginAttemptService(clock);

    private void failTimes(int times) {
        for (int i = 0; i < times; i++) {
            service.recordFailure(JOHN);
        }
    }

    @Test
    void twoFailuresDoNotBlock() {
        failTimes(2);

        assertTrue(service.remainingBlock(JOHN).isEmpty());
    }

    @Test
    void theThirdFailureBlocksForFiveMinutes() {
        failTimes(3);

        assertEquals(Optional.of(Duration.ofMinutes(5)), service.remainingBlock(JOHN));
    }

    @Test
    void theRemainingTimeGoesDown() {
        failTimes(3);
        clock.advance(Duration.ofMinutes(2));

        assertEquals(Optional.of(Duration.ofMinutes(3)), service.remainingBlock(JOHN));
    }

    @Test
    void theBlockEndsAfterFiveMinutes() {
        failTimes(3);
        clock.advance(Duration.ofMinutes(5));

        assertTrue(service.remainingBlock(JOHN).isEmpty());
    }

    @Test
    void afterTheBlockTheCountStartsAgain() {
        failTimes(3);
        clock.advance(Duration.ofMinutes(5));

        failTimes(2);
        assertTrue(service.remainingBlock(JOHN).isEmpty());

        failTimes(1);
        assertTrue(service.remainingBlock(JOHN).isPresent());
    }

    @Test
    void aPassedCheckClearsTheCount() {
        failTimes(2);
        service.recordSuccess(JOHN);
        failTimes(2);

        assertTrue(service.remainingBlock(JOHN).isEmpty());
    }

    @Test
    void everyUsernameHasItsOwnCount() {
        failTimes(3);

        assertTrue(service.remainingBlock("Anna.Brown").isEmpty());
    }

    @Test
    void theBlockIsLoggedOnceAsAWarning() {
        try (LogCapture logs = new LogCapture(LoginAttemptService.class)) {
            failTimes(3);

            List<String> warnings = logs.messages(Level.WARN);
            assertEquals(1, warnings.size());
            assertTrue(warnings.get(0).contains("username=John.Smith"));
        }
    }

    /** A clock that stands still until the test moves it. */
    private static final class TestClock extends Clock {

        private Instant now;

        TestClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
