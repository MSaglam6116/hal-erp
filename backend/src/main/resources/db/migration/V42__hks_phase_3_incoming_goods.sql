-- HKS Phase 3 stores immutable remote read observations and a controlled local draft
-- workflow. It creates no regulatory künye, HKS write/outbox, settlement or rüsum state.

CREATE TABLE hks_incoming_observations (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    source_operation VARCHAR(120) NOT NULL,
    correlation_key VARCHAR(600) NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    observation_sequence INTEGER NOT NULL,
    supersedes_observation_id UUID REFERENCES hks_incoming_observations(id),
    remote_unique_id VARCHAR(500),
    external_kunye_no VARCHAR(200),
    notification_date_raw VARCHAR(100),
    vehicle_plate VARCHAR(100),
    document_number VARCHAR(250),
    document_type_external_id VARCHAR(200),
    sender_identifier VARCHAR(100),
    sender_name VARCHAR(500),
    producer_identifier VARCHAR(100),
    producer_name VARCHAR(500),
    owner_identifier VARCHAR(100),
    owner_name VARCHAR(500),
    destination_workplace_external_id VARCHAR(200),
    product_external_id VARCHAR(200),
    variety_external_id VARCHAR(200),
    product_name VARCHAR(500),
    variety_name VARCHAR(500),
    quantity_unit_external_id VARCHAR(200),
    quantity_unit_name VARCHAR(100),
    production_method_external_id VARCHAR(200),
    production_method_name VARCHAR(500),
    production_place VARCHAR(500),
    production_date_raw VARCHAR(100),
    route_from VARCHAR(500),
    route_to VARCHAR(500),
    declared_quantity NUMERIC(30,12),
    remaining_quantity NUMERIC(30,12),
    remote_purchase_price NUMERIC(30,8),
    observed_at TIMESTAMPTZ NOT NULL,
    imported_by_user_id UUID NOT NULL REFERENCES app_users(id),
    CONSTRAINT fk_hks_incoming_account_tenant
        FOREIGN KEY(account_id, organization_id) REFERENCES hks_accounts(id, organization_id),
    CONSTRAINT uk_hks_incoming_scope UNIQUE(id, organization_id, account_id),
    CONSTRAINT uk_hks_incoming_replay
        UNIQUE(organization_id, account_id, source_operation, correlation_key, content_hash),
    CONSTRAINT uk_hks_incoming_version
        UNIQUE(organization_id, account_id, source_operation, correlation_key, observation_sequence),
    CONSTRAINT ck_hks_incoming_identity CHECK(
        length(btrim(source_operation)) > 0 AND length(btrim(correlation_key)) > 0
        AND length(content_hash) = 64 AND observation_sequence > 0
    ),
    CONSTRAINT ck_hks_incoming_quantities CHECK(
        (declared_quantity IS NULL OR declared_quantity >= 0)
        AND (remaining_quantity IS NULL OR remaining_quantity >= 0)
        AND (remote_purchase_price IS NULL OR remote_purchase_price >= 0)
    )
);
CREATE INDEX idx_hks_incoming_account_date
    ON hks_incoming_observations(organization_id, account_id, observed_at DESC, id DESC);
CREATE INDEX idx_hks_incoming_unique_id
    ON hks_incoming_observations(organization_id, account_id, remote_unique_id)
    WHERE remote_unique_id IS NOT NULL;
CREATE INDEX idx_hks_incoming_kunye
    ON hks_incoming_observations(organization_id, account_id, external_kunye_no)
    WHERE external_kunye_no IS NOT NULL;
CREATE INDEX idx_hks_incoming_grouping
    ON hks_incoming_observations(organization_id, account_id, vehicle_plate, document_number, notification_date_raw);

CREATE FUNCTION prevent_hks_incoming_observation_update() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'HKS incoming observations are immutable'
        USING ERRCODE = '23514';
END $$;
CREATE TRIGGER trg_hks_incoming_observation_immutable
    BEFORE UPDATE ON hks_incoming_observations
    FOR EACH ROW EXECUTE FUNCTION prevent_hks_incoming_observation_update();

