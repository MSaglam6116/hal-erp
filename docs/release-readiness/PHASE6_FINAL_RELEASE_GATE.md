# Phase 6A — Final Release Gate Preparation

## Decision

- **OFFLINE_SYNTHETIC_UAT = PASS**
- **PRODUCTION_RELEASE_GATE = NOT_READY**
- **BUILD_DEPENDENCY_ADVISORY_GATE = ACCEPTED_TEMPORARY_EXCEPTION** — [GHSA-ch52-4w7c-c8xp approved exception](../release/SECURITY_EXCEPTION_GHSA_CH52_4W7C_C8XP.md), explicitly approved under HAL ERP Release Owner on 2026-10-04; review due 2026-11-03; maximum expiration 2027-01-02 or earlier upon invalidation. One HIGH advisory remains open. This accepts only the documented packaging-dependency policy blocker; production readiness and the existing RR gate inventory are unchanged.
- **PHASE6A = PASS_LOCAL / FINAL EXTERNAL GATES DEFERRED**
- **DOCKER_RUNTIME_MEGA_VALIDATION = PASS** (2026-10-01; 16/16 tests)
- **BROADER_IMPORT_RECOVERY_RUNTIME = PASS** (2026-10-01; 3/3 focused PostgreSQL tests)
- **BACKUP_RESTORE_RUNTIME = BLOCKED_BY_ENVIRONMENT** (normal PowerShell policy is Restricted)
- **POSTGRESQL_DISPOSABLE_RESTORE_INFRASTRUCTURE = PASS** (2026-10-01; raw drill 1/1; production scripts not certified)
- **LOCAL_DEPLOYMENT_RUNTIME = PASS** (2026-10-01; packaged prod backend and Windows desktop build/package)
- **DEPLOYMENT_RUNTIME_VERIFICATION = DEPLOYMENT_CONFIGURATION_REQUIRED** (2026-10-02; RR19-D01 remediated and verified in the installed archive; disposable pilot storage/restart/outage and normal per-user install/uninstall passed; clean-profile desktop acceptance and real configuration remain open)
- **RR19_D01 = CLOSED** (2026-10-02; renderer integration, 11 focused tests, typecheck, production build, NSIS package and installed artifact inspection passed; interactive Diagnostics/export not credited)
- **RR19_INSTALLATION_VERIFICATION = DEPLOYMENT_CONFIGURATION_REQUIRED** (2026-10-02; partial PASS_RUNTIME recorded separately; RR-19 is not closed)
- **BACKEND_FINAL_SYNTHETIC_UAT = PASS** (2026-10-01; packaged prod HTTP cross-domain workflow and restart; 35 PASS_RUNTIME and one EXPECTED_PROVIDER_BOUNDARY)
- **FINAL_SYNTHETIC_UAT = PARTIAL_PASS** (RR-20 prerequisite gates remain open; clean pilot desktop checks not run)

The original offline result proves the 63 scenarios in `PHASE6_SYNTHETIC_UAT.md`; that matrix remains a historical offline checkpoint. The subsequent complete Docker run proves RR-01 through RR-06 and the existing import completion/idempotency scenario. The focused broader import run below proves RR-21 using synthetic customer imports. Live data, restore, provider, regulatory, business decisions, deployment, and final production smoke evidence remain mandatory.

## Release gate summary

| Status | Count | Meaning |
|---|---:|---|
| PASS_RUNTIME | 7 | RR-01 through RR-06 and RR-21 passed on disposable PostgreSQL 17.11 |
| DEFERRED_RUNTIME | 2 | RR-19 real configuration/clean-profile acceptance and RR-20 final post-gate smoke remain required |
| DEFERRED_LIVE_DATA | 3 | Authorized read-only historical scan has not occurred |
| BLOCKED_BY_ENVIRONMENT | 2 | Normal Restricted PowerShell policy blocks fake harness and real production-script restore gates |
| DEFERRED_PROVIDER | 5 | Provider documentation/sandbox/transport evidence is absent |
| DEFERRED_REGULATORY | 1 | Authoritative HKS legal/regulatory validation is absent |
| BUSINESS_DECISION_REQUIRED | 1 | Product/compliance owners have not approved the grouped policy items |
| **TOTAL** | **21** | 7 passed runtime gates and 14 unresolved production blockers |

The authoritative row-level inventory is `PHASE6_RELEASE_GATE.csv`. RR-17 carries forward the Phase 5A total of **65 unresolved transport blockers**. Phase 5A's 86 certification items and historical statuses are unchanged.

## Mandatory gate groups

- Runtime passed: RR-01 through RR-06, RR-21.
- Runtime deferred: RR-19, RR-20.
- RR19-D01 closed: documented Desktop Diagnostics/support export now integrated; real deployment configuration and clean-profile desktop acceptance remain unverified.
- Live data: RR-07 through RR-09.
- Environment-blocked backup/restore runtime evidence: RR-10, RR-11.
- Provider: RR-12, RR-13, RR-14, RR-16, RR-17.
- Regulatory: RR-15.
- Business decisions: RR-18 (including the two Phase 5A `BUSINESS_DECISION_REQUIRED` certification rows and applicable owner-policy questions).

## Docker runtime execution evidence

Executed from `backend` on 2026-10-01 after the focused migration suite passed 8/8:

```text
mvn -Dtest=PostgreSQLMigrationRuntimeValidationTests,ProducerSettlementRecalculateConcurrencyPostgresTests,EInvoiceSaleIssuanceReservationPostgresTests,EInvoiceArchiveCancellationPostgresTests,BranchLockOrderPostgresTests,ImportLifecyclePostgresTests,TestDatabaseIsolationSpringBootTests test
```

| Scope | Tests | Result |
|---|---:|---|
| Migration/schema | 8 | PASS_RUNTIME; clean V1–V59, V53–V59 upgrade, V54–V59 contracts, Flyway validate, V59 boundaries |
| Concurrency/locking | 6 | PASS_RUNTIME; B05, B11, B14, S13-C1 |
| Import completion/idempotency | 1 | PASS_RUNTIME for existing prepared scope only |
| Database isolation | 1 | PASS_RUNTIME; active test profile and disposable Testcontainers database |
| **TOTAL** | **16** | **16 passed; 0 failures; 0 errors; 0 skipped** |

V59 counters 1, 999999, and 1000000 produced `HAL-SIP-000001`, `HAL-SIP-999999`, and `HAL-SIP-1000000`. The V53 reference `HAL-SIP-000041` remained unchanged after upgrade.

Isolation evidence: the Spring database container was `5148855feb0a12963149b0645223f8ef0d5b1faa34f7b11cc353c834ecfff7aa`, image `postgres:17-alpine`, mapped PostgreSQL port 61561. Migration tests used separate disposable clean/upgrade databases. The test-only environment processor supplied both Spring and Flyway connections and retained fail-closed sentinels; provider transports stayed off. No external database, provider, or live-data calls occurred. Testcontainers cleanup left no containers in `docker ps -a`.

At that complete-run checkpoint, RR-21 stayed **DEFERRED_RUNTIME**: the single transactional import test proved completion response materialization and completed-batch idempotency, without proving chunk recovery, same-batch resume after failure, or committed transaction boundaries. The focused run below now supplies that missing evidence. No prepared PostgreSQL business E2E class was selected beyond the explicit release-runtime inventory.

Unresolved gates now total **14**: 2 deferred runtime, 3 live-data, 2 environment-blocked backup/restore script gates, 5 provider, 1 regulatory, and 1 business decision. Backup/restore remains an unresolved runtime workstream alongside deployment and smoke/UAT; the separate raw infrastructure PASS closes no production-script gate. No external gate was closed by these synthetic tests.

## Broader import recovery runtime evidence

Executed from `backend` on 2026-10-01:

```text
mvn -Dtest=ImportLifecyclePostgresTests,ImportRecoveryPostgresTests test
```

| Class / scenario | Tests | Result |
|---|---:|---|
| ImportLifecyclePostgresTests — existing completion materialization and completed-batch idempotency | 1 | PASS_RUNTIME |
| ImportRecoveryPostgresTests.failedBatchResumesCommittedChunksAndReconcilesProgressWithoutDuplicates | 1 | PASS_RUNTIME |
| ImportRecoveryPostgresTests.interruptedImportingBatchResumesCommittedChunksAndReconcilesProgressWithoutDuplicates | 1 | PASS_RUNTIME |
| **TOTAL** | **3** | **3 passed; 0 failures; 0 errors; 0 skipped** |

