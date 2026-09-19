package com.halerp.backend.commercial.api.dto;

import com.halerp.backend.shared.validation.*;

import com.halerp.backend.commercial.domain.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateCommercialChargeDefinitionRequest(
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 150) @SafeText String name,
        @NotNull CommercialChargeType chargeType,
        @NotNull CommercialCalculationType calculationType,
        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 5, fraction = 4) BigDecimal ratePercent,
        @DecimalMin(value = "0", inclusive = false) @DecimalMax("1000000000") @Digits(integer = 17, fraction = 2) BigDecimal fixedAmount,
        @NotNull CommercialTransactionType transactionType,
        @NotNull CommercialEffect effect,
        @NotNull CommercialBaseType baseType,
        @NotNull Boolean autoApply,
        @NotNull LocalDate effectiveFrom,
        LocalDate effectiveTo
) {}
