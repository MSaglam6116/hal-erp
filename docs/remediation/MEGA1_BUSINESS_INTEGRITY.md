# Mega 1 — Business Integrity

Date: 2026-09-29  
Baseline: `develop` at `bfd4337`

| Finding | Status | Remediation |
| --- | --- | --- |
| B05 / S5-C4 | DONE | Sale cancellation and settlement confirmation use the canonical `Sale → Settlement` pessimistic-lock order. Draft claims are recalculated during cancellation; confirmation re-reads locked sale/claim eligibility. |
| B06 / S7-C1 | DONE | Reviewed confirmed history can be reversed once, with the original snapshot/review evidence retained and the existing transactional financial compensation preserved. |
| B07 / S4-C1 | DONE | Transferred consignment lots retain a validated producer while allocations continue to reference the actual destination lot. |
| B08 / S4-C2 | DONE | Completed consignment-receipt lots are valid exact restoration targets; reversed/broken sources fail before writes. |
| B09 / S3-C1 | DONE | Receipt cancellation is now `DRAFT → CANCELLED` only and audit uses the actual previous state. |
| B10 / S10-C3 | DONE | Header imported/skipped progress is reconciled from committed row truth after every chunk and on failure. |
| B10 / S10-C4 | DONE | `FAILED`/interrupted `IMPORTING` batches resume under the same UUID; completed retries are idempotent and desktop history reopens the existing batch. |
| B34 / S7-C3 | DONE | Settlement request bounds and domain guards reject invalid commission/deduction/reversal and non-positive confirmation cases through controlled validation/state errors. |
| B34 / S7-C4 | DONE | Draft edits, recalculation, deduction removal, and cancellation-driven recalculation now emit mandatory transaction-bound audit evidence. |

## Settlement invariants (B05, B06, B34)

- Confirmation first reads the claimed sale IDs, locks those Sale rows in UUID order, then locks the settlement header and re-reads the claims. Changed claims conflict; cancelled/non-completed sales and wrong tenant/branch/producer/lot claims cannot post payable.
- Sale cancellation already holds the Sale lock. It locks all affected settlement headers in UUID order. DRAFT claims recalculate against current sale state; CONFIRMED history becomes `NEEDS_REVIEW` and is never silently rewritten.
- Review compensation remains one local transaction: status, active-claim release, exact financial reversal, and mandatory audit succeed or roll back together. Repeated reversal is idempotent. V56 permits paired review evidence to survive `NEEDS_REVIEW → REVERSED` without relaxing DRAFT/CONFIRMED constraints.
- Draft input/recalculation/deduction mutations audit trusted IDs, changed fields, claim count, and calculated amounts. Audit failure is propagated.

## Stock and receiving invariants (B07, B08, B09)

- A STOCK_TRANSFER destination retains its immediate `source_lot_id` and the source acquisition type. CONSIGNMENT ancestry is traversed for at most 64 nodes and must be acyclic, same-tenant, same-product, acquisition-compatible, and resolve to one producer-backed consignment receipt. PURCHASE destinations keep `producer_id` null.
- V57 enforces correct producer presence for new/updated transfer lots with a `NOT VALID` check so ambiguous historical rows are not guessed or destructively rewritten.
- Adjustment reversal restores exactly the original allocation lots in one transaction. CONSIGNMENT_RECEIPT sources are eligible only while their receipt remains COMPLETED.
- Goods receipt cancellation is guarded in both service and domain. COMPLETED, CANCELLED, and REVERSED cannot transition to CANCELLED.

### Historical transferred-lot reconciliation not executed

No live data was read or changed. A later authorized reconciliation should select `STOCK_TRANSFER` lots with `acquisition_type='CONSIGNMENT'` and `producer_id IS NULL`, traverse `source_lot_id` recursively, and separate:

- safe: acyclic same-organization/same-product CONSIGNMENT chains ending in exactly one producer-backed CONSIGNMENT_RECEIPT;
- ambiguous: missing source, cycle/depth overflow, tenant/product/acquisition mismatch, or multiple producer identities.

Only the safe bucket can be proposed for an operator-approved backfill; ambiguous rows require manual investigation. V57 remains unvalidated until that work is authorized.

## Import recovery invariants (B10)

- Every REQUIRES_NEW chunk holds the batch lock, processes only rows with `imported_at IS NULL` in importable states, commits business data and row result together, then recomputes persisted imported/skipped counters.
- A local failure rolls its current chunk back and marks the same batch FAILED using counts from already committed rows. Resume changes only that batch back to IMPORTING; committed rows and their `IMPORT_ROW` identities are not selected again.
- Repeated/concurrent confirm calls cooperate through the batch lock. COMPLETED is an idempotent terminal result. The desktop lists resumable READY/FAILED/IMPORTING batches and reuses their UUID.

## Verification

- Checkpoint A: `ProducerSettlementServiceTests` — 10 passed.
- Checkpoint B: `LotTransferProvenanceTests`, `StockAdjustmentReversalServiceTests`, `GoodsReceiptUpdateServiceTests` — 24 passed.
- Checkpoint C: importer lifecycle/coordinator tests — 8 passed; desktop onboarding-resume tests — 2 passed.
- Final focused backend regression: 52 passed, 0 failures/errors/skips.
- Desktop `npm run typecheck` passed; `npm run test:onboarding-resume` passed 2/2.
- PostgreSQL races: settlement cancel-versus-confirm regression added and compiled. `ImportLifecyclePostgresTests` was updated for idempotent completion. NOT RUN — Docker unavailable (`docker` executable absent).

Migrations: V56 and V57 only. V55 and earlier were not edited. No migration or live reconciliation was executed. External database/provider calls: none.

No policy-blocked item remains in this campaign. No HKS, e-document, authentication, provider-session, or unrelated finding behavior was changed.
