# HAL ERP — IA-01..IA-06 remediation continuation

Date: 2026-10-05. Branch: develop. SOURCE_HEAD: d6b484fd4dddf1c4db09574f71fb6728dbb60918.
Scope: the six confirmed audit defects, authorized V61 history migration, directly affected regressions and prior-failure triage. No repository-wide audit was restarted.

## Recovered work and final result

The worktree was already dirty, with production changes, V61, regression tests and the original audit evidence. Those files were inspected and preserved. The previous remediation report still described the earlier schema-authorization stop; that text did not represent the actual source state. This report supersedes that stop record following the user's explicit V61 authorization.

| Item | Reconstructed entry state | Final status |
|---|---|---|
| IA-01 | IMPLEMENTED_NOT_VERIFIED: provider-owned cache and account provenance guards existed | CLOSED |
| IA-02 | PARTIALLY_IMPLEMENTED: V61, snapshot fields, capture/promote path and draft financial reader existed; runtime verification incomplete | CLOSED |
| IA-03 | IMPLEMENTED_NOT_VERIFIED: VAT fields/types/form wiring existed | CLOSED |
| IA-04 | IMPLEMENTED_NOT_VERIFIED: explicit Istanbul conversion existed | CLOSED |
| IA-05 | IMPLEMENTED_NOT_VERIFIED: per-order mutation ownership existed | CLOSED |
| IA-06 | PARTIALLY_IMPLEMENTED: owned selection/seeding/dispatch checks existed; historical provider operations needed the same company boundary | CLOSED |

Current code and completed runtime tests support these closures. Latest per-class backend results: **221/221 passed**, across 31 explicitly selected classes; 76 are PostgreSQL test cases. Desktop product regressions: **39/39 passed**, including Node parent/subtest reports. The separate host-toolchain check still fails because installed Node 24.19.0 is below the unchanged >=24.21.0 contract. No additional product defect is confirmed.

All completed remediation attempts, including superseded fixture failures, are reported below: backend **581 executed, 562 passed, 1 failed, 18 errors, 0 skipped**; desktop **79 executed, 78 passed, 1 failed, 0 skipped**. These totals include reruns and are not unique coverage. The only remaining desktop failure is the host Node environment check. All backend failures/errors were corrected fixture/context issues; the final selected outcomes contain none.

## IA-01 — HIGH — provider-specific taxpayer evidence

- ROOT_CAUSE: the old persisted taxpayer key was organization/VKN only. It retained no provider/environment/account provenance, so MOCK evidence could satisfy later real-provider routing. Mock seeding also reused the first enabled organization account.
- IMPLEMENTATION: EInvoiceTaxpayerService no longer trusts, overwrites or deletes these provenance-free persisted rows. Its 24-hour, bounded 2048-entry process cache is owned by the selected provider instance and keyed by organization, account, credential version, provider class, environment, sender identity/alias and receiver VKN. Restart or provider selection change requires a fresh lookup. Account enablement/organization and DEMO-versus-real compatibility are checked before lookup. Connection testing and submission authentication enforce the same compatibility. DEMO accounts cannot be converted into real accounts by relabelling metadata.
- REGRESSION_TESTS: IndependentInvoiceAuditTests.realProviderMustRefreshSyntheticMockTaxpayerEvidence; InvoiceRemediationTests.mockRealMockSwitchPreservesOnlyCompatibleProviderEvidence; credential rotation/environment/account invalidation; incompatible connection rejected before vault/provider access; provider selection and gated Izibiz regressions.
- RUNTIME/DB EVIDENCE: pure/local provider doubles verify MOCK → real → MOCK separation and legitimate MOCK reuse. Existing selection tests verify explicit mock selection and fail-closed Izibiz. No transport flag or endpoint was changed. No existing real-provider data was deleted. Seeder concurrency and company isolation pass on disposable PostgreSQL.
- FINAL_STATUS: CLOSED.

Architectural decision: avoid an unauthorized provider-provenance migration. Old unprovable cache rows remain untouched, and only process-local, explicitly scoped evidence is reusable. This can require additional registry lookups after restart; unavailable transport continues to fail closed.

## IA-02 — HIGH — immutable issued invoice history

