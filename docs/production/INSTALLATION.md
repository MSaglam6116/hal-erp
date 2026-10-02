# HAL ERP pilot installation

## Supported pilot topology

The recommended first-pilot topology is a versioned Electron desktop client connecting over HTTPS to a separately managed Spring Boot backend and a centrally hosted PostgreSQL 17 database. PostgreSQL and the backend are not launched by Electron. The Windows installer contains neither database credentials nor a backend process. This matches the existing client/server architecture and avoids silently installing privileged infrastructure on a customer workstation.

For a customer-hosted deployment, the same backend JAR may run on a controlled server and PostgreSQL may be installed separately. The operator must provide service supervision, TLS termination, restricted network access, backup storage, and PostgreSQL client tools version 17. No Docker or Kubernetes layer is required.

## Backend installation

Prerequisites are Java 21, network access to PostgreSQL 17, and a dedicated OS service identity. Grant that identity least-privilege read access to the application/configuration and read/write/create/delete access to the explicit log, product-media and subscription-receipt locations. Production requires persistent `PRODUCT_MEDIA_DIRECTORY` and `SUBSCRIPTION_RECEIPT_DIRECTORY` paths outside the installation directory; log storage alone is insufficient. The JVM/multipart temporary directory must also be writable with bounded capacity. Imports are staged in the database; PDF/CSV export is desktop-side, whose user requires writable userData, temporary storage and chosen export destinations. Do not grant broad Everyone access or write access to the application installation. Follow `RELEASE.md` for focused verification and packaging; the current deployable artifact is `backend\target\backend-0.1.0.jar`.

Configure the service account using the contract in `production.env.example`; do not store secrets in the repository, desktop bundle, command line, or installer. Start the backend with `java -jar backend-0.1.0.jar` while `SPRING_PROFILES_ACTIVE=prod` is present in the service environment. Use the hosting platform's normal service manager and restart policy. On Windows, run the JAR under an approved Java-aware service wrapper; do not point Windows SCM directly at `java.exe` because it does not implement the Windows service protocol. Store the wrapper configuration and credentials in the deployment system, not this repository.

Startup validates production configuration, connects HikariCP to PostgreSQL, validates/applies the migrations packaged with the release (currently V1-V59), validates the mapped schema with Hibernate, initializes security and runs explicitly enabled provisioning/bootstrap initializers. Require successful startup and readiness before serving traffic. Shutdown is graceful with a 30-second phase timeout.

Verify:

```text
GET /actuator/health/liveness   -> {"status":"UP"}
GET /actuator/health/readiness  -> {"status":"UP"}
GET /actuator/info              -> application name/version
```

Health details are intentionally hidden. Liveness contains only process availability; readiness explicitly includes `readinessState` and the database health indicator. The authenticated Desktop Diagnostics page provides safe support details.

## Desktop installation and configuration

Build the signed release candidate with `cd desktop` then `npm ci` and `npm run package:win`. The expected unsigned development artifact is `release\HAL ERP Setup 0.1.0.exe`; production distribution must additionally use the organization's code-signing process.

The NSIS installer supports an installation-directory choice, desktop and Start Menu shortcuts, and clean uninstall. Runtime data remains in the user's app-data directory and is not deleted by uninstall.

Configure one of these before launching the packaged application:

1. Set `HALERP_API_BASE_URL` in the desktop user's environment to the HTTPS backend base URL.
2. Copy `desktop\config.example.json` to `config.json` inside the running packaged application's Electron `app.getPath('userData')` directory and replace the example URL. Use the startup page's displayed `configPath` (also returned by the preload runtime-configuration bridge) as the authoritative location. On Windows userData normally derives from `%APPDATA%` and Electron's application name; `desktop/package.json` names the application `hal-erp-desktop`, while the installer productName is `HAL ERP`. Do not infer the directory from the window/installer title or hardcode `%APPDATA%\HAL ERP` across packages/profiles.

Environment configuration takes precedence. Remote URLs must use HTTPS; plain HTTP is accepted only for loopback. User info, query strings, fragments, and embedded credentials are rejected. Missing or unsafe configuration produces an actionable Turkish startup page. Development alone defaults to `http://localhost:8080`.

The packaged renderer is served from the privileged, path-guarded `halerp://app` origin, so set the pilot backend CORS allow-list to exactly `halerp://app`. Do not use `*` or `null`; both are rejected by backend configuration. JWT authentication remains mandatory for business APIs.

## Secrets checklist

