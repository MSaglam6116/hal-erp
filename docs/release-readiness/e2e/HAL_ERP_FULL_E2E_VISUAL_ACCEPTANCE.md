# HAL ERP FULL END-TO-END REAL USER + VISUAL ACCEPTANCE

Runtime evidence finalized. Cleanup: COMPLETE. Campaign complete: true. No source/dependency/migration fixes, commit or push.

## Baseline and certified artifacts

Develop; clean worktree at campaign baseline; HEAD = origin/develop = a70170a27182d4340ae097bb1f8b538a9064597b. Certified application candidate 2c639c6f3d11ef0880aeed3aa55b3e71f3c41941; later changes verified documentation-only. Current continuation rechecked HEAD and clean status before this report.

| Artifact | SHA-256 |
|---|---|
| Certified backend JAR | d571bc54d9629b41e3dd188f26b0685afe67e91dcccc4783161c6aef229e5f83 |
| Installer | 593dbc93a130e7c453629a34d87148469bf1c37ef15845d89bd1cfa9e49b8a3d |
| Installed app.asar | 42e9afe852488976a066294b95ab2bd4c6b25ea5a748eb37601154f92f7b940a |

Installed runtime: Electron 44.4.0, Node 24.21.0, Undici 7.29.1; independently reported by installed executable. Per-user install under C:\Users\HALERPTest\AppData\Local\Programs\HAL ERP. Scope selection was manually reported Only for me, no UAC; filesystem/HKCU evidence independently verified. No per-machine/cross-scope acceptance claimed.

## Environment

Actual standard Windows account DESKTOP-83A93QH\HALERPTest. Backend http://127.0.0.1:18090; disposable PostgreSQL17.11 at127.0.0.1:60635/halerp_e2e_visual. FlywayV59; Hibernate validation/JPA initialization successful; prod profile; Java21.0.12; health/readinessUP before cleanup. Same database/config reused for recovery. Local storage under HALERP-E2E-Runtime. Synthetic HAL-E2E organization, HAL-E2E-MAIN branch and operator. All provider transports/write/scheduling flags disabled and all endpoints HTTPS loopback sentinels; no live provider calls. RR-19 untouched.

## Screen inventory, coverage and visual evidence

Inventory196 includes routes, nested CRUD screens, dialogs, embedded states and an unwired legacy component. Classification reconciled against installed-app runtime journal and actual PNG files; source/menu observation alone does not count.

| Metric | Count |
|---|---:|
| Total inventoried | 196 |
| Actually locally reachable | 173 |
| Covered | 173 |
| PNG screenshots retained | 349 |
| Runtime-journal credited PNGs | 338 |
| Not reachable by role | 13 |
| Configuration blocked | 6 |
| External dependency blocked | 3 |
| Dead route suspected | 1 |
| Defect blocked | 0 |
| Reachable coverage | 100% |

Denominator includes COVERED + DEFECT_BLOCKED. No reachable defect-blocked screen is excluded. Configuration/provider states without required fixture/config are reported explicitly. Every covered row has valid PNG references; all retained PNGs readable, nonzero and unique. Setup captures001–007 and minimized title-bar captures345–346 are preserved but excluded from coverage; replacement state captures348–349 are valid. Important CRUD state evidence is reconciled in logs/crud-state-evidence-final.json; unsupported or unexecuted states are explicit limitations, not fabricated passes.

Visual review found the rendering/copy issues below. Supported scrolling within wide tables is distinguished from whole-page consignment overflow. Native forms/modal screenshots, dates/currency and loaded content reviewed without source/devtools screenshots.

## User journeys

