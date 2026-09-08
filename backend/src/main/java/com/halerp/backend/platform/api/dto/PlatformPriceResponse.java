package com.halerp.backend.platform.api.dto;

import com.halerp.backend.platform.domain.PlatformProductPrice;
import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

public record PlatformPriceResponse(UUID id, UUID productId, BigDecimal netAmount, BigDecimal vatRate,
        BigDecimal grossAmount, String currency, LocalDate validFrom, LocalDate validUntil, Instant createdAt) {
    public static PlatformPriceResponse from(PlatformProductPrice p) {
        return new PlatformPriceResponse(p.getId(), p.getProductId(), p.getNetAmount(), p.getVatRate(),
                p.grossAmount(), p.getCurrency(), p.getValidFrom(), p.getValidUntil(), p.getCreatedAt());
    }
}
