-- Shared reference identity; existing tenant products and operational foreign keys remain intact.
CREATE TABLE official_products (
    id UUID PRIMARY KEY,
    source VARCHAR(30) NOT NULL,
    source_key VARCHAR(80) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE official_product_variants (
    id UUID PRIMARY KEY,
    product_id UUID NOT NULL REFERENCES official_products(id),
    source_key VARCHAR(80) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    notification_unit VARCHAR(20) NOT NULL,
    source_page INTEGER NOT NULL CHECK(source_page > 0),
    source_row INTEGER NOT NULL CHECK(source_row > 0),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_official_notification_unit CHECK(notification_unit IN ('Kg','Adet','Bağ'))
);
CREATE INDEX idx_official_variants_product ON official_product_variants(product_id,source_key);

ALTER TABLE products ADD COLUMN official_variant_id UUID REFERENCES official_product_variants(id);
ALTER TABLE products ADD CONSTRAINT uk_products_org_official_variant UNIQUE(organization_id,official_variant_id);

-- BUNCH means Bağ. Existing BAG continues to mean Çuval. No conversion of existing quantities.
ALTER TABLE products DROP CONSTRAINT ck_products_default_unit;
ALTER TABLE products ADD CONSTRAINT ck_products_default_unit CHECK(default_unit IN ('KG','PIECE','CRATE','BOX','BAG','BUNCH'));
ALTER TABLE goods_receipt_items DROP CONSTRAINT ck_goods_receipt_items_unit;
ALTER TABLE goods_receipt_items ADD CONSTRAINT ck_goods_receipt_items_unit CHECK(unit IN ('KG','PIECE','CRATE','BOX','BAG','BUNCH'));
ALTER TABLE lots DROP CONSTRAINT ck_lots_unit;
ALTER TABLE lots ADD CONSTRAINT ck_lots_unit CHECK(unit IN ('KG','PIECE','CRATE','BOX','BAG','BUNCH'));
ALTER TABLE inventory_movements DROP CONSTRAINT ck_inventory_movements_unit;
ALTER TABLE inventory_movements ADD CONSTRAINT ck_inventory_movements_unit CHECK(unit IN ('KG','PIECE','CRATE','BOX','BAG','BUNCH'));
ALTER TABLE sale_items DROP CONSTRAINT ck_sale_items_unit;
ALTER TABLE sale_items ADD CONSTRAINT ck_sale_items_unit CHECK(unit IN ('KG','PIECE','CRATE','BOX','BAG','BUNCH'));
ALTER TABLE stock_adjustments DROP CONSTRAINT ck_stock_adjustments_unit;
ALTER TABLE stock_adjustments ADD CONSTRAINT ck_stock_adjustments_unit CHECK(unit IN ('KG','PIECE','CRATE','BOX','BAG','BUNCH'));
ALTER TABLE opening_inventory_records DROP CONSTRAINT ck_opening_inventory_unit;
ALTER TABLE opening_inventory_records ADD CONSTRAINT ck_opening_inventory_unit CHECK(unit IN ('KG','PIECE','CRATE','BOX','BAG','BUNCH'));
