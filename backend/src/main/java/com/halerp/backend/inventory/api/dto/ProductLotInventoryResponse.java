package com.halerp.backend.inventory.api.dto;

import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.inventory.domain.LotOriginType;
import com.halerp.backend.inventory.domain.LotAcquisitionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ProductLotInventoryResponse(
        UUID lotId, String lotNumber, UUID productId, UUID branchId,
        UUID goodsReceiptId, UUID goodsReceiptItemId,
        UUID consignmentReceiptId, UUID consignmentReceiptItemId,
        LotOriginType originType, LotAcquisitionType acquisitionType, UUID stockAdjustmentId,
        UUID stockTransferId, UUID sourceLotId,
        UUID openingInventoryId, boolean openingCostKnown,
        UnitOfMeasure unit,
        Instant receivedAt, boolean active, BigDecimal totalReceived,
        BigDecimal totalOutgoing, BigDecimal remainingQuantity
) {}
