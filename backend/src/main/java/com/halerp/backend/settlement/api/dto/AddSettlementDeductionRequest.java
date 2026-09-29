package com.halerp.backend.settlement.api.dto;

import com.halerp.backend.settlement.domain.SettlementDeductionCategory;
import com.halerp.backend.shared.validation.SafeText;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AddSettlementDeductionRequest(@NotNull SettlementDeductionCategory category,
        @NotBlank @Size(max = 500) @SafeText String description,
        @NotNull @DecimalMin(value = "0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount) {}
