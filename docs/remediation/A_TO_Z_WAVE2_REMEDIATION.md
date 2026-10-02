# A-to-Z re-audit Wave 2 remediation

Date: 2026-10-02. Baseline: clean `develop`, HEAD `9db6a2534267e56b853b8075ea4ee40ee89a0a13`.
Scope: F03, F09, F06, F10 only. Wave 1 remains closed. This narrow checkpoint preserves the original finding IDs; it does not replace audit history or certify providers, regulation, deployment or release readiness. Changes are uncommitted.

| Finding | Severity | Independently confirmed root cause | Verified correction | Status |
|---|---|---|---|---|
| F03 | MEDIUM | E-document orchestration accessed detached lazy customer/account relationships after repository transactions, with OSIV disabled. | Scoped sale query fetches customer; submission lookup explicitly fetches account. Provider calls remain outside database transactions. | CLOSED |
| F09 | MEDIUM | Report responses and exports lacked ownership of the current organization/branch/report/filter/page request. | Existing RouteIdentityGuard binds results and delayed exports to context and request generation; obsolete completions are ignored. | CLOSED |
| F06 | LOW | Custom-scheme origin equality accepted unrelated opaque destinations with origin "null". | Shared URL-component predicate requires the packaged halerp protocol and app host, or the explicitly configured development renderer identity. | CLOSED |
| F10 | LOW | Unbounded byte-array spread into String.fromCharCode exceeded JavaScript argument limits. | Shared browser-safe UTF-8 encoder converts bounded 8,192-byte chunks. | CLOSED |

## F03: local materialization and transaction boundaries

`SaleEInvoiceIssuanceService.getSale` uses `SaleRepository.findForEInvoice`, whose organization-scoped query has an explicit customer entity graph. `EInvoiceSubmissionRepository.findByIdAndOrganizationId` has an explicit account entity graph. Required customer identity and account credentials/metadata are available after the repository persistence context ends. Other relations remain lazy; OSIV, global fetching and transaction isolation are unchanged. No orchestration transaction was added around provider calls.

The three original entry points are individually verified: issuance `decide`, submission `refreshStatus`, and submission `fetchInvoice`. Organization ownership and sale/customer/account binding remain enforced. The existing reservation and cancellation writer locks/claims are unchanged.

`EInvoiceDetachedEntryPointsPostgresTests` runs real Spring/JPA services against disposable PostgreSQL with OSIV=false. Fixture transactions commit and clear before invocation; there is no ambient test transaction. Nine scenarios prove:

1. Ordinary unfetched repository entities still throw LazyInitializationException outside the transaction, proving the harness actually exercises detachment.
2. Issuance decision materializes identity, calls checkUser once, and reuses committed cache after another clear.
3. e-Fatura status refresh calls the provider mock and commits SUCCESS.
4. e-Fatura fetch calls the provider mock and returns its expected invoice records.
5. e-Archive refresh updates its committed web key without changing successful status.
6. Cross-organization access rejects all three entry points before provider/credential-vault interaction.
7. Missing customer identity, unsupported archive fetch, and nonexistent submission reject locally before provider/credential-vault interaction.
8. Full sale issuance preserves sale/account binding and reaches the send mock after reservation; PROCESSING is committed.
9. Full archive cancellation commits CANCELLED and clears the cancellation token.

Provider mock answers assert no actual database transaction is active and verify organization/account/credential-version identity. Expected interactions are verified exactly; local rejection cases verify no interactions. The existing two sale-reservation and one archive-cancellation PostgreSQL scenarios also pass: 12 committed runtime scenarios total.

Sibling inspection covered create/send, reservations and archive cancellation. Reservation identity is already materialized in its writer transaction; cancellation claims initialize required account data before leaving their writer transaction. No further production detached-access sibling required a change. UNVERIFIED_PROVIDER_CONTRACT remains unchanged; no Izibiz interaction or certification occurred.

## F09: report response and export ownership