- ROOT_CAUSE: sale lines contain quantity/unit price/line total but no trustworthy issuance-time VAT. Old submissions contain identity/status, not document financial content. Reconstructing issued previews from current Product.defaultVatRate changed historical documents.
- IMPLEMENTATION: V61 adds only nullable preview_intent JSONB, issued_preview JSONB and preview_version SMALLINT to einvoice_submissions. The existing preview contract is captured once during the transaction that owns the reserved pending submission. On successful acceptance, lifecycle state and snapshot promotion are saved in the same transaction. Intent is retained during processing/uncertain outcomes; definitive failure clears it and never creates accepted history. Promotion moves the same owned intent into issued_preview. The version-1 contract stores the displayed line identity/description, units, quantity, unit/net values, VAT, totals, charges, parties, identity, dates/time, notes, currency, Turkish money words and mock provenance; it does not duplicate unrelated entities.
- DATABASE PROTECTION: identity/version checks require the snapshot to identify its submission/sale. A trigger prevents rewriting/deleting issued history, changing its organization/sale/document identity, modern SUCCESS without history, direct insertion of accepted history, or promoting a different/unowned intent. Cancellation retains accepted history. Existing sale lifecycle uniqueness, reservations, row locks, optimistic versions and retry policy remain.
- REAL DOCUMENTS: bounded ZIP extraction and the existing XXE-safe identity parser are reused. Financial values are read from the submitted, validated UBL rather than current product defaults. TRY totals, line tax, arithmetic and supported VAT representation are checked before dispatch. Unsupported/prepaid/extra-rounding adjustments that the present preview cannot faithfully represent fail closed. Canonical TaxCategory percentage and compatible TaxSubtotal percentage are supported; contradictory rates are rejected. Mutable HAL party/context fields used by the current preview are frozen at capture. This is not GİB certification or support for every possible UBL adjustment.
- PREVIEW/PDF: after a submission exists, the reader returns its persisted issued snapshot or owned pending intent before any product/line/charge reconstruction. Accepted historical mock provenance also survives provider changes; the desktop banner describes the document's provenance. Printing/PDF use the same rendered preview. No provider archive fetch is used to invent legacy financial history.
- LEGACY HANDLING: legacy columns remain null; no VAT/data backfill occurs. Legacy invoices without trustworthy snapshots return a localized 409 history-unavailable response. Current product VAT is never represented as historical issued VAT. This limitation is intentional and truthful; an independently authenticated historical archive would require a separate approved recovery effort.
- REGRESSION_TESTS: original VAT-edit audit reproduction; InvoiceRemediationPostgresTests accepted mixed-VAT history, ProductService VAT round-trip, uncertain outcome/reconciliation without second send, definitive failure, cancellation, missing/unowned snapshot and tamper/delete rejection, legacy unavailable; EInvoiceDetachedEntryPointsPostgresTests.realProviderDoublePersistsUblVatRatherThanProductDefaultsAcrossReload; real UBL consistency/identity/size tests; mounted renderer preview/print/PDF scenarios.
- RUNTIME/DB EVIDENCE: 100.00 net at 20% plus 0.50 net at 1% produces subtotal 100.50, VAT 20.01 and total 120.51 (including the 0.005 HALF_UP boundary). Product VAT/name, buyer name and company name are changed after acceptance; the entire returned record and persisted JSON remain identical across fresh transactions/persistence reads. A recreated reader selecting Izibiz returns the same historical mock snapshot. A separate real-provider double issues XML at 20% while the current product is 1%; accepted preview stays 120.00 after product VAT becomes 99%. Turkish money text, multi-line display, print-content equality and local PDF generation pass.
- RELOAD LIMIT: persistence was reread through new transactions/repository contexts and a recreated reader; an OS-level application-process restart with those exact issued rows was not performed. JSONB hydration and startup schema validation were independently exercised.
- FINAL_STATUS: CLOSED.

Versioning decision: the preview contract is stored with version 1. Future incompatible DTO changes must preserve version-1 decoding rather than reinterpret or rewrite this history.

## IA-03 — MEDIUM — configurable product VAT in desktop

