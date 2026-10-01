# Phase 4 — Backup / Restore Safety Validation

## Status

**BLOCKED_BY_ENVIRONMENT**

**BACKUP_RESTORE_RUNTIME = BLOCKED_BY_ENVIRONMENT**

**POSTGRESQL_DISPOSABLE_RESTORE_INFRASTRUCTURE = PASS** (2026-10-01; raw drill 1/1)

The normal effective PowerShell policy is Restricted and refuses the fake harness before its body executes. The separately authorized raw PostgreSQL drill passed on a fresh disposable container. It does not certify `Backup-HalErp.ps1` or `Restore-HalErp.ps1` runtime behavior; their gates remain blocked.

## Evidence summary

| Scenario | Harness | Execution | Result |
|---|---|---|---|
| Source contract | `scripts/tests/backupRestoreContract.test.cjs` | Executed with Node | **PASS — 12/12** |
| Valid fake restore flow | `scripts/tests/BackupRestore.Contract.Tests.ps1` | NOT RUN — PowerShell blocked before harness start | PREPARED / RUNTIME_DEFERRED |
| Input mutation before destructive boundary | Same fake-process harness | NOT RUN — PowerShell blocked before harness start | PREPARED / RUNTIME_DEFERRED |
| Missing/invalid `ExpectedSchemaVersion` | Same fake-process harness; missing, blank, and malformed cases | NOT RUN — PowerShell blocked before harness start | PREPARED / RUNTIME_DEFERRED |
| Intentional older `ExpectedSchemaVersion` | Same fake-process harness | NOT RUN — PowerShell blocked before harness start | PREPARED / RUNTIME_DEFERRED |
| Restore execution failure | Same fake-process harness | NOT RUN — PowerShell blocked before harness start | PREPARED / RUNTIME_DEFERRED |
| Post-restore validation failure | Same fake-process harness | NOT RUN — PowerShell blocked before harness start | PREPARED / RUNTIME_DEFERRED |
| Ordinary backup retention | Node source/fixture contract passed; fake-process case prepared | Source PASS; fake runtime NOT RUN | PASS_SOURCE / RUNTIME_DEFERRED |
| Windows input-handle protection | Node source contract passed; mutation cases prepared | Source PASS; fake runtime NOT RUN | RUNTIME_DEFERRED |
| Raw disposable PostgreSQL infrastructure | `PostgreSQLDisposableRestoreInfrastructureTests` | Executed against fresh PostgreSQL 17.11 | **PASS — 1/1; 0 failures; 0 errors; 0 skipped** |

## Prepared fake-process isolation

The existing PowerShell harness was reused and strengthened rather than duplicated. It is designed to:

- create one unique child of the operating-system temp directory;
- create only local fake `pg_dump`, `pg_restore`, `psql`, `dropdb`, and `createdb` PowerShell shims inside that directory;
- replace process `PATH` with the fake-tool directory;
- resolve every required PostgreSQL command and refuse to continue unless its full path exactly matches the expected file inside the fake-tool directory;
- use only synthetic archive, metadata, safety-backup, and command-log files;
- scrub inherited `PGHOST`, `PGPORT`, `PGDATABASE`, `PGUSER`, `PGPASSWORD`, `DATABASE_URL`, and Spring datasource variables;
- provide explicit synthetic `DATABASE_*` values required by the scripts without printing a password;
- log fake command names and arguments in execution order without logging credential values;
- restore the original process environment in `finally`;
- recursively remove only its verified, uniquely named temp child.

The harness invokes child PowerShell without an execution-policy override. No policy bypass, registry change, or persistent policy modification is used.

## Prepared scenario assertions

- **Valid flow:** archive/metadata integrity passes; the nested safety backup precedes `dropdb`; `createdb` follows `dropdb`; fake restore follows target creation; selected input and expired sibling history survive nested `-SkipRetentionCleanup`.
- **Input mutation:** fake safety-backup hooks attempt selected-archive deletion or content change while protection handles are open. Both cases must remain pre-destructive, with zero `dropdb`, `createdb`, or restore execution.
- **Schema expectation:** missing, blank, and malformed values must fail before any fake PostgreSQL command. A syntactically valid older version is compared to that exact requested value rather than repository V59.
- **Restore failure:** one target replacement sequence and one restore attempt are permitted; failure must report `RESTORE EXECUTION FAILURE` and must not retry.
- **Post-validation mismatch:** one replacement and one restore attempt are permitted; mismatch must report `POST-RESTORE VALIDATION FAILURE`, state that the target was already restored/replaced, and must not retry or roll back.
- **Retention:** ordinary backup still removes expired matching synthetic backup files; only restore's nested safety backup skips retention.

