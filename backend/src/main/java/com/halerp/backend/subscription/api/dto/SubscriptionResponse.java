package com.halerp.backend.subscription.api.dto;

import com.halerp.backend.subscription.domain.SubscriptionAccessStatus;
import com.halerp.backend.subscription.domain.SubscriptionDurationUnit;
import com.halerp.backend.subscription.domain.SubscriptionStatus;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.UUID;

public record SubscriptionResponse(
        UUID id, UUID organizationId, String organizationCode, String organizationName,
        String planCode, SubscriptionStatus configuredStatus, SubscriptionAccessStatus status,
        Instant startsAt, Instant endsAt, Instant lastExtendedAt, Instant suspendedAt, Instant cancelledAt,
        boolean usable, String blockedReason, Instant createdAt, Instant updatedAt,
        UUID productId, String productSku, String productName, Integer durationValue,
        SubscriptionDurationUnit durationUnit, Integer durationMonths,
        UUID priceId, BigDecimal agreedNetAmount, BigDecimal agreedVatRate, BigDecimal agreedGrossAmount,
        String currency, boolean organizationActive, Long remainingDays, String expirationState
) {}
