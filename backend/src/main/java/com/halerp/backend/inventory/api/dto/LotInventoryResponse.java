package com.halerp.backend.inventory.api.dto;

import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.inventory.domain.LotOriginType;
import com.halerp.backend.inventory.domain.LotAcquisitionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LotInventoryResponse(
        UUID lotId, String lotNumber, UUID organizationId, UUID companyId, UUID branchId,
        UUID producerId, UUID productId, UUID goodsReceiptId, UUID goodsReceiptItemId,
        UUID consignmentReceiptId, UUID consignmentReceiptItemId,
        LotOriginType originType, LotAcquisitionType acquisitionType, UUID stockAdjustmentId,
        UUID stockTransferId, UUID sourceLotId, String stockTransferNumber,
        UUID openingInventoryId, boolean openingCostKnown,
        String transferSourceBranchCode, String transferDestinationBranchCode, String sourceLotNumber,
        UnitOfMeasure unit, Instant receivedAt, boolean active,
        BigDecimal totalReceived, BigDecimal totalOutgoing, BigDecimal remainingQuantity
) {}
