CREATE TABLE goods_receipts (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    company_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    producer_id UUID NOT NULL,
    receipt_number VARCHAR(100) NOT NULL,
    receipt_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL,
    notes VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_goods_receipts_organization
        FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_goods_receipts_company
        FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT fk_goods_receipts_branch
        FOREIGN KEY (branch_id) REFERENCES branches (id),
    CONSTRAINT fk_goods_receipts_producer
        FOREIGN KEY (producer_id) REFERENCES producers (id),
    CONSTRAINT uk_goods_receipts_branch_number UNIQUE (branch_id, receipt_number),
    CONSTRAINT ck_goods_receipts_status
        CHECK (status IN ('DRAFT', 'COMPLETED', 'CANCELLED'))
);

CREATE INDEX idx_goods_receipts_branch_date
    ON goods_receipts (branch_id, receipt_date DESC);
CREATE INDEX idx_goods_receipts_producer
    ON goods_receipts (producer_id);

CREATE TABLE goods_receipt_items (
    id UUID PRIMARY KEY,
    goods_receipt_id UUID NOT NULL,
    product_id UUID NOT NULL,
    quantity NUMERIC(19, 3) NOT NULL,
    unit VARCHAR(20) NOT NULL,
    unit_weight_kg NUMERIC(19, 3),
    gross_weight_kg NUMERIC(19, 3),
    tare_weight_kg NUMERIC(19, 3),
    net_weight_kg NUMERIC(19, 3),
    unit_cost NUMERIC(19, 4),
    notes VARCHAR(500),
    CONSTRAINT fk_goods_receipt_items_receipt
        FOREIGN KEY (goods_receipt_id) REFERENCES goods_receipts (id),
    CONSTRAINT fk_goods_receipt_items_product
        FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT ck_goods_receipt_items_quantity CHECK (quantity > 0),
    CONSTRAINT ck_goods_receipt_items_unit
        CHECK (unit IN ('KG', 'PIECE', 'CRATE', 'BOX', 'BAG')),
    CONSTRAINT ck_goods_receipt_items_weights CHECK (
        (unit_weight_kg IS NULL OR unit_weight_kg >= 0) AND
        (gross_weight_kg IS NULL OR gross_weight_kg >= 0) AND
        (tare_weight_kg IS NULL OR tare_weight_kg >= 0) AND
        (net_weight_kg IS NULL OR net_weight_kg >= 0)
    ),
    CONSTRAINT ck_goods_receipt_items_unit_cost
        CHECK (unit_cost IS NULL OR unit_cost >= 0)
);

CREATE INDEX idx_goods_receipt_items_receipt
    ON goods_receipt_items (goods_receipt_id);
CREATE INDEX idx_goods_receipt_items_product
    ON goods_receipt_items (product_id);

CREATE TABLE lots (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    company_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    producer_id UUID NOT NULL,
    product_id UUID NOT NULL,
    goods_receipt_id UUID NOT NULL,
    goods_receipt_item_id UUID NOT NULL,
    lot_number VARCHAR(100) NOT NULL,
    received_quantity NUMERIC(19, 3) NOT NULL,
    unit VARCHAR(20) NOT NULL,
    received_at TIMESTAMPTZ NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_lots_organization FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_lots_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT fk_lots_branch FOREIGN KEY (branch_id) REFERENCES branches (id),
    CONSTRAINT fk_lots_producer FOREIGN KEY (producer_id) REFERENCES producers (id),
    CONSTRAINT fk_lots_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_lots_goods_receipt FOREIGN KEY (goods_receipt_id) REFERENCES goods_receipts (id),
    CONSTRAINT fk_lots_goods_receipt_item FOREIGN KEY (goods_receipt_item_id) REFERENCES goods_receipt_items (id),
    CONSTRAINT uk_lots_lot_number UNIQUE (lot_number),
    CONSTRAINT uk_lots_goods_receipt_item UNIQUE (goods_receipt_item_id),
    CONSTRAINT ck_lots_received_quantity CHECK (received_quantity > 0),
    CONSTRAINT ck_lots_unit CHECK (unit IN ('KG', 'PIECE', 'CRATE', 'BOX', 'BAG'))
);

CREATE INDEX idx_lots_branch_product ON lots (branch_id, product_id);
CREATE INDEX idx_lots_producer ON lots (producer_id);

CREATE TABLE inventory_movements (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    company_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    product_id UUID NOT NULL,
    lot_id UUID,
    movement_type VARCHAR(30) NOT NULL,
    quantity NUMERIC(19, 3) NOT NULL,
    unit VARCHAR(20) NOT NULL,
    reference_type VARCHAR(50) NOT NULL,
    reference_id UUID NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_inventory_movements_organization FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_inventory_movements_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT fk_inventory_movements_branch FOREIGN KEY (branch_id) REFERENCES branches (id),
    CONSTRAINT fk_inventory_movements_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_inventory_movements_lot FOREIGN KEY (lot_id) REFERENCES lots (id),
    CONSTRAINT uk_inventory_movements_reference
        UNIQUE (reference_type, reference_id, movement_type),
    CONSTRAINT ck_inventory_movements_type CHECK (movement_type IN (
        'GOODS_RECEIPT', 'SALE', 'SALE_RETURN', 'ADJUSTMENT_IN',
        'ADJUSTMENT_OUT', 'WASTE', 'TRANSFER_IN', 'TRANSFER_OUT'
    )),
    CONSTRAINT ck_inventory_movements_unit
        CHECK (unit IN ('KG', 'PIECE', 'CRATE', 'BOX', 'BAG')),
    CONSTRAINT ck_inventory_movements_quantity_sign CHECK (
        (movement_type IN ('GOODS_RECEIPT', 'SALE_RETURN', 'ADJUSTMENT_IN', 'TRANSFER_IN') AND quantity > 0)
        OR
        (movement_type IN ('SALE', 'ADJUSTMENT_OUT', 'WASTE', 'TRANSFER_OUT') AND quantity < 0)
    )
);

CREATE INDEX idx_inventory_movements_branch_product_unit
    ON inventory_movements (branch_id, product_id, unit);
CREATE INDEX idx_inventory_movements_lot
    ON inventory_movements (lot_id);
CREATE INDEX idx_inventory_movements_occurred_at
    ON inventory_movements (occurred_at);
