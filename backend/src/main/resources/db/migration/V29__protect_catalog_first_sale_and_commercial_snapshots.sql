-- V28 has already been exercised against the configured database. Keep its
-- checksum stable and add these integrity guards as a forward-only migration.
ALTER TABLE organization_subscriptions DROP CONSTRAINT ck_subscription_commercial_snapshot;
ALTER TABLE organization_subscriptions ADD CONSTRAINT ck_subscription_commercial_snapshot CHECK (
    (price_id IS NULL AND agreed_net_amount IS NULL AND agreed_vat_rate IS NULL AND currency IS NULL)
    OR (price_id IS NOT NULL AND agreed_net_amount IS NOT NULL AND agreed_net_amount >= 0
        AND agreed_vat_rate IS NOT NULL AND agreed_vat_rate BETWEEN 0 AND 100
        AND currency IS NOT NULL AND currency = 'TRY'
        AND product_duration_months_snapshot IS NOT NULL AND product_duration_months_snapshot BETWEEN 1 AND 120)
);
ALTER TABLE organization_subscriptions ADD CONSTRAINT ck_subscription_sku_snapshot
    CHECK (plan_code = product_sku_snapshot);

CREATE FUNCTION guard_platform_product_history() RETURNS TRIGGER LANGUAGE plpgsql AS $$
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
        OR NEW.sku IS DISTINCT FROM OLD.sku OR NEW.duration_months IS DISTINCT FROM OLD.duration_months
        OR NEW.product_family IS DISTINCT FROM OLD.product_family
    ) THEN RAISE EXCEPTION 'First sale and sold product identity are immutable'; END IF;
    IF NEW.deleted_at IS NOT NULL AND (
        EXISTS (SELECT 1 FROM subscription_events WHERE product_id = OLD.id)
        OR EXISTS (SELECT 1 FROM organization_subscriptions WHERE product_id = OLD.id)
    ) THEN RAISE EXCEPTION 'Referenced products cannot be removed'; END IF;
    RETURN NEW;
END; $$;
CREATE TRIGGER trg_platform_product_history_guard BEFORE UPDATE OR DELETE ON platform_products
    FOR EACH ROW EXECUTE FUNCTION guard_platform_product_history();
