package com.halerp.backend.subscription.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record TenantSubscriptionPriceResponse(
        UUID id, BigDecimal netAmount, BigDecimal vatRate, BigDecimal grossAmount,
        String currency, LocalDate validFrom, LocalDate validUntil
) {}