Current source contract: upload persists an `UPLOADED` batch and staged rows, then validation produces `READY` when every row is resolved, otherwise `VALIDATED`. These fixtures use 205 valid synthetic `CUSTOMER` rows and reach `READY`. `ImportLifecycleService.begin` commits `READY`/`FAILED` → `IMPORTING`, accepts an interrupted `IMPORTING` batch without replacing its UUID, and short-circuits `COMPLETED`. Each `ImportChunkService.processNext` locks that batch and processes up to 100 rows whose `imported_at` is null and result is `VALID`, `MATCHED_EXISTING`, or `SKIPPED`, in row-number order. Its `REQUIRES_NEW` transaction commits domain writes, row result/identity/timestamp, audit writes, and recomputed batch counters together. There is no separate persisted chunk ledger; row markers are the resume cursor. Imported progress counts `IMPORTED`; skipped progress counts `SKIPPED` and `MATCHED_EXISTING`.

Coordinator errors roll back only the current chunk, then `ImportLifecycleService.fail` uses a separate `REQUIRES_NEW` transaction to reconcile counters from persisted row results and mark `FAILED`. An interruption before this failure handling leaves `IMPORTING`. Both states resume through `confirm` on the same persisted batch. Completion recomputes progress, records `COMPLETED` and its timestamp, and returns a materialized response. Further confirm/begin/complete calls are idempotent; processing a completed batch returns zero.

Both new tests have no enclosing test transaction and use real upload, validation, coordinator, lifecycle, chunk, customer, repository, and audit services. A test-only customer-service spy calls the real create/flush before injecting one deterministic exception at the second customer in chunk two; it supplies no fake domain success. No sleeps or production changes were needed.

- **Committed chunk:** 100 customers and row markers are visible on an independent JDBC connection, with progress 100 and 105 rows still unmaterialized. The chunk survives deliberate rollback of its caller's outer transaction, proving the independent `REQUIRES_NEW` commit.
- **Partial failure / isolation:** the failing transaction sees 102 customers after actual writes; another connection with a different PostgreSQL backend PID still sees only the 100 committed customers and original row markers. After rollback, only those 100 customers and 100 create audits remain; no failed-chunk writes leak.
- **Progress reconciliation:** a deliberately stale test-fixture header is committed with imported count zero. Coordinator failure restores 100 from row truth for `FAILED`; interrupted `IMPORTING` preserves the stale header until resumed chunks recompute progress. Both recover to 205, using row markers rather than header counts as the cursor.
- **Same batch / no duplicates:** each fixture retains one batch UUID, all 205 original row UUIDs and row numbers, and the first 100 imported entity UUIDs/timestamps. Completion has exactly 205 customers, 205 processed rows, 205 distinct imported entity UUIDs, and 205 matching row-to-customer identity/name/organization links. No additional business source mapping exists for customer imports; opening-ledger and opening-inventory import types were not exercised here.
- **Completion / retry:** both states reach `COMPLETED` with progress 205 imported and zero skipped, correct actor/response materialization, and one completion audit. Subsequent confirm/complete/begin/process calls preserve persisted identities, timestamps, counts, and the single completion audit.

Isolation evidence: Docker container `72a9c6d8c400`, image `postgres:17-alpine`, mapped PostgreSQL port 57728, PostgreSQL 17.11. Spring activated `test`; the existing fail-closed environment processor supplied the disposable datasource and Flyway connection. Flyway applied V1–V59 and validated all 59 migrations. The new tests also assert the isolation marker/database identity and disabled e-document/HKS transport, dispatch, and scheduling flags. External DB calls, provider calls, and live data: **NONE**. Testcontainers cleanup was verified with `docker ps -a`.

RR-21 is now **PASS_RUNTIME** for the shared chunk/recovery lifecycle proven with these synthetic customer fixtures. This does not claim coverage of every import type, every match/skip decision, live customer imports, or production smoke/UAT. Phase 1 and Phase 2 remain **PASS_RUNTIME** from the previous campaign; their suites were not rerun for this test-only task.

## Backup/restore runtime evidence

`node scripts/tests/backupRestoreContract.test.cjs` passed **12/12**. Without the runner's pre-existing process-level policy override, normal PowerShell reports **Restricted** and refuses the fake `.ps1` harness before execution: **0 passed / 0 failed; all 12 cases unexecuted**. An initial plain invocation inadvertently inherited `Bypass` and returned 4/8; it is excluded from runtime credit. A reproduced test-only native-stderr capture issue was corrected, and the harness now refuses inherited process-level Bypass. Neither security policy nor production backup/restore scripts were changed; the full corrected harness is still blocked. Older explicit schema syntax, safety-backup retention skip, protected input, and failure phases retain source evidence only.

The separately authorized raw drill ran `mvn -Dtest=PostgreSQLDisposableRestoreInfrastructureTests test` from `backend`: **1 passed; 0 failures; 0 errors; 0 skipped**. Fresh container `halerp-restore-drill-b044665ff8a140c89bb5efe04b092008` / ID `fad207df5928e888c95418799e8fd3858d1e9ebc8de230e1ff29a4c4057599bd` used `postgres:17-alpine`, PostgreSQL **17.11**, loopback-only port **32769**, generated synthetic credentials, and tmpfs storage without host bind mounts. The unique database was `halerp_restore_drill_b044665ff8a140c89bb5efe04b092008`; every connection derived from that container.

Flyway applied/validated all 59 current migrations before backup and validated the restored V59 history afterward. Actual container-local PostgreSQL 17 tools performed dump → synthetic mutation → one drop/create → restore. Original counts (1 organization / 1 company / 2 branches), fixed UUIDs/codes, a test-only production-function reference probe, ordered data/history digests, and sequence state matched the backup fingerprint afterward. Mutations disappeared, foreign-key enforcement rejected an invalid deletion with SQLSTATE 23503, and the restored reference function generated `HAL-SIP-000002` after the preserved `HAL-SIP-000001`. The 549898-byte archive passed list/SHA-256 validation and remained unchanged; its separately labelled raw manifest is not production-script metadata. No second or rollback restore was attempted. Testcontainers removed the container and temporary data/archives; final `docker ps -a` was empty.

See `PHASE4_BACKUP_RESTORE_VALIDATION.md` for exact success-path evidence and safety distinctions. **RR-10 and RR-11 remain BLOCKED_BY_ENVIRONMENT**: the raw infrastructure drill cannot prove production script preflight, protection-handle lifetime, nested safety backup, ordinary retention, or phase-error behavior. Production scripts did not execute against real PostgreSQL. No persistent/external DB, customer data, or provider was accessed. Deployment, smoke/UAT, and all other gates are unchanged.

## Deployment runtime evidence

The repository deploys a Spring Boot executable JAR and a separate Windows Electron/NSIS desktop installer. No Dockerfile, compose deployment, or backend service launcher was found. Docker was used only for fresh synthetic PostgreSQL infrastructure. The following commands built the current artifacts without running any broad test suite:

```text
backend: .\mvnw.cmd clean package -DskipTests
desktop: npm.cmd ci
desktop: npm.cmd run package:win
runtime: java -jar backend-0.1.0.jar
```

Java **21.0.12** and Maven **3.9.16** produced `backend/target/backend-0.1.0.jar`, **62865229 bytes**, SHA-256 `79b3e5e5f6c9baabc561ffa6760428258bcebaa1482531353ff9c8bcaef5c87d`. Compilation included application and test sources; tests were skipped. The executable contains the application, production configuration, and V59 migration; test database bootstrap/guard classes are absent from the production artifact as expected.

