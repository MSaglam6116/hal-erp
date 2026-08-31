CREATE TABLE import_batches (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    import_type VARCHAR(40) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL,
    adoption_date DATE,
    created_by_user_id UUID NOT NULL REFERENCES app_users(id),
    created_at TIMESTAMPTZ NOT NULL,
    validated_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    total_row_count INTEGER NOT NULL DEFAULT 0,
    valid_row_count INTEGER NOT NULL DEFAULT 0,
    invalid_row_count INTEGER NOT NULL DEFAULT 0,
    imported_row_count INTEGER NOT NULL DEFAULT 0,
    skipped_row_count INTEGER NOT NULL DEFAULT 0,
    failure_message VARCHAR(500),
    CONSTRAINT ck_import_batches_type CHECK (import_type IN (
        'CUSTOMER','PRODUCER','PRODUCT','CUSTOMER_OPENING_BALANCE',
        'PRODUCER_OPENING_BALANCE','OPENING_INVENTORY'
    )),
    CONSTRAINT ck_import_batches_status CHECK (status IN (
        'UPLOADED','VALIDATED','READY','IMPORTING','COMPLETED','FAILED','CANCELLED'
    )),
    CONSTRAINT ck_import_batches_counts CHECK (
        total_row_count >= 0 AND valid_row_count >= 0 AND invalid_row_count >= 0
        AND imported_row_count >= 0 AND skipped_row_count >= 0
        AND valid_row_count + invalid_row_count = total_row_count
        AND imported_row_count + skipped_row_count <= total_row_count
    )
);
CREATE INDEX idx_import_batches_org_created
    ON import_batches(organization_id, created_at DESC, id DESC);

CREATE TABLE import_rows (
    id UUID PRIMARY KEY,
    batch_id UUID NOT NULL REFERENCES import_batches(id),
    row_number INTEGER NOT NULL,
    normalized_data JSONB NOT NULL,
    result VARCHAR(30) NOT NULL,
    decision VARCHAR(20),
    matched_entity_id UUID,
    imported_entity_id UUID,
    message VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL,
    imported_at TIMESTAMPTZ,
    CONSTRAINT uk_import_rows_batch_number UNIQUE(batch_id,row_number),
    CONSTRAINT ck_import_rows_number CHECK(row_number > 1),
    CONSTRAINT ck_import_rows_result CHECK(result IN(
        'VALID','INVALID','DUPLICATE','MATCHED_EXISTING','IMPORTED','SKIPPED','FAILED'
    )),
    CONSTRAINT ck_import_rows_decision CHECK(decision IS NULL OR decision IN(
        'CREATE_NEW','MATCH_EXISTING','SKIP'
    )),
    CONSTRAINT ck_import_rows_message CHECK(message IS NULL OR length(message) <= 500)
);
CREATE INDEX idx_import_rows_batch_result_number
    ON import_rows(batch_id,result,row_number,id);

CREATE UNIQUE INDEX uk_customers_org_national_id
    ON customers(organization_id,national_id) WHERE national_id IS NOT NULL;
CREATE UNIQUE INDEX uk_customers_org_tax_number
    ON customers(organization_id,tax_number) WHERE tax_number IS NOT NULL;
CREATE UNIQUE INDEX uk_producers_org_national_id
    ON producers(organization_id,national_id) WHERE national_id IS NOT NULL;
CREATE UNIQUE INDEX uk_producers_org_tax_number
    ON producers(organization_id,tax_number) WHERE tax_number IS NOT NULL;