- ROOT_CAUSE: backend/domain/V60 supported defaultVatRate, but desktop product response/request types, create/edit form state, payload and controls omitted it.
- IMPLEMENTATION: wire defaultVatRate into desktop contracts, create/edit/read/detail flows and save payload. New products default to 20.00. The Turkish label is “Varsayılan KDV Oranı (%)”; numeric input supports 0–100 with 0.01 increments, rejecting empty/negative/out-of-range values. Edit preserves the returned rate and existing route ownership. Backend validation/domain authority remains unchanged.
- REGRESSION_TESTS: mounted CREATE → READ → EDIT → SAVE → RELOAD with 1% then 10%; invalid empty/-1/100.01 and valid 0/100 boundaries; ProductService creation/default/read/update/reload through disposable PostgreSQL; downstream invoice consumption.
- RUNTIME/DB EVIDENCE: real ProductService creation at 4.50% is read back, consumed by a subsequent two-line invoice (VAT 4.51; payable 105.01), then updated/read back at 100%. The issued snapshot remains identical. Existing product catalog/domain and V60 default/bounds tests pass.
- FINAL_STATUS: CLOSED.

## IA-04 — LOW — Istanbul invoice display time

- ROOT_CAUSE: preview converted sale.createdAt using ZoneId.systemDefault().
- IMPLEMENTATION: explicit Europe/Istanbul conversion; stored Instant and persisted business sale date semantics are preserved. Captured values are then historical.
- REGRESSION_TESTS: original UTC-server audit reproduction and PostgreSQL boundary case.
- RUNTIME/DB EVIDENCE: fixed 2026-10-04T22:30:00Z displays 01:30 Istanbul under a UTC default JVM; the stored Instant is unchanged. The fixture's persisted business date remains 2026-10-05.
- FINAL_STATUS: CLOSED.

## IA-05 — MEDIUM — subscription review async ownership

- ROOT_CAUSE: component-wide busy state outlived an obsolete filter request whose guarded finally could no longer release it.
- IMPLEMENTATION: in-flight mutation ownership is keyed by immutable order ID and request symbol. A ref provides immediate double-click exclusion; state derives disabled status for the selected order. Finally releases only its own token. Existing filter/request generation, selected-context guard, target snapshot and stale result/error checks remain.
- REGRESSION_TESTS: original mounted independentAudit reproduction; deferred A → B approval, stale A completion while B mutates, double-clicks on A/B, A → B → A exclusion, stale rejection failure, deferred filter-load identity and B recovery.
- RUNTIME/DB EVIDENCE: sandboxed mounted Electron scenarios pass with real React/page code and local deferred API boundaries. No backend/provider connection. Stale A cannot overwrite B, clear B's busy owner or display its notice/error; B becomes actionable on its owned completion.
- FINAL_STATUS: CLOSED.

## IA-06 — HIGH — company-scoped sender identity

- ROOT_CAUSE: first-enabled-account selection and mock seeding were organization-scoped only; comparing XML to that selected account did not prove ownership by the sale company.
- IMPLEMENTATION: account selection joins authorized organization/company and sender VKN, enforces provider-compatible profile and enabled state, rejects ambiguous accounts and any duplicate company tax identity. Mock seeding is scoped to organization + sender + DEMO, rejects invalid/missing tax identity, preserves unrelated real accounts and serializes creation with an organization row lock. The pending writer rechecks the company/account under locks, revalidates XML identity and eligibility, then captures history with reservation ownership. Historical status/archive lookup and cancellation use a database ownership query before provider operations. Disabled historical accounts remain reconcilable where existing policy permits, but company ownership is mandatory.
- OWNERSHIP DESIGN: existing persisted sender VKN is joined to a uniquely identifying company tax number. No company-binding schema migration was introduced outside authorized V61. Shared/missing tax identity fails closed; arbitrary first-account selection is prohibited.
- REGRESSION_TESTS: audit's second-company reproduction; Company A with sender A and Company B with sender B, direct reserved A→B rejection, legitimate A→A/B→B, duplicate-company tax collision, cross-organization preview, concurrent seeding; sender metadata drift rejected for status/archive operations; foreign sender cannot reserve cancellation.
- RUNTIME/DB EVIDENCE: PostgreSQL asserts zero pending submissions and released reservation after wrong-account attempt, no send, correct persisted sender values for both legitimate companies, correct snapshot party identities, collision rejection and one account under concurrent seeding. Changing historical account sender to B cannot call the provider for A; A's frozen preview remains A.
- FINAL_STATUS: CLOSED.

## V61 migration evidence and test safety

