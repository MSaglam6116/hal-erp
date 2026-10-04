# E2E findings 001–007 remediation

Targeted campaign only. No commit or push. Production fixes, focused automated verification, new artifacts and targeted installed verification are complete. All seven findings are CLOSED with relevant automated and installed-runtime evidence. This is not production certification or a rerun of the 196-screen campaign.

## Baseline and safety

`REMEDIATION_BASELINE_HEAD = eb1a2cc90b71bbcee48e1a2ac0753ecfd6c0da53`. Initial develop worktree was clean; `git fetch origin --prune` confirmed HEAD = origin/develop. Authority: `C:\Users\HALERPTest\HALERP-E2E-Evidence\DEFECTS.md`, read before editing all seven affected implementations. Original 196-screen campaign evidence is preserved.

No migrations, dependency changes, production secrets, external database accesses or provider calls. No execution-policy changes. Existing dependency exception scope and unrelated release findings are unchanged. Providers remain disabled, with loopback sentinel endpoints in the new runtime. No full backend suite or 196-screen rerun.

## Fixes and evidence

| Finding | Root cause | Production files / fix | Automated regression | Installed UI / screenshots | Status |
|---|---|---|---|---|---|
| E2E-001 | Shared party detail unconditionally rendered deactivation explanation for active rows. | `desktop/src/renderer/features/definitions/PartyPages.tsx`: render unavailability explanation only when inactive; independent risk panel remains intact. | Five mounted cases: active/inactive customer and producer; NORMAL customer reactivation. Existing route ownership and status mutation cases remain green. | Installed customer/producer deactivation and reactivation: explanation only when inactive, NORMAL risk preserved. Screenshots 001–008; full-content 006–008 show explanation/risk below fold. | CLOSED |
| E2E-002 | ProductThumbnail uses authenticated image Blob/object URLs; img-src omitted blob. | `desktop/index.html`: add only blob: to img-src self/data; other directives retained. No media API, ownership or thumbnail lifecycle changes. | Actual ProductThumbnail loads/replaces/removes PNG under exact production CSP; self/data remain allowed, old object URLs revoked. Existing route/media mutation cases pass. | Installed file input upload green PNG, save, navigate to persisted detail; replace orange PNG, save, persisted detail renders. Both images decoded at 128×128 with blob source. Screenshots 009/010, authoritative downloaded orange SHA-256 matches fixture. | CLOSED |
| E2E-003 | Correct branch-policy rejection formatted canonical enums directly into public exception message. | `backend/.../organization/application/OperatingModeViolationException.java`: localized actionable mode-specific business wording. | Branch policy enforcement still rejects incompatible modes; MVC retains conflict response and known wording; mounted consignment preserves known response and distinguishes unexpected failures. | Installed populated producer/product/quantity form rejected under TRADER_ONLY with Turkish administrator/branch guidance; no raw enums. Screenshot 013 and 014. | CLOSED |
| E2E-004 | Implicit feature-page grid minimum size propagated wide line-table min-content width into the application shell despite an existing table-scroll container. | `desktop/src/renderer/styles/app.css`: explicit minmax(0,1fr) feature-page track and min-width:0; all line columns retained. | Actual mounted consignment form + production CSS at deterministic 1600×1000: no document overflow, sidebar/heading/producer/date/save within viewport, eight columns, internal horizontal scrolling. | Installed 1600×1000: document width1600; sidebar x0–224; producer/date/save within viewport; all8columns retained, table1326px client/1860px scroll, internal scrollLeft533.6, document scrollLeft0. Screenshots014/015 left/right; smaller-window011/012 also pass. | CLOSED |
| E2E-005 | Report cells and backend business CSV writer emitted canonical strings directly. | `desktop/.../reports/presentation.ts`, `ReportTablePage.tsx`; backend `report/application/ReportValueLabels.java`, `SafeCsvWriter.java`: shared column-aware report labels at UI/export boundaries. JSON, database values and filter requests remain canonical. Unknown enum values → Bilinmeyen değer; ordinary strings untouched. | Four mounted reports; canonical status filter; CSV save boundary; NORMAL/COMPLETED/CASH and alternatives/future fallback; committed PostgreSQL API/CSV tests including producer-payment same-root sibling. SQL DATE/timestamps/decimals/formula protection preserved. | Installed four reports show Tamamlandı/Nakit/Normal with original calendar date2026-10-04. Screenshots016–020. Operator retained four installed CSV exports under exports/ui-*.csv; independently parsed, hashed and compared with authoritative API exports, ignoring leading BOMs only. No raw enum values; dates preserved. | CLOSED |
| E2E-006 | Onboarding party-type valueOf exception was returned as row validation text. | `backend/.../onboarding/application/ImportRowValidator.java`: narrow customer/producer type validation with bounded rejected value, field and business-readable allowed type guidance. | Explicit PERSON invalid customer test; producer sibling and valid COMPANY; committed PostgreSQL upload, persisted INVALID row, confirm rejected, independent connection verifies zero created customers/imported IDs. | Installed CUSTOMER CSV upload/preview shows PERSON field error and allowed business-readable types; import continuation disabled, no class/package leakage. Screenshot021. Independent reread: UI batch2c829856-dc50-4498-bce4-9a7c9d448b4a INVALID/importedEntityIdnull; customer count remains1. | CLOSED |
| E2E-007 | Known unavailable encryption-key handlers returned English implementation messages; open account dialogs obscured page error. | `backend/.../shared/api/GlobalExceptionHandler.java`: two Turkish administrator-actionable 503 responses. HksReadOnlyPage/EInvoiceTestPage show errors inside create/rotate dialogs. Encryption, provider transports and credential persistence unchanged. | Both MVC 503 contracts, both mounted open forms, existing HKS vault and e-invoice account security tests. | Installed HKS/e-document create dialogs populated with synthetic values and masked passwords, secure save fails with Turkish administrator guidance visible inside dialog. Screenshots022/023. Independent rereads: both account lists empty; no provider calls. | CLOSED |