ALTER TABLE financial_movements DROP CONSTRAINT ck_financial_movements_type;
ALTER TABLE financial_movements ADD CONSTRAINT ck_financial_movements_type CHECK(movement_type IN(
    'CUSTOMER_SALE','CUSTOMER_COLLECTION','CUSTOMER_SALE_REVERSAL','CUSTOMER_COLLECTION_REVERSAL',
    'PRODUCER_PURCHASE','PRODUCER_PAYMENT','PRODUCER_PURCHASE_REVERSAL','PRODUCER_PAYMENT_REVERSAL',
    'CUSTOMER_OPENING_BALANCE','CUSTOMER_OPENING_BALANCE_REVERSAL',
    'PRODUCER_OPENING_BALANCE','PRODUCER_OPENING_BALANCE_REVERSAL'
));
ALTER TABLE financial_movements DROP CONSTRAINT ck_financial_movements_sign;
ALTER TABLE financial_movements ADD CONSTRAINT ck_financial_movements_sign CHECK(
    (movement_type IN('CUSTOMER_SALE','CUSTOMER_COLLECTION_REVERSAL','PRODUCER_PURCHASE','PRODUCER_PAYMENT_REVERSAL') AND amount >= 0)
    OR (movement_type IN('CUSTOMER_COLLECTION','CUSTOMER_SALE_REVERSAL','PRODUCER_PAYMENT','PRODUCER_PURCHASE_REVERSAL') AND amount <= 0)
    OR (movement_type IN('CUSTOMER_OPENING_BALANCE','CUSTOMER_OPENING_BALANCE_REVERSAL',
                         'PRODUCER_OPENING_BALANCE','PRODUCER_OPENING_BALANCE_REVERSAL') AND amount <> 0)
);
ALTER TABLE financial_movements DROP CONSTRAINT ck_financial_movements_reversal_link;
ALTER TABLE financial_movements ADD CONSTRAINT ck_financial_movements_reversal_link CHECK(
    (movement_type IN('CUSTOMER_SALE_REVERSAL','CUSTOMER_COLLECTION_REVERSAL','PRODUCER_PURCHASE_REVERSAL',
                      'PRODUCER_PAYMENT_REVERSAL','CUSTOMER_OPENING_BALANCE_REVERSAL','PRODUCER_OPENING_BALANCE_REVERSAL')
     AND reversal_of_movement_id IS NOT NULL)
    OR (movement_type IN('CUSTOMER_SALE','CUSTOMER_COLLECTION','PRODUCER_PURCHASE','PRODUCER_PAYMENT',
                         'CUSTOMER_OPENING_BALANCE','PRODUCER_OPENING_BALANCE')
        AND reversal_of_movement_id IS NULL)
);

