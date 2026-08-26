package com.halerp.backend.receiving.api.dto;

import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.math.BigDecimal;
import java.util.UUID;

public record GoodsReceiptItemResponse(
        UUID id, UUID productId, BigDecimal quantity, UnitOfMeasure unit,
        BigDecimal unitWeightKg, BigDecimal grossWeightKg, BigDecimal tareWeightKg,
        BigDecimal netWeightKg, BigDecimal unitCost, String notes
) {}
