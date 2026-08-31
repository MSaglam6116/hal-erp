# Release, update, and rollback

HAL ERP pilot updates use a versioned installer and backend JAR. No auto-update service is enabled.

## Release checklist

1. Set the same release version in `backend/pom.xml` and `desktop/package.json`.
2. Run `backend\mvnw.cmd clean test` and confirm all tests pass.
3. Run `npm ci`, `npm run typecheck`, and `npm run build` in `desktop`.
4. Start the backend against a disposable PostgreSQL 17 database and confirm Flyway through V24, Hibernate validation, Spring context, liveness, readiness, and `/actuator/info` version.
5. Run and validate `Backup-HalErp.ps1`, then complete a disposable restore drill.
6. Run `npm run package:win`; install/uninstall the resulting `HAL ERP Setup <version>.exe` on a clean pilot-like Windows account and verify shortcuts/app-data separation.
7. Smoke-test login, Diagnostics versions, one representative read/write flow, and support export.
8. Run `git diff --check`, inspect `git diff --stat`, and require a clean intended `git status --short --branch` with no backups, logs, support ZIPs, temporary databases, or installers.
9. Commit only after review. Create an annotated version tag only after acceptance; push is a separate authorized operation.

## Pilot update

1. Announce downtime and stop writes.
2. Create and validate a pre-upgrade backup.
3. Retain the previous installer and backend JAR.
4. Deploy the new backend; approved Flyway migrations run automatically.
5. Require readiness `UP`, correct version/schema, login, and representative smoke checks.
6. Install the versioned desktop package and verify Diagnostics.

Application rollback means stopping the new backend and redeploying the previous compatible JAR/desktop installer. Flyway never automatically rolls migrations back. If the new migration is not backward-compatible or changed data, keep services stopped and restore the verified pre-upgrade archive; then deploy the old binary and repeat health/data validation.
