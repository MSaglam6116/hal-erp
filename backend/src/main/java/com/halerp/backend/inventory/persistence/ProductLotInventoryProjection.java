package com.halerp.backend.inventory.persistence;

import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.inventory.domain.LotOriginType;
import com.halerp.backend.inventory.domain.LotAcquisitionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public interface ProductLotInventoryProjection {
    UUID getLotId();
    String getLotNumber();
    UUID getProductId();
    UUID getBranchId();
    UUID getGoodsReceiptId();
    UUID getGoodsReceiptItemId();
    UUID getConsignmentReceiptId();
    UUID getConsignmentReceiptItemId();
    LotOriginType getOriginType();
    LotAcquisitionType getAcquisitionType();
    UUID getStockAdjustmentId();
    UUID getStockTransferId();
    UUID getSourceLotId();
    UUID getOpeningInventoryId();
    boolean getOpeningCostKnown();
    UnitOfMeasure getUnit();
    Instant getReceivedAt();
    boolean getActive();
    BigDecimal getTotalReceived();
    BigDecimal getTotalOutgoing();
    BigDecimal getRemainingQuantity();
}