## Targeted tests

Final backend selection (offline Maven, explicit classes):

```text
mvn -o "-Dtest=ImportRowValidatorTests,BranchOperatingModeTests,GlobalExceptionHandlerTests,ReportValueLabelsTests,SafeCsvWriterTests,ReportRowValuesTests,CustomerRiskServiceTests,HksCredentialSecurityTests,EInvoiceAccountServiceTests,ReportBusinessDatePostgresTests,ImportRecoveryPostgresTests#invalidCustomerTypePersistsSafeRowValidationAndCannotCreateAnyCustomer" "-Duser.timezone=Europe/Istanbul" test
```

41 tests passed, zero failures/errors/skips. Eight PostgreSQL scenarios used a fresh Testcontainers PostgreSQL 17.11 (`halerp_test`), UTC database / Europe-Istanbul JVM. Test isolation overrides datasource/Flyway before connections and disables provider transports. Earlier staged unit selection: 28/28 passed (69 backend executions including that stage). This is an explicit focused selection, not the full backend suite.

Desktop final authoritative selections, Node 24.21.0:

```text
node --test tests/zipRouteIdentity.test.cjs tests/e2ePresentation.test.cjs tests/reportPresentation.test.ts tests/reportResponseOwnership.test.cjs
node --test tests/rendererNavigation.test.ts tests/supportDiagnostics.test.cjs
node --test tests/reportResponseOwnership.test.cjs tests/packagedNavigation.test.cjs tests/dependencySecurity.test.cjs
```

Final unique desktop tests: 153/153 passed (parent/subtests included): 59 route/availability; 7 CSP/layout/error-form; 6 report presentation; 40 mounted report/date/export; 19 navigation; 11 diagnostics; 1 packaged navigation; 10 dependency/runtime contracts. The last selection repeats the 40 report tests after relocating PDF test evidence outside out: 193 executions in these final selected runs. Final selected runs have zero failures/skips. Initial test fixture escaping/viewport and sandbox traversal failures were corrected; initial packaged check caught a test-generated PDF under out, which was preserved outside package inputs. No failing final test is omitted.

## Installed seven-finding candidate / artifacts

`npm run typecheck` and `npm run package:win` passed (production main/preload/renderer plus NSIS). Dependencies unchanged. Final ASAR inventory is exactly compiled application + package metadata, no node_modules or test PDF. Packaged security checks pass context isolation, sandbox, disabled Node integration/renderer require and protocol confinement.

| Artifact | SHA-256 | Bytes |
|---|---|---:|
| Installed-verification production JAR | 2829bb02971f741c9612c48783dd48b1421b1867fa2fcd46c04e6f0ce5a9fcef | 62874794 |
| Installed-verification installer | 466984ede332d6b66f7c19fec68a53cb6e4489b69cef2326bec0c52426828b8f | 111658611 |
| Installed-verification app.asar | d4f7bb0735b106f8ddf27eb0eed2ee0c0e2cbb5899fd3b9464061dba127d0d4b | 2122439 |

These identities belong to the candidate actually installed for E2E-001–007. Its copies remain preserved in the external evidence `candidate` directory. The subsequent E2E-008 print-only correction produces the new desktop artifacts recorded below; the installed seven-finding report is not retroactively attributed to those newer hashes.

