package com.halerp.backend.auth.application;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory brute-force protection for the login endpoints.
 *
 * <p>Failures are counted per account key (realm + username) and, more leniently, per client address. Once the
 * threshold inside the sliding window is reached the key is locked with an exponentially growing delay, so a
 * legitimate user who mistyped a password is only briefly delayed while a guessing attack is throttled to a
 * handful of attempts per quarter hour. A successful login clears the account key. The limiter needs no external
 * infrastructure; a single backend instance is the supported topology, and a restart merely resets the counters.
 */
@Component
public class LoginAttemptLimiter {
    static final int ACCOUNT_THRESHOLD = 5;
    static final int ADDRESS_THRESHOLD = 30;
    static final Duration WINDOW = Duration.ofMinutes(15);
    static final Duration BASE_LOCK = Duration.ofSeconds(30);
    static final Duration MAX_LOCK = Duration.ofMinutes(15);
    private static final int MAX_TRACKED_KEYS = 10_000;

    private final Clock clock;
    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    public LoginAttemptLimiter(Clock clock) { this.clock = clock; }

    /** Returns the remaining lock time, or {@link Duration#ZERO} when an attempt may proceed. */
    public Duration remainingLock(String realm, String username, String address) {
        Instant now = clock.instant();
        Duration account = remaining(accountKey(realm, username), now);
        Duration client = remaining(addressKey(address), now);
        return account.compareTo(client) >= 0 ? account : client;
    }

    public void recordFailure(String realm, String username, String address) {
        Instant now = clock.instant();
        evictIfCrowded(now);
        register(accountKey(realm, username), ACCOUNT_THRESHOLD, now);
        register(addressKey(address), ADDRESS_THRESHOLD, now);
    }

    public void recordSuccess(String realm, String username) { entries.remove(accountKey(realm, username)); }

    private Duration remaining(String key, Instant now) {
        Entry entry = entries.get(key);
        if (entry == null || !entry.lockedUntil.isAfter(now)) return Duration.ZERO;
        return Duration.between(now, entry.lockedUntil);
    }

    private void register(String key, int threshold, Instant now) {
        entries.compute(key, (ignored, current) -> {
            Entry entry = current == null || now.isAfter(current.windowStart.plus(WINDOW).plus(current.lastLock()))
                    ? new Entry(now) : current;
            entry.failures++;
            if (entry.failures >= threshold) {
                int excess = Math.min(entry.failures - threshold, 6);
                Duration lock = BASE_LOCK.multipliedBy(1L << excess);
                if (lock.compareTo(MAX_LOCK) > 0) lock = MAX_LOCK;
                entry.lockedUntil = now.plus(lock);
                entry.lock = lock;
            }
            return entry;
        });
    }

    private void evictIfCrowded(Instant now) {
        if (entries.size() < MAX_TRACKED_KEYS) return;
        for (Iterator<Map.Entry<String, Entry>> it = entries.entrySet().iterator(); it.hasNext(); ) {
            Entry entry = it.next().getValue();
            if (now.isAfter(entry.windowStart.plus(WINDOW).plus(entry.lastLock()))) it.remove();
        }
    }

    private static String accountKey(String realm, String username) {
        return "a|" + realm + "|" + (username == null ? "" : username);
    }

    private static String addressKey(String address) { return "i|" + (address == null ? "" : address); }

    private static final class Entry {
        final Instant windowStart;
        int failures;
        Instant lockedUntil = Instant.EPOCH;
        Duration lock = Duration.ZERO;

        Entry(Instant windowStart) { this.windowStart = windowStart; }

        Duration lastLock() { return lock; }
    }
}
