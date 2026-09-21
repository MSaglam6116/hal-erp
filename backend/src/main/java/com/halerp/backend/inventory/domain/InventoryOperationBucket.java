package com.halerp.backend.inventory.domain;

/** Operational presentation bucket for every immutable inventory ledger movement type. */
public enum InventoryOperationBucket {
    RECEIVED,
    GOODS_RECEIPT_REVERSED,
    CONSIGNMENT_RECEIVED,
    CONSIGNMENT_RECEIPT_REVERSED,
    SOLD,
    SALE_RETURNED,
    ADJUSTMENT_IN,
    ADJUSTMENT_OUT,
    WASTE,
    ADJUSTMENT_IN_REVERSED,
    ADJUSTMENT_OUT_REVERSED,
    WASTE_REVERSED,
    TRANSFER_IN,
    TRANSFER_OUT,
    TRANSFER_IN_REVERSED,
    TRANSFER_OUT_REVERSED,
    OPENING_INVENTORY,
    OPENING_INVENTORY_REVERSED;

    public static InventoryOperationBucket from(InventoryMovementType type) {
        return switch (type) {
            case GOODS_RECEIPT -> RECEIVED;
            case GOODS_RECEIPT_REVERSAL -> GOODS_RECEIPT_REVERSED;
            case CONSIGNMENT_RECEIPT -> CONSIGNMENT_RECEIVED;
            case CONSIGNMENT_RECEIPT_REVERSAL -> CONSIGNMENT_RECEIPT_REVERSED;
            case SALE -> SOLD;
            case SALE_RETURN -> SALE_RETURNED;
            case ADJUSTMENT_IN -> ADJUSTMENT_IN;
            case ADJUSTMENT_OUT -> ADJUSTMENT_OUT;
            case WASTE -> WASTE;
            case ADJUSTMENT_IN_REVERSAL -> ADJUSTMENT_IN_REVERSED;
            case ADJUSTMENT_OUT_REVERSAL -> ADJUSTMENT_OUT_REVERSED;
            case WASTE_REVERSAL -> WASTE_REVERSED;
            case TRANSFER_IN, STOCK_TRANSFER_IN -> TRANSFER_IN;
            case TRANSFER_OUT, STOCK_TRANSFER_OUT -> TRANSFER_OUT;
            case STOCK_TRANSFER_IN_REVERSAL -> TRANSFER_IN_REVERSED;
            case STOCK_TRANSFER_OUT_REVERSAL -> TRANSFER_OUT_REVERSED;
            case OPENING_INVENTORY -> OPENING_INVENTORY;
            case OPENING_INVENTORY_REVERSAL -> OPENING_INVENTORY_REVERSED;
        };
    }
}