| Setting | Status | Sensitive | Default | Purpose |
|---|---|---:|---|---|
| `SPRING_PROFILES_ACTIVE=prod` | required | no | none required | Activates production safeguards. |
| `DATABASE_URL` | required | may reveal host/name | no default | JDBC PostgreSQL URL for backend/Flyway. |
| `DATABASE_USERNAME` | required | yes | no default | Backend/Flyway role. |
| `DATABASE_PASSWORD` | required | yes | no default | Backend/Flyway password. |
| `DATABASE_SCHEMA` | optional | no | `public` | Explicit Hikari/Flyway schema, including after restore. |
| `JWT_SECRET` | required | yes | no default; minimum 32 bytes | JWT HMAC signing key. |
| `HALERP_CORS_ALLOWED_ORIGINS` | required | no | no production default | Exact desktop origin allow-list. |
| `SERVER_PORT` | optional | no | `8080` | Backend listener. |
| `JWT_EXPIRATION_MINUTES` | optional | no | `60` | Token lifetime. |
| `LOG_LEVEL` | optional | no | `INFO` | Root production log level. |
| `SUPPORT_LOG_DIRECTORY` | optional | path may be operationally sensitive | `.\var\log` | Bounded backend logs. |
| `DATABASE_HOST`, `DATABASE_PORT`, `DATABASE_NAME` | backup/restore required | host/name may be sensitive | port `5432` only | PostgreSQL native tools. |
| `BACKUP_DIRECTORY` | backup/restore required | path may be sensitive | no default | Backup archive destination. |
| `BACKUP_RETENTION_DAYS` | optional | no | `14` | Matching backup retention. |
| `PRODUCT_MEDIA_DIRECTORY` | production required | path only | no production default | Persistent tenant product images. |
| `SUBSCRIPTION_RECEIPT_DIRECTORY` | production required | path only | no production default | Persistent subscription payment receipts. |
| `HALERP_PLATFORM_ADMIN_ENABLED` | optional first-start switch | no | `false` | Explicitly enables platform-admin initialization. |
| `HALERP_PLATFORM_ADMIN_USERNAME`, `HALERP_PLATFORM_ADMIN_PASSWORD`, `HALERP_PLATFORM_ADMIN_FIRST_NAME`, `HALERP_PLATFORM_ADMIN_LAST_NAME` | required to create the first platform admin when enabled | password is sensitive | empty | Secure operator-supplied initial identity; optional email uses `HALERP_PLATFORM_ADMIN_EMAIL`. |
| `HALERP_TENANT_BOOTSTRAP_ENABLED` | optional legacy-existing-tenant switch | no | `false` | Explicitly enables existing-organization bootstrap. |
| `BOOTSTRAP_ORG_CODE`, `BOOTSTRAP_ADMIN_USERNAME`, `BOOTSTRAP_ADMIN_PASSWORD` | all-or-none when tenant bootstrap is enabled | password is sensitive | empty | Existing active organization only; does not provision tenants. |
| `HALERP_API_BASE_URL` | desktop optional when config file exists | no credentials allowed | no production default | Desktop backend target. |

The repository ignores `.env`, `.env.*`, logs, backups, support bundles, and installer output. Only placeholder examples are tracked.

## Supported first-start provisioning

Flyway creates schema, not customer organization/company/branch records. For normal tenant setup use the audited `POST /api/platform/organizations` provisioning API with an authenticated platform `SUPER_ADMIN`; the service also checks platform-admin identity. It creates organization, company, branch, first ORG_ADMIN, branch access, official catalog and subscription atomically. Supply a valid catalog subscription product/start date and the validated provisioning request fields. Tenant ORG_ADMIN access does not authorize this endpoint. Do not manually INSERT organizations as a normal installation procedure.

To create the first platform identity, explicitly set `HALERP_PLATFORM_ADMIN_ENABLED=true` and securely supply the platform-admin initial-create fields listed above. This switch defaults to false. The initializer never overwrites an existing matching account; creating a different initial account when one already exists fails. Disable the switch and remove initial credentials after successful controlled setup. The existing one-shot operator provisioning runner (`HALERP_PROVISIONING_ENABLED`, default false) is an alternative for an authorized first-customer setup; follow its current command/configuration contract, not direct SQL.

The separate existing-tenant bootstrap requires `HALERP_TENANT_BOOTSTRAP_ENABLED=true`; merely setting `BOOTSTRAP_*` does not enable it. With the switch enabled and all three values absent it does nothing; a partial set fails startup. A full set locks an existing organization, refuses missing/inactive organizations, and creates an admin only if it has no users. It does not create the organization/company/branch or overwrite existing users. Disable/remove bootstrap settings after use. Neither initializer is a substitute for the supported tenant provisioning flow.
# Product media

Set `PRODUCT_MEDIA_DIRECTORY` to a restricted, persistent directory outside the application installation directory, for example `C:\ProgramData\HAL ERP\product-media`. The backend creates tenant UUID subdirectories and generated filenames; operators must not manually rename individual media files. Include this directory in backup and restore operations as documented in `BACKUP_RESTORE.md`.

Set `SUBSCRIPTION_RECEIPT_DIRECTORY` to a separate restricted persistent directory. Receipt integrity metadata is in PostgreSQL, while receipt bytes are stored under order UUID directories. Arrange a separately verified backup/recovery procedure for these bytes; do not assume a database-only dump includes media or receipts. Retain existing restore/runtime release gates until that procedure is verified.
