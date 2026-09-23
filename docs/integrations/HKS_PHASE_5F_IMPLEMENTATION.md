# HKS Phase 5F implementation

## Phase 5F Scope

Phase 5F adds producer consignment settlement (icmal): turning eligible, physically-fulfilled consignment sale portions into a frozen gross-proceeds/commission/deductions/net-payable snapshot, and posting the net payable to the existing financial ledger at confirmation only. It is the final planned Phase 5 business-development stage. It makes no live HKS network call, adds no new HKS SOAP operation, and does not activate sale dispatch (`saleDispatchEnabled` remains `false`).

## Phase 5A-5E Baseline Preserved

Künye discovery/lot association (5A/5B), regulatory allocation (5C), guarded sale notification (5D), and rüsum calculation (5E) are untouched. Phase 5F reads none of their tables and writes none of them. A settlement's gross proceeds are computed from the existing physical `SaleItemLotAllocation` ledger, never from `HksKunye`/`HksLotAssociation`/`HksKunyeAllocation`/`HksRusumAssessment`. Physical inventory allocation, regulatory künye allocation, statutory rüsum estimation, and producer financial settlement remain four independent ledgers with independent evidence.

## Purchase vs. Consignment Separation

`GoodsReceiptService` (`BusinessMode.TRADER`) posts `PRODUCER_PURCHASE` at completion and creates `Lot`s with `acquisitionType=PURCHASE`. `ConsignmentReceiptService` (`BusinessMode.COMMISSION_AGENT`, unchanged by this phase) posts nothing financial at completion and creates `Lot`s with `acquisitionType=CONSIGNMENT`, `originType=CONSIGNMENT_RECEIPT`. Phase 5F's eligibility query (`ProducerSettlementLineRepository.findEligibleAllocationIds`) filters strictly on `lot.acquisition_type='CONSIGNMENT'`; a purchased lot can never enter a settlement.

## Domain Model

`ProducerConsignmentSettlement` (the icmal aggregate; `com.halerp.backend.settlement.domain`) holds the frozen `cutoffDate`, `commissionRatePercent` XOR `commissionFixedAmount` (both nullable, mutually exclusive, validated in the constructor), and the calculation snapshot (`grossProceedsAmount`, `commissionAmount`, `deductionsTotal`, `netPayableAmount`). `ProducerSettlementLine` is one included `SaleItemLotAllocation`, snapshotting `quantity`/`unitPrice`/`grossProceedsAmount` and an `active` flag (true until the line is superseded by a reversal). `SettlementDeduction` is an itemized, operator-documented deduction (`CONTRACTUAL_EXPENSE` or `OTHER` only - no statutory-rüsum category exists, deliberately). `ProducerSettlementStatus` is `DRAFT → CONFIRMED → REVERSED`, with `NEEDS_REVIEW` reachable only from `CONFIRMED` and reversible from either `CONFIRMED` or `NEEDS_REVIEW`.

## Gross Proceeds Formula and Its Documented Limitation

Each line's gross proceeds is `allocation.quantity × SaleItem.unitPrice`, rounded HALF_UP to 2dp - mirroring the same "toptan satış bedeli" pattern Phase 5E already established for its own basis calculation. `SaleItem` carries no separate per-item discount field (only `unitPrice`/`lineTotal`/`quantity`), and sale-level `SaleCharge` adjustments are **not** apportioned into producer proceeds. This is a deliberate, documented limitation, not an oversight: no verified apportionment rule exists for spreading a sale-level charge back across producer-attributed line items, and inventing one was out of scope. A sale-level charge affecting a consignment sale is therefore invisible to the settlement's gross-proceeds figure today.

## Commission Is a Frozen, Operator-Entered Input

Commission is never auto-derived from a `CommercialChargeDefinition` (its `CommercialTransactionType` enum has only `SALE`/`GOODS_RECEIPT`, no settlement-compatible value) and never from a Phase 5E `HksRusumAssessment` (legal liability, finality, and deductibility of a rüsum estimate are unverified - see `docs/domain/REGULATORY_ASSUMPTIONS.md` §8/9). The operator enters a rate or fixed amount per settlement; it is frozen into the calculation snapshot at every recalculation and becomes fully immutable at confirmation. This was the most conservative of the three options considered (existing commercial rule / producer agreement / frozen settlement input), chosen because the first two would require inventing an unverified linkage this phase has no authority to assert.

