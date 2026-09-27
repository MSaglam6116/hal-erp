-- E-Invoice Phase 2: e-Fatura/e-Arşiv routing for Sales via GİB's mükellef registry (CheckUser),
-- and an e-Arşiv adapter (send/status/cancel) alongside the existing e-Fatura one.

ALTER TABLE einvoice_submissions ADD COLUMN document_type VARCHAR(10) NOT NULL DEFAULT 'EFATURA';
ALTER TABLE einvoice_submissions ALTER COLUMN document_type DROP DEFAULT;
ALTER TABLE einvoice_submissions ADD COLUMN sale_id UUID REFERENCES sales(id);
ALTER TABLE einvoice_submissions ADD COLUMN web_key VARCHAR(200);
ALTER TABLE einvoice_submissions ALTER COLUMN receiver_alias DROP NOT NULL;

ALTER TABLE einvoice_submissions ADD CONSTRAINT ck_einvoice_submissions_document_type
    CHECK (document_type IN ('EFATURA','EARSIV'));
ALTER TABLE einvoice_submissions ADD CONSTRAINT ck_einvoice_submissions_receiver_alias_by_type
    CHECK ((document_type = 'EFATURA' AND receiver_alias IS NOT NULL AND length(btrim(receiver_alias)) > 0)
        OR (document_type = 'EARSIV'));
ALTER TABLE einvoice_submissions DROP CONSTRAINT ck_einvoice_submissions_status;
ALTER TABLE einvoice_submissions ADD CONSTRAINT ck_einvoice_submissions_status
    CHECK (status IN ('PENDING','PROCESSING','SUCCESS','FAILED','RETRY_WAIT','CANCELLED'));
CREATE INDEX idx_einvoice_submissions_sale ON einvoice_submissions(sale_id) WHERE sale_id IS NOT NULL;

CREATE FUNCTION enforce_einvoice_submission_sale_tenant() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE sale_organization_id UUID;
BEGIN
    IF NEW.sale_id IS NOT NULL THEN
        SELECT organization_id INTO STRICT sale_organization_id FROM sales WHERE id = NEW.sale_id;
        IF sale_organization_id IS DISTINCT FROM NEW.organization_id THEN
            RAISE EXCEPTION 'E-Invoice submission sale must belong to the same organization'
                USING ERRCODE = '23514';
        END IF;
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_einvoice_submission_sale_tenant BEFORE INSERT OR UPDATE ON einvoice_submissions
    FOR EACH ROW EXECUTE FUNCTION enforce_einvoice_submission_sale_tenant();

-- Cached CheckUser (GİB e-Fatura mükellef registry) results, one row per organization+VKN.
CREATE TABLE einvoice_taxpayer_checks (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    vkn VARCHAR(20) NOT NULL,
    registered BOOLEAN NOT NULL,
    gib_alias VARCHAR(200),
    gib_title VARCHAR(250),
    checked_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_einvoice_taxpayer_checks_org_vkn UNIQUE (organization_id, vkn),
    CONSTRAINT ck_einvoice_taxpayer_checks_vkn CHECK (vkn ~ '^\d{10,11}$'),
    CONSTRAINT ck_einvoice_taxpayer_checks_alias CHECK (
        (registered AND gib_alias IS NOT NULL AND length(btrim(gib_alias)) > 0) OR NOT registered
    )
);

-- A dedicated, year-aware, hyphen-free counter for Izibiz's strict 16-char document number format
-- (3-char series prefix + 4-digit year + 9-digit sequence). The existing business_number_sequences
-- mechanism always emits "PREFIX-000123" and has no year component, so it cannot produce this format;
-- this table follows the same atomic-counter shape without reusing that unrelated numbering scheme.
CREATE TABLE einvoice_number_sequences (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    series_prefix VARCHAR(3) NOT NULL,
    series_year INTEGER NOT NULL,
    current_value BIGINT NOT NULL CHECK (current_value >= 0),
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_einvoice_number_sequences UNIQUE (organization_id, series_prefix, series_year),
    CONSTRAINT ck_einvoice_number_sequences_prefix CHECK (series_prefix ~ '^[A-Z0-9]{3}$')
);

COMMENT ON TABLE einvoice_taxpayer_checks IS
    'Cached GİB e-Fatura mükellef registry lookups (Izibiz CheckUser), refreshed on a TTL by EInvoiceTaxpayerService. Drives e-Fatura vs e-Arşiv routing for Sales.';
COMMENT ON TABLE einvoice_number_sequences IS
    'Atomic per-organization, per-series, per-year counters for Izibiz''s 16-char document number format.';