`ReportTablePage` reuses the existing RouteIdentityGuard. Its context includes organization, user, selected branch, report kind, serialized actual filters/dates/page/size and permission availability. A loaded page is usable only while its owning request is current. Context changes invalidate it during render; each new request also cancels the previous request, including same-context refreshes. Only current completions may replace rows, totals, errors or loading state.

`ExportMenu` accepts optional ownership/disabled guards without changing unrelated callers. Report export is disabled until current data is available. CSV ownership is rechecked after fetching content, before saving. PDF ownership is rechecked after the existing deferred capture delay, before invoking the privileged save boundary. Old errors/toasts are suppressed; the report context keys the export component so obsolete busy/menu state is not inherited.

Two confirmed same-root siblings were corrected: late filter-option responses now belong to their organization/branch/report context; report-centre headline requests now include organization/user/branch/date/role identity and invalidate previously loaded figures immediately.

`reportResponseOwnership.test.cjs` mounts real report pages, React Router and ExportMenu in hidden sandboxed Electron. API/auth/notification boundaries are synthetic; deferred promises and an explicitly controlled PDF timer determine ordering, without sleeps. Thirteen report scenarios cover branch, dates, kind, pagination, totals, stale error versus newer success, stale success versus newer error, obsolete CSV/PDF, valid current CSV/PDF, A->B->C, same-context refresh, organization/filter options, and report-centre organization/branch changes. Obsolete A exports never reach the save mock; valid B exports use B query/content/visible totals. The harness also executes a separate browser encoding scenario.

## F06: renderer navigation identity

`isRendererNavigation` validates parsed protocol and host rather than comparing opaque origins. Packaged destinations require `halerp:` and host `app`; credentials, alternate hosts/ports, unrelated schemes and malformed URLs are rejected. The configured HTTP(S) development renderer permits only its exact protocol and host. `will-navigate` uses this predicate. The unsaved-changes anchor interception was the same opaque-origin sibling and now uses the predicate too.

Nineteen named predicate tests cover canonical renderer URLs, file/data/javascript/http/https, malformed input, host suffixes, userinfo, ports, encoded hosts/nested attempts, development identity and the original opaque-origin counterexample. Sender-frame/IPC inspection found no equivalent opaque-origin comparison requiring remediation. Existing IPC/window-open boundaries remain unchanged; contextIsolation=true, nodeIntegration=false, sandbox=true and webSecurity=true remain enabled.

The production Windows NSIS package builds successfully. `packagedNavigation.test.cjs` executes the rebuilt ASAR main/preload/renderer with installed Electron 44 in a hidden window. Only packaged metadata and visibility are adapted; actual protocol registration, preload and IPC execute. The test compares packaged main, preload, renderer HTML and referenced assets byte-for-byte with build output, verifies populated renderer/preload access and absence of renderer Node access, and exercises the actual will-navigate handler with six rejected destinations and one accepted renderer URL. All seven handler cases pass. An isolated missing-configuration profile and HTTP(S) blocking prevent backend/provider access.

This is ASAR runtime verification, not an installer installation, signing certification or clean-machine production deployment claim.

## F10: bounded UTF-8 conversion

`encoding.ts` uses TextEncoder, bounded 8,192-byte String.fromCharCode chunks, concatenation and btoa. No renderer Buffer/Node access or new dependency is used. SaleEInvoiceSection and the same-root EInvoiceTestPage sibling import it instead of spreading the entire array.

Seven Node tests verify byte-exact ASCII, Turkish and emoji/multibyte roundtrips, 1 MiB, raw request capacity, XML-validator capacity and encodable oversized/non-XML input. Real Chromium additionally verifies Unicode and three large sizes. Three backend contract tests establish unchanged validation: malformed XML and oversized documents are rejected, a valid 4,500,000-byte UBL document validates, and request Bean Validation still enforces the base64 limit.

The limits differ and must not be conflated: the HTTP DTO accepts at most 6,000,000 base64 characters (4,500,000 raw bytes); the XML validator accepts at most 6,000,000 raw bytes. Encoding a 6,000,000-byte string roundtrips successfully but produces 8,000,000 base64 characters, exceeding the HTTP DTO limit. The stress test does not claim that such a payload is accepted by the HTTP endpoint. Frontend conversion does not replace authoritative backend XML/size validation.

