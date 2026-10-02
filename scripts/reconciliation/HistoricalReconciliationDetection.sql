-- READ-ONLY DETECTION ONLY.
-- NO REPAIR IS AUTHORIZED.
-- RUN ONLY WITH A DATABASE ROLE THAT CANNOT WRITE.
--
-- This pack inventories the 28 Stage 12 historical-reconciliation candidates.
-- It deliberately returns identifiers and bounded evidence, never credentials,
-- external payloads, or instructions that change data. UNKNOWN is not corruption.

-- Finding: Stage2:C1
-- Historical classification: POTENTIAL
-- Purpose: Inventory commercial-rule mutations that may require operator intent review.
-- Authoritative source: commercial_charge_definitions and append-only audit_events.
-- Affected condition: A rule existed or changed before the corrected UI identity contract.
-- Safe bucket: Audit evidence identifies the persisted rule and actual mutation only.
-- Ambiguous bucket: The database cannot prove which rule the operator intended to target.
-- No automatic repair: Preserve the persisted rule and investigate operator evidence.
SELECT c.organization_id,
       c.id AS entity_id,
       c.code,
       c.charge_type,
       c.calculation_type,
       c.active,
       c.created_at,
       c.updated_at,
       COUNT(a.id) AS audit_event_count,
       'UNKNOWN_OPERATOR_INTENT' AS evidence_status,
       'AMBIGUOUS' AS recommended_bucket
FROM commercial_charge_definitions c
LEFT JOIN audit_events a
  ON a.organization_id = c.organization_id
 AND a.entity_type = 'COMMERCIAL_RULE'
 AND a.entity_id = c.id
GROUP BY c.organization_id, c.id, c.code, c.charge_type, c.calculation_type,
         c.active, c.created_at, c.updated_at
ORDER BY c.organization_id, c.created_at, c.id;

-- Finding: Stage3:S3-C2
-- Historical classification: POTENTIAL
-- Purpose: Inventory consignment receipts whose actual persisted target may need operator review.
-- Authoritative source: consignment_receipts and append-only audit_events.
-- Affected condition: A receipt was saved or transitioned before verified route identity enforcement.
-- Safe bucket: Persisted receipt identity, state, branch, producer, and audit target are factual.
-- Ambiguous bucket: Intended screen target cannot be reconstructed from database state alone.
-- No automatic repair: Do not move, rewrite, or cancel a receipt based on UI inference.
SELECT r.organization_id,
       r.id AS entity_id,
       r.branch_id,
       r.producer_id,
       r.status,
       r.created_at,
       r.updated_at,
       COUNT(a.id) AS audit_event_count,
       'UNKNOWN_OPERATOR_INTENT' AS evidence_status,
       'AMBIGUOUS' AS recommended_bucket
FROM consignment_receipts r
LEFT JOIN audit_events a
  ON a.organization_id = r.organization_id
 AND a.entity_type = 'CONSIGNMENT_RECEIPT'
 AND a.entity_id = r.id
GROUP BY r.organization_id, r.id, r.branch_id, r.producer_id, r.status,
         r.created_at, r.updated_at
ORDER BY r.organization_id, r.created_at, r.id;

-- Finding: Stage4:S4-C1
-- Historical classification: DEFINITE_IF_AFFECTED_ROWS_EXIST
-- Purpose: Classify transferred consignment lots with missing producer ownership by ancestry.
-- Authoritative source: lots immutable source_lot_id chain and receipt provenance.
-- Affected condition: STOCK_TRANSFER plus CONSIGNMENT plus null producer_id.
-- Safe bucket: Complete acyclic same-tenant/product/acquisition chain ending in one producer-backed CONSIGNMENT_RECEIPT.
-- Ambiguous bucket: Missing source, cycle, depth overflow, tenant/product/acquisition mismatch, or non-unique/missing producer.
-- No automatic repair: Output evidence only; any proposed ownership correction requires approval.
WITH RECURSIVE candidates AS (
    SELECT l.id AS root_lot_id,
           l.organization_id AS root_organization_id,
           l.product_id AS root_product_id,
           l.source_lot_id
    FROM lots l
    WHERE l.origin_type = 'STOCK_TRANSFER'
      AND l.acquisition_type = 'CONSIGNMENT'
      AND l.producer_id IS NULL
), ancestry AS (
    SELECT c.root_lot_id,
           c.root_organization_id,
           c.root_product_id,
           l.id AS current_lot_id,
           l.source_lot_id,
           l.organization_id,
           l.product_id,
           l.acquisition_type,
           l.origin_type,
           l.producer_id,
           l.consignment_receipt_id,
           0 AS depth,
           ARRAY[l.id]::uuid[] AS path,
           FALSE AS cycle_detected,
           FALSE AS missing_source,
           FALSE AS organization_mismatch,
           FALSE AS product_mismatch,
           FALSE AS acquisition_mismatch
    FROM candidates c
    JOIN lots l ON l.id = c.root_lot_id
    UNION ALL
    SELECT a.root_lot_id,
           a.root_organization_id,
           a.root_product_id,
           s.id,
           s.source_lot_id,
           s.organization_id,
           s.product_id,
           s.acquisition_type,
           s.origin_type,
           s.producer_id,
           s.consignment_receipt_id,
           a.depth + 1,
           CASE WHEN s.id IS NULL THEN a.path ELSE a.path || s.id END,
           COALESCE(s.id = ANY(a.path), FALSE),
           s.id IS NULL,
           s.id IS NOT NULL AND s.organization_id IS DISTINCT FROM a.root_organization_id,
           s.id IS NOT NULL AND s.product_id IS DISTINCT FROM a.root_product_id,
           s.id IS NOT NULL AND s.acquisition_type IS DISTINCT FROM 'CONSIGNMENT'
    FROM ancestry a
    LEFT JOIN lots s ON s.id = a.source_lot_id
    WHERE a.source_lot_id IS NOT NULL
      AND a.depth < 64
      AND NOT a.cycle_detected
), classified AS (
    SELECT a.root_organization_id AS organization_id,
           a.root_lot_id AS entity_id,
           MAX(a.depth) AS traversed_depth,
           BOOL_OR(a.cycle_detected) AS cycle_detected,
           BOOL_OR(a.missing_source) AS missing_source,
           BOOL_OR(a.organization_mismatch) AS organization_mismatch,
           BOOL_OR(a.product_mismatch) AS product_mismatch,
           BOOL_OR(a.acquisition_mismatch) AS acquisition_mismatch,
           BOOL_OR(a.depth = 64 AND a.source_lot_id IS NOT NULL) AS depth_overflow,
           COUNT(DISTINCT a.producer_id) FILTER (WHERE a.producer_id IS NOT NULL) AS producer_identity_count,
           COUNT(*) FILTER (
               WHERE a.origin_type = 'CONSIGNMENT_RECEIPT'
                 AND a.producer_id IS NOT NULL
                 AND a.consignment_receipt_id IS NOT NULL
                 AND a.source_lot_id IS NULL
           ) AS proven_terminal_count,
           -- PostgreSQL has no MIN(uuid). Expose identity only when it is unique;
           -- a conflicting chain must not acquire a misleading representative producer.
           CASE WHEN COUNT(DISTINCT a.producer_id) = 1
                THEN MIN(a.producer_id::text)::uuid END AS proven_producer_id,
           CASE WHEN COUNT(*) FILTER (
               WHERE a.origin_type = 'CONSIGNMENT_RECEIPT'
                 AND a.producer_id IS NOT NULL
                 AND a.consignment_receipt_id IS NOT NULL
                 AND a.source_lot_id IS NULL
           ) = 1 THEN (MIN(a.consignment_receipt_id::text) FILTER (
               WHERE a.origin_type = 'CONSIGNMENT_RECEIPT'
                 AND a.producer_id IS NOT NULL
                 AND a.source_lot_id IS NULL
           ))::uuid END AS terminal_receipt_id
    FROM ancestry a
    GROUP BY a.root_organization_id, a.root_lot_id
)
SELECT c.*,
       CASE
           WHEN NOT c.cycle_detected
            AND NOT c.missing_source
            AND NOT c.organization_mismatch
            AND NOT c.product_mismatch
            AND NOT c.acquisition_mismatch
            AND NOT c.depth_overflow
            AND c.producer_identity_count = 1
            AND c.proven_terminal_count = 1
           THEN 'SAFE_PROVEN'
           ELSE 'AMBIGUOUS'
       END AS evidence_status,
       CASE
           WHEN NOT c.cycle_detected
            AND NOT c.missing_source
            AND NOT c.organization_mismatch
            AND NOT c.product_mismatch
            AND NOT c.acquisition_mismatch
            AND NOT c.depth_overflow
            AND c.producer_identity_count = 1
            AND c.proven_terminal_count = 1
           THEN 'PROPOSE_ONLY_AFTER_OPERATOR_APPROVAL'
           ELSE 'NO'
       END AS automatic_repair
