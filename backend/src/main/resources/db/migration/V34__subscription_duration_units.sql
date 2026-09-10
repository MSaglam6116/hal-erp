ALTER TABLE platform_products ADD COLUMN duration_unit VARCHAR(10);
UPDATE platform_products SET duration_unit = 'MONTHS' WHERE duration_months IS NOT NULL;
ALTER TABLE platform_products RENAME COLUMN duration_months TO duration_value;
ALTER TABLE platform_products DROP CONSTRAINT ck_platform_product_duration;
ALTER TABLE platform_products DROP CONSTRAINT ck_platform_product_active_duration;
ALTER TABLE platform_products ADD CONSTRAINT ck_platform_product_duration CHECK (
    (duration_value IS NULL AND duration_unit IS NULL)
    OR (duration_unit = 'DAYS' AND duration_value BETWEEN 1 AND 3650)
    OR (duration_unit = 'MONTHS' AND duration_value BETWEEN 1 AND 120)
);
ALTER TABLE platform_products ADD CONSTRAINT ck_platform_product_active_duration CHECK (
    status <> 'ACTIVE' OR (duration_value IS NOT NULL AND duration_unit IS NOT NULL)
);

ALTER TABLE organization_subscriptions
    RENAME COLUMN product_duration_months_snapshot TO product_duration_value_snapshot;
ALTER TABLE organization_subscriptions ADD COLUMN product_duration_unit_snapshot VARCHAR(10);
UPDATE organization_subscriptions SET product_duration_unit_snapshot = 'MONTHS'
WHERE product_duration_value_snapshot IS NOT NULL;
ALTER TABLE organization_subscriptions DROP CONSTRAINT ck_subscription_commercial_snapshot;
ALTER TABLE organization_subscriptions ADD CONSTRAINT ck_subscription_duration_snapshot CHECK (
    (product_duration_value_snapshot IS NULL AND product_duration_unit_snapshot IS NULL)
    OR (product_duration_unit_snapshot = 'DAYS' AND product_duration_value_snapshot BETWEEN 1 AND 3650)
    OR (product_duration_unit_snapshot = 'MONTHS' AND product_duration_value_snapshot BETWEEN 1 AND 120)
);
ALTER TABLE organization_subscriptions ADD CONSTRAINT ck_subscription_commercial_snapshot CHECK (
    (price_id IS NULL AND agreed_net_amount IS NULL AND agreed_vat_rate IS NULL AND currency IS NULL)
    OR (price_id IS NOT NULL AND agreed_net_amount IS NOT NULL AND agreed_net_amount >= 0
        AND agreed_vat_rate IS NOT NULL AND agreed_vat_rate BETWEEN 0 AND 100
        AND currency IS NOT NULL AND currency = 'TRY'
        AND product_duration_value_snapshot IS NOT NULL
        AND product_duration_unit_snapshot IS NOT NULL)
);

CREATE OR REPLACE FUNCTION guard_platform_product_history() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        IF OLD.status <> 'DRAFT' OR OLD.first_sold_at IS NOT NULL
            OR EXISTS (SELECT 1 FROM subscription_events WHERE product_id = OLD.id)
            OR EXISTS (SELECT 1 FROM organization_subscriptions WHERE product_id = OLD.id)
        THEN RAISE EXCEPTION 'Used products must be archived, not deleted'; END IF;
        RETURN OLD;
    END IF;
    IF OLD.first_sold_at IS NOT NULL AND (
        NEW.first_sold_at IS DISTINCT FROM OLD.first_sold_at
        OR NEW.sku IS DISTINCT FROM OLD.sku
        OR NEW.duration_value IS DISTINCT FROM OLD.duration_value
        OR NEW.duration_unit IS DISTINCT FROM OLD.duration_unit
        OR NEW.product_family IS DISTINCT FROM OLD.product_family
    ) THEN RAISE EXCEPTION 'First sale and sold product identity are immutable'; END IF;
    IF NEW.deleted_at IS NOT NULL AND (
        EXISTS (SELECT 1 FROM subscription_events WHERE product_id = OLD.id)
        OR EXISTS (SELECT 1 FROM organization_subscriptions WHERE product_id = OLD.id)
    ) THEN RAISE EXCEPTION 'Referenced products cannot be removed'; END IF;
    RETURN NEW;
END; $$;