## Changed-file inventory

Production: 12 files.

- backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java
- backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceSubmissionRepository.java
- backend/src/main/java/com/halerp/backend/sale/persistence/SaleRepository.java
- desktop/src/main/index.ts
- desktop/src/shared/rendererNavigation.ts
- desktop/src/renderer/features/einvoice/encoding.ts
- desktop/src/renderer/features/einvoice/SaleEInvoiceSection.tsx
- desktop/src/renderer/features/einvoice/EInvoiceTestPage.tsx
- desktop/src/renderer/features/reports/ReportTablePage.tsx
- desktop/src/renderer/features/reports/ReportsPage.tsx
- desktop/src/renderer/shared/ExportMenu.tsx
- desktop/src/renderer/shared/UnsavedChangesContext.tsx

Tests: 7 files.

- backend/src/test/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceServiceTests.java
- backend/src/test/java/com/halerp/backend/einvoice/application/EInvoiceDetachedEntryPointsPostgresTests.java
- backend/src/test/java/com/halerp/backend/einvoice/application/EInvoiceDocumentSizeContractTests.java
- desktop/tests/reportResponseOwnership.test.cjs
- desktop/tests/rendererNavigation.test.ts
- desktop/tests/einvoiceEncoding.test.ts
- desktop/tests/packagedNavigation.test.cjs

Evidence: this checkpoint only. Migrations: none. Dependency manifests, deployment configuration, test database isolation guardrails and broad release/provider/regulatory documents are unchanged.

## Commands and final verification counts

Commands ran from backend/desktop as appropriate; local Maven cache, disposable Docker and hidden Electron permissions were used where needed. Maven selections were exact, never an unrestricted suite.

```text
git status --short
git branch --show-current
git log -5 --oneline
git rev-parse HEAD
docker version
docker ps -a
mvn -o "-Dtest=SaleEInvoiceIssuanceServiceTests,EInvoiceSubmissionServiceTests,EInvoiceDocumentIdentityValidatorTests,EInvoiceSaleIssuanceReservationServiceTests,EInvoiceSubmissionWriterReservationTests,EInvoiceArchiveCancellationWriterTests" test
mvn -o "-Dtest=EInvoiceDocumentSizeContractTests" test
mvn -o "-Dtest=EInvoiceDetachedEntryPointsPostgresTests,EInvoiceSaleIssuanceReservationPostgresTests,EInvoiceArchiveCancellationPostgresTests" test
node --experimental-specifier-resolution=node --test --experimental-test-isolation=none tests/rendererNavigation.test.ts tests/einvoiceEncoding.test.ts
node --test tests/reportResponseOwnership.test.cjs
node --experimental-specifier-resolution=node --test --experimental-test-isolation=none tests/reportPresentation.test.ts tests/reportCatalog.test.ts tests/mega4FinancialIntegrity.test.ts tests/mega5EDocumentPresentation.test.ts tests/documentExport.test.ts
node --test tests/supportDiagnostics.test.cjs tests/unsavedChanges.test.cjs
npm.cmd run build
npm.cmd run package:win
node --test tests/packagedNavigation.test.cjs
git diff --check
git diff --stat
git status --short
docker ps -a
```

Latest results, without double-counting reruns: 58 backend unit/local tests plus 12 PostgreSQL tests; 26 navigation/encoding tests, 15 mounted harness records (13 report races, one browser encoding scenario and its enclosing test), 21 directly affected desktop tests, 12 support/unsaved test records and one ASAR runtime test. Total: 145 executed and passed; zero final failures, errors or skips. Typecheck, production build and NSIS packaging pass separately.

Scenario counts are distinct from test-runner records: 12 PostgreSQL scenarios; 13 mounted report races; 26 navigation scenarios (19 named predicate tests plus seven packaged handler cases); nine large-document scenarios (four Node cases including oversized conversion, three Chromium sizes, two backend large-document acceptance/rejection cases). Extra DTO length assertions are not counted as additional document scenarios.