CREATE TABLE inbound_shipment_drafts (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    branch_id UUID NOT NULL REFERENCES branches(id),
    workplace_mapping_id UUID REFERENCES hks_workplace_mappings(id),
    producer_id UUID REFERENCES producers(id),
    status VARCHAR(40) NOT NULL,
    grouping_key VARCHAR(900) NOT NULL,
    vehicle_plate VARCHAR(100),
    document_number VARCHAR(250),
    notification_date_raw VARCHAR(100),
    sender_summary VARCHAR(500),
    party_resolution_status VARCHAR(30) NOT NULL,
    workplace_resolution_status VARCHAR(30) NOT NULL,
    ambiguous_grouping BOOLEAN NOT NULL DEFAULT FALSE,
    remote_changed_after_verification BOOLEAN NOT NULL DEFAULT FALSE,
    converted_receipt_type VARCHAR(30),
    converted_goods_receipt_id UUID REFERENCES goods_receipts(id),
    converted_consignment_receipt_id UUID REFERENCES consignment_receipts(id),
    converted_at TIMESTAMPTZ,
    converted_by_user_id UUID REFERENCES app_users(id),
    verified_at TIMESTAMPTZ,
    verified_by_user_id UUID REFERENCES app_users(id),
    cancelled_at TIMESTAMPTZ,
    cancelled_by_user_id UUID REFERENCES app_users(id),
    cancellation_reason VARCHAR(500),
    created_by_user_id UUID NOT NULL REFERENCES app_users(id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_inbound_draft_account_tenant
        FOREIGN KEY(account_id, organization_id) REFERENCES hks_accounts(id, organization_id),
    CONSTRAINT uk_inbound_draft_scope UNIQUE(id, organization_id, account_id),
    CONSTRAINT ck_inbound_draft_status CHECK(status IN(
        'DRAFT','REQUIRES_REVIEW','READY_FOR_VERIFICATION','VERIFIED','CONVERTED','CANCELLED'
    )),
    CONSTRAINT ck_inbound_draft_resolution CHECK(
        party_resolution_status IN('MATCHED','UNMATCHED','AMBIGUOUS','REQUIRES_REVIEW')
        AND workplace_resolution_status IN('MATCHED','UNMATCHED','AMBIGUOUS','REQUIRES_REVIEW')
    ),
    CONSTRAINT ck_inbound_draft_conversion CHECK(
        (status <> 'CONVERTED' AND converted_receipt_type IS NULL
            AND converted_goods_receipt_id IS NULL AND converted_consignment_receipt_id IS NULL
            AND converted_at IS NULL AND converted_by_user_id IS NULL)
        OR (status = 'CONVERTED' AND converted_at IS NOT NULL AND converted_by_user_id IS NOT NULL
            AND ((converted_receipt_type='PURCHASE' AND converted_goods_receipt_id IS NOT NULL
                    AND converted_consignment_receipt_id IS NULL)
                OR (converted_receipt_type='CONSIGNMENT' AND converted_consignment_receipt_id IS NOT NULL
                    AND converted_goods_receipt_id IS NULL)))
    ),
    CONSTRAINT ck_inbound_draft_cancel CHECK(
        (status='CANCELLED' AND cancelled_at IS NOT NULL AND cancelled_by_user_id IS NOT NULL
            AND length(btrim(cancellation_reason)) > 0)
        OR (status<>'CANCELLED' AND cancelled_at IS NULL AND cancelled_by_user_id IS NULL
            AND cancellation_reason IS NULL)
    )
);
CREATE INDEX idx_inbound_drafts_branch_status
    ON inbound_shipment_drafts(organization_id, branch_id, status, created_at DESC);
CREATE INDEX idx_inbound_drafts_account_status
    ON inbound_shipment_drafts(organization_id, account_id, status, created_at DESC);
CREATE UNIQUE INDEX uk_inbound_draft_goods_receipt
    ON inbound_shipment_drafts(converted_goods_receipt_id) WHERE converted_goods_receipt_id IS NOT NULL;
CREATE UNIQUE INDEX uk_inbound_draft_consignment_receipt
    ON inbound_shipment_drafts(converted_consignment_receipt_id) WHERE converted_consignment_receipt_id IS NOT NULL;

CREATE TABLE inbound_shipment_lines (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    draft_id UUID NOT NULL,
    source_observation_id UUID NOT NULL,
    line_key VARCHAR(500) NOT NULL,
    product_id UUID REFERENCES products(id),
    product_resolution_status VARCHAR(30) NOT NULL,
    external_kunye_no VARCHAR(200),
    remote_product_id VARCHAR(200),
    remote_variety_id VARCHAR(200),
    remote_quantity_unit_id VARCHAR(200),
    declared_quantity NUMERIC(30,12),
    declared_unit VARCHAR(100),
    measured_gross_weight NUMERIC(19,3),
    measured_tare_weight NUMERIC(19,3),
    measured_net_weight NUMERIC(19,3),
    accepted_quantity NUMERIC(19,3),
    rejected_quantity NUMERIC(19,3),
    missing_quantity NUMERIC(19,3),
    excess_quantity NUMERIC(19,3),
    discrepancy_quantity NUMERIC(19,3),
    discrepancy_reason VARCHAR(40),
    verification_note VARCHAR(500),
    verification_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    verified_at TIMESTAMPTZ,
    verified_by_user_id UUID REFERENCES app_users(id),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_inbound_line_draft_tenant
        FOREIGN KEY(draft_id, organization_id, account_id)
        REFERENCES inbound_shipment_drafts(id, organization_id, account_id),
    CONSTRAINT fk_inbound_line_observation_tenant
        FOREIGN KEY(source_observation_id, organization_id, account_id)
        REFERENCES hks_incoming_observations(id, organization_id, account_id),
    CONSTRAINT uk_inbound_line_identity UNIQUE(draft_id, line_key),
    CONSTRAINT uk_inbound_line_source UNIQUE(source_observation_id),
    CONSTRAINT ck_inbound_line_resolution CHECK(
        product_resolution_status IN('MATCHED','UNMATCHED','AMBIGUOUS','REQUIRES_REVIEW')
    ),
    CONSTRAINT ck_inbound_line_verification CHECK(
        verification_status IN('PENDING','VERIFIED')
        AND ((verification_status='PENDING' AND verified_at IS NULL AND verified_by_user_id IS NULL
                AND accepted_quantity IS NULL)
            OR (verification_status='VERIFIED' AND verified_at IS NOT NULL
                AND verified_by_user_id IS NOT NULL AND accepted_quantity IS NOT NULL))
    ),
    CONSTRAINT ck_inbound_line_quantities CHECK(
        (declared_quantity IS NULL OR declared_quantity >= 0)
        AND (measured_gross_weight IS NULL OR measured_gross_weight >= 0)
        AND (measured_tare_weight IS NULL OR measured_tare_weight >= 0)
        AND (measured_net_weight IS NULL OR measured_net_weight >= 0)
        AND (accepted_quantity IS NULL OR accepted_quantity >= 0)
        AND (rejected_quantity IS NULL OR rejected_quantity >= 0)
        AND (missing_quantity IS NULL OR missing_quantity >= 0)
        AND (excess_quantity IS NULL OR excess_quantity >= 0)
        AND (discrepancy_quantity IS NULL OR discrepancy_quantity >= 0)
        AND (measured_gross_weight IS NULL OR measured_tare_weight IS NULL
            OR measured_gross_weight >= measured_tare_weight)
    ),
    CONSTRAINT ck_inbound_line_reason CHECK(
        discrepancy_reason IS NULL OR discrepancy_reason IN(
            'SHORTAGE','EXCESS','DAMAGED','REJECTED','WRONG_PRODUCT','QUALITY_REJECTION','UNIT_MISMATCH','OTHER'
        )
    )
);
CREATE INDEX idx_inbound_lines_draft ON inbound_shipment_lines(draft_id, id);
CREATE INDEX idx_inbound_lines_resolution
    ON inbound_shipment_lines(organization_id, account_id, product_resolution_status, verification_status);

CREATE TABLE inbound_shipment_sources (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    draft_id UUID NOT NULL,
    observation_id UUID NOT NULL,
    source_role VARCHAR(30) NOT NULL,
    attached_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_inbound_source_draft_tenant
        FOREIGN KEY(draft_id, organization_id, account_id)
        REFERENCES inbound_shipment_drafts(id, organization_id, account_id),
    CONSTRAINT fk_inbound_source_observation_tenant
        FOREIGN KEY(observation_id, organization_id, account_id)
        REFERENCES hks_incoming_observations(id, organization_id, account_id),
    CONSTRAINT uk_inbound_source_observation UNIQUE(observation_id),
    CONSTRAINT ck_inbound_source_role CHECK(source_role IN('PRIMARY','TOPLU_KUNYE','BILDIRIM_ETIKET'))
);
CREATE INDEX idx_inbound_sources_draft ON inbound_shipment_sources(draft_id, attached_at, id);

CREATE FUNCTION enforce_inbound_shipment_tenant() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE branch_org UUID; producer_org UUID; mapping_org UUID; mapping_account UUID; mapping_branch UUID;
BEGIN
    SELECT company.organization_id INTO STRICT branch_org
      FROM branches branch JOIN companies company ON company.id=branch.company_id
     WHERE branch.id=NEW.branch_id;
    IF branch_org IS DISTINCT FROM NEW.organization_id THEN
        RAISE EXCEPTION 'Inbound draft branch must belong to its organization' USING ERRCODE='23514';
    END IF;
    IF NEW.producer_id IS NOT NULL THEN
        SELECT organization_id INTO STRICT producer_org FROM producers WHERE id=NEW.producer_id;
        IF producer_org IS DISTINCT FROM NEW.organization_id THEN
            RAISE EXCEPTION 'Inbound draft producer must belong to its organization' USING ERRCODE='23514';
        END IF;
    END IF;
    IF NEW.workplace_mapping_id IS NOT NULL THEN
        SELECT organization_id,account_id,branch_id INTO STRICT mapping_org,mapping_account,mapping_branch
          FROM hks_workplace_mappings WHERE id=NEW.workplace_mapping_id;
        IF mapping_org IS DISTINCT FROM NEW.organization_id OR mapping_account IS DISTINCT FROM NEW.account_id
           OR mapping_branch IS DISTINCT FROM NEW.branch_id THEN
            RAISE EXCEPTION 'Inbound draft workplace mapping scope mismatch' USING ERRCODE='23514';
        END IF;
    END IF;
    IF NOT EXISTS(SELECT 1 FROM app_users WHERE id=NEW.created_by_user_id AND organization_id=NEW.organization_id)
       OR (NEW.verified_by_user_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM app_users WHERE id=NEW.verified_by_user_id AND organization_id=NEW.organization_id))
       OR (NEW.converted_by_user_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM app_users WHERE id=NEW.converted_by_user_id AND organization_id=NEW.organization_id))
       OR (NEW.cancelled_by_user_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM app_users WHERE id=NEW.cancelled_by_user_id AND organization_id=NEW.organization_id)) THEN
        RAISE EXCEPTION 'Inbound draft actor must belong to its organization' USING ERRCODE='23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_inbound_shipment_tenant BEFORE INSERT OR UPDATE ON inbound_shipment_drafts
    FOR EACH ROW EXECUTE FUNCTION enforce_inbound_shipment_tenant();

