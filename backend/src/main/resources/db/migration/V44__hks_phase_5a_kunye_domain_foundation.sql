-- HKS Phase 5A künye regulatory identity foundation. HksKunye is a separate aggregate from
-- HAL Lot: it owns regulatory identity/provenance only. No HksLotAssociation, HksKunyeAllocation,
-- inventory, financial, sale-notification, rüsum, settlement or icmal state is introduced.

CREATE TABLE hks_kunyes (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    external_kunye_no VARCHAR(200) NOT NULL,
    status VARCHAR(30) NOT NULL,
    remote_unique_id VARCHAR(500),
    unique_id_conflict BOOLEAN NOT NULL DEFAULT FALSE,
    discovery_observation_id UUID,
    source_notification_id UUID,
    reference_kunye_id UUID,
    reference_external_kunye_no VARCHAR(200),
    product_external_id VARCHAR(200),
    variety_external_id VARCHAR(200),
    quantity_unit_external_id VARCHAR(200),
    product_mapping_id UUID,
    initial_quantity NUMERIC(30,12),
    review_reason VARCHAR(500),
    source_operation VARCHAR(120),
    first_observed_at TIMESTAMPTZ NOT NULL,
    last_observed_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_hks_kunye_account_tenant
        FOREIGN KEY(account_id, organization_id) REFERENCES hks_accounts(id, organization_id),
    CONSTRAINT fk_hks_kunye_observation_tenant
        FOREIGN KEY(discovery_observation_id, organization_id, account_id)
        REFERENCES hks_incoming_observations(id, organization_id, account_id),
    CONSTRAINT fk_hks_kunye_notification_tenant
        FOREIGN KEY(source_notification_id, organization_id) REFERENCES hks_notifications(id, organization_id),
    CONSTRAINT fk_hks_kunye_product_mapping_tenant
        FOREIGN KEY(product_mapping_id, organization_id, account_id)
        REFERENCES hks_product_mappings(id, organization_id, account_id),
    CONSTRAINT uk_hks_kunye_tenant_identity UNIQUE(id, organization_id, account_id),
    CONSTRAINT uk_hks_kunye_external_no UNIQUE(organization_id, account_id, external_kunye_no),
    CONSTRAINT ck_hks_kunye_identity CHECK(length(btrim(external_kunye_no)) > 0),
    CONSTRAINT ck_hks_kunye_status CHECK(status IN(
        'DISCOVERED','VERIFIED','ACTIVE','EXHAUSTED','REQUIRES_REVIEW','SUPERSEDED'
    )),
    CONSTRAINT ck_hks_kunye_quantity CHECK(initial_quantity IS NULL OR initial_quantity >= 0),
    CONSTRAINT ck_hks_kunye_reference_self CHECK(reference_kunye_id IS NULL OR reference_kunye_id <> id),
    CONSTRAINT ck_hks_kunye_observed_order CHECK(last_observed_at >= first_observed_at)
);

ALTER TABLE hks_kunyes ADD CONSTRAINT fk_hks_kunye_reference_tenant
    FOREIGN KEY(reference_kunye_id, organization_id, account_id)
    REFERENCES hks_kunyes(id, organization_id, account_id);

CREATE INDEX idx_hks_kunye_account_status
    ON hks_kunyes(organization_id, account_id, status, last_observed_at DESC);
CREATE INDEX idx_hks_kunye_unique_id
    ON hks_kunyes(organization_id, account_id, remote_unique_id) WHERE remote_unique_id IS NOT NULL;
CREATE INDEX idx_hks_kunye_reference
    ON hks_kunyes(organization_id, account_id, reference_kunye_id) WHERE reference_kunye_id IS NOT NULL;
CREATE INDEX idx_hks_kunye_review
    ON hks_kunyes(organization_id, account_id, updated_at DESC) WHERE status = 'REQUIRES_REVIEW';

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
    'GOODS_RECEIPT','CONSIGNMENT_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT',
    'STOCK_ADJUSTMENT','STOCK_TRANSFER','CUSTOMER','PRODUCER','PRODUCT','PRODUCT_CATALOG_OPTION',
    'COMMERCIAL_RULE','USER','COMPANY','BRANCH','TREASURY_ACCOUNT','TREASURY_TRANSFER','OPERATIONAL_NOTE',
    'OPERATIONAL_REMINDER','ORGANIZATION','IMPORT_BATCH','FINANCIAL_MOVEMENT','OPENING_INVENTORY',
    'ORGANIZATION_SUBSCRIPTION','PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS',
    'SUBSCRIPTION_ORDER','HKS_ACCOUNT','HKS_WORKPLACE_MAPPING','HKS_REFERENCE_SYNC','HKS_PRODUCT_MAPPING',
    'HKS_INCOMING_OBSERVATION','HKS_INBOUND_SHIPMENT','HKS_NOTIFICATION','HKS_KUNYE'
));

COMMENT ON TABLE hks_kunyes IS
    'Local regulatory identity/provenance for one remote HKS künye per tenant/account; distinct from HAL Lot. No lot association, sale allocation, inventory or financial semantics.';
COMMENT ON COLUMN hks_kunyes.remote_unique_id IS
    'Opaque HKS UniqueId correlation evidence; never parsed as UUID and never treated as a proven idempotency key.';
COMMENT ON COLUMN hks_kunyes.unique_id_conflict IS
    'Set when distinct evidence rows reported different UniqueId values for the same künye; requires manual review.';
COMMENT ON COLUMN hks_kunyes.initial_quantity IS
    'Remote declared/initial quantity only, set once from the first observation that reports it; never physical or allocation quantity.';
