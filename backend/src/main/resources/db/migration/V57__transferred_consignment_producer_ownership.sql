-- Future STOCK_TRANSFER lots preserve legal/accounting producer ownership for CONSIGNMENT stock.
-- Existing transferred-consignment rows may have producer_id NULL under V40. The NOT VALID check
-- enforces the corrected invariant for new/updated rows without guessing historical ownership.
ALTER TABLE lots DROP CONSTRAINT ck_lots_origin;
ALTER TABLE lots ADD CONSTRAINT ck_lots_origin CHECK(
    (origin_type='GOODS_RECEIPT' AND acquisition_type='PURCHASE'
        AND producer_id IS NOT NULL AND goods_receipt_id IS NOT NULL AND goods_receipt_item_id IS NOT NULL
        AND consignment_receipt_id IS NULL AND consignment_receipt_item_id IS NULL
        AND stock_adjustment_id IS NULL AND stock_transfer_id IS NULL AND source_lot_id IS NULL
        AND opening_inventory_id IS NULL AND opening_unit_cost IS NULL)
    OR (origin_type='CONSIGNMENT_RECEIPT' AND acquisition_type='CONSIGNMENT'
        AND producer_id IS NOT NULL AND goods_receipt_id IS NULL AND goods_receipt_item_id IS NULL
        AND consignment_receipt_id IS NOT NULL AND consignment_receipt_item_id IS NOT NULL
        AND stock_adjustment_id IS NULL AND stock_transfer_id IS NULL AND source_lot_id IS NULL
        AND opening_inventory_id IS NULL AND opening_unit_cost IS NULL)
    OR (origin_type='STOCK_ADJUSTMENT' AND acquisition_type='PURCHASE'
        AND producer_id IS NULL AND goods_receipt_id IS NULL AND goods_receipt_item_id IS NULL
        AND consignment_receipt_id IS NULL AND consignment_receipt_item_id IS NULL
        AND stock_adjustment_id IS NOT NULL AND stock_transfer_id IS NULL AND source_lot_id IS NULL
        AND opening_inventory_id IS NULL AND opening_unit_cost IS NULL)
    OR (origin_type='STOCK_TRANSFER'
        AND ((acquisition_type='PURCHASE' AND producer_id IS NULL)
             OR (acquisition_type='CONSIGNMENT' AND producer_id IS NOT NULL))
        AND goods_receipt_id IS NULL AND goods_receipt_item_id IS NULL
        AND consignment_receipt_id IS NULL AND consignment_receipt_item_id IS NULL
        AND stock_adjustment_id IS NULL AND stock_transfer_id IS NOT NULL AND source_lot_id IS NOT NULL
        AND opening_inventory_id IS NULL AND opening_unit_cost IS NULL)
    OR (origin_type='OPENING_INVENTORY' AND acquisition_type='PURCHASE'
        AND producer_id IS NULL AND goods_receipt_id IS NULL AND goods_receipt_item_id IS NULL
        AND consignment_receipt_id IS NULL AND consignment_receipt_item_id IS NULL
        AND stock_adjustment_id IS NULL AND stock_transfer_id IS NULL AND source_lot_id IS NULL
        AND opening_inventory_id IS NOT NULL)
) NOT VALID;
