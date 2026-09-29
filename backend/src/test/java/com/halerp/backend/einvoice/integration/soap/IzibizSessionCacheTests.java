package com.halerp.backend.einvoice.integration.soap;

import com.halerp.backend.einvoice.application.port.EInvoiceProviderAuthentication;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentials;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class IzibizSessionCacheTests {
    private final Instant start = Instant.parse("2026-09-27T10:00:00Z");
    private final MutableClock clock = new MutableClock(start);
    private final IzibizTransportProperties properties = new IzibizTransportProperties();
    private final IzibizSessionCache cache = new IzibizSessionCache(properties, clock);
    private final UUID organizationId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();

    @Test void sameAccountContextReusesAnUnexpiredSession() {
        AtomicInteger loginCalls = new AtomicInteger();
        EInvoiceProviderAuthentication authentication = authentication(organizationId, accountId, 1);

        String first = cache.getOrLogin(authentication, () -> "session-" + loginCalls.incrementAndGet());
        clock.advance(Duration.ofHours(1));
        String second = cache.getOrLogin(authentication, () -> "session-" + loginCalls.incrementAndGet());

        assertThat(first).isEqualTo(second).isEqualTo("session-1");
        assertThat(loginCalls.get()).isEqualTo(1);
    }

    @Test void sameUsernameOnDifferentAccountsAndOrganizationsDoesNotShareSessions() {
        EInvoiceProviderAuthentication first = authentication(organizationId, accountId, 1);
        EInvoiceProviderAuthentication second = authentication(UUID.randomUUID(), UUID.randomUUID(), 1);

        assertThat(cache.getOrLogin(first, () -> "first-session")).isEqualTo("first-session");
        assertThat(cache.getOrLogin(second, () -> "second-session")).isEqualTo("second-session");
        assertThat(cache.getOrLogin(first, () -> "wrong")).isEqualTo("first-session");
        assertThat(cache.getOrLogin(second, () -> "wrong")).isEqualTo("second-session");
    }

    @Test void credentialGenerationAndAuthenticationEndpointArePartOfSessionIdentity() {
        EInvoiceProviderAuthentication versionOne = authentication(organizationId, accountId, 1);
        EInvoiceProviderAuthentication versionTwo = authentication(organizationId, accountId, 2);

        assertThat(cache.getOrLogin(versionOne, () -> "old-credential-session"))
                .isEqualTo("old-credential-session");
        assertThat(cache.getOrLogin(versionTwo, () -> "rotated-credential-session"))
                .isEqualTo("rotated-credential-session");

        properties.setAuthenticationEndpoint(URI.create("https://another-test.izibiz.example/AuthenticationWS"));
        assertThat(cache.getOrLogin(versionTwo, () -> "other-endpoint-session"))
                .isEqualTo("other-endpoint-session");

        properties.setEinvoiceEndpoint(URI.create("https://another-test.izibiz.example/EInvoiceWS"));
        assertThat(cache.getOrLogin(versionTwo, () -> "other-service-set-session"))
                .isEqualTo("other-service-set-session");
    }

    @Test void invalidatingOneAccountDoesNotEvictAnotherAndForcesItsOwnFreshLogin() {
        EInvoiceProviderAuthentication first = authentication(organizationId, accountId, 1);
        EInvoiceProviderAuthentication second = authentication(organizationId, UUID.randomUUID(), 1);
        cache.getOrLogin(first, () -> "first-session");
        cache.getOrLogin(second, () -> "second-session");

        cache.invalidateAccount(accountId);

        assertThat(cache.getOrLogin(first, () -> "first-fresh-session")).isEqualTo("first-fresh-session");
        assertThat(cache.getOrLogin(second, () -> "wrong")).isEqualTo("second-session");
    }

    @Test void rejectedSessionInvalidationCannotRemoveANewerReplacement() {
        EInvoiceProviderAuthentication authentication = authentication(organizationId, accountId, 1);
        cache.put(authentication, "replacement-session");

        cache.invalidate(authentication, "older-rejected-session");

        assertThat(cache.getOrLogin(authentication, () -> "wrong")).isEqualTo("replacement-session");
    }

    @Test void expiredSessionIsReplaced() {
        AtomicInteger loginCalls = new AtomicInteger();
        EInvoiceProviderAuthentication authentication = authentication(organizationId, accountId, 1);
        cache.getOrLogin(authentication, () -> "session-" + loginCalls.incrementAndGet());
        clock.advance(properties.getSessionTtl().plusMinutes(1));

        assertThat(cache.getOrLogin(authentication, () -> "session-" + loginCalls.incrementAndGet()))
                .isEqualTo("session-2");
    }

    @Test void concurrentSameAccountMissesUseOneLogin() throws Exception {
        EInvoiceProviderAuthentication authentication = authentication(organizationId, accountId, 1);
        AtomicInteger loginCalls = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Future<String>> futures = java.util.stream.IntStream.range(0, 8)
                    .mapToObj(index -> executor.submit(() -> {
                        assertThat(start.await(2, TimeUnit.SECONDS)).isTrue();
                        return cache.getOrLogin(authentication, () -> {
                            loginCalls.incrementAndGet();
                            return "shared-session";
                        });
                    })).toList();
            start.countDown();

            for (Future<String> future : futures) {
                assertThat(future.get(2, TimeUnit.SECONDS)).isEqualTo("shared-session");
            }
            assertThat(loginCalls.get()).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test void concurrentDifferentAccountsWithSameUsernameLoginIndependently() throws Exception {
        EInvoiceProviderAuthentication first = authentication(organizationId, accountId, 1);
        EInvoiceProviderAuthentication second = authentication(organizationId, UUID.randomUUID(), 1);
        CountDownLatch loginsEntered = new CountDownLatch(2);
        CountDownLatch releaseLogins = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<String> firstFuture = executor.submit(() -> cache.getOrLogin(first,
                    () -> blockingLogin(loginsEntered, releaseLogins, "first-session")));
            Future<String> secondFuture = executor.submit(() -> cache.getOrLogin(second,
                    () -> blockingLogin(loginsEntered, releaseLogins, "second-session")));

            assertThat(loginsEntered.await(2, TimeUnit.SECONDS)).isTrue();
            releaseLogins.countDown();
            assertThat(firstFuture.get(2, TimeUnit.SECONDS)).isEqualTo("first-session");
            assertThat(secondFuture.get(2, TimeUnit.SECONDS)).isEqualTo("second-session");
        } finally {
            releaseLogins.countDown();
            executor.shutdownNow();
        }
    }

    private static String blockingLogin(CountDownLatch entered, CountDownLatch release, String sessionId) {
        entered.countDown();
        try {
            if (!release.await(2, TimeUnit.SECONDS)) throw new AssertionError("Login release timed out");
            return sessionId;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError(exception);
        }
    }

    private static EInvoiceProviderAuthentication authentication(UUID organizationId, UUID accountId,
                                                                  long credentialVersion) {
        return new EInvoiceProviderAuthentication(organizationId, accountId, credentialVersion,
                new EInvoiceCredentials("shared-user", "password"));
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
