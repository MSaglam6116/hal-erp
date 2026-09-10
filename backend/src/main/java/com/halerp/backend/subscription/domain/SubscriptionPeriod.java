package com.halerp.backend.subscription.domain;

import java.time.Instant;
import java.time.ZoneId;

/** Commercial months follow the Turkish business calendar, including month-end clipping. */
public final class SubscriptionPeriod {
    public static final ZoneId BUSINESS_ZONE = ZoneId.of("Europe/Istanbul");
    private SubscriptionPeriod() {}
    public static Instant endAt(Instant startsAt, int durationValue, SubscriptionDurationUnit durationUnit) {
        var start = startsAt.atZone(BUSINESS_ZONE);
        return switch (durationUnit) {
            case DAYS -> start.plusDays(durationValue).toInstant();
            case MONTHS -> start.plusMonths(durationValue).toInstant();
        };
    }
    public static Instant endAt(Instant startsAt, int months) {
        return endAt(startsAt, months, SubscriptionDurationUnit.MONTHS);
    }
}