The temporary input matrix classified 76 current environment placeholders for the selected offline deployment: 10 `REQUIRED_FOR_LOCAL_DEPLOYMENT`, 30 `OPTIONAL_WITH_SAFE_DEFAULT`, 5 `EXTERNAL_PROVIDER_REQUIRED` only if those integrations are enabled, 1 `PRODUCTION_SECRET_REQUIRED`, and 30 `NOT_REQUIRED_FOR_OFFLINE_RUNTIME`. The required local inputs include `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `PRODUCT_MEDIA_DIRECTORY`, `SUBSCRIPTION_RECEIPT_DIRECTORY`, `HALERP_CORS_ALLOWED_ORIGINS`, and the four platform administrator identity/password inputs needed by the explicitly enabled initializer. `JWT_SECRET` was safely generated for this disposable run; real secret management remains operator-owned. No value from an existing credential file or application environment was read.

Both Spring and Flyway used the production profile's explicit disposable datasource. Java was launched from a new temporary working directory with a constructed environment, so the optional relative developer `.env` imports had no files to load. Media, receipts, rolling logs, and HTTP binding were confined to synthetic directories/loopback. JVM timezone was `Europe/Istanbul`, CORS allowed only `halerp://app`, tenant bootstrap/operator provisioning runners were disabled, and the supported platform administrator initializer was enabled with generated synthetic credentials. E-document transport, HKS transport, HKS write dispatch, and HKS scheduling were explicitly disabled through their existing switches. No SMTP/SMS/webhook/AI startup transport was found on the inspected deployment surfaces.

| Local runtime check | Evidence / result |
|---|---|
| Disposable PostgreSQL | `postgres:17-alpine`, PostgreSQL 17.11; fresh container `halerp-deployment-eaa9804e1ba748a1978de4d5621862e0`, ID `f6edc2e96641dff2cb43449052655a841f2f4ddc0757121e92d577244545aef0`; database `halerp_deployment_eaa9804e1ba748a1978de4d5621862e0`; host 127.0.0.1 port 56588; tmpfs data and no host bind mounts |
| Packaged clean startup | Real `java -jar`, active `prod` profile, successful application context, all 59 migrations applied to the empty disposable database, final schema 59, and Hibernate validation/JPA initialization succeeded |
| Health/protection/CORS | HTTP on 127.0.0.1 port 56589; `/actuator/health`, `/actuator/health/liveness`, and `/actuator/health/readiness` returned UP without component details; unauthenticated `/api/auth/me` returned 401; desktop-origin preflight succeeded |
| Synthetic provisioning | Platform login and current catalog/product/price/activation APIs followed by `/api/platform/organizations` created one synthetic organization/company/branch/admin through the audited service path; no direct fixture inserts or real identifiers |
| Tenant authentication/isolation | Tenant login and `/api/auth/me` succeeded; a foreign organization customer request returned 403 |
| Persistence/reference/audit | Customer created by HTTP and read by a separate request retained UUID `05c2add6-5cac-4d6e-acc9-0ed727362630` and `MUS-000001`; one CREATE audit was visible; diagnostics reported prod, database UP, schema 59; rolling log file existed |
| Application restart | Same JAR/configuration and same disposable DB started again; Flyway reported current version 59 and no migration necessary; history checksum digest unchanged, login/customer read succeeded, and platform-user/organization/company/branch/admin/customer counts all remained one |
| Negative startup/no fallback | Separate fresh container `halerp-deployment-3f0a32066a9843058f16abf106a0971a`, ID `e986be7da378c39d36277662c799323e12ae1c108baffa221b2e9634d4fe8a39`, database `halerp_deployment_3f0a32066a9843058f16abf106a0971a`, loopback port 55576; incorrect generated password produced SQLSTATE 28P01 and exit 1 before startup; that PostgreSQL server logged the expected synthetic user/database authentication failure; zero application tables were created |
| Provider/network evidence | Existing transports/scheduling disabled, no provider accounts or operations created; TCP snapshots for owned Java processes showed only loopback connections. This is configuration, logs, and sampled connection evidence, not packet capture or firewall-enforced isolation |
| Desktop build/package | Node 24.19.0 / npm 11.17.0; TypeScript compile and electron-vite production main/preload/renderer builds passed; Electron 44.0.0 and electron-builder 26.15.3 produced Windows x64 NSIS installer `desktop/release/HAL ERP Setup 0.1.0.exe`, 111049055 bytes, SHA-256 `fc17eca6a105b9ed32cf17c7b09b81f6ff85bdac01e07f5dc6756f798cb69555` |
| Desktop security/configuration | Actual app.asar main matches build output: contextIsolation/sandbox/webSecurity true, nodeIntegration false, window/navigation/path/CSP restrictions retained; authentication source keeps tokens in memory. Compiled packaged configuration resolver accepted the local backend target through environment and synthetic userData file, rejected remote HTTP/query inputs; resolver used an Electron app stub, not an interactive GUI |
| Artifact hygiene | Application-owned backend classes/resources and all six packaged desktop files scanned for high-risk embedded credentials/endpoints/private keys and secret-like files; zero findings; no secret contents printed |
| Cleanup | All owned Java processes stopped and all campaign PostgreSQL containers removed; no campaign volume/network remains; only synthetic temporary files removed; generated JAR and desktop artifacts retained |

**DESKTOP_BUILD_RUNTIME = PASS**; **PACKAGED_DESKTOP_INTERACTIVE_RUNTIME = NOT_RUN**. The installer is unsigned (`NotSigned`); no signing credential was used. Service supervision/installation, real hostname/TLS certificate and proxy trust, storage ACLs, approved secret injection and developer-import policy, backup scheduling/topology, signing/distribution, and deployed timezone behavior remain **DEPLOYMENT_CONFIGURATION_REQUIRED**. No midnight/timezone acceptance or final smoke/UAT was performed. Application restart proved persistence, not a Windows service manager's graceful shutdown contract.

Temporary Node helper issues were classified **TEST_HARNESS** and corrected without production changes: the health response includes a groups list; authentication failure does not guarantee the successful-connection JDBC log line; PostgreSQL container logs require stderr capture; Windows ASAR paths require native separator handling. Only the affected helper scope was rerun after the later corrections. No new deployment defect was demonstrated.

**RR-19 remains DEFERRED_RUNTIME**, because its existing required evidence includes actual production values, TLS/proxy, storage, backup, signing, and topology. The local artifact/runtime proof supplies part of that evidence without replacing the gate with a narrower one. Counts remain **7 PASS_RUNTIME / 14 unresolved**: 2 deferred runtime (RR-19/RR-20), 2 environment-blocked backup/restore script gates, 3 live-data, 5 provider, 1 regulatory, and 1 business decision. **PRODUCTION_RELEASE_GATE = NOT_READY**. All previously verified areas and external gates are unchanged.

## RR-19 actual installation campaign: stopped at preflight

This 2026-10-01 checkpoint supersedes the historical RR-19 status above. **No new backend, desktop GUI, service, storage, timezone, or database-outage runtime PASS is claimed.** The campaign stopped when a source/packaged-artifact inspection established a **NEW_DEPLOYMENT_DEFECT**, as required by the task's stop rule. RR-20 was not begun. Historical local deployment and backend UAT PASS evidence remains valid for its recorded scopes.

**Recovery-state qualification (2026-10-01 20:36 UTC):** after the interrupted turn, the workspace contained later changes to desktop `App.tsx` and `SupportPage.tsx`, plus untracked `SupportDiagnosticsPage.tsx`, `diagnostics.ts`, and `supportDiagnostics.test.cjs`. These were not made by this installation campaign and were preserved without modification or validation. The original clean-source inspection below is a preflight snapshot, not a claim that the later source still lacks Diagnostics. The installer, JAR and companion ASAR hashes/timestamps remain exactly the recorded values; no new package or installed runtime evidence validates the later source. The workspace is now dirty, so no rebuild or installation was resumed. RR19-D01 remains open against the unchanged packaged evidence. The persisted production-configuration test report records 3/3 passed; it was not rerun during recovery.

### Exact acceptance contract and scope

RR-19's unchanged CSV requirement is **Verify production values TLS proxy timezone CORS secrets storage logging backup signing and topology**. Its owner is **Operations security and release engineering**. Its existing required action is to supply and verify approved TLS/proxy, secret injection, storage ACLs, service installation, backup topology and signing, then complete the environment-specific deployment checklist. Neither a successful installer build nor a loopback deployment satisfies that complete contract.

The current `docs/production/INSTALLATION.md` additionally describes the authenticated Desktop Diagnostics page. `docs/production/SUPPORT.md` explicitly directs operators to **Destek → Bağlantı ve Tanılama** to copy/export safe JSON containing versions, target, connection/database/schema/profile/time/runtime/context details. `docs/production/RELEASE.md` requires Diagnostics versions and support export, plus install/uninstall on a clean pilot-like Windows account. These are explicit current deployment requirements, not capabilities inferred from the task prompt.

