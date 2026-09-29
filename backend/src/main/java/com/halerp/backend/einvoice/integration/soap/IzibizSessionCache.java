package com.halerp.backend.einvoice.integration.soap;

import com.halerp.backend.einvoice.application.port.EInvoiceProviderAuthentication;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderSessionInvalidator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Izibiz keeps a Login session usable for 8 hours (per their integration guide), and explicitly
 * says callers do not need to log in and out around every call. Caching the SESSION_ID here avoids
 * an extra network round trip on every SendInvoice/GetInvoiceStatus/GetInvoice. Sessions are scoped
 * to the globally unique HAL account, its credential generation and the configured Izibiz endpoint
 * set. Provider type is implicit because this cache is Izibiz-only. Sessions are never
 * persisted: a session id is a bearer credential and only needs to survive this process's lifetime.
 */
@Component
class IzibizSessionCache implements EInvoiceProviderSessionInvalidator {
    private final IzibizTransportProperties properties;
    private final Clock clock;
    private final ConcurrentHashMap<IzibizSessionKey, CachedSession> sessions = new ConcurrentHashMap<>();

    @Autowired
    IzibizSessionCache(IzibizTransportProperties properties) { this(properties, Clock.systemUTC()); }
    IzibizSessionCache(IzibizTransportProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    String getOrLogin(EInvoiceProviderAuthentication authentication, Supplier<String> login) {
        IzibizSessionKey key = key(authentication);
        CachedSession cached = sessions.compute(key, (ignored, existing) -> {
            Instant now = clock.instant();
            if (existing != null && existing.expiresAt().isAfter(now)) return existing;
            return new CachedSession(login.get(), now.plus(properties.getSessionTtl()));
        });
        return cached.sessionId();
    }

    void put(EInvoiceProviderAuthentication authentication, String sessionId) {
        sessions.put(key(authentication),
                new CachedSession(sessionId, clock.instant().plus(properties.getSessionTtl())));
    }

    void invalidate(EInvoiceProviderAuthentication authentication, String rejectedSessionId) {
        sessions.computeIfPresent(key(authentication), (ignored, cached) ->
                cached.sessionId().equals(rejectedSessionId) ? null : cached);
    }

    @Override public void invalidateAccount(UUID accountId) {
        sessions.keySet().removeIf(key -> key.accountId().equals(accountId));
    }

    private IzibizSessionKey key(EInvoiceProviderAuthentication authentication) {
        return new IzibizSessionKey(authentication.accountId(), authentication.credentialVersion(),
                properties.getAuthenticationEndpoint(), properties.getEinvoiceEndpoint(),
                properties.getEarchiveEndpoint());
    }

    private record CachedSession(String sessionId, Instant expiresAt) {}
}
