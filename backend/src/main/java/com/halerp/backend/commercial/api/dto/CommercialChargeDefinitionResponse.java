package com.halerp.backend.commercial.api.dto;

import com.halerp.backend.commercial.domain.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CommercialChargeDefinitionResponse(
        UUID id, UUID organizationId, String code, String name, CommercialChargeType chargeType,
        CommercialCalculationType calculationType, BigDecimal ratePercent, BigDecimal fixedAmount,
        boolean active, Instant createdAt, Instant updatedAt
) {}
