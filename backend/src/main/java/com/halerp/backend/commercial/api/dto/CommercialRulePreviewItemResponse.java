package com.halerp.backend.commercial.api.dto;

import com.halerp.backend.commercial.domain.*;
import java.math.BigDecimal;
import java.util.UUID;

public record CommercialRulePreviewItemResponse(
        UUID ruleId, String code, String name, CommercialChargeType chargeType,
        CommercialCalculationType calculationType, CommercialEffect effect, CommercialBaseType baseType,
        BigDecimal ratePercent, BigDecimal fixedAmount, boolean autoApply,
        BigDecimal baseAmount, BigDecimal amount, BigDecimal signedAmount
) {}
