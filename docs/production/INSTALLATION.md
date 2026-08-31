# HAL ERP pilot installation

## Supported pilot topology

The recommended first-pilot topology is a versioned Electron desktop client connecting over HTTPS to a separately managed Spring Boot backend and a centrally hosted PostgreSQL 17 database. PostgreSQL and the backend are not launched by Electron. The Windows installer contains neither database credentials nor a backend process. This matches the existing client/server architecture and avoids silently installing privileged infrastructure on a customer workstation.

For a customer-hosted deployment, the same backend JAR may run on a controlled server and PostgreSQL may be installed separately. The operator must provide service supervision, TLS termination, restricted network access, backup storage, and PostgreSQL client tools version 17. No Docker or Kubernetes layer is required.

## Backend installation

Prerequisites are Java 21, network access to PostgreSQL 17, and an OS service account with write access only to the configured log directory. Build with `cd backend` then `mvnw.cmd clean package`. The deployable artifact is `target\backend-0.1.0.jar`.

Configure the service account using the contract in `production.env.example`; do not store secrets in the repository, desktop bundle, command line, or installer. Start the backend with `java -jar backend-0.1.0.jar` while `SPRING_PROFILES_ACTIVE=prod` is present in the service environment. Use the hosting platform's normal service manager and restart policy. On Windows, run the JAR under an approved Java-aware service wrapper; do not point Windows SCM directly at `java.exe` because it does not implement the Windows service protocol. Store the wrapper configuration and credentials in the deployment system, not this repository.

Startup order is: load and validate production configuration, connect HikariCP to PostgreSQL, validate/apply Flyway migrations V1 through V24, validate the mapped schema with Hibernate, initialize security, optionally create the first admin, and expose HTTP readiness. Any failed step prevents readiness and normally stops startup. Shutdown is graceful with a 30-second phase timeout.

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
2. Copy `desktop\config.example.json` to `%APPDATA%\HAL ERP\config.json` and replace the example URL.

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
| `BOOTSTRAP_*` | optional, all-or-none | password is sensitive | disabled | One-time admin bootstrap only. |
| `HALERP_API_BASE_URL` | desktop optional when config file exists | no credentials allowed | no production default | Desktop backend target. |

The repository ignores `.env`, `.env.*`, logs, backups, support bundles, and installer output. Only placeholder examples are tracked.

## Current first-start limitation

Flyway creates schema only; it does not create an organization, company, or branch. An organization must currently be inserted through an approved manual database procedure before bootstrap. When all three `BOOTSTRAP_*` values are present, the initializer locks and finds that existing organization, refuses inactive/missing organizations, and creates an admin only if the organization has no users. Partial bootstrap configuration fails startup. Existing users are never overwritten, but leaving bootstrap secrets configured is unnecessary risk and they should be removed after first successful login. P3.2 must replace the manual organization step with audited provisioning.
# Product media

Set `PRODUCT_MEDIA_DIRECTORY` to a restricted, persistent directory outside the application installation directory, for example `C:\ProgramData\HAL ERP\product-media`. The backend creates tenant UUID subdirectories and generated filenames; operators must not manually rename individual media files. Include this directory in backup and restore operations as documented in `BACKUP_RESTORE.md`.
