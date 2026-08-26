package com.halerp.backend.inventory.api.dto;

import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LotInventoryResponse(
        UUID lotId, String lotNumber, UUID organizationId, UUID companyId, UUID branchId,
        UUID producerId, UUID productId, UUID goodsReceiptId, UUID goodsReceiptItemId,
        UnitOfMeasure unit, Instant receivedAt, boolean active,
        BigDecimal totalReceived, BigDecimal totalOutgoing, BigDecimal remainingQuantity
) {}
