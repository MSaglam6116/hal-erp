package com.halerp.backend.inventory.api.dto;

import com.halerp.backend.inventory.domain.InventoryMovementType;
import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record InventoryMovementResponse(
        UUID id,
        UUID branchId,
        String branchCode,
        String branchName,
        UUID productId,
        String productCode,
        String productName,
        UUID lotId,
        String lotNumber,
        InventoryMovementType movementType,
        BigDecimal quantity,
        UnitOfMeasure unit,
        Instant occurredAt,
        Instant createdAt,
        String referenceType,
        UUID referenceId,
        String sourceType,
        UUID sourceId,
        String sourceNumber
) {}