Intermediate runs corrected fixture invoice-number length/uniqueness and test-harness menu/blob scheduling assumptions. These were regression-fixture corrections, not additional product findings; failed intermediate attempts are not counted as final passes.

Same-root sibling manifestations fixed: four (report filter options, report-centre headlines, unsaved link identity, standalone e-document encoder). NEW_FINDING_DURING_WAVE2: 0. Unresolved Wave 2 findings: 0.

## Safety, historical effects and release boundary

External database calls: none. Provider calls: none. Real customer data/credentials: none. PostgreSQL 17.11 ran only in guardrail-owned disposable Testcontainers. V1-V59 are unchanged, no migration was required, and disposable containers/temporary Electron runtime directories are cleaned. Final git diff --check passes. Only authorized production/tests and this checkpoint remain in the working tree; nothing was committed or pushed. Wave 3 was not started.

No historical/live investigation or data repair was performed. Earlier F03 failures and F10 conversions may have interrupted requests; no downstream corruption is inferred. Historical report/export correctness may warrant later review for F09. F06 establishes an inadequate navigation predicate, not arbitrary code execution. Local mocks and runtime checks do not establish provider or regulatory compliance.

WAVE2_REMEDIATION = PASS

F03 = CLOSED

F09 = CLOSED

F06 = CLOSED

F10 = CLOSED

PRODUCTION_RELEASE_GATE = NOT_READY

The current Phase 6 release contract retains independent live-data, provider, regulatory, restore, deployment, business-decision and final-smoke gates. This checkpoint does not close those gates or change certification status.

## POST-CLOSURE F09 RESIDUAL REMEDIATION

Date: 2026-10-02. Baseline: clean `develop`, HEAD `ee15cd016bf22348b0b6a0b71786df6deba29c6e`. Scope: only the residual F09 desktop report ownership defect and its report siblings. These changes are uncommitted.

The independent post-remediation closure audit reopened F09 after the original Wave 2 PASS above. Its mounted probe changed Auth permissions from ORG_ADMIN to restricted MANAGER while keeping user, organization and selected branch compatible. The table context contained only permission availability (`allowed=true`), not the actual roles/branch permissions. The old all-branch response remained current: `requestsBefore=2`, `requestsAfter=2`, `oldAdminRowsAccepted=true`, `exportEnabled=true`. That historical failure and reopening are preserved; the original Wave 2 evidence is not rewritten as proof of this later closure. No backend authorization bypass was established.

### Current authorization inputs and correction

