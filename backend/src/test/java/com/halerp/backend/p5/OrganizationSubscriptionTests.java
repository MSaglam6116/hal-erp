package com.halerp.backend.p5;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.subscription.domain.OrganizationSubscription;
import com.halerp.backend.subscription.domain.SubscriptionAccessStatus;
import com.halerp.backend.subscription.domain.SubscriptionStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;

class OrganizationSubscriptionTests {
    private static final Instant STARTS_AT = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant ENDS_AT = Instant.parse("2026-02-01T00:00:00Z");
    private final Organization organization = new Organization("HAL Test", "HAL-TEST");
    private final PlatformUser actor = mock(PlatformUser.class);

    @Test
    void expirationBoundaryIsExclusiveBeforeEndAndExpiredAtEnd() {
        OrganizationSubscription subscription = subscription();

        assertThat(subscription.accessStatusAt(ENDS_AT.minusNanos(1)))
                .isEqualTo(SubscriptionAccessStatus.ACTIVE);
        assertThat(subscription.accessStatusAt(ENDS_AT))
                .isEqualTo(SubscriptionAccessStatus.EXPIRED);
        assertThat(subscription.accessStatusAt(ENDS_AT.plusNanos(1)))
                .isEqualTo(SubscriptionAccessStatus.EXPIRED);
    }

    @Test
    void activeSubscriptionCanBeSuspendedAndReactivatedBeforeExpiry() {
        OrganizationSubscription subscription = subscription();
        Instant suspendedAt = Instant.parse("2026-01-15T00:00:00Z");
        Instant reactivatedAt = suspendedAt.plusSeconds(60);

        subscription.suspend(actor, suspendedAt);

        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.SUSPENDED);
        assertThat(subscription.accessStatusAt(suspendedAt)).isEqualTo(SubscriptionAccessStatus.SUSPENDED);
        assertThat(subscription.getSuspendedAt()).isEqualTo(suspendedAt);
        assertThat(subscription.getSuspendedBy()).isSameAs(actor);

        subscription.reactivate(actor, reactivatedAt);

        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(subscription.accessStatusAt(reactivatedAt)).isEqualTo(SubscriptionAccessStatus.ACTIVE);
        assertThat(subscription.getSuspendedAt()).isNull();
        assertThat(subscription.getSuspendedBy()).isNull();
    }

    @Test
    void expiredSuspensionMustBeExtendedBeforeReactivation() {
        OrganizationSubscription subscription = subscription();
        subscription.suspend(actor, ENDS_AT.minusSeconds(60));

        assertThat(subscription.accessStatusAt(ENDS_AT)).isEqualTo(SubscriptionAccessStatus.SUSPENDED);
        assertThatThrownBy(() -> subscription.reactivate(actor, ENDS_AT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("extended before reactivation");

        Instant extendedUntil = ENDS_AT.plusSeconds(3600);
        subscription.extend(extendedUntil, actor, ENDS_AT);
        subscription.reactivate(actor, ENDS_AT);

        assertThat(subscription.getEndsAt()).isEqualTo(extendedUntil);
        assertThat(subscription.getLastExtendedAt()).isEqualTo(ENDS_AT);
        assertThat(subscription.getLastExtendedBy()).isSameAs(actor);
        assertThat(subscription.accessStatusAt(ENDS_AT)).isEqualTo(SubscriptionAccessStatus.ACTIVE);
    }

    @Test
    void extensionRestoresExpiredActiveSubscriptionAndRequiresARealFutureExtension() {
        OrganizationSubscription subscription = subscription();

        assertThatThrownBy(() -> subscription.extend(ENDS_AT, actor, ENDS_AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> subscription.extend(ENDS_AT.plusSeconds(1), actor, ENDS_AT.plusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);

        Instant extendedUntil = ENDS_AT.plusSeconds(3600);
        subscription.extend(extendedUntil, actor, ENDS_AT);

        assertThat(subscription.accessStatusAt(ENDS_AT)).isEqualTo(SubscriptionAccessStatus.ACTIVE);
        assertThat(subscription.getEndsAt()).isEqualTo(extendedUntil);
    }

    @Test
    void perpetualSubscriptionCanReceiveAnAuditableFiniteExpiration() {
        OrganizationSubscription subscription = subscription();
        // Model the existing perpetual state retained by the V28 migration.
        org.springframework.test.util.ReflectionTestUtils.setField(subscription, "endsAt", null);
        Instant expiration = ENDS_AT.plusSeconds(3600);

        subscription.extend(expiration, actor, ENDS_AT);

        assertThat(subscription.getEndsAt()).isEqualTo(expiration);
        assertThat(subscription.getLastExtendedAt()).isEqualTo(ENDS_AT);
        assertThat(subscription.getLastExtendedBy()).isSameAs(actor);
    }

    @Test
    void cancellationIsTerminalAndTakesPrecedenceOverExpiration() {
        OrganizationSubscription subscription = subscription();
        Instant cancelledAt = ENDS_AT.minusSeconds(30);

        subscription.cancel(actor, cancelledAt);

        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.CANCELLED);
        assertThat(subscription.accessStatusAt(ENDS_AT.plusSeconds(1)))
                .isEqualTo(SubscriptionAccessStatus.CANCELLED);
        assertThat(subscription.getCancelledAt()).isEqualTo(cancelledAt);
        assertThat(subscription.getCancelledBy()).isSameAs(actor);
        assertThatThrownBy(() -> subscription.extend(ENDS_AT.plusSeconds(3600), actor, ENDS_AT))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> subscription.suspend(actor, ENDS_AT))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> subscription.reactivate(actor, ENDS_AT))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> subscription.cancel(actor, ENDS_AT))
                .isInstanceOf(IllegalStateException.class);
    }

    private OrganizationSubscription subscription() {
        var product = new com.halerp.backend.platform.domain.PlatformProduct("TEST", "Test ERP", null, null, 1, 1, true, null, STARTS_AT);
        org.springframework.test.util.ReflectionTestUtils.setField(product, "id", java.util.UUID.randomUUID());
        var price = new com.halerp.backend.platform.domain.PlatformProductPrice(product.getId(), java.math.BigDecimal.ZERO,
                java.math.BigDecimal.ZERO, "TRY", java.time.LocalDate.of(2026, 1, 1), null, null, STARTS_AT);
        org.springframework.test.util.ReflectionTestUtils.setField(price, "id", java.util.UUID.randomUUID());
        return new OrganizationSubscription(organization, product, price, STARTS_AT, STARTS_AT);
    }
}
