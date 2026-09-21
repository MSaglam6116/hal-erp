package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.integration.contract.*;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;

class HksReadOnlyTransportTests {
    @Test void bildirimKaydetIsRejectedBeforeAnyNetworkExchange() {
        HksTransportProperties properties = new HksTransportProperties();
        properties.setEnabled(true);
        AtomicInteger networkRequests = new AtomicInteger();
        HksHttpExchange exchange = (endpoint, action, body, timeout) -> {
            networkRequests.incrementAndGet();
            return new HksTransportResponse(200, new byte[0], Duration.ZERO);
        };
        HksReadOnlyTransport transport = new HksReadOnlyTransport(properties, new HksOperationGuard(), exchange);

        assertThatThrownBy(() -> transport.send(HksOperation.BILDIRIM_KAYDET, new byte[0]))
                .isInstanceOf(HksOperationBlockedException.class);
        assertThat(networkRequests).hasValue(0);
    }

    @Test void deploymentMustExplicitlyEnableEvenAllowedReadTransport() {
        AtomicInteger networkRequests = new AtomicInteger();
        HksHttpExchange exchange = (endpoint, action, body, timeout) -> {
            networkRequests.incrementAndGet();
            return new HksTransportResponse(200, new byte[0], Duration.ZERO);
        };
        HksReadOnlyTransport transport = new HksReadOnlyTransport(new HksTransportProperties(),
                new HksOperationGuard(), exchange);
        assertThatThrownBy(() -> transport.send(HksOperation.BILDIRIM_TURLERI, new byte[0]))
                .isInstanceOfSatisfying(HksIntegrationException.class,
                        exception -> assertThat(exception.category()).isEqualTo(HksFailureCategory.TRANSPORT_DISABLED));
        assertThat(networkRequests).hasValue(0);
    }

    @Test void allowlistContainsAllAndOnlyTwentyThreeReviewedReads() {
        HksOperationGuard guard = new HksOperationGuard();
        assertThat(guard.allowedOperations()).hasSize(23).doesNotContain(HksOperation.BILDIRIM_KAYDET)
                .allMatch(HksOperation::phase2Allowed);
    }
}
