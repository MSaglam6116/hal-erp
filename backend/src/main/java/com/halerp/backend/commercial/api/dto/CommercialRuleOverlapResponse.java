package com.halerp.backend.commercial.api.dto;

import com.halerp.backend.commercial.domain.*;
import java.time.LocalDate;
import java.util.UUID;

public record CommercialRuleOverlapResponse(
        UUID id, String code, String name, CommercialTransactionType transactionType,
        CommercialChargeType chargeType, CommercialEffect effect, CommercialBaseType baseType,
        Boolean autoApply, LocalDate effectiveFrom, LocalDate effectiveTo, boolean active
) {}
