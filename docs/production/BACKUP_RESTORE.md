# PostgreSQL backup and recovery

## Policy and prerequisites

PostgreSQL is authoritative for business data. Product images are optional filesystem media and are not contained in `pg_dump`. A complete recovery set therefore consists of the validated database archive plus a same-date copy of `PRODUCT_MEDIA_DIRECTORY`. Install PostgreSQL 17 client tools on the operator host and make `pg_dump`, `pg_restore`, `psql`, `createdb`, and `dropdb` available on `PATH`. Run daily after business hours and before every release. Keep 14 days locally and copy validated archives and media to access-controlled storage on a different failure domain. Restrict both directories to the operations account and backup service account.

Configure `DATABASE_HOST`, `DATABASE_PORT`, `DATABASE_NAME`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `BACKUP_DIRECTORY`, and optionally `BACKUP_RETENTION_DAYS`. The password is passed only through the process-scoped PostgreSQL `PGPASSWORD` environment variable and is restored afterward; for scheduled production jobs prefer a service-account `pgpass.conf` with restricted ACLs and omit `DATABASE_PASSWORD` only after adapting the operator environment policy. Never put a password in task arguments or logs.

## Manual or scheduled backup

Run from the repository or deployed operations folder:

```powershell
& .\scripts\Backup-HalErp.ps1
```

Schedule the same command with Windows Task Scheduler under the restricted backup account. A successful run creates `HALERP_<database>_yyyyMMddTHHmmssZ.dump` plus matching JSON metadata. It checks `pg_dump` exit status, non-zero length, `pg_restore --list`, and SHA-256 before publishing the final filename. Partial files are removed on failure. Retention deletes only direct-child files matching the HAL ERP timestamped `.dump`/`.json` pattern; it never recursively scans or deletes arbitrary files.

Verify an existing archive without restoring:

```powershell
pg_restore --list 'D:\HAL ERP Backups\HALERP_halerp_20260830T120000Z.dump'
Get-FileHash 'D:\HAL ERP Backups\HALERP_halerp_20260830T120000Z.dump' -Algorithm SHA256
```

Compare the hash to its JSON metadata.

After the database backup succeeds, copy product media to a timestamped directory on the same protected backup volume. The destination must be new for each run; do not mirror with deletion enabled:

```cmd
robocopy "C:\ProgramData\HAL ERP\product-media" "D:\HAL ERP Backups\media_20260830T120000Z" /E /COPY:DAT /DCOPY:DAT /R:2 /W:2
```

Treat Robocopy exit codes 0–7 as success and 8 or greater as failure. Record the media directory name alongside the database JSON metadata. Product media contains no authoritative ledger state, but losing it removes catalog images.

## Restore warning and procedure

**Restore replaces the entire target database.** It is an operator-only action; there is no restore API or desktop button.

1. Identify and announce the exact environment and target database.
2. Stop the backend or otherwise block all application writes and verify readiness is down.
3. Verify the archive and metadata/hash.
4. Choose the Flyway version expected for the selected backup/recovery objective. This is an explicit operator decision; the repository's latest migration is not a safe default, and an intentional older-schema restore must use that backup's actual expected version.
5. Run the restore script. If the target exists, it first creates and validates a fresh safety backup, then revalidates the selected restore archive and its JSON metadata/SHA-256 immediately before it forcibly disconnects and replaces only the named database. Retention cleanup is skipped only for this nested safety backup, so the selected restore input cannot be aged out during the operation. Ordinary manual and scheduled backups retain normal cleanup behavior.
6. Confirm the explicitly expected Flyway version in script output.
7. Start the backend against the restored database. Flyway validates and applies only newer approved migrations; Hibernate validates mappings.
8. Restore the matching media directory to the configured `PRODUCT_MEDIA_DIRECTORY` without placing it in the application install directory.
9. Verify readiness, login, organization/company/branch, representative counts, a completed receipt/sale, inventory movements, financial movements, and a representative product image.

Example; confirmation is case-sensitive and deliberately names the target:

```powershell
& .\scripts\Restore-HalErp.ps1 `
  -BackupFile 'D:\HAL ERP Backups\HALERP_halerp_20260830T120000Z.dump' `
  -TargetDatabase 'halerp' `
  -Confirmation 'REPLACE:halerp' `
  -ExpectedSchemaVersion '<expected-version>'
```

Replace `<expected-version>` with the Flyway version expected in the selected backup, for example the version recorded for that recovery point. Do not automatically substitute the repository's current latest version. `-AllowMissingTarget` is only for an approved new/disposable database. The script accepts an archive only when it and its matching JSON metadata are direct children of `BACKUP_DIRECTORY`, follow the HAL ERP naming contract, and pass metadata length and SHA-256 validation. Database identifiers are character-restricted; raw shell fragments are never accepted.

The selected restore archive and metadata are never deleted by the nested safety-backup operation and are not removed automatically after success or failure. If either file disappears or changes between preflight and the destructive boundary, the script stops with `PRE-DESTRUCTIVE VALIDATION FAILED` before target replacement. A `RESTORE EXECUTION FAILURE` means replacement may already have started. A `POST-RESTORE VALIDATION FAILURE` means `pg_restore` completed and the target has already been restored/replaced, but a later check such as the Flyway version failed. Preserve the target and safety backup for review; do not blindly retry or assume that nothing was restored.

## Disposable restore drill

Use a unique database such as `halerp_restore_drill_20260830`. Back up the source, record representative source counts using read-only SQL, restore with `-AllowMissingTarget -ExpectedSchemaVersion '<expected-version>'`, compare `flyway_schema_history` and those counts, then start the backend once against the disposable JDBC URL to prove Flyway/Hibernate compatibility. Stop that backend. Drop only the exact disposable database with `dropdb --force <unique-name>` after resolving and rechecking its name. Never run the drill against a customer database.

Some managed PostgreSQL roles can have an empty effective `search_path` in a newly created database. Verify `current_database()`, `current_schema()`, `current_setting('search_path')`, and the existence of the `public` namespace during a drill. HAL ERP explicitly configures Hikari and Flyway to `DATABASE_SCHEMA` (default `public`), and operator SQL must qualify recovery checks such as `public.flyway_schema_history`; do not alter Flyway history or use an implicit schema to mask a failed restore.

If migration fails, keep the backend stopped, preserve logs and the current database, and do not run `flyway clean`, repair, or manual DDL without an reviewed recovery decision. Application-binary rollback does not undo schema changes; a non-backward-compatible migration requires restoring the verified pre-upgrade database backup.
