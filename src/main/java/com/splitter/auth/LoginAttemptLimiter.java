package com.splitter.auth;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Throttles repeated failed logins for the same email address.
 *
 * After {@code maxFailures} failed attempts inside {@code window}, further logins for that email are refused
 * until the window ends, even if the password is then correct. A successful login clears the counter.
 *
 * Failures for emails that do not exist are counted too, so the response never reveals which emails are
 * registered. State is in memory, which is fine for a single instance; with several instances this would
 * move to Redis or the database.
 */
@Component
public class LoginAttemptLimiter {

    private static final int PRUNE_THRESHOLD = 10_000;

    private record Entry(int failures, Instant windowEnd) {}

    private final ConcurrentHashMap<String, Entry> attempts = new ConcurrentHashMap<>();
    private final Clock clock;
    private final int maxFailures;
    private final Duration window;

    /** Used by Spring: 5 failures per 15 minutes. */
    public LoginAttemptLimiter() {
        this(Clock.systemUTC(), 5, Duration.ofMinutes(15));
    }

    LoginAttemptLimiter(Clock clock, int maxFailures, Duration window) {
        this.clock = clock;
        this.maxFailures = maxFailures;
        this.window = window;
    }

    /** Returns 0 if a login attempt is allowed, otherwise the number of seconds to wait. */
    public long secondsUntilAllowed(String key) {
        Entry e = attempts.get(key);
        if (e == null) {
            return 0;
        }
        Instant now = clock.instant();
        if (!now.isBefore(e.windowEnd())) {
            attempts.remove(key, e);
            return 0;
        }
        if (e.failures() < maxFailures) {
            return 0;
        }
        return Math.max(1, Duration.between(now, e.windowEnd()).toSeconds());
    }

    public void recordFailure(String key) {
        Instant now = clock.instant();
        if (attempts.size() > PRUNE_THRESHOLD) {
            attempts.values().removeIf(e -> !now.isBefore(e.windowEnd()));
        }
        attempts.compute(key, (k, e) -> {
            if (e == null || !now.isBefore(e.windowEnd())) {
                return new Entry(1, now.plus(window));
            }
            return new Entry(e.failures() + 1, e.windowEnd());
        });
    }

    public void recordSuccess(String key) {
        attempts.remove(key);
    }
}
