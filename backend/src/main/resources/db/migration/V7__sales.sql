CREATE TABLE sales (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    company_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    customer_id UUID NOT NULL,
    sale_number VARCHAR(100) NOT NULL,
    sale_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL,
    notes VARCHAR(1000),
    subtotal NUMERIC(19, 2) NOT NULL,
    total_amount NUMERIC(19, 2) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_sales_organization FOREIGN KEY (organization_id) REFERENCES organizations (id),
    CONSTRAINT fk_sales_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT fk_sales_branch FOREIGN KEY (branch_id) REFERENCES branches (id),
    CONSTRAINT fk_sales_customer FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT uk_sales_branch_number UNIQUE (branch_id, sale_number),
    CONSTRAINT ck_sales_status CHECK (status IN ('DRAFT', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT ck_sales_amounts CHECK (subtotal >= 0 AND total_amount >= 0)
);

CREATE INDEX idx_sales_branch_date ON sales (branch_id, sale_date DESC);
CREATE INDEX idx_sales_customer ON sales (customer_id);

CREATE TABLE sale_items (
    id UUID PRIMARY KEY,
    sale_id UUID NOT NULL,
    product_id UUID NOT NULL,
    quantity NUMERIC(19, 3) NOT NULL,
    unit VARCHAR(20) NOT NULL,
    unit_price NUMERIC(19, 4) NOT NULL,
    line_total NUMERIC(19, 2) NOT NULL,
    notes VARCHAR(500),
    CONSTRAINT fk_sale_items_sale FOREIGN KEY (sale_id) REFERENCES sales (id),
    CONSTRAINT fk_sale_items_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT uk_sale_items_product_unit UNIQUE (sale_id, product_id, unit),
    CONSTRAINT ck_sale_items_quantity CHECK (quantity > 0),
    CONSTRAINT ck_sale_items_unit_price CHECK (unit_price >= 0),
    CONSTRAINT ck_sale_items_line_total CHECK (line_total >= 0),
    CONSTRAINT ck_sale_items_unit CHECK (unit IN ('KG', 'PIECE', 'CRATE', 'BOX', 'BAG'))
);

CREATE INDEX idx_sale_items_sale ON sale_items (sale_id);
CREATE INDEX idx_sale_items_product ON sale_items (product_id);

CREATE TABLE sale_item_lot_allocations (
    id UUID PRIMARY KEY,
    sale_item_id UUID NOT NULL,
    lot_id UUID NOT NULL,
    quantity NUMERIC(19, 3) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_sale_allocations_item FOREIGN KEY (sale_item_id) REFERENCES sale_items (id),
    CONSTRAINT fk_sale_allocations_lot FOREIGN KEY (lot_id) REFERENCES lots (id),
    CONSTRAINT uk_sale_allocations_item_lot UNIQUE (sale_item_id, lot_id),
    CONSTRAINT ck_sale_allocations_quantity CHECK (quantity > 0)
);

CREATE INDEX idx_sale_allocations_item ON sale_item_lot_allocations (sale_item_id);
CREATE INDEX idx_sale_allocations_lot ON sale_item_lot_allocations (lot_id);

ALTER TABLE inventory_movements
    ADD CONSTRAINT ck_inventory_sale_lot_required CHECK (
        movement_type NOT IN ('SALE', 'SALE_RETURN') OR lot_id IS NOT NULL
    );