Locally verifiable work includes packaged prod startup against disposable PostgreSQL, loopback connectivity/CORS, configured filesystem writes, sampled logs/secrets, application restart, database outage/recovery, and actual installer/desktop checks when an interactive session permits them. Real hosted topology, approved service supervision/identity, domain/certificate, ingress/proxy trust, storage ACLs, backup destination/schedule and signing require deployment owners. Choosing unspecified service wrapper, proxy, secret custody and off-host storage requires accountable owner decisions. RR-19 does not authorize final RR-20 smoke, provider certification, live-data reconciliation, real fiscal traffic, security-policy changes, or automatic production remediation.

### New deployment defect: RR19-D01

- **Surface:** documented authenticated Desktop Diagnostics and support JSON export.
- **Expected:** packaged desktop exposes the documented connection/diagnostics screen and calls the safe backend diagnostics/support export functionality.
- **Actual at clean preflight:** `desktop/src/renderer/App.tsx` registered only `support` and `support/faq` support routes; `navigation.ts` offered only the contact support page. `SupportPage.tsx` exposed telephone/email/FAQ, without Diagnostics or JSON export. The unchanged packaged renderer has no diagnostics endpoint reference, diagnostics label, `backendVersion`/`schemaVersion`/`databaseStatus` fields, `exportSupportInfo` call, or `desktop.version` call.
- **Packaged evidence:** companion `desktop/release/win-unpacked/resources/app.asar` contains one renderer script, `out/renderer/assets/index-BSGOVDkV.js`, which exactly matches the current build output. Main and preload also exactly match their build outputs. The archive is 2097639 bytes, SHA-256 `7730206f8d303bf5236040b0a5e218abeefaf3d4091ee511b565add06fee6966`.
- **Smallest supported root cause:** missing renderer route/page and integration calls. Main's `support:export` handler and preload's `exportSupportInfo` bridge are present; the backend has `DiagnosticsController`. A backend absence, IPC failure, installer crash, or GUI runtime failure was not demonstrated.
- **Evidence limit:** the companion packaging archive was inspected, not an installed application or extracted installer payload. Clean preflight source and compiled/package payload agreed; later dirty source changes have no replacement artifact evidence. Installer execution, GUI visibility, login and export runtime were not tested.
- **Stage/impact:** installation preflight, before installer launch, disposable database creation, backend startup, or service installation. Persistent host changes **NONE**; DB touched **NO**. No production fix attempted.
- **Gate mapping:** exact issue classification **NEW_DEPLOYMENT_DEFECT**; CSV uses its existing supported **NEW_DEFECT** status. RR-19 remains a production blocker. There are still **7 PASS_RUNTIME / 14 unresolved** gates: one new defect, one deferred runtime, two environment-blocked script gates, three live-data, five provider, one regulatory and one business decision.

### Current baseline and artifacts

Initial `git status --short` was empty; branch `develop`, HEAD `f7e29fc`. Last five commits were `f7e29fc`, `227559a`, `68435c8`, `2a1dd9e`, `b075bfb`. Docker inventory was empty. Java 21.0.12; installed Maven and Maven wrapper 3.9.16; Node 24.19.0; npm 11.17.0; Docker Desktop 4.89.0 / Engine 29.7.2. The requested Maven wrapper version check initially failed with `Cannot index into a null array` / `Cannot start maven from wrapper` inside the sandbox. The approved normal-host retry from `backend` passed and reported Maven 3.9.16. No wrapper or security policy was changed. This resolved sandbox/tooling limitation is not a packaged application defect.

| Artifact | Bytes | SHA-256 | Last write UTC / provenance |
|---|---:|---|---|
| `backend/target/backend-0.1.0.jar` | 62865229 | `3d213eeeec7622787cabebd174a7aef7d4993dba614a793c23817baf3fb1e352` | 2026-10-01 10:11:52; current backend-UAT artifact, distinct from the earlier deployment-build digest |
| `desktop/release/HAL ERP Setup 0.1.0.exe` | 111049055 | `fc17eca6a105b9ed32cf17c7b09b81f6ff85bdac01e07f5dc6756f798cb69555` | 2026-10-01 09:47:34; matches prior production build/package evidence; Authenticode `NotSigned` |

Latest production-source commit is `b075bfb`; artifacts are present and subsequent to the production-source checkpoint. No rebuild was needed or attempted before the stop. Earlier recorded production paths compiled Java/test sources and TypeScript/main/preload/renderer before packaging; compilation was not replaced by a synthetic artifact. The NSIS contract is assisted installation with directory choice and shortcuts, `deleteAppDataOnUninstall=false`; files are `out/**/*` and `package.json`; no backend or PostgreSQL is installed by Electron.

### Deployment requirements matrix

`ALREADY_VERIFIED` below means historical evidence, not a new campaign runtime result. `NOT_RUN` means the mandatory defect stop prevented the check. Real deployment checks remain separate from local capability.

| Surface | Working classification | Current evidence / remaining contract |
|---|---|---|
| Desktop installer build/artifact | ALREADY_VERIFIED | Current unsigned x64 NSIS installer matches recorded digest; actual execution NOT_RUN |
| Backend artifact/runtime | ALREADY_VERIFIED | Current executable JAR; historical prod startup/health/V59/auth/restart PASS; this campaign NOT_RUN |
| PostgreSQL connectivity | ALREADY_VERIFIED | Historical disposable PostgreSQL 17.11 PASS; no database created or contacted here |
| Backend persistent-run model | BUSINESS_DECISION_REQUIRED | Separately managed JAR; normal hosting service manager/restart policy; approved Java-aware Windows wrapper unspecified |
| Backend service installation | REAL_ENVIRONMENT_REQUIRED | Operations must supply approved wrapper and deterministic install/remove procedure; NOT_RUN; no SCM-direct java service invented |
| Service identity | BUSINESS_DECISION_REQUIRED | Restricted OS account required; identity not selected |
| Runtime storage | LOCAL_RUNTIME_VERIFIABLE | Prod config requires product media and subscription receipt directories; logs configurable; multipart temporary files depend on servlet/JVM temp; NOT_RUN |
| Storage ACLs | REAL_ENVIRONMENT_REQUIRED | Approved service identity and restricted persistent directories required; empty campaign directories created with inherited permissions only; application writes and ACL inspection NOT_RUN after defect stop; no ACL changed |
| Secret injection | LOCAL_RUNTIME_VERIFIABLE | Required Spring environment placeholders, optional developer property-file imports; docs prohibit secrets in repo/bundle/installer/command line; synthetic injection historically passed |
| Secret custody/provenance | BUSINESS_DECISION_REQUIRED | Deployment system owns service environment/credentials; no OS vault or encrypted app credential store selected by this contract; no existing environment values read |
| TLS | REAL_ENVIRONMENT_REQUIRED | HTTPS required for remote desktop target; no real termination/certificate deployment verified; no certificate created |
| Reverse proxy/trusted forwarding | BUSINESS_DECISION_REQUIRED | TLS termination and trusted proxy/address topology required; no named proxy or supported proxy config found |
| Hostname/domain/DNS | REAL_ENVIRONMENT_REQUIRED | Approved remote HTTPS backend target/certificate identity required; actual name/DNS not supplied |
| Port/ingress/firewall | REAL_ENVIRONMENT_REQUIRED | Backend port configurable, default 8080; restricted ingress operator-owned; no listener started or firewall rule created |
| CORS / desktop-backend URL | ALREADY_VERIFIED | `halerp://app` exact origin; environment precedes userData config; HTTP allowed only on loopback; historical backend CORS and packaged resolver checks passed |
| Timezone | LOCAL_RUNTIME_VERIFIABLE | UTC clock/Instant diagnostics and Europe/Istanbul subscription business zone exist; deployment JVM/DB/API/audit coherence and midnight acceptance remain unverified here; host timezone unchanged |
| Backup topology | REAL_ENVIRONMENT_REQUIRED | PostgreSQL 17 operator tools, daily/pre-release backup, protected 14-day local retention and different-failure-domain copy plus product media required; owner destinations/account/schedule missing |
| Logs/rotation | ALREADY_VERIFIED | Prod daily/20 MB/30 day/1 GB policy and historical log creation; approved directory/readers and deployed redaction/rotation acceptance remain open |
| Code signing/distribution | REAL_ENVIRONMENT_REQUIRED | Artifact unsigned; organization signing required for production distribution; signing custody/distribution approval unresolved |
| Windows security response | LOCAL_RUNTIME_VERIFIABLE | Authenticode inspection only; SmartScreen/UAC/App Control response NOT_OBSERVED; no warning/security boundary bypassed |
| Installed desktop files/launch | LOCAL_RUNTIME_VERIFIABLE | NOT_RUN; no installation path or installed app exists from this campaign |
| Desktop Diagnostics / support export | LOCAL_RUNTIME_VERIFIABLE | NEW_DEPLOYMENT_DEFECT established by explicit docs and source/companion packaged renderer inspection |
| Desktop login/connectivity | LOCAL_RUNTIME_VERIFIABLE | NOT_RUN; historical backend login does not prove installed desktop login |
| Desktop security | ALREADY_VERIFIED | Packaged main matches built main; source specifies contextIsolation/sandbox/webSecurity true and nodeIntegration false plus navigation/window/CSP restrictions; installed runtime NOT_RUN |
| Configuration persistence | LOCAL_RUNTIME_VERIFIABLE | Environment/file target and retained userData documented; memory-only auth security contract; actual installed restart NOT_RUN |
| Startup/restart/outage | LOCAL_RUNTIME_VERIFIABLE | Historical backend application restart PASS; installed desktop/service restart and disposable DB outage/recovery NOT_RUN |
| Upgrade-in-place | LOCAL_RUNTIME_VERIFIABLE | Versioned installer/JAR updates, backup and prior compatible artifacts required; no prior compatible campaign artifact verified: NOT_TESTABLE_WITH_CURRENT_ARTIFACT_SET |
| Uninstall | LOCAL_RUNTIME_VERIFIABLE | Normal uninstaller, retain app-data by contract; NOT_RUN because installation never occurred |
| Auto-update / Electron-managed DB/backend | NOT_APPLICABLE | Explicitly absent from supported deployment model |

