package com.halerp.backend.einvoice.integration.soap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Izibiz keeps a Login session usable for 8 hours (per their integration guide), and explicitly
 * says callers do not need to log in and out around every call. Caching the SESSION_ID here avoids
 * an extra network round trip on every SendInvoice/GetInvoiceStatus/GetInvoice. Keyed by username
 * (one session per Izibiz account); never persisted - a session id is a bearer credential and only
 * needs to survive this process's lifetime.
 */
@Component
class IzibizSessionCache {
    private final IzibizTransportProperties properties;
    private final Clock clock;
    private final ConcurrentHashMap<String, CachedSession> sessions = new ConcurrentHashMap<>();

    @Autowired
    IzibizSessionCache(IzibizTransportProperties properties) { this(properties, Clock.systemUTC()); }
    IzibizSessionCache(IzibizTransportProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    String getOrLogin(String username, Supplier<String> login) {
        Instant now = clock.instant();
        CachedSession cached = sessions.get(username);
        if (cached != null && cached.expiresAt().isAfter(now)) return cached.sessionId();
        String sessionId = login.get();
        put(username, sessionId);
        return sessionId;
    }

    void put(String username, String sessionId) {
        sessions.put(username, new CachedSession(sessionId, clock.instant().plus(properties.getSessionTtl())));
    }

    void invalidate(String username) { sessions.remove(username); }

    private record CachedSession(String sessionId, Instant expiresAt) {}
}
