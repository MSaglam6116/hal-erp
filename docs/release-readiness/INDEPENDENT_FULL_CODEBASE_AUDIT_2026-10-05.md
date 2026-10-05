# HAL ERP — INDEPENDENT FULL CODEBASE AUDIT

**FINAL PRODUCT VERDICT = FAIL**  
**CUSTOMER_TEST_READINESS = NO**

Six confirmed product defects remain: three HIGH, two MEDIUM and one LOW. Production source was not repaired or changed. The local operational ledger journey, migration chain, fresh compilation, renderer build and packaging passed; these results do not cancel the invoice and desktop defects.

This campaign independently inventoried the repository and executable tests before execution, traced critical current production flows, ran explicit named backend batches and created targeted reproductions. Historical PASS statements were not proof. Repository-wide inventory/pattern inspection is distinct from detailed critical-flow tracing: no claim is made that every line, race interleaving, deployment or external contract has been exhaustively proved correct.

```text
SOURCE_HEAD = d6b484fd4dddf1c4db09574f71fb6728dbb60918
BRANCH = develop
WORKTREE_INITIAL_STATE = CLEAN
WORKTREE_FINAL_STATE = SIX UNTRACKED AUDIT/TEST/EVIDENCE FILES; TRACKED SOURCE UNCHANGED
WORKTREE_CLEAN = NO (audit additions only)
HEAD_EQUALS_ORIGIN_DEVELOP = YES (local tracking ref; no fetch)
ARCHITECTURE_REVIEW = COMPLETED_WITH_INVOICE_BOUNDARY_FINDINGS
STATIC_CODE_REVIEW = REPOSITORY_WIDE_INVENTORY_AND_PATTERN_REVIEW; CRITICAL_FLOWS_TRACED; SIX_DEFECTS
DATABASE_MIGRATION_REVIEW = PASS_LOCAL_RUNTIME_WITH_POLICY_AND_LEGACY_CAVEATS
TEST_SAFETY_REVIEW = PASS_FOR_EXPLICIT_GUARDED_CAMPAIGN
DATABASE_RUNTIME_VERIFICATION = VERIFIED_DISPOSABLE_POSTGRESQL_17_11
BACKEND_TESTS_EXECUTED = 1186
BACKEND_TESTS_PASSED = 1171
BACKEND_TESTS_FAILED = 10
BACKEND_TESTS_ERRORS = 3
BACKEND_TESTS_SKIPPED = 2
POSTGRES_TEST_SCENARIOS = 260 reported across DB batches (repeats, 2 skips and 3 setup/fixture errors included)
DESKTOP_TESTS_EXECUTED = 362 (final meaningful runs; counting notes below)
DESKTOP_TESTS_PASSED = 358
DESKTOP_TESTS_FAILED = 4
TYPECHECK = PASS
BACKEND_BUILD = PASS (fresh offline compilation of 840 production Java files; tests explicitly skipped)
DESKTOP_BUILD = PASS
PACKAGING = PASS_LOCAL_BUILD_AND_ASAR_CHECKS; UNSIGNED; NO_INSTALLER_EXECUTION
AUTH_SECURITY = PASS_TESTED_SCOPE
TENANT_ORG_ISOLATION = PASS_TESTED_SCOPE; COMPANY_INVOICE_IDENTITY_FAILS_IA06
CUSTOMER_PRODUCER = PASS_TESTED_SCOPE
PRODUCT = FAIL_IA03; BACKEND_VAT_AND_MEDIA_TESTS_PASS
RECEIVING = PASS_TESTED_SCOPE; REVERSAL_POLICY_REVIEW
CONSIGNMENT = PASS_LOCAL; EXTERNAL_REGULATORY_CONTRACT_UNCERTIFIED
INVENTORY = PASS_TESTED_SCOPE
SALES = PASS_LEDGER_TESTED_SCOPE; VAT_POLICY_REVIEW
FINANCE = PASS_TESTED_SCOPE
TREASURY = PASS_TESTED_SCOPE
SETTLEMENT = PASS_LOCAL_TESTED_SCOPE; REGULATORY_POLICY_UNCERTIFIED
REPORTING = PASS_TESTED_SCOPE
ONBOARDING_IMPORT = PASS_TESTED_SCOPE
AUDIT = PASS_TESTED_SCOPE
EINVOICE = FAIL_IA01_IA02_IA06
HKS = PASS_LOCAL_GATES_AND_TESTS; EXTERNAL_CERTIFICATION_REQUIRED
DESKTOP_ROUTING = FAIL_IA05; OTHER_MOUNTED_IDENTITY_TESTS_PASS
ELECTRON_SECURITY = PASS_TESTED_SCOPE
FILE_MEDIA = PASS_TESTED_SCOPE
CONCURRENCY = PASS_TESTED_SCENARIOS; NOT_ALL_INTERLEAVINGS_PROVED
DATE_TIME = FAIL_IA04; ADJACENT_ZONE_BOUNDARIES_REMAIN_UNTESTED
FINANCIAL_ARITHMETIC = PASS_DECIMAL_TESTED_SCOPE; VAT_POLICY_REVIEW
DEPENDENCIES = BUILD_ADVISORY_EXCEPTION_MATCHES; HOST_NODE_UNSUPPORTED; BACKEND_SCA_INCOMPLETE
FURKAN_MERGE_INTEGRATION = FAIL_PRODUCT_INTEGRATION; STALE_RELEASE_TESTS_AND_RUNBOOKS
V60_MIGRATION = PASS_FRESH_UPGRADE_CONSTRAINT_RESTORE_TESTS; BACKFILL_POLICY_REVIEW
MOCK_EINVOICE = EXPLICIT_AND_LOCAL; FAIL_CACHE_PROVENANCE_AND_COMPANY_SENDER
INVOICE_PREVIEW = FAIL_MUTABLE_ISSUED_CONTENT_AND_TIMEZONE; ROUTE_TESTS_PASS
PRODUCT_DEFAULT_VAT = BACKEND_PASS; DESKTOP_CONFIGURATION_MISSING
BLOCKER_DEFECTS = 0
HIGH_DEFECTS = 3
MEDIUM_DEFECTS = 2
LOW_DEFECTS = 1
CONFIRMED_PRODUCT_DEFECTS_TOTAL = 6
BUSINESS_POLICY_ITEMS = 3
EXTERNAL_CERTIFICATION_ITEMS = 3 GROUPS
ENVIRONMENT_LIMITATIONS = HOST_NODE_VERSION; INCOMPLETE_BACKEND_ADVISORY_SCAN; NONEXECUTED_WINDOWS_RELEASE_DRILLS
PROVIDER_CALLS = 0 LIVE (local mocks/test doubles and loopback HTTP fixtures only)
EXTERNAL_DB_ACCESSES = 0
DEPENDENCY_CHANGES = 0
MIGRATIONS_CREATED_OR_MODIFIED = 0
COMMITS = 0
PUSHES = 0
CUSTOMER_TEST_READINESS = NO
FINAL_PRODUCT_VERDICT = FAIL
```

## 1. Confirmed defect table

| ID | Severity | Area | Title |
|---|---|---|---|
| IA-01 | HIGH | E-invoice routing | Synthetic taxpayer evidence survives provider changes |
| IA-02 | HIGH | Invoice history/preview | Issued invoice amounts change after product VAT edits |
| IA-03 | MEDIUM | Desktop product configuration | Product VAT is absent from the desktop contract and forms |
| IA-04 | LOW | Business timezone | Invoice preview displays server-local time |
| IA-05 | MEDIUM | Platform subscription review | Context changes during approval leave review permanently busy |
| IA-06 | HIGH | Multi-company invoice identity | First organization account overrides the sale company sender |

### IA-01: Synthetic taxpayer evidence survives provider changes

