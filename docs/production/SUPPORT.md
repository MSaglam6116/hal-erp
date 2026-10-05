# Operations and support

## Logging and health

The production profile writes timestamped console output and `hal-erp-backend.log`. Logback rotates daily and at 20 MB, retains at most 30 days, caps archives at 1 GB, and removes expired history on startup. The default directory is `.\var\log`; production should set `SUPPORT_LOG_DIRECTORY` to a service-account-writable, support-readable directory. Use `INFO` normally; enable narrower debug loggers temporarily rather than logging request bodies.

Never log passwords, JWTs, Authorization headers, database connection strings with credentials, future HKS/e-document secrets, or full sensitive request bodies. Startup logs should retain profile, version, Hikari, Flyway, Hibernate, listener, and failure information. Public liveness/readiness output is minimal and contains no component details.

Monitoring may poll `/actuator/health/readiness` without credentials and alert when status is not `UP`. Liveness should be used only to decide whether the process is stuck; readiness includes database availability and decides whether traffic may be sent.

## When “HAL ERP açılmıyor / hata veriyor”

1. Record customer/environment, time with timezone, exact action, screenshots, and desktop/backend versions.
2. Check the desktop startup message and its displayed config path; verify the target shown in Diagnostics.
3. Check liveness, readiness, TLS/DNS/network, service state, disk space, and PostgreSQL availability.
4. In Desktop **Destek → Bağlantı ve Tanılama**, copy or export the safe JSON. It includes desktop/backend versions, target URL, connection/DB state, Flyway version, profile, server time, Java/platform basics, organization/branch identifiers, and no credentials/tokens.
5. On the backend host run `scripts\Collect-SupportBundle.ps1`. It includes basic OS/runtime data, readiness, configuration-presence booleans, and tails from at most five matching backend log files. It does not include environment values, database dumps, customer tables, tokens, or passwords; common credential patterns are redacted.
6. Open the ZIP and inspect it before transferring through the approved support channel. Delete it according to the support retention policy.

The collection script writes only under `SUPPORT_BUNDLE_DIRECTORY` (default `.\support-bundles`), uses a unique timestamp, and deletes only its own `.partial` directory on failure. It never invokes database backup or accepts shell fragments.

## Disaster-recovery quick reference

- Backups: `BACKUP_DIRECTORY`; daily, 14-day default retention, separate failure-domain copy required.
- Manual backup/validation: `scripts\Backup-HalErp.ps1`.
- Restore: stop backend/writes, verify archive/hash, run `Restore-HalErp.ps1` with exact confirmation and `ExpectedSchemaVersion` matching the selected compatible packaged release (currently 61), validate that schema, start backend, check readiness and representative business data. Retain the existing PowerShell runtime gate; source checks alone do not prove a production restore drill.
- Migration failure: stop; preserve DB/logs; do not clean or repair automatically; escalate with exact version, migration, PostgreSQL version, timestamps, and support bundle.
- Logs: `SUPPORT_LOG_DIRECTORY`, bounded by the production rolling policy.
- Collect: desktop/backend versions, environment name, health, Flyway version, PostgreSQL 17 client/server versions, exact failure time, relevant bounded logs, and steps to reproduce. Never send secrets or a database dump unless explicitly approved through a secure data-handling process.

## P31-PILOT-001 manual acceptance

1. Configure a production-like environment with unique non-customer data.
2. Start only disposable PostgreSQL 17 and the isolated backend; verify the candidate's packaged schema version (currently V61), Hibernate validation, Spring context, liveness, readiness, and build info.
3. Install/launch the packaged desktop, confirm configured HTTPS target, log in, and create disposable record A.
4. Run and validate a backup; record archive hash and representative counts.
5. Create disposable record B after the backup.
6. Restore the archive into a uniquely named disposable database; verify the archive/candidate-compatible expected schema and counts, record A present, and record B absent.
7. Start a backend instance against only that disposable database; verify readiness, login, and representative business data.
8. Export desktop support JSON and generate the backend support ZIP; inspect both for password, JWT secret, tokens, Authorization headers, connection passwords, and customer data.
9. Confirm current/archived log paths and configured bounds. Generate enough test logging only in the disposable environment if rotation behavior itself must be observed.
10. Install the versioned installer, verify shortcuts/version/config/app-data location, then uninstall and confirm runtime data is not silently removed.
11. Stop the disposable backend and drop only the verified unique disposable database. Remove generated archives/installers/support bundles from the repository tree.
