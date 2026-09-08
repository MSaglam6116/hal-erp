package com.halerp.backend.inventory.api.dto;
import com.halerp.backend.inventory.domain.StockAdjustmentType;
import com.halerp.backend.inventory.domain.StockAdjustmentStatus;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
public record StockAdjustmentResponse(UUID id, String businessNumber, UUID branchId, String branchCode, String branchName,
        UUID productId, String productCode, String productName, StockAdjustmentType type,
        StockAdjustmentStatus status,
        BigDecimal quantity, UnitOfMeasure unit, String reason, String notes,
        UUID createdByUserId, String createdByUsername, Instant createdAt,
        List<StockAdjustmentAllocationResponse> allocations) {}
