package com.halerp.backend.commercial.api.dto;

import com.halerp.backend.commercial.domain.CommercialTransactionType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CommercialRulePreviewResponse(
        CommercialTransactionType transactionType, LocalDate transactionDate, BigDecimal baseAmount,
        List<CommercialRulePreviewItemResponse> matchingRules, BigDecimal automaticCommercialAdjustment,
        BigDecimal manualCommercialAdjustment, BigDecimal totalCommercialAdjustment, BigDecimal calculatedTotal
) {}
