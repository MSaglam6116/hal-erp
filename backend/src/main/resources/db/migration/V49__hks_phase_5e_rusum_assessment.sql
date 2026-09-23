-- HKS Phase 5E: local hal rüsumu (wholesale market fee) calculation and assessment, per 5957 sayılı
-- Kanun m.4, m.8 and Sebze ve Meyve Ticareti ve Toptancı Halleri Hakkında Yönetmelik m.40-45.
--
-- This is a local calculation/assessment layer only. It never posts stock, never creates or modifies
-- inventory movements, never posts a financial/treasury movement, and never simulates an official
-- HKS assessment, municipal debt confirmation, or payment. No live HKS requests are made by this
-- migration or the code it supports.

-- Rates are set by national law (Kanun m.8/1: adjustable only by Cumhurbaşkanı kararı), identical
-- for every organization - deliberately NOT tenant-scoped, unlike almost every other HKS table in
-- this schema. Effective-dated and append-only in spirit: a rate change is a new row with a later
-- effective_from, never a mutation of an existing row, so a historical hks_rusum_assessments
-- snapshot's recorded rate_schedule_id is never retroactively altered. verification_note is
-- mandatory precisely so a seeded rate is never mistaken for a fact this codebase has independently
-- confirmed against a live Resmî Gazete search - see the seed INSERT below.
CREATE TABLE hks_rusum_rate_schedules (
    id UUID PRIMARY KEY,
    sale_location VARCHAR(20) NOT NULL,
    rate_percentage NUMERIC(7,4) NOT NULL,
    lab_discount_multiplier NUMERIC(4,3) NOT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE,
    source_citation VARCHAR(500) NOT NULL,
    verification_note VARCHAR(1000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_hks_rusum_rate_location CHECK(sale_location IN ('IN_HALL','OUTSIDE_HALL')),
    CONSTRAINT ck_hks_rusum_rate_percentage CHECK(rate_percentage > 0 AND rate_percentage <= 100),
    CONSTRAINT ck_hks_rusum_rate_discount CHECK(lab_discount_multiplier > 0 AND lab_discount_multiplier <= 1),
    CONSTRAINT ck_hks_rusum_rate_period CHECK(effective_to IS NULL OR effective_to >= effective_from)
);
CREATE INDEX idx_hks_rusum_rate_lookup ON hks_rusum_rate_schedules(sale_location, effective_from);

-- Legal provenance (the rate itself, its citation and its honest confidence statement) is
-- permanent once seeded - a correction is always a new effective-dated row, never an edit, so a
-- historical hks_rusum_assessments row's rate_schedule_id FK always resolves to exactly the
-- citation/confidence text that applied when it was calculated. effective_to is deliberately left
-- updatable so an operator who discovers a rate is wrong can close its effective window immediately
-- (any calculation attempted after that date then correctly fails closed to NEEDS_REVIEW - see
-- HksRusumCalculationService#calculate) without needing to edit the legal facts themselves.
CREATE FUNCTION protect_hks_rusum_rate_schedule_provenance() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.sale_location IS DISTINCT FROM NEW.sale_location
        OR OLD.rate_percentage IS DISTINCT FROM NEW.rate_percentage
        OR OLD.lab_discount_multiplier IS DISTINCT FROM NEW.lab_discount_multiplier
        OR OLD.effective_from IS DISTINCT FROM NEW.effective_from
        OR OLD.source_citation IS DISTINCT FROM NEW.source_citation
        OR OLD.verification_note IS DISTINCT FROM NEW.verification_note
    THEN
        RAISE EXCEPTION 'HKS rüsum rate schedule legal provenance is immutable once seeded - add a new effective-dated row instead' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_hks_rusum_rate_schedule_protect_provenance BEFORE UPDATE ON hks_rusum_rate_schedules
    FOR EACH ROW EXECUTE FUNCTION protect_hks_rusum_rate_schedule_provenance();

CREATE FUNCTION protect_hks_rusum_rate_schedule_no_delete() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN RAISE EXCEPTION 'HKS rüsum rate schedule rows are permanent legal history and cannot be deleted' USING ERRCODE = '23514'; END $$;
CREATE TRIGGER trg_hks_rusum_rate_schedule_no_delete BEFORE DELETE ON hks_rusum_rate_schedules
    FOR EACH ROW EXECUTE FUNCTION protect_hks_rusum_rate_schedule_no_delete();

-- Statutory base rates as read directly from Kanun m.8/1 and Yönetmelik m.44/1 (both halved with
-- documented laboratory analysis per Kanun m.8/3; Yönetmelik m.44/4,8 - see
-- HksRusumCalculationService, which only ever reaches a CALCULATED outcome using the full rate once
-- the bildirim's own sendToAnalysis flag confirms analysis was never declared; a bildirim that DID
-- declare analysis fails closed to NEEDS_REVIEW instead, since HAL ERP cannot track whether results
-- were later submitted within the statutory 5 business days). effective_from is the Yönetmelik's own
-- publication date.
-- verification_note is an explicit, honest confidence statement: no search performed while building
-- this phase found a Cumhurbaşkanı Kararı changing these rates, but the absence of a found decision
-- is not proof none exists (Kanun m.8/1 permits the President to adjust them by up to 90%) - this
-- must be independently re-verified against a full Resmî Gazete search before being relied on for a
-- legally binding assessment, and a later confirmed change belongs in a new row, never an edit here.
INSERT INTO hks_rusum_rate_schedules (id, sale_location, rate_percentage, lab_discount_multiplier, effective_from, source_citation, verification_note, created_at) VALUES
    ('9c6a6e2e-9b1a-4a0a-8b0a-1a2b3c4d5e01', 'IN_HALL', 1.0000, 0.500, DATE '2012-07-07',
     '5957 sayılı Kanun m.8/1; Sebze ve Meyve Ticareti ve Toptancı Halleri Hakkında Yönetmelik m.44/1',
     'Base statutory rate as read from the Kanun/Yönetmelik text on 2026-09-23. No Cumhurbaşkanı Kararı '
     || 'adjusting this rate was found via the search performed while building this phase; that search was '
     || 'not exhaustive and its absence of a result is not proof no such decision exists. Verify against a '
     || 'full Resmî Gazete search before relying on this rate for a legally binding assessment.', now()),
    ('9c6a6e2e-9b1a-4a0a-8b0a-1a2b3c4d5e02', 'OUTSIDE_HALL', 2.0000, 0.500, DATE '2012-07-07',
     '5957 sayılı Kanun m.8/1; Sebze ve Meyve Ticareti ve Toptancı Halleri Hakkında Yönetmelik m.44/1',
     'Base statutory rate as read from the Kanun/Yönetmelik text on 2026-09-23. No Cumhurbaşkanı Kararı '
     || 'adjusting this rate was found via the search performed while building this phase; that search was '
     || 'not exhaustive and its absence of a result is not proof no such decision exists. Verify against a '
     || 'full Resmî Gazete search before relying on this rate for a legally binding assessment.', now());

-- Operator-approved mapping from one observed HKS BILDIRIM_TURLERI reference entry to its hal rüsumu
-- classification (see HksRusumTransactionClassification). Starts empty: this codebase has not
-- independently verified which external bildirim-type identifiers HKS assigns to each exemption
-- category, so every calculation for an unmapped type fails closed to NEEDS_REVIEW until an operator
-- with visibility into their own HKS account's reference data explicitly records the mapping.
CREATE TABLE hks_rusum_notification_type_classifications (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    reference_external_id VARCHAR(200) NOT NULL,
    classification VARCHAR(40) NOT NULL,
    notes VARCHAR(500),
    created_by_user_id UUID NOT NULL REFERENCES app_users(id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_hks_rusum_classification_account_tenant
        FOREIGN KEY(account_id, organization_id) REFERENCES hks_accounts(id, organization_id),
    CONSTRAINT uk_hks_rusum_classification_identity UNIQUE(organization_id, account_id, reference_external_id),
    CONSTRAINT ck_hks_rusum_classification_value CHECK(classification IN (
        'TAXABLE','EXEMPT_INDUSTRIAL_USE','EXEMPT_EXPORT','EXEMPT_ORGANIC_CERTIFIED',
        'EXEMPT_GAP_CERTIFIED','EXEMPT_PRODUCER_DIRECT_RETAIL','EXEMPT_PRODUCER_ORGANIZATION_SALE'))
);

-- hks_kunye_allocations gained a tenant-safe composite unique key in V47
-- (uk_hks_kunye_alloc_tenant_identity), used here for a genuine composite FK - no separate trigger
-- is needed to enforce tenant/account consistency against the allocation, unlike V46/V47's
-- sale_items-rooted joins.
--
-- At most one row is ever created for the entire lifetime of an allocation (see
-- uk_hks_rusum_assessment_allocation below) - a NEEDS_REVIEW row is recalculated in place, once,
-- rather than superseded by a second row (see protect_hks_rusum_assessment_calculation below and
-- HksRusumAssessment#recalculateFromReview): a multi-row supersession chain would need its own
-- cross-row uniqueness invariant to hold atomically within one transaction, which - given Postgres
-- checks a plain unique index per-statement, not deferred - cannot be satisfied by the natural
-- insert-then-update sequence a "mark predecessor superseded, insert successor" swap requires.
-- Recomputation history is preserved in the audit log instead (see
-- HksRusumAssessmentService#recompute), which is the existing, established mechanism this codebase
-- already uses for other critical changes.
CREATE TABLE hks_rusum_assessments (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    account_id UUID NOT NULL,
    kunye_allocation_id UUID NOT NULL,
    outcome VARCHAR(20) NOT NULL,
    exemption_reason VARCHAR(40),
    review_reason VARCHAR(500),
    sale_location VARCHAR(20),
    taxable_base_amount NUMERIC(19,2),
    rate_percentage NUMERIC(7,4),
    rate_schedule_id UUID REFERENCES hks_rusum_rate_schedules(id),
    calculated_amount NUMERIC(19,2),
    lab_discount_evaluated BOOLEAN,
    status VARCHAR(32) NOT NULL,
    reversed_at TIMESTAMPTZ,
    reversal_reason VARCHAR(500),
    official_notification_id UUID,
    official_rusum_amount NUMERIC(30,8),
    official_amount_recorded_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_hks_rusum_assessment_account_tenant
        FOREIGN KEY(account_id, organization_id) REFERENCES hks_accounts(id, organization_id),
    CONSTRAINT fk_hks_rusum_assessment_allocation_tenant
        FOREIGN KEY(kunye_allocation_id, organization_id, account_id)
        REFERENCES hks_kunye_allocations(id, organization_id, account_id),
    CONSTRAINT fk_hks_rusum_assessment_official_notification
        FOREIGN KEY(official_notification_id, organization_id) REFERENCES hks_notifications(id, organization_id),
    CONSTRAINT ck_hks_rusum_assessment_outcome CHECK(outcome IN ('CALCULATED','NOT_APPLICABLE','NEEDS_REVIEW')),
    CONSTRAINT ck_hks_rusum_assessment_status CHECK(status IN ('ACTIVE','REVERSED','REVERSAL_NEEDS_REVIEW')),
    CONSTRAINT ck_hks_rusum_assessment_exemption CHECK(
        (outcome = 'NOT_APPLICABLE' AND exemption_reason IS NOT NULL AND exemption_reason <> 'TAXABLE')
        OR (outcome <> 'NOT_APPLICABLE' AND exemption_reason IS NULL)
    ),
    CONSTRAINT ck_hks_rusum_assessment_review CHECK(
        (outcome = 'NEEDS_REVIEW') = (review_reason IS NOT NULL)
    ),
    CONSTRAINT ck_hks_rusum_assessment_calculated CHECK(
        (outcome = 'CALCULATED' AND sale_location IS NOT NULL AND taxable_base_amount IS NOT NULL
            AND rate_percentage IS NOT NULL AND rate_schedule_id IS NOT NULL AND calculated_amount IS NOT NULL
            AND lab_discount_evaluated IS NOT NULL)
        OR (outcome <> 'CALCULATED' AND sale_location IS NULL AND taxable_base_amount IS NULL
            AND rate_percentage IS NULL AND rate_schedule_id IS NULL AND calculated_amount IS NULL
            AND lab_discount_evaluated IS NULL)
    ),
    CONSTRAINT ck_hks_rusum_assessment_amounts CHECK(
        (taxable_base_amount IS NULL OR taxable_base_amount >= 0)
        AND (calculated_amount IS NULL OR calculated_amount >= 0)
    ),
    CONSTRAINT ck_hks_rusum_assessment_reversal CHECK(
        (status IN ('REVERSED','REVERSAL_NEEDS_REVIEW') AND reversed_at IS NOT NULL AND reversal_reason IS NOT NULL)
        OR (status = 'ACTIVE' AND reversed_at IS NULL AND reversal_reason IS NULL)
    ),
    -- official_rusum_amount is independently nullable: HKS confirming the bildirim does not
    -- guarantee a rüsum figure comes back, and that confirmation must still be recorded (see
    -- HksRusumAssessment#recordOfficialAmount) rather than silently dropped.
    CONSTRAINT ck_hks_rusum_assessment_official CHECK(
        (official_notification_id IS NOT NULL) = (official_amount_recorded_at IS NOT NULL)
    )
);

-- At most one assessment for the entire lifetime of an allocation - the fee obligation is tied to
-- the allocation's own regulatory event, not to how many notification attempts (including a
-- CANCELLED_BEFORE_SEND one later replaced) or recomputations it took to resolve it.
CREATE UNIQUE INDEX uk_hks_rusum_assessment_allocation
    ON hks_rusum_assessments(organization_id, account_id, kunye_allocation_id);
CREATE INDEX idx_hks_rusum_assessment_sale_item
    ON hks_rusum_assessments(organization_id, kunye_allocation_id);

-- The calculation snapshot (outcome, exemption/review reason, location, base, rate, schedule,
-- amount, lab-discount-evaluated flag) is immutable once written, with exactly one narrow exception:
-- while OLD.outcome='NEEDS_REVIEW', it may be recalculated once (see
-- HksRusumAssessment#recalculateFromReview) - the moment NEW.outcome is anything else, this
-- exception is gone forever, since the condition re-evaluates OLD (the row's state before THIS
-- update), not NEW. kunye_allocation_id is always immutable. status/reversed_at/reversal_reason/
-- official-amount columns may change as normal application lifecycle writes, independent of outcome.
CREATE FUNCTION protect_hks_rusum_assessment_calculation() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.kunye_allocation_id IS DISTINCT FROM NEW.kunye_allocation_id THEN
        RAISE EXCEPTION 'HKS rüsum assessment allocation reference is immutable' USING ERRCODE = '23514';
    END IF;
    IF OLD.outcome <> 'NEEDS_REVIEW' AND (
        OLD.outcome IS DISTINCT FROM NEW.outcome
        OR OLD.exemption_reason IS DISTINCT FROM NEW.exemption_reason
        OR OLD.review_reason IS DISTINCT FROM NEW.review_reason
        OR OLD.sale_location IS DISTINCT FROM NEW.sale_location
        OR OLD.taxable_base_amount IS DISTINCT FROM NEW.taxable_base_amount
        OR OLD.rate_percentage IS DISTINCT FROM NEW.rate_percentage
        OR OLD.rate_schedule_id IS DISTINCT FROM NEW.rate_schedule_id
        OR OLD.calculated_amount IS DISTINCT FROM NEW.calculated_amount
        OR OLD.lab_discount_evaluated IS DISTINCT FROM NEW.lab_discount_evaluated
    ) THEN
        RAISE EXCEPTION 'HKS rüsum assessment calculation snapshot is immutable once settled' USING ERRCODE = '23514';
    END IF;
    IF OLD.outcome = 'NEEDS_REVIEW' AND NEW.outcome = 'NEEDS_REVIEW' AND (
        OLD.review_reason IS DISTINCT FROM NEW.review_reason
    ) THEN
        RAISE EXCEPTION 'A still-NEEDS_REVIEW assessment must not be rewritten in place' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_hks_rusum_assessment_protect_calculation BEFORE UPDATE ON hks_rusum_assessments
    FOR EACH ROW EXECUTE FUNCTION protect_hks_rusum_assessment_calculation();

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
    'GOODS_RECEIPT','CONSIGNMENT_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT',
    'STOCK_ADJUSTMENT','STOCK_TRANSFER','CUSTOMER','PRODUCER','PRODUCT','PRODUCT_CATALOG_OPTION',
    'COMMERCIAL_RULE','USER','COMPANY','BRANCH','TREASURY_ACCOUNT','TREASURY_TRANSFER','OPERATIONAL_NOTE',
    'OPERATIONAL_REMINDER','ORGANIZATION','IMPORT_BATCH','FINANCIAL_MOVEMENT','OPENING_INVENTORY',
    'ORGANIZATION_SUBSCRIPTION','PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS',
    'SUBSCRIPTION_ORDER','HKS_ACCOUNT','HKS_WORKPLACE_MAPPING','HKS_REFERENCE_SYNC','HKS_PRODUCT_MAPPING',
    'HKS_INCOMING_OBSERVATION','HKS_INBOUND_SHIPMENT','HKS_NOTIFICATION','HKS_KUNYE','HKS_LOT_ASSOCIATION',
    'HKS_KUNYE_ALLOCATION','HKS_RUSUM_ASSESSMENT'
));

COMMENT ON TABLE hks_rusum_rate_schedules IS
    'Global (not tenant-scoped) effective-dated hal rüsumu rate table, set by national law; every row must trace to a specific legal provision via source_citation, and to an honest confidence statement via verification_note.';
COMMENT ON TABLE hks_rusum_notification_type_classifications IS
    'Operator-approved mapping from one observed HKS BILDIRIM_TURLERI reference entry to its hal rüsumu classification. Starts empty - never auto-populated with guessed HKS codes.';
COMMENT ON TABLE hks_rusum_assessments IS
    'Local estimate only for one HksKunyeAllocation - never an official HKS assessment, municipal debt confirmation or payment, and never triggers a financial posting. At most one row ever exists per allocation; a NEEDS_REVIEW row may be recalculated in place exactly once (see protect_hks_rusum_assessment_calculation), with recomputation history preserved in the audit log.';
COMMENT ON COLUMN hks_rusum_assessments.official_rusum_amount IS
    'Opaque remote response evidence only (mirrors hks_notifications.returned_rusum_miktari) - recorded alongside, never overwriting, the local calculation, and never a payment confirmation.';
COMMENT ON COLUMN hks_rusum_assessments.lab_discount_evaluated IS
    'On a CALCULATED row this is always true: reaching CALCULATED already confirmed the bildirim never declared laboratory analysis (Yönetmelik m.44/8), a verified negative determination that the halved rate does not apply - never a guess. A bildirim that DID declare analysis never reaches CALCULATED at all; see hks_rusum_assessments.outcome and protect_hks_rusum_assessment_calculation.';
