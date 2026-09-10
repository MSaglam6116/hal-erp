package com.halerp.backend.platform.api.dto;

import com.halerp.backend.platform.domain.*;
import com.halerp.backend.subscription.domain.SubscriptionDurationUnit;
import java.time.Instant;
import java.util.UUID;

public record PlatformProductResponse(UUID id, String sku, String productFamily, String name,
        String shortDescription, String longDescription, PlatformProductStatus status, boolean visible,
        int sortOrder, Integer durationValue, SubscriptionDurationUnit durationUnit, Integer durationMonths,
        Instant firstSoldAt, Instant createdAt, Instant updatedAt,
        long version, boolean deletable, PlatformPriceResponse currentPrice) {
    public static PlatformProductResponse from(PlatformProduct p, PlatformProductPrice price) {
        return new PlatformProductResponse(p.getId(), p.getSku(), p.getProductFamily(), p.getName(),
                p.getShortDescription(), p.getLongDescription(), p.getStatus(), p.isVisible(), p.getSortOrder(),
                p.getDurationValue(), p.getDurationUnit(), p.getDurationMonths(), p.getFirstSoldAt(),
                p.getCreatedAt(), p.getUpdatedAt(), p.getVersion(), p.isDeletable(),
                price == null ? null : PlatformPriceResponse.from(price));
    }
}
