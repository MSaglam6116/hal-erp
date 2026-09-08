package com.halerp.backend.inventory.api.dto;
import com.halerp.backend.inventory.domain.StockAdjustmentType;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.UUID;
public record CreateStockAdjustmentRequest(
        @NotNull UUID productId,
        @NotNull StockAdjustmentType type,
        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 16, fraction = 3) BigDecimal quantity,
        @NotNull UnitOfMeasure unit,
        @NotBlank @Size(max = 500) String reason,
        @Size(max = 1000) String notes) implements com.halerp.backend.businessnumber.api.ServerNumberedRequest {}
