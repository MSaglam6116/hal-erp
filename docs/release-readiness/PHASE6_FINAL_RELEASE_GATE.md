# Phase 6A — Final Release Gate Preparation

## Decision

- **OFFLINE_SYNTHETIC_UAT = PASS**
- **PRODUCTION_RELEASE_GATE = NOT_READY**
- **PHASE6A = PASS_LOCAL / FINAL EXTERNAL GATES DEFERRED**
- **DOCKER_RUNTIME_MEGA_VALIDATION = PASS** (2026-10-01; 16/16 tests)
- **BROADER_IMPORT_RECOVERY_RUNTIME = PASS** (2026-10-01; 3/3 focused PostgreSQL tests)
- **BACKUP_RESTORE_RUNTIME = BLOCKED_BY_ENVIRONMENT** (normal PowerShell policy is Restricted)
- **POSTGRESQL_DISPOSABLE_RESTORE_INFRASTRUCTURE = PASS** (2026-10-01; raw drill 1/1; production scripts not certified)

The original offline result proves the 63 scenarios in `PHASE6_SYNTHETIC_UAT.md`; that matrix remains a historical offline checkpoint. The subsequent complete Docker run proves RR-01 through RR-06 and the existing import completion/idempotency scenario. The focused broader import run below proves RR-21 using synthetic customer imports. Live data, restore, provider, regulatory, business decisions, deployment, and final production smoke evidence remain mandatory.

## Release gate summary

| Status | Count | Meaning |
|---|---:|---|
| PASS_RUNTIME | 7 | RR-01 through RR-06 and RR-21 passed on disposable PostgreSQL 17.11 |
| DEFERRED_RUNTIME | 2 | Deployment and smoke runtime remain required; script restore is environment-blocked |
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

## Deployment/configuration static review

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
