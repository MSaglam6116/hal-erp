-- HKS Phase 5F: producer consignment settlement (icmal). Turns eligible, not-yet-settled physical
-- consignment sale portions (existing SaleItemLotAllocation ledger, filtered to CONSIGNMENT-
-- acquisition lots) into a frozen gross-proceeds/commission/deductions/net-payable snapshot, and
-- posts the producer payable to the existing financial ledger at confirmation only. Reuses existing
-- Lot/ConsignmentReceipt/SaleItemLotAllocation/FinancialMovement infrastructure; introduces no
-- parallel inventory, allocation or accounting engine. No live HKS requests are made by this
-- migration or the code it supports; saleDispatchEnabled remains false by default (Phase 5D).

-- Widen the existing financial movement CHECK constraints (V8, extended V25) to add the producer
-- settlement movement pair, following the exact same pattern as every prior extension.
ALTER TABLE financial_movements DROP CONSTRAINT ck_financial_movements_type;
ALTER TABLE financial_movements ADD CONSTRAINT ck_financial_movements_type CHECK(movement_type IN(
    'CUSTOMER_SALE','CUSTOMER_COLLECTION','CUSTOMER_SALE_REVERSAL','CUSTOMER_COLLECTION_REVERSAL',
    'PRODUCER_PURCHASE','PRODUCER_PAYMENT','PRODUCER_PURCHASE_REVERSAL','PRODUCER_PAYMENT_REVERSAL',
    'CUSTOMER_OPENING_BALANCE','CUSTOMER_OPENING_BALANCE_REVERSAL',
    'PRODUCER_OPENING_BALANCE','PRODUCER_OPENING_BALANCE_REVERSAL',
    'PRODUCER_SETTLEMENT','PRODUCER_SETTLEMENT_REVERSAL'
));
ALTER TABLE financial_movements DROP CONSTRAINT ck_financial_movements_sign;
ALTER TABLE financial_movements ADD CONSTRAINT ck_financial_movements_sign CHECK(
    (movement_type IN('CUSTOMER_SALE','CUSTOMER_COLLECTION_REVERSAL','PRODUCER_PURCHASE','PRODUCER_PAYMENT_REVERSAL',
                      'PRODUCER_SETTLEMENT') AND amount >= 0)
    OR (movement_type IN('CUSTOMER_COLLECTION','CUSTOMER_SALE_REVERSAL','PRODUCER_PAYMENT','PRODUCER_PURCHASE_REVERSAL',
                         'PRODUCER_SETTLEMENT_REVERSAL') AND amount <= 0)
    OR (movement_type IN('CUSTOMER_OPENING_BALANCE','CUSTOMER_OPENING_BALANCE_REVERSAL',
                         'PRODUCER_OPENING_BALANCE','PRODUCER_OPENING_BALANCE_REVERSAL') AND amount <> 0)
);
ALTER TABLE financial_movements DROP CONSTRAINT ck_financial_movements_reversal_link;
ALTER TABLE financial_movements ADD CONSTRAINT ck_financial_movements_reversal_link CHECK(
    (movement_type IN('CUSTOMER_SALE_REVERSAL','CUSTOMER_COLLECTION_REVERSAL','PRODUCER_PURCHASE_REVERSAL',
                      'PRODUCER_PAYMENT_REVERSAL','CUSTOMER_OPENING_BALANCE_REVERSAL','PRODUCER_OPENING_BALANCE_REVERSAL',
                      'PRODUCER_SETTLEMENT_REVERSAL')
     AND reversal_of_movement_id IS NOT NULL)
    OR (movement_type IN('CUSTOMER_SALE','CUSTOMER_COLLECTION','PRODUCER_PURCHASE','PRODUCER_PAYMENT',
                         'CUSTOMER_OPENING_BALANCE','PRODUCER_OPENING_BALANCE','PRODUCER_SETTLEMENT')
        AND reversal_of_movement_id IS NULL)
);

