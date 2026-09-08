CREATE TABLE platform_products (
    id UUID PRIMARY KEY,
    sku VARCHAR(50) NOT NULL UNIQUE,
    product_family VARCHAR(30) NOT NULL CHECK (product_family = 'HAL_ERP_SUBSCRIPTION'),
    name VARCHAR(150) NOT NULL,
    short_description VARCHAR(500),
    long_description TEXT,
    status VARCHAR(20) NOT NULL CHECK (status IN ('DRAFT','ACTIVE','INACTIVE','ARCHIVED')),
    visible BOOLEAN NOT NULL DEFAULT FALSE,
    sort_order INTEGER NOT NULL DEFAULT 100,
    duration_months INTEGER,
    first_sold_at TIMESTAMPTZ,
    created_by UUID REFERENCES platform_users(id),
    updated_by UUID REFERENCES platform_users(id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_platform_product_sku CHECK (sku = upper(btrim(sku)) AND length(sku) > 0),
    CONSTRAINT ck_platform_product_duration CHECK (duration_months BETWEEN 1 AND 120),
    CONSTRAINT ck_platform_product_active_duration CHECK (status <> 'ACTIVE' OR duration_months IS NOT NULL),
    CONSTRAINT ck_platform_product_delete CHECK (deleted_at IS NULL OR (status = 'DRAFT' AND first_sold_at IS NULL))
);
CREATE INDEX idx_platform_products_catalog ON platform_products(status, sort_order, sku) WHERE deleted_at IS NULL;

CREATE TABLE platform_product_prices (
    id UUID PRIMARY KEY,
    product_id UUID NOT NULL REFERENCES platform_products(id),
    net_amount NUMERIC(19,2) NOT NULL CHECK (net_amount >= 0),
    vat_rate NUMERIC(5,2) NOT NULL CHECK (vat_rate BETWEEN 0 AND 100),
    currency VARCHAR(3) NOT NULL CHECK (currency = 'TRY'),
    valid_from DATE NOT NULL,
    valid_until DATE,
    created_at TIMESTAMPTZ NOT NULL,
    created_by UUID REFERENCES platform_users(id),
    CONSTRAINT uk_platform_product_price_start UNIQUE(product_id, valid_from),
    CONSTRAINT ck_platform_product_price_period CHECK (valid_until IS NULL OR valid_until > valid_from),
    CONSTRAINT uk_platform_product_price_identity UNIQUE(id, product_id)
);
CREATE INDEX idx_platform_product_price_effective ON platform_product_prices(product_id, valid_from DESC);

-- Half-open periods [valid_from, valid_until). Serialize writers through the product
-- row, including direct SQL writers; no extension privileges are required.
CREATE FUNCTION guard_platform_product_price() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN RAISE EXCEPTION 'Product price history cannot be deleted'; END IF;
    PERFORM id FROM platform_products WHERE id = NEW.product_id FOR UPDATE;
    IF TG_OP = 'UPDATE' AND (
        NEW.id IS DISTINCT FROM OLD.id OR NEW.product_id IS DISTINCT FROM OLD.product_id
        OR NEW.net_amount IS DISTINCT FROM OLD.net_amount OR NEW.vat_rate IS DISTINCT FROM OLD.vat_rate
        OR NEW.currency IS DISTINCT FROM OLD.currency OR NEW.valid_from IS DISTINCT FROM OLD.valid_from
        OR NEW.created_at IS DISTINCT FROM OLD.created_at OR NEW.created_by IS DISTINCT FROM OLD.created_by
        OR OLD.valid_until IS NOT NULL OR NEW.valid_until IS NULL
        OR NEW.valid_until < (CURRENT_TIMESTAMP AT TIME ZONE 'Europe/Istanbul')::date
    ) THEN RAISE EXCEPTION 'Historical price terms are immutable'; END IF;
    IF EXISTS (SELECT 1 FROM platform_product_prices p WHERE p.product_id = NEW.product_id AND p.id <> NEW.id
        AND daterange(p.valid_from, p.valid_until, '[)') && daterange(NEW.valid_from, NEW.valid_until, '[)'))
    THEN RAISE EXCEPTION 'Product price periods overlap' USING ERRCODE = '23514'; END IF;
    RETURN NEW;
END; $$;
CREATE TRIGGER trg_platform_product_price_guard BEFORE INSERT OR UPDATE OR DELETE ON platform_product_prices
    FOR EACH ROW EXECUTE FUNCTION guard_platform_product_price();

ALTER TABLE organization_subscriptions
    ADD COLUMN product_id UUID REFERENCES platform_products(id),
    ADD COLUMN product_sku_snapshot VARCHAR(50),
    ADD COLUMN product_name_snapshot VARCHAR(150),
    ADD COLUMN product_duration_months_snapshot INTEGER,
    ADD COLUMN price_id UUID,
    ADD COLUMN agreed_net_amount NUMERIC(19,2),
    ADD COLUMN agreed_vat_rate NUMERIC(5,2),
    ADD COLUMN currency VARCHAR(3);

-- Preserve every historical code, including custom P5.0 codes. Unknown duration
-- and commercial amounts remain NULL; perpetual subscriptions remain perpetual.
INSERT INTO platform_products(id, sku, product_family, name, short_description, status, visible,
    sort_order, first_sold_at, created_at, updated_at)
SELECT gen_random_uuid(), plan_code, 'HAL_ERP_SUBSCRIPTION', plan_code,
    'P5.0 abonelik kaydından aktarıldı. Geçmiş ticari tutar ve paket süresi bilinmiyor.',
    'INACTIVE', FALSE, 100, min(created_at), CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM organization_subscriptions GROUP BY plan_code;
UPDATE organization_subscriptions s SET product_id = p.id, product_sku_snapshot = s.plan_code,
    product_name_snapshot = s.plan_code FROM platform_products p WHERE p.sku = s.plan_code;
ALTER TABLE organization_subscriptions
    ALTER COLUMN product_id SET NOT NULL,
    ALTER COLUMN product_sku_snapshot SET NOT NULL,
    ALTER COLUMN product_name_snapshot SET NOT NULL,
    ADD CONSTRAINT fk_subscription_price_product FOREIGN KEY(price_id, product_id) REFERENCES platform_product_prices(id, product_id),
    ADD CONSTRAINT ck_subscription_commercial_snapshot CHECK (
        (price_id IS NULL AND agreed_net_amount IS NULL AND agreed_vat_rate IS NULL AND currency IS NULL)
        OR (price_id IS NOT NULL AND agreed_net_amount IS NOT NULL AND agreed_net_amount >= 0
            AND agreed_vat_rate IS NOT NULL AND agreed_vat_rate BETWEEN 0 AND 100 AND currency = 'TRY'
            AND product_duration_months_snapshot BETWEEN 1 AND 120)),
    ADD CONSTRAINT uk_subscription_organization_identity UNIQUE(id, organization_id);
CREATE INDEX idx_subscription_product ON organization_subscriptions(product_id);

CREATE TABLE subscription_events (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    subscription_id UUID NOT NULL,
    event_type VARCHAR(30) NOT NULL CHECK (event_type IN ('MIGRATED','CREATED','ACTIVATED','EXTENDED','PRODUCT_CHANGED','SUSPENDED','REACTIVATED','CANCELLED')),
    actor_platform_user_id UUID REFERENCES platform_users(id),
    occurred_at TIMESTAMPTZ NOT NULL,
    previous_state JSONB,
    current_state JSONB NOT NULL,
    product_id UUID NOT NULL REFERENCES platform_products(id),
    CONSTRAINT fk_subscription_event_scope FOREIGN KEY(subscription_id, organization_id) REFERENCES organization_subscriptions(id, organization_id)
);
CREATE INDEX idx_subscription_events_history ON subscription_events(organization_id, occurred_at DESC, id DESC);
CREATE INDEX idx_subscription_events_product ON subscription_events(product_id);
INSERT INTO subscription_events(id, organization_id, subscription_id, event_type, occurred_at, product_id, current_state)
SELECT gen_random_uuid(), organization_id, id, 'MIGRATED', CURRENT_TIMESTAMP, product_id,
    jsonb_build_object('productId', product_id, 'productSku', product_sku_snapshot, 'productName', product_name_snapshot,
        'durationMonths', NULL, 'netAmount', NULL, 'vatRate', NULL, 'currency', NULL,
        'status', status, 'startsAt', starts_at, 'endsAt', ends_at)
FROM organization_subscriptions;
CREATE FUNCTION prevent_subscription_event_mutation() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN RAISE EXCEPTION 'Subscription history cannot be changed'; END; $$;
CREATE TRIGGER trg_subscription_events_append_only BEFORE UPDATE OR DELETE ON subscription_events
    FOR EACH ROW EXECUTE FUNCTION prevent_subscription_event_mutation();

-- Catalog administration has no tenant owner. All other audit records retain
-- their existing required organization scope.
ALTER TABLE audit_events ALTER COLUMN organization_id DROP NOT NULL;
ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
    'GOODS_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT','STOCK_ADJUSTMENT','STOCK_TRANSFER',
    'CUSTOMER','PRODUCER','PRODUCT','PRODUCT_CATALOG_OPTION','COMMERCIAL_RULE','USER','COMPANY','BRANCH',
    'TREASURY_ACCOUNT','TREASURY_TRANSFER','OPERATIONAL_NOTE','OPERATIONAL_REMINDER','ORGANIZATION',
    'IMPORT_BATCH','FINANCIAL_MOVEMENT','OPENING_INVENTORY','ORGANIZATION_SUBSCRIPTION',
    'PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE'
));
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_catalog_scope CHECK (
    (entity_type IN ('PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE') AND organization_id IS NULL
        AND actor_platform_user_id IS NOT NULL AND branch_id IS NULL AND actor_user_id IS NULL)
    OR (entity_type NOT IN ('PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE') AND organization_id IS NOT NULL)
);