Current backend report scoping uses organization identity, user identity, roles (including ORG_ADMIN's organization-wide scope) and assigned branches. The desktop Auth model exposes roles and `accessibleBranches`; it does not expose a separate assigned-branch collection. `reportPermissionContext` fingerprints those actual available authorization sets as a structured JSON pair of deduplicated, deterministically sorted role values and branch IDs. It neither mutates the input arrays nor includes access tokens, names, labels, array/object references or unrelated UI state. Role values and UUID identities retain their current typed wire representation.

`ReportTablePage` adds that shared permission identity to its existing organization/user/selected-branch/report/query/page/page-size/allowed context. The existing RouteIdentityGuard immediately invalidates loaded rows, summary and paging during render when permissions change. Existing export ownership guards inherit the same context: obsolete CSV completions and delayed PDF captures cannot reach their privileged save boundary. Current-context exports remain enabled after current data loads. Equivalent role/branch reorderings keep the same identity and preserve pending requests, displayed data and valid exports.

Two same-root siblings are corrected:

- Filter-option requests use the same permission fingerprint. Async option values carry their owning request and are hidden immediately when obsolete. Branch labels are derived from current Auth data. Effects depend on canonical context rather than the currentUser object reference, so equivalent permission reorderings do not cancel/refetch valid options; presentation labels can still update.
- Report-centre headline ownership includes the same canonical role/branch sets. Pending and previously loaded headlines invalidate on a material permission change, while equivalent set reorderings retain them.

ExportMenu and RouteIdentityGuard already enforce their supplied ownership predicates and needed no source changes. Auth/provider/backend scoping rules, query semantics, monetary calculations and the other closed findings are unchanged.

### Permanent regression evidence

`reportResponseOwnership.test.cjs` retains all 13 prior report scenarios and its separate browser encoding scenario, and adds 16 deterministic mounted report scenarios. It mounts the actual ReportTablePage, ReportsPage, ExportMenu and shared permission helper; only API/Auth/notification/privileged-save boundaries are synthetic. Deferred promises and the explicitly controlled existing PDF capture timer establish ordering, without sleeps.

The added scenarios prove ORG_ADMIN -> restricted MANAGER, MANAGER [A,B] -> [A], MANAGER [A] -> [A,B], different roles while both remain allowed, equivalent role/branch reorderings, immediate displayed-data invalidation, obsolete detached export controls, permission changes during CSV/PDF, current exports, stale errors/finally versus current loading/success, stale success versus current error, obsolete loaded/pending filter options, and pending/loaded/report-centre equivalent permission cases. Actual save-boundary mocks are asserted untouched for obsolete exports; valid current CSV content and PDF-visible manager totals are asserted.

The permanent closure-audit reproduction produced these observed values (derived from request counts, rendered DOM and save calls):

```json
{"requestsBefore":2,"requestsAfter":3,"oldAdminRowsAccepted":false,"staleSaveBoundary":"NOT_REACHED"}
```

The current MANAGER rows/900 total and current paging remain authoritative after both old ORG_ADMIN requests complete late. Separate pending CSV/PDF tests explicitly start obsolete exports, change permissions and prove zero obsolete save calls before verifying successful current exports.

`reportPermissionContext.test.ts` adds seven focused tests for deterministic sorting/deduplication, branch identity versus labels, differing roles/branch sets, missing Auth and input nonmutation. Existing report catalog/presentation/document-export tests also pass.

### Commands and results

```text
node --test tests/reportResponseOwnership.test.cjs
node --experimental-specifier-resolution=node --test --experimental-test-isolation=none tests/reportPermissionContext.test.ts tests/reportPresentation.test.ts tests/reportCatalog.test.ts tests/documentExport.test.ts
npm.cmd run typecheck
npm.cmd run package:win
node --test tests/packagedNavigation.test.cjs
node tests/pdfExport.test.cjs
git diff --check
git diff --stat
git status --short
```

Commands ran in desktop except repository Git checks. Latest verified results, without counting reruns twice: 31 mounted runner records (29 report scenarios, one existing browser encoding scenario and the enclosing test), 20 focused canonicalization/catalog/presentation/document-export tests, and one rebuilt ASAR runtime test. Total: 52 tests passed; zero failures, errors or skips. Standalone typecheck and package:win's typecheck/production build/NSIS packaging passed. The additional existing PDF runtime program produced a real 61,699-byte, four-page PDF and verified portrait/landscape printing and print layout; it is separate from the 52 Node test-runner records.

ASAR verification compares packaged main/preload/renderer/assets with the rebuilt output and verifies secure renderer startup in an isolated hidden window with HTTP(S) blocked. This is not installer installation, code-signing certification or production deployment evidence. The package was built from the deliberately uncommitted remediation worktree; no clean-HEAD artifact provenance claim is made.

### Scope and final status

Production files: `permissionContext.ts`, `ReportTablePage.tsx`, `ReportsPage.tsx` (three desktop files). Test files: `reportPermissionContext.test.ts`, `reportResponseOwnership.test.cjs` (two). Evidence: this appended section only. Production backend/provider files and migrations changed: none. No external database, provider calls, live data or real credentials were used. No dependency advisory triage was performed. No new finding outside F09 was discovered. No commit or push occurred.

F09 = CLOSED

A_TO_Z_CONFIRMED_DEFECTS_REMAINING = 0

F09_RECLOSURE = PASS

PRODUCTION_RELEASE_GATE = NOT_READY

This targeted pass closes the residual manifestation after the independent audit reopened F09; it does not replace an independent closure audit or close the remaining operational/provider/regulatory/business release gates.
