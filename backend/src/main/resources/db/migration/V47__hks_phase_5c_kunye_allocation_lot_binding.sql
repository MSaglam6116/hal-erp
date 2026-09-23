-- HKS Phase 5C follow-up: an explicit, immutable, per-physical-row quantity ledger between a
-- CONFIRMED HksKunyeAllocation and the specific SaleItemLotAllocation row(s) it draws from.
--
-- Without this, two different künyes ACTIVE-associated with the same physical lot could each be
-- confirmed for that lot's full delivered quantity (double-counting), and releasing a lot's
-- HksLotAssociation could only be judged safe or unsafe via a live, boolean "does another active
-- lot exist" re-check that cannot see whether that alternative lot's own quantity is actually
-- sufficient. This table replaces both mechanisms: confirmation now consumes a real, shared,
-- per-row quantity ledger, and a binding is created once and never mutated or deleted afterward,
-- so a later release/correction of the HksLotAssociation can never retroactively invalidate the
-- proof of an already-CONFIRMED allocation. No HKS sales write notification (Phase 5D), rüsum
-- (5E) or settlement/icmal (5F) state is introduced. No live HKS requests are made here.

-- hks_kunye_allocations (V46) has no tenant-safe composite unique key yet; its primary key is
-- already globally unique, so adding this is always satisfiable, mirroring V45's addition of
-- uk_lots_tenant_identity to the pre-existing lots table.
ALTER TABLE hks_kunye_allocations ADD CONSTRAINT uk_hks_kunye_alloc_tenant_identity
    UNIQUE(id, organization_id, account_id);

CREATE TABLE hks_kunye_allocation_lot_bindings (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    kunye_allocation_id UUID NOT NULL,
    sale_item_lot_allocation_id UUID NOT NULL REFERENCES sale_item_lot_allocations(id),
    bound_quantity NUMERIC(19,3) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_hks_kab_account_tenant
        FOREIGN KEY(account_id, organization_id) REFERENCES hks_accounts(id, organization_id),
    CONSTRAINT fk_hks_kab_kunye_allocation_tenant
        FOREIGN KEY(kunye_allocation_id, organization_id, account_id)
        REFERENCES hks_kunye_allocations(id, organization_id, account_id),
    CONSTRAINT uk_hks_kab_allocation_physical_row UNIQUE(kunye_allocation_id, sale_item_lot_allocation_id),
    CONSTRAINT ck_hks_kab_quantity CHECK(bound_quantity > 0)
);

CREATE INDEX idx_hks_kab_physical_row
    ON hks_kunye_allocation_lot_bindings(organization_id, sale_item_lot_allocation_id);
CREATE INDEX idx_hks_kab_allocation
    ON hks_kunye_allocation_lot_bindings(organization_id, kunye_allocation_id);

-- sale_item_lot_allocations has no organization_id column of its own (only reachable via
-- sale_item_id -> sale_items -> sale_id -> sales), so tenant scope is enforced by a trigger
-- joining through both, mirroring enforce_hks_kunye_allocation_scope() from V46.
CREATE FUNCTION enforce_hks_kab_scope() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE physical_org UUID;
BEGIN
    SELECT s.organization_id INTO STRICT physical_org
      FROM sale_item_lot_allocations sila
      JOIN sale_items si ON si.id = sila.sale_item_id
      JOIN sales s ON s.id = si.sale_id
     WHERE sila.id = NEW.sale_item_lot_allocation_id;
    IF physical_org IS DISTINCT FROM NEW.organization_id THEN
        RAISE EXCEPTION 'HKS künye allocation lot binding physical row tenant mismatch' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_hks_kab_scope BEFORE INSERT ON hks_kunye_allocation_lot_bindings
    FOR EACH ROW EXECUTE FUNCTION enforce_hks_kab_scope();

-- Bindings are permanent evidence created once at confirmation time; they are never updated or
-- deleted, even if the allocation is later reversed or the backing HksLotAssociation is released.
CREATE FUNCTION protect_hks_kab_append_only() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN RAISE EXCEPTION 'HKS künye allocation lot bindings are append-only' USING ERRCODE = '23514'; END $$;
CREATE TRIGGER trg_hks_kab_append_only BEFORE UPDATE OR DELETE ON hks_kunye_allocation_lot_bindings
    FOR EACH ROW EXECUTE FUNCTION protect_hks_kab_append_only();

COMMENT ON TABLE hks_kunye_allocation_lot_bindings IS
    'Immutable, per-physical-row evidence of exactly how much of a SaleItemLotAllocation''s delivered quantity backs a CONFIRMED HksKunyeAllocation. The sum of bound_quantity for one sale_item_lot_allocation_id, across every künye, must never exceed that row''s own quantity - enforced by the application under the sale row lock, since Postgres has no native cross-row SUM CHECK constraint.';
COMMENT ON COLUMN hks_kunye_allocation_lot_bindings.bound_quantity IS
    'Explicit, precisely-attributed quantity; never a re-derived aggregate. This is the provable link between one confirmed künye allocation and one specific physical lot delivery.';