Fresh V1→V61 applies exactly 61 migrations; repeated migrate applies zero. Populated V60→V61 applies exactly one migration. Legacy accepted submission identity/status/attempt/timestamp fingerprint and the existing product's 1.00 VAT are unchanged; all three new legacy columns remain null. Nullable schema/trigger presence, invalid snapshot writes, validate-on-migrate and repeat validation are checked. Spring startup validates Hibernate mappings against V61 with ddl-auto=validate. No new index is needed: snapshots stay on the existing submission row and use existing sale/submission history queries.

All 60 historical migration files were compared to HEAD (ignoring checkout line-ending representation) and are unchanged. Only V61__immutable_invoice_preview_history.sql is new. V60 tests explicitly target V60 so their historical upgrade/restore intent remains meaningful.

Before Spring/database execution, the test YAML, Surefire sentinel datasource/Flyway properties, test-only EnvironmentPostProcessor, registration and PostgreSQL lifecycle were inspected. Surefire pins the test profile. The guard requires the isolation marker, provisions its own disposable PostgreSQL 17 container and installs both datasource/Flyway settings with highest property-source precedence. Docker failure has no database fallback. Flyway clean remains disabled and Hibernate remains validate. Provider/bootstrap/provisioning flags are disabled explicitly; no test-safety configuration was changed. Raw migration/restore tests derive every connection from their newly owned container.

## Backend execution ledger

Every test command uses explicit -Dtest; never an unrestricted suite. Offline Maven uses the existing host cache. Reported counts below are completed test executions, including reruns.

| Batch | Executed | Passed | Failed | Errors | Skipped | Disposition |
|---|---:|---:|---:|---:|---:|---|
| Safety | 8 | 8 | 0 | 0 | 0 | PASS |
| Existing targeted units, first attempt | 122 | 111 | 1 | 10 | 0 | Missing organization bean in selection fixture; nested Mockito stubs in revised issuance fixtures. Corrected. |
| Units plus remediation contracts | 128 | 128 | 0 | 0 | 0 | PASS |
| Snapshot/migration DB first attempt | 15 | 8 | 0 | 7 | 0 | Company fixture tax numbers were in legal-name constructor position. Corrected, including affected existing mock fixture. |
| Snapshot/migration DB rerun | 15 | 15 | 0 | 0 | 0 | PASS |
| Adjacent DB regressions | 19 | 19 | 0 | 0 | 0 | PASS |
| Extended tests / audit triage | 67 | 66 | 0 | 1 | 0 | New ProductService test reused branch code MAIN; fixture corrected to unique code. |
| Ownership/cancellation/snapshot final | 58 | 58 | 0 | 0 | 0 | PASS |
| Final combined regression batch | 149 | 149 | 0 | 0 | 0 | PASS |
| TOTAL, including reruns | 581 | 562 | 1 | 18 | 0 | No remaining failing backend selected test |

Latest per-class XML aggregation is 221 tests, 221 passed, 0 failures/errors/skips. This is distinct selected coverage, not another Maven run.

