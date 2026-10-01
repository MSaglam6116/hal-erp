# Phase 6A — Offline / Synthetic UAT

## Status

**OFFLINE_SYNTHETIC_UAT = PASS**

This original checkpoint is limited to provider-independent, non-PostgreSQL behavior exercised with mocks, synthetic data, domain objects, and source contracts. It is not production certification. No Docker, Testcontainers, database, provider, credential, production data, transport enablement, or restore operation was used for that checkpoint. Its 76-row matrix and counts below are historical; current packaged HTTP runtime evidence is recorded separately at the end of this document.

**BACKEND_FINAL_SYNTHETIC_UAT = PASS** (2026-10-01; 36 executed scenarios: 35 PASS_RUNTIME, one EXPECTED_PROVIDER_BOUNDARY, zero failures).

**FINAL_SYNTHETIC_UAT = PARTIAL_PASS**; **RR-20 = DEFERRED_RUNTIME**. The existing gate requires final production-like smoke after all mandatory gates; those prerequisites remain open. This local synthetic campaign does not replace that condition.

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

## Packaged HTTP end-to-end UAT — 2026-10-01

### Acceptance contract and scope

The authoritative RR-20 CSV row is **Production smoke/UAT**; required evidence is **Final production-like smoke after all mandatory gates**; its initial status was **DEFERRED_RUNTIME**, with only the historical offline UAT as evidence. The current RR-20 row and historical UAT matrix do not explicitly require interactive packaged desktop operation. Backend HTTP UAT supplies real business/database evidence, but cannot satisfy the gate's prerequisite ordering while RR-10/RR-11, RR-19, live-data, provider, regulatory, and business decisions remain open.

The wider `docs/production/RELEASE.md` runbook separately requires clean pilot-like Windows install/uninstall, desktop Diagnostics, representative read/write, and support export. No clean pilot account or interactive UI automation capability was available to this campaign; these checks are **ENVIRONMENT_LIMITATION / NOT_RUN**, not a newly invented RR-20 criterion. The existing NSIS installer was inspected normally and remains unsigned; no persistent host installation, signing bypass, security-policy change, or GUI launch was performed. Existing deployment and backup/restore gates are unchanged.

### Runtime isolation and artifact

Built from clean `develop` HEAD `227559a` using `backend\mvnw.cmd clean package -DskipTests`: application and test sources compiled, with no test suite executed. Java **21.0.12**, Maven **3.9.16**; executable `backend/target/backend-0.1.0.jar`, **62865229 bytes**, SHA-256 `3d213eeeec7622787cabebd174a7aef7d4993dba614a793c23817baf3fb1e352`.

Primary runtime was direct `java -jar`, active **prod**, using a constructed environment and a new temporary working directory without developer `.env` imports. Datasource and Flyway resolved only to fresh container `halerp-final-uat-edb600f4838d4b6a8fc22ebfd31ea84d`, ID `5bf62883320ac2d41b7b29cd4dd0c21b123f9b4a0272f05286bc02b35cabee2f`, image `postgres:17-alpine`, PostgreSQL **17.11**. Database `halerp_final_uat_edb600f4838d4b6a8fc22ebfd31ea84d` used loopback host 127.0.0.1 port **59244**, tmpfs data, no host bind or existing volume. HTTP bound only to 127.0.0.1 port **59246**. Credentials/JWT were generated synthetic values and never recorded; media, receipts, and logs were temporary. JVM timezone was Europe/Istanbul; CORS allowed `halerp://app`.

E-document transport, HKS transport, HKS dispatch, and HKS scheduling stayed explicitly off through existing switches. No provider credentials, tax IDs, email/phone identities, live company/customer data, external datasource, or provider account were supplied. Business writes used current HTTP APIs; independent container-local `psql` connections used `default_transaction_read_only=on` for canonical observations. No encompassing test transaction or direct business fixture inserts were used.

### Executed scenario matrix

These are numbered application-runtime scenarios, not JUnit/Surefire tests. The final evidence run executed **36**, comprising **35 PASS_RUNTIME**, **1 EXPECTED_PROVIDER_BOUNDARY**, **0 failed**, and **0 errors**. The expected boundary verified a safe HTTP 400; it does not credit successful fiscal issuance. Three unexecuted capabilities remain separately listed below.

