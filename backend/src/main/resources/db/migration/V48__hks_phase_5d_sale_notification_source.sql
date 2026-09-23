-- HKS Phase 5D: connect confirmed HksKunyeAllocations (and their immutable
-- HksKunyeAllocationLotBinding physical evidence) to the EXISTING Phase 4 durable
-- notification/outbox pipeline (V43), as a new HksNotificationSourceType value
-- ('SALE_KUNYE_ALLOCATION'). No parallel submission table, dispatch worker, retry scheduler or
-- reconciliation mechanism is introduced - hks_notifications/hks_submission_attempts/
-- hks_notification_status_history/hks_reconciliation_attempts and every trigger on them from V43
-- are reused exactly as built. Real HKS dispatch remains disabled by default
-- (halerp.hks.write.dispatch-enabled=false / HksWriteProperties); no live HKS calls are made by
-- this migration or the code it supports. No rüsum, settlement or icmal state is introduced.
--
-- A SALE_KUNYE_ALLOCATION notification's source_id is an hks_kunye_allocations.id. Traceability to
-- the Sale, SaleItem, HksKunye and HksAccount is reached through that row's own existing foreign
-- keys; traceability to the immutable physical binding evidence is reached by joining
-- hks_kunye_allocation_lot_bindings.kunye_allocation_id = hks_notifications.source_id. No new
-- column is required for this traceability.

ALTER TABLE hks_notifications DROP CONSTRAINT ck_hks_notification_source;
ALTER TABLE hks_notifications ADD CONSTRAINT ck_hks_notification_source
    CHECK(source_type IN('GOODS_RECEIPT','CONSIGNMENT_RECEIPT','INBOUND_SHIPMENT','SALE_KUNYE_ALLOCATION'));

-- enforce_hks_notification_scope() (V43) resolves each source_type's organization/branch via a
-- per-type IF/ELSIF lookup. CREATE OR REPLACE extends that lookup for the new source type without
-- altering V43's original CREATE FUNCTION statement. hks_kunye_allocations already carries
-- organization_id directly (denormalized, per V46); its branch is reached via
-- sale_item_id -> sale_items -> sales, mirroring enforce_hks_kunye_allocation_scope() (V46) and
-- enforce_hks_kab_scope() (V47).
CREATE OR REPLACE FUNCTION enforce_hks_notification_scope() RETURNS TRIGGER LANGUAGE plpgsql AS $$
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
    ELSIF NEW.source_type='SALE_KUNYE_ALLOCATION' THEN
        SELECT ka.organization_id, s.branch_id INTO STRICT source_org, source_branch
          FROM hks_kunye_allocations ka
          JOIN sale_items si ON si.id = ka.sale_item_id
          JOIN sales s ON s.id = si.sale_id
         WHERE ka.id = NEW.source_id;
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

-- Defense-in-depth mirror of HksNotificationService's application-layer eligibility check: a
-- SALE_KUNYE_ALLOCATION notification's source allocation must be CONFIRMED and have its FULL
-- allocated quantity backed by immutable physical bindings - not merely one existing binding row -
-- at the moment the notification is FIRST created. This is deliberately BEFORE INSERT only, not
-- BEFORE UPDATE: the notification's own status legitimately changes many times afterward
-- (DRAFT->READY->SENDING->CONFIRMED/...) via UPDATE statements that never touch
-- source_type/source_id (already separately protected as immutable by
-- protect_hks_notification_identity()), and the underlying allocation could later legitimately
-- become REVERSED for unrelated reasons (a cancelled sale) without that retroactively blocking the
-- already-in-flight notification's own independent lifecycle - that later race is instead re-checked
-- at every actual dispatch attempt by HksDispatchTransactions.saleSourceNoLongerEligible(), which
-- also re-verifies account/tenant scope under the same HksKunyeAllocation row lock
-- HksKunyeAllocationService.reverse() itself takes, most authoritatively at markDispatchStarted() -
-- the last transactional boundary before the un-transacted network call - since a stale INSERT-time
-- snapshot is not sufficient on its own to guard the real transmission moment.
CREATE FUNCTION enforce_hks_sale_notification_confirmed_evidence() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE allocation_status VARCHAR(20); allocation_quantity NUMERIC(19,3); evidence_quantity NUMERIC(19,3);
BEGIN
    IF NEW.source_type <> 'SALE_KUNYE_ALLOCATION' THEN RETURN NEW; END IF;
    SELECT status, allocated_quantity INTO STRICT allocation_status, allocation_quantity
      FROM hks_kunye_allocations WHERE id = NEW.source_id;
    IF allocation_status <> 'CONFIRMED' THEN
        RAISE EXCEPTION 'HKS sale notification requires a CONFIRMED regulatory allocation' USING ERRCODE='23514';
    END IF;
    SELECT coalesce(sum(bound_quantity), 0) INTO evidence_quantity
      FROM hks_kunye_allocation_lot_bindings WHERE kunye_allocation_id = NEW.source_id;
    IF evidence_quantity < allocation_quantity THEN
        RAISE EXCEPTION 'HKS sale notification requires the full allocated quantity to be backed by immutable physical lot bindings' USING ERRCODE='23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_hks_sale_notification_confirmed_evidence BEFORE INSERT ON hks_notifications
    FOR EACH ROW EXECUTE FUNCTION enforce_hks_sale_notification_confirmed_evidence();

-- Durable idempotency (Phase 5D review): uk_hks_notification_source_version alone permits two
-- DIFFERENT command_version rows for the same (organization, account, source_type, source_id) to
-- coexist, both non-terminal at once - a caller/bug could submit the same confirmed allocation
-- twice under two different command versions, producing two independently dispatchable
-- notifications for one regulatory allocation. This partial unique index closes that specifically
-- for SALE_KUNYE_ALLOCATION (the other three source types keep their existing, unmodified
-- behavior).
--
-- CANCELLED_BEFORE_SEND is the ONLY status excluded (i.e. the only one that frees this slot):
-- HksNotification.cancelBeforeSend() only ever applies to a command that was never actually sent
-- (status DRAFT/READY, attempt_count=0, no claim token), so it is safe to treat as if the original
-- notification attempt never happened, and a fresh one may legitimately take its place.
--
-- CONFIRMED is deliberately NOT excluded (unlike the first version of this index): CONFIRMED means
-- HKS already successfully accepted this exact original sales notification for this exact
-- allocation. Excluding it here would let a second, different command_version notification be
-- created for the very same allocation after a successful submission - an unverified
-- "correction"/"resubmission" concept this phase does not implement and must not accidentally
-- allow. Once CONFIRMED, this (organization, account, source_id) triple can never receive another
-- SALE_KUNYE_ALLOCATION notification row, full stop; FAILED_FINAL/REQUIRES_REVIEW/UNKNOWN_OUTCOME
-- are likewise never treated as free here - HksNotification's own state machine always resolves
-- those by retrying or reviewing the SAME row (approveProvenSafeRetry()), never by minting a new one.
CREATE UNIQUE INDEX uk_hks_notification_sale_active
    ON hks_notifications(organization_id, account_id, source_id)
    WHERE source_type='SALE_KUNYE_ALLOCATION' AND status <> 'CANCELLED_BEFORE_SEND';

COMMENT ON COLUMN hks_notifications.source_type IS
    'SALE_KUNYE_ALLOCATION notifications carry source_id = hks_kunye_allocations.id; traceability to the Sale/SaleItem/HksKunye/HksAccount and immutable physical HksKunyeAllocationLotBinding evidence is reached entirely through that existing foreign key chain - no parallel submission table is introduced.';