Packaged runtime independently reports Electron 44.4.0 / Node 24.21.0 / Undici 7.29.1. Dirty local review build; no clean release-candidate claim. Existing provenance tooling recorded build-start HEAD/dirty flag/input fingerprint. Independently checked fingerprint `3ee0b779fb69529b84b8aed03301220ee39c3a6c2554e723665fca4abbc6b1da`, hashes, sizes and runtime in `logs/review-artifact-identities.json` outside repository.

Normal Maven packaging encountered the existing RR19 process locking backend/target/backend-0.1.0.jar. The initial failed packaging wrote a thin JAR before rename failure; preserved certified bytes were put back and SHA-256 verified as d571bc54d9629b41e3dd188f26b0685afe67e91dcccc4783161c6aef229e5f83. RR19 process/database/configuration were not stopped or changed. New JAR built using an ignored copy of the unchanged Maven project/parent resource configuration with only absolute source/resource paths and isolated output directory. All 1018 produced class/resource files independently match the normal focused-test build byte-for-byte. New JAR path: `.tmp-e2e-remediation/isolated-backend-build/backend-0.1.0.jar`; no tracked build configuration change.

## Installed verification environment

Fresh container `halerp-e2e-remediation-20261004`, PostgreSQL17.11, loopback127.0.0.1:57794, database halerp_e2e_remediation, fresh tmpfs. New backend PID31184 at http://127.0.0.1:18101, prod profile, explicit synthetic configuration, Hibernate validation successful, health/readinessUP, Flyway59. Synthetic HAL-E2E-FIX tenant/admin and report fixtures created through supported localhost APIs: customer, producer, custom product, completed receipt/sale, cash account/collection; no manual business-row insertion. Branch TRADER_ONLY, credential encryption intentionally unavailable; transport/write/scheduling disabled and all provider endpoints loopback sentinels.

Evidence destination: `C:\Users\HALERPTest\HALERP-E2E-Remediation-Evidence`; exact artifacts and synthetic fixtures staged without overwriting original evidence. Operator installed and launched under actual HALERPTest Windows session2, localhost debugging127.0.0.1:9233, process9008. Session mapping independently identifies HALERPTest (ASUS disconnected); installed per-user ASAR independently matches the new artifact SHA-256. Operator evidence `logs/installed-ui-baseline.json` explicitly records whoami `DESKTOP-83A93QH\HALERPTest`, profile and matching installed ASAR. Cross-user process-owner introspection from ASUS was unavailable; this is not presented as a successful GetOwner check. No installation from ASUS or machine-wide scope. Human authenticated through the application UI; no injected auth/session state.

UI automation attaches only to the actual installed `halerp://app` renderer. It operates visible navigation links, normal forms/buttons and local synthetic file inputs, records DOM observations and captures the installed application. No direct React state/router/token injection or UI-action replacement with API writes. API rereads are separately labeled independent verification. The memory router retains `halerp://app/index.html`; screen identity is recorded from clicked route links and visible headings. Controlled viewport override remains confined to the acceptance renderer and was applied within the screenshot session.

Native CSV export required operator interaction under HALERPTest. Concurrent operator navigation invalidated an earlier export attempt; Sales export was reopened and verified pending (`Hazırlanıyor…`, disabled export button). Operator evidence records overlapping Save dialogs resolved with dialog-scoped UI Automation, and newly exported remediation files copied to `exports/ui-sales.csv`, `ui-goods-receipts.csv`, `ui-customer-collections.csv`, `ui-customer-risk.csv` (different final names from the requested example). Their actual files were independently parsed and SHA-256 verified; all four match authoritative CSVs after removing leading BOMs only. `logs/ui-csv-verification.json` records labels, sizes, hashes and date checks. Native-dialog screenshots are not claimed from renderer captures; retained screenshots show the actual application reports/export menu.

Independent checks against the **new production JAR** are retained in `logs/independent-api-verification.json` and `logs/authoritative-reread.json`, explicitly separate from installed UI evidence. Active customer NORMAL and active producer confirmed after UI transitions. Branch consignment rejection returned409 with Turkish business wording and no raw mode/policy enums. HKS/e-document missing-key forms returned503 with Turkish administrator guidance; both account lists remained empty after installed attempts. Uploaded PERSON CSVs persisted INVALID rows with the new bounded-value guidance; tenant customer count stayed1 and importedEntityId remainsnull. All four report CSV endpoints returned expected Turkish labels; copies under `exports/api-verification-*.csv`. Product image HTTP200 image/png,323bytes, SHA-256 `976324e85da2a5adbbc98b290cf1409ef3baf83483d2e610ddfd3f63fb14e139` equals uploaded orange fixture. These API checks do not replace the native CSV save dialog.