FROM classified c
ORDER BY c.organization_id, c.entity_id;

-- Finding: Stage4:S4-C3
-- Historical classification: POTENTIAL
-- Purpose: Inventory stock-transfer drafts/changes whose persisted target may need review.
-- Authoritative source: stock_transfers and append-only audit_events.
-- Affected condition: Transfer edited before verified route identity enforcement.
-- Safe bucket: Persisted transfer, source/destination branch, state, and audit identity are factual.
-- Ambiguous bucket: Intended UI transfer is not persisted as authoritative evidence.
-- No automatic repair: Never reassign or reverse a transfer from inferred screen intent.
SELECT t.organization_id,
       t.id AS entity_id,
       t.source_branch_id,
       t.destination_branch_id,
       t.status,
       t.created_at,
       t.updated_at,
       COUNT(a.id) AS audit_event_count,
       'UNKNOWN_OPERATOR_INTENT' AS evidence_status,
       'AMBIGUOUS' AS recommended_bucket
FROM stock_transfers t
LEFT JOIN audit_events a
  ON a.organization_id = t.organization_id
 AND a.entity_type = 'STOCK_TRANSFER'
 AND a.entity_id = t.id
GROUP BY t.organization_id, t.id, t.source_branch_id, t.destination_branch_id,
         t.status, t.created_at, t.updated_at
ORDER BY t.organization_id, t.created_at, t.id;

-- Finding: Stage4:S4-C4
-- Historical classification: POTENTIAL
-- Purpose: Inventory transfer/adjustment lifecycle actions potentially exposed under stale detail context.
-- Authoritative source: append-only audit_events and persisted entity IDs.
-- Affected condition: Lifecycle action predates verified dialog and route ownership.
-- Safe bucket: The entity actually mutated, action, actor, branch, and time are authoritative.
-- Ambiguous bucket: The entity the operator intended to mutate is unknowable locally.
-- No automatic repair: Investigate audit evidence; do not reverse a valid mutation automatically.
SELECT a.organization_id,
       a.entity_type,
       a.entity_id,
       a.branch_id,
       a.actor_user_id,
       a.action,
       a.occurred_at,
       'UNKNOWN_OPERATOR_INTENT' AS evidence_status,
       'AMBIGUOUS' AS recommended_bucket
FROM audit_events a
WHERE a.entity_type IN ('STOCK_TRANSFER', 'STOCK_ADJUSTMENT')
  AND a.action IN ('UPDATE', 'COMPLETE', 'CANCEL', 'REVERSE')
ORDER BY a.organization_id, a.occurred_at, a.id;

-- Finding: Stage5:S5-C1
-- Historical classification: POTENTIAL
-- Purpose: Inventory sale lifecycle actions that may have been invoked from stale sale detail.
-- Authoritative source: sales and append-only audit_events.
-- Affected condition: Complete/cancel action predates verified displayed-sale targeting.
-- Safe bucket: Persisted sale state and actual audited mutation target are authoritative.
-- Ambiguous bucket: Intended UI target is not reconstructable from database state.
-- No automatic repair: Review operator evidence; never reverse a sale solely from this inventory.
SELECT s.organization_id,
       s.id AS entity_id,
       s.branch_id,
       s.customer_id,
       s.status,
       a.action,
       a.actor_user_id,
       a.occurred_at,
       'UNKNOWN_OPERATOR_INTENT' AS evidence_status,
       'AMBIGUOUS' AS recommended_bucket
FROM sales s
JOIN audit_events a
  ON a.organization_id = s.organization_id
 AND a.entity_type = 'SALE'
 AND a.entity_id = s.id
