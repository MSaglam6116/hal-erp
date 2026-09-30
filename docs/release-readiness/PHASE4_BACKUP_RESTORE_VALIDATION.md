# Phase 4 — Backup / Restore Safety Validation

## Status

**BLOCKED_BY_ENVIRONMENT**

The isolated fake-PostgreSQL harness is prepared, but its normal PowerShell invocation was blocked by Windows Group Policy before any harness code executed. Runtime status is therefore **PREPARED_RUNTIME_DEFERRED**, not a fake-runtime pass and not real restore certification.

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

Because Group Policy stopped the PowerShell host before the script body ran, fake executable resolution was not reached and none of these runtime assertions is reported as passed.

## PowerShell policy evidence

Normal attempted invocation:

`powershell.exe -NoLogo -NoProfile -NonInteractive -File scripts\tests\BackupRestore.Contract.Tests.ps1`

Result: exit code 1 with Windows reporting that the program is blocked by Group Policy. No retry or bypass was attempted.

## Future separately authorized action

`REAL_DISPOSABLE_POSTGRESQL_RESTORE_DRILL` remains **DEFERRED**. A future run requires:

- a completely disposable local PostgreSQL instance;
- synthetic backup data only;
- isolated credentials;
- explicit operator authorization;
- verified PostgreSQL executable resolution;
- preserved backup and restore logs;
- no production, staging, developer, or customer database access.

## Safety record

- Real PostgreSQL contacted: **NO**
- External database calls: **NONE**
- Local real PostgreSQL calls: **NONE**
- Provider calls: **NONE**
- Docker: **NOT USED**
- Testcontainers: **NOT USED**
- Real backup performed: **NO**
- Real restore performed: **NO**
- Historical data accessed or changed: **NONE**
- Production backup/restore scripts modified: **NONE**
- Backend production modified: **NONE**
- Desktop production modified: **NONE**
- Migrations modified: **NONE**; V59 remains latest