| Journey | Result | UI actions and evidence |
|---|---|---|
| Authentication / dashboard | PASS | Synthetic HAL-E2E admin login at localhost:18090; organization/main branch; fresh login exposes newly created secondary branch. Screenshots 008, 009, 169. |
| Customer | PASS | Create, required-field validation, detail, edit, search/empty, inactive/active, risk warning/block/normal/history, notes create/edit/archive. 011–030. E2E-001 incorrect availability copy. |
| Producer | PASS | Create, validation, detail/edit, search, inactive/active; payable account and payment; note create/edit/archive and status confirmation. 031–039, 096–102, 322–327. E2E-001 also affects producer availability copy. |
| Products | PARTIAL | Create, validation, detail/edit, search/empty, status, official catalog; native image upload/view/replace/remove. 040–057, 106. E2E-002 broken image rendering. |
| Goods receipt / consignment | PASS | Purchased receipt edited to 120 KG × 10 TRY, finalized: 120 KG stock and 1,200 TRY payable. Consignment edited to 50 KG and finalized; branch changed through UI to mixed policy. 058–072, 107–121. E2E-003 raw rejection enums, E2E-004 form overflow. |
| Inventory / lots / transfers | PASS | Product/lot/history/filters; transfer draft create/edit/finalize 6 KG main→secondary, stock 95→89 and 0→6, reversal returns 95/0; adjustment +2 gives97, reversal95. 067–072, 150–154, 170–190. |
| Sale | PASS | Validation; purchased sale edited to25 KG×15=375 TRY, finalized, inventory120→95; consignment sale10 KG×20=200 TRY finalized. 073–082, 122–123. |
| Finance / current account | PASS | Customer collection100: total receivable575−100=475 TRY; producer payment200 and settlement175: payable1,200−200+175=1,175 TRY. Statements/date filters and cancellation confirmations inspected without cancelling original records. 083–102, 130. |
| Treasury | PASS | Cash account/opening1,000; collection/payment yield900. Bank created;50 transfer givescash850/bank50, reversal900/0; bankinactive/active. 087–091, 131–145. |
| Settlement | PASS | Eligible consignment sale200;10%commission20; deduction5; confirmed net175 added to producer payable. Reverse confirmation opened and declined. 103–105, 124–130. |
| Reports | PASS | All13 screens opened, each default/filter/result captured; representative Today, balance or Normal-risk filters; business date2026-10-04. All13 CSV/PDF pairs generated and file structure validated. 191–232; logs/report-export-validation.json. E2E-005 raw status/payment/risk codes. |
| Admin / configuration | PASS | Company/mainbranch detail; secondarybranchcreate/validation; secondaryusercreate/validation/profileedit/accessroleedit/inactive-active/passwordreset; secondary company create/validation/inactive/active and secondary branch inactive/active. 112–115, 146–149, 155–169, 292–301. Platform screens excluded by normal operator role. |
| Commercial rules | PASS | Create/validation, detail, inactive, clone, end-date edit31.12.2026, search/statusfilter, calculationpreview.239–250. |
| Reminders / calendar / notifications | PASS | Reminder validation/create/edit/complete; calendar notecreate/complete; notification empty state, menu, shortcut and quickcreate dialogs.251–267. |
| Audit | PASS | Synthetic transfer/user/treasury/stock actions visible; Today filter executed.233–235. |
| Diagnostics / support | PASS | Desktop/backend0.1.0, prod, DB UP,Flyway59,Java21.0.12, UTC timestamp,E2E identity; FAQ expand/search; native support export copied to exports/support-e2e.json, JSON parses and obvious secret checks passed. Installed runtime evidence verifies Electron44.4.0, Node24.21.0, Undici7.29.1. 268–273; logs/support-export-validation.json; logs/runtime-version-validation.json. |
| Onboarding / subscription | PARTIAL | Customer template download, invalid-type preview, valid preview, confirmation/import and UI reread succeeded. All six import types opened; only customer import executed. Active subscription and plan/order confirmation opened, but missing local payment configuration prevents order/payment declaration. 302–319. E2E-006 exposes internal enum in invalid preview. |
| HKS / e-document | BLOCKED | Local disabled/empty pages and account-create dialogs opened; validation exercised without provider calls. Missing local account encryption configuration blocks account creation and nested account workflows. Provider-derived query/cancellation states require external dependencies and remain blocked. 274–291. E2E-007 exposes English technical encryption errors. Provider certification not performed. |
| Backend outage/recovery | PASS | Stopped only verified E2E Java PID26696; PostgreSQL and RR-19 remained available. Desktop stayed open, local navigation worked, and error settled over25 seconds without visible retry storm. Same certified backend restarted against same database; independent health/readiness UP; diagnostics recovered; original/imported customers and stock95KG/40KG persisted.332–338; logs/outage-observation.json; logs/backend-recovery-health.json. Observation is not a packet-level retry analysis. |
| Desktop restart | PASS | Normal shutdown verified zero processes; manual relaunch shows login with remembered organization/username, blank password and no active session. Source explicitly remembers identity only and keeps auth token in memory. Required-password validation, fresh login, dashboard totals, inventory, diagnostics and customers passed. 339–344; logs/desktop-restart-verification.json. Expected design, not a defect. |

