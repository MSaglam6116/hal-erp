package com.halerp.backend.subscription.api.dto;

import com.halerp.backend.subscription.domain.SubscriptionDurationUnit;

import java.util.UUID;

public record TenantSubscriptionProductResponse(
        UUID id, String sku, String name, String shortDescription, String longDescription,
        int durationValue, SubscriptionDurationUnit durationUnit,
        TenantSubscriptionPriceResponse currentPrice
) {}