CREATE FUNCTION enforce_inbound_line_tenant() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.product_id IS NOT NULL AND NOT EXISTS(
        SELECT 1 FROM products WHERE id=NEW.product_id AND organization_id=NEW.organization_id
    ) THEN
        RAISE EXCEPTION 'Inbound line product must belong to its organization' USING ERRCODE='23514';
    END IF;
    IF NEW.verified_by_user_id IS NOT NULL AND NOT EXISTS(
        SELECT 1 FROM app_users WHERE id=NEW.verified_by_user_id AND organization_id=NEW.organization_id
    ) THEN
        RAISE EXCEPTION 'Inbound line verifier must belong to its organization' USING ERRCODE='23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_inbound_line_tenant BEFORE INSERT OR UPDATE ON inbound_shipment_lines
    FOR EACH ROW EXECUTE FUNCTION enforce_inbound_line_tenant();

ALTER TABLE goods_receipts ADD COLUMN inbound_shipment_draft_id UUID
    REFERENCES inbound_shipment_drafts(id);
ALTER TABLE consignment_receipts ADD COLUMN inbound_shipment_draft_id UUID
    REFERENCES inbound_shipment_drafts(id);
CREATE UNIQUE INDEX uk_goods_receipts_inbound_draft
    ON goods_receipts(inbound_shipment_draft_id) WHERE inbound_shipment_draft_id IS NOT NULL;
