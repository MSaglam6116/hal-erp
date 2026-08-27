package com.halerp.backend.inventory.persistence;

import com.halerp.backend.shared.domain.UnitOfMeasure;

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
    UnitOfMeasure getUnit();
    Instant getReceivedAt();
    boolean getActive();
    BigDecimal getTotalReceived();
    BigDecimal getTotalOutgoing();
    BigDecimal getRemainingQuantity();
}
