-- HKS Phase 2 stores account-scoped read observations only. It deliberately creates no
-- notification, künye, outbox, settlement, rüsum or business-transaction tables.

ALTER TABLE hks_accounts
    ADD COLUMN last_health_error_category VARCHAR(60),
    ADD COLUMN last_health_error_code VARCHAR(100),
    ADD COLUMN last_health_latency_ms BIGINT,
    ADD CONSTRAINT ck_hks_accounts_health_latency CHECK(last_health_latency_ms IS NULL OR last_health_latency_ms >= 0);

ALTER TABLE hks_workplace_mappings
    ADD COLUMN remote_verification_status VARCHAR(30) NOT NULL DEFAULT 'NOT_CHECKED',
    ADD COLUMN remote_display_name_snapshot VARCHAR(250),
    ADD COLUMN remotely_observed_at TIMESTAMPTZ,
    ADD COLUMN last_remote_verified_at TIMESTAMPTZ,
    ADD CONSTRAINT ck_hks_workplace_remote_verification CHECK(remote_verification_status IN(
        'NOT_CHECKED','OBSERVED','MISSING','CHANGED','REQUIRES_REVIEW'
    ));
CREATE INDEX idx_hks_workplace_remote_status
    ON hks_workplace_mappings(organization_id, account_id, remote_verification_status);

CREATE TABLE hks_reference_entries (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    dataset VARCHAR(80) NOT NULL,
    external_id VARCHAR(200) NOT NULL,
    parent_external_id VARCHAR(200) NOT NULL DEFAULT '',
    code VARCHAR(200),
    display_name VARCHAR(500),
    attributes_snapshot TEXT NOT NULL DEFAULT '',
    source_operation VARCHAR(120) NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    first_seen_at TIMESTAMPTZ NOT NULL,
    last_seen_at TIMESTAMPTZ NOT NULL,
    currently_observed BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_hks_reference_account_tenant
        FOREIGN KEY(account_id, organization_id) REFERENCES hks_accounts(id, organization_id),
    CONSTRAINT uk_hks_reference_identity
        UNIQUE(organization_id, account_id, dataset, external_id, parent_external_id),
    CONSTRAINT ck_hks_reference_identity CHECK(
        length(btrim(dataset)) > 0 AND length(btrim(external_id)) > 0
        AND length(content_hash) = 64 AND length(btrim(source_operation)) > 0
    )
);
CREATE INDEX idx_hks_reference_lookup
    ON hks_reference_entries(organization_id, account_id, dataset, parent_external_id, currently_observed);
CREATE INDEX idx_hks_reference_external
    ON hks_reference_entries(organization_id, account_id, dataset, external_id);

CREATE TABLE hks_reference_sync_states (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    dataset VARCHAR(80) NOT NULL,
    criteria_key VARCHAR(500) NOT NULL DEFAULT '',
    status VARCHAR(30) NOT NULL DEFAULT 'NEVER_SYNCED',
    last_attempt_at TIMESTAMPTZ,
    last_successful_sync_at TIMESTAMPTZ,
    last_failure_category VARCHAR(60),
    last_remote_error_code VARCHAR(100),
    cached_entry_count INTEGER NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_hks_reference_sync_account_tenant
        FOREIGN KEY(account_id, organization_id) REFERENCES hks_accounts(id, organization_id),
    CONSTRAINT uk_hks_reference_sync_scope
        UNIQUE(organization_id, account_id, dataset, criteria_key),
    CONSTRAINT ck_hks_reference_sync_status CHECK(status IN('NEVER_SYNCED','FRESH','STALE','SYNC_FAILED')),
    CONSTRAINT ck_hks_reference_sync_count CHECK(cached_entry_count >= 0)
);
CREATE INDEX idx_hks_reference_sync_account
    ON hks_reference_sync_states(organization_id, account_id, status, dataset);