WHERE a.action IN ('COMPLETE', 'CANCEL', 'UPDATE')
ORDER BY s.organization_id, a.occurred_at, s.id;

-- Finding: Stage5:S5-C2
-- Historical classification: POTENTIAL
-- Purpose: Inventory edited sales whose persisted target may differ from historical screen intent.
-- Authoritative source: sales and append-only audit_events.
-- Affected condition: Sale edit occurred before loaded-ID equality was enforced.
-- Safe bucket: Persisted target, branch, customer, status, and audit actor/time are factual.
-- Ambiguous bucket: Intended route entity cannot be inferred safely.
-- No automatic repair: Do not copy values between sales or reconstruct an intended target.
SELECT s.organization_id,
       s.id AS entity_id,
       s.branch_id,
       s.customer_id,
       s.status,
       s.created_at,
       s.updated_at,
       COUNT(a.id) FILTER (WHERE a.action = 'UPDATE') AS update_audit_count,
       'UNKNOWN_OPERATOR_INTENT' AS evidence_status,
       'AMBIGUOUS' AS recommended_bucket
FROM sales s
LEFT JOIN audit_events a
  ON a.organization_id = s.organization_id
 AND a.entity_type = 'SALE'
 AND a.entity_id = s.id
GROUP BY s.organization_id, s.id, s.branch_id, s.customer_id, s.status,
         s.created_at, s.updated_at
ORDER BY s.organization_id, s.updated_at, s.id;

-- Finding: Stage5:S5-C3
-- Historical classification: POTENTIAL
-- Purpose: Detect HKS sale notifications attached to sales now locally ineligible.
-- Authoritative source: hks_notifications, hks_kunye_allocations, sale_items, and sales.
-- Affected condition: Sale-backed HKS history exists while current sale state is not COMPLETED.
-- Safe bucket: Local sale/notification identities and persisted lifecycle states are factual.
-- Ambiguous bucket: External acceptance/reversal truth requires HKS or operator evidence.
-- No automatic repair: Preserve external history and do not fabricate official cancellation.
SELECT n.organization_id,
       n.id AS entity_id,
       n.account_id,
       n.source_id AS kunye_allocation_id,
       s.id AS sale_id,
       s.status AS sale_status,
       n.status AS notification_status,
       n.created_at,
       n.updated_at,
       'NEEDS_EXTERNAL_EVIDENCE' AS evidence_status,
       'EXTERNAL_EVIDENCE_REQUIRED' AS recommended_bucket
FROM hks_notifications n
JOIN hks_kunye_allocations ka
  ON ka.id = n.source_id
 AND ka.organization_id = n.organization_id
JOIN sale_items si ON si.id = ka.sale_item_id
JOIN sales s
  ON s.id = si.sale_id
 AND s.organization_id = n.organization_id
WHERE n.source_type = 'SALE_KUNYE_ALLOCATION'
  AND s.status <> 'COMPLETED'
ORDER BY n.organization_id, s.id, n.created_at, n.id;

-- Finding: Stage5:S5-C4
-- Historical classification: DEFINITE_IF_AFFECTED_ROWS_EXIST
-- Purpose: Detect settlement lines whose sale is cancelled or otherwise locally ineligible.
-- Authoritative source: settlement snapshots, sale allocation ancestry, sales, and financial_movements.
-- Affected condition: A settlement line references an allocation belonging to a non-COMPLETED sale.
-- Safe bucket: Current statuses, frozen line values, and canonical financial posting/reversal evidence.
-- Ambiguous bucket: Confirmed history may require review/compensation policy, never silent rewriting.
-- No automatic repair: DRAFT may be reviewed later; confirmed history remains immutable.
WITH posting_evidence AS (
    SELECT fm.organization_id,
           fm.reference_id AS settlement_id,
           COUNT(*) FILTER (WHERE fm.movement_type = 'PRODUCER_SETTLEMENT') AS posting_count,
           COUNT(*) FILTER (WHERE fm.movement_type = 'PRODUCER_SETTLEMENT_REVERSAL') AS reversal_count,
           COALESCE(SUM(fm.amount), 0) AS net_movement_amount
    FROM financial_movements fm
    WHERE fm.reference_type = 'PRODUCER_SETTLEMENT'
      AND fm.movement_type IN ('PRODUCER_SETTLEMENT', 'PRODUCER_SETTLEMENT_REVERSAL')
    GROUP BY fm.organization_id, fm.reference_id
)
SELECT ps.organization_id,
       ps.id AS settlement_id,
       ps.status AS settlement_status,
       psl.id AS settlement_line_id,
       psl.sale_item_lot_allocation_id,
       s.id AS sale_id,
       s.status AS sale_status,
       psl.active,
       psl.quantity,
       psl.gross_proceeds_amount,
       COALESCE(pe.posting_count, 0) AS posting_count,
       COALESCE(pe.reversal_count, 0) AS reversal_count,
       COALESCE(pe.net_movement_amount, 0) AS net_movement_amount,
       CASE WHEN ps.status = 'DRAFT' THEN 'SAFE_PROVEN_DRAFT_STALE_ELIGIBILITY'
            ELSE 'PROVEN_HISTORY_REQUIRES_REVIEW' END AS evidence_status,
       CASE WHEN ps.status = 'DRAFT' THEN 'SAFE_PROVEN' ELSE 'AMBIGUOUS' END AS recommended_bucket
FROM producer_consignment_settlements ps
JOIN producer_settlement_lines psl ON psl.settlement_id = ps.id
JOIN sale_item_lot_allocations sla ON sla.id = psl.sale_item_lot_allocation_id
JOIN sale_items si ON si.id = sla.sale_item_id
JOIN sales s
  ON s.id = si.sale_id
 AND s.organization_id = ps.organization_id
LEFT JOIN posting_evidence pe
  ON pe.organization_id = ps.organization_id
 AND pe.settlement_id = ps.id
WHERE s.status <> 'COMPLETED'
ORDER BY ps.organization_id, ps.id, psl.id;

