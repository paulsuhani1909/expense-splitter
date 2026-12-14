package com.splitter.auth;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginAttemptLimiterTest {

    /** A clock the test can move forward by hand. */
    static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration d) { now = now.plus(d); }

        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private final MutableClock clock = new MutableClock();
    private final LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock, 3, Duration.ofMinutes(10));

    @Test
    void allowsAttemptsUntilLimitIsReached() {
        limiter.recordFailure("a@x.com");
        limiter.recordFailure("a@x.com");
        assertEquals(0, limiter.secondsUntilAllowed("a@x.com"));

        limiter.recordFailure("a@x.com");
        assertTrue(limiter.secondsUntilAllowed("a@x.com") > 0);
    }

    @Test
    void lockoutEndsWhenWindowPasses() {
        for (int i = 0; i < 3; i++) limiter.recordFailure("a@x.com");
        assertEquals(600, limiter.secondsUntilAllowed("a@x.com"));

        clock.advance(Duration.ofMinutes(4));
        assertEquals(360, limiter.secondsUntilAllowed("a@x.com"));

        clock.advance(Duration.ofMinutes(6));
        assertEquals(0, limiter.secondsUntilAllowed("a@x.com"));
    }

    @Test
    void successClearsTheCounter() {
        limiter.recordFailure("a@x.com");
        limiter.recordFailure("a@x.com");
        limiter.recordSuccess("a@x.com");
        limiter.recordFailure("a@x.com");
        limiter.recordFailure("a@x.com");
        assertEquals(0, limiter.secondsUntilAllowed("a@x.com"));
    }

    @Test
    void emailsAreTrackedIndependently() {
        for (int i = 0; i < 3; i++) limiter.recordFailure("a@x.com");
        assertTrue(limiter.secondsUntilAllowed("a@x.com") > 0);
        assertEquals(0, limiter.secondsUntilAllowed("b@x.com"));
    }

    @Test
    void failuresAfterWindowExpiresStartAFreshCount() {
        limiter.recordFailure("a@x.com");
        limiter.recordFailure("a@x.com");
        clock.advance(Duration.ofMinutes(11));
        limiter.recordFailure("a@x.com");
        assertEquals(0, limiter.secondsUntilAllowed("a@x.com"));
    }
}
