package com.halerp.backend.consignment.api.dto;

import com.halerp.backend.receiving.application.InboundReceiptItemData;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.validation.SafeText;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.UUID;

public record ConsignmentReceiptItemRequest(
        @NotNull UUID productId,
        @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("1000000")
        @Digits(integer = 16, fraction = 3) BigDecimal quantity,
        @NotNull UnitOfMeasure unit,
        @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 16, fraction = 3) BigDecimal unitWeightKg,
        @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 16, fraction = 3) BigDecimal grossWeightKg,
        @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 16, fraction = 3) BigDecimal tareWeightKg,
        @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 16, fraction = 3) BigDecimal netWeightKg,
        @Size(max = 500) @SafeText String notes
) implements InboundReceiptItemData {}
