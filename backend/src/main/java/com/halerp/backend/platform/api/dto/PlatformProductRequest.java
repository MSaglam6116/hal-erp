package com.halerp.backend.platform.api.dto;

import jakarta.validation.constraints.*;

public record PlatformProductRequest(
        @NotBlank @Size(max = 50) String sku, @NotBlank @Size(max = 150) String name,
        @Size(max = 500) String shortDescription, @Size(max = 10000) String longDescription,
        @NotNull @Min(1) @Max(120) Integer durationMonths,
        @Min(0) int sortOrder, boolean visible, @PositiveOrZero Long version) {}