### Remaining owner-supplied configuration

These requirements were already open; no local preflight result closes them. All block full production acceptance. Items explicitly required by the pilot installation contract also block a real remotely hosted pilot; they do not prevent a disposable loopback experiment once RR19-D01 is resolved.

| Missing requirement | Classification / owner | Code readiness evidence | Blocks real pilot / production | Local verification possible |
|---|---|---|---|---|
| Approved hosted backend/PostgreSQL target, service wrapper, restart policy and install/remove procedure | BUSINESS_DECISION_REQUIRED / operations | Executable JAR works historically; wrapper-specific integration unverified | YES / YES | Manual process yes; selected service only after supplied |
| Service account and log/media/receipt directory ACLs | DEPLOYMENT_CONFIGURATION_REQUIRED / operations-security | Configurable filesystem paths; selected identity/permissions unverified | YES / YES | Temporary paths possible; real identity still needed |
| Managed datasource/JWT secret injection and optional property-file provenance policy | BUSINESS_DECISION_REQUIRED / operations-security | Required prod placeholders and prior synthetic injection PASS | YES / YES | Synthetic injection possible; real secret custody cannot be inferred |
| TLS termination, certificate identity/paths, HTTPS target and domain/DNS | DEPLOYMENT_CONFIGURATION_REQUIRED / hosting-security | Remote-HTTPS desktop URL validation exists; real TLS not verified | YES / YES | Loopback HTTP cannot certify remote TLS |
| Proxy choice, trusted forwarding policy and restricted ingress/firewall topology | BUSINESS_DECISION_REQUIRED / hosting-security | Separately managed HTTP backend; no supported proxy config selected | YES / YES | Selected configuration can later be validated; no technology invented |
| Deployed JVM/PostgreSQL/API/audit timezone coherence and midnight acceptance | DEPLOYMENT_CONFIGURATION_REQUIRED / operations and domain owner | UTC clock/Instant plus Europe/Istanbul business zone | YES / YES | Synthetic timestamps possible; NOT_RUN |
| Backup destinations, off-host media/archive copy, accounts, schedule and monitoring | DEPLOYMENT_CONFIGURATION_REQUIRED / operations | Documented topology and scripts; RR-10/RR-11 runtime unchanged | YES / YES | Topology inspection possible; production-script gates remain blocked |
| Approved log directory/readers and deployed rotation/redaction acceptance | DEPLOYMENT_CONFIGURATION_REQUIRED / operations-security | Bounded rolling policy exists | YES / YES | Synthetic runtime sampling possible; NOT_RUN |
| Organization signing identity/custody and approved distribution | DEPLOYMENT_CONFIGURATION_REQUIRED / release-security | Unsigned development package supported; production signing required | Pilot distribution decision / YES | Signature inspection yes; signing trust not verified |
| Previous compatible installer/JAR and upgrade/rollback acceptance | DEPLOYMENT_CONFIGURATION_REQUIRED / release-operations | Versioned manual update contract exists | New install NO; pilot update YES / update YES | Requires previous compatible artifact; do not fabricate one |

RR19-D01 additionally blocks the documented pilot Diagnostics/support acceptance: product/release owners must resolve the missing capability or explicitly adjudicate the current contract. No undocumented requirement was waived here. Installed GUI/security/UAC accessibility is **NOT_ASSESSED_AFTER_STOP**, not a demonstrated Windows limitation. Host preflight found no HAL ERP installed-program registration, default installation directory, shortcut, or running application, but the normal Electron `hal-erp-desktop` userData directory already existed; its contents were not read or changed. A clean pilot account was not established. Maven's sandbox path-resolution limitation was resolved by approved normal-host retries; it is not an outstanding application or environment blocker.

### Commands, checks and cleanup

Executed: clean status/branch/last-five log; Docker version/inventory; Java/Maven-wrapper/installed-Maven/Node/npm versions; scoped `rg` and `Get-Content` documentation/source/config inspections; normal installer-location existence/registration preflight without reading userData; artifact metadata, SHA-256 and Authenticode inspection; direct Node filesystem/ASAR inspection and `node backend/target/rr19-artifact-inspection.cjs`; `node scripts/tests/phase6ReleaseGate.test.cjs`; `mvn -Dtest=ProductionConfigurationSafetyTests test`; final Docker inventory and Git whitespace/stat/status checks. The Phase 6 contract passed and production configuration tests passed **3/3**, zero failures/errors/skips, without a database or Spring context startup. Maven initially failed inside the sandbox with an unwritable synthetic cache location, then passed on the approved normal-host retry. The temporary artifact helper used only filesystem/ASAR reads; initial PowerShell inline quoting, missing optional archive-tool path and ASAR native path-separator errors were **TEST_HARNESS**, corrected without production changes. The helper was removed afterward.

Empty campaign directories were created under `.runtime/rr19-20261001`: config, logs, storage/product-media, storage/subscription-receipts, backup-temp and runtime. They held no files, credentials or application data and were removed after checking the resolved deletion target remained inside the repository. No campaign backend process, container, service, installation, populated config, synthetic credentials, or certificate was created. No uninstall was necessary. Existing userData was left untouched. Persistent host changes remaining **NONE**. Final Docker inventory **EMPTY**. Production backend/desktop/provider code unchanged; migrations **NONE**; only this readiness document and RR-19's CSV row/current status changed. No database calls of any kind, provider calls, live customer data, security-policy changes, commit or push occurred. RR-10/RR-11, RR-20, historical reconciliation, provider/regulatory certification and RR-18 are unchanged. **PRODUCTION_RELEASE_GATE = NOT_READY**.

The preceding change-scope statement refers to this installation campaign. Final recovered workspace status additionally contains the five later desktop source/test changes listed above; they are not attributed to, reverted by, or certified by this campaign. Production desktop is therefore modified in the overall workspace, while campaign-authored production changes remain **NONE**. Production backend, provider code and migrations have no changes. Recovery checks repeated artifact hashes, Docker inventory, the Phase 6 document contract and Git whitespace/stat/status only.

## Final packaged synthetic business UAT evidence