CREATE UNIQUE INDEX uk_consignment_receipts_inbound_draft
    ON consignment_receipts(inbound_shipment_draft_id) WHERE inbound_shipment_draft_id IS NOT NULL;

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
    'GOODS_RECEIPT','CONSIGNMENT_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT',
    'STOCK_ADJUSTMENT','STOCK_TRANSFER','CUSTOMER','PRODUCER','PRODUCT','PRODUCT_CATALOG_OPTION',
    'COMMERCIAL_RULE','USER','COMPANY','BRANCH','TREASURY_ACCOUNT','TREASURY_TRANSFER','OPERATIONAL_NOTE',
    'OPERATIONAL_REMINDER','ORGANIZATION','IMPORT_BATCH','FINANCIAL_MOVEMENT','OPENING_INVENTORY',
    'ORGANIZATION_SUBSCRIPTION','PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS',
    'SUBSCRIPTION_ORDER','HKS_ACCOUNT','HKS_WORKPLACE_MAPPING','HKS_REFERENCE_SYNC','HKS_PRODUCT_MAPPING',
    'HKS_INCOMING_OBSERVATION','HKS_INBOUND_SHIPMENT'
));

COMMENT ON TABLE hks_incoming_observations IS
    'Immutable versioned evidence from approved HKS read operations; never a business receipt or künye aggregate.';
COMMENT ON TABLE inbound_shipment_drafts IS
    'Local physical verification and explicit purchase/consignment decision workflow; conversion creates draft receipts only.';
