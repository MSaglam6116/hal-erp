-- HKS Phase 5B: quantity-aware coverage link between physical Lot and regulatory HksKunye.
-- HksLotAssociation is a distinct bridge aggregate. It never posts stock, never creates
-- inventory/financial movements, never completes a receipt, and never allocates sale quantities.
-- No HksKunyeAllocation, settlement, rüsum or icmal state is introduced.

-- Lot predates the HKS module and has no tenant-safe composite unique key yet. Its primary key
-- is already globally unique, so adding this composite unique is always satisfiable.
ALTER TABLE lots ADD CONSTRAINT uk_lots_tenant_identity UNIQUE(id, organization_id);

CREATE TABLE hks_lot_associations (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    kunye_id UUID NOT NULL,
    lot_id UUID NOT NULL,
    associated_quantity NUMERIC(19,3) NOT NULL,
    associated_unit VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    corrects_association_id UUID,
    released_at TIMESTAMPTZ,
    released_by_user_id UUID REFERENCES app_users(id),
    release_reason VARCHAR(500),
    created_by_user_id UUID NOT NULL REFERENCES app_users(id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_hks_lot_assoc_account_tenant
        FOREIGN KEY(account_id, organization_id) REFERENCES hks_accounts(id, organization_id),
    CONSTRAINT fk_hks_lot_assoc_kunye_tenant
        FOREIGN KEY(kunye_id, organization_id, account_id) REFERENCES hks_kunyes(id, organization_id, account_id),
    CONSTRAINT fk_hks_lot_assoc_lot_tenant
        FOREIGN KEY(lot_id, organization_id) REFERENCES lots(id, organization_id),
    CONSTRAINT uk_hks_lot_assoc_tenant_identity UNIQUE(id, organization_id, account_id),
    CONSTRAINT ck_hks_lot_assoc_status CHECK(status IN('ACTIVE','RELEASED','CORRECTED')),
    CONSTRAINT ck_hks_lot_assoc_unit CHECK(associated_unit IN('KG','PIECE','CRATE','BOX','BAG','BUNCH')),
    CONSTRAINT ck_hks_lot_assoc_quantity CHECK(associated_quantity > 0),
    CONSTRAINT ck_hks_lot_assoc_corrects_self CHECK(corrects_association_id IS NULL OR corrects_association_id <> id),
    CONSTRAINT ck_hks_lot_assoc_release CHECK(
        (status = 'ACTIVE' AND released_at IS NULL AND released_by_user_id IS NULL AND release_reason IS NULL)
        OR (status IN('RELEASED','CORRECTED') AND released_at IS NOT NULL AND released_by_user_id IS NOT NULL
            AND length(btrim(release_reason)) > 0)
    )
);

ALTER TABLE hks_lot_associations ADD CONSTRAINT fk_hks_lot_assoc_corrects_tenant
    FOREIGN KEY(corrects_association_id, organization_id, account_id)
    REFERENCES hks_lot_associations(id, organization_id, account_id);

-- At most one ACTIVE association per (künye, lot); a lot's own 1:1 receipt-item link already
-- makes lot_id itself the "source inbound line" key, so a 3-part key is unnecessary here.
CREATE UNIQUE INDEX uk_hks_lot_assoc_active
    ON hks_lot_associations(organization_id, account_id, kunye_id, lot_id) WHERE status = 'ACTIVE';
CREATE INDEX idx_hks_lot_assoc_kunye
    ON hks_lot_associations(organization_id, account_id, kunye_id, status);
CREATE INDEX idx_hks_lot_assoc_lot
    ON hks_lot_associations(organization_id, lot_id, status);

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
    'GOODS_RECEIPT','CONSIGNMENT_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT',
    'STOCK_ADJUSTMENT','STOCK_TRANSFER','CUSTOMER','PRODUCER','PRODUCT','PRODUCT_CATALOG_OPTION',
    'COMMERCIAL_RULE','USER','COMPANY','BRANCH','TREASURY_ACCOUNT','TREASURY_TRANSFER','OPERATIONAL_NOTE',
    'OPERATIONAL_REMINDER','ORGANIZATION','IMPORT_BATCH','FINANCIAL_MOVEMENT','OPENING_INVENTORY',
    'ORGANIZATION_SUBSCRIPTION','PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS',
    'SUBSCRIPTION_ORDER','HKS_ACCOUNT','HKS_WORKPLACE_MAPPING','HKS_REFERENCE_SYNC','HKS_PRODUCT_MAPPING',
    'HKS_INCOMING_OBSERVATION','HKS_INBOUND_SHIPMENT','HKS_NOTIFICATION','HKS_KUNYE','HKS_LOT_ASSOCIATION'
));

COMMENT ON TABLE hks_lot_associations IS
    'Tenant-safe, quantity-aware coverage link between one physical Lot and one regulatory HksKunye; describes provenance coverage only, never posts stock and never allocates sale quantities.';
COMMENT ON COLUMN hks_lot_associations.associated_quantity IS
    'Explicit, caller-declared portion of the lot''s physical quantity covered by this künye; never inferred from or equated with the künye''s remote regulatory quantity.';
COMMENT ON COLUMN hks_lot_associations.associated_unit IS
    'Must equal the lot''s own physical unit; no unit conversion is supported or assumed.';
COMMENT ON COLUMN hks_lot_associations.corrects_association_id IS
    'Points to the prior association this row corrects; the prior row is preserved with status=CORRECTED, never mutated or deleted.';
