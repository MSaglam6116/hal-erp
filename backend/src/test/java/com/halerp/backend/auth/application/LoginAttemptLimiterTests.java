package com.halerp.backend.auth.application;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class LoginAttemptLimiterTests {
    private static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-01-01T10:00:00Z");
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void advance(Duration duration) { now = now.plus(duration); }
    }

    private final MutableClock clock = new MutableClock();
    private final LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock);

    private void fail(int times, String realm, String user, String address) {
        for (int i = 0; i < times; i++) limiter.recordFailure(realm, user, address);
    }

    @Test
    void allowsAFewMistakesWithoutLocking() {
        fail(4, "TEST", "ALI", "10.0.0.1");
        assertTrue(limiter.remainingLock("TEST", "ALI", "10.0.0.1").isZero());
    }

    @Test
    void locksTheAccountAfterTheThresholdAndUnlocksAfterTheDelay() {
        fail(5, "TEST", "ALI", "10.0.0.1");
        Duration lock = limiter.remainingLock("TEST", "ALI", "10.0.0.1");
        assertEquals(LoginAttemptLimiter.BASE_LOCK, lock);
        clock.advance(lock.plusSeconds(1));
        assertTrue(limiter.remainingLock("TEST", "ALI", "10.0.0.1").isZero());
    }

    @Test
    void lockGrowsWithRepeatedFailuresAndIsCapped() {
        fail(5, "TEST", "ALI", "10.0.0.1");
        clock.advance(Duration.ofSeconds(31));
        limiter.recordFailure("TEST", "ALI", "10.0.0.1");
        assertEquals(Duration.ofSeconds(60), limiter.remainingLock("TEST", "ALI", "10.0.0.1"));
        for (int i = 0; i < 10; i++) {
            clock.advance(Duration.ofMinutes(16));
            limiter.recordFailure("TEST", "ALI", "10.0.0.1");
        }
        assertTrue(limiter.remainingLock("TEST", "ALI", "10.0.0.1").compareTo(LoginAttemptLimiter.MAX_LOCK) <= 0);
    }

    @Test
    void otherAccountsAreNotAffected() {
        fail(5, "TEST", "ALI", "10.0.0.1");
        assertTrue(limiter.remainingLock("TEST", "VELI", "10.0.0.2").isZero());
        assertTrue(limiter.remainingLock("OTHER", "ALI", "10.0.0.2").isZero());
    }

    @Test
    void successResetsTheAccountCounter() {
        fail(4, "TEST", "ALI", "10.0.0.1");
        limiter.recordSuccess("TEST", "ALI");
        fail(4, "TEST", "ALI", "10.0.0.1");
        assertTrue(limiter.remainingLock("TEST", "ALI", "10.0.0.1").isZero());
    }

    @Test
    void oneAddressGuessingManyAccountsIsEventuallyBlocked() {
        for (int i = 0; i < LoginAttemptLimiter.ADDRESS_THRESHOLD; i++) {
            limiter.recordFailure("TEST", "USER" + i, "10.0.0.9");
        }
        assertFalse(limiter.remainingLock("TEST", "BRAND_NEW", "10.0.0.9").isZero());
        assertTrue(limiter.remainingLock("TEST", "BRAND_NEW", "10.0.0.10").isZero());
    }

    @Test
    void oldFailuresExpireOutOfTheWindow() {
        fail(4, "TEST", "ALI", "10.0.0.1");
        clock.advance(LoginAttemptLimiter.WINDOW.plusMinutes(1));
        fail(4, "TEST", "ALI", "10.0.0.1");
        assertTrue(limiter.remainingLock("TEST", "ALI", "10.0.0.1").isZero());
    }
}
