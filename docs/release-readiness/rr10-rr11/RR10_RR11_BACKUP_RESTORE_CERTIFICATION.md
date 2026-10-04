# RR-10 / RR-11 Backup & Restore Certification

## Current result

Certification date: **2026-10-04**.

```text
RR10_SCRIPT_EXECUTION = ENVIRONMENT_LIMITATION
RR11_SCRIPT_EXECUTION = ENVIRONMENT_LIMITATION
RR10_BACKUP_ACCEPTANCE = ENVIRONMENT_LIMITATION
RR11_RESTORE_ACCEPTANCE = ENVIRONMENT_LIMITATION
RR10_RR11_CONFIRMED_PRODUCT_DEFECTS = 0
PRODUCTION_RELEASE_GATE = NOT_READY
```

Both official scripts were attempted with normal Windows PowerShell `-File` invocation and refused before their bodies executed. Source/model contracts pass, but this does not certify backup or restore execution. No current official database archive, media recovery set, restored application, or business-fidelity evidence was produced. Zero confirmed product defects means none was established in this limited campaign; it is not a claim that unexecuted runtime paths are defect-free.

RR-19 was not reopened. Existing application finding closures were not changed. No pre-existing backend, container, installation, profile, or synthetic fixture was modified or stopped by this campaign.

## Baseline and environment

| Item | Evidence |
|---|---|
| CURRENT_HEAD | `f0606ed308ce7473d7a70729c298f85bfad460ce` |
| Branch | `develop` |
| Initial worktree | Clean |
| Origin synchronization | `git fetch origin --prune` succeeded; `origin/develop` equals CURRENT_HEAD |
| Initial whitespace check | `git diff --check` succeeded |
| Windows | `Microsoft Windows NT 10.0.26200.0` |
| Windows PowerShell | `5.1.26100.9444`, Desktop edition |
| Normal effective execution policy | `Restricted` |
| PostgreSQL client executables on current host PATH | `pg_dump`, `pg_restore`, `psql`, `createdb`, and `dropdb` were not resolved by `Get-Command`; required tooling remains an additional prerequisite |

The tool host reported a **pre-existing Process = Bypass**. This was not used to execute either official script or the PowerShell runtime harness. Policy checks and script attempts used fresh child processes with an explicit minimal non-secret Windows environment, without inherited `PSExecutionPolicyPreference`, datasource variables, or PostgreSQL credentials. No execution-policy argument, policy-setting command, registry change, elevation to evade policy, or Group Policy modification was used. This restores the normal child policy rather than substituting a permissive policy.

`Get-ExecutionPolicy -List` in that normal child:

| Scope | ExecutionPolicy |
|---|---|
| MachinePolicy | Undefined |
| UserPolicy | Undefined |
| Process | Undefined |
| CurrentUser | Undefined |
| LocalMachine | Undefined |

Effective policy: **Restricted**. This evidence does not attribute the refusal to Group Policy. Both scripts have Authenticode status **NotSigned**.

## Official workflow and inspected contract

Authority: [production backup/restore runbook](../../production/BACKUP_RESTORE.md), [installation/storage contract](../../production/INSTALLATION.md), [prior Phase 4 evidence](../PHASE4_BACKUP_RESTORE_VALIDATION.md), and the current scripts. No repository-supported alternate executable, CMD/BAT wrapper, or other shell implementation was found for the backup/restore workflow.

| Component | Supported contract |
|---|---|
| Backup | [Backup-HalErp.ps1](../../../scripts/Backup-HalErp.ps1); normal `& .\scripts\Backup-HalErp.ps1` or the same operation under the scheduled operations account |
| Restore | [Restore-HalErp.ps1](../../../scripts/Restore-HalErp.ps1); operator-only, exact `REPLACE:<target>` confirmation and explicit `ExpectedSchemaVersion` |
| Required tools | PostgreSQL 17 native `pg_dump`, `pg_restore`, `psql`, `createdb`, `dropdb` on the operator PATH |
| Configuration | Explicit `DATABASE_HOST`, `DATABASE_PORT`, `DATABASE_NAME`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `BACKUP_DIRECTORY`; optional `BACKUP_RETENTION_DAYS` (default 14) |
| Database archive | `pg_dump --format=custom --compress=9 --no-password`, `.partial` staging; nonzero size and `pg_restore --list` required before timestamped `.dump` publication |
| Output layout | Direct-child `HALERP_<database>_yyyyMMddTHHmmssZ.dump` and matching `.json` in BACKUP_DIRECTORY |
| JSON integrity | Archive filename, bytes, SHA-256, UTC creation time, database, host, port, dump-tool version and list-validation result |
| Credentials | Password passed as process-scoped `PGPASSWORD`, not a command-line argument; prior process value restored in `finally`; metadata construction does not include the password |
| Retention | Only matching expired direct-child dump/JSON files; normal backup retention is retained, nested restore safety backup uses `-SkipRetentionCleanup` |
| Existing restore destination | Validate inputs, create a validated safety backup, revalidate protected archive/metadata, then replace only the explicitly named database |
| Missing destination | Only with explicit `-AllowMissingTarget`; creates the named empty database before restore |
| Restore command | One `pg_restore --exit-on-error --no-owner --no-privileges`; no automatic retry/rollback restore |
| Restore validation | Latest successful `public.flyway_schema_history` version must equal the explicit recovery-point expectation; no inferred V59 default |
| Failure handling | Separate pre-destructive, restore-execution and post-restore-validation failure messages; protection handles disposed and process settings restored |
| Permissions | Restricted operations/backup identities; access-controlled backup directories and off-host copy; sufficient PostgreSQL rights to dump/create/replace only the intended target |

