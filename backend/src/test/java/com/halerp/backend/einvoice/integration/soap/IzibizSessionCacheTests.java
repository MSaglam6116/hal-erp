package com.halerp.backend.einvoice.integration.soap;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class IzibizSessionCacheTests {
    private final Instant start = Instant.parse("2026-09-27T10:00:00Z");
    private final MutableClock clock = new MutableClock(start);
    private final IzibizTransportProperties properties = new IzibizTransportProperties();
    private final IzibizSessionCache cache = new IzibizSessionCache(properties, clock);

    @Test void reusesASessionThatHasNotExpiredYet() {
        AtomicInteger loginCalls = new AtomicInteger();
        String first = cache.getOrLogin("user", () -> { loginCalls.incrementAndGet(); return "session-" + loginCalls.get(); });
        clock.advance(Duration.ofHours(1));
        String second = cache.getOrLogin("user", () -> { loginCalls.incrementAndGet(); return "session-" + loginCalls.get(); });

        assertThat(first).isEqualTo(second).isEqualTo("session-1");
        assertThat(loginCalls.get()).isEqualTo(1);
    }

    @Test void logsInAgainOnceTheConfiguredSessionTtlHasElapsed() {
        AtomicInteger loginCalls = new AtomicInteger();
        cache.getOrLogin("user", () -> { loginCalls.incrementAndGet(); return "session-" + loginCalls.get(); });
        clock.advance(properties.getSessionTtl().plusMinutes(1));
        String afterExpiry = cache.getOrLogin("user", () -> { loginCalls.incrementAndGet(); return "session-" + loginCalls.get(); });

        assertThat(afterExpiry).isEqualTo("session-2");
        assertThat(loginCalls.get()).isEqualTo(2);
    }

    @Test void invalidateForcesTheNextCallToLogInAgain() {
        AtomicInteger loginCalls = new AtomicInteger();
        cache.getOrLogin("user", () -> { loginCalls.incrementAndGet(); return "session-" + loginCalls.get(); });
        cache.invalidate("user");
        cache.getOrLogin("user", () -> { loginCalls.incrementAndGet(); return "session-" + loginCalls.get(); });

        assertThat(loginCalls.get()).isEqualTo(2);
    }

    @Test void eachUsernameGetsItsOwnIndependentSession() {
        cache.getOrLogin("alice", () -> "alice-session");
        cache.getOrLogin("bob", () -> "bob-session");
        assertThat(cache.getOrLogin("alice", () -> "should-not-be-called")).isEqualTo("alice-session");
        assertThat(cache.getOrLogin("bob", () -> "should-not-be-called")).isEqualTo("bob-session");
    }

    private static final class MutableClock extends Clock {
        private Instant instant;
        MutableClock(Instant instant) { this.instant = instant; }
        void advance(Duration duration) { instant = instant.plus(duration); }
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { throw new UnsupportedOperationException(); }
        @Override public Instant instant() { return instant; }
    }
}
