-- HKS Phase 4 durable mutation infrastructure. No HKS künye, allocation, inventory,
-- finance, settlement, icmal, rüsum-obligation or e-transformation state is introduced.

ALTER TABLE hks_product_mappings
    ADD CONSTRAINT uk_hks_product_mapping_tenant_identity UNIQUE(id, organization_id, account_id);
ALTER TABLE hks_workplace_mappings
    ADD CONSTRAINT uk_hks_workplace_mapping_tenant_identity UNIQUE(id, organization_id, account_id);

CREATE TABLE hks_notifications (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    branch_id UUID NOT NULL REFERENCES branches(id),
    source_type VARCHAR(40) NOT NULL,
    source_id UUID NOT NULL,
    command_version INTEGER NOT NULL,
    business_command_key VARCHAR(64) NOT NULL,
    payload_hash VARCHAR(64) NOT NULL,
    mapping_snapshot_hash VARCHAR(64) NOT NULL,
    payload_schema_version SMALLINT NOT NULL,
    payload_ciphertext BYTEA NOT NULL,
    payload_nonce BYTEA NOT NULL,
    payload_format_version SMALLINT NOT NULL,
    payload_key_version INTEGER NOT NULL,
    product_mapping_id UUID,
    product_mapping_version BIGINT,
    workplace_mapping_id UUID,
    workplace_mapping_version BIGINT,
    predecessor_notification_id UUID,
    status VARCHAR(40) NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ,
    claim_token UUID,
    claimed_by VARCHAR(160),
    claimed_at TIMESTAMPTZ,
    lease_until TIMESTAMPTZ,
    last_error_category VARCHAR(80),
    last_error_code VARCHAR(160),
    last_review_reason_hash VARCHAR(64),
    confirmed_at TIMESTAMPTZ,
    returned_unique_id VARCHAR(500),
    returned_kunye_no VARCHAR(200),
    returned_rusum_miktari NUMERIC(30,8),
    response_hash VARCHAR(64),
    created_by_user_id UUID NOT NULL REFERENCES app_users(id),
    approved_by_user_id UUID REFERENCES app_users(id),
    approved_at TIMESTAMPTZ,
    cancelled_by_user_id UUID REFERENCES app_users(id),
    cancelled_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_hks_notification_account_tenant
        FOREIGN KEY(account_id, organization_id) REFERENCES hks_accounts(id, organization_id),
    CONSTRAINT fk_hks_notification_product_mapping_tenant
        FOREIGN KEY(product_mapping_id, organization_id, account_id)
        REFERENCES hks_product_mappings(id, organization_id, account_id),
    CONSTRAINT fk_hks_notification_workplace_mapping_tenant
        FOREIGN KEY(workplace_mapping_id, organization_id, account_id)
        REFERENCES hks_workplace_mappings(id, organization_id, account_id),
    CONSTRAINT uk_hks_notification_tenant_identity UNIQUE(id, organization_id),
    CONSTRAINT uk_hks_notification_command UNIQUE(organization_id, business_command_key),
    CONSTRAINT uk_hks_notification_source_version
        UNIQUE(organization_id, account_id, source_type, source_id, command_version),
    CONSTRAINT ck_hks_notification_source CHECK(source_type IN('GOODS_RECEIPT','CONSIGNMENT_RECEIPT','INBOUND_SHIPMENT')),
    CONSTRAINT ck_hks_notification_status CHECK(status IN(
        'DRAFT','READY','SENDING','RETRY_WAIT','CONFIRMED','FAILED_FINAL',
        'UNKNOWN_OUTCOME','REQUIRES_REVIEW','CANCELLED_BEFORE_SEND'
    )),
    CONSTRAINT ck_hks_notification_counts CHECK(command_version > 0 AND attempt_count >= 0),
    CONSTRAINT ck_hks_notification_hashes CHECK(
        business_command_key ~ '^[0-9a-f]{64}$' AND payload_hash ~ '^[0-9a-f]{64}$'
        AND mapping_snapshot_hash ~ '^[0-9a-f]{64}$'
        AND (last_review_reason_hash IS NULL OR last_review_reason_hash ~ '^[0-9a-f]{64}$')
        AND (response_hash IS NULL OR response_hash ~ '^[0-9a-f]{64}$')
    ),
    CONSTRAINT ck_hks_notification_payload_envelope CHECK(
        octet_length(payload_ciphertext) > 16 AND octet_length(payload_nonce)=12
        AND payload_schema_version > 0 AND payload_format_version > 0 AND payload_key_version > 0
    ),
    CONSTRAINT ck_hks_notification_mapping_snapshot CHECK(
        (product_mapping_id IS NULL) = (product_mapping_version IS NULL)
        AND (workplace_mapping_id IS NULL) = (workplace_mapping_version IS NULL)
    ),
    CONSTRAINT ck_hks_notification_claim CHECK(
        (status='SENDING' AND claim_token IS NOT NULL AND claimed_by IS NOT NULL
            AND claimed_at IS NOT NULL AND lease_until IS NOT NULL)
        OR (status<>'SENDING' AND claim_token IS NULL AND claimed_by IS NULL
            AND claimed_at IS NULL AND lease_until IS NULL)
    ),
    CONSTRAINT ck_hks_notification_schedule CHECK(
        (status IN('READY','RETRY_WAIT') AND next_attempt_at IS NOT NULL)
        OR (status NOT IN('READY','RETRY_WAIT') AND next_attempt_at IS NULL)
    ),
    CONSTRAINT ck_hks_notification_approval CHECK(
        (status='DRAFT' AND approved_by_user_id IS NULL AND approved_at IS NULL)
        OR (status='CANCELLED_BEFORE_SEND')
        OR (status NOT IN('DRAFT','CANCELLED_BEFORE_SEND') AND approved_by_user_id IS NOT NULL AND approved_at IS NOT NULL)
    ),
    CONSTRAINT ck_hks_notification_confirmation CHECK(
        (status='CONFIRMED' AND confirmed_at IS NOT NULL)
        OR (status<>'CONFIRMED' AND confirmed_at IS NULL)
    ),
    CONSTRAINT ck_hks_notification_cancel CHECK(
        (status='CANCELLED_BEFORE_SEND' AND cancelled_by_user_id IS NOT NULL AND cancelled_at IS NOT NULL AND attempt_count=0)
        OR (status<>'CANCELLED_BEFORE_SEND' AND cancelled_by_user_id IS NULL AND cancelled_at IS NULL)
    )
);

