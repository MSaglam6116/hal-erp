package com.halerp.backend.platform.api.dto;

import com.halerp.backend.shared.validation.*;

import com.halerp.backend.subscription.domain.SubscriptionDurationUnit;
import jakarta.validation.constraints.*;

public record PlatformProductRequest(
        @NotBlank @Size(max = 50) String sku, @NotBlank @Size(max = 150) @SafeText String name,
        @Size(max = 500) @SafeText String shortDescription, @Size(max = 10000) @SafeText String longDescription,
        @Min(1) @Max(3650) Integer durationValue, SubscriptionDurationUnit durationUnit,
        @Min(1) @Max(120) Integer durationMonths,
        @Min(0) int sortOrder, boolean visible, @PositiveOrZero Long version) {
    public PlatformProductRequest(String sku, String name, String shortDescription, String longDescription,
                                  Integer durationValue, SubscriptionDurationUnit durationUnit,
                                  int sortOrder, boolean visible, Long version) {
        this(sku, name, shortDescription, longDescription, durationValue, durationUnit, null,
                sortOrder, visible, version);
    }

    public PlatformProductRequest(String sku, String name, String shortDescription, String longDescription,
                                  Integer durationMonths, int sortOrder, boolean visible, Long version) {
        this(sku, name, shortDescription, longDescription, null, null, durationMonths,
                sortOrder, visible, version);
    }

    @AssertTrue(message = "Süre değeri ve birimi birlikte gönderilmelidir.")
    public boolean isDurationValid() {
        return durationMonths != null ? durationValue == null && durationUnit == null
                : durationValue != null && durationUnit != null;
    }

    public int effectiveDurationValue() {
        if (!isDurationValid()) throw new IllegalArgumentException("Süre değeri ve birimi birlikte gönderilmelidir.");
        return durationMonths != null ? durationMonths : durationValue;
    }

    public SubscriptionDurationUnit effectiveDurationUnit() {
        if (!isDurationValid()) throw new IllegalArgumentException("Süre değeri ve birimi birlikte gönderilmelidir.");
        return durationMonths != null ? SubscriptionDurationUnit.MONTHS : durationUnit;
    }
}