-- Finding: Stage6:S6-C3
-- Historical classification: POTENTIAL
-- Purpose: Inventory current-account mutations that may have been initiated under stale party context.
-- Authoritative source: financial_accounts, financial_movements, and source references.
-- Affected condition: Party mutation predates verified party identity in the desktop.
-- Safe bucket: Canonical account, movement, source, amount, and reversal linkage are factual.
-- Ambiguous bucket: Intended party cannot be reconstructed from the committed movement.
-- No automatic repair: Never move a ledger entry to another party from UI inference.
SELECT fa.organization_id,
       fa.id AS financial_account_id,
       fa.party_type,
       fa.party_id,
       fm.id AS entity_id,
       fm.movement_type,
       fm.amount,
       fm.movement_date,
       fm.reference_type,
       fm.reference_id,
       fm.reversal_of_movement_id,
       'UNKNOWN_OPERATOR_INTENT' AS evidence_status,
       'AMBIGUOUS' AS recommended_bucket
FROM financial_accounts fa
JOIN financial_movements fm
  ON fm.financial_account_id = fa.id
 AND fm.organization_id = fa.organization_id
WHERE fm.movement_type IN (
    'CUSTOMER_COLLECTION', 'CUSTOMER_COLLECTION_REVERSAL',
    'PRODUCER_PAYMENT', 'PRODUCER_PAYMENT_REVERSAL',
    'CUSTOMER_OPENING_BALANCE', 'CUSTOMER_OPENING_BALANCE_REVERSAL',
    'PRODUCER_OPENING_BALANCE', 'PRODUCER_OPENING_BALANCE_REVERSAL'
)
ORDER BY fa.organization_id, fm.movement_date, fm.id;

-- Finding: Stage6:S6-C4
-- Historical classification: POTENTIAL
-- Purpose: Inventory treasury mutations performed before verified account/transfer detail ownership.
-- Authoritative source: append-only audit_events for treasury entities.
-- Affected condition: Treasury lifecycle action predates route/dialog target verification.
-- Safe bucket: Actual persisted target, actor, action, branch, and timestamp are factual.
-- Ambiguous bucket: Intended account or transfer is not recoverable from local state.
-- No automatic repair: Financial history must not be reattributed automatically.
SELECT a.organization_id,
       a.entity_type,
       a.entity_id,
       a.branch_id,
       a.actor_user_id,
       a.action,
       a.occurred_at,
       'UNKNOWN_OPERATOR_INTENT' AS evidence_status,
       'AMBIGUOUS' AS recommended_bucket
FROM audit_events a
WHERE a.entity_type IN ('TREASURY_ACCOUNT', 'TREASURY_TRANSFER')
  AND a.action IN ('UPDATE', 'ACTIVATE', 'DEACTIVATE', 'REVERSE')
ORDER BY a.organization_id, a.occurred_at, a.id;

-- Finding: Stage7:S7-C2
-- Historical classification: POTENTIAL
-- Purpose: Inventory settlement mutations that may have used stale detail or preview context.
-- Authoritative source: frozen settlements, lines, deductions, and append-only audit_events.
-- Affected condition: Settlement action predates verified detail/preview context ownership.
-- Safe bucket: Actual settlement, producer, branch, frozen values, and audit target are factual.
-- Ambiguous bucket: Intended settlement or preview context is not reconstructable.
-- No automatic repair: Do not recalculate, reverse, or reassign immutable financial history.
SELECT ps.organization_id,
       ps.id AS entity_id,
       ps.branch_id,
       ps.producer_id,
       ps.status,
       ps.cutoff_date,
       ps.gross_proceeds_amount,
       ps.net_payable_amount,
       COUNT(DISTINCT psl.id) AS line_count,
       COUNT(DISTINCT a.id) AS audit_event_count,
       'UNKNOWN_OPERATOR_INTENT' AS evidence_status,
       'AMBIGUOUS' AS recommended_bucket
FROM producer_consignment_settlements ps
LEFT JOIN producer_settlement_lines psl ON psl.settlement_id = ps.id
LEFT JOIN audit_events a
  ON a.organization_id = ps.organization_id
 AND a.entity_type = 'PRODUCER_CONSIGNMENT_SETTLEMENT'
 AND a.entity_id = ps.id
GROUP BY ps.organization_id, ps.id, ps.branch_id, ps.producer_id, ps.status,
         ps.cutoff_date, ps.gross_proceeds_amount, ps.net_payable_amount
ORDER BY ps.organization_id, ps.created_at, ps.id;

-- Finding: Stage8:S8-C2
-- Historical classification: POTENTIAL
-- Purpose: Identify completed inbound receipts whose historical HKS evidence needs external review.
-- Authoritative source: inbound_shipment_drafts, source links, and immutable incoming observations.
-- Affected condition: Terminal conversion exists but evidence predates terminal evidence freezing.
-- Safe bucket: Persisted observation IDs, hashes, sequence, and converted receipt identity are factual.
-- Ambiguous bucket: Later provider/master evidence cannot prove what was used historically.
-- No automatic repair: Preserve completed receipt and observation history; never substitute current mapping.
SELECT d.organization_id,
       d.id AS entity_id,
       d.account_id,
       d.branch_id,
       d.status,
       d.converted_goods_receipt_id,
       d.converted_consignment_receipt_id,
       d.converted_at,
       d.remote_changed_after_verification,
       COUNT(DISTINCT src.observation_id) AS source_observation_count,
       MIN(o.observed_at) AS first_observed_at,
       MAX(o.observed_at) AS last_observed_at,
       COUNT(DISTINCT o.content_hash) AS observation_hash_count,
       'NEEDS_EXTERNAL_EVIDENCE' AS evidence_status,
       'EXTERNAL_EVIDENCE_REQUIRED' AS recommended_bucket
FROM inbound_shipment_drafts d
LEFT JOIN inbound_shipment_sources src ON src.draft_id = d.id
LEFT JOIN hks_incoming_observations o
  ON o.id = src.observation_id
 AND o.organization_id = d.organization_id
WHERE d.status IN ('CONVERTED', 'CANCELLED')
GROUP BY d.organization_id, d.id, d.account_id, d.branch_id, d.status,
         d.converted_goods_receipt_id, d.converted_consignment_receipt_id,
         d.converted_at, d.remote_changed_after_verification
ORDER BY d.organization_id, d.converted_at, d.id;