ALTER TABLE audit_events DROP CONSTRAINT ck_audit_events_entity_type;
ALTER TABLE audit_events ADD CONSTRAINT ck_audit_events_entity_type CHECK (entity_type IN (
    'GOODS_RECEIPT','CONSIGNMENT_RECEIPT','SALE','CUSTOMER_COLLECTION','PRODUCER_PAYMENT',
    'STOCK_ADJUSTMENT','STOCK_TRANSFER','CUSTOMER','PRODUCER','PRODUCT','PRODUCT_CATALOG_OPTION',
    'COMMERCIAL_RULE','USER','COMPANY','BRANCH','TREASURY_ACCOUNT','TREASURY_TRANSFER','OPERATIONAL_NOTE',
    'OPERATIONAL_REMINDER','ORGANIZATION','IMPORT_BATCH','FINANCIAL_MOVEMENT','OPENING_INVENTORY',
    'ORGANIZATION_SUBSCRIPTION','PLATFORM_PRODUCT','PLATFORM_PRODUCT_PRICE','PLATFORM_PAYMENT_SETTINGS',
    'SUBSCRIPTION_ORDER','HKS_ACCOUNT','HKS_WORKPLACE_MAPPING','HKS_REFERENCE_SYNC','HKS_PRODUCT_MAPPING',
    'HKS_INCOMING_OBSERVATION','HKS_INBOUND_SHIPMENT','HKS_NOTIFICATION','HKS_KUNYE','HKS_LOT_ASSOCIATION',
    'HKS_KUNYE_ALLOCATION','HKS_RUSUM_ASSESSMENT','PRODUCER_CONSIGNMENT_SETTLEMENT'
));

