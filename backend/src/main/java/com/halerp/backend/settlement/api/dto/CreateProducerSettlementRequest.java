package com.halerp.backend.settlement.api.dto;

import com.halerp.backend.shared.validation.SafeText;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreateProducerSettlementRequest(@NotNull UUID producerId, @NotNull LocalDate cutoffDate,
        @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 4) BigDecimal commissionRatePercent,
        @DecimalMin("0") @Digits(integer = 17, fraction = 2) BigDecimal commissionFixedAmount,
        @Size(max = 1000) @SafeText String notes) {}