The normal-policy attempt was refused before the script body ran. None of these fake runtime assertions is credited as passed.

## PowerShell policy evidence

Normal attempted invocation:

`powershell.exe -NoLogo -NoProfile -NonInteractive -File scripts\tests\BackupRestore.Contract.Tests.ps1`

The earlier preparation checkpoint reported a Group Policy block. This campaign found all persistent policy scopes undefined but a pre-existing runner process-level `Bypass`. The first plain invocation inadvertently inherited that override and returned **4 passed / 8 failed**, using only temporary fake tools; this run is **excluded from normal-policy runtime evidence**. No execution-policy flag was supplied or policy setting changed.

A child with only the inherited `PSExecutionPolicyPreference` override removed reported the normal effective policy **Restricted**. Its same `-File` harness attempt exited 1 with `SecurityError` / `UnauthorizedAccess`: running scripts is disabled. Normal-policy result: **0 passed / 0 failed; all 12 scenarios unexecuted**. Production `.ps1` scripts cannot receive runtime PASS under this policy. No registry, Group Policy, App Control, or persistent policy change occurred; the override was not reintroduced.

The incidental fake run exposed a **TEST_HARNESS** issue: Windows PowerShell converts redirected native stderr to `NativeCommandError`; `ErrorActionPreference = Stop` throws before the wrapper returns intentional failure output/status for assertions. A synthetic stderr-only command reproduced this. The test-only wrapper now scopes `Continue` to output capture, saves the exit code, and restores the prior preference in `finally`. Assertions are unchanged. A helper diagnostic captured expected exit code 7 and stderr. The harness now also refuses inherited process-level `Bypass` before fixture/environment setup. **The full corrected harness remains blocked under normal policy.**

## Current production recovery contract

Backup accepts `BackupDirectory`, `RetentionDays` (default 14), and `SkipRetentionCleanup`, using explicit process `DATABASE_*` settings. `Get-Command(...).Source` resolves PostgreSQL tools. Backup writes custom compressed `.partial` output, checks exit/nonzero size/`pg_restore --list`, then publishes timestamped `.dump` and JSON metadata: format, UTC creation time, database, host, port, filename, bytes, SHA-256, dump-tool version, and list-validation result. Partial output is removed on failure. Ordinary retention removes only expired matching direct-child dump/JSON files.

Restore accepts `BackupFile`, `TargetDatabase`, exact `Confirmation = REPLACE:<target>`, `BackupDirectory`, explicit numeric Flyway-compatible `ExpectedSchemaVersion`, and optional `AllowMissingTarget`. Metadata filename/length/SHA-256 and archive readability must pass. Read-only sharing handles protect archive/metadata; their hashes are rechecked after nested safety backup with `SkipRetentionCleanup`, before phase `RESTORE` and `dropdb --force` / `createdb`. One `pg_restore --exit-on-error --no-owner --no-privileges` runs, then successful Flyway history's latest version must equal the explicit expectation. Failures distinguish precheck, restore execution, and post-validation; no second/rollback restore occurs. Older explicit numeric versions remain syntactically supported, but this V59 drill never used an older expectation.

## Raw disposable PostgreSQL drill evidence

Executed from `backend`:

```text
mvn -Dtest=PostgreSQLDisposableRestoreInfrastructureTests test
```

- Container: `halerp-restore-drill-b044665ff8a140c89bb5efe04b092008`; ID `fad207df5928e888c95418799e8fd3858d1e9ebc8de230e1ff29a4c4057599bd`.
- Database: `halerp_restore_drill_b044665ff8a140c89bb5efe04b092008`.
- Image/version: `postgres:17-alpine` / PostgreSQL **17.11**, with PostgreSQL 17 dump/restore tools inside the container.
- Isolation: host port **32769** bound only to **127.0.0.1**; fresh container, reuse disabled, generated synthetic credentials, tmpfs data storage, no host bind mounts. Every JDBC connection came directly from that Testcontainer, with no environment/application datasource fallback.
- Schema: the prepared migration suite's Flyway configuration used `classpath:db/migration`, public schema, validate-on-migrate, and clean disabled. All **59 migrations** applied and validated before backup; restored V59 validated afterward with no pending or failed migrations. Triggers stayed in `origin` mode and historical migrations were unchanged.

