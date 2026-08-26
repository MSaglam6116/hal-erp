package com.halerp.backend.commercial.api.dto;

import com.halerp.backend.commercial.domain.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CreateCommercialChargeDefinitionRequest(
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 150) String name,
        @NotNull CommercialChargeType chargeType,
        @NotNull CommercialCalculationType calculationType,
        @DecimalMin("0") @Digits(integer = 5, fraction = 4) BigDecimal ratePercent,
        @DecimalMin("0") @Digits(integer = 17, fraction = 2) BigDecimal fixedAmount
) {}
