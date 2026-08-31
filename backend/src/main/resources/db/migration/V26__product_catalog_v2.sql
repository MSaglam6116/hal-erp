CREATE TABLE product_catalog_options (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    option_type VARCHAR(20) NOT NULL,
    name VARCHAR(100) NOT NULL,
    normalized_name VARCHAR(100) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_product_catalog_options_type CHECK(option_type IN('CATEGORY','VARIETY','GRADE')),
    CONSTRAINT uk_product_catalog_options_normalized UNIQUE(organization_id,option_type,normalized_name)
);

CREATE INDEX idx_product_catalog_options_lookup
    ON product_catalog_options(organization_id,option_type,active,name,id);

ALTER TABLE products
    ADD COLUMN category_id UUID,
    ADD COLUMN variety_id UUID,
    ADD COLUMN grade_id UUID,
    ADD COLUMN search_text VARCHAR(500),
    ADD COLUMN image_file_name VARCHAR(100),
    ADD COLUMN image_content_type VARCHAR(30),
    ADD COLUMN image_size_bytes BIGINT,
    ADD COLUMN image_updated_at TIMESTAMPTZ;

INSERT INTO product_catalog_options(id,organization_id,option_type,name,normalized_name,active,created_at,updated_at)
SELECT md5(organization_id::text||':CATEGORY:'||normalized_name)::uuid,
       organization_id,'CATEGORY',min(category),normalized_name,TRUE,min(created_at),max(updated_at)
FROM (
    SELECT organization_id,btrim(category) category,
           translate(upper(regexp_replace(btrim(category),'\s+',' ','g')),'ÇĞİÖŞÜ','CGIOSU') normalized_name,
           created_at,updated_at
    FROM products
    WHERE category IS NOT NULL AND btrim(category)<>''
) existing_categories
GROUP BY organization_id,normalized_name;

UPDATE products product
SET category_id=option.id
FROM product_catalog_options option
WHERE option.organization_id=product.organization_id
  AND option.option_type='CATEGORY'
  AND option.normalized_name=translate(upper(regexp_replace(btrim(product.category),'\s+',' ','g')),'ÇĞİÖŞÜ','CGIOSU');

UPDATE products
SET search_text=translate(upper(regexp_replace(concat_ws(' ',code,name,category),'\s+',' ','g')),'ÇĞİÖŞÜ','CGIOSU');

ALTER TABLE products
    ALTER COLUMN search_text SET NOT NULL,
    ADD CONSTRAINT fk_products_category FOREIGN KEY(category_id) REFERENCES product_catalog_options(id),
    ADD CONSTRAINT fk_products_variety FOREIGN KEY(variety_id) REFERENCES product_catalog_options(id),
    ADD CONSTRAINT fk_products_grade FOREIGN KEY(grade_id) REFERENCES product_catalog_options(id),
    ADD CONSTRAINT ck_products_image_metadata CHECK(
        (image_file_name IS NULL AND image_content_type IS NULL AND image_size_bytes IS NULL AND image_updated_at IS NULL)
        OR (image_file_name IS NOT NULL AND image_content_type IN('image/jpeg','image/png','image/webp')
            AND image_size_bytes>0 AND image_size_bytes<=2097152 AND image_updated_at IS NOT NULL)
    );

ALTER TABLE products DROP COLUMN category;

CREATE INDEX idx_products_catalog_search
    ON products(organization_id,active,search_text,id);
CREATE INDEX idx_products_category
    ON products(organization_id,category_id,active,name,id);
CREATE INDEX idx_products_variety
    ON products(organization_id,variety_id,active,name,id);
CREATE INDEX idx_products_grade
    ON products(organization_id,grade_id,active,name,id);

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK(entity_type IN(
    'GOODS_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT','STOCK_ADJUSTMENT','STOCK_TRANSFER',
    'CUSTOMER','PRODUCER','PRODUCT','PRODUCT_CATALOG_OPTION','COMMERCIAL_RULE','USER','COMPANY','BRANCH',
    'TREASURY_ACCOUNT','TREASURY_TRANSFER','OPERATIONAL_NOTE','OPERATIONAL_REMINDER','ORGANIZATION',
    'IMPORT_BATCH','FINANCIAL_MOVEMENT','OPENING_INVENTORY'
));