-- The icmal aggregate itself. Commission is an explicit, operator-entered, frozen input (rate XOR
-- fixed amount, never both) - never auto-derived from a SALE/GOODS_RECEIPT-scoped
-- CommercialChargeDefinition (CommercialTransactionType has no settlement-compatible value) and
-- never auto-derived from a Phase 5E HksRusumAssessment (legal liability/finality/deductibility are
-- unverified - see docs/domain/REGULATORY_ASSUMPTIONS.md section 8/9).
CREATE TABLE producer_consignment_settlements (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    company_id UUID NOT NULL REFERENCES companies(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    producer_id UUID NOT NULL REFERENCES producers(id),
    settlement_number VARCHAR(100) NOT NULL,
    cutoff_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL,
    commission_rate_percent NUMERIC(7,4),
    commission_fixed_amount NUMERIC(19,2),
    gross_proceeds_amount NUMERIC(19,2) NOT NULL,
    commission_amount NUMERIC(19,2) NOT NULL,
    deductions_total NUMERIC(19,2) NOT NULL,
    net_payable_amount NUMERIC(19,2) NOT NULL,
    notes VARCHAR(1000),
    review_reason VARCHAR(500),
    flagged_for_review_at TIMESTAMPTZ,
    created_by_user_id UUID NOT NULL REFERENCES app_users(id),
    confirmed_by_user_id UUID REFERENCES app_users(id),
    confirmed_at TIMESTAMPTZ,
    reversed_by_user_id UUID REFERENCES app_users(id),
    reversed_at TIMESTAMPTZ,
    reversal_reason VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_pcs_org_number UNIQUE (organization_id, settlement_number),
    CONSTRAINT ck_pcs_number_not_blank CHECK (btrim(settlement_number) <> ''),
    CONSTRAINT ck_pcs_status CHECK (status IN ('DRAFT','CONFIRMED','REVERSED','NEEDS_REVIEW')),
    CONSTRAINT ck_pcs_commission_exclusive CHECK (
        commission_rate_percent IS NULL OR commission_fixed_amount IS NULL
    ),
    CONSTRAINT ck_pcs_commission_rate CHECK (
        commission_rate_percent IS NULL OR (commission_rate_percent >= 0 AND commission_rate_percent <= 100)
    ),
    CONSTRAINT ck_pcs_commission_fixed CHECK (commission_fixed_amount IS NULL OR commission_fixed_amount >= 0),
    CONSTRAINT ck_pcs_amounts_non_negative CHECK (
        gross_proceeds_amount >= 0 AND commission_amount >= 0 AND deductions_total >= 0
    ),
    CONSTRAINT ck_pcs_net_payable_consistent CHECK (
        net_payable_amount = gross_proceeds_amount - commission_amount - deductions_total
    ),
    CONSTRAINT ck_pcs_confirmation CHECK (
        (status = 'DRAFT' AND confirmed_by_user_id IS NULL AND confirmed_at IS NULL)
        OR (status IN ('CONFIRMED','REVERSED','NEEDS_REVIEW') AND confirmed_by_user_id IS NOT NULL AND confirmed_at IS NOT NULL)
    ),
    CONSTRAINT ck_pcs_reversal CHECK (
        (status = 'REVERSED' AND reversed_by_user_id IS NOT NULL AND reversed_at IS NOT NULL AND reversal_reason IS NOT NULL)
        OR (status <> 'REVERSED' AND reversed_by_user_id IS NULL AND reversed_at IS NULL AND reversal_reason IS NULL)
    ),
    CONSTRAINT ck_pcs_review CHECK (
        (status = 'NEEDS_REVIEW' AND review_reason IS NOT NULL AND flagged_for_review_at IS NOT NULL)
        OR (status <> 'NEEDS_REVIEW' AND review_reason IS NULL AND flagged_for_review_at IS NULL)
    )
);
CREATE INDEX idx_pcs_producer ON producer_consignment_settlements(organization_id, producer_id, cutoff_date DESC);
CREATE INDEX idx_pcs_branch ON producer_consignment_settlements(organization_id, branch_id, cutoff_date DESC);
CREATE INDEX idx_pcs_status ON producer_consignment_settlements(organization_id, status);

INSERT INTO business_number_types(number_type, table_name, column_name, prefix, legacy_pattern)
VALUES ('PRODUCER_SETTLEMENT','producer_consignment_settlements','settlement_number','ICM','^ICM-([0-9]+)$');
CREATE TRIGGER business_number_guard BEFORE INSERT OR UPDATE ON producer_consignment_settlements
    FOR EACH ROW EXECUTE FUNCTION assign_and_protect_business_number();

-- The calculation snapshot is immutable once the settlement leaves DRAFT; status/confirmation/
-- reversal/review/notes/version columns may still change as normal lifecycle writes.
CREATE FUNCTION protect_producer_settlement_calculation() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.status <> 'DRAFT' AND (
        OLD.cutoff_date IS DISTINCT FROM NEW.cutoff_date
        OR OLD.commission_rate_percent IS DISTINCT FROM NEW.commission_rate_percent
        OR OLD.commission_fixed_amount IS DISTINCT FROM NEW.commission_fixed_amount
        OR OLD.gross_proceeds_amount IS DISTINCT FROM NEW.gross_proceeds_amount
        OR OLD.commission_amount IS DISTINCT FROM NEW.commission_amount
        OR OLD.deductions_total IS DISTINCT FROM NEW.deductions_total
        OR OLD.net_payable_amount IS DISTINCT FROM NEW.net_payable_amount
    ) THEN
        RAISE EXCEPTION 'Producer settlement calculation snapshot is immutable once confirmed' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_protect_producer_settlement_calculation BEFORE UPDATE ON producer_consignment_settlements
    FOR EACH ROW EXECUTE FUNCTION protect_producer_settlement_calculation();

-- One attributable consignment sale portion (an existing SaleItemLotAllocation row - the physical
-- FIFO ledger is reused as-is, never duplicated). sale_item_lot_allocations has no organization_id
-- column of its own (only reachable via sale_item_id -> sale_items -> sale_id -> sales), so tenant
-- scope is enforced by a trigger, mirroring enforce_hks_kunye_allocation_scope() (V46) and
-- enforce_hks_kab_scope() (V47).
CREATE TABLE producer_settlement_lines (
    id UUID PRIMARY KEY,
    settlement_id UUID NOT NULL REFERENCES producer_consignment_settlements(id),
    sale_item_lot_allocation_id UUID NOT NULL REFERENCES sale_item_lot_allocations(id),
    quantity NUMERIC(19,3) NOT NULL,
    unit_price NUMERIC(19,4) NOT NULL,
    gross_proceeds_amount NUMERIC(19,2) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_psl_quantity CHECK (quantity > 0),
    CONSTRAINT ck_psl_unit_price CHECK (unit_price >= 0),
    CONSTRAINT ck_psl_gross_proceeds CHECK (gross_proceeds_amount >= 0)
);
-- At most one ACTIVE line per physical allocation, across every settlement ever created - the same
-- physical sale portion can never be paid through two different settlements. A REVERSED settlement's
-- lines are deactivated, freeing the allocation for a future settlement.
CREATE UNIQUE INDEX uk_producer_settlement_lines_allocation_active
    ON producer_settlement_lines(sale_item_lot_allocation_id) WHERE active;
CREATE INDEX idx_psl_settlement ON producer_settlement_lines(settlement_id);

CREATE FUNCTION enforce_producer_settlement_line_scope() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE allocation_org UUID; settlement_org UUID;
BEGIN
    SELECT s.organization_id INTO STRICT allocation_org
      FROM sale_item_lot_allocations sila
      JOIN sale_items si ON si.id = sila.sale_item_id
      JOIN sales s ON s.id = si.sale_id
     WHERE sila.id = NEW.sale_item_lot_allocation_id;
    SELECT organization_id INTO STRICT settlement_org
      FROM producer_consignment_settlements WHERE id = NEW.settlement_id;
    IF allocation_org IS DISTINCT FROM settlement_org THEN
        RAISE EXCEPTION 'Producer settlement line tenant mismatch' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_enforce_producer_settlement_line_scope BEFORE INSERT ON producer_settlement_lines
    FOR EACH ROW EXECUTE FUNCTION enforce_producer_settlement_line_scope();

-- The snapshot (allocation/quantity/price/proceeds/settlement linkage) never changes once written;
-- only active may transition true -> false (reversal), never back.
CREATE FUNCTION protect_producer_settlement_line() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.sale_item_lot_allocation_id IS DISTINCT FROM NEW.sale_item_lot_allocation_id
        OR OLD.settlement_id IS DISTINCT FROM NEW.settlement_id
        OR OLD.quantity IS DISTINCT FROM NEW.quantity
        OR OLD.unit_price IS DISTINCT FROM NEW.unit_price
        OR OLD.gross_proceeds_amount IS DISTINCT FROM NEW.gross_proceeds_amount
    THEN
        RAISE EXCEPTION 'Producer settlement line snapshot is immutable' USING ERRCODE = '23514';
    END IF;
    IF OLD.active = false AND NEW.active = true THEN
        RAISE EXCEPTION 'A producer settlement line cannot be reactivated' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_protect_producer_settlement_line BEFORE UPDATE ON producer_settlement_lines
    FOR EACH ROW EXECUTE FUNCTION protect_producer_settlement_line();

-- A DRAFT settlement's own recalculation freely deletes and recreates its lines (nothing posted
-- yet); once its settlement leaves DRAFT, a line becomes permanent evidence and can never be deleted.
CREATE FUNCTION protect_producer_settlement_line_no_delete() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE current_status VARCHAR(20);
BEGIN
    SELECT status INTO current_status FROM producer_consignment_settlements WHERE id = OLD.settlement_id;
    IF current_status IS DISTINCT FROM 'DRAFT' THEN
        RAISE EXCEPTION 'Cannot delete a settlement line once its settlement leaves DRAFT' USING ERRCODE = '23514';
    END IF;
    RETURN OLD;
