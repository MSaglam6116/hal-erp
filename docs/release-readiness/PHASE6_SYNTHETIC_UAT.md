# Phase 6A — Offline / Synthetic UAT

## Status

**OFFLINE_SYNTHETIC_UAT = PASS**

This result is limited to provider-independent, non-PostgreSQL behavior exercised with mocks, synthetic data, domain objects, and source contracts. It is not production certification. No Docker, Testcontainers, database, provider, credential, production data, transport enablement, or restore operation was used.

## Execution evidence

- Core business checkpoint: **155 tests, 0 failures, 0 errors, 0 skipped**.
- Local integration, audit, provenance, and import checkpoint: **310 tests, 0 failures, 0 errors, 0 skipped**.
- Focused desktop checkpoint: **51 tests, 51 passed, 0 failed, 0 skipped**.
- Desktop TypeScript: `npm run typecheck` **passed**.
- Total executed focused tests: **516 passed**, with no failures, errors, or skips.

The selected Java classes were inspected before execution. None is a Spring Boot database context, Testcontainers test, or `*PostgresTests` class. Provider ports are mocked/faked. PostgreSQL-backed variants remain deferred.

## Synthetic UAT matrix

| Area | Scenario | Evidence / test | Status | Deferred dependency | Production blocker |
|---|---|---|---|---|---|
| Organization/Auth | Effective access excludes inactive branch/company while preserving assignments | `UserAccessHardeningTests` | PASS_LOCAL | — | No |
| Organization/Auth | Organization/company/branch ownership and active-state rules | `OrganizationStructureServiceTests` | PASS_LOCAL | — | No |
| Organization/Auth | Organization and platform-password audits contain trusted, credential-free evidence | `SecurityAuditHardeningTests` | PASS_LOCAL | — | No |
| Organization/Auth | Session generation and organization route identity reject stale success/error/finally | Desktop identity checkpoint | PASS_LOCAL | — | No |
| Organization/Auth | Branch active-state versus operating-mode database lock order | `BranchLockOrderPostgresTests` prepared only | DEFERRED_RUNTIME | RR-06; Docker/PostgreSQL | Yes |
| Receiving | Draft receipt update validates tenant, product, unit, quantity, and state | `GoodsReceiptUpdateServiceTests` | PASS_LOCAL | — | No |
| Receiving | Invalid receipt cancellation/reversal states fail before writes | `GoodsReceiptReversalServiceTests` | PASS_LOCAL | — | No |
| Receiving | Consignment completion retains authoritative producer identity | `ConsignmentReceiptServiceTests` | PASS_LOCAL | — | No |
| Receiving | Receiving desktop identity, unit selection, and save-busy contracts | Desktop commercial checkpoint | PASS_LOCAL | — | No |
| Inventory | Lot availability and branch/tenant filters use canonical movement evidence | `InventoryQueryServiceTests`, `InventoryMovementQueryServiceTests` | PASS_LOCAL | — | No |
| Inventory | Adjustment allocation rejects insufficient or cross-tenant stock | `StockAdjustmentServiceTests` | PASS_LOCAL | — | No |
| Inventory | Adjustment and transfer reversals restore exact source evidence and remain idempotent | `StockAdjustmentReversalServiceTests`, `StockTransferReversalServiceTests` | PASS_LOCAL | — | No |
| Inventory | Transferred consignment ancestry is bounded, same-tenant/product, and producer-preserving | `LotTransferProvenanceTests` | PASS_LOCAL | — | No |
| Inventory | V57 forward constraint and legacy-null behavior on PostgreSQL | Phase 1 migration harness prepared | DEFERRED_RUNTIME | RR-01, RR-02 | Yes |
| Sale | Draft updates recalculate server-side and reject invalid master/unit/state input | `SaleUpdateServiceTests` | PASS_LOCAL | — | No |
| Sale | Completed/cancelled sales cannot be mutated as drafts | `SaleUpdateServiceTests` | PASS_LOCAL | — | No |
| Sale | Settlement confirmation rechecks locked-sale eligibility locally | `ProducerSettlementServiceTests` | PASS_LOCAL | — | No |
| Sale | E-document and HKS creation paths recheck current Sale eligibility before mocked boundaries | `SaleEInvoiceIssuanceServiceTests`, `HksNotificationSaleSourceEligibilityTests`, `HksDispatchTransactionsSaleGuardTests` | PASS_LOCAL | — | No |
| Sale | Cancellation versus settlement confirmation serialization | `ProducerSettlementRecalculateConcurrencyPostgresTests` prepared only | DEFERRED_RUNTIME | RR-03 | Yes |
| Financial/Current Account | Customer collection posting/cancellation uses exact movement and treasury identity | `FinancialTransactionAuditTests` | PASS_LOCAL | — | No |
| Financial/Current Account | Producer purchase/payment reversal is exact and non-duplicating | `ProducerPurchaseReversalTests`, `OpeningFinancialLedgerTests` | PASS_LOCAL | — | No |
| Financial/Current Account | Statement cancellability is authoritative and page/filter independent | `FinancialStatementServiceTests` | PASS_LOCAL | — | No |
| Financial/Current Account | Effective cash and branch attribution include reversals/settlements in generated query contracts | `OperationalReportServiceTests`, `AdvancedReportServiceTests` | PASS_LOCAL | — | No |
| Financial/Current Account | Native PostgreSQL report/result semantics against migrated schema | Final production/runtime smoke | DEFERRED_RUNTIME | RR-01, RR-20 | Yes |
| Treasury | Account activation/opening rules and audit behavior | `TreasuryAccountServiceTests` | PASS_LOCAL | — | No |
| Treasury | Business movements preserve exact signs, type compatibility, balance, and tenant/branch scope | `TreasuryLedgerBusinessPostingTests` | PASS_LOCAL | — | No |
| Treasury | Transfers create exact paired entries and reject invalid/insufficient source | `TreasuryTransferServiceTests` | PASS_LOCAL | — | No |
| Treasury | Statement classification plus selector loading/error/retry behavior | `TreasuryQueryServiceTests`, desktop recovery checkpoint | PASS_LOCAL | — | No |
| Settlement | Eligible consignment claims calculate and confirm once | `ProducerSettlementServiceTests` | PASS_LOCAL | — | No |
| Settlement | Cancelled/ineligible Sale claims cannot confirm | `ProducerSettlementServiceTests` | PASS_LOCAL | — | No |
| Settlement | Confirmed history enters NEEDS_REVIEW without silent rewrite | `ProducerConsignmentSettlementTests` | PASS_LOCAL | — | No |
| Settlement | Reversal/compensation is idempotent and retains frozen review evidence | `ProducerSettlementServiceTests`, `ProducerConsignmentSettlementTests` | PASS_LOCAL | — | No |
| Settlement | Commission, deduction, line ownership, and non-positive payable guards | `ProducerConsignmentSettlementTests`, `ProducerSettlementLineTests`, `SettlementDeductionTests` | PASS_LOCAL | — | No |
| Settlement | Cancellation/confirmation final database race outcome | `ProducerSettlementRecalculateConcurrencyPostgresTests` prepared only | DEFERRED_RUNTIME | RR-03 | Yes |
| Reporting | Inventory summaries use bounded canonical movement filters | `InventoryOperationSummaryServiceTests` | PASS_LOCAL | — | No |
| Reporting | Branch financial attribution follows authoritative ancestry | `AdvancedReportServiceTests` | PASS_LOCAL | — | No |
| Reporting | Effective collection/payment summaries net exact reversals | `OperationalReportServiceTests` | PASS_LOCAL | — | No |
| Reporting | Desktop statement exports page to authoritative completion and reject malformed paging | Desktop financial checkpoint | PASS_LOCAL | — | No |
| Reporting | PostgreSQL-native query/result parity and production-scale smoke | Runtime database and production smoke | DEFERRED_RUNTIME | RR-01, RR-20 | Yes |
| E-Document Local | Completed Sale and legal identity are validated before issuance | `SaleEInvoiceIssuanceServiceTests`, `EInvoiceDocumentIdentityValidatorTests` | PASS_LOCAL | — | No |
| E-Document Local | Sale-scoped reservation is acquired before mocked provider boundary and owner-only finalization | Reservation/writer tests | PASS_LOCAL | — | No |
| E-Document Local | Wrong namespace/wrapper/correlation and malformed evidence fail closed | Izibiz writer/parser/adapter tests | PASS_LOCAL | — | No |
| E-Document Local | Explicit rejection is not persisted as success; ambiguous evidence remains uncertain | `EInvoiceSubmissionServiceTests`, parser tests | PASS_LOCAL | — | No |
| E-Document Local | Cancellation claim is owner-bound; reason and terminal history are preserved | `EInvoiceArchiveCancellationWriterTests`, domain tests | PASS_LOCAL | — | No |
| E-Document Local | Mixed EFATURA/EARSIV desktop history is truthful and query actions are type-gated | Desktop e-document presentation checkpoint | PASS_LOCAL | — | No |
| E-Document Local | Concurrent issuance and archive-cancellation database claims | Phase 2 PostgreSQL harnesses prepared only | DEFERRED_RUNTIME | RR-04, RR-05 | Yes |
| E-Document Local | Izibiz operation/response/idempotency contract | Phase 5 matrix and sandbox plan | DEFERRED_PROVIDER | RR-12, RR-13, RR-17 | Yes |
| HKS Local | Sale dispatch candidates and final transaction recheck current eligibility | HKS dispatch/worker tests | PASS_LOCAL | — | No |
| HKS Local | Missing/ambiguous location/product mapping fails closed | HKS mapping and rüsum tests | PASS_LOCAL | — | No |
| HKS Local | Physical allocation binds actual product, variant, unit, and destination lot | `HksKunyeAllocationServiceTests`, notification eligibility tests | PASS_LOCAL | — | No |
| HKS Local | Terminal inbound evidence cannot be silently redefined | `HksIncomingObservationWriterTests`, inbound workflow/domain tests | PASS_LOCAL | — | No |
| HKS Local | Assessment input fingerprint/provenance is frozen; legacy unknown is not guessed | HKS provenance/domain tests | PASS_LOCAL | — | No |
| HKS Local | Transport/write/scheduler gates stay default-off and payload/credential handling stays bounded | HKS contract/write-boundary/security tests | PASS_LOCAL | — | No |
| HKS Local | V58 FK/coherence/immutable trigger on PostgreSQL | Phase 1 migration harness prepared | DEFERRED_RUNTIME | RR-01, RR-02, RR-09 | Yes |
| HKS Local | HKS endpoint, status, duplicate, retry, and reference behavior | Phase 5 provider matrix | DEFERRED_PROVIDER | RR-14, RR-16, RR-17 | Yes |
| HKS Local | Official mappings, rates, effective dates, units, rounding, deadlines, and retention | Phase 5 regulatory matrix | DEFERRED_REGULATORY | RR-15 | Yes |
| Onboarding/Import | Synthetic CSV parsing and row validation are bounded | `PilotCsvParserTests`, `ImportRowValidatorTests` | PASS_LOCAL | — | No |
| Onboarding/Import | Coordinator preserves same batch and committed-row progress after failure | `ImportCoordinatorTests` | PASS_LOCAL | — | No |
| Onboarding/Import | FAILED/interrupted batches resume; COMPLETED is idempotent | `ImportLifecycleServiceTests`, `ImportBatchLifecycleTests` | PASS_LOCAL | — | No |
| Onboarding/Import | Desktop reopens and confirms the existing resumable batch UUID | Desktop onboarding checkpoint | PASS_LOCAL | — | No |
| Onboarding/Import | REQUIRES_NEW chunk persistence/resume on real PostgreSQL | `ImportLifecyclePostgresTests` not run | DEFERRED_RUNTIME | RR-21 | Yes |
| Audit/Provenance | Mandatory audit rejects unsafe metadata keys and propagates failure | `AuditServiceTests` | PASS_LOCAL | — | No |
| Audit/Provenance | Financial and settlement mutations carry authoritative IDs/evidence | Financial and settlement service tests | PASS_LOCAL | — | No |
| Audit/Provenance | Organization/platform security audit contains no credential material | `SecurityAuditHardeningTests` | PASS_LOCAL | — | No |
| Audit/Provenance | Opening correction keeps original reason and appends bounded correction evidence | `OpeningCorrectionServiceTests` | PASS_LOCAL | — | No |
| Audit/Provenance | E-document writer audit persists bounded metadata, never raw payload | E-document writer/audit tests | PASS_LOCAL | — | No |
| Desktop Identity | Previous-session success/error/finally cannot affect a later session | `mega3SessionIntegrity.test.ts` | PASS_LOCAL | — | No |
| Desktop Identity | Receiving/inventory/Sale mutations require verified loaded route identity | `mega3CommercialIntegrity.test.ts` | PASS_LOCAL | — | No |
| Desktop Identity | Current-account/treasury/settlement/HKS/reminder contexts reject stale results/actions | `mega3OperationalIntegrity.test.ts` | PASS_LOCAL | — | No |
| Desktop Identity | Organization/company/branch route reuse cannot target retained data | `organizationRouteIdentity.test.ts` | PASS_LOCAL | — | No |
| Desktop Identity | Pagination, export, HKS result/attempt, and selector contexts stay owner-bound | Mega 4 desktop checkpoint | PASS_LOCAL | — | No |
| Desktop Identity | Role, identity, password, settlement, and e-document presentation contracts remain aligned | Mega 5 desktop checkpoint | PASS_LOCAL | — | No |
| Subscription/Reference | Six digits is a minimum width; counters above six digits are not truncated | Mega 4 V59 source contract | PASS_LOCAL | — | No |
| Subscription/Reference | Historical references are not rewritten by V59 source | Mega 4 V59 source contract | PASS_LOCAL | — | No |
| Subscription/Reference | Subscription pagination rejects stale status/page results | Desktop recovery checkpoint | PASS_LOCAL | — | No |
| Subscription/Reference | V59 formatter/sequence/trigger behavior on PostgreSQL | Phase 1 migration harness prepared | DEFERRED_RUNTIME | RR-01, RR-02 | Yes |