- ID: IA-01; SEVERITY: HIGH; AREA: E-invoice routing; REPRODUCIBLE: YES.
- CURRENT_BEHAVIOR: A fresh organization+VKN row populated by MockEInvoiceAdapter is returned for 24 hours after selecting the real adapter. The reproduction returns urn:mail:mock-2222222222@halerp.local through a real-provider test double without a fresh lookup.
- EXPECTED_BEHAVIOR: Real routing must use evidence belonging to the selected provider/environment, or refuse insufficient evidence.
- ROOT_CAUSE: The persisted taxpayer cache key/domain has no provider/environment provenance; the early cache return precedes provider authentication/lookup.
- TEST_EVIDENCE: IndependentInvoiceAuditTests.realProviderMustRefreshSyntheticMockTaxpayerEvidence fails. No real adapter network transport was invoked.
- AFFECTED_FILES: backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceTaxpayerService.java; einvoice/domain/EInvoiceTaxpayerCheck.java; einvoice/persistence/EInvoiceTaxpayerCheckRepository.java; einvoice/integration/mock/MockEInvoiceAdapter.java; V52 cache schema.
- CUSTOMER_IMPACT: Demo registry classification and recipient alias can contaminate subsequent real invoice routing. Transport gates still operate; this is not evidence of a gate bypass.
- RECOMMENDED_FIX: Persist provider/environment provenance, include it in cache lookup/uniqueness, and invalidate/quarantine incompatible rows. Keep mock accounts distinct from live accounts.

### IA-02: Issued invoice amounts change after product VAT edits

- ID: IA-02; SEVERITY: HIGH; AREA: Invoice history/preview; REPRODUCIBLE: YES.
- CURRENT_BEHAVIOR: A SUCCESS submission retains its invoice number and ETTN while a 100.00 line changes from 20.00 VAT/120.00 payable to 1.00 VAT/101.00 payable after a product edit.
- EXPECTED_BEHAVIOR: Issued document content and amounts must remain stable and correspond to the issued content. Explicit unissued drafts may use current defaults.
- ROOT_CAUSE: SaleInvoicePreviewService.buildLines reads current Product.defaultVatRate; it has no immutable tax/content snapshot. Seller/customer presentation also uses current master data.
- TEST_EVIDENCE: IndependentInvoiceAuditTests.issuedInvoiceFinancialContentMustSurviveProductVatChanges fails after the fixture explicitly transitions to SUCCESS through recordSendAttempt and recordStatus(1300).
- AFFECTED_FILES: backend/src/main/java/com/halerp/backend/einvoice/application/SaleInvoicePreviewService.java; backend/src/main/java/com/halerp/backend/sale/domain/SaleItem.java; e-invoice submission persistence; desktop/src/renderer/features/einvoice/SaleInvoicePreviewPage.tsx.
- CUSTOMER_IMPACT: Changed reprinted financial figures under an unchanged issued identity. The UI labels this an internal/non-fiscal printout; that label does not make historical amounts stable.
- RECOMMENDED_FIX: Snapshot tax, parties and issued/rendered content at a defined lifecycle boundary; render issued previews from the snapshot/archive. Agree net/gross sale policy separately.

### IA-03: Product VAT is absent from the desktop contract and forms

- ID: IA-03; SEVERITY: MEDIUM; AREA: Desktop product configuration; REPRODUCIBLE: YES.
- CURRENT_BEHAVIOR: defaultVatRate has no occurrences in desktop production source. Product response/create/update types, Form/emptyForm, payload and create/edit controls all omit it; backend creation defaults to 20.00.
- EXPECTED_BEHAVIOR: The primary client must let operators view/configure the backend VAT default used by previews.
- ROOT_CAUSE: Backend/domain/migration changes were merged without wiring the product screen/types/payload.
- TEST_EVIDENCE: Direct source search and tracing of actual ProductPages create/edit payload builders and definitions/types.ts. Reproducible source/form omission; no new mounted VAT-control test or manual visual run is claimed.
- AFFECTED_FILES: desktop/src/renderer/features/definitions/ProductPages.tsx; definitions/types.ts; definitions/api.ts; backend product/api/dto/CreateProductRequest.java, UpdateProductRequest.java, ProductResponse.java.
- CUSTOMER_IMPACT: Non-default rates require out-of-band API administration; normal operators cannot choose the intended product rate.
- RECOMMENDED_FIX: Add the field to types, detail display, create/edit state and requests with backend validation and a mounted non-default-rate persistence test.

### IA-04: Invoice preview displays server-local time

- ID: IA-04; SEVERITY: LOW; AREA: Business timezone; REPRODUCIBLE: YES.
- CURRENT_BEHAVIOR: Preview converts creation time with ZoneId.systemDefault(). On a UTC JVM the fixed instant 2026-10-04T22:30Z displays 22:30 instead of Istanbul 01:30.
- EXPECTED_BEHAVIOR: Use the established Istanbul business zone independently of deployment timezone.
- ROOT_CAUSE: The new preview bypasses the explicit business-zone convention.
- TEST_EVIDENCE: IndependentInvoiceAuditTests.invoiceTimeMustUseIstanbulOnAUtcServer fails; it restores the previous JVM timezone afterward.
- AFFECTED_FILES: backend/src/main/java/com/halerp/backend/einvoice/application/SaleInvoicePreviewService.java:106.
- CUSTOMER_IMPACT: Inconsistent issue time on UTC hosts. The reproduction proves time conversion, not a persisted sale-date change.
- RECOMMENDED_FIX: Use explicit business zone and agree sale-versus-issuance timestamp semantics. Test adjacent date boundaries separately.

### IA-05: Context changes during approval leave review permanently busy

- ID: IA-05; SEVERITY: MEDIUM; AREA: Platform subscription review; REPRODUCIBLE: YES.
- CURRENT_BEHAVIOR: Approve A, change filter/page to B, then resolve A: B displays but its approve/reject actions stay disabled until remount.
- EXPECTED_BEHAVIOR: New review context must own and recover its mutation state without allowing obsolete completion to mutate its order.
- ROOT_CAUSE: busy is component-wide; obsolete finally clears it only when request.isCurrent(), but a new load does not reset it.
- TEST_EVIDENCE: desktop/tests/independentAudit.test.cjs mounts the actual page in hidden sandboxed Electron, blocks all HTTP(S), uses synthetic APIs, verifies exactly one A write/current B, then fails on B approval disabled.
- AFFECTED_FILES: desktop/src/renderer/features/platform/PlatformSubscriptionOrdersPage.tsx:36; approval/rejection finally blocks at lines 72/88.
- CUSTOMER_IMPACT: Subscription activation/rejection stalls. No wrong-target mutation was observed in this reproduction.
- RECOMMENDED_FIX: Associate/reset busy state with the review context/request while retaining target ID snapshots and stale-completion guards.

### IA-06: First organization account overrides the sale company sender

- ID: IA-06; SEVERITY: HIGH; AREA: Multi-company invoice identity; REPRODUCIBLE: YES.
- CURRENT_BEHAVIOR: defaultAccountFor chooses the first enabled organization account before loading the company. ensureAccountFor also returns it without sender comparison. Requesting sender 2222222222 obtains account 1111111111, which mock XML uses as supplier.
- EXPECTED_BEHAVIOR: Select a matching enabled account for the issuing sale company or reject clearly.
- ROOT_CAUSE: Account selection is organization-wide and ordered by label; the identity validator compares XML against the chosen account, not that account against the sale company.
- TEST_EVIDENCE: IndependentInvoiceAuditTests.secondCompanyMustNotReuseFirstCompanySenderAccount fails; issuance/account selection and mock XML supplier were traced. No real wrong-supplier submission was attempted.
- AFFECTED_FILES: backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java:103; MockEInvoiceAccountSeeder.java; einvoice/persistence/EInvoiceAccountRepository.java; account/company association.
- CUSTOMER_IMPACT: Company B automatic mock issuance can identify Company A. Real B content may be rejected against account A, or A-identifying content can pass the account-level validator; these real consequences are inferences from code, not certified provider outcomes.
- RECOMMENDED_FIX: Bind/select accounts by company/sender identity, validate against the sale company, and segregate demo accounts from live provider selection.

