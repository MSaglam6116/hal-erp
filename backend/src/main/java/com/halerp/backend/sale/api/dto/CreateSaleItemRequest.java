package com.halerp.backend.sale.api.dto;

import com.halerp.backend.shared.validation.*;

import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateSaleItemRequest(
        @NotNull UUID productId,
        @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("1000000") @Digits(integer = 16, fraction = 3) BigDecimal quantity,
        @NotNull UnitOfMeasure unit,
        @NotNull @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 15, fraction = 4) BigDecimal unitPrice,
        @Size(max = 500) @SafeText String notes
) {}