CREATE TABLE hks_product_mappings (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    hks_product_id VARCHAR(200) NOT NULL,
    hks_variety_id VARCHAR(200) NOT NULL DEFAULT '',
    hks_quantity_unit_id VARCHAR(200) NOT NULL DEFAULT '',
    official_product_id UUID NOT NULL REFERENCES official_products(id),
    official_variant_id UUID REFERENCES official_product_variants(id),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING_APPROVAL',
    approved_at TIMESTAMPTZ,
    approved_by_user_id UUID REFERENCES app_users(id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_hks_product_mapping_account_tenant
        FOREIGN KEY(account_id, organization_id) REFERENCES hks_accounts(id, organization_id),
    CONSTRAINT uk_hks_product_mapping_external
        UNIQUE(organization_id, account_id, hks_product_id, hks_variety_id, hks_quantity_unit_id),
    CONSTRAINT ck_hks_product_mapping_ids CHECK(length(btrim(hks_product_id)) > 0),
    CONSTRAINT ck_hks_product_mapping_status CHECK(status IN('PENDING_APPROVAL','APPROVED','REJECTED')),
    CONSTRAINT ck_hks_product_mapping_approval CHECK(
        (status='APPROVED' AND approved_at IS NOT NULL AND approved_by_user_id IS NOT NULL)
        OR (status<>'APPROVED' AND approved_at IS NULL AND approved_by_user_id IS NULL)
    )
);
CREATE INDEX idx_hks_product_mapping_target
    ON hks_product_mappings(organization_id, account_id, official_product_id, official_variant_id, status);

CREATE FUNCTION enforce_hks_product_mapping_consistency() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.official_variant_id IS NOT NULL AND NOT EXISTS(
        SELECT 1 FROM official_product_variants variant
         WHERE variant.id = NEW.official_variant_id AND variant.product_id = NEW.official_product_id
    ) THEN
        RAISE EXCEPTION 'HKS product mapping variant must belong to its official product'
            USING ERRCODE = '23514';
    END IF;
    IF NEW.approved_by_user_id IS NOT NULL AND NOT EXISTS(
        SELECT 1 FROM app_users WHERE id = NEW.approved_by_user_id AND organization_id = NEW.organization_id
    ) THEN
        RAISE EXCEPTION 'HKS product mapping approver must belong to its organization'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_hks_product_mapping_consistency
    BEFORE INSERT OR UPDATE ON hks_product_mappings
    FOR EACH ROW EXECUTE FUNCTION enforce_hks_product_mapping_consistency();

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
    'GOODS_RECEIPT','CONSIGNMENT_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT',
    'STOCK_ADJUSTMENT','STOCK_TRANSFER','CUSTOMER','PRODUCER','PRODUCT','PRODUCT_CATALOG_OPTION',
    'COMMERCIAL_RULE','USER','COMPANY','BRANCH','TREASURY_ACCOUNT','TREASURY_TRANSFER','OPERATIONAL_NOTE',
    'OPERATIONAL_REMINDER','ORGANIZATION','IMPORT_BATCH','FINANCIAL_MOVEMENT','OPENING_INVENTORY',
    'ORGANIZATION_SUBSCRIPTION','PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS',
    'SUBSCRIPTION_ORDER','HKS_ACCOUNT','HKS_WORKPLACE_MAPPING','HKS_REFERENCE_SYNC','HKS_PRODUCT_MAPPING'
));
ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_action;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_action CHECK(action IN(
    'CREATE','UPDATE','COMPLETE','CANCEL','REVERSE','ACTIVATE','DEACTIVATE','ACCESS_UPDATE',
    'PASSWORD_RESET','PASSWORD_CHANGE','RISK_UPDATE','VALIDATE','CONFIRM','IMPORT','PROVISION',
    'CREDENTIAL_ROTATE','SYNC','VERIFY','QUERY'
));

COMMENT ON TABLE hks_reference_entries IS
    'Account-scoped HKS reference observations. External numeric identities remain opaque text.';
COMMENT ON TABLE hks_reference_sync_states IS
    'Safe sync freshness/failure metadata; failed or empty refreshes never delete the prior cache.';
COMMENT ON TABLE hks_product_mappings IS
    'Explicit administrator-approved bridge from live HKS IDs to the existing HAL official catalogue.';