The 2026-10-01 run built the real executable JAR with `backend\mvnw.cmd clean package -DskipTests`, then used direct `java -jar` under prod against a fresh tmpfs PostgreSQL 17.11 container. Real HTTP APIs performed audited two-tenant provisioning, authentication/isolation checks, master data, consignment receipt, lot inventory, Sale, customer collection/cash, producer settlement, native reports, audit, negative paths, and restart. Business writes were committed service transactions, independently observed through read-only container-local PostgreSQL connections. No test profile, mocked domain success, external datasource/provider credentials, tax ID, or live data was used.

Final evidence: **36 executed scenarios**, **35 PASS_RUNTIME**, **1 EXPECTED_PROVIDER_BOUNDARY**, **0 failures**, **0 errors**. Exact reconciliation: **100 kg inbound - 20 kg sold = 80 kg inventory**; **TRY 100 sale - TRY 40 collection = TRY 60 customer receivable**; cash **TRY 40**; producer settlement **100 gross - 10 commission = TRY 90 payable**, with no producer payment implied. One allocation/settlement claim, Sale/collection/payable effects, and treasury movement remained; repeated requests created no duplicates. Native operational, sales, product-sales, customer/producer balance, collection, and inventory operation reports matched. Six key business audits had authoritative tenant/branch/actor/entity/time and exact reference/state/financial metadata.

Packaged restart retained all business state and report values; Flyway remained 59 without reapplication; tenant counts and migration/business-audit ID digests were unchanged. Invalid quantity returned 400, insufficient 81 kg with 80 available returned 409 without completion effects, and invalid re-completion/recalculation returned 409. E-document routing returned the expected missing-account 400 before reservation/submission; HKS runtime dispatch/scheduling were false and local account/notification lists empty. Fiscal/provider/regulatory acceptance was not simulated.

See `PHASE6_SYNTHETIC_UAT.md` for the numbered 36-row runtime matrix, identities/artifact digest, transaction semantics, deferred capabilities, network sampling limits, and cleanup. Existing installer inspection found the versioned unsigned package; no clean pilot account, unattended GUI capability, install/uninstall, or interactive desktop Diagnostics was exercised. Three unexecuted capabilities are separately recorded, rather than counted as successful scenarios.

**RR-20 remains DEFERRED_RUNTIME**: its unchanged requirement is **Final production-like smoke after all mandatory gates**. No explicit interactive desktop requirement was invented from that CSV row; the broader production release runbook's clean pilot desktop checks remain unexecuted. The open prerequisite gates prevent full closure. **RR-10/RR-11 and RR-19 were not changed.** Counts remain **7 PASS_RUNTIME / 14 unresolved**: 2 deferred runtime, 2 environment-blocked backup/restore script gates, 3 live-data, 5 provider, 1 regulatory, and 1 business decision. **PRODUCTION_RELEASE_GATE = NOT_READY**.

Providers remained **CONFIGURATION_DISABLED / OBSERVED_NONE / FULL_NETWORK_PROOF_NOT_PERFORMED**; sampled Java TCP connections were loopback only. No new product defect was demonstrated; temporary helper issues were test harness only. Production backend/desktop/provider code and migrations unchanged; owned processes/containers and synthetic temporary files cleaned up; artifacts retained. No external DB, provider, live customer data, or persistent database was accessed.

## Deployment/configuration review

No values from credential files were read or printed.

| Surface | Static result | Evidence / remaining action |
|---|---|---|
| Production profile | READY_STATICALLY | `application-prod.yaml` requires datasource, media, CORS, and JWT inputs rather than shipping production secrets |
| Datasource | NEEDS_OPERATOR_CONFIGURATION | Supply isolated PostgreSQL 17 URL/user/password/schema and prove connectivity; no current environment value was read |
| Flyway startup | READY_STATICALLY | Enabled, validate-on-migrate, clean-disabled, baseline disabled, schema explicit; RR-01/RR-02 passed on disposable PostgreSQL; deployed configuration verification remains RR-19 |
| Hibernate schema policy | READY_STATICALLY | `ddl-auto: validate`; no schema generation fallback |
| Timezone/business day | NEEDS_RUNTIME_VERIFICATION | JVM, PostgreSQL session, and desktop behavior around Europe/Istanbul midnight remains S10-R6/S11-Q3 evidence |
| Proxy/forwarded address | NEEDS_OPERATOR_CONFIGURATION | Deployment topology and trusted forwarded-header policy remain S1-Q5; local limiter is not a WAF |
| TLS | NEEDS_OPERATOR_CONFIGURATION | Remote desktop targets require HTTPS; certificate/termination and backend ingress must be verified in deployment |
| CORS | NEEDS_OPERATOR_CONFIGURATION | Production requires an exact allow-list; documented desktop origin is `halerp://app`, never wildcard/null |
| Secret injection | NEEDS_OPERATOR_CONFIGURATION | Required secrets are environment/deployment-owned; stale local `.env` eligibility remains S11-R4 operator risk |
| E-document transport | NEEDS_PROVIDER_CONFIGURATION | Defaults off; may not be enabled before RR-12/RR-13/RR-17 |
| HKS transport | NEEDS_PROVIDER_CONFIGURATION | Read transport, write dispatch, and scheduling default off; RR-14 through RR-17 block enablement |
| Logging/redaction | READY_STATICALLY | Bounded rolling logs and support guidance prohibit credentials/tokens/payloads; deployment sampling remains RR-19 |
| Backup schedule | NEEDS_OPERATOR_CONFIGURATION | Protected directory, service identity, schedule, monitoring, and separate failure-domain copy are operator-owned |
| Backup retention | READY_STATICALLY | Ordinary retention remains configurable with documented 14-day default; restore safety backup skips it narrowly |
| Restore runbook | NEEDS_RUNTIME_VERIFICATION | Explicit expected schema and pre-destructive integrity contract exist; RR-10/RR-11 remain open |
| Desktop API base URL | READY_STATICALLY | Environment/file config rejects credentials/query/fragment and requires HTTPS except loopback development |
| Electron navigation/external links | READY_STATICALLY | `contextIsolation`, sandbox, and `webSecurity` are on; windows are denied and navigation is origin-restricted |
| Signing/update | NEEDS_OPERATOR_CONFIGURATION | Versioned installer exists; no auto-update is enabled; signing/distribution procedure requires release operations |

## Release-relevant risk/question triage

This is triage, not closure or accepted-risk approval.

| Register cluster | Triage | Release handling |
|---|---|---|
| PostgreSQL migration and lock/runtime outcomes | PASS_RUNTIME for prepared synthetic scopes | RR-01 through RR-06 passed; RR-21 shared chunk recovery and transaction boundaries passed with synthetic customer fixtures |
| Historical V57/V58 and other reconciliation candidates | EXTERNAL_VERIFICATION_REQUIRED / RELEASE_BLOCKER | RR-07 through RR-09; no guessed repair |
| Provider operation/correlation/idempotency and cancellation semantics | EXTERNAL_VERIFICATION_REQUIRED / RELEASE_BLOCKER | RR-12 through RR-17 |
| HKS rates/mappings/deadlines/retention | EXTERNAL_VERIFICATION_REQUIRED / RELEASE_BLOCKER | RR-15; official source and accountable review |
| Recovery after destructive failure and non-public schema | EXTERNAL_VERIFICATION_REQUIRED / RELEASE_BLOCKER | S11-R2 through RR-10/RR-11 |
| Proxy/client address, key/environment separation, timezone | EXTERNAL_VERIFICATION_REQUIRED | S1-Q5, S1-Q6, S2-Q7, S10-R6; RR-19 |
| Developer property imports in production | BUSINESS_DECISION_REQUIRED | S11-R4; deployment must prove approved configuration provenance |
| Fiscal/local cancellation coordination and HKS correction policy | BUSINESS_DECISION_REQUIRED | S5-Q1/S5-Q2 and Phase 5 decision rows; RR-18 |
| Other open Stage 12 product-policy questions | BUSINESS_DECISION_REQUIRED | Product owners must disposition applicable questions; none is silently accepted or closed here |
| Offline local invariants covered by 516 focused tests | VERIFIED | ACCEPTED_FOR_OFFLINE_UAT only; does not override external gates |

## Safety and scope record

