package com.halerp.backend.subscription.domain;

import java.time.Instant;
import java.time.ZoneId;

/** Commercial months follow the Turkish business calendar, including month-end clipping. */
public final class SubscriptionPeriod {
    public static final ZoneId BUSINESS_ZONE = ZoneId.of("Europe/Istanbul");
    private SubscriptionPeriod() {}
    public static Instant endAt(Instant startsAt, int months) {
        return startsAt.atZone(BUSINESS_ZONE).plusMonths(months).toInstant();
    }
}
