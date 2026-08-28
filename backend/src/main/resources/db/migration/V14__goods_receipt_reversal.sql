ALTER TABLE goods_receipts DROP CONSTRAINT ck_goods_receipts_status;
ALTER TABLE goods_receipts ADD CONSTRAINT ck_goods_receipts_status
    CHECK (status IN ('DRAFT', 'COMPLETED', 'CANCELLED', 'REVERSED'));

ALTER TABLE inventory_movements DROP CONSTRAINT ck_inventory_movements_type;
ALTER TABLE inventory_movements ADD CONSTRAINT ck_inventory_movements_type CHECK (movement_type IN (
    'GOODS_RECEIPT', 'GOODS_RECEIPT_REVERSAL', 'SALE', 'SALE_RETURN', 'ADJUSTMENT_IN',
    'ADJUSTMENT_OUT', 'WASTE', 'TRANSFER_IN', 'TRANSFER_OUT'
));

ALTER TABLE inventory_movements DROP CONSTRAINT ck_inventory_movements_quantity_sign;
ALTER TABLE inventory_movements ADD CONSTRAINT ck_inventory_movements_quantity_sign CHECK (
    (movement_type IN ('GOODS_RECEIPT', 'SALE_RETURN', 'ADJUSTMENT_IN', 'TRANSFER_IN') AND quantity > 0)
    OR
    (movement_type IN ('GOODS_RECEIPT_REVERSAL', 'SALE', 'ADJUSTMENT_OUT', 'WASTE', 'TRANSFER_OUT')
     AND quantity < 0)
);
