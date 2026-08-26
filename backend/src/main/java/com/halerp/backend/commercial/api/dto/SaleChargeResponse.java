package com.halerp.backend.commercial.api.dto;

import com.halerp.backend.commercial.domain.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SaleChargeResponse(
        UUID id, UUID chargeDefinitionId, String chargeCode, String chargeName,
        CommercialChargeType chargeType, CommercialCalculationType calculationType,
        BigDecimal ratePercent, BigDecimal fixedAmount, BigDecimal baseAmount,
        BigDecimal amount, Instant createdAt
) {}
