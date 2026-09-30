# B02 — Safe backup / restore contract

| Finding | Status | Root cause | Final invariant | Changed tooling | Tests | Real DB execution | Migration |
|---|---|---|---|---|---|---|---|
| S11-C1 | DONE | Restore's nested safety backup ran ordinary retention in the selected archive's directory, so an old selected dump/metadata pair could be deleted before target replacement. | The nested safety backup skips retention; ordinary backups retain cleanup. Restore holds the selected dump and metadata read-only for the operation, validates metadata/length/SHA-256 at preflight, and revalidates the same fingerprints immediately before the destructive phase. | `Backup-HalErp.ps1`, `Restore-HalErp.ps1`, runbook | Synthetic/source contract: 12/12 passed. Isolated fake-process PowerShell harness: NOT RUN — Windows group policy blocked PowerShell before test code executed. | NOT RUN | NONE |
| S11-C2 | DONE | Restore defaulted `ExpectedSchemaVersion` to stale version `24`, allowing a correct restore to be reported failed only after replacement. | Schema expectation has no default, must be explicitly supplied in a numeric Flyway-compatible form before tool resolution, and failures identify pre-destructive, restore-execution, or post-restore-validation phase. A mismatch never retries restore. | `Restore-HalErp.ps1`, runbook | Synthetic/source contract: 12/12 passed, including explicit-version, ordering, failure-phase, no-retry, and runbook contracts. | NOT RUN | NONE |

## Operational contract

- `Backup-HalErp.ps1 -SkipRetentionCleanup` exists only for the immediate restore safety-backup call. Normal scheduled/manual invocation still performs configured retention.
- The selected `.dump` and matching `.json` are direct children of `BACKUP_DIRECTORY`. Metadata must name the archive and match its byte length and SHA-256.
- Restore captures the archive and metadata hashes at preflight, keeps read-only protection handles open, and checks both fingerprints again after safety backup and immediately before `dropdb`/`createdb`.
- A safety-backup failure, missing/changed input, malformed or missing schema expectation, or other precheck failure reports `PRE-DESTRUCTIVE VALIDATION FAILED`; the target has not been replaced.
- A failure after replacement begins reports `RESTORE EXECUTION FAILURE` and warns that replacement may have started.
- A Flyway query/mismatch after `pg_restore` reports `POST-RESTORE VALIDATION FAILURE`, explicitly states that the target was already restored/replaced, and does not retry or roll back automatically.
- `ExpectedSchemaVersion` is the version intended for the selected recovery point. It is not inferred from the repository, filename, or timestamp, so an intentional older-schema restore remains supported.

## Verification and safety

`node scripts/tests/backupRestoreContract.test.cjs` passed 12 tests with 0 failures. It used only unique OS-temp synthetic files and verified retention, source ordering, fingerprint checks, explicit schema input, phase reporting, no retry, and runbook behavior. Its temp cleanup validates that the target is a generated child of the OS temp directory.

`scripts/tests/BackupRestore.Contract.Tests.ps1` provides the stronger isolated fake-process regression: it replaces `PATH` with a unique temp tool directory and refuses to proceed until `pg_dump`, `pg_restore`, `psql`, `createdb`, and `dropdb` all resolve to local fake PowerShell shims. On this workstation, Windows group policy blocked the PowerShell host before the harness or any shim ran, so this test is recorded as **NOT RUN — PowerShell blocked by group policy**. It was not bypassed.

- Real database restore: **NOT RUN**
- External database calls: **NONE**
- Real `pg_dump` / `pg_restore` / `psql` / `createdb` / `dropdb`: **NOT RUN**
- Real backup directory access: **NONE**
- Historical repair: **NOT EXECUTED**
- Migration: **NONE**; V59 remains latest