## 2. Test execution and quality

Backend headline counts include every completed summarized batch, repeated preflight classes and superseded audit-fixture attempts. They are executions, not unique cases/coverage. Consolidated final results, replacing superseded audit attempts: **1,175 reported / 1,166 passed / 6 failed / 1 error / 2 skipped**. The 260 reported DB cases include repeated runs, two skips and three setup/fixture errors; 254 passed. Original eight DATABASE batches report 241 cases, 237 passed, one failure, one error and two skips.

Desktop final meaningful runs: **362 reported / 358 passed / 4 failed / 0 skipped**. Node includes parent/subtests; four standalone harnesses count as one command verification each, and grouped npm scripts repeat scenarios. Two earlier attempts at the new mounted test failed during sandbox/bootstrap or unstable test-auth setup and are not product evidence; its corrected stable-auth run supplies IA-05. A Maven launcher attempt stopped on native-stderr handling before a complete summary; the launcher was corrected and the explicit batch rerun. No unrestricted Maven test occurred.

The [sanitized evidence ledger](INDEPENDENT_FULL_CODEBASE_AUDIT_2026-10-05_EVIDENCE.json) preserves explicit classes/commands, per-class results for original batches, additional attempts, frontend commands, inventory, migration hashes and artifact metadata. Raw logs, database addresses/passwords, environment values and screenshots are not retained as audit evidence.

| ID | Exact classification | Verification-maintenance finding (not counted product defect) |
|---|---|---|
| TQ-01 | LOW | ControllerAuthorizationCoverageTests scans test-classpath GlobalExceptionHandlerTests.ThrowingController.conflict. Production controller annotations were separately inspected; restrict scanner discovery to production. |
| TQ-02 | MEDIUM | Restore/historical reconciliation tests, wave3Contracts, and installation/release/support runbooks still assert V59/59. Actual schema is V60. CI includes these tests and will fail. Historical reconciliation's scenario body never runs. Update version contracts together and rerun; original failures remain recorded. |
| TQ-03 | LOW | Two subscription source-text assertions expect superseded strings instead of the stronger context guard and snapshotted target. Replace brittle strings with mounted behavior. They do not prove wrong-target mutation; IA-05 is independently reproduced. |

Skips: P51DesktopSmokeTests is opt-in and halerp.p51.ui-smoke was not enabled; its harness writes shared historical screenshot/profile paths rather than a campaign-owned artifact root. ProfitabilityReportPostgresTests assumes a preexisting organization and skips on fresh isolated data. Separate ProfitabilityReportPostgresResultTests and committed new report assertions passed, but neither skipped test is labelled passed.

Many source tests inspect strings and service tests mock persistence. Passing them does not prove transaction/ledger behavior. The new race checks committed stock, balance, completed sales, ledger and audit counts; the journey checks manually computed committed values; migration/restore checks persisted fingerprints/defaults/constraints. Deliberately failing defect contracts remain visible. Root source contracts separately report 27 tests/26 pass/one stale-V59 failure; Phase5/Phase6 document consistency checks pass only as source contracts.

| Backend batch | Reported | Passed | Failed | Errors | Skipped |
|---|---:|---:|---:|---:|---:|
| UNIT-1 | 162 | 162 | 0 | 0 | 0 |
| UNIT-2 | 127 | 127 | 0 | 0 | 0 |
| UNIT-3 | 95 | 95 | 0 | 0 | 0 |
| UNIT-4 | 71 | 71 | 0 | 0 | 0 |
| UNIT-5 | 136 | 135 | 1 | 0 | 0 |
| SERVICE-1 | 189 | 189 | 0 | 0 | 0 |
| SERVICE-2 | 113 | 113 | 0 | 0 | 0 |
| SERVICE-3 | 6 | 6 | 0 | 0 | 0 |
| API-1 | 7 | 7 | 0 | 0 | 0 |
| DATABASE-1 | 35 | 35 | 0 | 0 | 0 |
| DATABASE-2 | 37 | 37 | 0 | 0 | 0 |
| DATABASE-3 | 51 | 51 | 0 | 0 | 0 |
| DATABASE-4 | 41 | 41 | 0 | 0 | 0 |
| DATABASE-5 | 20 | 19 | 0 | 0 | 1 |
| DATABASE-6 | 12 | 10 | 1 | 1 | 0 |
| DATABASE-7 | 27 | 26 | 0 | 0 | 1 |
| DATABASE-8 | 18 | 18 | 0 | 0 | 0 |
| SAFETY | 8 | 8 | 0 | 0 | 0 |
| ISOLATION-MIGRATIONS | 9 | 9 | 0 | 0 | 0 |
| INDEPENDENT-CONTRACTS-INITIAL | 8 | 3 | 4 | 1 | 0 |
| INDEPENDENT-JOURNEY-POLICY | 2 | 1 | 0 | 1 | 0 |
| INDEPENDENT-JOURNEY-FINAL | 3 | 3 | 0 | 0 | 0 |
| INDEPENDENT-V60-UPGRADE | 1 | 1 | 0 | 0 | 0 |
| INDEPENDENT-V60-UPGRADE-RESTORE | 2 | 2 | 0 | 0 | 0 |
| INDEPENDENT-INVOICE-FINAL | 6 | 2 | 4 | 0 | 0 |

Superseded audit attempt notes:

- INDEPENDENT-CONTRACTS-INITIAL: Initial journey incorrectly attempted collection refund before restoring spent cash; test setup corrected.
- INDEPENDENT-JOURNEY-POLICY: Receipt reversal intentionally rejects any downstream movement; test expectation corrected and policy recorded.
- INDEPENDENT-INVOICE-FINAL: Actual SUCCESS submission fixture; four reproducible product expectations fail.

| Desktop command group/file | Reported | Passed | Failed | Skipped |
|---|---:|---:|---:|---:|
| businessNumbering.test.mjs | 5 | 5 | 0 | 0 |
| calendarMath.test.ts | 6 | 6 | 0 | 0 |
| createMenu.test.ts | 4 | 4 | 0 | 0 |
| dashboardCharts.test.cjs | 1 | 1 | 0 | 0 |
| documentExport.test.ts | 5 | 5 | 0 | 0 |
| documentMath.test.ts | 3 | 3 | 0 | 0 |
| e2ePresentation.test.cjs | 7 | 7 | 0 | 0 |
| einvoiceEncoding.test.ts | 7 | 7 | 0 | 0 |
| hksIncoming.test.mjs | 3 | 3 | 0 | 0 |
| hksReadOnly.test.mjs | 2 | 2 | 0 | 0 |
| hksWrite.test.mjs | 4 | 4 | 0 | 0 |
| mailto.test.ts | 4 | 4 | 0 | 0 |
| mega3CommercialIntegrity.test.ts | 5 | 5 | 0 | 0 |
| mega3OperationalIntegrity.test.ts | 14 | 14 | 0 | 0 |
| mega3SessionIntegrity.test.ts | 3 | 3 | 0 | 0 |
| mega4AuditRecovery.test.ts | 4 | 4 | 0 | 0 |
| mega4FinancialIntegrity.test.ts | 6 | 6 | 0 | 0 |
| mega4RecoveryUx.test.ts | 17 | 17 | 0 | 0 |
| mega5AuthSecurity.test.ts | 4 | 4 | 0 | 0 |
| mega5CommercialContracts.test.ts | 5 | 5 | 0 | 0 |
| mega5EDocumentPresentation.test.ts | 2 | 2 | 0 | 0 |
| mega5InventorySettlement.test.ts | 3 | 3 | 0 | 0 |
| navigationSections.test.ts | 5 | 5 | 0 | 0 |
| officialCatalog.test.mjs | 6 | 6 | 0 | 0 |
| onboardingResume.test.ts | 2 | 2 | 0 | 0 |
| organizationRouteIdentity.test.ts | 4 | 4 | 0 | 0 |
| pdfExport.test.cjs | 1 | 1 | 0 | 0 |
| phase3Presentation.test.ts | 2 | 2 | 0 | 0 |
| platformUx.test.ts | 8 | 8 | 0 | 0 |
| preHksRemediation.test.cjs | 5 | 5 | 0 | 0 |
| profitabilityPdf.test.cjs | 3 | 3 | 0 | 0 |
| receiptWeights.test.cjs | 1 | 1 | 0 | 0 |
| rendererNavigation.test.ts | 19 | 19 | 0 | 0 |
| reportCatalog.test.ts | 4 | 4 | 0 | 0 |
| reportPermissionContext.test.ts | 7 | 7 | 0 | 0 |
| reportPresentation.test.ts | 6 | 6 | 0 | 0 |
| reportResponseOwnership.test.cjs | 40 | 40 | 0 | 0 |
| saleEInvoiceMerge.test.cjs | 13 | 13 | 0 | 0 |
| subscriptionPurchase.test.mjs | 9 | 7 | 2 | 0 |
| supportDiagnostics.test.cjs | 11 | 11 | 0 | 0 |
| tenantSubscription.test.mjs | 13 | 13 | 0 | 0 |
| unsavedChanges.test.cjs | 1 | 1 | 0 | 0 |
| userRouteIdentity.test.cjs | 9 | 9 | 0 | 0 |
| validation.test.ts | 8 | 8 | 0 | 0 |
| zipRouteIdentity.test.cjs | 59 | 59 | 0 | 0 |
| packagedNavigation.test.cjs + dependencySecurity.test.cjs | 11 | 10 | 1 | 0 |
| independentAudit.test.cjs | 1 | 0 | 1 | 0 |