Explicit selectors:
- Safety: TestDatabaseSafetyTests,ProductionConfigurationSafetyTests.
- Existing units: IndependentInvoiceAuditTests,EInvoiceSubmissionWriterReservationTests,EInvoiceSubmissionWriterAuditTests,EInvoiceSubmissionServiceTests,SaleEInvoiceIssuanceServiceTests,EInvoiceAccountServiceTests,EInvoiceArchiveCancellationWriterTests,EInvoiceDocumentIdentityValidatorTests,EInvoiceDocumentSizeContractTests,EInvoiceSubmissionTests,EInvoiceProviderSelectionTests,MockEInvoiceAdapterTests,IzibizEInvoiceAdapterTests,ProductCatalogDomainTests.
- Units plus remediation: preceding selector plus InvoiceRemediationTests.
- Snapshot/migration DB (both attempts): InvoiceRemediationPostgresTests,MockSaleEInvoiceIssuancePostgresTests,InvoiceV61MigrationPostgresTests,TestDatabaseIsolationSpringBootTests.
- Adjacent DB: EInvoiceDetachedEntryPointsPostgresTests,EInvoiceSaleIssuanceReservationPostgresTests,EInvoiceArchiveCancellationPostgresTests,ProductCatalogPostgresTests,IndependentBusinessJourneyPostgresTests,IndependentV60MigrationPostgresTests.
- Extended/audit triage: InvoiceRemediationPostgresTests,EInvoiceDetachedEntryPointsPostgresTests,InvoiceRemediationTests,ControllerAuthorizationCoverageTests,PostgreSQLDisposableRestoreInfrastructureTests,HistoricalReconciliationPostgresTests.
- Final ownership: InvoiceRemediationPostgresTests,EInvoiceDetachedEntryPointsPostgresTests,EInvoiceArchiveCancellationPostgresTests,EInvoiceArchiveCancellationWriterTests,EInvoiceSubmissionServiceTests,InvoiceRemediationTests.
- Final combined: IndependentInvoiceAuditTests,EInvoiceSubmissionWriterReservationTests,EInvoiceSubmissionWriterAuditTests,EInvoiceSubmissionServiceTests,SaleEInvoiceIssuanceServiceTests,EInvoiceAccountServiceTests,EInvoiceArchiveCancellationWriterTests,EInvoiceDocumentIdentityValidatorTests,EInvoiceDocumentSizeContractTests,EInvoiceSubmissionTests,EInvoiceProviderSelectionTests,MockEInvoiceAdapterTests,IzibizEInvoiceAdapterTests,ProductCatalogDomainTests,InvoiceRemediationTests,EInvoiceSaleIssuanceReservationServiceTests,InvoiceRemediationPostgresTests.

Common executed command pattern, with each concrete selector above substituted:
```powershell
mvn -o --batch-mode "-Dtest=EXPLICIT_SELECTOR" "-Dspring.config.import=" "-Dhalerp.security.jwt.secret=independent-audit-synthetic-key-00000000000000000000" "-Dhalerp.security.bootstrap.enabled=false" "-Dhalerp.security.platform-admin.enabled=false" "-Dhalerp.provisioning.enabled=false" "-Dhalerp.hks.transport.enabled=false" "-Dhalerp.hks.write.dispatch-enabled=false" "-Dhalerp.hks.write.scheduling-enabled=false" "-Dhalerp.einvoice.transport.enabled=false" test
```

The JWT text above is solely an explicit disposable-test placeholder, never a production secret. Pre-execution sandbox Maven cache failure and two fixture compilation errors executed zero tests; they are not hidden as skips or included as test executions.

## Desktop, source contracts and builds

| Command / attempt | Executed | Passed | Failed | Skipped |
|---|---:|---:|---:|---:|
| Targeted mounted/contract/encoding batch | 39 | 39 | 0 | 0 |
| Same batch after final document-provenance text | 39 | 39 | 0 | 0 |
| Effective host Node/Undici contract only | 1 | 0 | 1 | 0 |
| DESKTOP TOTAL including rerun | 79 | 78 | 1 | 0 |
| Separate repository wave3 contracts | 7 | 7 | 0 | 0 |

Executed desktop command (twice):
```powershell
node --test tests/independentAudit.test.cjs tests/iaRemediation.test.cjs tests/saleEInvoiceMerge.test.cjs tests/einvoiceEncoding.test.ts tests/subscriptionPurchase.test.mjs
node --test --test-name-pattern="effective build Node" tests/dependencySecurity.test.cjs
npm.cmd run build
```

Repository command: node --test scripts/tests/wave3Contracts.test.cjs. Builds also reran npm.cmd run build after the final preview banner change; it includes tsc --noEmit and production Electron/Vite main, preload and renderer compilation. TYPECHECK=PASS; DESKTOP_BUILD=PASS. Mounted tests deny HTTP(S), use synthetic local APIs, generate PDF only in memory and remove their temporary profiles/bundles. Print text equals the frozen rendered document; PDF header/size is checked, not full fiscal/visual certification.