## Settlement Lifecycle

`DRAFT` — freely recalculable; `updateDraftAndRecalculate`/`recalculate`/`addDeduction`/`removeDeduction` delete-and-recreate lines and totals; nothing is posted to the ledger. `CONFIRMED` — the calculation snapshot becomes immutable (DB trigger `protect_producer_settlement_calculation`), the net payable is posted once to `financial_movements`. `NEEDS_REVIEW` — reachable only from `CONFIRMED`, when the underlying sale of one of its lines is later cancelled; idempotent, carries a reason and timestamp, implements no automatic compensating correction. `REVERSED` — deactivates every active line (freeing the underlying allocations for a future settlement) and posts a compensating `PRODUCER_SETTLEMENT_REVERSAL`; reachable from `CONFIRMED` or `NEEDS_REVIEW`, never from `DRAFT`. Repeated `confirm()`/`reverse()` calls on an already-terminal status are idempotent short-circuits, not errors.

## No Double Settlement

At most one **active** `producer_settlement_lines` row can ever exist for a given `sale_item_lot_allocation_id`, enforced by the PostgreSQL partial unique index `uk_producer_settlement_lines_allocation_active ... WHERE active` - a database guarantee independent of read-time race timing, not merely an application-level check. The eligibility query's `NOT EXISTS` clause is an optimization that keeps ordinary usage from attempting an ineligible claim; the unique index is what actually prevents two settlements from ever holding the same physical sale portion active at once, including under concurrent recalculation (see the dedicated concurrency test below).

## Financial Posting

`ProducerSettlementService.confirm` posts exactly one `PRODUCER_SETTLEMENT` movement via the existing `FinancialLedgerService.recordMovement`, and `reverse` posts exactly one compensating `PRODUCER_SETTLEMENT_REVERSAL` via `reverseMovement` - no parallel accounting engine. Exactly-once posting is additionally guaranteed at the database level by the pre-existing `uk_financial_movements_source UNIQUE(reference_type, reference_id, movement_type)` constraint (widened in V50 to cover the two new movement types), which the service layer's own idempotent short-circuit merely avoids hitting in the ordinary case. A `ProducerConsignmentSettlement` never creates a `PRODUCER_PURCHASE` movement, and a `ConsignmentReceiptService.complete()` call never creates a `PRODUCER_SETTLEMENT` movement - the two are wired through entirely separate code paths.

## Sale Cancellation Interaction

`SaleService.cancel()`, for a `COMPLETED` sale only, calls `ProducerSettlementService.flagForCancelledAllocations(allocationIds, reason)` after reversing its own inventory/financial movements. This flags every `CONFIRMED` settlement whose lines reference one of the cancelled sale's allocations to `NEEDS_REVIEW`; a `DRAFT` settlement needs no action because its next recalculation naturally excludes a no-longer-`COMPLETED` sale (the eligibility query filters on `sale.status='COMPLETED'`). No automatic reversal, credit, or ledger correction is performed - this phase deliberately routes the ambiguity to manual review rather than guessing a correction.

## Concurrency and Idempotency Guarantees

Two concurrent `createDraft`/`recalculate` calls for the same producer/branch/cutoff-date (and therefore the same eligible allocation) can both read the allocation as eligible before either commits; the database partial unique index then allows only one INSERT to succeed, and the losing transaction's `DataIntegrityViolationException` is caught and converted to `ProducerSettlementConflictException`, rolling back that call's entire settlement row - no half-formed settlement with a missing line is ever left committed. `flagForCancelledAllocations` runs `Propagation.MANDATORY` inside `SaleService.cancel()`'s existing transaction; `ProducerSettlementService` never itself locks `Sale` or `Lot` rows, so the only cross-module lock relationship is the pre-existing one-directional order `SaleService.cancel()` locks `Sale` first, then (via this hook) locks the `Settlement` row - never the reverse, so no new deadlock is introduced.

## Database Migrations