- Backend production remediation retained: `GlobalExceptionHandler` handler ownership and `BranchService` / `BranchRepository` state freshness; no additional production change in the V53 fixture task
- Broader import recovery task: test-only runtime coverage and Phase 6 evidence changes; production backend unchanged
- Backup/restore task: test-only raw drill and fake-harness fixes plus readiness evidence; production scripts/backend unchanged
- Desktop production code modified: **NONE**
- Migrations modified: **NONE**; V59 remains latest
- Transport configuration modified/enabled: **NONE / NO**
- HKS transport/write/scheduler: **OFF**
- External database calls: **NONE**
- Provider calls: **NONE**
- Docker/Testcontainers: **USED**; disposable `postgres:17-alpine` PostgreSQL 17.11 only; cleanup verified
- Real PostgreSQL backup/restore: **DISPOSABLE SYNTHETIC RAW TOOLS ONLY**; production-script runtime remains blocked
- Real historical data scanned: **NO**
- Live credentials used: **NONE**; generated disposable test connection only

HAL ERP is **not** declared production-ready or provider/regulatory certified by Phase 6A.

## RR19-D01 remediation and resumed installation evidence — 2026-10-02

This checkpoint supersedes the preflight status and unverified-source observations recorded above; those historical findings are retained. **RR19_D01 = CLOSED**. **RR19_INSTALLATION_VERIFICATION = DEPLOYMENT_CONFIGURATION_REQUIRED**. The CSV retains its established `DEFERRED_RUNTIME` vocabulary for the still-open RR-19 gate. **RR-20 remains unchanged and was not executed**. No additional product/deployment defect was demonstrated.

### Remediation contract and data flow

`INSTALLATION.md` describes authenticated Desktop Diagnostics; `SUPPORT.md` requires **Destek → Bağlantı ve Tanılama**, safe diagnostic fields and JSON export; `RELEASE.md` requires Diagnostics versions and support export. The confirmed cause was the absent renderer route/page and calls, while the backend endpoint and Electron bridges already existed.

Only the renderer was changed: support now links to `/app/support/diagnostics`, registered under the existing authenticated tenant route. The new page follows the existing cards, detail grid, refresh button and toast conventions. Contact/email/FAQ functionality remains intact. It uses the existing authenticated `apiRequest` client for `/api/diagnostics`, including the selected branch identifier; the desktop version comes from the existing `app:version` preload bridge, ultimately `app.getVersion()`. The backend supplies its existing application version, database status, Flyway schema version, profile, server UTC timestamp, Java version, organization ID and branch label. No version was hardcoded and no inferred compatibility result was invented.

The renderer converts successful responses into an explicit allow-list before retaining/displaying/exporting them. It includes desktop version, validated backend target/host, authenticated/platform state and the approved backend fields. Unknown fields, raw error bodies, runtime configuration paths, environment dumps, headers and tokens are excluded. Failure messages are fixed Turkish text; failed backend requests retain the local desktop version and show unavailable/failed status without fabricating database health. Previous branch/user responses are ignored after their effect is invalidated. Refresh is available; export cancellation preserves state, success uses the existing toast, and rejection uses a safe retry message.

JSON saving uses only the existing `window.desktop.exportSupportInfo` bridge and `support:export` handler. That handler retains its main-process allow-list, normal save dialog, valid JSON serialization and exclusive file creation. No renderer filesystem/Node access, new IPC channel, token persistence, privilege, authentication semantics, backend logic or preload/main implementation was added. Existing isolation, sandbox, web security and navigation/CSP restrictions are unchanged.

### Focused verification and current package

| Check | Evidence |
|---|---|
| Focused desktop tests | `node --test tests/supportDiagnostics.test.cjs`: **11 passed**, zero failures/skips; real React static rendering and real API client with mocked fetch; existing main IPC handler evaluated with mocked dialog/filesystem |
| Test scope | Support link/FAQ retention; authenticated branch query; authoritative versions/safe rendered fields; unknown-field exclusion; network/HTTP/malformed/version failures; safe targets; bridge success/cancel/rejection; valid main JSON and allow-list; cancellation writes nothing; actual write rejection handled; unchanged window security |
| Typecheck | `npm.cmd run typecheck`: PASS |
| Production build | `npm.cmd run build`: PASS; TypeScript, main, preload and renderer compiled |
| Windows package | `npm.cmd run package:win`: PASS; supported x64 assisted NSIS path rebuilt and compiled again |
| Package/installed archive | New page, diagnostics API reference, authoritative version call, export call and failure states present; six packaged files exactly match build output; installed `app.asar` exactly matches the package |
| Artifact hygiene | No source/tests/dependencies, `.env`, key/certificate files, test secret sentinels or private-key material introduced into packaged application files; this is bounded package inspection, not a claim about every possible secret pattern |

Current installer: `desktop/release/HAL ERP Setup 0.1.0.exe`, **111050398 bytes**, last write **2026-10-02 05:04:08 UTC**, SHA-256 `75a9a3ebc6e77c20fbcb67e3f41e760f40caa69b5684bcc8e2c1a9193c1d1a7e`; Authenticode **NotSigned**. Installed/packaged archive SHA-256 `14098e005d1bcbc8553a26f4719a6446bece90406a0830c2ca051108f8ab4c82`. Renderer `index-BJ6FU7oD.js` SHA-256 `ba8aaa3f47fc3bed2c12d965bce8a3a1a5aad88b4cddfd956d78033ed6e22e3e`.

The unchanged backend JAR remains **62865229 bytes**, SHA-256 `3d213eeeec7622787cabebd174a7aef7d4993dba614a793c23817baf3fb1e352`. It was reused from the verified baseline, rather than rebuilding unchanged backend code or repeating the broad UAT suites. Esbuild initially could not resolve repository paths in the filesystem sandbox; approved normal-host test/build/package execution passed without a security-policy override. The final test-only strengthening of write-failure coverage does not change the packaged implementation.

### Resumed disposable pilot runtime

The campaign used only `.runtime/rr19-20261002` for config, logs, product media, subscription receipts, backup-temp and JVM/servlet temp files. Generated datasource/JWT/platform/tenant secrets were supplied through constructed child-process environments; Docker received synthetic credential variables by name, without embedding their values in command arguments. Existing environment values and credential-file contents were not read. Java's working directory had no developer `.env` to import; prod supplied both datasource and Flyway explicitly. E-document/HKS transport, HKS dispatch and scheduling were off; bootstrap/operator provisioning runners were off. Supported platform initialization and audited HTTP provisioning supplied one synthetic tenant. No real tax identity, customer/provider credentials or integration account was supplied.

Container `halerp-rr19-3f50c563060d4f4cbcc309bbf2b0c211`, ID `aca1e8b67d6fb03882cc91ed72ff5ad212e23413783aa4e7686d99da21ac32c1`, image `postgres:17-alpine`, PostgreSQL **17.11**, database `rr19_3f50c563060d4f4cbcc309bbf2b0c211`: tmpfs database storage, zero mounts/volumes, host binding **127.0.0.1:62086**. Application HTTP bound **127.0.0.1:62087**. Optional internal-network attempts yielded no published port on this Docker host and were removed; the successful campaign used the previously supported loopback-published bridge topology. This is **INFRASTRUCTURE**, not a product defect or host security-policy bypass.