## 3. Architecture and module verdicts

Java 21/Spring Boot 4.1.1/PostgreSQL/Flyway form a modular monolith: controller/DTO → service → domain/repository. UUIDs, BigDecimal and Hibernate validate remain. Tenant structure is Organization → Company → Branch. Posted inventory/current-account/treasury movements are ledgers; provider calls cross adapter ports outside critical transactions. No infrastructure or dependencies were added.

Cross-module paths traced: receiving→lots/inventory→producer account; sale→FIFO allocations→inventory/customer account; collection/payment→current account+treasury; consignment→producer lots→sale/settlement; import→masters/opening ledgers; sale→e-document reservation→registry/account/adapter→submission/audit. Company sender identity and mutable historical tax defaults fail at these boundaries.

Initial inventory: 840 production Java files, 217 test Java files containing 214 executable test classes, 218 desktop source files, 60 migrations. Three Java test classes and one mounted desktop test were then added. Evidence includes controller/service/repository/domain/security/configuration paths, scheduled/bootstrap entry points, desktop files/routes/API clients and cross-module import counts. HKS submission scheduler and tenant/platform/provisioning runners were inspected and explicitly disabled for this campaign.

| Module / concern | Verdict | Independently checked scope / limits |
|---|---|---|
| Authentication/users | PASS tested scope | BCrypt, dummy unknown-user check/generic failures, rate limiting, JWT signature/expiry/security-version/current roles, user branch grants, password lock and HTTP/service/security negatives. |
| Organization/branches | PASS tested scope | URL/method roles, organization-owned retrieval/mutations, branch access, cross-branch negatives, branch lock order; transfers require both branches. Company legal invoice identity fails separately. |
| Customers/producers | PASS tested scope | Owned create/update/active/risk/selection paths, availability messages, locked changes, ZIP PostgreSQL and mounted identity tests. No duplicate policy inferred from names alone. |
| Products/catalog/media | FAIL IA-03 | Backend VAT/default/update preservation/bounds and V60 pass; operational unit restrictions, catalog/media/active locking tested. Desktop VAT controls absent. |
| Receiving | PASS tested scope + policy review | Receipt line/completion ownership, inventory/payable/audit atomicity and duplicate/idempotent behavior; committed journey and unused-stock reversal. Any downstream movement blocks reversal even after sale cancellation. |
| Consignment | PASS local scope | Operating-mode/localized errors, ownership/provenance, line/layout behavior, producer lot inheritance and settlement link tested locally. No regulatory certification. |
| Inventory/lots/transfers | PASS tested scope | Ledger quantities/FIFO locks, both branch boundaries, insufficiency/allocations/reversal; competing committed sales leave exactly 3 units. Every mixed transfer/adjustment race not enumerated. |
| Sales | PASS operational ledger scope + policy review | BigDecimal pricing/quantities/rounded lines, completion locks, inventory/receivable atomicity, cancellation and idempotency. VAT payable policy unresolved; preview fails separately. |
| Finance/current account | PASS tested scope | Scoped party accounts, sign conventions/references, opening entries, collections/payments/reversals and independent report reconciliation. |
| Treasury | PASS tested scope | Account locks, paired transfers, balances/insufficiency, collection/payment reversals and mounted selectors. Refunding spent cash without reversing payment first correctly failed an initial audit fixture. |
| Settlements | PASS local tested scope | Recalculation/confirmation locks, duplicate constraints, reversal/review evidence and transferred producer ownership; concurrency tests. Fiscal policy remains uncertified. |
| Reporting | PASS tested scope | Registered report families traced through scope/filter/query/pagination paths; date negatives, result-based profitability tests, CSV escape/formula protection, ownership and multipage PDF. No capacity benchmark. |
| Onboarding/import | PASS tested scope | UTF-8/Turkish/quotes, headers/rows/encoding/enums and caps; transactional chunks, persisted recovery/resume/duplicates/owned matching/opening data. Product CSV has no VAT field. |
| Audit | PASS tested scope | Append-only trigger, actor/org/entity/action metadata; new journey observes six forward events and reversal event. Not every event is a full before/after snapshot by design. |
| Subscriptions/platform | FAIL IA-05 | Backend snapshots/locking/numbering/ownership tests pass; mounted review freeze confirmed. Opt-in P51 screen smoke skipped. |
| E-invoice/e-archive | FAIL IA-01/02/06 | Explicit provider selection/transport gates, token-owned reservations/uniqueness, uncertain-send retry/status/cancellation, XML identity/size/XXE tests pass locally. Demo envelope is not fiscal UBL. |
| HKS | PASS local gates/tests | Vault/encryption, adapter/SOAP boundaries, durable attempts/reconciliation and tenant/provenance constraints checked locally; transport/write/scheduler disabled. No live certification. |
| Desktop routing/forms | FAIL IA-05 | Inventory plus mounted A→B→A/late response/modal/target tests for master data/users/reports/invoice preview. Backend validation authoritative. IA-03 missing VAT form contract. |
| Electron/files/media | PASS tested scope | Main/preload/IPC/protocol/CSP/navigation and bounded export/support; hidden production window and ASAR equivalence checks. UUID media paths, authorization/MIME/size and transaction cleanup reviewed. |
| Date/time | FAIL IA-04 | Report/allocation Istanbul protections tested; preview bypasses them. Dashboard LocalDate.now() and settlement reversal systemDefault remain source-backed zone risks without new failing boundary tests. |
| Arithmetic/performance | PASS tested arithmetic + policy/measurement limits | BigDecimal/scale/HALF_UP and decimal UI helpers; reports/imports capped at 10,000 rows, report pages 100, party selectors 50. Eager renderer ~1.96 MB and legacy lists need measurement, not an invented defect. |


Legacy treasury: standalone NewTreasuryTransferPage.tsx is the active App route and contains selector/identity hardening. The older new-transfer export in TreasuryTransferPages.tsx is DEAD_CODE; that file's list/detail exports remain routed. It is not a route defect. Draft item/rule/settlement-line replacement, grant replacement and reservation/media release were distinguished from deleting posted business ledgers.

## 4. Database/migration verdict

All 60 SQL files were inventoried, ordered, hashed and inspected for schema/backfill/constraint/index/ownership/destructive-operation markers, with detailed review of critical transitions. Fresh disposable PostgreSQL 17.11 applied V1→V60 and validated checksums/schema. Existing upgrade verification exercised V53→V60 with legacy unknown preservation. New verification exercised populated V59→V60, old/new product 20.00 defaults, rates 0/1/10/100, negative/over-100/null rejection, repeated validate/migrate, and raw V60 dump/restore with product fingerprint/VAT/constraints preserved.