ALTER TABLE hks_notifications ADD CONSTRAINT fk_hks_notification_predecessor
    FOREIGN KEY(predecessor_notification_id, organization_id)
    REFERENCES hks_notifications(id, organization_id);

CREATE INDEX idx_hks_notification_dispatch
    ON hks_notifications(status, next_attempt_at, created_at, id)
    WHERE status IN('READY','RETRY_WAIT');
CREATE INDEX idx_hks_notification_account_status
    ON hks_notifications(organization_id, account_id, status, created_at DESC);
CREATE INDEX idx_hks_notification_source
    ON hks_notifications(organization_id, source_type, source_id, command_version DESC);
CREATE INDEX idx_hks_notification_review
    ON hks_notifications(organization_id, status, updated_at DESC)
    WHERE status IN('UNKNOWN_OUTCOME','REQUIRES_REVIEW','FAILED_FINAL');

CREATE TABLE hks_submission_attempts (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    notification_id UUID NOT NULL,
    attempt_number INTEGER NOT NULL,
    claim_token UUID NOT NULL,
    worker_id VARCHAR(160) NOT NULL,
    claimed_at TIMESTAMPTZ NOT NULL,
    lease_until TIMESTAMPTZ NOT NULL,
    dispatch_started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    delivery_certainty VARCHAR(30) NOT NULL,
    transport_outcome VARCHAR(40),
    http_status INTEGER,
    remote_codes VARCHAR(1000),
    response_hash VARCHAR(64),
    returned_unique_id VARCHAR(500),
    returned_kunye_no VARCHAR(200),
    returned_rusum_miktari NUMERIC(30,8),
    retry_decision VARCHAR(80),
    failure_category VARCHAR(80),
    failure_code VARCHAR(160),
    CONSTRAINT fk_hks_attempt_notification_tenant
        FOREIGN KEY(notification_id, organization_id) REFERENCES hks_notifications(id, organization_id),
    CONSTRAINT uk_hks_attempt_number UNIQUE(notification_id, attempt_number),
    CONSTRAINT uk_hks_attempt_claim UNIQUE(notification_id, claim_token),
    CONSTRAINT ck_hks_attempt_number CHECK(attempt_number > 0),
    CONSTRAINT ck_hks_attempt_certainty CHECK(delivery_certainty IN('NOT_SENT','RESPONSE_RECEIVED','MAY_HAVE_BEEN_SENT')),
    CONSTRAINT ck_hks_attempt_outcome CHECK(transport_outcome IS NULL OR transport_outcome IN(
        'CONFIRMED','BUSINESS_REJECTION','SOAP_FAULT','HTTP_ERROR','AUTHENTICATION_FAILURE',
        'TLS_ERROR','CONNECTION_FAILURE','TIMEOUT','MALFORMED_RESPONSE','DATA_QUALITY_ERROR',
        'WORKER_CRASH','MAPPING_CHANGED'
    )),
    CONSTRAINT ck_hks_attempt_completion CHECK(
        (completed_at IS NULL AND transport_outcome IS NULL AND retry_decision IS NULL)
        OR (completed_at IS NOT NULL AND transport_outcome IS NOT NULL AND retry_decision IS NOT NULL)
    ),
    CONSTRAINT ck_hks_attempt_hash CHECK(response_hash IS NULL OR response_hash ~ '^[0-9a-f]{64}$')
);
CREATE INDEX idx_hks_attempt_notification
    ON hks_submission_attempts(organization_id, notification_id, attempt_number);
