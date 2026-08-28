package com.halerp.backend.commercial.api.dto;

import com.halerp.backend.commercial.domain.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record SelectedManualCommercialRuleResponse(
        UUID id,String code,String name,CommercialChargeType chargeType,
        CommercialCalculationType calculationType,CommercialEffect effect,CommercialBaseType baseType,
        BigDecimal ratePercent,BigDecimal fixedAmount,LocalDate effectiveFrom,LocalDate effectiveTo,
        boolean active,boolean currentlyValid,String invalidReason){}