PASS means the recorded local journey passed; reported defects remain applicable. Product media is PARTIAL due to broken persisted images. Onboarding/subscription is PARTIAL and providers BLOCKED; this is not complete certification of unavailable workflows.

## Cross-module business effects

| Effect | Verified result | Screenshot range |
|---|---|---|
| Goods receipt → inventory | 120 KG receipt finalized at 10 TRY; FIFO lot and inventory120 KG; producer payable1,200 TRY | 064–070 |
| Sales → inventory | Purchased sale25 KG reduces120→95; consignment sale10 KG reduces50→40 | 079–082,120–123,338,342 |
| Sales → customer account | 375+200 sales create575 receivable;100 collection leaves475 | 085,092,217,341 |
| Finance → balances | Producer1,200−200+175 settlement=1,175 payable; cash1,000+100−200=900 | 099,130–145,220,341 |
| Transfers/adjustments → inventory | 6 KG transfer gives89/6; reversal95/0. +2 adjustment97; reversal95 | 173–190 |
| Business → reports | All13 reports filtered; dates2026-10-04 and sale totals575;26 reportExports validated | 191–232 |
| Business → audit | Synthetic stock, treasury and user actions visible; Today filter executed | 233–235 |

Business operations were performed through normal installed-app UI; API was restricted to bootstrap and independent investigation/verification.

## Reports, exports and support

Every one of13 report screens opened with default/filter/result evidence. All13 CSV and13 PDF exports validated (nonempty CSV structure / PDF signature). Business date2026-10-04 rendered as a business date in UI/export evidence (RR19-N01 representative check). Native support JSON exported, parsed and checked for obvious sensitive fields/token/password/private-key signals; exports/support-e2e.json, SHA256 322e2fa5b6b5986ab1c62c1ecca6524e77b102225edbd3f932ff713c13b7dcb3. This is a targeted obvious-secret check, not a formal security audit.

## Outage/recovery and desktop restart

Only verified campaign Java PID26696 stopped, PostgreSQL and RR-19 remained available. Desktop remained open; understandable server-unreachable message, navigation recoverable; stable25-second sample without visible retry storm. Same certified backend restarted with health/readinessUP and V59. Diagnostics and customers/inventory recovered.

Normal desktop shutdown left zero installed processes. Relaunch with explicit18090 override shows LOGIN_SCREEN, remembered organization/username, blank password, fresh login required. Source LoginPage explicitly remembers identity only; AuthContext token is in-memory and initializes null. Behavior matches design and is not a defect. Required-password validation and fresh login passed; dashboard575sales/1,200receipts/100collection/200payment, inventory95/40 and customer/diagnostics persistence captured339–344.

## Findings and remediation queue

Confirmed product defects: 7; BLOCKER0, HIGH0, MEDIUM3, LOW4. All reproducible and documented with steps/expected/actual/PNG/logs/impact in DEFECTS.md.