-- Finding: Stage8:S8-C3
-- Historical classification: DEFINITE_IF_AFFECTED_ROWS_EXIST
-- Purpose: Classify assessment location evidence without treating current mapping as historical truth.
-- Authoritative source: frozen input notification and its persisted workplace mapping identity/version.
-- Affected condition: Assessment lacks proven input or its captured mapping evidence is absent/incoherent.
-- Safe bucket: Frozen notification carries an organization-matching mapping identity and captured version.
-- Ambiguous bucket: Missing historical mapping evidence needs external/regulatory confirmation.
-- No automatic repair: Never infer an official workplace code from branch/display name/current mapping.
SELECT a.organization_id,
       a.id AS entity_id,
       a.status AS assessment_status,
       a.sale_location,
       a.input_notification_id,
       n.workplace_mapping_id,
       n.workplace_mapping_version,
       wm.branch_id,
       wm.external_workplace_type,
       wm.verification_status,
       wm.remote_verification_status,
       wm.version AS current_mapping_version,
       CASE
           WHEN a.input_notification_id IS NULL THEN 'UNKNOWN_HISTORICAL_EVIDENCE'
           WHEN n.id IS NULL OR wm.id IS NULL THEN 'INCOHERENT'
           WHEN n.organization_id IS DISTINCT FROM a.organization_id
             OR wm.organization_id IS DISTINCT FROM a.organization_id THEN 'INCOHERENT'
           WHEN n.workplace_mapping_version IS NULL THEN 'UNKNOWN_HISTORICAL_EVIDENCE'
           ELSE 'PROVEN_PERSISTED_MAPPING_REFERENCE'
       END AS evidence_status,
       'EXTERNAL_EVIDENCE_REQUIRED' AS recommended_bucket
FROM hks_rusum_assessments a
LEFT JOIN hks_notifications n
  ON n.id = a.input_notification_id
 AND n.organization_id = a.organization_id
LEFT JOIN hks_workplace_mappings wm
  ON wm.id = n.workplace_mapping_id
 AND wm.organization_id = a.organization_id
ORDER BY a.organization_id, a.created_at, a.id;

-- Finding: Stage8:S8-C4
-- Historical classification: DEFINITE_IF_AFFECTED_ROWS_EXIST
-- Purpose: Classify HKS product evidence against actual physical sale allocation bindings.
-- Authoritative source: assessment input notification, allocation bindings, sale items, lots, and mapping snapshot version.
-- Affected condition: Persisted HKS product evidence is missing or conflicts with physical allocation identity.
-- Safe bucket: One organization-consistent physical binding agrees with sale item product/unit and captured mapping.
-- Ambiguous bucket: Missing/conflicting binding or historical mapping evidence requires external review.
-- No automatic repair: Never substitute current product mapping or another allocation.
SELECT a.organization_id,
       a.id AS entity_id,
       a.input_notification_id,
       ka.id AS kunye_allocation_id,
       ka.sale_item_id,
       si.product_id AS sale_product_id,
       si.unit AS sale_unit,
       ka.allocated_unit AS allocation_unit,
       n.product_mapping_id,
       n.product_mapping_version,
       pm.official_product_id,
       pm.official_variant_id,
       pm.version AS current_mapping_version,
       COUNT(DISTINCT kb.sale_item_lot_allocation_id) AS physical_binding_count,
       COUNT(DISTINCT l.product_id) AS bound_product_count,
       BOOL_AND(l.product_id = si.product_id) AS all_bound_products_match,
       CASE
           WHEN a.input_notification_id IS NULL THEN 'UNKNOWN_HISTORICAL_EVIDENCE'
           WHEN n.id IS NULL OR ka.id IS NULL OR si.id IS NULL THEN 'INCOHERENT'
           WHEN COUNT(DISTINCT kb.sale_item_lot_allocation_id) = 0 THEN 'UNKNOWN_HISTORICAL_EVIDENCE'
           WHEN COUNT(DISTINCT l.product_id) <> 1 OR NOT BOOL_AND(l.product_id = si.product_id)
             OR ka.allocated_unit IS DISTINCT FROM si.unit THEN 'INCOHERENT'
           WHEN n.product_mapping_id IS NULL OR n.product_mapping_version IS NULL THEN 'UNKNOWN_HISTORICAL_EVIDENCE'
           ELSE 'PROVEN_PERSISTED_PHYSICAL_BINDING'
       END AS evidence_status,
       'EXTERNAL_EVIDENCE_REQUIRED' AS recommended_bucket
FROM hks_rusum_assessments a
LEFT JOIN hks_notifications n
  ON n.id = a.input_notification_id
 AND n.organization_id = a.organization_id
LEFT JOIN hks_kunye_allocations ka
  ON ka.id = a.kunye_allocation_id
 AND ka.organization_id = a.organization_id
LEFT JOIN sale_items si ON si.id = ka.sale_item_id
LEFT JOIN hks_kunye_allocation_lot_bindings kb
  ON kb.kunye_allocation_id = ka.id
 AND kb.organization_id = a.organization_id
LEFT JOIN sale_item_lot_allocations sla
  ON sla.id = kb.sale_item_lot_allocation_id
LEFT JOIN lots l
  ON l.id = sla.lot_id
 AND l.organization_id = a.organization_id
LEFT JOIN hks_product_mappings pm
  ON pm.id = n.product_mapping_id
 AND pm.organization_id = a.organization_id
GROUP BY a.organization_id, a.id, a.input_notification_id, ka.id, ka.sale_item_id,
         si.id, si.product_id, si.unit, ka.allocated_unit, n.id, n.product_mapping_id,
         n.product_mapping_version, pm.official_product_id, pm.official_variant_id, pm.version
ORDER BY a.organization_id, a.id;