| Surface | Result / concrete evidence | Scope limit / remaining requirement |
|---|---|---|
| Packaged prod startup | PASS_RUNTIME; JPA initialized/Hibernate validate; 59 successful migrations; schema 59 | Same current JAR; no broad migration suite rerun |
| Health/info/protection/CORS | PASS_RUNTIME; health/liveness/readiness UP, info version 0.1.0; unauthenticated API 401; exact `halerp://app` preflight | No public listener/firewall rule; real ingress still required |
| Tenant login/Diagnostics | PASS_RUNTIME through HTTP; one organization/company/branch/admin/platform user; prod/version 0.1.0/schema 59/database UP/Java 21.0.12/UTC instant | Does not substitute for installed desktop login/Diagnostics |
| Product media/receipt storage | PASS_RUNTIME; both services wrote/read a synthetic 68-byte PNG; content hash `d230ce96e2222ceb8c12c5b39ad37a26fe7e16bc83dc32fceca9680735f04cd1`; product filename traversal returned 400 | Synthetic product/order and local fake bank destination only; no actual payment, provider or RR-20 commercial flow |
| Application restart | PASS_RUNTIME; schema/history fingerprint `59:59:d7a0424a193907373271655aeadab0bd` unchanged; no migration necessary; identity counts remained 1:1:1:1:1; login and both files survived | Manual process restart only; service/desktop restart acceptance open |
| Database outage/recovery | PASS_RUNTIME; Docker pause retained tmpfs; liveness 200/UP, readiness 503/DOWN, diagnostics 500; unpause restored readiness/login/storage/schema without recreating DB | Safe availability drill; JDBC socket/connect timeouts configured for bounded observation; not a restore test or packet capture |
| Time representation | PASS_RUNTIME for sampled instants: JVM configured Europe/Istanbul, PostgreSQL UTC, Diagnostics and audit timestamps `Z` | No host timezone change; business-midnight/desktop acceptance and production policy still open |
| Local permissions | PASS_RUNTIME for application writes; inspected inherited Windows ACLs for logs/media/receipts | Workspace/operator ACLs are not a production service-account standard; no ACL/account changed |
| Logging/secrets | PASS_RUNTIME sample; rolling backend log and two console logs; zero matches for generated passwords/JWT/auth tokens; startup/outage diagnosable | Daily/20 MB/30 day/1 GB policy retained; rotation not forced; real directory/readers/retention acceptance open |
| Network/providers | Owned Java listener was loopback; sampled established connections were only to the disposable loopback database | CONFIGURATION_DISABLED / OBSERVED_NONE; FULL_NETWORK_PROOF_NOT_PERFORMED; no firewall/Defender/policy changes |

Synthetic organization `0d605b04-5ce1-4bac-9847-2eb50d2c221a`, branch `8e509988-4379-48fe-93bd-3c146020e6a7`. Independent PostgreSQL observations used container-local psql with read-only transactions. Business/domain writes used existing HTTP services. No database fixture inserts, test profile, provider call, real identifier or final RR-20 workflow was used.

### Actual installer, installed files and normal uninstall

The current installer was launched normally with supported per-user/directory switches into `.runtime/rr19-20261002/HAL ERP`. No SmartScreen or UAC prompt was observed in this launch; no signing/security warning was bypassed. Normal UI inspection reached the assisted directory page and the completion page reporting successful installation. UI Automation actions did not consistently advance immediately; a targeted normal button message was used on the recorded installer-owned control. These helper timing/encoding issues are **TEST_HARNESS**, not installer defects.

Installed `HAL ERP.exe`, uninstaller, Electron resources, desktop and Start Menu shortcuts existed. The installed archive exactly matched the inspected rebuilt archive and contained the Diagnostics implementation and unchanged main/preload security. The per-user uninstall entry was `HAL ERP 0.1.0` with the campaign uninstaller. A separate machine-wide HAL ERP entry was subsequently observed and left untouched. The initial exact-name registry preflight omitted version-suffixed entries; no existing binary installation path or machine-wide entry was overwritten by the campaign's separate per-user directory.

Installer completion launched the application before the helper could verify the run checkbox. A campaign-owned `HAL ERP.exe` process and window titled **HAL ERP** were observed and closed normally. No clean-account login, visible renderer/preload acceptance, Diagnostics navigation, export dialog, desktop restart or GUI outage/recovery success is claimed. The normal Electron `hal-erp-desktop` userData directory predated the campaign; its contents were not inspected, overwritten or manually removed. Automatic launch may have updated Electron caches in that existing profile; unchanged profile contents cannot be attested. **PACKAGED_RUNTIME_GUI = ENVIRONMENT_LIMITATION** for clean-profile interactive acceptance, while process/window launch is partial runtime evidence. No application/customer authentication was performed in that profile.

The campaign binary's normal uninstaller was invoked. Afterward the campaign executable/uninstaller/directory, per-user registration and user shortcuts were absent. The separate machine-wide registration remained and the pre-existing userData directory remained, matching the retain-app-data contract. No unrelated application, registry entry or user data was deleted. Upgrade remains **NOT_TESTABLE_WITH_CURRENT_ARTIFACT_SET**: no prior compatible campaign release was fabricated.

### Remaining RR-19 requirements and cleanup

| Remaining item | Classification / provider | Local code evidence | Blocks actual pilot / production |
|---|---|---|---|
| Clean installed-profile login, Diagnostics/JSON export and desktop restart | ENVIRONMENT_LIMITATION / release operator with clean account | Renderer/tests/package and backend Diagnostics pass; interactive acceptance incomplete | YES / YES |
| Approved service wrapper, supervision/restart and install/remove procedure | BUSINESS_DECISION_REQUIRED / operations | Separately managed JAR runtime passed; no wrapper selected or service installed | YES / YES |
| Service identity and restricted persistent storage/log ACLs | DEPLOYMENT_CONFIGURATION_REQUIRED / operations-security | Paths configurable; local writes/ACL inspection passed | YES / YES |
| Real datasource credentials and secret custody/injection/provenance | BUSINESS_DECISION_REQUIRED / hosting-security | Synthetic process-scoped injection passed; no production standard invented | YES / YES |
| TLS termination/certificate and HTTPS domain/DNS | DEPLOYMENT_CONFIGURATION_REQUIRED / hosting-security | Remote desktop targets require HTTPS; no certificate/trust store touched | YES / YES |
| Proxy/trusted-forwarding and restricted ingress/firewall topology | BUSINESS_DECISION_REQUIRED / hosting-security | Loopback HTTP/CORS/protection passed; no proxy product selected | YES / YES |
| Deployment timezone/business-midnight acceptance | DEPLOYMENT_CONFIGURATION_REQUIRED / operations/domain owner | Sampled API/audit/DB instants coherent; midnight not tested | YES / YES |
| Log directory/readers and deployed rotation/retention acceptance | DEPLOYMENT_CONFIGURATION_REQUIRED / operations | Bounded logging and secret sample passed | YES / YES |
| Backup destinations/media copy/accounts/schedule/off-host topology | DEPLOYMENT_CONFIGURATION_REQUIRED / operations | Current runbook retained; RR-10/RR-11 unchanged | YES / YES |
| Signing identity/custody and distribution approval | DEPLOYMENT_CONFIGURATION_REQUIRED / release-security | Installer remains unsigned; production signing required | Owner approval for unsigned pilot / YES |
| Previous compatible artifacts and upgrade/rollback acceptance | DEPLOYMENT_CONFIGURATION_REQUIRED / release-operations | Manual versioned update contract retained | Update only / update only |

Runtime helpers corrected only their own Docker executable path, port-inspection assumption, UI timing/encoding and an overly broad React sentinel scan. No product configuration defect was fabricated from those issues. No service wrapper/proxy/signing/TLS/backup decision was implemented. Normal-host tool approval did not change Windows security policy. All campaign backend processes, containers and optional internal networks were stopped/removed; normal uninstall handled installed resources. Campaign runtime/config/storage/log files and temporary helpers were removed after checking exact repository containment. Current release artifacts were retained. The pre-existing machine-wide registration and userData remain deliberately; no campaign installation/registration remains.

Changed production files are limited to four renderer files; one focused desktop test file and these two release-evidence files changed. Backend business logic, Electron main/preload, providers, authentication semantics, migrations, deployment configuration and installer settings are unchanged. Final Phase 6 source contract and Git whitespace checks passed; Docker inventory was empty. No external DB/provider/live customer data, RR-20 execution, commit or push occurred. **7 PASS_RUNTIME / 14 unresolved production gates** remain. **PRODUCTION_RELEASE_GATE = NOT_READY**.

Continuation revalidation confirmed `develop` at `f7e29fc` with only the intended renderer/test/release-evidence changes preserved. The 11 focused tests, desktop typecheck and Phase 6 contract passed again. Fresh archive inspection matched all built files, Diagnostics/export/security markers and the recorded installer/archive hashes; a helper-only Windows path-separator assumption was corrected. Completed production build, packaging and pilot evidence remain valid; no installer or database campaign was repeated. Approved normal-host cleanup removed the final JVM-owned temporary directory after sandbox access was denied, without ACL or security-policy changes. Cancellation of the earlier approval request is not failure evidence. No campaign runtime directory, helper, backend process or Docker container remains.
