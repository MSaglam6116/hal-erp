package com.halerp.backend.consignment.api.dto;

import com.halerp.backend.shared.domain.UnitOfMeasure;
import java.math.BigDecimal;
import java.util.UUID;

public record ConsignmentReceiptItemResponse(
        UUID id, UUID productId, BigDecimal quantity, UnitOfMeasure unit,
        BigDecimal unitWeightKg, BigDecimal grossWeightKg, BigDecimal tareWeightKg,
        BigDecimal netWeightKg, String notes
) {}
