package com.halerp.backend.settlement.api.dto;

import com.halerp.backend.settlement.domain.SettlementDeduction;
import com.halerp.backend.settlement.domain.SettlementDeductionCategory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SettlementDeductionResponse(UUID id, SettlementDeductionCategory category, String description,
        BigDecimal amount, Instant createdAt) {
    public static SettlementDeductionResponse from(SettlementDeduction deduction) {
        return new SettlementDeductionResponse(deduction.getId(), deduction.getCategory(), deduction.getDescription(),
                deduction.getAmount(), deduction.getCreatedAt());
    }
}
