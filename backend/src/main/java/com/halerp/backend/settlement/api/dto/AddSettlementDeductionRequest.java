package com.halerp.backend.settlement.api.dto;

import com.halerp.backend.settlement.domain.SettlementDeductionCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AddSettlementDeductionRequest(@NotNull SettlementDeductionCategory category,
        @NotBlank @Size(max = 500) String description, @NotNull @DecimalMin(value = "0.01") BigDecimal amount) {}