CREATE INDEX idx_hks_attempt_inflight
    ON hks_submission_attempts(lease_until) WHERE completed_at IS NULL;

CREATE TABLE hks_notification_status_history (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    notification_id UUID NOT NULL,
    from_status VARCHAR(40),
    to_status VARCHAR(40) NOT NULL,
    reason_category VARCHAR(80),
    reason_hash VARCHAR(64),
    attempt_number INTEGER,
    actor_user_id UUID REFERENCES app_users(id),
    worker_id VARCHAR(160),
    occurred_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_hks_history_notification_tenant
        FOREIGN KEY(notification_id, organization_id) REFERENCES hks_notifications(id, organization_id),
    CONSTRAINT ck_hks_history_reason_hash CHECK(reason_hash IS NULL OR reason_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_hks_history_attempt CHECK(attempt_number IS NULL OR attempt_number > 0)
);
CREATE INDEX idx_hks_history_notification
    ON hks_notification_status_history(organization_id, notification_id, occurred_at, id);

CREATE TABLE hks_reconciliation_attempts (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    notification_id UUID NOT NULL,
    query_operation VARCHAR(120) NOT NULL,
    criteria_hash VARCHAR(64) NOT NULL,
    result_count INTEGER,
    decision VARCHAR(60) NOT NULL,
    matched_identifier_hash VARCHAR(64),
    safe_failure_category VARCHAR(80),
    requested_by_user_id UUID REFERENCES app_users(id),
    attempted_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_hks_reconciliation_notification_tenant
        FOREIGN KEY(notification_id, organization_id) REFERENCES hks_notifications(id, organization_id),
    CONSTRAINT ck_hks_reconciliation_hashes CHECK(
        criteria_hash ~ '^[0-9a-f]{64}$'
        AND (matched_identifier_hash IS NULL OR matched_identifier_hash ~ '^[0-9a-f]{64}$')
    ),
    CONSTRAINT ck_hks_reconciliation_count CHECK(result_count IS NULL OR result_count >= 0),
    CONSTRAINT ck_hks_reconciliation_decision CHECK(decision IN(
        'CONFIRMED','NO_MATCH_REQUIRES_REVIEW','MULTIPLE_MATCHES_REQUIRES_REVIEW',
        'CONFLICT_REQUIRES_REVIEW','MISSING_CORRELATION_REQUIRES_REVIEW','QUERY_FAILED_REMAINS_UNKNOWN'
    ))
);
CREATE INDEX idx_hks_reconciliation_notification
    ON hks_reconciliation_attempts(organization_id, notification_id, attempted_at, id);

CREATE FUNCTION enforce_hks_notification_scope() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE branch_org UUID; source_org UUID; source_branch UUID; predecessor_account UUID;
BEGIN
    SELECT company.organization_id INTO STRICT branch_org
      FROM branches branch JOIN companies company ON company.id=branch.company_id
     WHERE branch.id=NEW.branch_id;
    IF branch_org IS DISTINCT FROM NEW.organization_id THEN
        RAISE EXCEPTION 'HKS notification branch tenant mismatch' USING ERRCODE='23514';
    END IF;
    IF NEW.source_type='GOODS_RECEIPT' THEN SELECT organization_id, branch_id INTO STRICT source_org, source_branch FROM goods_receipts WHERE id=NEW.source_id;
    ELSIF NEW.source_type='CONSIGNMENT_RECEIPT' THEN SELECT organization_id, branch_id INTO STRICT source_org, source_branch FROM consignment_receipts WHERE id=NEW.source_id;
    ELSIF NEW.source_type='INBOUND_SHIPMENT' THEN SELECT organization_id, branch_id INTO STRICT source_org, source_branch FROM inbound_shipment_drafts WHERE id=NEW.source_id;
    END IF;
    IF source_org IS DISTINCT FROM NEW.organization_id OR source_branch IS DISTINCT FROM NEW.branch_id THEN
        RAISE EXCEPTION 'HKS notification source tenant or branch mismatch' USING ERRCODE='23514';
    END IF;
    IF NEW.predecessor_notification_id IS NOT NULL THEN
        SELECT account_id INTO STRICT predecessor_account FROM hks_notifications
         WHERE id=NEW.predecessor_notification_id AND organization_id=NEW.organization_id;
        IF predecessor_account IS DISTINCT FROM NEW.account_id THEN
            RAISE EXCEPTION 'HKS notification predecessor account mismatch' USING ERRCODE='23514';
        END IF;
    END IF;
    IF NOT EXISTS(SELECT 1 FROM app_users WHERE id=NEW.created_by_user_id AND organization_id=NEW.organization_id)
       OR (NEW.approved_by_user_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM app_users WHERE id=NEW.approved_by_user_id AND organization_id=NEW.organization_id))
       OR (NEW.cancelled_by_user_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM app_users WHERE id=NEW.cancelled_by_user_id AND organization_id=NEW.organization_id)) THEN
        RAISE EXCEPTION 'HKS notification actor tenant mismatch' USING ERRCODE='23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_hks_notification_scope BEFORE INSERT OR UPDATE ON hks_notifications
    FOR EACH ROW EXECUTE FUNCTION enforce_hks_notification_scope();

