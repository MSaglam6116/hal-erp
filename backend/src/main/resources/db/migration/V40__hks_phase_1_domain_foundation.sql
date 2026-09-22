-- HKS Phase 1 is deliberately local-only. This migration contains no remote HKS data,
-- endpoint, SOAP payload, legal rate or regulatory quantity state.

-- Administrative policy. Existing branches keep their historical purchase semantics.
ALTER TABLE branches ADD COLUMN operating_mode_policy VARCHAR(30) NOT NULL DEFAULT 'TRADER_ONLY';
ALTER TABLE branches ADD COLUMN default_business_mode VARCHAR(30) NOT NULL DEFAULT 'TRADER';
ALTER TABLE branches ADD CONSTRAINT ck_branches_operating_mode_policy CHECK (
    (operating_mode_policy = 'TRADER_ONLY' AND default_business_mode = 'TRADER')
    OR (operating_mode_policy = 'COMMISSION_AGENT_ONLY' AND default_business_mode = 'COMMISSION_AGENT')
    OR (operating_mode_policy = 'MIXED' AND default_business_mode IN ('TRADER','COMMISSION_AGENT'))
);

-- Entrusted inventory is a separate aggregate and never a disguised goods receipt.
CREATE TABLE consignment_receipts (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    company_id UUID NOT NULL REFERENCES companies(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    producer_id UUID NOT NULL REFERENCES producers(id),
    receipt_number VARCHAR(100) NOT NULL,
    receipt_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL,
    notes VARCHAR(1000),
    created_by_user_id UUID NOT NULL REFERENCES app_users(id),
    completed_by_user_id UUID REFERENCES app_users(id),
    completed_at TIMESTAMPTZ,
    reversed_by_user_id UUID REFERENCES app_users(id),
    reversed_at TIMESTAMPTZ,
    reversal_reason VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_consignment_receipts_org_number UNIQUE (organization_id, receipt_number),
    CONSTRAINT ck_consignment_receipts_number CHECK (btrim(receipt_number) <> ''),
    CONSTRAINT ck_consignment_receipts_status CHECK (status IN ('DRAFT','COMPLETED','REVERSED')),
    CONSTRAINT ck_consignment_receipts_lifecycle CHECK (
        (status = 'DRAFT' AND completed_at IS NULL AND completed_by_user_id IS NULL
            AND reversed_at IS NULL AND reversed_by_user_id IS NULL AND reversal_reason IS NULL)
        OR (status = 'COMPLETED' AND completed_at IS NOT NULL AND completed_by_user_id IS NOT NULL
            AND reversed_at IS NULL AND reversed_by_user_id IS NULL AND reversal_reason IS NULL)
        OR (status = 'REVERSED' AND completed_at IS NOT NULL AND completed_by_user_id IS NOT NULL
            AND reversed_at IS NOT NULL AND reversed_by_user_id IS NOT NULL
            AND length(btrim(reversal_reason)) > 0)
    )
);
CREATE INDEX idx_consignment_receipts_branch_date
    ON consignment_receipts(branch_id, receipt_date DESC, created_at DESC, id DESC);
CREATE INDEX idx_consignment_receipts_producer
    ON consignment_receipts(organization_id, producer_id, receipt_date DESC);
CREATE INDEX idx_consignment_receipts_branch_status
    ON consignment_receipts(branch_id, status);

CREATE FUNCTION enforce_consignment_receipt_tenant() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE company_organization_id UUID; branch_company_id UUID; producer_organization_id UUID;
BEGIN
    SELECT organization_id INTO STRICT company_organization_id FROM companies WHERE id = NEW.company_id;
    SELECT company_id INTO STRICT branch_company_id FROM branches WHERE id = NEW.branch_id;
    SELECT organization_id INTO STRICT producer_organization_id FROM producers WHERE id = NEW.producer_id;
    IF company_organization_id IS DISTINCT FROM NEW.organization_id
       OR branch_company_id IS DISTINCT FROM NEW.company_id
       OR producer_organization_id IS DISTINCT FROM NEW.organization_id
       OR NOT EXISTS (SELECT 1 FROM app_users WHERE id = NEW.created_by_user_id
                      AND organization_id = NEW.organization_id)
       OR (NEW.completed_by_user_id IS NOT NULL AND NOT EXISTS (
              SELECT 1 FROM app_users WHERE id = NEW.completed_by_user_id
              AND organization_id = NEW.organization_id))
       OR (NEW.reversed_by_user_id IS NOT NULL AND NOT EXISTS (
              SELECT 1 FROM app_users WHERE id = NEW.reversed_by_user_id
              AND organization_id = NEW.organization_id)) THEN
        RAISE EXCEPTION 'Consignment receipt resources must belong to the same organization and company'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_consignment_receipt_tenant BEFORE INSERT OR UPDATE ON consignment_receipts
    FOR EACH ROW EXECUTE FUNCTION enforce_consignment_receipt_tenant();

CREATE TABLE consignment_receipt_items (
    id UUID PRIMARY KEY,
    consignment_receipt_id UUID NOT NULL REFERENCES consignment_receipts(id),
    product_id UUID NOT NULL REFERENCES products(id),
    quantity NUMERIC(19,3) NOT NULL,
    unit VARCHAR(20) NOT NULL,
    unit_weight_kg NUMERIC(19,3),
    gross_weight_kg NUMERIC(19,3),
    tare_weight_kg NUMERIC(19,3),
    net_weight_kg NUMERIC(19,3),
    notes VARCHAR(500),
    CONSTRAINT uk_consignment_receipt_items_product_unit
        UNIQUE(consignment_receipt_id, product_id, unit),
    CONSTRAINT ck_consignment_receipt_items_quantity CHECK (quantity > 0),
    CONSTRAINT ck_consignment_receipt_items_unit CHECK (unit IN ('KG','PIECE','CRATE','BOX','BAG','BUNCH')),
    CONSTRAINT ck_consignment_receipt_items_weights CHECK (
        (unit_weight_kg IS NULL OR unit_weight_kg >= 0)
        AND (gross_weight_kg IS NULL OR gross_weight_kg >= 0)
        AND (tare_weight_kg IS NULL OR tare_weight_kg >= 0)
        AND (net_weight_kg IS NULL OR net_weight_kg >= 0)
    )
);
CREATE INDEX idx_consignment_receipt_items_receipt
    ON consignment_receipt_items(consignment_receipt_id);
CREATE INDEX idx_consignment_receipt_items_product
    ON consignment_receipt_items(product_id);

CREATE FUNCTION enforce_consignment_item_tenant() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE receipt_organization_id UUID; product_organization_id UUID;
BEGIN
    SELECT organization_id INTO STRICT receipt_organization_id
      FROM consignment_receipts WHERE id = NEW.consignment_receipt_id;
    SELECT organization_id INTO STRICT product_organization_id
      FROM products WHERE id = NEW.product_id;
    IF product_organization_id IS DISTINCT FROM receipt_organization_id THEN
        RAISE EXCEPTION 'Consignment receipt product must belong to the receipt organization'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_consignment_item_tenant BEFORE INSERT OR UPDATE ON consignment_receipt_items
    FOR EACH ROW EXECUTE FUNCTION enforce_consignment_item_tenant();

INSERT INTO business_number_types(number_type, table_name, column_name, prefix, legacy_pattern)
VALUES ('CONSIGNMENT_RECEIPT','consignment_receipts','receipt_number','EMK','^EMK-([0-9]+)$');
CREATE TRIGGER business_number_guard BEFORE INSERT OR UPDATE ON consignment_receipts
    FOR EACH ROW EXECUTE FUNCTION assign_and_protect_business_number();

-- Physical origin and economic acquisition are separate immutable facts. Every historical
-- lot predates consignment support and is therefore safely backfilled as PURCHASE.
ALTER TABLE lots ADD COLUMN acquisition_type VARCHAR(20) NOT NULL DEFAULT 'PURCHASE';
ALTER TABLE lots ADD COLUMN consignment_receipt_id UUID REFERENCES consignment_receipts(id);
ALTER TABLE lots ADD COLUMN consignment_receipt_item_id UUID REFERENCES consignment_receipt_items(id);
ALTER TABLE lots ADD CONSTRAINT ck_lots_acquisition_type
    CHECK (acquisition_type IN ('PURCHASE','CONSIGNMENT'));
CREATE UNIQUE INDEX uk_lots_consignment_receipt_item
    ON lots(consignment_receipt_item_id) WHERE consignment_receipt_item_id IS NOT NULL;
CREATE INDEX idx_lots_consignment_receipt ON lots(consignment_receipt_id);
CREATE INDEX idx_lots_acquisition ON lots(organization_id, acquisition_type, active);

ALTER TABLE lots DROP CONSTRAINT ck_lots_origin_type;
ALTER TABLE lots ADD CONSTRAINT ck_lots_origin_type CHECK(origin_type IN(
    'GOODS_RECEIPT','CONSIGNMENT_RECEIPT','STOCK_ADJUSTMENT','STOCK_TRANSFER','OPENING_INVENTORY'
));
ALTER TABLE lots DROP CONSTRAINT ck_lots_origin;
ALTER TABLE lots ADD CONSTRAINT ck_lots_origin CHECK(
    (origin_type='GOODS_RECEIPT' AND acquisition_type='PURCHASE'
        AND producer_id IS NOT NULL AND goods_receipt_id IS NOT NULL AND goods_receipt_item_id IS NOT NULL
        AND consignment_receipt_id IS NULL AND consignment_receipt_item_id IS NULL
        AND stock_adjustment_id IS NULL AND stock_transfer_id IS NULL AND source_lot_id IS NULL
        AND opening_inventory_id IS NULL AND opening_unit_cost IS NULL)
    OR (origin_type='CONSIGNMENT_RECEIPT' AND acquisition_type='CONSIGNMENT'
        AND producer_id IS NOT NULL AND goods_receipt_id IS NULL AND goods_receipt_item_id IS NULL
        AND consignment_receipt_id IS NOT NULL AND consignment_receipt_item_id IS NOT NULL
        AND stock_adjustment_id IS NULL AND stock_transfer_id IS NULL AND source_lot_id IS NULL
        AND opening_inventory_id IS NULL AND opening_unit_cost IS NULL)
    OR (origin_type='STOCK_ADJUSTMENT' AND acquisition_type='PURCHASE'
        AND producer_id IS NULL AND goods_receipt_id IS NULL AND goods_receipt_item_id IS NULL
        AND consignment_receipt_id IS NULL AND consignment_receipt_item_id IS NULL
        AND stock_adjustment_id IS NOT NULL AND stock_transfer_id IS NULL AND source_lot_id IS NULL
        AND opening_inventory_id IS NULL AND opening_unit_cost IS NULL)
    OR (origin_type='STOCK_TRANSFER'
        AND producer_id IS NULL AND goods_receipt_id IS NULL AND goods_receipt_item_id IS NULL
        AND consignment_receipt_id IS NULL AND consignment_receipt_item_id IS NULL
        AND stock_adjustment_id IS NULL AND stock_transfer_id IS NOT NULL AND source_lot_id IS NOT NULL
        AND opening_inventory_id IS NULL AND opening_unit_cost IS NULL)
    OR (origin_type='OPENING_INVENTORY' AND acquisition_type='PURCHASE'
        AND producer_id IS NULL AND goods_receipt_id IS NULL AND goods_receipt_item_id IS NULL
        AND consignment_receipt_id IS NULL AND consignment_receipt_item_id IS NULL
        AND stock_adjustment_id IS NULL AND stock_transfer_id IS NULL AND source_lot_id IS NULL
        AND opening_inventory_id IS NOT NULL)
);

ALTER TABLE inventory_movements DROP CONSTRAINT ck_inventory_movements_type;
ALTER TABLE inventory_movements ADD CONSTRAINT ck_inventory_movements_type CHECK(movement_type IN(
    'GOODS_RECEIPT','GOODS_RECEIPT_REVERSAL','CONSIGNMENT_RECEIPT','CONSIGNMENT_RECEIPT_REVERSAL',
    'SALE','SALE_RETURN','ADJUSTMENT_IN','ADJUSTMENT_OUT','WASTE','ADJUSTMENT_IN_REVERSAL',
    'ADJUSTMENT_OUT_REVERSAL','WASTE_REVERSAL','TRANSFER_IN','TRANSFER_OUT','STOCK_TRANSFER_OUT',
    'STOCK_TRANSFER_IN','STOCK_TRANSFER_OUT_REVERSAL','STOCK_TRANSFER_IN_REVERSAL',
    'OPENING_INVENTORY','OPENING_INVENTORY_REVERSAL'
));
ALTER TABLE inventory_movements DROP CONSTRAINT ck_inventory_movements_quantity_sign;
ALTER TABLE inventory_movements ADD CONSTRAINT ck_inventory_movements_quantity_sign CHECK(
    (movement_type IN('GOODS_RECEIPT','CONSIGNMENT_RECEIPT','SALE_RETURN','ADJUSTMENT_IN',
        'ADJUSTMENT_OUT_REVERSAL','WASTE_REVERSAL','TRANSFER_IN','STOCK_TRANSFER_IN',
        'STOCK_TRANSFER_OUT_REVERSAL','OPENING_INVENTORY') AND quantity > 0)
    OR (movement_type IN('GOODS_RECEIPT_REVERSAL','CONSIGNMENT_RECEIPT_REVERSAL','SALE','ADJUSTMENT_OUT',
        'WASTE','ADJUSTMENT_IN_REVERSAL','TRANSFER_OUT','STOCK_TRANSFER_OUT',
        'STOCK_TRANSFER_IN_REVERSAL','OPENING_INVENTORY_REVERSAL') AND quantity < 0)
);

-- Local credential/configuration state only. Ciphertext is authenticated AES-GCM output;
-- keys are deployment-owned and are never stored in this database.
CREATE TABLE hks_accounts (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    label VARCHAR(150) NOT NULL,
    environment_profile VARCHAR(80),
    account_mode VARCHAR(20) NOT NULL DEFAULT 'READ_ONLY',
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    health_status VARCHAR(30) NOT NULL DEFAULT 'NOT_CHECKED',
    last_health_check_at TIMESTAMPTZ,
    credential_ciphertext BYTEA NOT NULL,
    credential_nonce BYTEA NOT NULL,
    credential_format_version SMALLINT NOT NULL,
    credential_key_version INTEGER NOT NULL,
    credential_version BIGINT NOT NULL DEFAULT 1,
    credentials_updated_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_hks_accounts_id_organization UNIQUE(id, organization_id),
    CONSTRAINT ck_hks_accounts_label CHECK (length(btrim(label)) > 0),
    CONSTRAINT ck_hks_accounts_mode CHECK (account_mode IN ('READ_ONLY','READ_WRITE')),
    CONSTRAINT ck_hks_accounts_health CHECK (health_status IN ('NOT_CHECKED','HEALTHY','UNHEALTHY')),
    CONSTRAINT ck_hks_accounts_ciphertext CHECK (octet_length(credential_ciphertext) > 16),
    CONSTRAINT ck_hks_accounts_nonce CHECK (octet_length(credential_nonce) = 12),
    CONSTRAINT ck_hks_accounts_versions CHECK (
        credential_format_version > 0 AND credential_key_version > 0 AND credential_version > 0
    )
);
CREATE UNIQUE INDEX uk_hks_accounts_org_label
    ON hks_accounts(organization_id, lower(label));
CREATE INDEX idx_hks_accounts_org_enabled
    ON hks_accounts(organization_id, enabled, label);

CREATE TABLE hks_workplace_mappings (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    branch_id UUID NOT NULL REFERENCES branches(id),
    external_workplace_type VARCHAR(80) NOT NULL,
    external_id VARCHAR(200) NOT NULL,
    display_name_snapshot VARCHAR(250),
    verification_status VARCHAR(30) NOT NULL DEFAULT 'UNVERIFIED',
    active BOOLEAN NOT NULL DEFAULT FALSE,
    verified_at TIMESTAMPTZ,
    verified_by_user_id UUID REFERENCES app_users(id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_hks_workplace_account_tenant
        FOREIGN KEY(account_id, organization_id) REFERENCES hks_accounts(id, organization_id),
    -- Phase 0 intentionally leaves workplace cardinality open. Prevent duplicate edges,
    -- but permit multiple local branches to reference the same external workplace.
    CONSTRAINT uk_hks_workplace_mapping_edge
        UNIQUE(organization_id, account_id, branch_id, external_workplace_type, external_id),
    CONSTRAINT ck_hks_workplace_external_values CHECK (
        length(btrim(external_workplace_type)) > 0 AND length(btrim(external_id)) > 0
    ),
    CONSTRAINT ck_hks_workplace_verification CHECK (
        (verification_status = 'UNVERIFIED' AND verified_at IS NULL AND verified_by_user_id IS NULL AND active = FALSE)
        OR (verification_status = 'APPROVED' AND verified_at IS NOT NULL AND verified_by_user_id IS NOT NULL)
    )
);
CREATE INDEX idx_hks_workplace_org_branch
    ON hks_workplace_mappings(organization_id, branch_id, active);
CREATE INDEX idx_hks_workplace_account
    ON hks_workplace_mappings(organization_id, account_id, active);

CREATE FUNCTION enforce_hks_workplace_tenant() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE branch_organization_id UUID;
BEGIN
    SELECT company.organization_id INTO STRICT branch_organization_id
      FROM branches branch JOIN companies company ON company.id = branch.company_id
     WHERE branch.id = NEW.branch_id;
    IF branch_organization_id IS DISTINCT FROM NEW.organization_id
       OR (NEW.verified_by_user_id IS NOT NULL AND NOT EXISTS (
              SELECT 1 FROM app_users WHERE id = NEW.verified_by_user_id
              AND organization_id = NEW.organization_id)) THEN
        RAISE EXCEPTION 'HKS workplace branch and account must belong to the same organization'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_hks_workplace_tenant BEFORE INSERT OR UPDATE ON hks_workplace_mappings
    FOR EACH ROW EXECUTE FUNCTION enforce_hks_workplace_tenant();

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_catalog_scope;
ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
    'GOODS_RECEIPT','CONSIGNMENT_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT',
    'STOCK_ADJUSTMENT','STOCK_TRANSFER','CUSTOMER','PRODUCER','PRODUCT','PRODUCT_CATALOG_OPTION',
    'COMMERCIAL_RULE','USER','COMPANY','BRANCH','TREASURY_ACCOUNT','TREASURY_TRANSFER','OPERATIONAL_NOTE',
    'OPERATIONAL_REMINDER','ORGANIZATION','IMPORT_BATCH','FINANCIAL_MOVEMENT','OPENING_INVENTORY',
    'ORGANIZATION_SUBSCRIPTION','PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS',
    'SUBSCRIPTION_ORDER','HKS_ACCOUNT','HKS_WORKPLACE_MAPPING'
));
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_catalog_scope CHECK (
    (entity_type IN ('PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS')
        AND organization_id IS NULL AND actor_platform_user_id IS NOT NULL AND branch_id IS NULL AND actor_user_id IS NULL)
    OR (entity_type NOT IN ('PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS')
        AND organization_id IS NOT NULL)
);
ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_action;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_action CHECK(action IN(
    'CREATE','UPDATE','COMPLETE','CANCEL','REVERSE','ACTIVATE','DEACTIVATE','ACCESS_UPDATE',
    'PASSWORD_RESET','PASSWORD_CHANGE','RISK_UPDATE','VALIDATE','CONFIRM','IMPORT','PROVISION',
    'CREDENTIAL_ROTATE'
));

COMMENT ON COLUMN lots.acquisition_type IS
    'Immutable economic provenance. It is independent from future HKS regulatory identity.';
COMMENT ON TABLE hks_accounts IS
    'Tenant-owned local HKS configuration. Contains ciphertext only; no network endpoint or executable adapter.';
COMMENT ON TABLE hks_workplace_mappings IS
    'Administrator-approved local branch to external HKS workplace identity mapping; no remote verification in Phase 1.';