One file exists per integer V1…V60. First-parent merge comparison adds only V60: V1–V59 unchanged. Incoming-parent comparison shows its VAT migration renamed V54→V60 with unchanged content; existing V54–V59 hardening remains. No audit migration was created/edited.

V1–12 establish organization/parties/operations/finance/security/commercial foundations; V13–24 audit/reversals/adjustment/transfer/security/treasury/risk/reminders; V25–39 imports/catalog/media/platform snapshots/numbering/official catalog/orders/idempotent receipts; V40–51 consignment/HKS durable work/provenance/allocation/settlement; V52–59 e-document accounts/tenant checks/routing/reservations/cancellation/review/provenance/reference growth; V60 product VAT only.

Critical backfills: V26 materializes category/options/search before NOT NULL and old category drop; V28 preserves unknown historical commercial facts; V30 preflights duplicates, preserves references and assigns only missing numbers using organization counters. V57 NOT VALID deliberately preserves legacy unknown transferred producer ownership while enforcing future writes; V58 keeps unknown legacy evidence null and freezes paired new provenance. These rows are not declared reconciled. Constraint replacement/backfills require table locks; production-size lock timing was not measured. V60's constant default passes PG17 but cannot recover unstored historical fiscal rates.

**Verdict:** local migration integrity passes. Customer historical upgrades/reconciliation, production PowerShell backup/rollback and capacity timing are not certified. Original restore verification still fails at stale V59; new raw V60 restore proves PostgreSQL infrastructure, not production scripts.

## 5. Test safety and security verdict

Before DB execution, Surefire's forced test profile and unusable datasource/Flyway sentinels were checked. Test-only spring.factories registers TestDatabaseSafetyEnvironmentPostProcessor. It rejects missing test isolation/profile and replaces leaked datasource/Flyway properties at highest precedence with an owned non-reused Testcontainers PostgreSQL instance. Guard tests and isolated Spring startup passed. Direct JDBC/Flyway tests derive connections only from their owned containers. Docker was available; no default/external/Neon database substitute was used.

Explicit campaign properties disable environment-file imports, tenant/platform/provisioning bootstrap, HKS transport/write dispatch/scheduler and e-invoice transport, and supply a synthetic JWT key. The datasource guard does not itself pin every provider/bootstrap flag against environment override; these campaign flags matter. Missing bootstrap/profile or unavailable Docker must fail closed. Docker failure was reasoned/tested through guards, not physically induced by changing machine configuration.

Reviewed/tested: controller/method roles, account separation/current security version, owned retrieval/mutation, cross-org/branch negatives, bound SQL/JPQL, normalized UUID media/storage paths, authorized MIME/size handling, safe unexpected errors, XML external-entity/size limits, adapter/gate boundaries and CSV formula injection. No confirmed cross-organization bypass, SQL injection, arbitrary command execution, path escape or renderer privilege escalation was reproduced in checked scopes. This is not a universal absence-of-vulnerabilities assertion.

Production Electron enforces contextIsolation=true, nodeIntegration=false, sandbox=true, web security and disabled devtools. Protocol paths stay within renderer root; navigation/window.open/external URLs are restricted. CSP permits necessary blob/data product images while narrowing production connect-src to the validated API origin. Preload exports bounded application functions, not generic filesystem/commands. Hidden production tests verify the renderer has no Node require. Support output uses a whitelist; no support email was sent.