BACKEND_BUILD=PASS for offline compile: mvn -o --batch-mode "-Dmaven.test.skip=true" compile.
Executable packaging was attempted with mvn -o --batch-mode "-Dmaven.test.skip=true" package, twice, with tests confirmed skipped. Both reached repackage and failed to rename target/backend-0.1.0.jar to .jar.original on Windows. An isolated executable packaging check then passed using a temporary POM differing only by finalName=backend-ia-remediation-package-check: mvn -o --batch-mode -f .ia-remediation-package-check.xml "-Dmaven.test.skip=true" package. The resulting executable archive contains all 61 migrations and the snapshot reader, with no test-safety/audit-test or credential files. The temporary POM and its two campaign-only JAR files were removed after inspection. EXECUTABLE_BACKEND_PACKAGE=PASS (isolated artifact name); the normal output-name rename remains a local environment issue. No process was killed and no ACL/firewall/machine settings were changed. An earlier unquoted skip-property attempt was rejected by PowerShell/Maven argument parsing before build/test execution; the quoted command above is authoritative.
No installer rebuild or destructive installer action was requested/performed. Existing ignored build directories are not Git changes.

## Prior independent-audit failure/error triage

The supplied audit's 10 backend failures/3 errors and four meaningful desktop failures are accounted for. Supplemental/superseded attempts are separately identified.

| Prior failing/error evidence | Required classification | Current evidence / disposition |
|---|---|---|
| Initial/final invoice VAT-edit failures | FIXED_BY_IA_REMEDIATION | Original assertion preserved; new issued fixture carries required V61 snapshot. DB mutation/reload and renderer print tests pass. |
| Initial/final invoice mock-evidence failures | FIXED_BY_IA_REMEDIATION | Original provider lookup assertion passes; switch/cache scope tests pass. |
| Initial/final invoice timezone failures | FIXED_BY_IA_REMEDIATION | Original UTC boundary assertion and DB persisted-Instant test pass. |
| Initial/final invoice second-company sender failures | FIXED_BY_IA_REMEDIATION | Original sender assertion and DB A/B/rejection/collision tests pass. These eight invoice failure executions are repetitions of four defects. |
| ControllerAuthorizationCoverageTests failure | STALE_TEST_EXPECTATION | Scan now restricts compiled origin to production BackendApplication output. More-than-100 endpoint and every @PreAuthorize assertion retained; 1/1 passes. |
| PostgreSQLDisposableRestoreInfrastructureTests failure | STALE_TEST_EXPECTATION | Current version/count/manifest expectations are V61; dump hash, relational fingerprints, sequence/constraint and target safety checks retained; 1/1 passes. |
| HistoricalReconciliationPostgresTests setup error | STALE_TEST_EXPECTATION | Latest setup is V61; historical target V56 remains. All 37 cases now execute and pass, including 28 read-only SQL sections and seeded nonmutation checks. |
| Initial business journey refund-before-payment reversal error | STALE_TEST_EXPECTATION | Existing corrected audited journey retained; reversal sequence respects available cash. Current 3/3 journey suite passes. |
| Subsequent journey downstream-receipt reversal error | STALE_TEST_EXPECTATION | Existing audited policy assertion retained: consumed history blocks receipt reversal even after sale return. Unused receipt reversal separately reconciles. |
| Two subscriptionPurchase literal-source failures | STALE_TEST_EXPECTATION | Assertions now require stronger selected-context + immediate owner exclusion and snapshotted target ID/reason; mounted behavior verifies them. 9/9 passes. |
| independentAudit mounted busy-state failure | FIXED_BY_IA_REMEDIATION | Original deferred A completion/B enabled assertion passes; rapid filter/approval/rejection cases extend it. |
| dependencySecurity effective-host-runtime failure | ENVIRONMENT_LIMITATION | Independently rerun: Node 24.19.0 fails unchanged >=24.21.0 engine requirement. No dependency or supported-floor change. |
| Supplemental wave3Contracts latest-V59 failure | STALE_TEST_EXPECTATION | Latest assertion and the three current production runbooks updated only to V61; 7/7 passes. Historical audit reports remain historical. |
| Superseded desktop sandbox/bootstrap launch attempt | ENVIRONMENT_LIMITATION | Described by prior evidence; current sandboxed mounted tests launch and pass. |
| Superseded desktop unstable auth-stub timeout | STALE_TEST_EXPECTATION | Stable existing fixture retained and executes successfully. |

No assertion was deleted to produce green. No REAL_ADDITIONAL_DEFECT was confirmed. IA-07_CANDIDATE=NONE. The two original unrelated skipped classes (P51DesktopSmokeTests and ProfitabilityReportPostgresTests) were not broadly rerun or counted as new passes/skips.

## Integrity, changed files and limitations