| ID | Scenario | Result | Runtime evidence |
|---|---|---|---|
| UAT-01 | Packaged production startup | PASS_RUNTIME | prod context started; Hibernate validation/JPA initialized |
| UAT-02 | Clean database migration | PASS_RUNTIME | 59 successful Flyway migrations; final version 59 |
| UAT-03 | Health/liveness/readiness | PASS_RUNTIME | Actual actuator endpoints returned UP |
| UAT-04 | Audited two-tenant provisioning | PASS_RUNTIME | Current catalog/price/activation and organization APIs; two provision audits with platform actors; usable subscriptions; primary catalog materialized all 281 active official variants |
| UAT-05 | Tenant authentication/access | PASS_RUNTIME | Login and current-user API; correct tenant/admin/branch assignment |
| UAT-06 | Invalid/unauthenticated authentication | PASS_RUNTIME | Both rejected with 401 |
| UAT-07 | Organization/branch isolation | PASS_RUNTIME | Real second tenant; foreign organization and inventory requests rejected with 403 |
| UAT-08 | Synthetic master data | PASS_RUNTIME | Producer URE-000001, customer MUS-000001, custom KG product, branch cash account initially zero |
| UAT-09 | Supported branch mode | PASS_RUNTIME | Audited API configured MIXED / COMMISSION_AGENT |
| UAT-10 | Initial inventory | PASS_RUNTIME | Synthetic product had no stock |
| UAT-11 | Consignment draft | PASS_RUNTIME | EMK-000001 DRAFT; no inventory movement |
| UAT-12 | Consignment completion | PASS_RUNTIME | COMPLETED; 100 kg; matching organization/company/branch/producer |
| UAT-13 | Duplicate inbound completion | PASS_RUNTIME | 409; exactly one inbound movement retained |
| UAT-14 | Lot/acquisition lineage | PASS_RUNTIME | LOT-000001; one CONSIGNMENT lot; receipt/item links and canonical tenant/company/branch/producer/product IDs matched |
| UAT-15 | Sale creation/replay | PASS_RUNTIME | STS-000001 draft total TRY 100; same Idempotency-Key returned same UUID |
| UAT-16 | Sale completion | PASS_RUNTIME | 20 kg at TRY 5; total TRY 100; one allocation from received lot |
| UAT-17 | Inventory debit | PASS_RUNTIME | Exactly +100/-20 ledger movements; stock 80 kg |
| UAT-18 | Sale current-account effect | PASS_RUNTIME | One CUSTOMER_SALE +100 movement linked to Sale UUID; repeated reads unchanged |
| UAT-19 | Customer collection | PASS_RUNTIME | THS-000001 cash collection TRY 40; customer balance TRY 60 |
| UAT-20 | Collection replay | PASS_RUNTIME | Same UUID; one CUSTOMER_COLLECTION -40 movement |
| UAT-21 | Treasury identity/balance | PASS_RUNTIME | One +40 movement linked to collection UUID; cash statement balance TRY 40 |
| UAT-22 | Eligible settlement source | PASS_RUNTIME | One persisted consignment sale portion eligible |
| UAT-23 | Settlement draft/recalculation | PASS_RUNTIME | ICM-000001; stable gross 100 / 10% commission 10 / deductions 0 / net 90; Sale/allocation/receipt linkage retained |
| UAT-24 | Settlement confirmation | PASS_RUNTIME | CONFIRMED; one PRODUCER_SETTLEMENT +90 payable movement; no producer payment implied |
| UAT-25 | Repeated settlement confirmation | PASS_RUNTIME | Same settlement; one payable movement and one CONFIRM audit |
| UAT-26 | Native reports reconcile | PASS_RUNTIME | Operational/sales/product-sales/receivables/payables/collections and inventory operation-summary values matched canonical transactions |
| UAT-27 | Audit identity/metadata | PASS_RUNTIME | Six important operations each had one audit with correct tenant/branch/actor/entity/action/timestamp and exact reference/state/financial metadata; no credential/payload metadata keys |
| UAT-28 | E-document local routing guard | EXPECTED_PROVIDER_BOUNDARY | Actual Sale routing request returned 400 for missing enabled provider account; no reservations/submissions/accounts; no fabricated success |
| UAT-29 | HKS local boundary | PASS_RUNTIME | Runtime API returned dispatch=false/scheduling=false; local account/notification lists empty; no provider/regulatory acceptance claim |
| UAT-30 | Invalid quantity | PASS_RUNTIME | Zero-quantity sale creation rejected with 400 |
| UAT-31 | Insufficient stock rollback | PASS_RUNTIME | 81 kg requested with 80 available; 409 INSUFFICIENT_STOCK; draft remained and no financial effects leaked |
| UAT-32 | Repeat completed sale | PASS_RUNTIME | Re-completion rejected with 409; canonical effects stayed single |
| UAT-33 | Invalid settlement transition | PASS_RUNTIME | Recalculation of confirmed settlement rejected with 409 |
| UAT-34 | Final canonical reconciliation | PASS_RUNTIME | Independent PostgreSQL read verified exact stock/financial/cash/claim/count/linkage values |
| UAT-35 | Packaged restart | PASS_RUNTIME | Identical artifact/config and same disposable DB; schema 59; no migration necessary; login succeeded |
| UAT-36 | Business state after restart | PASS_RUNTIME | Inventory, Sale, balances, settlement, reports and audit retained; unchanged migration/business-audit digests and tenant counts; no duplicate side effects |