npm audit --json independently found one HIGH http-cache-semantics@4.2.0 advisory under electron-builder→app-builder-lib→@electron/get→got→cacheable-request. Installed graph matches the human-approved exception (review due 2026-11-03, expires 2027-01-02 or invalidation). The current [GitHub advisory](https://github.com/advisories/GHSA-ch52-4w7c-c8xp) describes shared-cache disclosure and lists no patched version. No upgrades were made. npm audit --omit=dev reports zero, but renderer libraries are declared as devDependencies and bundled: that command alone is not runtime clearance. The full graph's sole reported advisory is absent from ASAR; exact compiled-file/ASAR equivalence and no node_modules were verified. Embedded runtime floors pass. Offline Maven tree and shipped/test scopes were inspected, but a comprehensive current backend advisory scan was not available; backend vulnerabilities are not declared zero.

## 6. Concurrency/data-integrity verdict

Existing PostgreSQL tests cover branch lock order, active/media locking, import recovery, settlement recalculation, sale issuance reservation and archive cancellation claims. Tracing followed operational row locks/FIFO order, database uniqueness, create receipts and rollback/reversal. New committed race: two simultaneous 7-unit sales against 10 units result in exactly one completion/one insufficiency, 3 units left, 70 receivable, one SALE movement and one COMPLETE audit event.

New committed journey: receive 100 kg at 2.00 (200 producer payable), sell 25 kg at 5.00 (125 customer charge), collect 80, pay producer 50. Expected/observed stock=75, customer=45, producer=150, cash=30. Reports independently return sales=125, receipt payable=200, collections=80, payments=50 and balances=45/150; six forward audit events have the synthetic actor. Cancel sale, then payment, then collection: stock=100, customer=0, producer=200, cash=0, report sales count=0. An untouched 10 kg receipt reverses stock/payable/report amount to zero with REVERSE audit. A receipt with historical downstream consumption remains blocked even if stock is restored.

**Verdict:** these committed local scenarios pass; no operational negative-stock/lost-ledger defect reproduced. Not every transfer/sale/adjustment interleaving, provider crash or production deadlock rate was tested. Invoice history/sender still fail despite correct reservation locking.

## 7. Furkan merge verdict

Mock requires explicit selection; default/missing selection uses gated Izibiz. Selection does not enable real transport. Ordinary XML identity checks, reservation ownership/duplicate prevention, uncertainty/retry restrictions and local status/cancellation tests remain. Mock generates a labelled non-fiscal identity envelope, not signed/totals-complete fiscal UBL. Real content remains required without the mock seeder. Mounted merge tests cover preview stale histories/print targets, UTF-8 and navigation.

V60 renumbering preserves prior hardening; backend VAT defaults/mapping/update tests pass. However mock cache provenance, company sender selection, immutable issued previews, preview time and desktop VAT integration fail, and release tests/runbooks retain V59. **Merge integration is not release-clean.**

## 8. Policies, certification and untested boundaries

| ID | Exact classification | Item |
|---|---|---|
| BP-01 | BUSINESS_POLICY_REVIEW | Sale/current-account total excludes the VAT that preview adds; preview treats charges outside product VAT base. Agree net/gross pricing, taxable charges and authoritative payable before changing arithmetic. The 125.00 operational journey is internally consistent. |
| BP-02 | BUSINESS_POLICY_REVIEW | V60 gives every existing product 20.00. Actual applicable rates/exemptions and historical treatment need business approval; backfill cannot recreate tax snapshots that never existed. |
| BP-03 | BUSINESS_POLICY_REVIEW | Receipt reversal forbids all downstream history even after sale cancellation; refund of spent collections needs sufficient funds/reversal order. Current guards are coherent; desired recovery policy not invented. |
| EX-01 | EXTERNAL_CERTIFICATION_REQUIRED | HKS transport/provider/regulatory/rüsum evidence certification. |
| EX-02 | EXTERNAL_CERTIFICATION_REQUIRED | Real e-invoice/e-archive schema/signing/status/cancellation acceptance. Roadmap e-producer/e-dispatch capabilities are not assumed implemented/certified. |
| EX-03 | EXTERNAL_CERTIFICATION_REQUIRED | Authenticode and formal production/installer certification; local unsigned NSIS generation is not certification. |
| EN-01 | ENVIRONMENT_LIMITATION | Host Node 24.19.0 is below >=24.21.0 <25. Build/typecheck pass but version assertion fails. Packaged Node is 24.21.0. No machine update. |
| EN-02 | ENVIRONMENT_LIMITATION | No complete current backend SCA/advisory scan; dependency tree is not a vulnerability scan. |
| EN-03 | ENVIRONMENT_LIMITATION | Actual Windows production backup/restore rollback and destructive installer/uninstall cycles not executed within the campaign safety boundary. |
| IN-01 | INFORMATIONAL | Eager renderer size/legacy list endpoints require representative scale measurements; bounded import/CSV reviewed. No load-induced defect established. |

Historical reconciliation's 28 SQL sections did not execute because its V59 initializer fails; its read-only source contract alone passed. P51 opt-in screen smoke and shared artifact/profile lifecycle were not run. Production-sized upgrades/reports, every timezone boundary in dashboard/settlement/HKS and all race combinations remain unproved. No live SMTP/payment/HKS/Izibiz or external/customer DB call was substituted for these gaps.

## 9. Top 10 remaining risks by customer impact

1. Wrong legal company sender during sale issuance (IA-06).
2. Historical issued preview amounts drift after product edits (IA-02).
3. Synthetic registry/alias survives provider change (IA-01).
4. Product VAT cannot be configured through the desktop (IA-03).
5. Ledger versus preview VAT/payable policy unresolved (BP-01/02).
6. Subscription review freezes after in-flight context change (IA-05).
7. Stale V59 CI/runbooks block reliable release checks/historical reconciliation (TQ-02).
8. Preview timezone mismatch and untested adjacent boundary calls (IA-04).
9. Real fiscal/HKS acceptance uncertified; transports must stay gated (EX-01/02).
10. Packaging advisory exception and incomplete backend SCA require continued review; advisory-free release not established.

## 10. Final verdict, changes and commands

**FAIL. CUSTOMER_TEST_READINESS = NO for the full integrated product scope.** Restricted internal ledger exercises are supported by local evidence; that is not approval for full customer testing or production certification. Fix the invoice HIGH defects and desktop findings, agree VAT policy, repair stale contracts and rerun affected gates.

Audit architecture decisions: preserve modular monolith, adapter ports, Flyway and isolation guard; use test-only behavioral/committed-state verification. No production behavior, migration or dependencies changed. No external DB/live provider, commit or push.

Six files added: this report; INDEPENDENT_FULL_CODEBASE_AUDIT_2026-10-05_EVIDENCE.json; backend/src/test/java/com/halerp/backend/einvoice/application/IndependentInvoiceAuditTests.java (6 contracts, 4 known failures); backend/src/test/java/com/halerp/backend/releasereadiness/IndependentBusinessJourneyPostgresTests.java (3 passing); backend/src/test/java/com/halerp/backend/releasereadiness/IndependentV60MigrationPostgresTests.java (2 passing); desktop/tests/independentAudit.test.cjs (known mounted failure). No migration added. Campaign scratch launchers/logs, temporary build POM/directory and new compiled test/report artifacts are removed after evidence capture. Normal ignored desktop build/package outputs were refreshed as requested packaging evidence; preexisting unrelated outputs preserved. No audit screenshot or synthetic DB credential retained.

Baseline/final commands: git status --short; git branch --show-current; git rev-parse HEAD; git rev-parse origin/develop; git log -10 --oneline --decorate; git diff --check; merge-parent migration comparisons. rg/rg --files/scoped reads inspected source, test, configuration and docs without real secret/env files. Java/Maven/Node/Docker version checks established environment.

Every backend test used explicit -Dtest classes below. Common flags: mvn -o --batch-mode; -Dspring.config.import=; synthetic JWT key; tenant/platform/provisioning bootstrap=false; HKS transport/write dispatch/scheduling=false; e-invoice transport=false. Evidence sanitizes the synthetic key value and stores no DB credentials. Default sandbox cache/network/process failures were rerun through approval, never a fallback datasource.

Build/dependency/package: mvn -o --batch-mode dependency:tree; mvn -o --batch-mode -f independent-build-pom.xml -Dmaven.test.skip=true package (temporary POM copy changes output directory only, fresh 840-file compilation, removed afterward); npm.cmd run build; npm.cmd run package:win; npm.cmd audit --json; npm.cmd audit --omit=dev --json; npm.cmd ls http-cache-semantics electron electron-builder @electron/get got cacheable-request --all; node --test tests/packagedNavigation.test.cjs tests/dependencySecurity.test.cjs; node --test tests/independentAudit.test.cjs. Each desktop invocation is in the evidence ledger.

Root contracts: node --test scripts/tests/artifactProvenance.test.cjs scripts/tests/wave3Contracts.test.cjs scripts/tests/backupRestoreContract.test.cjs scripts/reconciliation/tests/historicalReconciliationSql.test.cjs (27/26/1); node scripts/tests/phase5CertificationMatrix.test.cjs; node scripts/tests/phase6ReleaseGate.test.cjs. The latter two prove source/document consistency only.

Packaging probes inspected archive entry names/byte equivalence, embedded versions via a Node-only executable probe, SHA-256 and Authenticode; no installer was run. Registry/advisory lookups are not provider/DB calls. Final git diff --check and git status --short close the campaign.

### Explicit backend class batches

- UNIT-1: `mvn -o --batch-mode "-Dtest=AuditControllerAuthorizationTests,LoginAttemptLimiterTests,PasswordChangeLockTests,SecurityAuditHardeningTests,BusinessReferenceRepositoryTests,ServerNumberedRequestJsonTests,CommercialRulesV2Tests,EInvoiceArchiveCancellationWriterTests,EInvoiceDocumentIdentityValidatorTests,EInvoiceDocumentSizeContractTests,EInvoiceSubmissionWriterAuditTests,EInvoiceSubmissionWriterReservationTests,EInvoiceSubmissionTests,MockEInvoiceAdapterTests,EInvoiceProviderSelectionTests,IzibizEInvoiceAdapterTests,IzibizSessionCacheTests,IzibizSoapEnvelopeWriterTests,IzibizSoapResponseParserTests,FinancialQueryServiceBulkBalanceTests,FinancialTransactionAuditTests,OpeningFinancialLedgerTests" [common safety flags above] test`.
- UNIT-2: `mvn -o --batch-mode "-Dtest=ProducerPurchaseReversalTests,HksApiRedactionTests,HksDispatchTransactionsSaleGuardTests,HksIncomingObservationWriterTests,HksIncompleteEvidenceTests,HksManualRetrySafetyTests,HksNotificationSaleSourceEligibilityTests,HksReferenceCacheWriterTests,HksRusumAssessmentServiceProvenanceTests,HksSubmissionWorkerTests,InboundShipmentConversionTests,InboundShipmentWorkflowTests,HksAccountDomainTests,HksKunyeAllocationDomainTests,HksKunyeDomainTests,HksLotAssociationDomainTests,HksProductAndWorkplaceMappingTests,HksRusumAssessmentTests,InboundShipmentDomainTests,HksPhase2BoundaryTests,HksPhase3ScopeTests,HksContractSnapshotTests" [common safety flags above] test`.
- UNIT-3: `mvn -o --batch-mode "-Dtest=HksCredentialSecurityTests,HksSubmissionPayloadSecurityTests,HksPhase4WriteBoundaryTests,HksReadOnlySoapClientTests,HksReadOnlyTransportTests,HksSoapEnvelopeGoldenTests,HksSoapGatewayCoverageTests,HksSoapGatewayTenantTests,HksSoapResponseParserTests,JdkHksHttpExchangeTests,InventoryAdjustmentControllerAuthorizationTests,InventoryMovementControllerAuthorizationTests,StockTransferControllerAuthorizationTests,LotAcquisitionTypeTests,LotTransferProvenanceTests,PartyCreateAuditTests,PartySelectionAuthorizationTests,ImportControllerAuthorizationTests,ImportCoordinatorTests,ImportRowValidatorTests,OpeningUnitCostTests,PilotCsvParserTests" [common safety flags above] test`.
- UNIT-4: `mvn -o --batch-mode "-Dtest=ImportBatchLifecycleTests,OpeningInventoryDomainTests,OperationalNoteServiceAcceptanceTests,OperationalNotificationServiceAuthorizationTests,OperationalReminderServiceAcceptanceTests,OperationalModelTests,OrganizationStructureControllerAuthorizationTests,BranchOperatingModeTests,OrganizationSubscriptionTests,P51BootstrapTests,P51CatalogDomainTests,P51UnifiedLoginTests,PlatformControllerAuthorizationTests,SubscriptionEnforcementFilterTests,ProductCatalogAuthorizationTests,ProductCatalogDomainTests,ProfitabilityReportAuthorizationTests,ProfitabilityReportControllerTests,ReportControllerAuthorizationTests,ReportControllerTests,ReportRowValuesTests,ReportValueLabelsTests" [common safety flags above] test`.
- UNIT-5: `mvn -o --batch-mode "-Dtest=SafeCsvWriterTests,ControllerAuthorizationCoverageTests,ProducerConsignmentSettlementTests,ProducerSettlementLineTests,SettlementDeductionTests,PageResponseSerializationTests,CorsPropertiesTests,JwtSecurityVersionTests,SecurityConfigSecretTests,InputRulesTests,PasswordPolicyTests,RequestValidationTests,PlatformProductRequestCompatibilityTests,SubscriptionPeriodPhase2Tests,TenantSubscriptionAuthorizationTests,SubscriptionReceiptStorageTests,TreasuryControllerAuthorizationTests,TreasuryLedgerBusinessPostingTests,UserAccessHardeningTests" [common safety flags above] test`.
- SERVICE-1: `mvn -o --batch-mode "-Dtest=AuditQueryServiceTests,AuditServiceTests,CommercialChargeCalculationServiceTests,ManualCommercialRuleServiceTests,ConsignmentReceiptServiceTests,CustomerRiskServiceTests,DashboardQueryServiceTests,EInvoiceAccountServiceTests,EInvoiceSaleIssuanceReservationServiceTests,EInvoiceSubmissionServiceTests,SaleEInvoiceIssuanceServiceTests,FinancialStatementServiceTests,HksAccountServiceTests,HksKunyeAllocationServiceTests,HksKunyeServiceTests,HksLotAssociationServiceTests,HksReadQueryServiceTests,HksReconciliationServiceTests,HksRusumCalculationServiceTests,HksWorkplaceMappingServiceTests,HksWorkplaceVerificationServiceTests,InventoryMovementQueryServiceTests" [common safety flags above] test`.
- SERVICE-2: `mvn -o --batch-mode "-Dtest=InventoryOperationSummaryServiceTests,InventoryQueryServiceTests,StockAdjustmentReversalServiceTests,StockAdjustmentServiceTests,StockTransferReversalServiceTests,MasterDataCorrectionServiceTests,PartySelectionSearchServiceTests,ImportLifecycleServiceTests,OpeningCorrectionServiceTests,PilotProvisioningServiceTests,OrganizationStructureServiceTests,PlatformProvisioningServiceTests,ProductMediaServiceTests,GoodsReceiptReversalServiceTests,GoodsReceiptUpdateServiceTests,AdvancedReportServiceTests,OperationalReportServiceTests,ProfitabilityReportServiceTests,SaleUpdateServiceTests,ProducerSettlementServiceTests,PlatformPaymentSettingsServiceTests,TreasuryAccountServiceTests" [common safety flags above] test`.
- SERVICE-3: `mvn -o --batch-mode "-Dtest=TreasuryQueryServiceTests,TreasuryTransferServiceTests" [common safety flags above] test`.
- API-1: `mvn -o --batch-mode "-Dtest=GlobalExceptionHandlerTests,InsufficientStockHttpTests,InvalidDateRangeHttpTests" [common safety flags above] test`.
- DATABASE-1: `mvn -o --batch-mode "-Dtest=BackendApplicationTests,BusinessNumberHttpPostgresTests,BusinessNumberPostgresTests,TreasuryAccountNumberingPostgresTests,ZipRiskBusinessDatePostgresTests,EInvoiceArchiveCancellationPostgresTests,EInvoiceDetachedEntryPointsPostgresTests" [common safety flags above] test`.
- DATABASE-2: `mvn -o --batch-mode "-Dtest=EInvoiceSaleIssuanceReservationPostgresTests,MockSaleEInvoiceIssuancePostgresTests,P41HardeningPostgresTests,PreHksRemediationPostgresTests,HksDispatchMarkStartedVsReverseConcurrencyPostgresTests,HksKunyeAllocationConfirmVsReleaseConcurrencyPostgresTests,HksKunyeAllocationConstraintPostgresTests" [common safety flags above] test`.
- DATABASE-3: `mvn -o --batch-mode "-Dtest=HksKunyeAllocationLotBindingConstraintPostgresTests,HksKunyeConstraintPostgresTests,HksLotAssociationConstraintPostgresTests,HksPhase4SchemaValidationTests,HksRusumAssessmentConstraintPostgresTests,HksSaleNotificationSourcePostgresTests,PartySelectionSearchPostgresTests" [common safety flags above] test`.
- DATABASE-4: `mvn -o --batch-mode "-Dtest=ZipMasterDataPostgresTests,ImportLifecyclePostgresTests,ImportRecoveryPostgresTests,OperationalControllerAuthorizationTests,OperationalNotificationPostgresTests,BranchLockOrderPostgresTests,P51CatalogPostgresTests" [common safety flags above] test`.
- DATABASE-5: `mvn -o --batch-mode "-Dtest=P51DesktopSmokeTests,P51MigrationPostgresTests,P5PlatformPostgresTests,P5SecurityHttpPostgresTests,OfficialCatalogHttpPostgresTests,OfficialCatalogMaterializationPostgresTests,OfficialCatalogMigrationPostgresTests" [common safety flags above] test`.
- DATABASE-6: `mvn -o --batch-mode "-Dtest=ProductCatalogPostgresTests,HistoricalReconciliationPostgresTests,PostgreSQLDisposableRestoreInfrastructureTests,Wave1SecurityImportHksPostgresTests,AdvancedReportPostgresResultTests,AdvancedReportPostgresTests,ProfitabilityReportPostgresResultTests" [common safety flags above] test`.
- DATABASE-7: `mvn -o --batch-mode "-Dtest=ProfitabilityReportPostgresTests,ReportBusinessDatePostgresTests,SaleLastPriceQueryTests,OperationalListSearchPostgresTests,BranchScopeSecurityPostgresTests,ProducerSettlementConstraintPostgresTests,ProducerSettlementLifecyclePostgresTests" [common safety flags above] test`.
- DATABASE-8: `mvn -o --batch-mode "-Dtest=ProducerSettlementRecalculateConcurrencyPostgresTests,TenantSubscriptionPhase2PostgresTests,SubscriptionOrderMigrationPostgresTests,SubscriptionOrderServicePostgresTests,TreasuryAccountRepositoryPostgresTests" [common safety flags above] test`.
- SAFETY: `mvn -o --batch-mode "-Dtest=TestDatabaseSafetyTests,ProductionConfigurationSafetyTests" [common safety flags above] test`.
- ISOLATION-MIGRATIONS: `mvn -o --batch-mode "-Dtest=TestDatabaseIsolationSpringBootTests,PostgreSQLMigrationRuntimeValidationTests" [common safety flags above] test`.
- INDEPENDENT-CONTRACTS-INITIAL: `mvn -o --batch-mode "-Dtest=IndependentInvoiceAuditTests,IndependentBusinessJourneyPostgresTests" [common safety flags above] test`.
- INDEPENDENT-JOURNEY-POLICY: `mvn -o --batch-mode "-Dtest=IndependentBusinessJourneyPostgresTests" [common safety flags above] test`.
- INDEPENDENT-JOURNEY-FINAL: `mvn -o --batch-mode "-Dtest=IndependentBusinessJourneyPostgresTests" [common safety flags above] test`.
- INDEPENDENT-V60-UPGRADE: `mvn -o --batch-mode "-Dtest=IndependentV60MigrationPostgresTests" [common safety flags above] test`.
- INDEPENDENT-V60-UPGRADE-RESTORE: `mvn -o --batch-mode "-Dtest=IndependentV60MigrationPostgresTests" [common safety flags above] test`.
- INDEPENDENT-INVOICE-FINAL: `mvn -o --batch-mode "-Dtest=IndependentInvoiceAuditTests" [common safety flags above] test`.

### Artifact evidence

```json
{
  "electron": "44.4.0",
  "node": "24.21.0",
  "undici": "7.29.1",
  "asarSha256": "e137560788d695b006fa5f2a271476554422ed5fff02249309e55a690a3b8347",
  "asarEntries": 11,
  "forbiddenEntries": [],
  "installerBytes": 111661528,
  "installerSha256": "7f72740b7d708ef86df70cbe380ccf011627c19b3cbbcd3720c9a52a938676cb",
  "authenticode": "NotSigned",
  "backendJarBytes": 62906038,
  "backendJarSha256": "304bd45724d7d416fd85629374c3ec78bade42c704482d35ac169b13f7f95132"
}
```

The fresh backend JAR contained production application/application-prod YAML and runtime libraries, with no test profile/isolation/audit-test classes or environment files. ASAR entries match compiled production application/package metadata; no source maps, node_modules, environment/key files or screenshots were present. Package metadata inspection is not a scanner for every possible secret-like literal; no real credentials were read or supplied.

### Migration inventory

| Version | File | Marker review |
|---|---|---|
| V1 | V1__initial_schema.sql | Schema/seed/index changes; runtime applied |
| V2 | V2__organization_structure.sql | Schema/seed/index changes; runtime applied |
| V3 | V3__producer_and_product.sql | Schema/seed/index changes; runtime applied |
| V4 | V4__goods_receipt_and_inventory.sql | Schema/seed/index changes; runtime applied |
| V5 | V5__lot_number_sequence.sql | Schema/seed/index changes; runtime applied |
| V6 | V6__customer.sql | Schema/seed/index changes; runtime applied |
| V7 | V7__sales.sql | Schema/seed/index changes; runtime applied |
| V8 | V8__financial_ledger.sql | Schema/seed/index changes; runtime applied |
| V9 | V9__collections_and_payments.sql | Schema/seed/index changes; runtime applied |
| V10 | V10__commercial_calculation_foundation.sql | Schema/seed/index changes; runtime applied |
| V11 | V11__users_and_authorization.sql | Schema/seed/index changes; runtime applied |
| V12 | V12__dynamic_commercial_rules.sql | Schema/seed/index changes; runtime applied |
| V13 | V13__audit_events.sql | CREATE TRIGGER |
| V14 | V14__goods_receipt_reversal.sql | Schema/seed/index changes; runtime applied |
| V15 | V15__stock_adjustments_and_lot_origins.sql | SET NOT NULL |
| V16 | V16__stock_adjustment_reversal.sql | SET NOT NULL |
| V17 | V17__stock_transfers.sql | Schema/seed/index changes; runtime applied |
| V18 | V18__user_security_version.sql | Schema/seed/index changes; runtime applied |
| V19 | V19__draft_manual_commercial_rule_selections.sql | Schema/seed/index changes; runtime applied |
| V20 | V20__treasury_foundation.sql | CREATE TRIGGER |
| V21 | V21__collection_payment_treasury_integration.sql | Schema/seed/index changes; runtime applied |
| V22 | V22__treasury_transfers.sql | Schema/seed/index changes; runtime applied |
| V23 | V23__customer_risk_management.sql | Schema/seed/index changes; runtime applied |
| V24 | V24__operational_notes_and_reminders.sql | Schema/seed/index changes; runtime applied |
| V25 | V25__pilot_onboarding_and_import.sql | CREATE UNIQUE INDEX |
| V26 | V26__product_catalog_v2.sql | SET NOT NULL, DROP COLUMN |
| V27 | V27__platform_administration_and_subscriptions.sql | Schema/seed/index changes; runtime applied |
| V28 | V28__platform_product_catalog_and_subscription_history.sql | CREATE TRIGGER, SET NOT NULL |
| V29 | V29__protect_catalog_first_sale_and_commercial_snapshots.sql | CREATE TRIGGER |
| V30 | V30__organization_business_numbering.sql | TRUNCATE, SET NOT NULL, CREATE TRIGGER |
| V31 | V31__legacy_receiving_lot_counter.sql | Schema/seed/index changes; runtime applied |
| V32 | V32__official_product_catalog.sql | Schema/seed/index changes; runtime applied |
| V33 | V33__seed_official_teblig_catalog.sql | Schema/seed/index changes; runtime applied |
| V34 | V34__subscription_duration_units.sql | Schema/seed/index changes; runtime applied |
| V35 | V35__subscription_bank_transfer_orders.sql | CREATE UNIQUE INDEX, CREATE TRIGGER |
| V36 | V36__official_catalog_default_active.sql | Schema/seed/index changes; runtime applied |
| V37 | V37__complete_official_catalog_materialization.sql | Schema/seed/index changes; runtime applied |
| V38 | V38__harden_subscription_orders.sql | CREATE TRIGGER |
| V39 | V39__create_submission_receipts.sql | Schema/seed/index changes; runtime applied |
| V40 | V40__hks_phase_1_domain_foundation.sql | CREATE TRIGGER, CREATE UNIQUE INDEX |
| V41 | V41__hks_phase_2_read_only_core.sql | CREATE TRIGGER |
| V42 | V42__hks_phase_3_incoming_goods.sql | CREATE TRIGGER, CREATE UNIQUE INDEX |
| V43 | V43__hks_phase_4_durable_write_pipeline.sql | CREATE TRIGGER |
| V44 | V44__hks_phase_5a_kunye_domain_foundation.sql | Schema/seed/index changes; runtime applied |
| V45 | V45__hks_phase_5b_lot_association.sql | CREATE UNIQUE INDEX |
| V46 | V46__hks_phase_5c_kunye_allocation.sql | CREATE UNIQUE INDEX, CREATE TRIGGER |
| V47 | V47__hks_phase_5c_kunye_allocation_lot_binding.sql | CREATE TRIGGER |
| V48 | V48__hks_phase_5d_sale_notification_source.sql | CREATE TRIGGER, CREATE UNIQUE INDEX |
| V49 | V49__hks_phase_5e_rusum_assessment.sql | CREATE TRIGGER, CREATE UNIQUE INDEX |
| V50 | V50__phase_5f_producer_consignment_settlement.sql | CREATE TRIGGER, CREATE UNIQUE INDEX |
| V51 | V51__treasury_account_business_number.sql | CREATE TRIGGER |
| V52 | V52__einvoice_izibiz_phase_1.sql | CREATE UNIQUE INDEX, CREATE TRIGGER |
| V53 | V53__einvoice_sale_routing_phase_2.sql | CREATE TRIGGER |
| V54 | V54__einvoice_per_sale_issuance_reservation.sql | CREATE UNIQUE INDEX, CREATE TRIGGER |
| V55 | V55__einvoice_archive_cancellation_reservation.sql | CREATE UNIQUE INDEX |
| V56 | V56__producer_settlement_review_reversal.sql | Schema/seed/index changes; runtime applied |
| V57 | V57__transferred_consignment_producer_ownership.sql | NOT VALID |
| V58 | V58__hks_regulatory_input_provenance.sql | CREATE TRIGGER |
| V59 | V59__subscription_order_reference_growth.sql | Schema/seed/index changes; runtime applied |
| V60 | V60__product_default_vat_rate_and_einvoice_mock_prep.sql | Schema/seed/index changes; runtime applied |

Closure: git diff --check passed; git status --short contains exactly the six audit additions listed above. HEAD and local origin/develop remain d6b484fd4dddf1c4db09574f71fb6728dbb60918. No tracked production, dependency or migration file changed. Audit-owned scratch and temporary backend build outputs were removed.