Final review confirms: exactly V61 new; V1–V60 unchanged; dependency manifests/lockfiles unchanged; provider transport configuration/endpoints unchanged; test datasource safety unchanged; no debug switches or real secrets introduced; no generated binaries/logs/screenshots/scratch files in the Git change set. Staging is empty; HEAD is unchanged. No reset/clean/stash/restore was used. No commit or push.

The three production runbooks and wave3 test changed only for the current migration contract; this addresses the explicit prior-audit stale expectation. Existing constructor/signature/context fixtures were adapted to meaningful sender identity and immutable-history requirements.

Full current worktree inventory (36 tracked modifications and 13 untracked text files; includes preserved initial audit artifacts):
- backend/src/main/java/com/halerp/backend/einvoice/api/dto/SaleInvoicePreviewResponse.java
- backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceAccountService.java
- backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceConnectionTestService.java
- backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceDocumentIdentityValidator.java
- backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java
- backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java
- backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceTaxpayerService.java
- backend/src/main/java/com/halerp/backend/einvoice/application/MockEInvoiceAccountSeeder.java
- backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java
- backend/src/main/java/com/halerp/backend/einvoice/application/SaleInvoicePreviewService.java
- backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceAccount.java
- backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceSubmission.java
- backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceAccountRepository.java
- backend/src/test/java/com/halerp/backend/einvoice/application/EInvoiceArchiveCancellationPostgresTests.java
- backend/src/test/java/com/halerp/backend/einvoice/application/EInvoiceArchiveCancellationWriterTests.java
- backend/src/test/java/com/halerp/backend/einvoice/application/EInvoiceDetachedEntryPointsPostgresTests.java
- backend/src/test/java/com/halerp/backend/einvoice/application/EInvoiceSaleIssuanceReservationPostgresTests.java
- backend/src/test/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionServiceTests.java
- backend/src/test/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriterAuditTests.java
- backend/src/test/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriterReservationTests.java
- backend/src/test/java/com/halerp/backend/einvoice/application/EInvoiceTestDocumentFactory.java
- backend/src/test/java/com/halerp/backend/einvoice/application/MockSaleEInvoiceIssuancePostgresTests.java
- backend/src/test/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceServiceTests.java
- backend/src/test/java/com/halerp/backend/einvoice/integration/soap/EInvoiceProviderSelectionTests.java
- backend/src/test/java/com/halerp/backend/releasereadiness/HistoricalReconciliationPostgresTests.java
- backend/src/test/java/com/halerp/backend/releasereadiness/PostgreSQLDisposableRestoreInfrastructureTests.java
- backend/src/test/java/com/halerp/backend/security/ControllerAuthorizationCoverageTests.java
- desktop/src/renderer/features/definitions/ProductPages.tsx
- desktop/src/renderer/features/definitions/types.ts
- desktop/src/renderer/features/einvoice/SaleInvoicePreviewPage.tsx
- desktop/src/renderer/features/platform/PlatformSubscriptionOrdersPage.tsx
- desktop/tests/subscriptionPurchase.test.mjs
- docs/production/INSTALLATION.md
- docs/production/RELEASE.md
- docs/production/SUPPORT.md
- scripts/tests/wave3Contracts.test.cjs
- backend/src/main/java/com/halerp/backend/einvoice/application/EInvoicePreviewDocumentReader.java
- backend/src/main/resources/db/migration/V61__immutable_invoice_preview_history.sql
- backend/src/test/java/com/halerp/backend/einvoice/application/IndependentInvoiceAuditTests.java
- backend/src/test/java/com/halerp/backend/einvoice/application/InvoiceRemediationPostgresTests.java
- backend/src/test/java/com/halerp/backend/einvoice/application/InvoiceRemediationTests.java
- backend/src/test/java/com/halerp/backend/releasereadiness/IndependentBusinessJourneyPostgresTests.java
- backend/src/test/java/com/halerp/backend/releasereadiness/IndependentV60MigrationPostgresTests.java
- backend/src/test/java/com/halerp/backend/releasereadiness/InvoiceV61MigrationPostgresTests.java
- desktop/tests/iaRemediation.test.cjs
- desktop/tests/independentAudit.test.cjs
- docs/release-readiness/INDEPENDENT_FULL_CODEBASE_AUDIT_2026-10-05.md
- docs/release-readiness/INDEPENDENT_FULL_CODEBASE_AUDIT_2026-10-05_EVIDENCE.json
- docs/remediation/INDEPENDENT_AUDIT_IA_01_06_REMEDIATION.md