-- Finding: Stage8:S8-C5
-- Historical classification: DEFINITE_IF_AFFECTED_ROWS_EXIST
-- Purpose: Classify V58 assessment provenance as PROVEN, LEGACY_UNKNOWN, or INCOHERENT.
-- Authoritative source: hks_rusum_assessments V58 provenance pair and tenant-aware notification link.
-- Affected condition: Legacy null provenance or an incoherent persisted pair/link.
-- Safe bucket: Both fields exist, hash shape is valid, and notification belongs to the same organization.
-- Ambiguous bucket: Both null is LEGACY_UNKNOWN; never infer a notification or historical hash.
-- No automatic repair: Preserve unknown legacy provenance and require external/regulatory evidence.
SELECT a.organization_id,
       a.id AS entity_id,
       a.status,
       a.input_notification_id,
       a.input_evidence_hash,
       CASE
           WHEN a.input_notification_id IS NULL AND a.input_evidence_hash IS NULL THEN 'LEGACY_UNKNOWN'
           WHEN a.input_notification_id IS NOT NULL
            AND a.input_evidence_hash IS NOT NULL
            AND length(a.input_evidence_hash) = 64
            AND n.id IS NOT NULL THEN 'PROVEN'
           ELSE 'INCOHERENT'
       END AS evidence_status,
       CASE WHEN a.input_notification_id IS NULL AND a.input_evidence_hash IS NULL
            THEN 'EXTERNAL_EVIDENCE_REQUIRED'
            ELSE 'READ_ONLY_REVIEW' END AS recommended_bucket
FROM hks_rusum_assessments a
LEFT JOIN hks_notifications n
  ON n.id = a.input_notification_id
 AND n.organization_id = a.organization_id
ORDER BY a.organization_id, a.created_at, a.id;

-- Finding: Stage8:S8-C6
-- Historical classification: POTENTIAL
-- Purpose: Inventory inbound producer/receipt selections made before verified UI context ownership.
-- Authoritative source: inbound_shipment_drafts and append-only audit_events.
-- Affected condition: Draft conversion or producer assignment predates guarded desktop context.
-- Safe bucket: Persisted draft, producer, receipt, branch, actor, and transition are factual.
-- Ambiguous bucket: The producer/receipt the operator intended cannot be proven locally.
-- No automatic repair: Do not reassign completed receiving history from inferred UI intent.
SELECT d.organization_id,
       d.id AS entity_id,
       d.branch_id,
       d.producer_id,
       d.status,
       d.converted_goods_receipt_id,
       d.converted_consignment_receipt_id,
       d.converted_at,
       COUNT(a.id) AS audit_event_count,
       'UNKNOWN_OPERATOR_INTENT' AS evidence_status,
       'AMBIGUOUS' AS recommended_bucket
FROM inbound_shipment_drafts d
LEFT JOIN audit_events a
  ON a.organization_id = d.organization_id
 AND a.entity_type = 'HKS_INBOUND_SHIPMENT'
 AND a.entity_id = d.id
GROUP BY d.organization_id, d.id, d.branch_id, d.producer_id, d.status,
         d.converted_goods_receipt_id, d.converted_consignment_receipt_id, d.converted_at
ORDER BY d.organization_id, d.created_at, d.id;

-- Finding: Stage9:S9-C1
-- Historical classification: POTENTIAL
-- Purpose: Record that cross-account provider-session contamination is not safely detectable in local rows.
-- Authoritative source: Provider/account session logs external to canonical business persistence.
-- Affected condition: Historical requests shared a username while belonging to different provider accounts.
-- Safe bucket: None from local business rows alone.
-- Ambiguous bucket: Provider/operator transport evidence is required.
-- No automatic repair: Preserve business history; do not infer which remote session served a request.
SELECT v.finding AS entity_id,
       v.evidence_status,
       v.recommended_bucket
FROM (VALUES
    ('Stage9:S9-C1', 'LOCAL_DATABASE_CANNOT_PROVE_SESSION_OWNERSHIP', 'EXTERNAL_EVIDENCE_REQUIRED')
) AS v(finding, evidence_status, recommended_bucket);

-- Finding: Stage9:S9-C2
-- Historical classification: DEFINITE_IF_AFFECTED_ROWS_EXIST
-- Purpose: Detect sales with multiple e-document lifecycles requiring legal/provider review.
-- Authoritative source: einvoice_submissions sale linkage and persisted lifecycle status.
-- Affected condition: More than one submission exists for one organization and sale.
-- Safe bucket: Current/non-terminal multiplicity is locally detectable; terminal histories remain immutable.
-- Ambiguous bucket: Provider acceptance and legal document disposition require external evidence.
-- No automatic repair: Never renumber or remove a successful legal document.
SELECT e.organization_id,
       e.sale_id AS entity_id,
       COUNT(*) AS submission_count,
       COUNT(*) FILTER (WHERE e.status IN ('PENDING', 'PROCESSING', 'RETRY_WAIT', 'CANCELLATION_PENDING')) AS current_count,
       COUNT(*) FILTER (WHERE e.status IN ('SUCCESS', 'FAILED', 'CANCELLED')) AS terminal_count,
       MIN(e.created_at) AS first_created_at,
       MAX(e.created_at) AS last_created_at,
       'NEEDS_PROVIDER_LEGAL_REVIEW' AS evidence_status,
       'EXTERNAL_EVIDENCE_REQUIRED' AS recommended_bucket
FROM einvoice_submissions e
WHERE e.sale_id IS NOT NULL
GROUP BY e.organization_id, e.sale_id
HAVING COUNT(*) > 1
ORDER BY e.organization_id, e.sale_id;

-- Finding: Stage9:S9-C3
-- Historical classification: DEFINITE_IF_AFFECTED_ROWS_EXIST
-- Purpose: Detect sale submissions whose frozen receiver identity does not match the sale customer identity.
-- Authoritative source: submission receiver identity, sale/customer linkage, and provider lifecycle state.
-- Affected condition: Receiver identity is absent from the customer's current legal identity set.
-- Safe bucket: Identity mismatch is locally detectable without exposing identity values.
-- Ambiguous bucket: Historical customer identity changes and provider truth require evidence review.
-- No automatic repair: Never rewrite receiver identity on a successful external document.
SELECT e.organization_id,
       e.id AS entity_id,
       e.sale_id,
       s.customer_id,
       e.document_type,
       e.status,
       e.created_at,
       CASE
           WHEN e.receiver_vkn = c.tax_number OR e.receiver_vkn = c.national_id
           THEN 'CURRENT_IDENTITY_MATCH'
           ELSE 'HISTORICAL_IDENTITY_MISMATCH_OR_CHANGE'
       END AS evidence_status,
       'EXTERNAL_EVIDENCE_REQUIRED' AS recommended_bucket
