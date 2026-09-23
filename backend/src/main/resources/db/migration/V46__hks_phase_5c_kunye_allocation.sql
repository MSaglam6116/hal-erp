-- HKS Phase 5C: explicit regulatory quantity allocation of a SaleItem against an HksKunye.
-- HksKunyeAllocation is a distinct bridge aggregate. It never posts stock, never creates
-- inventory/financial movements, never touches sale_item_lot_allocations, and never completes or
-- cancels a sale. No HKS sales write notification (Phase 5D), rüsum (5E) or settlement/icmal (5F)
-- state is introduced. No live HKS requests are made by this migration or the code it supports.

-- sale_items has no organization_id column of its own (only reachable via sale_id -> sales), so a
-- tenant-safe composite FK is not possible without denormalizing/backfilling that table, which is
-- out of scope. Tenant scope is instead enforced by a BEFORE INSERT/UPDATE trigger that joins
-- sale_items -> sales, mirroring the enforce_hks_notification_scope() approach from V43.
CREATE TABLE hks_kunye_allocations (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    sale_item_id UUID NOT NULL REFERENCES sale_items(id),
    kunye_id UUID NOT NULL,
    allocated_quantity NUMERIC(19,3) NOT NULL,
    allocated_unit VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    review_reason VARCHAR(500),
    confirmed_at TIMESTAMPTZ,
    released_at TIMESTAMPTZ,
    released_by_user_id UUID REFERENCES app_users(id),
    release_reason VARCHAR(500),
    created_by_user_id UUID NOT NULL REFERENCES app_users(id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_hks_kunye_alloc_account_tenant
        FOREIGN KEY(account_id, organization_id) REFERENCES hks_accounts(id, organization_id),
    CONSTRAINT fk_hks_kunye_alloc_kunye_tenant
        FOREIGN KEY(kunye_id, organization_id, account_id) REFERENCES hks_kunyes(id, organization_id, account_id),
    CONSTRAINT ck_hks_kunye_alloc_status CHECK(status IN('RESERVED','CONFIRMED','RELEASED','REVERSED','REQUIRES_REVIEW')),
    CONSTRAINT ck_hks_kunye_alloc_unit CHECK(allocated_unit IN('KG','PIECE','CRATE','BOX','BAG','BUNCH')),
    CONSTRAINT ck_hks_kunye_alloc_quantity CHECK(allocated_quantity > 0),
    CONSTRAINT ck_hks_kunye_alloc_review CHECK(status <> 'REQUIRES_REVIEW' OR review_reason IS NOT NULL),
    CONSTRAINT ck_hks_kunye_alloc_confirmation CHECK(
        (status IN('CONFIRMED','REVERSED') AND confirmed_at IS NOT NULL)
        OR (status IN('RESERVED','RELEASED','REQUIRES_REVIEW') AND confirmed_at IS NULL)
    ),
    CONSTRAINT ck_hks_kunye_alloc_release CHECK(
        (status IN('RELEASED','REVERSED') AND released_at IS NOT NULL AND released_by_user_id IS NOT NULL
            AND length(btrim(release_reason)) > 0)
        OR (status NOT IN('RELEASED','REVERSED') AND released_at IS NULL AND released_by_user_id IS NULL
            AND release_reason IS NULL)
    )
);

-- At most one occupying (capacity-consuming) allocation per künye/sale-item pair. RELEASED and
-- REVERSED rows are preserved as history and are deliberately excluded from this index.
CREATE UNIQUE INDEX uk_hks_kunye_alloc_occupying
    ON hks_kunye_allocations(organization_id, account_id, kunye_id, sale_item_id)
    WHERE status IN('RESERVED','CONFIRMED','REQUIRES_REVIEW');
CREATE INDEX idx_hks_kunye_alloc_kunye
    ON hks_kunye_allocations(organization_id, account_id, kunye_id, status);
CREATE INDEX idx_hks_kunye_alloc_sale_item
    ON hks_kunye_allocations(organization_id, sale_item_id, status);

CREATE FUNCTION enforce_hks_kunye_allocation_scope() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE sale_org UUID;
BEGIN
    SELECT s.organization_id INTO STRICT sale_org
      FROM sale_items si JOIN sales s ON s.id = si.sale_id
     WHERE si.id = NEW.sale_item_id;
    IF sale_org IS DISTINCT FROM NEW.organization_id THEN
        RAISE EXCEPTION 'HKS künye allocation sale item tenant mismatch' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_hks_kunye_allocation_scope BEFORE INSERT OR UPDATE ON hks_kunye_allocations
    FOR EACH ROW EXECUTE FUNCTION enforce_hks_kunye_allocation_scope();

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
    'GOODS_RECEIPT','CONSIGNMENT_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT',
    'STOCK_ADJUSTMENT','STOCK_TRANSFER','CUSTOMER','PRODUCER','PRODUCT','PRODUCT_CATALOG_OPTION',
    'COMMERCIAL_RULE','USER','COMPANY','BRANCH','TREASURY_ACCOUNT','TREASURY_TRANSFER','OPERATIONAL_NOTE',
    'OPERATIONAL_REMINDER','ORGANIZATION','IMPORT_BATCH','FINANCIAL_MOVEMENT','OPENING_INVENTORY',
    'ORGANIZATION_SUBSCRIPTION','PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS',
    'SUBSCRIPTION_ORDER','HKS_ACCOUNT','HKS_WORKPLACE_MAPPING','HKS_REFERENCE_SYNC','HKS_PRODUCT_MAPPING',
    'HKS_INCOMING_OBSERVATION','HKS_INBOUND_SHIPMENT','HKS_NOTIFICATION','HKS_KUNYE','HKS_LOT_ASSOCIATION',
    'HKS_KUNYE_ALLOCATION'
));

COMMENT ON TABLE hks_kunye_allocations IS
    'Tenant-safe regulatory allocation of a SaleItem against an HksKunye; never posts stock, never allocates physical lots, never creates financial movements.';
COMMENT ON COLUMN hks_kunye_allocations.allocated_quantity IS
    'Explicit, caller-declared regulatory quantity drawn from the künye; never inferred from HksKunye.initialQuantity alone or treated as a live remote balance.';
COMMENT ON COLUMN hks_kunye_allocations.confirmed_at IS
    'Preserved even after a REVERSED transition - reversal compensates a confirmed allocation, it never erases that it was once confirmed.';
