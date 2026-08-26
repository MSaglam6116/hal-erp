package com.halerp.backend.commercial.api.dto;

import com.halerp.backend.commercial.domain.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record CommercialChargeDefinitionResponse(
        UUID id, UUID organizationId, String code, String name, CommercialChargeType chargeType,
        CommercialCalculationType calculationType, BigDecimal ratePercent, BigDecimal fixedAmount,
        CommercialTransactionType transactionType, CommercialEffect effect, CommercialBaseType baseType,
        Boolean autoApply, LocalDate effectiveFrom, LocalDate effectiveTo,
        boolean active, Instant createdAt, Instant updatedAt
) {}