FROM einvoice_submissions e
JOIN sales s
  ON s.id = e.sale_id
 AND s.organization_id = e.organization_id
JOIN customers c
  ON c.id = s.customer_id
 AND c.organization_id = e.organization_id
WHERE e.sale_id IS NOT NULL
  AND e.receiver_vkn IS DISTINCT FROM c.tax_number
  AND e.receiver_vkn IS DISTINCT FROM c.national_id
ORDER BY e.organization_id, e.created_at, e.id;

-- Finding: Stage9:S9-C4
-- Historical classification: POTENTIAL
-- Purpose: Inventory e-Archive cancellation histories needing provider-outcome review.
-- Authoritative source: local submission lifecycle and V55 cancellation evidence.
-- Affected condition: EARSIV is cancellation-pending/cancelled or contains cancellation evidence.
-- Safe bucket: Local claim/status/timestamps are factual; provider outcome is not inferred.
-- Ambiguous bucket: Pre-remediation or uncertain remote outcomes require provider evidence.
-- No automatic repair: Do not repeat cancellation or clear a pending claim blindly.
SELECT e.organization_id,
       e.id AS entity_id,
       e.sale_id,
       e.status,
       e.attempt_count,
       e.cancellation_requested_at,
       e.sent_at,
       e.last_checked_at,
       e.last_error_category,
       e.updated_at,
       'NEEDS_PROVIDER_OUTCOME_REVIEW' AS evidence_status,
       'EXTERNAL_EVIDENCE_REQUIRED' AS recommended_bucket
FROM einvoice_submissions e
WHERE e.document_type = 'EARSIV'
  AND (e.status IN ('CANCELLATION_PENDING', 'CANCELLED')
       OR e.cancellation_requested_at IS NOT NULL)
ORDER BY e.organization_id, e.updated_at, e.id;

-- Finding: Stage9:S9-C5
-- Historical classification: POTENTIAL
-- Purpose: Inventory e-document successes/failures whose historical provider evidence may be insufficient.
-- Authoritative source: local submission status, hashes/status codes, and taxpayer-check timestamps.
-- Affected condition: Submission predates hardened SOAP evidence validation.
-- Safe bucket: Persisted local lifecycle/correlation fields are factual.
-- Ambiguous bucket: Authenticity and completeness of historical remote response require provider evidence.
-- No automatic repair: Do not upgrade or downgrade legal status from current local metadata alone.
SELECT e.organization_id,
       e.id AS entity_id,
       e.sale_id,
       e.document_type,
       e.status,
       e.gib_status_code,
       e.sent_at,
       e.last_checked_at,
       e.last_error_category,
       e.created_at,
       'NEEDS_PROVIDER_EVIDENCE_REVIEW' AS evidence_status,
       'EXTERNAL_EVIDENCE_REQUIRED' AS recommended_bucket
FROM einvoice_submissions e
WHERE e.status IN ('SUCCESS', 'FAILED', 'RETRY_WAIT')
ORDER BY e.organization_id, e.created_at, e.id;

-- Finding: Stage9:S9-C7
-- Historical classification: POTENTIAL
-- Purpose: Identify e-Archive cancellation records with legacy reason/evidence uncertainty.
-- Authoritative source: V55 bounded cancellation fields and local lifecycle status.
-- Affected condition: Cancellation evidence exists for an EARSIV submission.
-- Safe bucket: Presence, length, and lifecycle linkage are locally detectable without exposing reason text.
-- Ambiguous bucket: Historical truncation or provider-side reason requires operator/provider evidence.
-- No automatic repair: Never fabricate or replace a submitted cancellation reason.
SELECT e.organization_id,
       e.id AS entity_id,
       e.sale_id,
       e.status,
       e.cancellation_requested_at,
       CASE WHEN e.cancellation_reason IS NULL THEN NULL ELSE length(e.cancellation_reason) END AS reason_length,
       CASE
           WHEN e.cancellation_reason IS NULL THEN 'NO_LOCAL_REASON_EVIDENCE'
           WHEN length(e.cancellation_reason) BETWEEN 1 AND 300 THEN 'LOCAL_REASON_SHAPE_VALID'
           ELSE 'INCOHERENT'
       END AS evidence_status,
       'EXTERNAL_EVIDENCE_REQUIRED' AS recommended_bucket
FROM einvoice_submissions e
WHERE e.document_type = 'EARSIV'
  AND (e.cancellation_requested_at IS NOT NULL OR e.status IN ('CANCELLATION_PENDING', 'CANCELLED'))
ORDER BY e.organization_id, e.updated_at, e.id;

-- Finding: Stage10:S10-C1
-- Historical classification: POTENTIAL
-- Purpose: Inventory e-document records whose local audit/correlation trail may need provider review.
-- Authoritative source: submissions and append-only audit events, not inferred remote truth.
-- Affected condition: Submission lifecycle exists with missing or sparse local audit correlation.
-- Safe bucket: Submission and audit identities/timestamps are factual.
-- Ambiguous bucket: Missing local evidence does not prove the provider operation failed.
-- No automatic repair: Do not fabricate audit or provider outcomes.
SELECT e.organization_id,
       e.id AS entity_id,
       e.sale_id,
       e.document_type,
       e.status,
       e.created_at,
       e.updated_at,
       COUNT(a.id) AS audit_event_count,
       CASE WHEN COUNT(a.id) = 0 THEN 'LOCAL_AUDIT_EVIDENCE_GAP'
            ELSE 'LOCAL_AUDIT_EVIDENCE_PRESENT' END AS evidence_status,
       'EXTERNAL_EVIDENCE_REQUIRED' AS recommended_bucket
FROM einvoice_submissions e
LEFT JOIN audit_events a
  ON a.organization_id = e.organization_id
 AND a.entity_type = 'EINVOICE_SUBMISSION'
 AND a.entity_id = e.id
GROUP BY e.organization_id, e.id, e.sale_id, e.document_type, e.status,
         e.created_at, e.updated_at
ORDER BY e.organization_id, e.created_at, e.id;

