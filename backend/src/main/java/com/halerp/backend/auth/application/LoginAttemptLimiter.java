package com.halerp.backend.auth.application;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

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
    static final int MAX_TRACKED_KEYS = 10_000;

    private final Clock clock;
    private final Map<String, Entry> entries = new HashMap<>();
    private Entry fallback = new Entry(Instant.EPOCH);

    public LoginAttemptLimiter(Clock clock) { this.clock = clock; }

    /** Returns the remaining lock time, or {@link Duration#ZERO} when an attempt may proceed. */
    public synchronized Duration remainingLock(String realm, String username, String address) {
        Instant now = clock.instant();
        Duration account = remaining(accountKey(realm, username), now);
        Duration client = remaining(addressKey(address), now);
        Duration aggregate = remaining(fallback, now);
        Duration result = account.compareTo(client) >= 0 ? account : client;
        return result.compareTo(aggregate) >= 0 ? result : aggregate;
    }

    public synchronized void recordFailure(String realm, String username, String address) {
        Instant now = clock.instant();
        evictIfCrowded(now);
        boolean admittedAccount = registerTracked(accountKey(realm, username), ACCOUNT_THRESHOLD, now);
        boolean admittedAddress = registerTracked(addressKey(address), ADDRESS_THRESHOLD, now);
        if (!admittedAccount || !admittedAddress) fallback = register(fallback, ADDRESS_THRESHOLD, now);
    }

    public synchronized void recordSuccess(String realm, String username) { entries.remove(accountKey(realm, username)); }

    private Duration remaining(String key, Instant now) {
        Entry entry = entries.get(key);
        if (entry == null || !entry.lockedUntil.isAfter(now)) return Duration.ZERO;
        return Duration.between(now, entry.lockedUntil);
    }

    private boolean registerTracked(String key, int threshold, Instant now) {
        Entry current = entries.get(key);
        if (current == null && entries.size() >= MAX_TRACKED_KEYS) return false;
        entries.put(key, register(current, threshold, now));
        return true;
    }

    private static Entry register(Entry current, int threshold, Instant now) {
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
    }

    private void evictIfCrowded(Instant now) {
        if (entries.size() < MAX_TRACKED_KEYS) return;
        for (Iterator<Map.Entry<String, Entry>> it = entries.entrySet().iterator(); it.hasNext(); ) {
            Entry entry = it.next().getValue();
            if (now.isAfter(entry.windowStart.plus(WINDOW).plus(entry.lastLock()))) it.remove();
        }
    }

    private static Duration remaining(Entry entry, Instant now) {
        return entry.lockedUntil.isAfter(now) ? Duration.between(now, entry.lockedUntil) : Duration.ZERO;
    }

    synchronized int trackedKeyCount() { return entries.size(); }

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