V50 (`V50__phase_5f_producer_consignment_settlement.sql`) is strictly additive: it widens the three existing `financial_movements` CHECK constraints (`ck_financial_movements_type`/`_sign`/`_reversal_link`) to add `PRODUCER_SETTLEMENT`/`PRODUCER_SETTLEMENT_REVERSAL`, widens `ck_audit_events_entity_type` for `PRODUCER_CONSIGNMENT_SETTLEMENT`, registers the `ICM` business-number prefix, and creates the three new tables (`producer_consignment_settlements`, `producer_settlement_lines`, `producer_settlement_deductions`) with their CHECK constraints, the tenant-scope trigger (`enforce_producer_settlement_line_scope`, mirroring the V46/V47 pattern for a child table with no `organization_id` column of its own), and the three immutability triggers (calculation snapshot, line snapshot/no-delete, deduction no-delete). V1-V49 are untouched.

## Backend API

`ProducerSettlementController` (`/api/settlement`, class-level `@PreAuthorize("hasRole('ORG_ADMIN')")`, matching every other financially-confirming HAL ERP endpoint): list eligible consignment sale portions, create/get/update/recalculate a draft, add/remove a deduction, confirm, reverse, and list by branch or by producer. Every mutating method re-validates tenant ownership of the branch/producer/settlement before acting.

## Desktop Integration

A minimal, integrated slice was added rather than a disconnected module: `desktop/src/renderer/features/settlement/` (`api.ts`, `types.ts`, `SettlementPages.tsx`) provides `ProducerSettlementListPage` (a producer's icmal history, plus a new-draft form that previews eligible consignment sales before submission) and `ProducerSettlementDetailPage` (lines, deductions with add/remove while `DRAFT`, recalculate, confirm/reverse gated to `ORG_ADMIN`, and a `NEEDS_REVIEW` banner). Both are routed under the existing producer current-account workspace (`/app/current-accounts/producers/:producerId/settlements[...]`), and `AccountDetailPage` (the shared customer/producer ledger page) gained one new link ("İcmaller") for producers only - not a new top-level navigation item. This was not exercised in a running browser: the Electron app was not launched against a live backend/database in this environment, so only static review (matching this codebase's existing API-client/page/routing conventions) was performed, not an interactive functional check.

## Test Coverage

Domain unit tests (`ProducerConsignmentSettlementTests`, `ProducerSettlementLineTests`, `SettlementDeductionTests`) and a mocked application-service test (`ProducerSettlementServiceTests`) cover construction validation, lifecycle transitions, confirmation/reversal idempotency, and the cancellation-hook's CONFIRMED-only filtering. Three real, no-mock PostgreSQL suites exercise the database guarantees directly: `ProducerSettlementLifecyclePostgresTests` (end-to-end through real `ConsignmentReceiptService`/`SaleService`/`ProducerSettlementService` beans: no `PRODUCER_PURCHASE` from a consignment receipt, correct gross/commission/net computation, idempotent confirmation, reversal freeing the allocation, sale-cancellation flagging, and no-double-settlement across settlements), `ProducerSettlementConstraintPostgresTests` (the partial unique index, the tenant-scope trigger, all three immutability triggers, the settlement CHECK constraints, and the financial-movements sign/uniqueness constraints, all against real FK-satisfying fixture data), and `ProducerSettlementRecalculateConcurrencyPostgresTests` (a genuine two-transaction race for the same eligible allocation). None of these were run (Maven execution was out of scope for this session, per standing instruction); they are complete, reviewed source, not a design sketch.

## Deferred to Phase 6 / Requires Confirmation

Whether a sale-level `SaleCharge` should be apportioned into producer gross proceeds is an open accounting question, not answered here. Whether an existing `CommercialChargeDefinition` should ever become a valid commission source (would require extending `CommercialTransactionType`) is deferred. Whether a `NEEDS_REVIEW` settlement should ever support an automatic compensating correction (rather than only manual reversal) is deferred. No HKS-side verification of any regulatory consequence of a settlement was performed or claimed; this phase's `PRODUCER_SETTLEMENT` movement is a purely local accounting fact and never implies an HKS notification or rüsum has been paid.