### Reconciliation and business semantics

| Measure | Calculation | Canonical/API/report result |
|---|---|---|
| Inventory | 100 kg inbound - 20 kg sold | **80 kg**; two movements and one lot/allocation |
| Sale | 20 kg × TRY 5; no commercial charges | **TRY 100** |
| Customer/current account | +100 sale - 40 cash collection | **TRY 60 receivable**; exactly two movements |
| Cash | Zero opening + 40 collection | **TRY 40**; exactly one treasury movement |
| Producer settlement | 100 attributable proceeds - 10 commission - 0 deductions | **TRY 90 payable**; one active settlement line and one payable movement |
| Source lineage | Consignment receipt/item → lot → Sale item/allocation → settlement line | Matching persisted IDs; no foreign-organization inventory movement |
| Reporting | Sale 100; net sold 20; collection 40; customer receivable 60; producer payable 90; stock 80 | All exact; verified again after restart |
| Audit | Receipt CREATE/COMPLETE; Sale CREATE/COMPLETE; collection CREATE; settlement CONFIRM | Each exactly one, with trusted actor and expected metadata |

The inbound flow is **consignment**, so the operational purchase-receipt count and purchase payable total are correctly zero. Producer liability arises at confirmed settlement for the sold portion, not on receipt. The collection pays down the customer's pooled current account; the current collection API has no direct Sale-payment foreign key, so only customer/branch/treasury/source linkage is claimed. Producer payable 90 does not mean the producer was paid. Inventory APIs expose movement-derived total/remaining quantities; no distinct reservation quantity was asserted.

A second, intentionally oversized Sale remains DRAFT after rejected completion. It contributes no stock or ledger effect and is excluded from completed-Sale report totals. The final tenant counts were two organizations/companies/branches/admins; one primary-tenant collection and settlement; one successful Sale financial effect, one settlement financial effect, and one treasury effect. One active allocation/settlement claim remained. Restart preserved migration digest `7431771421af803095dea6b718ea697c` and business-audit ID digest `f17339b3c8c08e0b36e32169895ff674`.

Synthetic evidence identities: organization `91dae19f-1f0d-4cfe-bb32-2cc3ce9e625d`, company `a17a54d0-f1ab-4d25-931f-2219ef647474`, branch `475acbd5-fc6a-4f33-ae97-25c83d68f603`, Sale `47cc1e11-8559-4fa1-a60b-a8895389659d`, receipt `53ebf1f0-db50-4d34-bec9-7582512e1c4e`, lot `e02866ec-2030-48b9-8742-9e7da262d88e`, collection `0febc048-9875-4da9-9728-82953cfd5078`, settlement `e1b660cf-0dde-4813-b562-d733fff5f205`.

### Deferred capabilities, network evidence, and cleanup

- E-document issuance/reservation requiring legal identity and enabled provider setup: **EXPECTED_PROVIDER_BOUNDARY / NOT_RUN**. No designated synthetic tax identity was invented and no provider credentials were supplied; Izibiz gates unchanged.
- HKS command/provider/regulatory acceptance requiring accounts/mappings/contracts: **EXPECTED_PROVIDER_BOUNDARY / NOT_RUN**. Local default-off behavior was verified; provider/regulatory statuses remain unverified.
- Clean pilot-like Windows installation/uninstallation and interactive desktop Diagnostics: **ENVIRONMENT_LIMITATION / NOT_RUN**. No interactive automation capability/clean pilot account was used; installer inspection creates no host installation state.

Outbound evidence is bounded: **CONFIGURATION_DISABLED**, **OBSERVED_NONE**, **FULL_NETWORK_PROOF_NOT_PERFORMED**. Six sampled owned-Java TCP connections were loopback only, including database port 59244 and HTTP client connections. This is not complete packet capture or firewall isolation. External DB calls, provider calls, and real customer data: **NONE**.

A temporary non-tracked Node helper drove HTTP requests and read-only PostgreSQL observations. Initial duplicated API prefixes and the accessible-branch field assumption were **TEST_HARNESS**, corrected from current source; the initial provisional product-defect label was rejected. Final scenarios added exact metadata/catalog/lot and inventory-report checks, then passed on a fresh disposable instance. No **NEW_UAT_DEFECT** was demonstrated. No production source, desktop business logic, provider contract, database guardrail, or V1–V59 migration changed. The helper, synthetic logs/files, application process, and all campaign containers were cleaned up; deployable artifacts were retained. No broad Maven tests, provider certification, backup/restore, commit, or push occurred.

**RR-20 remains DEFERRED_RUNTIME** with this successful backend evidence added. RR-10/RR-11 remain environment-blocked; RR-19 and all live-data/provider/regulatory/business gates retain their previous statuses. **PRODUCTION_RELEASE_GATE = NOT_READY**; **14 production blockers remain**, including two deferred runtime gates and two separately environment-blocked script gates.
