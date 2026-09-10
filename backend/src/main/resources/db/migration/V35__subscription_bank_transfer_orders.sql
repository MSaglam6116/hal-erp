CREATE TABLE platform_payment_settings (
    id UUID PRIMARY KEY,
    setting_key VARCHAR(40) NOT NULL UNIQUE,
    account_holder_name VARCHAR(150) NOT NULL,
    bank_name VARCHAR(150) NOT NULL,
    iban VARCHAR(34) NOT NULL,
    account_details VARCHAR(300),
    instruction_text VARCHAR(2000) NOT NULL,
    active BOOLEAN NOT NULL,
    updated_by UUID NOT NULL REFERENCES platform_users(id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_platform_payment_setting_key CHECK (setting_key = 'SUBSCRIPTION_BANK_TRANSFER'),
    CONSTRAINT ck_platform_payment_iban CHECK (iban = upper(iban) AND iban !~ '\\s' AND length(iban) BETWEEN 15 AND 34),
    CONSTRAINT ck_platform_payment_text CHECK (btrim(account_holder_name) <> '' AND btrim(bank_name) <> '' AND btrim(instruction_text) <> '')
);

CREATE SEQUENCE subscription_order_reference_seq START WITH 1 INCREMENT BY 1 NO CYCLE;

CREATE TABLE subscription_orders (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    product_id UUID NOT NULL REFERENCES platform_products(id),
    price_id UUID NOT NULL,
    order_reference VARCHAR(40) NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL CHECK (status IN ('AWAITING_PAYMENT','PAYMENT_REPORTED','APPROVED','REJECTED','CANCELLED')),
    product_sku_snapshot VARCHAR(50) NOT NULL,
    product_name_snapshot VARCHAR(150) NOT NULL,
    duration_value_snapshot INTEGER NOT NULL,
    duration_unit_snapshot VARCHAR(10) NOT NULL,
    net_amount_snapshot NUMERIC(19,2) NOT NULL,
    vat_rate_snapshot NUMERIC(5,2) NOT NULL,
    vat_amount_snapshot NUMERIC(19,2) NOT NULL,
    gross_amount_snapshot NUMERIC(19,2) NOT NULL,
    currency_snapshot VARCHAR(3) NOT NULL,
    payment_account_holder_snapshot VARCHAR(150) NOT NULL,
    payment_bank_name_snapshot VARCHAR(150) NOT NULL,
    payment_iban_snapshot VARCHAR(34) NOT NULL,
    payment_account_details_snapshot VARCHAR(300),
    payment_instruction_snapshot VARCHAR(2000) NOT NULL,
    tenant_note VARCHAR(1000),
    transfer_date DATE,
    sender_account_name VARCHAR(150),
    payment_note VARCHAR(1000),
    receipt_storage_key VARCHAR(100),
    receipt_original_name VARCHAR(255),
    receipt_content_type VARCHAR(50),
    receipt_size_bytes BIGINT,
    created_by_user_id UUID NOT NULL REFERENCES app_users(id),
    submitted_at TIMESTAMPTZ,
    reviewed_at TIMESTAMPTZ,
    reviewed_by UUID REFERENCES platform_users(id),
    rejection_reason VARCHAR(1000),
    approved_subscription_id UUID REFERENCES organization_subscriptions(id),
    cancelled_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_subscription_order_price_product FOREIGN KEY(price_id, product_id) REFERENCES platform_product_prices(id, product_id),
    CONSTRAINT ck_subscription_order_duration CHECK (
        (duration_unit_snapshot = 'DAYS' AND duration_value_snapshot BETWEEN 1 AND 3650)
        OR (duration_unit_snapshot = 'MONTHS' AND duration_value_snapshot BETWEEN 1 AND 120)
    ),
    CONSTRAINT ck_subscription_order_amounts CHECK (
        net_amount_snapshot >= 0 AND vat_rate_snapshot BETWEEN 0 AND 100
        AND vat_amount_snapshot >= 0 AND gross_amount_snapshot = net_amount_snapshot + vat_amount_snapshot
        AND currency_snapshot = 'TRY'
    ),
    CONSTRAINT ck_subscription_order_receipt CHECK (
        (receipt_storage_key IS NULL AND receipt_original_name IS NULL AND receipt_content_type IS NULL AND receipt_size_bytes IS NULL)
        OR (receipt_storage_key IS NOT NULL AND receipt_original_name IS NOT NULL
            AND receipt_content_type IN ('application/pdf','image/jpeg','image/png')
            AND receipt_size_bytes BETWEEN 1 AND 2097152)
    ),
    CONSTRAINT ck_subscription_order_workflow CHECK (
        (status = 'AWAITING_PAYMENT' AND submitted_at IS NULL AND reviewed_at IS NULL AND reviewed_by IS NULL AND cancelled_at IS NULL)
        OR (status = 'PAYMENT_REPORTED' AND submitted_at IS NOT NULL AND transfer_date IS NOT NULL AND reviewed_at IS NULL AND reviewed_by IS NULL AND cancelled_at IS NULL)
        OR (status = 'APPROVED' AND submitted_at IS NOT NULL AND reviewed_at IS NOT NULL AND reviewed_by IS NOT NULL AND approved_subscription_id IS NOT NULL AND cancelled_at IS NULL)
        OR (status = 'REJECTED' AND submitted_at IS NOT NULL AND reviewed_at IS NOT NULL AND reviewed_by IS NOT NULL AND rejection_reason IS NOT NULL AND cancelled_at IS NULL)
        OR (status = 'CANCELLED' AND reviewed_at IS NULL AND reviewed_by IS NULL AND cancelled_at IS NOT NULL)
    )
);
CREATE UNIQUE INDEX uk_subscription_order_open_organization ON subscription_orders(organization_id)
    WHERE status IN ('AWAITING_PAYMENT','PAYMENT_REPORTED');
CREATE INDEX idx_subscription_order_tenant_history ON subscription_orders(organization_id, created_at DESC, id DESC);
CREATE INDEX idx_subscription_order_platform_review ON subscription_orders(status, submitted_at, id);

CREATE FUNCTION assign_and_protect_subscription_order_reference() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.order_reference IS NOT NULL THEN RAISE EXCEPTION 'Order reference is server generated'; END IF;
        NEW.order_reference := 'HAL-SIP-' || lpad(nextval('subscription_order_reference_seq')::text, 6, '0');
    ELSIF NEW.order_reference IS DISTINCT FROM OLD.order_reference THEN
        RAISE EXCEPTION 'Order reference is immutable';
    END IF;
    RETURN NEW;
END; $$;
CREATE TRIGGER trg_subscription_order_reference BEFORE INSERT OR UPDATE ON subscription_orders
    FOR EACH ROW EXECUTE FUNCTION assign_and_protect_subscription_order_reference();

ALTER TABLE subscription_events DROP CONSTRAINT subscription_events_event_type_check;
ALTER TABLE subscription_events ADD CONSTRAINT subscription_events_event_type_check CHECK (
    event_type IN ('MIGRATED','CREATED','ACTIVATED','EXTENDED','PRODUCT_CHANGED','SUSPENDED','REACTIVATED','CANCELLED','ORDER_APPROVED')
);

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_catalog_scope;
ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
    'GOODS_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT','STOCK_ADJUSTMENT','STOCK_TRANSFER',
    'CUSTOMER','PRODUCER','PRODUCT','PRODUCT_CATALOG_OPTION','COMMERCIAL_RULE','USER','COMPANY','BRANCH',
    'TREASURY_ACCOUNT','TREASURY_TRANSFER','OPERATIONAL_NOTE','OPERATIONAL_REMINDER','ORGANIZATION',
    'IMPORT_BATCH','FINANCIAL_MOVEMENT','OPENING_INVENTORY','ORGANIZATION_SUBSCRIPTION',
    'PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS','SUBSCRIPTION_ORDER'
));
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_catalog_scope CHECK (
    (entity_type IN ('PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS')
        AND organization_id IS NULL AND actor_platform_user_id IS NOT NULL AND branch_id IS NULL AND actor_user_id IS NULL)
    OR (entity_type NOT IN ('PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS')
        AND organization_id IS NOT NULL)
);