## Area totals

| Area | Scenarios | PASS_LOCAL | Deferred | NEW_DEFECT |
|---|---:|---:|---:|---:|
| Organization/Auth | 5 | 4 | 1 | 0 |
| Receiving | 4 | 4 | 0 | 0 |
| Inventory | 5 | 4 | 1 | 0 |
| Sale | 5 | 4 | 1 | 0 |
| Financial/Current Account | 5 | 4 | 1 | 0 |
| Treasury | 4 | 4 | 0 | 0 |
| Settlement | 6 | 5 | 1 | 0 |
| Reporting | 5 | 4 | 1 | 0 |
| E-Document Local | 8 | 6 | 2 | 0 |
| HKS Local | 9 | 6 | 3 | 0 |
| Onboarding/Import | 5 | 4 | 1 | 0 |
| Audit/Provenance | 5 | 5 | 0 | 0 |
| Desktop Identity | 6 | 6 | 0 | 0 |
| Subscription/Reference | 4 | 3 | 1 | 0 |
| **TOTAL** | **76** | **63** | **13** | **0** |

## Commands

Checkpoint A selected 28 named service/domain test classes covering organization, receiving, inventory, Sale, finance, treasury, settlement, and reporting. Checkpoint B selected 40 named test classes covering audit, opening correction, import, e-document, and HKS local contracts. Neither command selected a PostgreSQL/Testcontainers class.

The desktop command selected these 12 files only: organization route identity; three Mega 3 files; onboarding resume; three Mega 4 files; four Mega 5 files. It was followed by `npm run typecheck`.

No production code or test code was changed to obtain this result.
