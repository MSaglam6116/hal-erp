ALTER TABLE app_users ADD CONSTRAINT uk_app_users_id_organization UNIQUE(id, organization_id);
ALTER TABLE subscription_orders DROP CONSTRAINT subscription_orders_created_by_user_id_fkey;
ALTER TABLE subscription_orders ADD CONSTRAINT fk_subscription_order_creator_scope
    FOREIGN KEY(created_by_user_id, organization_id) REFERENCES app_users(id, organization_id);
ALTER TABLE subscription_orders DROP CONSTRAINT subscription_orders_approved_subscription_id_fkey;
ALTER TABLE subscription_orders ADD CONSTRAINT fk_subscription_order_approved_scope
    FOREIGN KEY(approved_subscription_id, organization_id) REFERENCES organization_subscriptions(id, organization_id);

ALTER TABLE platform_payment_settings DROP CONSTRAINT ck_platform_payment_iban;
ALTER TABLE platform_payment_settings ADD CONSTRAINT ck_platform_payment_iban CHECK (
    iban ~ '^TR[0-9]{24}$'
    AND mod((substring(iban from 5) || '2927' || substring(iban from 3 for 2))::numeric, 97) = 1
);

ALTER TABLE subscription_orders ADD COLUMN receipt_sha256 VARCHAR(64);
ALTER TABLE subscription_orders DROP CONSTRAINT ck_subscription_order_receipt;
ALTER TABLE subscription_orders ADD CONSTRAINT ck_subscription_order_receipt CHECK (
    (receipt_storage_key IS NULL AND receipt_original_name IS NULL AND receipt_content_type IS NULL
        AND receipt_size_bytes IS NULL AND receipt_sha256 IS NULL)
    OR (receipt_storage_key IS NOT NULL AND receipt_original_name IS NOT NULL
        AND receipt_content_type IN ('application/pdf','image/jpeg','image/png')
        AND receipt_size_bytes BETWEEN 1 AND 2097152 AND receipt_sha256 ~ '^[a-f0-9]{64}$')
);

CREATE FUNCTION protect_subscription_order_snapshots() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.organization_id IS DISTINCT FROM OLD.organization_id
        OR NEW.product_id IS DISTINCT FROM OLD.product_id
        OR NEW.price_id IS DISTINCT FROM OLD.price_id
        OR NEW.product_sku_snapshot IS DISTINCT FROM OLD.product_sku_snapshot
        OR NEW.product_name_snapshot IS DISTINCT FROM OLD.product_name_snapshot
        OR NEW.duration_value_snapshot IS DISTINCT FROM OLD.duration_value_snapshot
        OR NEW.duration_unit_snapshot IS DISTINCT FROM OLD.duration_unit_snapshot
        OR NEW.net_amount_snapshot IS DISTINCT FROM OLD.net_amount_snapshot
        OR NEW.vat_rate_snapshot IS DISTINCT FROM OLD.vat_rate_snapshot
        OR NEW.vat_amount_snapshot IS DISTINCT FROM OLD.vat_amount_snapshot
        OR NEW.gross_amount_snapshot IS DISTINCT FROM OLD.gross_amount_snapshot
        OR NEW.currency_snapshot IS DISTINCT FROM OLD.currency_snapshot
        OR NEW.payment_account_holder_snapshot IS DISTINCT FROM OLD.payment_account_holder_snapshot
        OR NEW.payment_bank_name_snapshot IS DISTINCT FROM OLD.payment_bank_name_snapshot
        OR NEW.payment_iban_snapshot IS DISTINCT FROM OLD.payment_iban_snapshot
        OR NEW.payment_account_details_snapshot IS DISTINCT FROM OLD.payment_account_details_snapshot
        OR NEW.payment_instruction_snapshot IS DISTINCT FROM OLD.payment_instruction_snapshot
        OR NEW.tenant_note IS DISTINCT FROM OLD.tenant_note
        OR NEW.created_by_user_id IS DISTINCT FROM OLD.created_by_user_id
        OR NEW.created_at IS DISTINCT FROM OLD.created_at
    THEN RAISE EXCEPTION 'Subscription order snapshots are immutable'; END IF;
    RETURN NEW;
END; $$;
CREATE TRIGGER trg_subscription_order_snapshot_guard BEFORE UPDATE ON subscription_orders
    FOR EACH ROW EXECUTE FUNCTION protect_subscription_order_snapshots();

ALTER TABLE subscription_events ADD COLUMN order_id UUID REFERENCES subscription_orders(id);
CREATE INDEX idx_subscription_events_order ON subscription_events(order_id) WHERE order_id IS NOT NULL;
