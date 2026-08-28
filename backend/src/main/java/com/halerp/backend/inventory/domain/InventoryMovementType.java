package com.halerp.backend.inventory.domain;

public enum InventoryMovementType {
    GOODS_RECEIPT,
    GOODS_RECEIPT_REVERSAL,
    SALE,
    SALE_RETURN,
    ADJUSTMENT_IN,
    ADJUSTMENT_OUT,
    WASTE,
    TRANSFER_IN,
    TRANSFER_OUT
}