Committed synthetic fixtures: **1 organization, 1 company, 2 branches, and 1 test-only reference probe** linked to the organization. Fixed UUIDs end in 001–005; branch codes are `SYNTHETIC-A` and `SYNTHETIC-B`. No customer rows, real tax IDs, or provider settings were created. The probe exercises the real V59 subscription-reference trigger function and initially records **HAL-SIP-000001**; it is not a real subscription order.

The data fingerprint combines canonical counts, ordered MD5 digests of IDs/relationships/names/codes/active/operating-mode fields, reference identity/value, Flyway versions/checksums/success values, and reference sequence value/called state.

| Evidence | Backup-time value | Restored result |
|---|---|---|
| Counts | Organization 1 / company 1 / branches 2 / probe 1 | Exact match |
| Organization digest | `7d024661977c207f4e14a4ec08285231` | Exact match |
| Branch digest | `e8d0eecef174d57e25a635da18ab011b` | Exact match |
| Reference digest | `6c2b962517e95e4f86e026c33024ea86` | Exact match |
| Reference sequence | 1 / called true | Exact match |

1. Actual container-local `pg_dump --format=custom --compress=9` produced a nonempty custom archive; `pg_restore --list` verified canonical tables, Flyway history, and the reference sequence.
2. Archive size: **549898 bytes**; SHA-256: **5444f0062cdfae2f7279bb9c31608439456097474ecd79fd702deff0f8f26d9d**. A separately labelled `RAW_INFRASTRUCTURE_ONLY` manifest recorded database, V59, bytes, hash, and data fingerprint and was reread/verified. This is **not production-script JSON metadata**.
3. Mutation changed the organization name, deleted one branch, and inserted a mutation branch. Organization digest changed to `1f1958689e181dba1e14156d32920d69`; branch digest changed to `1d04f4f15cb4755f1fd9540578342a02`. The live disposable fingerprint differed while archive and manifest stayed unchanged.
4. Only the exact unique disposable target was replaced: **one** `dropdb --force → createdb → pg_restore --exit-on-error --no-owner --no-privileges`. No safety backup was claimed; no second/rollback restore occurred.
5. Post-restore V59/Flyway validation and full fingerprint equality proved original counts/IDs/codes/references/sequence and relationship preservation; post-backup mutations disappeared. A rolled-back deletion of the referenced company was rejected with SQLSTATE **23503**. The restored reference function generated **HAL-SIP-000002** on a temporary probe. Verification rows were rolled back and only the disposable sequence probe returned to its proven checkpoint; final fingerprint equality was checked again.
6. Closing the owned Testcontainer removed its tmpfs data, archive, and manifest. Final `docker ps -a` was empty. No user backups, unrelated images/containers, or external networks were removed.

RR-10 and RR-11 remain **BLOCKED_BY_ENVIRONMENT**. This raw success proves PostgreSQL infrastructure, not production-script preflight, protected-input handle lifetime, safety-backup creation/retention skip, ordinary retention, or controlled phase-failure behavior.

## Future separately authorized action

The real disposable **production-script** drill remains **BLOCKED_BY_ENVIRONMENT** despite raw infrastructure PASS. Once a normal approved policy permits execution, it still requires:

- a completely disposable local PostgreSQL instance;
- synthetic backup data only;
- isolated credentials;
- explicit operator authorization;
- verified PostgreSQL executable resolution;
- preserved backup and restore logs;
- no production, staging, developer, or customer database access.

## Safety record

- Real PostgreSQL contacted: **DISPOSABLE SYNTHETIC CONTAINER ONLY**
- External database calls: **NONE**
- Local real PostgreSQL calls: **FRESH TESTCONTAINER ONLY**
- Provider calls: **NONE**
- Docker: **USED; CLEANUP VERIFIED**
- Testcontainers: **USED; TMPFS DATA/ARCHIVES REMOVED**
- Real backup performed: **RAW SYNTHETIC ONLY; PRODUCTION SCRIPT NO**
- Real restore performed: **RAW SYNTHETIC ONLY; PRODUCTION SCRIPT NO**
- Historical data accessed or changed: **NONE**
- Production backup/restore scripts modified: **NONE**
- Backend production modified: **NONE**
- Desktop production modified: **NONE**
- Migrations modified: **NONE**; V59 remains latest
- Test-only changes: raw infrastructure test and fake-harness output/policy guards
- Production release gate: **NOT_READY**; deployment/smoke and other gates unchanged

