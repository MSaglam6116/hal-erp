package com.halerp.backend.receiving.api.dto;

import com.halerp.backend.shared.validation.*;

import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateGoodsReceiptItemRequest(
        @NotNull UUID productId,
        @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("1000000") @Digits(integer = 16, fraction = 3) BigDecimal quantity,
        @NotNull UnitOfMeasure unit,
        @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 16, fraction = 3) BigDecimal unitWeightKg,
        @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 16, fraction = 3) BigDecimal grossWeightKg,
        @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 16, fraction = 3) BigDecimal tareWeightKg,
        @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 16, fraction = 3) BigDecimal netWeightKg,
        @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 15, fraction = 4) BigDecimal unitCost,
        @Size(max = 500) @SafeText String notes
) implements com.halerp.backend.receiving.application.InboundReceiptItemData {}
