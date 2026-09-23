package com.halerp.backend.settlement.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record UpdateProducerSettlementDraftRequest(@NotNull LocalDate cutoffDate,
        BigDecimal commissionRatePercent, BigDecimal commissionFixedAmount, @Size(max = 1000) String notes) {}