CREATE FUNCTION protect_hks_notification_identity() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF ROW(NEW.organization_id,NEW.account_id,NEW.branch_id,NEW.source_type,NEW.source_id,NEW.command_version,
           NEW.business_command_key,NEW.payload_hash,NEW.mapping_snapshot_hash,NEW.payload_schema_version,
           NEW.payload_ciphertext,NEW.payload_nonce,NEW.payload_format_version,NEW.payload_key_version,
           NEW.product_mapping_id,NEW.product_mapping_version,NEW.workplace_mapping_id,NEW.workplace_mapping_version,
           NEW.predecessor_notification_id)
       IS DISTINCT FROM
       ROW(OLD.organization_id,OLD.account_id,OLD.branch_id,OLD.source_type,OLD.source_id,OLD.command_version,
           OLD.business_command_key,OLD.payload_hash,OLD.mapping_snapshot_hash,OLD.payload_schema_version,
           OLD.payload_ciphertext,OLD.payload_nonce,OLD.payload_format_version,OLD.payload_key_version,
           OLD.product_mapping_id,OLD.product_mapping_version,OLD.workplace_mapping_id,OLD.workplace_mapping_version,
           OLD.predecessor_notification_id) THEN
        RAISE EXCEPTION 'HKS notification source and encrypted payload are immutable' USING ERRCODE='23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_protect_hks_notification_identity BEFORE UPDATE ON hks_notifications
    FOR EACH ROW EXECUTE FUNCTION protect_hks_notification_identity();