Script identities at CURRENT_HEAD (SHA-256):

```text
Backup-HalErp.ps1  32e290e8f641ea25b4429c32776a97844d72fe3a3e4cd119e73f202879487c79
Restore-HalErp.ps1 dd535bd95e571bf06b275227e6f55a371b3dc491cbe59e3768046a991820aa21
```

### Files and point-in-time expectations

`pg_dump` covers PostgreSQL, not filesystem bytes. The backup runbook separately requires a same-date `PRODUCT_MEDIA_DIRECTORY` copy to a **new** timestamped directory with native `robocopy /E /COPY:DAT /DCOPY:DAT /R:2 /W:2`, without deletion-enabled mirroring. Codes 0–7 are success; 8 or greater are failure. Operators record the matching media directory alongside database metadata and restore it to the configured media root.

The installation contract additionally requires persistent `SUBSCRIPTION_RECEIPT_DIRECTORY` storage and an independently verified backup/recovery procedure for those bytes. `SubscriptionReceiptStorage` stores bytes under order UUID directories; PostgreSQL holds the storage key, size/content type and SHA-256 used by the read path. Neither database script copies that directory. This remains an explicit unverified storage/operations requirement, not something a database-only archive proves. No replacement storage architecture was introduced here.

The database dump uses PostgreSQL snapshot semantics, but a later filesystem copy is **not an atomic database/filesystem snapshot**. Same-date filenames alone do not establish a consistent recovery point under concurrent media/receipt writes. A certification drill must keep relevant application writes quiescent across the database dump, both required storage copies and fingerprint capture, or use an already-approved coordinated snapshot procedure. No application-wide quiescence mechanism or crash-consistent cross-store snapshot guarantee is claimed for the current scripts. The runbook already requires stopping/blocking application writes before restore.

Required storage evidence remains: expected relative paths, byte lengths and SHA-256 for every included file, a matching recovery-point manifest, and representative HAL ERP read/download verification. These were not executed under the blocked workflow.

## Normal-policy execution attempts

Child invocations had **no execution-policy override** and no datasource/tool credentials. The nonexistent synthetic archive and target names below were only arguments to a policy-denied process; no database or backup fixture was created.

```text
powershell.exe -NoLogo -NoProfile -NonInteractive -File C:\Users\ASUS\IdeaProjects\hal-erp\scripts\Backup-HalErp.ps1

powershell.exe -NoLogo -NoProfile -NonInteractive -File C:\Users\ASUS\IdeaProjects\hal-erp\scripts\Restore-HalErp.ps1 -BackupFile C:\Users\ASUS\IdeaProjects\hal-erp\.tmp-rr10-rr11-20261004\HALERP_synthetic_20261004T000000Z.dump -TargetDatabase rr11_policy_probe_only -Confirmation REPLACE:rr11_policy_probe_only -BackupDirectory C:\Users\ASUS\IdeaProjects\hal-erp\.tmp-rr10-rr11-20261004 -ExpectedSchemaVersion 59 -AllowMissingTarget
```

| Attempt | Start UTC | End UTC | Exit code | Script body |
|---|---|---|---|---|
| Backup | `2026-10-04T08:14:05.140Z` | `2026-10-04T08:14:05.407Z` | 1 | Not executed |
| Restore | `2026-10-04T08:14:05.408Z` | `2026-10-04T08:14:05.654Z` | 1 | Not executed |

Exact errors, with PowerShell line wrapping normalized:

```text
File C:\Users\ASUS\IdeaProjects\hal-erp\scripts\Backup-HalErp.ps1 cannot be loaded because running scripts is disabled on this system.
    + CategoryInfo          : SecurityError: (:) [], ParentContainsErrorRecordException
    + FullyQualifiedErrorId : UnauthorizedAccess

File C:\Users\ASUS\IdeaProjects\hal-erp\scripts\Restore-HalErp.ps1 cannot be loaded because running scripts is disabled on this system.
    + CategoryInfo          : SecurityError: (:) [], ParentContainsErrorRecordException
    + FullyQualifiedErrorId : UnauthorizedAccess
```

These are environment refusals, not backup/restore implementation failures. The scripts never reached settings/tool resolution, dump creation, safety backup, integrity checks or any destructive boundary. No backup warnings/output, dump size, media copy or script-generated JSON exists for this campaign.

## Static and historical evidence