The six original audit artifacts were preserved:
- backend/src/test/java/com/halerp/backend/einvoice/application/IndependentInvoiceAuditTests.java
- backend/src/test/java/com/halerp/backend/releasereadiness/IndependentBusinessJourneyPostgresTests.java
- backend/src/test/java/com/halerp/backend/releasereadiness/IndependentV60MigrationPostgresTests.java
- desktop/tests/independentAudit.test.cjs
- docs/release-readiness/INDEPENDENT_FULL_CODEBASE_AUDIT_2026-10-05.md
- docs/release-readiness/INDEPENDENT_FULL_CODEBASE_AUDIT_2026-10-05_EVIDENCE.json
Its invoice test fixture was adapted to V61's modern accepted-history contract without weakening the VAT assertion; V60 runtime tests explicitly pin V60. The business-journey and mounted audit assertions remain.

Limits: no live Izibiz/HKS/SMTP/payment provider calls, no external database, no external/fiscal certification, no OS-level application-process restart of issued test rows, and no rebuilt installer delivery claimed. Real UBL support is deliberately limited to the financial contract representable by the existing preview; unsupported adjustments are rejected before send. Historical invoices with unavailable snapshots remain unavailable rather than fabricated. Host Node floor and default output-name JAR rename are environment limitations; isolated executable packaging passed.

## Final values

```text
PARTIAL_WORK_RECOVERED = YES
IA_01 = CLOSED
IA_02 = CLOSED
IA_03 = CLOSED
IA_04 = CLOSED
IA_05 = CLOSED
IA_06 = CLOSED
V61_MIGRATION = VERIFIED
V1_TO_V60_UNCHANGED = YES
FRESH_V1_TO_V61 = PASS
POPULATED_V60_TO_V61 = PASS
LEGACY_INVOICE_HANDLING = EXPLICIT_HISTORY_UNAVAILABLE; NO_BACKFILL
ISSUED_INVOICE_IMMUTABILITY = PASS
BACKEND_TARGETED_EXECUTIONS = 581 (including reruns)
BACKEND_PASS = 562
BACKEND_FAIL = 1 (superseded fixture)
BACKEND_ERROR = 18 (superseded fixtures)
BACKEND_SKIP = 0
LATEST_BACKEND_RESULTS = 221/221 PASS
POSTGRES_SCENARIOS = 76 distinct latest passing PostgreSQL test cases
DESKTOP_TARGETED_EXECUTIONS = 79 (including rerun and host gate)
DESKTOP_PASS = 78
DESKTOP_FAIL = 1 (host Node environment only)
LATEST_DESKTOP_PRODUCT_REGRESSIONS = 39/39 PASS
TYPECHECK = PASS
BACKEND_BUILD = PASS (compile and isolated executable package)
EXECUTABLE_BACKEND_PACKAGE = PASS (temporary output name; default-name Windows rename limitation)
DESKTOP_BUILD = PASS
PRIOR_AUDIT_FAILURES_TRIAGED = YES
ADDITIONAL_CONFIRMED_DEFECTS = 0
IA_07_CANDIDATE = NONE
MIGRATIONS_ADDED = 1 (V61 only)
DEPENDENCY_CHANGES = 0
PROVIDER_CALLS = 0 live; local mock/double calls only
EXTERNAL_DB_ACCESSES = 0
CONFIRMED_REMAINING_PRODUCT_DEFECTS = 0 within IA-01..IA-06 scope
FINAL_PRODUCT_VERDICT = PASS_WITH_FINDINGS
CUSTOMER_TEST_READINESS = YES
WORKTREE_FINAL_STATE = DIRTY; reviewed uncommitted changes preserved; no staged changes
```

Customer test readiness means controlled synthetic/local/mock acceptance testing of this reviewed source. It does not certify production release, fiscal provider operation or delivery of newly packaged executables; the supported build Node environment and default output-name Windows rename still need to be resolved.

Final git diff --check: PASS. Final git status --short and git diff --stat reviewed; current source/migration/test/report changes only. No commit/push.
