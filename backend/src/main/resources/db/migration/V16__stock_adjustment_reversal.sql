ALTER TABLE stock_adjustments ADD COLUMN status VARCHAR(20);
UPDATE stock_adjustments SET status = 'ACTIVE';
ALTER TABLE stock_adjustments ALTER COLUMN status SET NOT NULL;
ALTER TABLE stock_adjustments ADD CONSTRAINT ck_stock_adjustments_status
    CHECK (status IN ('ACTIVE', 'REVERSED'));

ALTER TABLE inventory_movements DROP CONSTRAINT ck_inventory_movements_type;
ALTER TABLE inventory_movements ADD CONSTRAINT ck_inventory_movements_type CHECK (movement_type IN (
    'GOODS_RECEIPT', 'GOODS_RECEIPT_REVERSAL', 'SALE', 'SALE_RETURN', 'ADJUSTMENT_IN',
    'ADJUSTMENT_OUT', 'WASTE', 'ADJUSTMENT_IN_REVERSAL', 'ADJUSTMENT_OUT_REVERSAL',
    'WASTE_REVERSAL', 'TRANSFER_IN', 'TRANSFER_OUT'
));

ALTER TABLE inventory_movements DROP CONSTRAINT ck_inventory_movements_quantity_sign;
ALTER TABLE inventory_movements ADD CONSTRAINT ck_inventory_movements_quantity_sign CHECK (
    (movement_type IN ('GOODS_RECEIPT', 'SALE_RETURN', 'ADJUSTMENT_IN',
        'ADJUSTMENT_OUT_REVERSAL', 'WASTE_REVERSAL', 'TRANSFER_IN') AND quantity > 0)
    OR
    (movement_type IN ('GOODS_RECEIPT_REVERSAL', 'SALE', 'ADJUSTMENT_OUT', 'WASTE',
        'ADJUSTMENT_IN_REVERSAL', 'TRANSFER_OUT') AND quantity < 0)
);