- E2E-001 — Active customer and producer display warnings that they cannot be used — MEDIUM
- E2E-002 — Saved product images render as broken images in the installed desktop — MEDIUM
- E2E-003 — Consignment policy rejection exposes raw technical enum text — LOW
- E2E-004 — Consignment form causes whole-page horizontal overflow — MEDIUM
- E2E-005 — Raw enum values in Turkish reports — LOW
- E2E-006 — Internal Java enum exception exposed by CSV validation — LOW
- E2E-007 — Untranslated deployment errors in provider account forms — LOW

Resolved setup HTTPS/CORS/startup issues, absent provider encryption/payment configuration, role exclusions and model usage interruption are not counted as product defects. No fixes made during campaign.

## Limitations and cleanup

- Normal organization-admin role excludes platform SUPER_ADMIN screens
- Provider account encryption and local payment configuration absent
- Provider-derived query/cancellation states blocked; providers never certified
- Only customer CSV import completed; other five import types opened but not imported
- Legacy treasury component is not wired; dead route suspected only
- Screenshot count includes preserved excluded setup captures and investigation captures; coverage credits validated runtime journal only
- Outage retry observation covers 25 seconds and socket samples, not a complete packet trace

Cleanup evidence: logs/cleanup-verification.json (updated after normal shutdown/per-user uninstall). Post-uninstall residue classified INTENTIONAL_USER_DATA_RETENTION: installer nsis.deleteAppDataOnUninstall=false. Current-user installation directory, executable, HKCU product/uninstall registration and shortcuts removed; zero desktop processes. Relevant native/WOW6432Node HKLM product/uninstall state and Program Files absence match baseline. Evidence and preserved RR-19 user data remain untouched. ONLY container halerp-e2e-visual-20261004 was manually stopped from ASUS after desktop evidence was safe; HALERPTest independently verified port60635 closed. Docker CLI is unavailable in HALERPTest. E2E backend PID18884 stopped; port18090 closed; RR-19 PID28568 listener preserved.

Exact evidence root: C:\Users\HALERPTest\HALERP-E2E-Evidence\

E2E_FUNCTIONAL_ACCEPTANCE = PASS_WITH_FINDINGS

E2E_VISUAL_SCREEN_ACCEPTANCE = PASS_WITH_FINDINGS

CONFIRMED_PRODUCT_DEFECTS = 7

PROVIDER_CERTIFICATION = NOT_PERFORMED

PRODUCTION_RELEASE_GATE = NOT_READY

## Cleanup verification

{
  "atUtc": "2026-10-04T18:43:13.1569680Z",
  "status": "COMPLETE",
  "desktopShutdown": "PASS",
  "installedDesktopProcesses": 0,
  "currentUserUninstall": "PASS",
  "scope": "CURRENT_USER_ONLY",
  "noElevationAccepted": "USER_CONFIRMED",
  "currentUserInstallDirectoryRemoved": true,
  "hkcuProductRemoved": true,
  "hkcuUninstallRemoved": true,
  "shortcutsRemoved": true,
  "retainedDataClassification": "INTENTIONAL_USER_DATA_RETENTION",
  "retentionDesign": "nsis.deleteAppDataOnUninstall=false",
  "machineProductStateUnchanged": true,
  "backendStop": "PASS",
  "backendStoppedPid": 18884,
  "backendPort18090Closed": true,
  "postgresStop": "PASS_USER_ASSISTED",
  "container": "halerp-e2e-visual-20261004",
  "containerStopEvidence": "User confirmed named container stopped in ASUS Docker session; HALERPTest independently verified no60635 listener and connection refused",
  "postgresPort60635Closed": true,
  "rr19ListenerPreserved": true,
  "rr19Pid": [
    28568
  ],
  "unrelatedContainers": "USER_CONFIRMED_UNTOUCHED",
  "repositoryReportWritten": true,
  "evidencePreserved": true,
  "manualFollowupsRequired": []
}

