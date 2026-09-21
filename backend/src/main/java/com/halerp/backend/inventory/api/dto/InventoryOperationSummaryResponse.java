package com.halerp.backend.inventory.api.dto;

import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.math.BigDecimal;
import java.util.UUID;

public record InventoryOperationSummaryResponse(
        UUID productId, String productCode, String productName, UnitOfMeasure unit,
        BigDecimal openingStock, BigDecimal received, BigDecimal goodsReceiptReversed,
        BigDecimal consignmentReceived, BigDecimal consignmentReceiptReversed,
        BigDecimal sold, BigDecimal saleReturned,
        BigDecimal adjustmentIn, BigDecimal adjustmentOut, BigDecimal waste,
        BigDecimal adjustmentInReversed, BigDecimal adjustmentOutReversed, BigDecimal wasteReversed,
        BigDecimal transferIn, BigDecimal transferOut,
        BigDecimal transferInReversed, BigDecimal transferOutReversed,
        BigDecimal openingInventory, BigDecimal openingInventoryReversed,
        BigDecimal periodNetMovement, BigDecimal closingStock, BigDecimal currentStock) {
}