CREATE TABLE opening_inventory_records (
    id UUID PRIMARY KEY,
    import_row_id UUID NOT NULL REFERENCES import_rows(id),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    company_id UUID NOT NULL REFERENCES companies(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    product_id UUID NOT NULL REFERENCES products(id),
    quantity NUMERIC(19,3) NOT NULL,
    unit VARCHAR(20) NOT NULL,
    unit_cost NUMERIC(19,4),
    adoption_date DATE NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_by_user_id UUID NOT NULL REFERENCES app_users(id),
    created_at TIMESTAMPTZ NOT NULL,
    reversed_at TIMESTAMPTZ,
    CONSTRAINT uk_opening_inventory_import_row UNIQUE(import_row_id),
    CONSTRAINT ck_opening_inventory_quantity CHECK(quantity > 0),
    CONSTRAINT ck_opening_inventory_unit CHECK(unit IN('KG','PIECE','CRATE','BOX','BAG')),
    CONSTRAINT ck_opening_inventory_cost CHECK(unit_cost IS NULL OR unit_cost >= 0),
    CONSTRAINT ck_opening_inventory_reason CHECK(length(trim(reason)) > 0),
    CONSTRAINT ck_opening_inventory_status CHECK(status IN('ACTIVE','REVERSED'))
);
CREATE INDEX idx_opening_inventory_org_date
    ON opening_inventory_records(organization_id,adoption_date,id);

ALTER TABLE lots ADD COLUMN opening_inventory_id UUID REFERENCES opening_inventory_records(id);
ALTER TABLE lots ADD COLUMN opening_unit_cost NUMERIC(19,4);
ALTER TABLE lots DROP CONSTRAINT ck_lots_origin_type;
ALTER TABLE lots ADD CONSTRAINT ck_lots_origin_type CHECK(origin_type IN(
    'GOODS_RECEIPT','STOCK_ADJUSTMENT','STOCK_TRANSFER','OPENING_INVENTORY'
));
ALTER TABLE lots DROP CONSTRAINT ck_lots_origin;
ALTER TABLE lots ADD CONSTRAINT ck_lots_origin CHECK(
    (origin_type='GOODS_RECEIPT' AND producer_id IS NOT NULL AND goods_receipt_id IS NOT NULL
        AND goods_receipt_item_id IS NOT NULL AND stock_adjustment_id IS NULL
        AND stock_transfer_id IS NULL AND source_lot_id IS NULL AND opening_inventory_id IS NULL
        AND opening_unit_cost IS NULL)
    OR (origin_type='STOCK_ADJUSTMENT' AND producer_id IS NULL AND goods_receipt_id IS NULL
        AND goods_receipt_item_id IS NULL AND stock_adjustment_id IS NOT NULL
        AND stock_transfer_id IS NULL AND source_lot_id IS NULL AND opening_inventory_id IS NULL
        AND opening_unit_cost IS NULL)
    OR (origin_type='STOCK_TRANSFER' AND producer_id IS NULL AND goods_receipt_id IS NULL
        AND goods_receipt_item_id IS NULL AND stock_adjustment_id IS NULL
        AND stock_transfer_id IS NOT NULL AND source_lot_id IS NOT NULL AND opening_inventory_id IS NULL
        AND opening_unit_cost IS NULL)
    OR (origin_type='OPENING_INVENTORY' AND producer_id IS NULL AND goods_receipt_id IS NULL
        AND goods_receipt_item_id IS NULL AND stock_adjustment_id IS NULL
        AND stock_transfer_id IS NULL AND source_lot_id IS NULL AND opening_inventory_id IS NOT NULL)
);
CREATE UNIQUE INDEX uk_lots_opening_inventory ON lots(opening_inventory_id)
    WHERE opening_inventory_id IS NOT NULL;

ALTER TABLE inventory_movements DROP CONSTRAINT ck_inventory_movements_type;
ALTER TABLE inventory_movements ADD CONSTRAINT ck_inventory_movements_type CHECK(movement_type IN(
    'GOODS_RECEIPT','GOODS_RECEIPT_REVERSAL','SALE','SALE_RETURN','ADJUSTMENT_IN','ADJUSTMENT_OUT','WASTE',
    'ADJUSTMENT_IN_REVERSAL','ADJUSTMENT_OUT_REVERSAL','WASTE_REVERSAL','TRANSFER_IN','TRANSFER_OUT',
    'STOCK_TRANSFER_OUT','STOCK_TRANSFER_IN','STOCK_TRANSFER_OUT_REVERSAL','STOCK_TRANSFER_IN_REVERSAL',
    'OPENING_INVENTORY','OPENING_INVENTORY_REVERSAL'
));
ALTER TABLE inventory_movements DROP CONSTRAINT ck_inventory_movements_quantity_sign;
ALTER TABLE inventory_movements ADD CONSTRAINT ck_inventory_movements_quantity_sign CHECK(
    (movement_type IN('GOODS_RECEIPT','SALE_RETURN','ADJUSTMENT_IN','ADJUSTMENT_OUT_REVERSAL','WASTE_REVERSAL',
                      'TRANSFER_IN','STOCK_TRANSFER_IN','STOCK_TRANSFER_OUT_REVERSAL','OPENING_INVENTORY') AND quantity > 0)
    OR (movement_type IN('GOODS_RECEIPT_REVERSAL','SALE','ADJUSTMENT_OUT','WASTE','ADJUSTMENT_IN_REVERSAL',
                         'TRANSFER_OUT','STOCK_TRANSFER_OUT','STOCK_TRANSFER_IN_REVERSAL','OPENING_INVENTORY_REVERSAL') AND quantity < 0)
);

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK(entity_type IN(
    'GOODS_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT','STOCK_ADJUSTMENT','STOCK_TRANSFER',
    'CUSTOMER','PRODUCER','PRODUCT','COMMERCIAL_RULE','USER','COMPANY','BRANCH','TREASURY_ACCOUNT',
    'TREASURY_TRANSFER','OPERATIONAL_NOTE','OPERATIONAL_REMINDER','ORGANIZATION','IMPORT_BATCH',
    'FINANCIAL_MOVEMENT','OPENING_INVENTORY'
));
ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_action;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_action CHECK(action IN(
    'CREATE','UPDATE','COMPLETE','CANCEL','REVERSE','ACTIVATE','DEACTIVATE','ACCESS_UPDATE',
    'PASSWORD_RESET','PASSWORD_CHANGE','RISK_UPDATE','VALIDATE','CONFIRM','IMPORT','PROVISION'
));
