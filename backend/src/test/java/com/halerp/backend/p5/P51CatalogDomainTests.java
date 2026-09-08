package com.halerp.backend.p5;

import com.halerp.backend.platform.domain.*;
import com.halerp.backend.platform.application.PlatformCatalogService;
import com.halerp.backend.subscription.application.SubscriptionService;
import com.halerp.backend.subscription.domain.OrganizationSubscription;
import com.halerp.backend.organization.domain.Organization;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class P51CatalogDomainTests {
    private final Instant now = Instant.parse("2026-09-07T09:00:00Z");
    private final UUID actor = UUID.randomUUID();
    private PlatformProduct product() {
        var product = new PlatformProduct(" yearly ", "ERP Annual", null, null, 12, 1, true, actor, now);
        ReflectionTestUtils.setField(product, "id", UUID.randomUUID()); return product;
    }
    private PlatformProductPrice price(PlatformProduct product) {
        var price = new PlatformProductPrice(product.getId(), new BigDecimal("21600.00"), new BigDecimal("20"),
                "TRY", LocalDate.of(2026, 9, 7), null, actor, now);
        ReflectionTestUtils.setField(price, "id", UUID.randomUUID()); return price;
    }
    @Test void productCreationNormalizesSkuAndStartsAsDraft() {
        var p = product(); assertThat(p.getSku()).isEqualTo("YEARLY"); assertThat(p.getStatus()).isEqualTo(PlatformProductStatus.DRAFT); assertThat(p.isDeletable()).isTrue();
    }
    @Test void durationAndAmountsAreValidated() {
        assertThatThrownBy(() -> new PlatformProduct("A", "ERP", null, null, 0, 1, true, actor, now)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PlatformProductPrice(UUID.randomUUID(), new BigDecimal("-1"), BigDecimal.ZERO, "TRY", LocalDate.now(), null, actor, now)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PlatformProductPrice(UUID.randomUUID(), BigDecimal.ZERO, new BigDecimal("101"), "TRY", LocalDate.now(), null, actor, now)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void soldProductIsNeverDeletableAndFirstSaleIsStable() {
        var p = product(); p.changeStatus(PlatformProductStatus.ACTIVE, actor, now); p.markSold(now); p.markSold(now.plusSeconds(50));
        assertThat(p.getFirstSoldAt()).isEqualTo(now); assertThat(p.isDeletable()).isFalse();
        assertThatThrownBy(() -> p.removeDraft(actor, now)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> p.update("CHANGED", "ERP", null, null, 12, 1, true, actor, now)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> p.update(p.getSku(), "ERP", null, null, 24, 1, true, actor, now)).isInstanceOf(IllegalStateException.class);
    }
    @Test void lifecycleAndArchiveAreEnforced() {
        var p = product(); p.changeStatus(PlatformProductStatus.ACTIVE, actor, now); p.changeStatus(PlatformProductStatus.INACTIVE, actor, now);
        assertThatThrownBy(() -> p.markSold(now)).isInstanceOf(IllegalStateException.class);
        p.changeStatus(PlatformProductStatus.ARCHIVED, actor, now);
        assertThat(p.isVisible()).isFalse(); assertThatThrownBy(() -> p.changeStatus(PlatformProductStatus.ACTIVE, actor, now)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> p.update(p.getSku(), "Edited", null, null, 12, 1, true, actor, now)).isInstanceOf(IllegalStateException.class);
    }
    @Test void unusedDraftRemovalPreservesObjectAndPreventsReuse() {
        var p = product(); p.removeDraft(actor, now); assertThat(p.getId()).isNotNull(); assertThat(p.isDeletable()).isFalse();
        assertThatThrownBy(p::requireMutable).isInstanceOf(IllegalStateException.class);
    }
    @Test void effectivePriceUsesHalfOpenPeriodsAndClosingPreservesAmount() {
        var price = price(product()); var until = LocalDate.of(2026, 10, 1);
        assertThat(price.effectiveOn(LocalDate.of(2026, 9, 6))).isFalse();
        price.closeAt(until); assertThat(price.effectiveOn(until.minusDays(1))).isTrue(); assertThat(price.effectiveOn(until)).isFalse();
        assertThat(price.overlaps(until, null)).isFalse(); assertThat(price.overlaps(until.minusDays(1), null)).isTrue();
        assertThat(price.getNetAmount()).isEqualByComparingTo("21600"); assertThat(price.grossAmount()).isEqualByComparingTo("25920");
        assertThatThrownBy(() -> price.closeAt(until.plusDays(1))).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void subscriptionSnapshotsSurviveMetadataChangesAndMonthCalculationHandlesLeapYears() {
        var p = product(); var price = price(p); p.changeStatus(PlatformProductStatus.ACTIVE, actor, now); p.markSold(now);
        var s = new OrganizationSubscription(new Organization("Org", "ORG"), p, price, now, now);
        p.update(p.getSku(), "Renamed", "Description", null, 12, 2, true, actor, now);
        assertThat(s.getProductNameSnapshot()).isEqualTo("ERP Annual"); assertThat(s.getAgreedNetAmount()).isEqualByComparingTo("21600");
        assertThat(s.getEndsAt()).isEqualTo(Instant.parse("2027-09-07T09:00:00Z"));
        assertThat(PlatformCatalogService.endAt(Instant.parse("2024-02-29T09:00:00Z"), 12)).isEqualTo(Instant.parse("2025-02-28T09:00:00Z"));
    }
    @Test void expirationPresentationUsesDerivedThresholds() {
        var p = product(); var s = new OrganizationSubscription(new Organization("Org", "ORG"), p, price(p), now, now);
        assertThat(SubscriptionService.expirationState(s, s.getEndsAt().minus(Duration.ofDays(31)))).isEqualTo("ACTIVE");
        assertThat(SubscriptionService.expirationState(s, s.getEndsAt().minus(Duration.ofDays(30)))).isEqualTo("EXPIRING_SOON");
        assertThat(SubscriptionService.expirationState(s, s.getEndsAt().minus(Duration.ofDays(7)))).isEqualTo("CRITICAL");
        assertThat(SubscriptionService.expirationState(s, s.getEndsAt())).isEqualTo("EXPIRED");
    }
}