-- Finding: Stage10:S10-C3
-- Historical classification: POTENTIAL
-- Purpose: Detect import header counters/status inconsistent with persisted row truth.
-- Authoritative source: import_batches and persisted import_rows results/timestamps.
-- Affected condition: Header counts differ from row aggregates or completed batch retains unprocessed rows.
-- Safe bucket: Counter/status discrepancy is deterministically detectable.
-- Ambiguous bucket: Operator intent for skipped/failed content is not inferred.
-- No automatic repair: Do not rerun imports or create business rows.
WITH row_truth AS (
    SELECT r.batch_id,
           COUNT(*) AS total_rows,
           COUNT(*) FILTER (WHERE r.result = 'IMPORTED') AS imported_rows,
           COUNT(*) FILTER (WHERE r.result IN ('SKIPPED', 'MATCHED_EXISTING')) AS skipped_rows,
           COUNT(*) FILTER (
               WHERE r.result IN ('VALID', 'MATCHED_EXISTING', 'SKIPPED')
                 AND r.imported_at IS NULL
           ) AS unprocessed_rows,
           COUNT(*) FILTER (WHERE r.result = 'FAILED') AS failed_rows
    FROM import_rows r
    GROUP BY r.batch_id
)
SELECT b.organization_id,
       b.id AS entity_id,
       b.import_type,
       b.status,
       b.total_row_count,
       b.imported_row_count,
       b.skipped_row_count,
       COALESCE(rt.total_rows, 0) AS persisted_total_rows,
       COALESCE(rt.imported_rows, 0) AS persisted_imported_rows,
       COALESCE(rt.skipped_rows, 0) AS persisted_skipped_rows,
       COALESCE(rt.unprocessed_rows, 0) AS persisted_unprocessed_rows,
       COALESCE(rt.failed_rows, 0) AS persisted_failed_rows,
       'SAFE_PROVEN_COUNTER_OR_LIFECYCLE_MISMATCH' AS evidence_status,
       'SAFE_PROVEN' AS recommended_bucket
FROM import_batches b
LEFT JOIN row_truth rt ON rt.batch_id = b.id
WHERE b.total_row_count IS DISTINCT FROM COALESCE(rt.total_rows, 0)
   OR b.imported_row_count IS DISTINCT FROM COALESCE(rt.imported_rows, 0)
   OR b.skipped_row_count IS DISTINCT FROM COALESCE(rt.skipped_rows, 0)
   OR (b.status = 'COMPLETED' AND COALESCE(rt.unprocessed_rows, 0) > 0)
ORDER BY b.organization_id, b.created_at, b.id;

-- Finding: Stage10:S10-C5
-- Historical classification: POTENTIAL
-- Purpose: Inventory reminder/note actions that may have used stale parent or route identity.
-- Authoritative source: operational entities and append-only audit_events.
-- Affected condition: Mutation predates verified parent/route identity guards.
-- Safe bucket: Actual parent/entity ID, actor, action, and timestamp are factual.
-- Ambiguous bucket: Intended reminder/note parent cannot be inferred.
-- No automatic repair: Do not re-parent, archive, complete, or cancel automatically.
SELECT a.organization_id,
       a.entity_type,
       a.entity_id,
       a.branch_id,
       a.actor_user_id,
       a.action,
       a.occurred_at,
       'UNKNOWN_OPERATOR_INTENT' AS evidence_status,
       'AMBIGUOUS' AS recommended_bucket
FROM audit_events a
WHERE a.entity_type IN ('OPERATIONAL_NOTE', 'OPERATIONAL_REMINDER')
  AND a.action IN ('UPDATE', 'COMPLETE', 'CANCEL')
ORDER BY a.organization_id, a.occurred_at, a.id;

-- Finding: Stage10:S10-C9
-- Historical classification: POTENTIAL
-- Purpose: Identify reversed opening inventory records lacking a discoverable correction reason.
-- Authoritative source: opening_inventory_records and prospective append-only audit metadata.
-- Affected condition: Reversed record has no bounded reason evidence in an associated reverse audit.
-- Safe bucket: Presence of reason evidence is detectable; the reason itself is not exposed here.
-- Ambiguous bucket: A missing historical explanation cannot be reconstructed safely.
-- No automatic repair: Never fabricate/backdate audit or overwrite the original opening reason.
SELECT o.organization_id,
       o.id AS entity_id,
       o.branch_id,
       o.product_id,
       o.status,
       o.created_at,
       o.reversed_at,
       COUNT(a.id) FILTER (
           WHERE a.action = 'REVERSE'
             AND a.metadata_json ? 'reason'
             AND length(btrim(a.metadata_json ->> 'reason')) > 0
       ) AS reverse_audit_reason_count,
       CASE
           WHEN COUNT(a.id) FILTER (
               WHERE a.action = 'REVERSE'
                 AND a.metadata_json ? 'reason'
                 AND length(btrim(a.metadata_json ->> 'reason')) > 0
           ) > 0 THEN 'REASON_EVIDENCE_PRESENT'
           ELSE 'IRRECOVERABLE_PROVENANCE_GAP'
       END AS evidence_status,
       'NO_LONGER_ACTIONABLE' AS recommended_bucket
FROM opening_inventory_records o
LEFT JOIN audit_events a
  ON a.organization_id = o.organization_id
 AND a.entity_type = 'OPENING_INVENTORY'
 AND a.entity_id = o.id
WHERE o.status = 'REVERSED'
GROUP BY o.organization_id, o.id, o.branch_id, o.product_id, o.status,
         o.created_at, o.reversed_at
ORDER BY o.organization_id, o.reversed_at, o.id;

-- Finding: Stage11:S11-C1
-- Historical classification: POTENTIAL
-- Purpose: Record that historical restore-input deletion cannot be detected from business tables.
-- Authoritative source: Operator backup filesystem and recovery execution evidence, outside this database.
-- Affected condition: A historical restore selected an old archive while safety-backup retention ran.
-- Safe bucket: None in canonical ERP rows alone.
-- Ambiguous bucket: Operator/filesystem evidence is required; no backup archive is inspected here.
-- No automatic repair: Do not infer or repeat a restore.
SELECT v.finding AS entity_id,
       v.evidence_status,
       v.recommended_bucket
FROM (VALUES
    ('Stage11:S11-C1', 'LOCAL_DATABASE_CANNOT_PROVE_RESTORE_INPUT_HISTORY', 'EXTERNAL_EVIDENCE_REQUIRED')
) AS v(finding, evidence_status, recommended_bucket);