- PowerShell AST parsing of both official files under the normal child: **0 parse errors**. Parsing reads source; it does not execute the script bodies.
- `node --test scripts/tests/backupRestoreContract.test.cjs`: **12 tests passed; 0 failed, 0 cancelled, 0 skipped**. These check source ordering/contracts and modeled synthetic retention. They do not execute the official PowerShell files.
- Covered source contracts: nested safety-backup retention exemption; ordinary retention; selected archive/metadata protection handles; archive identity/length/SHA-256 and metadata fingerprint; revalidation before destructive actions; safety-backup failure ordering; explicit schema expectation; differentiated failure phases; one restore/no retry; runbook obligations.
- Runtime negative checks for wrong target/confirmation, missing components, tampered checksum and fail-closed restoration: **NOT EXECUTED**. Source checks are supporting evidence only; policy-denied invocations are not application negative-test passes.
- Historical raw infrastructure evidence remains **PASS on 2026-10-01**, as recorded in Phase 4: one isolated PostgreSQL 17.11 raw dump/restore drill with V59 and matching synthetic relational fingerprints. Its test source last changed at `68435c8697051de7ed430ae10ad69ca28316d207`. It was **not rerun in this campaign** and is not credited as current official-script certification. No new raw success is claimed.
- No fake-process PowerShell harness was executed, no unrestricted or focused Maven tests were run, and no backup/restore source was changed.

## Required acceptance evidence still unexecuted

| Evidence | Current campaign result |
|---|---|
| Fresh disposable source PostgreSQL 17 and production-like application | Not created; script execution prerequisite failed |
| Representative organization/company/branch/user/customer/producer/products | Not created for this campaign |
| Lot/inventory, completed goods receipt and sale, financial/current-account effects, audit rows | Not created for this campaign |
| Product media and subscription receipt fixtures | Not created for this campaign |
| PRE_BACKUP_FINGERPRINT | Not generated |
| Official dump/media outputs, sizes, hashes and component manifest | Not generated |
| Archive secret-content inspection | Not performed; metadata source excludes database password, but no actual archive was examined |
| Fresh restore container/database/storage; pristine-target verification | Not created |
| POST_RESTORE_FINGERPRINT | Not generated; no equality claim |
| DB row/ID/money/inventory/receipt/sale/ledger/audit fidelity | Not verified |
| File path/size/SHA-256 and application download fidelity | Not verified |
| Restored backend startup, Flyway/Hibernate validation, health/readiness, provider-off configuration | Not executed against a restored environment |
| Restored login/branch/customer/producer/product/lot/receipt/sale/report/balance reads | Not executed |
| New post-restore write | Not executed |
| Corrupt/missing-component/wrong-target runtime negative checks | Not executed |

For the eventual official drill, define canonical ordered identifiers, relationships, states, decimal amounts/quantities, inventory/account balances, audit identities/actions, Flyway versions/checksums and file paths/lengths/hashes before backup. Exclude only explicitly documented volatile process/runtime fields; preserve relevant persisted business/security data. Keep source writes quiescent until the backup set is captured. Compare that exact dataset on a distinct fresh disposable target before login/write operations that create additional audit data, then perform the separate write smoke. No existing RR-19 data or evidence substitutes for these requirements.

## Approved environment needed to finish

A separately provisioned Windows test host/VM whose **existing approved normal policy** permits executing these exact reviewed official scripts, without a process override or policy relaxation made to obtain a pass. It also needs verified PostgreSQL 17 native client executables on PATH, permission to use fresh loopback-only disposable PostgreSQL 17 source/target environments, synthetic-only credentials and application fixtures, controlled write quiescence, and new isolated backup/media/receipt directories with appropriate access rights. No currently supported signed/executable alternative was found.

Then run the official backup, the documented file recovery operations and official restore into a distinct pristine target, preserving command/exit/time/output evidence. Validate the full pre/post fingerprint and storage bytes, start the supported backend against the restored database, verify representative reads/downloads, execute one new write, and test invalid input on copies. None of that is automatically approved as a policy change on this workstation.

## Cleanup, changes and safety

The only task-created runtime artifacts were a temporary normal-policy evidence helper and its JSON output in the uniquely named repository child `.tmp-rr10-rr11-20261004`; no dump, media fixture, database, backend or container was created. Their meaningful evidence is retained above; the temporary directory is removed after resolving and verifying its absolute path remains exactly the owned repository child.

Docker inventory before/after contains the same pre-existing `halerp-rr19-clean-profile-20261004` container (ID prefix `d06c8ad55836`), PostgreSQL 17-alpine, loopback `127.0.0.1:60867`. It was only inventoried and left untouched; no connection to its database or its backend was made in this campaign. No campaign container needs removal.

- Tracked changes: **this evidence document only**.
- Production scripts, backend/desktop source, dependencies and migrations changed: **0**.
- Database calls (including disposable database calls): **0**.
- External database calls, provider calls, live-data accesses: **0**.
- Windows execution-policy / Group Policy / system configuration changes: **0**.
- Commits / pushes: **0**.
- Final `git diff --check`: clean; final Git status contains only the new evidence document.

RR-10 and RR-11 remain environment-limited. No broad release-readiness register was rewritten and no production-ready claim was made.
