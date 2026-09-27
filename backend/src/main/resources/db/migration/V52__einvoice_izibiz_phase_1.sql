-- E-Invoice (Izibiz) Phase 1: local-only account configuration and submission tracking.
-- Ciphertext-only credential storage mirrors hks_accounts; keys are deployment-owned and are
-- never stored in this database. Transport itself defaults to disabled (halerp.einvoice.transport.enabled).

CREATE TABLE einvoice_accounts (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    label VARCHAR(150) NOT NULL,
    environment_profile VARCHAR(80),
    sender_vkn VARCHAR(20) NOT NULL,
    sender_alias VARCHAR(200) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    health_status VARCHAR(30) NOT NULL DEFAULT 'NOT_CHECKED',
    last_health_check_at TIMESTAMPTZ,
    last_health_error_category VARCHAR(60),
    last_health_error_code VARCHAR(100),
    last_health_latency_ms BIGINT,
    credential_ciphertext BYTEA NOT NULL,
    credential_nonce BYTEA NOT NULL,
    credential_format_version SMALLINT NOT NULL,
    credential_key_version INTEGER NOT NULL,
    credential_version BIGINT NOT NULL DEFAULT 1,
    credentials_updated_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_einvoice_accounts_id_organization UNIQUE(id, organization_id),
    CONSTRAINT ck_einvoice_accounts_label CHECK (length(btrim(label)) > 0),
    CONSTRAINT ck_einvoice_accounts_sender_vkn CHECK (sender_vkn ~ '^\d{10,11}$'),
    CONSTRAINT ck_einvoice_accounts_sender_alias CHECK (length(btrim(sender_alias)) > 0),
    CONSTRAINT ck_einvoice_accounts_health CHECK (health_status IN ('NOT_CHECKED','HEALTHY','UNHEALTHY')),
    CONSTRAINT ck_einvoice_accounts_ciphertext CHECK (octet_length(credential_ciphertext) > 16),
    CONSTRAINT ck_einvoice_accounts_nonce CHECK (octet_length(credential_nonce) = 12),
    CONSTRAINT ck_einvoice_accounts_versions CHECK (
        credential_format_version > 0 AND credential_key_version > 0 AND credential_version > 0
    )
);
CREATE UNIQUE INDEX uk_einvoice_accounts_org_label
    ON einvoice_accounts(organization_id, lower(label));
CREATE INDEX idx_einvoice_accounts_org_enabled
    ON einvoice_accounts(organization_id, enabled, label);

CREATE TABLE einvoice_submissions (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    invoice_number VARCHAR(16) NOT NULL,
    invoice_uuid VARCHAR(40) NOT NULL,
    receiver_vkn VARCHAR(20) NOT NULL,
    receiver_alias VARCHAR(200) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    gib_status_code VARCHAR(10),
    gib_status_description VARCHAR(300),
    last_error_category VARCHAR(60),
    last_error_message VARCHAR(500),
    attempt_count INTEGER NOT NULL DEFAULT 0,
    sent_at TIMESTAMPTZ,
    last_checked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_einvoice_submissions_account_tenant
        FOREIGN KEY(account_id, organization_id) REFERENCES einvoice_accounts(id, organization_id),
    CONSTRAINT uk_einvoice_submissions_org_invoice_number UNIQUE(organization_id, invoice_number),
    CONSTRAINT ck_einvoice_submissions_invoice_number CHECK (invoice_number ~ '^[A-Z0-9]{16}$'),
    CONSTRAINT ck_einvoice_submissions_receiver_vkn CHECK (receiver_vkn ~ '^\d{10,11}$'),
    CONSTRAINT ck_einvoice_submissions_receiver_alias CHECK (length(btrim(receiver_alias)) > 0),
    CONSTRAINT ck_einvoice_submissions_status CHECK (status IN ('PENDING','PROCESSING','SUCCESS','FAILED','RETRY_WAIT')),
    CONSTRAINT ck_einvoice_submissions_attempt_count CHECK (attempt_count >= 0)
);
CREATE INDEX idx_einvoice_submissions_org_status
    ON einvoice_submissions(organization_id, status, created_at DESC);
CREATE INDEX idx_einvoice_submissions_account
    ON einvoice_submissions(organization_id, account_id, created_at DESC);

CREATE FUNCTION enforce_einvoice_submission_tenant() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE account_organization_id UUID;
BEGIN
    SELECT organization_id INTO STRICT account_organization_id
      FROM einvoice_accounts WHERE id = NEW.account_id;
    IF account_organization_id IS DISTINCT FROM NEW.organization_id THEN
        RAISE EXCEPTION 'E-Invoice submission account must belong to the same organization'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_einvoice_submission_tenant BEFORE INSERT OR UPDATE ON einvoice_submissions
    FOR EACH ROW EXECUTE FUNCTION enforce_einvoice_submission_tenant();

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
    'GOODS_RECEIPT','CONSIGNMENT_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT',
    'STOCK_ADJUSTMENT','STOCK_TRANSFER','CUSTOMER','PRODUCER','PRODUCT','PRODUCT_CATALOG_OPTION',
    'COMMERCIAL_RULE','USER','COMPANY','BRANCH','TREASURY_ACCOUNT','TREASURY_TRANSFER','OPERATIONAL_NOTE',
    'OPERATIONAL_REMINDER','ORGANIZATION','IMPORT_BATCH','FINANCIAL_MOVEMENT','OPENING_INVENTORY',
    'ORGANIZATION_SUBSCRIPTION','PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS',
    'SUBSCRIPTION_ORDER','HKS_ACCOUNT','HKS_WORKPLACE_MAPPING','HKS_REFERENCE_SYNC','HKS_PRODUCT_MAPPING',
    'HKS_INCOMING_OBSERVATION','HKS_INBOUND_SHIPMENT','HKS_NOTIFICATION','HKS_KUNYE','HKS_LOT_ASSOCIATION',
    'HKS_KUNYE_ALLOCATION','HKS_RUSUM_ASSESSMENT','PRODUCER_CONSIGNMENT_SETTLEMENT',
    'EINVOICE_ACCOUNT','EINVOICE_SUBMISSION'
));

COMMENT ON TABLE einvoice_accounts IS
    'Tenant-owned local e-Invoice provider account configuration (Izibiz). Ciphertext only; no network endpoint or executable adapter.';
COMMENT ON TABLE einvoice_submissions IS
    'Local tracking of an invoice handed to the e-document provider. status mirrors the future integration job model (PENDING/PROCESSING/SUCCESS/FAILED/RETRY_WAIT); GİB confirmation is read back via GetInvoiceStatus, never inferred locally.';
