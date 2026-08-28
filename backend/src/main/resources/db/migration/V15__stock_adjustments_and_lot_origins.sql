CREATE TABLE stock_adjustments (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations (id),
    company_id UUID NOT NULL REFERENCES companies (id),
    branch_id UUID NOT NULL REFERENCES branches (id),
    product_id UUID NOT NULL REFERENCES products (id),
    adjustment_type VARCHAR(30) NOT NULL,
    quantity NUMERIC(19, 3) NOT NULL,
    unit VARCHAR(20) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    notes VARCHAR(1000),
    created_by_user_id UUID NOT NULL REFERENCES app_users (id),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_stock_adjustments_type CHECK (adjustment_type IN ('ADJUSTMENT_IN', 'ADJUSTMENT_OUT', 'WASTE')),
    CONSTRAINT ck_stock_adjustments_quantity CHECK (quantity > 0),
    CONSTRAINT ck_stock_adjustments_unit CHECK (unit IN ('KG', 'PIECE', 'CRATE', 'BOX', 'BAG')),
    CONSTRAINT ck_stock_adjustments_reason CHECK (length(trim(reason)) > 0)
);

CREATE INDEX idx_stock_adjustments_branch_created
    ON stock_adjustments (branch_id, created_at DESC);

ALTER TABLE lots ADD COLUMN origin_type VARCHAR(30);
ALTER TABLE lots ADD COLUMN stock_adjustment_id UUID;
UPDATE lots SET origin_type = 'GOODS_RECEIPT';
ALTER TABLE lots ALTER COLUMN origin_type SET NOT NULL;
ALTER TABLE lots ALTER COLUMN producer_id DROP NOT NULL;
ALTER TABLE lots ALTER COLUMN goods_receipt_id DROP NOT NULL;
ALTER TABLE lots ALTER COLUMN goods_receipt_item_id DROP NOT NULL;
ALTER TABLE lots ADD CONSTRAINT fk_lots_stock_adjustment
    FOREIGN KEY (stock_adjustment_id) REFERENCES stock_adjustments (id);
ALTER TABLE lots ADD CONSTRAINT ck_lots_origin CHECK (
    (origin_type = 'GOODS_RECEIPT' AND producer_id IS NOT NULL AND goods_receipt_id IS NOT NULL
        AND goods_receipt_item_id IS NOT NULL AND stock_adjustment_id IS NULL)
    OR
    (origin_type = 'STOCK_ADJUSTMENT' AND producer_id IS NULL AND goods_receipt_id IS NULL
        AND goods_receipt_item_id IS NULL AND stock_adjustment_id IS NOT NULL)
);
ALTER TABLE lots ADD CONSTRAINT ck_lots_origin_type
    CHECK (origin_type IN ('GOODS_RECEIPT', 'STOCK_ADJUSTMENT'));

CREATE INDEX idx_lots_stock_adjustment ON lots (stock_adjustment_id);

CREATE TABLE stock_adjustment_allocations (
    id UUID PRIMARY KEY,
    stock_adjustment_id UUID NOT NULL REFERENCES stock_adjustments (id),
    lot_id UUID NOT NULL REFERENCES lots (id),
    quantity NUMERIC(19, 3) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_stock_adjustment_allocations_adjustment_lot UNIQUE (stock_adjustment_id, lot_id),
    CONSTRAINT ck_stock_adjustment_allocations_quantity CHECK (quantity > 0)
);

CREATE INDEX idx_stock_adjustment_allocations_adjustment
    ON stock_adjustment_allocations (stock_adjustment_id);
CREATE INDEX idx_stock_adjustment_allocations_lot
    ON stock_adjustment_allocations (lot_id);
