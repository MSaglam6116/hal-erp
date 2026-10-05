# Release, update, and rollback

HAL ERP pilot updates use a versioned installer and backend JAR. No auto-update service is enabled.

## Release checklist

1. Set the same release version in `backend/pom.xml` and `desktop/package.json`.
2. Run the explicit backend unit/isolation and disposable PostgreSQL selections in `.github/workflows/critical-verification.yml`; never substitute an unrestricted Maven suite or external database. Require the focused gates to pass, then package from the same reviewed checkout.
3. Run `npm ci`, `npm run typecheck`, and `npm run build` in `desktop`.
4. Verify disposable PostgreSQL 17 migration/runtime gates, then smoke-test the candidate against only an explicitly isolated disposable database. Confirm the schema version packaged with the candidate (currently V61), Hibernate validation, Spring context, liveness, readiness, and `/actuator/info` version.
5. Run and validate `Backup-HalErp.ps1`, then complete a disposable restore drill.
6. Run `npm run package:win`; install/uninstall the resulting `HAL ERP Setup <version>.exe` on a clean pilot-like Windows account and verify shortcuts/app-data separation.
7. Smoke-test login, Diagnostics versions, one representative read/write flow, and support export.
8. Run `git diff --check`, inspect `git diff --stat`, and require a clean intended `git status --short --branch` with no backups, logs, support ZIPs, temporary databases, or installers.
9. Commit only after review. Create an annotated version tag only after acceptance; push is a separate authorized operation.

## Artifact provenance

Use a clean reviewed commit for release builds. Before building, run `node scripts/release/artifactProvenance.cjs begin --kind all --receipt backend/target/release-build.json`; keep the receipt outside any subsequent clean target deletion, or start it after cleaning. Build the backend JAR (`mvn '-DskipTests' '-Dmaven.jar.forceCreation=true' package` after the focused gates; quote properties in PowerShell) and desktop installer (`npm run package:win`) from that unchanged checkout. Then run `node scripts/release/artifactProvenance.cjs generate --receipt backend/target/release-build.json --output desktop/release/provenance.json` and `node scripts/release/artifactProvenance.cjs verify --manifest desktop/release/provenance.json`.

The write-once manifest records commit SHA, build-input fingerprint/dirty status, versions, build interval, environment metadata, artifact filename, size and SHA-256. The fingerprint covers application/build/tooling inputs, excluding documentation and test evidence; verification requires matching HEAD, build-input bytes and dirty status. Preserve it with the exact JAR/installer and verify before distribution/support use. Start a new receipt/output path for each build; existing records are not overwritten. Missing/stale artifacts, changed build inputs or changed artifact bytes fail verification. Hashes provide traceability/integrity checking, not code signing or cryptographic authenticity. `--allow-dirty` is limited to explicitly labelled local evidence and must not be used for a production release claim. CI verifies these records locally and does not publish releases.

## Pilot update

1. Announce downtime and stop writes.
2. Create and validate a pre-upgrade backup.
3. Retain the previous installer and backend JAR.
4. Deploy the new backend; approved Flyway migrations run automatically.
5. Require readiness `UP`, correct version/schema, login, and representative smoke checks.
6. Install the versioned desktop package and verify Diagnostics.

Application rollback means stopping the new backend and redeploying the previous compatible JAR/desktop installer. Flyway never automatically rolls migrations back. If the new migration is not backward-compatible or changed data, keep services stopped and restore the verified pre-upgrade archive; then deploy the old binary and repeat health/data validation.