CREATE FUNCTION protect_completed_hks_attempt() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.completed_at IS NOT NULL THEN
        RAISE EXCEPTION 'Completed HKS submission attempts are immutable' USING ERRCODE='23514';
    END IF;
    IF ROW(NEW.organization_id,NEW.notification_id,NEW.attempt_number,NEW.claim_token,NEW.worker_id,NEW.claimed_at)
       IS DISTINCT FROM ROW(OLD.organization_id,OLD.notification_id,OLD.attempt_number,OLD.claim_token,OLD.worker_id,OLD.claimed_at) THEN
        RAISE EXCEPTION 'HKS submission attempt identity is immutable' USING ERRCODE='23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_protect_completed_hks_attempt BEFORE UPDATE ON hks_submission_attempts
    FOR EACH ROW EXECUTE FUNCTION protect_completed_hks_attempt();

CREATE FUNCTION protect_hks_append_only_record() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN RAISE EXCEPTION 'HKS history records are append-only' USING ERRCODE='23514'; END $$;
CREATE TRIGGER trg_hks_history_append_only BEFORE UPDATE OR DELETE ON hks_notification_status_history
    FOR EACH ROW EXECUTE FUNCTION protect_hks_append_only_record();
CREATE TRIGGER trg_hks_reconciliation_append_only BEFORE UPDATE OR DELETE ON hks_reconciliation_attempts
    FOR EACH ROW EXECUTE FUNCTION protect_hks_append_only_record();

CREATE FUNCTION enforce_hks_history_actor_scope() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.actor_user_id IS NOT NULL AND NOT EXISTS(
        SELECT 1 FROM app_users WHERE id=NEW.actor_user_id AND organization_id=NEW.organization_id
    ) THEN
        RAISE EXCEPTION 'HKS history actor tenant mismatch' USING ERRCODE='23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_hks_history_actor_scope BEFORE INSERT ON hks_notification_status_history
    FOR EACH ROW EXECUTE FUNCTION enforce_hks_history_actor_scope();

CREATE FUNCTION enforce_hks_reconciliation_actor_scope() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.requested_by_user_id IS NOT NULL AND NOT EXISTS(
        SELECT 1 FROM app_users WHERE id=NEW.requested_by_user_id AND organization_id=NEW.organization_id
    ) THEN
        RAISE EXCEPTION 'HKS reconciliation actor tenant mismatch' USING ERRCODE='23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_hks_reconciliation_actor_scope BEFORE INSERT ON hks_reconciliation_attempts
    FOR EACH ROW EXECUTE FUNCTION enforce_hks_reconciliation_actor_scope();

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
    'GOODS_RECEIPT','CONSIGNMENT_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT',
    'STOCK_ADJUSTMENT','STOCK_TRANSFER','CUSTOMER','PRODUCER','PRODUCT','PRODUCT_CATALOG_OPTION',
    'COMMERCIAL_RULE','USER','COMPANY','BRANCH','TREASURY_ACCOUNT','TREASURY_TRANSFER','OPERATIONAL_NOTE',
    'OPERATIONAL_REMINDER','ORGANIZATION','IMPORT_BATCH','FINANCIAL_MOVEMENT','OPENING_INVENTORY',
    'ORGANIZATION_SUBSCRIPTION','PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS',
    'SUBSCRIPTION_ORDER','HKS_ACCOUNT','HKS_WORKPLACE_MAPPING','HKS_REFERENCE_SYNC','HKS_PRODUCT_MAPPING',
    'HKS_INCOMING_OBSERVATION','HKS_INBOUND_SHIPMENT','HKS_NOTIFICATION'
));

COMMENT ON TABLE hks_notifications IS
    'Tenant-owned encrypted immutable HKS BildirimKaydet command/outbox; it has no inventory or finance semantics.';
COMMENT ON TABLE hks_submission_attempts IS
    'Append-preserving delivery attempts with explicit delivery certainty and no credential-bearing SOAP payload.';
COMMENT ON COLUMN hks_notifications.returned_rusum_miktari IS
    'Opaque remote response evidence only; not a legal rüsum obligation or financial posting.';
COMMENT ON COLUMN hks_notifications.returned_kunye_no IS
    'Opaque remote response evidence only; not an HksKunye aggregate or inventory identity.';
