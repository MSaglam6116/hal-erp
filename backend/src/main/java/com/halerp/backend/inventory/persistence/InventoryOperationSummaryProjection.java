package com.halerp.backend.inventory.persistence;

import java.math.BigDecimal;
import java.util.UUID;

public interface InventoryOperationSummaryProjection {
    UUID getProductId();
    String getProductCode();
    String getProductName();
    String getUnit();
    BigDecimal getOpeningStock();
    BigDecimal getReceived();
    BigDecimal getGoodsReceiptReversed();
    BigDecimal getConsignmentReceived();
    BigDecimal getConsignmentReceiptReversed();
    BigDecimal getSold();
    BigDecimal getSaleReturned();
    BigDecimal getAdjustmentIn();
    BigDecimal getAdjustmentOut();
    BigDecimal getWaste();
    BigDecimal getAdjustmentInReversed();
    BigDecimal getAdjustmentOutReversed();
    BigDecimal getWasteReversed();
    BigDecimal getTransferIn();
    BigDecimal getTransferOut();
    BigDecimal getTransferInReversed();
    BigDecimal getTransferOutReversed();
    BigDecimal getOpeningInventory();
    BigDecimal getOpeningInventoryReversed();
    BigDecimal getPeriodNetMovement();
    BigDecimal getClosingStock();
    BigDecimal getCurrentStock();
}
