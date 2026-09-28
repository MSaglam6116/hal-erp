# Files actually reviewed — Stage 11

Each row received entire-file static inspection. Original batch/group names are retained. No binary target was present; every scoped file decoded as UTF-8 text. SHA-256 and extent are in [reviewed-files.csv](reviewed-files.csv). Supporting sources receive context credit only in [context-files.csv](context-files.csv).

| Batch | Actual review group | File | Lines | Inspection |
| --- | --- | --- | ---: | --- |
| B126 | backend/support/application | [backend/src/main/java/com/halerp/backend/support/application/ApplicationInfoContributor.java](../../backend/src/main/java/com/halerp/backend/support/application/ApplicationInfoContributor.java) | 22 | Info contributor: name/version only; no secret/config diagnostics. |
| B127 | backend/(bootstrap)/configuration | [backend/src/main/java/com/halerp/backend/BackendApplication.java](../../backend/src/main/java/com/halerp/backend/BackendApplication.java) | 13 | Spring bootstrap only; no bespoke startup mutation/provider hook. |
| B161 | desktop/main/Electron runtime | [desktop/src/main/index.ts](../../desktop/src/main/index.ts) | 219 | Packaged protocol/path containment, CSP, runtime URL, BrowserWindow, navigation, bounded native IPC and shutdown. |
| B175 | desktop/preload/Electron runtime | [desktop/src/preload/index.ts](../../desktop/src/preload/index.ts) | 12 | Frozen contextBridge API; no generic IPC/fs/process environment/exec exposure. |
| B203 | desktop/renderer/styles/style | [desktop/src/renderer/styles/app.css](../../desktop/src/renderer/styles/app.css) | 1854 | Entire stylesheet including cascade, responsive, dialogs, shared controls and final print overrides; no runtime visual claim. |
| B232 | auxiliary executable / build tooling | [backend/mvnw.cmd](../../backend/mvnw.cmd) | 189 | Apache Windows wrapper bootstrap/download/cache/checksum/auth cleanup; privileged build-time tool only. |
| B232 | auxiliary executable / build tooling | [desktop/electron.vite.config.ts](../../desktop/electron.vite.config.ts) | 21 | Main/preload externalization and renderer bundle entry; no secret injection/source-map override. |
| B233 | migration | [backend/src/main/resources/db/migration/V11__users_and_authorization.sql](../../backend/src/main/resources/db/migration/V11__users_and_authorization.sql) | 39 | User/role/branch grants, FK/index/uniqueness/tenant limits; reconciled V18/V27/V38 and later history. |
| B233 | migration | [backend/src/main/resources/db/migration/V18__user_security_version.sql](../../backend/src/main/resources/db/migration/V18__user_security_version.sql) | 4 | Security version default/nonnegative CHECK; current JPA and later history context. |
| B233 | migration | [backend/src/main/resources/db/migration/V1__initial_schema.sql](../../backend/src/main/resources/db/migration/V1__initial_schema.sql) | 1 | pgcrypto extension declaration only; never executed. |
| B234 | migration | [backend/src/main/resources/db/migration/V2__organization_structure.sql](../../backend/src/main/resources/db/migration/V2__organization_structure.sql) | 46 | Organization/company/branch schema, sizes/FKs/defaults/indexes; V40 mode additions reconciled. |
| B238 | operations / data tooling | [scripts/Backup-HalErp.ps1](../../scripts/Backup-HalErp.ps1) | 74 | Operator dump preflight/temp publication/hash/metadata/retention; restore safety-backup retention defect. |
| B238 | operations / data tooling | [scripts/Collect-SupportBundle.ps1](../../scripts/Collect-SupportBundle.ps1) | 73 | Operator readiness/log-tail archive; presence-only environment inventory; redaction coverage risk. |
| B238 | operations / data tooling | [scripts/Restore-HalErp.ps1](../../scripts/Restore-HalErp.ps1) | 63 | Privileged replacement confirmation/path/safety-backup/restore; selected-input retention and stale schema-default defects. |
| B238 | operations / data tooling | [scripts/extract-official-catalog.py](../../scripts/extract-official-catalog.py) | 87 | Offline pinned PDF extraction, deterministic identity/CSV/SQL generation and replay; not executed. |
| B239 | repository configuration / asset | [.gitignore](../../.gitignore) | 32 | Repository secret/generated/runtime/data/tool artifacts ignore patterns. |
| B239 | repository configuration / asset | [AGENTS.md](../../AGENTS.md) | 144 | Repository rules and review constraints; instruction text only. |
| B239 | repository configuration / asset | [backend/.env.example](../../backend/.env.example) | 18 | Developer placeholders and property names only; no deployed environment opened. |
| B239 | repository configuration / asset | [backend/.gitattributes](../../backend/.gitattributes) | 5 | Wrapper line endings and immutable WSDL byte-hash handling. |
| B239 | repository configuration / asset | [backend/.gitignore](../../backend/.gitignore) | 33 | Backend generated/local/IDE/env exclusions. |
| B239 | repository configuration / asset | [backend/.mvn/wrapper/maven-wrapper.properties](../../backend/.mvn/wrapper/maven-wrapper.properties) | 3 | Pinned HTTPS Maven distribution; optional digest not configured. |
| B239 | repository configuration / asset | [backend/mvnw](../../backend/mvnw) | 295 | Entire Unix wrapper, download/auth/cache/cleanup/digest paths; no wrapper execution. |
| B239 | repository configuration / asset | [backend/pom.xml](../../backend/pom.xml) | 157 | Boot/Java/dependency/compiler/repackage definitions; no Maven execution. |
| B239 | repository configuration / asset | [desktop/.env.example](../../desktop/.env.example) | 3 | Development API URL example; no actual environment value. |
| B239 | repository configuration / asset | [desktop/.gitignore](../../desktop/.gitignore) | 7 | Local env/output/release/temp exclusions. |
| B239 | repository configuration / asset | [desktop/config.example.json](../../desktop/config.example.json) | 3 | Reserved invalid production-host example; operator userData config contract. |
| B239 | repository configuration / asset | [desktop/index.html](../../desktop/index.html) | 13 | Renderer entry and CSP template; packaged connect-src replacement. |
| B240 | repository configuration / asset | [desktop/package-lock.json](../../desktop/package-lock.json) | 6380 | Entire 6380-line lock, all package records/fields/versions/URLs/digests/engines/scripts metadata; no advisory lookup. |
| B240 | repository configuration / asset | [desktop/package.json](../../desktop/package.json) | 72 | Scripts/dependencies/ASAR/output/NSIS/data-preserving uninstall; no npm/build execution. |
| B240 | repository configuration / asset | [desktop/tsconfig.json](../../desktop/tsconfig.json) | 21 | Strict renderer/main/preload/build config checking; no compiler execution. |
| B241 | runtime resource | [backend/src/main/resources/application-prod.yaml](../../backend/src/main/resources/application-prod.yaml) | 45 | Required deployment properties, Flyway/Hibernate, prod logging/rotation; no live values. |
| B241 | runtime resource | [backend/src/main/resources/application.yaml](../../backend/src/main/resources/application.yaml) | 151 | Entire default bootstrap/security/storage/provider/worker/diagnostic/shutdown configuration. |