Fresh primary screenshots001–023 and `logs/ui-actions.jsonl` / `logs/screenshots.jsonl` establish installed results. Full-content screenshots and 1600×1000 left/right layout screenshots were visually reviewed, together with rendered green/orange images, onboarding validation and both provider errors. Separate26 operator R-prefixed screenshots are retained without overwrite:49 retained PNGs independently decoded, unique/non-empty/readable, as of2026-10-04T20:22:48Z. SHA-256/dimensions recorded in `logs/screenshot-validation.json`; `TARGETED_COVERAGE.csv` and `logs/remediation-engineering-summary.json` record the seven outcomes and engineering totals outside the repository. Operator R001/R007 are investigation states; not all49 PNGs are distinct acceptance cases. Every CLOSED finding has its referenced primary screenshot(s).

The completed operator report `TARGETED_INSTALLED_UI_REMEDIATION.md` (2026-10-04T20:24:49Z) independently records7/7 installed checks PASS, four normal installed-report/native-dialog CSV exports,49 retained readable PNGs, actual HALERPTest identity and matching installed ASAR. Its `CHECK_RESULTS.csv`, `summary.json` and `logs/final-evidence-integrity.json` are retained alongside the engineering manifest. Its21 referenced primary screenshots overlap the engineering selection; this is not21 additional unique acceptance cases.

Regression boundaries: existing party/product/receipt route identity and media ownership tests pass; risk NORMAL after UI reactivation and focused risk tests pass; active-state audit/locking production services are unchanged. RR19-N01 SQL DATE and genuine timestamp behavior remains green in mounted and PostgreSQL tests. Consignment rejection remains HTTP409; invalid CSV rows remain INVALID/unimportable; credential encryption remains mandatory with HTTP503 when unavailable. Product media remove/self/data/CSP behavior is covered in the real Chromium component contract; installed verification exercised upload and replacement. Provider certification and unrelated release gates are not claimed.

Known non-blocking installed runtime warnings reported by operator: Electron cache access/GPU-cache messages. No cache permissions were changed, user data was not deleted, and no visible impact was demonstrated in these corrected workflows. These are environment observations, not an additional confirmed product defect or a reopened RR19 investigation.

Final diff review after E2E-008: 27 review files (5 backend production, 7 desktop production, 6 backend test, 7 desktop test, 2 documentation). No package.json/package-lock, migrations, provider adapters, RR19 docs, dependency-exception scope or unrelated release files changed. `git diff --check` passed. Generated builds/runtime/temporary helpers remain ignored; raw screenshot and PDF evidence stays outside repository. Existing RR19 resources remain untouched; only the new remediation environment is used here.

## Final reconciliation and additional PDF candidate

The authoritative `TARGETED_INSTALLED_UI_REMEDIATION.md` was read and reconciled with the complete source diff, focused automated results, build results and exact preserved candidate hashes. All seven original findings remain CLOSED: 7/7 installed checks PASS, 49 validated installed PNGs, 21 operator primary references and four UI-generated CSV exports. Cache permission messages remain `ENVIRONMENT_RUNTIME_WARNING`; no code, permissions or user data were changed to address them. The original 196-screen campaign was not repeated.

E2E-004 evidence distinguishes the native 1600×1000 window (operator CSS viewport1266 at Windows scaling) from the separately controlled 1600×1000 CSS viewport used by the engineering layout checks. Both retain the sidebar/context/save controls while the line table scrolls internally.

The additional profitability PDF candidate reproduced in fresh Product Profitability and Sales Profitability PDFs. A LOW defect, E2E-008, was confirmed: the responsive KPI summary strip printed an interactive horizontal scrollbar. A two-rule print-only correction makes summary KPIs wrap with visible overflow and keeps individual KPIs together. Interactive screen scrolling is unchanged; no business columns, rows or KPI values are hidden or truncated. Fresh PDFs from the rebuilt candidate stylesheet were rasterized with Windows.Data.Pdf and visually reviewed; both are clean. Separate evidence and method limitations: [E2E-008 profitability PDF remediation](E2E_008_PROFITABILITY_PDF_REMEDIATION.md).

Additional focused verification:

```text
node --test tests/profitabilityPdf.test.cjs tests/reportResponseOwnership.test.cjs tests/e2ePresentation.test.cjs tests/documentExport.test.ts
node tests/pdfExport.test.cjs
npm run package:win
node --test tests/packagedNavigation.test.cjs tests/dependencySecurity.test.cjs
```