END $$;
CREATE TRIGGER trg_producer_settlement_line_no_delete BEFORE DELETE ON producer_settlement_lines
    FOR EACH ROW EXECUTE FUNCTION protect_producer_settlement_line_no_delete();

-- Itemized, operator-documented deductions (never commission, which has its own dedicated fields on
-- the settlement; never a statutory rüsum category - see the class javadoc on
-- SettlementDeductionCategory). Addable only while DRAFT; permanent once confirmed.
CREATE TABLE producer_settlement_deductions (
    id UUID PRIMARY KEY,
    settlement_id UUID NOT NULL REFERENCES producer_consignment_settlements(id),
    category VARCHAR(30) NOT NULL,
    description VARCHAR(500) NOT NULL,
    amount NUMERIC(19,2) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_psd_category CHECK (category IN ('CONTRACTUAL_EXPENSE','OTHER')),
    CONSTRAINT ck_psd_description_not_blank CHECK (btrim(description) <> ''),
    CONSTRAINT ck_psd_amount_positive CHECK (amount > 0)
);
CREATE INDEX idx_psd_settlement ON producer_settlement_deductions(settlement_id);

CREATE FUNCTION protect_settlement_deduction_no_delete() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE current_status VARCHAR(20);
BEGIN
    SELECT status INTO current_status FROM producer_consignment_settlements WHERE id = OLD.settlement_id;
    IF current_status IS DISTINCT FROM 'DRAFT' THEN
        RAISE EXCEPTION 'Cannot delete a settlement deduction once its settlement leaves DRAFT' USING ERRCODE = '23514';
    END IF;
    RETURN OLD;
END $$;
CREATE TRIGGER trg_settlement_deduction_no_delete BEFORE DELETE ON producer_settlement_deductions
    FOR EACH ROW EXECUTE FUNCTION protect_settlement_deduction_no_delete();

COMMENT ON TABLE producer_consignment_settlements IS
    'Producer-specific consignment settlement (icmal). Commission is a frozen, operator-entered input - never auto-derived from a SALE/GOODS_RECEIPT commercial rule or an unverified Phase 5E rüsum estimate. Net payable is posted to the existing financial ledger (PRODUCER_SETTLEMENT) only at confirmation.';
COMMENT ON TABLE producer_settlement_lines IS
    'One SaleItemLotAllocation (existing physical FIFO ledger) included in a settlement. At most one active line per allocation ever - the same physical sale portion is never paid through two different settlements.';
COMMENT ON TABLE producer_settlement_deductions IS
    'Itemized, operator-documented deductions from gross proceeds, separate from commission. Never populated from an unverified statutory rüsum estimate.';
