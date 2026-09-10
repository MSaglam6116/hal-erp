package com.halerp.backend.subscription;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.platform.domain.PlatformProduct;
import com.halerp.backend.platform.domain.PlatformProductPrice;
import com.halerp.backend.subscription.application.SubscriptionService;
import com.halerp.backend.subscription.domain.OrganizationSubscription;
import com.halerp.backend.subscription.domain.SubscriptionDurationUnit;
import com.halerp.backend.subscription.domain.SubscriptionPeriod;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SubscriptionPeriodPhase2Tests {
    @Test
    void daysAndMonthsUseTheIstanbulBusinessCalendarAtMonthEnds() {
        Instant january31 = ZonedDateTime.parse("2028-01-31T13:45:00+03:00[Europe/Istanbul]").toInstant();
        Instant leapDay = ZonedDateTime.parse("2028-02-29T13:45:00+03:00[Europe/Istanbul]").toInstant();

        assertThat(SubscriptionPeriod.endAt(january31, 29, SubscriptionDurationUnit.DAYS)
                .atZone(SubscriptionPeriod.BUSINESS_ZONE))
                .isEqualTo(ZonedDateTime.parse("2028-02-29T13:45:00+03:00[Europe/Istanbul]"));
        assertThat(SubscriptionPeriod.endAt(january31, 1, SubscriptionDurationUnit.MONTHS)
                .atZone(SubscriptionPeriod.BUSINESS_ZONE))
                .isEqualTo(ZonedDateTime.parse("2028-02-29T13:45:00+03:00[Europe/Istanbul]"));
        assertThat(SubscriptionPeriod.endAt(leapDay, 12, SubscriptionDurationUnit.MONTHS)
                .atZone(SubscriptionPeriod.BUSINESS_ZONE))
                .isEqualTo(ZonedDateTime.parse("2029-02-28T13:45:00+03:00[Europe/Istanbul]"));
    }

    @Test
    void currentResponseUsesCommercialSnapshotsCalculatesGrossAndNeverReturnsNegativeRemainingDays() {
        Instant startsAt = ZonedDateTime.parse("2028-02-14T13:00:00+03:00[Europe/Istanbul]").toInstant();
        PlatformProduct product = product("DAY-2", "İki Günlük Paket", 2, SubscriptionDurationUnit.DAYS, startsAt);
        PlatformProductPrice price = price(product, "123.45", "20.00", startsAt);
        OrganizationSubscription subscription = new OrganizationSubscription(
                new Organization("Tenant A", "TENANT-A"), product, price, startsAt, startsAt);

        var active = SubscriptionService.response(subscription, startsAt.plusSeconds(1));
        var expired = SubscriptionService.response(subscription, subscription.getEndsAt().plusSeconds(1));

        assertThat(active.productId()).isEqualTo(product.getId());
        assertThat(active.productSku()).isEqualTo("DAY-2");
        assertThat(active.productName()).isEqualTo("İki Günlük Paket");
        assertThat(active.durationValue()).isEqualTo(2);
        assertThat(active.durationUnit()).isEqualTo(SubscriptionDurationUnit.DAYS);
        assertThat(active.durationMonths()).isNull();
        assertThat(active.agreedNetAmount()).isEqualByComparingTo("123.45");
        assertThat(active.agreedVatRate()).isEqualByComparingTo("20.00");
        assertThat(active.agreedGrossAmount()).isEqualByComparingTo("148.14");
        assertThat(active.remainingDays()).isNotNegative();
        assertThat(expired.remainingDays()).isZero();
    }

    @Test
    void subscriptionHistorySnapshotDoesNotFollowLaterCurrentPackageChanges() {
        Instant now = Instant.parse("2028-02-15T10:00:00Z");
        PlatformProduct product = product("MONTH-1", "Orijinal Paket", 1, SubscriptionDurationUnit.MONTHS, now);
        PlatformProductPrice price = price(product, "100.00", "20.00", now);
        OrganizationSubscription subscription = new OrganizationSubscription(
                new Organization("Tenant A", "TENANT-A"), product, price, now, now);

        product.update("MONTH-1", "Güncel Paket Adı", "Güncel açıklama", null,
                1, SubscriptionDurationUnit.MONTHS, 50, true, UUID.randomUUID(), now.plusSeconds(60));
        PlatformProductPrice laterPrice = price(product, "250.00", "10.00", now.plusSeconds(60));

        assertThat(product.getName()).isEqualTo("Güncel Paket Adı");
        assertThat(laterPrice.getNetAmount()).isEqualByComparingTo("250.00");
        assertThat(subscription.getProductNameSnapshot()).isEqualTo("Orijinal Paket");
        assertThat(subscription.getProductDurationValueSnapshot()).isEqualTo(1);
        assertThat(subscription.getProductDurationUnitSnapshot()).isEqualTo(SubscriptionDurationUnit.MONTHS);
        assertThat(subscription.getPriceId()).isEqualTo(price.getId());
        assertThat(subscription.getAgreedNetAmount()).isEqualByComparingTo("100.00");
        assertThat(subscription.historyState()).containsEntry("durationValue", 1)
                .containsEntry("durationUnit", SubscriptionDurationUnit.MONTHS)
                .containsEntry("netAmount", new BigDecimal("100.00"));
    }

    private static PlatformProduct product(String sku, String name, int durationValue,
                                           SubscriptionDurationUnit durationUnit, Instant now) {
        PlatformProduct product = new PlatformProduct(sku, name, null, null, durationValue, durationUnit,
                10, true, UUID.randomUUID(), now);
        ReflectionTestUtils.setField(product, "id", UUID.randomUUID());
        return product;
    }

    private static PlatformProductPrice price(PlatformProduct product, String net, String vat, Instant now) {
        PlatformProductPrice price = new PlatformProductPrice(product.getId(), new BigDecimal(net),
                new BigDecimal(vat), "TRY", LocalDate.ofInstant(now, SubscriptionPeriod.BUSINESS_ZONE),
                null, UUID.randomUUID(), now);
        ReflectionTestUtils.setField(price, "id", UUID.randomUUID());
        return price;
    }
}