Node24.21.0 was used throughout. The new PDF regression first failed on both reports against the old CSS (three Node failures including the parent, deliberately establishing test sensitivity). After the fix, the first selection passed55/55 and the packaged selection11/11, zero final failures/errors/skips. The existing standalone long-table PDF regression passed with four pages. Typecheck, production build and NSIS passed. Campaign totals: 161 unique Node tests passing (153 previously verified plus five document-export contracts plus three new PDF parent/subtests); 259 passing Node executions including staged repeats. The standalone multipage PDF check is recorded separately. Backend41/41 focused tests and eight PostgreSQL scenarios remain valid; no backend code changed in this continuation and no backend suite was repeated.

| Latest review artifact after print correction | SHA-256 | Bytes |
|---|---|---:|
| Production JAR, unchanged | 2829bb02971f741c9612c48783dd48b1421b1867fa2fcd46c04e6f0ce5a9fcef | 62874794 |
| Installer | b40192c6580fb15b5d5e02e4c1e9d4e23518a86b15fdf20e77d415878d958959 | 111658619 |
| app.asar | bf85e372837fec0f96aa07d3b1d3b303859db88668428617c3ea23b9a22e62e7 | 2122545 |

Independent latest source fingerprint: `ca4635cf7185e1be07ce2537cf17b9eb83b8a2265ba98b94f6ba962fc87ced48`; base commit unchanged, worktreeDirty=true, cleanReleaseCandidate=false. Manifest: external `e008-pdf-review/manifest.json`. Runtime still Electron44.4.0 / Node24.21.0 / Undici7.29.1. Packaged ASAR/runtime/protocol/security checks pass. The four extra PNGs in `e008-pdf-review` are PDF page renders, not additional installed-screen captures. Original installed evidence remains unchanged. A native installed Save-dialog retest of the newer print-only artifact is not claimed.

## Files ready for review

```text
backend/src/main/java/com/halerp/backend/onboarding/application/ImportRowValidator.java
backend/src/main/java/com/halerp/backend/organization/application/OperatingModeViolationException.java
backend/src/main/java/com/halerp/backend/report/application/ReportValueLabels.java
backend/src/main/java/com/halerp/backend/report/application/SafeCsvWriter.java
backend/src/main/java/com/halerp/backend/shared/api/GlobalExceptionHandler.java
backend/src/test/java/com/halerp/backend/onboarding/application/ImportRecoveryPostgresTests.java
backend/src/test/java/com/halerp/backend/onboarding/application/ImportRowValidatorTests.java
backend/src/test/java/com/halerp/backend/organization/domain/BranchOperatingModeTests.java
backend/src/test/java/com/halerp/backend/report/application/ReportBusinessDatePostgresTests.java
backend/src/test/java/com/halerp/backend/report/application/ReportValueLabelsTests.java
backend/src/test/java/com/halerp/backend/shared/api/GlobalExceptionHandlerTests.java
desktop/index.html
desktop/src/renderer/features/definitions/PartyPages.tsx
desktop/src/renderer/features/einvoice/EInvoiceTestPage.tsx
desktop/src/renderer/features/hks/HksReadOnlyPage.tsx
desktop/src/renderer/features/reports/ReportTablePage.tsx
desktop/src/renderer/features/reports/presentation.ts
desktop/src/renderer/styles/app.css
desktop/tests/e2ePresentation.scenarios.tsx
desktop/tests/e2ePresentation.test.cjs
desktop/tests/profitabilityPdf.test.cjs
desktop/tests/reportPresentation.test.ts
desktop/tests/reportResponseOwnership.test.cjs
desktop/tests/zipRouteIdentity.scenarios.tsx
desktop/tests/zipRouteIdentity.test.cjs
docs/remediation/E2E_FINDINGS_001_007_REMEDIATION.md
docs/remediation/E2E_008_PROFITABILITY_PDF_REMEDIATION.md
```

Final classifications: `E2E_001_007_CLOSED_COUNT = 7`, `E2E_001_007_OPEN_COUNT = 0`, `E2E_008_CANDIDATE = CONFIRMED_AND_CLOSED`, `CONFIRMED_REMAINING_PRODUCT_DEFECTS = 0` in this targeted scope. Review artifacts and the new synthetic backend/database remain available for review; no existing RR19 resource was stopped, and no unrelated desktop process was terminated. Raw evidence is retained outside the repository. No commit or push.

`PRODUCTION_RELEASE_GATE = NOT_READY`.
