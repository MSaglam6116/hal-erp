# Stage 11 — Final infrastructure, runtime, migration and tooling coverage

Source snapshot: **develop at `4c356e43d14e35093554b36e650d165703e24445`**. This stage adds exactly **32** fully inspected files and honestly completes the original inventory at **1,107 / 1,107**, with **0 NOT_REVIEWED**. Full-file lines: **10,099**. Additional deduplicated source-context lines: **1,541** across 68 previously covered files, including bounded DDL-header searches; documentary context: 87 lines, counted separately.

New confirmed findings: **1 Medium and 1 Low**, both in operator backup/restore tooling. No new Critical or High finding. Five separately classified risks: two Medium, three Low. Existing findings, including **S9-C1 High**, remain open and unchanged. Complete static coverage is not a claim of runtime correctness, deployment security, dependency vulnerability clearance or legal compliance.

Only this documentation directory was created. No application code, applied migration or previous stage was modified. No application/test/build/tool-with-data-effects was executed; no database, HKS, Izibiz or external service was contacted. No real environment/secret value was inspected.

## A. Exact 32-file input scope

The input was derived from [Stage 10 DEFERRED_STAGE_11.md](../review-stage-10/DEFERRED_STAGE_11.md) and independently compared with the rows where `cumulative_state == NOT_REVIEWED` in [Stage 10 coverage](../review-stage-10/coverage-checklist.csv), before implementation inspection. Both contain the identical 32 unique paths. [input-scope.csv](input-scope.csv) preserves their incoming fields. No directory scan added a target.

| Actual authoritative review_group | Files |
| --- | ---: |
| auxiliary executable / build tooling | 2 |
| backend/(bootstrap)/configuration | 1 |
| backend/support/application | 1 |
| desktop/main/Electron runtime | 1 |
| desktop/preload/Electron runtime | 1 |
| desktop/renderer/styles/style | 1 |
| migration | 4 |
| operations / data tooling | 4 |
| repository configuration / asset | 15 |
| runtime resource | 2 |
| **Total** | **32** |

Every exact path, original batch, line count and inspection purpose appears in [FILES_REVIEWED.md](FILES_REVIEWED.md). Those 32 rows are also the complete Stage 11 full-file scope; there is no additional infrastructure target inferred from filenames.

## B. Files actually reviewed

All 32 targets are UTF-8 text; none requires a binary-asset exception. Each received full-file static inspection. The 1,854-line stylesheet was read in bounded ranges, recovering truncated output through smaller reads. The 6,380-line package lock was read completely: compacted segments removed indentation/newlines only and retained all fields and values. Neither a hash nor a dependency-name projection substitutes for reading its contents.

| Mutually exclusive reporting category | Files | Full-file lines |
| --- | ---: | ---: |
| Backend Java source | 2 | 35 |
| Desktop runtime/style: main, preload, CSS | 3 | 2,085 |
| Runtime resources: base/prod YAML | 2 | 196 |
| Applied migrations: V1, V2, V11, V18 | 4 | 90 |
| Operations/data tools | 4 | 297 |
| Build/repository configuration, including wrappers and lockfile | 17 | 7,396 |
| **Total** | **32** | **10,099** |

[reviewed-files.csv](reviewed-files.csv) records extent, purpose, SHA-256 and category per file. [context-files.csv](context-files.csv) records deduplicated inclusive ranges for previously reviewed dependencies; even a small dependency read entirely receives no new full-file coverage credit. [document-context.csv](document-context.csv) separates runbook/checklist context from production-source metrics. [coverage-checklist.csv](coverage-checklist.csv) retains all prior columns and adds Stage 11 fields. Static DDL discovery lines are explicitly context, not renewed full migration review.

## C. Backend bootstrap/runtime trace

`BackendApplication.java:7–12` is ordinary `@SpringBootApplication` wiring and `SpringApplication.run`; it has no bespoke repair/import/provisioning/remote call. Component discovery includes already reviewed conditional startup runners, so base configuration was compared with those consumers as context:

| Startup/runtime component | Current source behavior | Repository default |
| --- | --- | --- |
| Tenant first-admin initializer, `BootstrapAdminInitializer:19–59` | Runs only with its enable property; rejects incomplete configuration, locks/resolves an active organization and stops when any user exists. Uses validated password hashing. | `application.yaml:76`: false |
| Platform first-admin initializer, `PlatformAdminInitializer:13–60` | Conditional; does not overwrite an existing username or create another bootstrap admin when a platform user already exists. Validates/hashes the configured password. | YAML:81: false |
| Pilot provisioning runner, `PilotProvisioningRunner:10–24` | Conditional one-shot provisioning delegated to the previously reviewed service; logs identifiers, not passwords. | YAML:89: false |
| HKS scheduling configuration/scheduler | Scheduling is registered, but each tick checks scheduling AND dispatch enablement before invoking the worker. | YAML:130–131: both false |
| Application info contributor | `ApplicationInfoContributor.java:13–21` returns the application name and injected version only. | Version resource token; development fallback when property absent |
| Shutdown | Framework graceful server shutdown; configured 30-second lifecycle phase. No additional shutdown data repair in these targets. | YAML:41–43 |

Flyway **is enabled at ordinary backend startup** and will validate/apply pending migrations; this is normal, explicitly configured schema management, not a hidden repair task. Starting the application would therefore be a data-affecting action and was not done. Hibernate remains `validate`, never schema generation.

No bespoke async executor, transaction-manager replacement, serialization bean or timezone initializer is defined by the two newly reviewed Java files. Bounded annotation/configuration searches located the listed conditional runners and HKS scheduler; they do not certify all framework defaults. The existing `SecurityConfig:84` supplies `Clock.systemUTC()`. That clock does not set the JVM default timezone or rewrite `LocalDate.now()` callers. Shutdown completion of provider work under interruption still requires a later controlled runtime check, not an invented automatic-write defect.

## D. Application configuration matrix

The values below are **repository property defaults/requirements**, never deployed values. Environment placeholders were read as source text only.

| Area / source | Base configuration | `prod` effect / limit |
| --- | --- | --- |
| Property sources, base:5–10 | Optional working-directory `.env` and `backend/.env` property imports. | Not disabled by prod; OS environment has higher precedence. R4 is conditional provenance risk. No actual local file was opened. |
| Datasource, base:12–18 | Required `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`; PostgreSQL driver; Hikari schema `DATABASE_SCHEMA`, default public. | Prod:2–7 instead requires `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`. No baked-in DB credential/target. |
| ORM, base:24–27 | `open-in-view=false`, `ddl-auto=validate`. | Prod:8–10 retains validate. |
| Flyway, base:29–37 | Enabled; classpath migrations; validate-on-migrate true; clean disabled; URL/user/password may use separate `FLYWAY_*` placeholders. | Prod:11–19 uses `DATABASE_*` for both runtime and migrations, baseline-on-migrate false. Separate generic `FLYWAY_*` placeholders no longer select prod credentials unless the actual Spring properties are overridden. Privilege separation is an operator policy question. |
| Server / shutdown, base:39–43 | Port 8080; graceful; 30s phase. | No bind-host, TLS or forwarded-header strategy declared in these resources. Proxy/TLS behavior is deployment dependent, not a proved exposed-HTTP deployment. |
| Actuator, base:45–62 | Web exposure health/info only; no health details; readiness includes DB; env info disabled. | No prod expansion. Security context permits health/info and denies unspecified paths. No environment dump/debug endpoint enabled here. |
| CORS, base:67–69 | Exact localhost:5173 development origin. | Prod:26–28 requires origins. `CorsProperties` rejects empty, wildcard and literal null; credentials are not enabled by SecurityConfig. |
| JWT, base:70–73 | Empty secret fallback; lifetime 60 minutes. | Prod:29–32 requires secret. `SecurityConfig:86–93` refuses missing/short/known-placeholder secret and nonpositive lifetime; explicit development example is not a usable production-secret claim. |
| Bootstrap/provisioning, base:74–109 | Three opt-in switches false; identity/password inputs empty. | No prod switch override enabling them. Supplying opt-in properties causes real startup mutations; default startup does not. |
| Product media / subscription receipts, base:110–113 | Relative var directories. | Prod:21–25 requires deployment directories; no app-install path hardcoded. |
| Uploads, base:19–22 | Multipart file 2MB / request 3MB. | These are **not** a general JSON/Base64 body cap. E-document JSON DTO size is a different already reviewed boundary. |
| HKS transport, base:114–127 | Off; connect10s/read30s; response2,000,000 bytes; items2,000/window31days/identifiers100; HTTPS provider service URLs. | No prod automatic enablement. Binding validates positive/bounded properties and HTTPS. |
| HKS worker/write, base:128–138 | Dispatch false; scheduling false; poll30s/batch10/lease2min/max safe retry4/backoff30s–15min. | `saleDispatchEnabled` is additionally false in `HksWriteProperties:13–16`, despite no YAML entry; absence does not mean true or bypass. |
| Izibiz, base:139–151 | Transport off; connect10s/read30s; response5,000,000 bytes; app name; cache TTL7h30m; HTTPS test auth/e-Fatura URLs. | Account environmentProfile does not choose endpoints. Third e-Arşiv URL has a HTTPS TEST Java default but no YAML placeholder. All three endpoints must be selected coherently when later enabling production. Provider TTL guarantee is not independently certified. |
| Encryption keys | No ciphertext key literal or fallback in either YAML/example. | HKS credentials, HKS payloads and e-invoice providers require versioned deployment key properties, lazily, when crypto is used. Missing key refuses operation; it need not stop an otherwise idle application at startup. |
| Logging, prod:34–45 | Base does not explicitly enable diagnostic payload logging. | Root INFO fallback, configurable log path;20MB/30days/1GB archive limits; cleanup on startup. Explicit DEBUG/TRACE overrides and retention suitability need deployment review. No actual logs were read. |
| Date/serialization/proxy behavior | No explicit JVM/DB business timezone, Jackson timezone, generic JSON body limit or forward-header policy in these resources. | UTC injected Clock exists; Stage10-R6 business-day agreement remains unresolved. Default framework behavior is not evidence of a configured production defect. |

No active/default dev profile is selected by these files. Spring profile activation must be chosen externally; no deployed profile was inspected.

## E. Electron main/preload security trace

Startup registers the privileged `halerp` scheme (`index.ts:12–15`), installs its packaged handler after app readiness (:171–172), then creates a hidden-until-ready window. Dev uses the Electron Vite URL and opens DevTools only on that development branch (:163–165); packaged mode loads `halerp://app/index.html` (:167). Non-macOS all-windows-closed quits; macOS activation recreates a window (:212–219).

The packaged protocol checks host `app`, safely handles failed percent-decoding, resolves within the renderer root and rejects escaping/absolute relative paths (:17–32). It reads trusted packaged assets only. `serveIndexWithScopedCsp` narrows `connect-src` to self plus the validated configured API origin; bad/missing configuration leaves self only (:39–47). The lexical containment check is not a realpath/symlink security guarantee against a local actor who already controls installation resources; no renderer path-writing capability was found.

Window preferences are explicit: **contextIsolation=true, nodeIntegration=false, sandbox=true, webSecurity=true** (:122–127). All popups are denied (:139). The preload exposes a frozen named API, not generic ipcRenderer, fs, exec, process environment or shell access. `platform` is a constant string, not process access.

| Preload capability / main handler | Boundary / effect |
| --- | --- |
| version / `app:version` | App version only. |
| runtimeConfig / `app:runtime-config` | Configured API URL, source/config path and generic error; no credential-bearing URL accepted. |
| composeMail / `support:compose-mail`, :174–177 | Previously reviewed helper validates a plain address, truncates/escapes text and builds only mailto; this is the sole `shell.openExternal` path here. No arbitrary executable/protocol URL parameter. |
| savePdf / `document:save-pdf`, :180–185 | Resolves sender window; sanitizes filename; user native save dialog selects path; prints current webContents to PDF. No renderer-selected silent filesystem path. |
| saveCsv / `document:save-csv`, :187–192 | Sender window + string check +20,000,000-character cap; sanitized filename; user save dialog. No general read/write filesystem API. CSV formula protection is in the previously reviewed builder, not guaranteed for arbitrary raw caller strings. |
| exportSupportInfo / `support:export`, :195–208 | Allowlisted primitive diagnostic fields; OS/app identity; user-selected file; write with `wx`, no overwrite. No automatic environment serialization. |
| setUnsavedChanges / `unsaved-changes:set`, :140–154 | Validates sender webContents and boolean; intercepts window close and Ctrl/Cmd-R with discard prompt. Other reload mechanisms need later runtime verification. |

The navigation guard compares Node `URL.origin` (:156–160). Custom-scheme/opaque-origin equality is insufficient as a protocol-and-host allowlist; this is **S11-R1**, not a demonstrated XSS/RCE. Other IPC handlers do not check the requesting frame URL/main-frame identity; owner resolution and narrow handlers bound impact but do not establish document trust. If untrusted content is ever admitted into the same preloaded window, it could attempt the exposed named capabilities, typically involving a native dialog or mail composer. No source path proving hostile content reaches that window, arbitrary command execution, credential extraction or silent arbitrary-file access was established. Therefore native reachability remains a conditional runtime/security risk.

No native clipboard/file-reading/process-execution/auto-update IPC channel is added by these two runtime files. Credential material is not explicitly forwarded by preload. The application API target can be changed by the **operator/local environment or userData config file**, not a renderer configuration setter; compromise of that local configuration is a deployment-trust question, not a proven remote IDOR.

## F. Build/packaging/repository configuration

| Target | Static result |
| --- | --- |
| `backend/pom.xml` | Spring Boot4.1.1, Java21; JPA/Flyway/PostgreSQL/WebMVC/security/validation/actuator, optional Lombok and separately scoped testing dependencies. Compiler processors and Spring Boot repackage plugin; no deployment credentials, destructive database task or extra production profile activation. Resource version token is meant for Maven filtering; no build was run to certify generated resources. |
| `backend/mvnw`, `mvnw.cmd`, wrapper properties | Standard Apache bootstrap: URL-derived Maven cache, temporary download, extraction, optional repository/auth overrides, optional SHA-256 verification, auth cleanup before Maven. HTTPS Maven3.9.16 distribution pinned; wrapper3.3.4 only-script. No configured `distributionSha256Sum`; R5 covers this independent artifact-integrity limit. Wrappers can download/execute Maven if invoked; they were only read. |
| `desktop/electron.vite.config.ts` | Main/preload externalization; React renderer build at index.html; no widened env prefix or explicit secret replacement. No source-map=true override. No generated artifact was inspected or claimed validated. |
| `desktop/tsconfig.json` | Strict/no-unused checks, ES2023/ESNext/Bundler; includes renderer, main, preload and config; node/Electron/vite client types. Compiler not run. |
| `desktop/package.json` | Dev/build/typecheck/test commands defined; Windows package script invokes build + NSIS. Packaging includes out + package manifest, ASAR; install-directory choice, shortcuts, preserves appData on uninstall. No script here drops business data or starts a live integration. Runtime React dependencies are placed in devDependencies but renderer bundling supplies them; that categorization alone is not a missing-runtime-dependency defect. |
| `desktop/package-lock.json` | Lock v3, matching root dependency declarations; pinned transitive versions, registry URLs, integrity hashes, optional platform variants, engines/hasInstallScript/deprecation metadata all inspected. Metadata declaring install scripts is not inspection of their downloaded implementation. Dependency CVEs/current advisories/signing were not queried. |
| `desktop/index.html` | Static CSP restricts scripts/object/base/fonts; inline styles allowed; dev connect-src includes HTTPS/localhost. Packaged handler replaces connect-src. CSP meta/template is not an origin check for native IPC. |
| `.gitignore`, backend/desktop ignore files | Local env, generated builds, data/backup/support/temp artifacts excluded; explicit example templates permitted. Ignore rules are not evidence that git history/install media contain no secrets. No actual ignored files inspected. |
| `.gitattributes` | LF Unix/CRLF CMD wrapper rules; WSDL bytes deliberately not normalized, supporting prior pinned-provider resource hashes. |
| `.env.example` files / config example | Explicit development placeholders/loopback URL and reserved invalid deployment-host example; no deployed secret read. Packaged main does not automatically use the config example and has no silent localhost fallback. Do not reuse example signing-key text in deployment. |
| `AGENTS.md` | Instruction/documentation target, not startup logic. Monetary/tenant/ledger/Flyway/integration/audit requirements retained. No architecture was changed. |

No signing/publish/update policy is established by the package config. The lock contains builder/updater-related libraries; that does **not** prove runtime auto-update is enabled. Root package engines/install-tool compatibility, signing, fuse hardening and final artifact contents are later packaging checks/product decisions. They are not counted as defects solely because no build was performed.

The whole shared stylesheet was inspected: layout/control/focus/disabled/error states, responsive grids, dialogs/overlays, tables, catalog/report/calendar/admin additions, and final print cascade. A static inline SVG data URL is not external content. Later print rules replace older generated header styling and retain explicit document/letterhead/signature presentation. No new CSS root causing a demonstrated business action/authorization or stale-entity error was established. Pagination, rendering at supported sizes and PDF page breaks still require later visual checks; CSS visibility is never an authorization control.

## G. Operations/data-tooling review

These are deliberately privileged **local operator/developer tools**, with no HTTP/renderer entrypoint identified. Their source effects were traced; none was executed.

| Tool | Intended input/target | Filesystem/data/network effects and protections |
| --- | --- | --- |
| Backup,74lines | Operator-selected DB settings and backup directory; PostgreSQL client tools required. | Validates host/name/port/retention, requires password presence without printing it; dump to partial, exit/nonempty/TOC checks, rename, SHA-256 metadata, retention deletion. Restores PGPASSWORD on exit. Archive contains business data; ACL/encryption/off-host storage are operational questions. TOC check is not a complete recovery drill. |
| Restore,63lines | Mandatory archive/target/exact `REPLACE:<target>` confirmation; optional missing-target opt-in. | Direct-child/naming/existence preflight, TOC before replacement, validates DB identifier, safety backup, force-drop/create/restore, public Flyway post-check. No live-service defaults embedded. **C1:** child backup can delete selected input. **C2:** expected version default24. Post-drop restore is not transactional/auto-rollback; R2. |
| Support bundle,73lines | Operator-selected log/output/health URL; default local readiness endpoint. | Would make a10s readiness GET, collect Java/OS/config-presence metadata, five recent log tails bounded to2,000lines, regex-redact, zip, clean own temp directory. No .env/dump collection, no provider call. Redaction limitations R3. GET was not performed. |
| Official catalog extraction,87lines | Developer-provided local PDF, expected PyMuPDF version/pinned SHA-256 and page count. | Offline extraction/whitelisted units/page row counts; deterministic source identities/UUIDs, escaped CSV/SQL + provenance JSON. Writes generated files but never connects to DB/fetches reference URL. ON CONFLICT source identity supports seed replay; assertions depend on normal Python execution (not `-O`). No historical migration edit/seed execution authorized. |

Backup retention filters all HALERP-pattern dump/json files in the chosen directory, not just the current DATABASE_NAME. Shared directories therefore share one retention policy. This fact is part of C1's source chain; no additional root is counted for the same cleanup. Restore hash verification is an explicit manual runbook step (`BACKUP_RESTORE.md:42`) rather than code enforcement. Scripts temporarily use PGPASSWORD for PostgreSQL subprocess authentication, not cleartext password command arguments; dumps and support outputs still need operator-controlled permissions. Error strings come from local tool failures and can include diagnostic paths/server detail; no actual tool error/credential contents were obtained.

## H. Remaining migration review

Only these four receive Stage 11 full-file migration credit. All migration source is immutable; no SQL was executed or rewritten.

| Migration / exact extent | Definition | Current effect through V53 |
| --- | --- | --- |
| V1,1line | `CREATE EXTENSION IF NOT EXISTS pgcrypto`. | Not later dropped in migration history. Extension creation requires appropriate migration-role privileges; not an external HKS/provider write. |
| V2,46lines | UUID organization/company/branch hierarchy; required timestamps; active default; name/code/contact lengths; organization-global code unique, branch code unique within company; FKs and scope/active indexes. | Base columns persist. V40 adds mode-policy/default-mode fields and consistency CHECK. JPA column lengths/nullability for these base entities match the inspected schema; no new rename/size drift found in the bounded chain. |
| V11,39lines | Scoped username uniqueness; password-hash255/user identity sizes; five tenant roles; user/branch assignment independent FKs + pair unique + indexes. | V18 adds security version; V27 creates separate platform users; V38 adds `(id,organization_id)` user uniqueness for subscription composite FK, **not** branch-assignment tenant ownership. No later user_branch_access composite owner FK/trigger was found. Stage1-R5 remains a database defense-in-depth gap; reviewed writers reject foreign branches. |
| V18,4lines | BIGINT security_version required, default0, CHECK nonnegative. | Current AppUser field is long/non-null; no later removal/redefinition. Provides stored revocation epoch, not automatic optimistic concurrency/versioning. Existing Stage1 revocation race remains its own prior risk. |

V11's role CHECK intentionally contains tenant roles; Java `UserRole.SUPER_ADMIN` is used with the **separate** platform principal/table introduced V27. Absence of SUPER_ADMIN from tenant role CHECK is not a new schema defect. No business physical-delete cascade or destructive bulk rewrite is introduced by these four targets.

## I. Cross-migration reconciliation

All **53 migration identities V1–V53** come from the cumulative ledger and are now cumulatively fully covered. This stage performed bounded DDL add/drop/alter/index/function/trigger searches across that history, followed by actual ranges needed to determine the current definitions. A header search locates a replacement; it does not prove the whole migration or dynamic SQL execution. Prior full-file reviews supply the wider module analysis. No new full-file credit outside the four pending migrations was granted.

| History/invariant | Authoritative current source / conclusion |
| --- | --- |
| Organization/user base schema | V2/V11 + V18 + V27 + V38 + V40 retained as above. V38 strengthens subscription tenant FKs without changing grant-table semantics. No V53-era automatic fix of Stage1-R5. |
| Lot origins | V15 origin CHECK superseded by V17 transfer form, V25 opening form, then **V40:137–168** consignment/acquisition form. Only V40 is the current origin definition; it still requires transfer producer NULL. Stage4-C1 remains active; do not report the old V15 shape as current. |
| Inventory types/signs | Extensions V14/V16/V17/V25 culminate in **V40:170–185**, retaining purchase/consignment/reversal/sale/adjustment/waste/transfer/opening pairs. Matches current InventoryMovementType values. No zero movement allowed by final sign CHECK. |
| Unit expansion | **V32:27–40** replaces relevant unit CHECKs with KG/PIECE/CRATE/BOX/BAG/BUNCH. Earlier narrower unit lists do not constrain current schema. Existing later consignment/allocation schemas are interpreted using their prior reviews. |
| Financial types/signs/reversal links | V8 → V25 opening pairs → **V50:11–37** settlement pair. Final movement list matches current FinancialMovementType; original settlement nonnegative/reversal nonpositive; signed opening values nonzero. SQL supports valid movement types that Stage6 reports/UI omit; schema does not repair those query/label roots. |
| Number identity | V30 replaces global lot-number uniqueness with organization numbering and width-safe atomic counter/identity triggers. V31 migration-only legacy recognition raises, never lowers, counters. V50/V51 extend supported document types. V35 subscription reference is a separate fixed-width sequence formatter; **Stage10-C10 remains**, not counted again. |
| Subscription history | V29 snapshot protection survives the V34 duration-value/unit rename and replacement history function; V38 hardens creator/approved-order scope. Old duration_months definitions are not authoritative after V34. |
| Audit | Append-only trigger from V13 remains; entity CHECK repeatedly expanded, ultimately V52; catalog-scope/actor additions from earlier migrations persist. SQL enum expansion does not update Java metadata allowlists, so S10-C1 is unchanged. |
| HKS scope triggers/unique indexes | V43's notification scope function is replaced deliberately by V48's sale-capable function; active-source uniqueness and physical-binding append-only/tenant checks remain as previously reviewed. No accidental second definition assumed from historical CREATE text. No provider semantics re-review. |
| Settlement states | **V50:99–110** remains current: REVERSED confirmation/reversal evidence and exclusive NEEDS_REVIEW metadata. No V51–53 correction. Stage7 NEEDS_REVIEW reversal failure remains safely transactional per prior review, not a new Stage11 finding. |
| E-document invariants | V52 account/submission composite ownership FK + trigger and organization legal-number unique remain. **V53:4–18** drops document-type default, allows receiver alias NULL, adds type-aware CHECK and CANCELLED; retained V52 blank-alias CHECK evaluates NULL permissively, not a contradictory NOT NULL. Sale index is not per-sale active uniqueness. V53 sale-tenant trigger coexists with account trigger. Stage9 issuance/session findings remain unchanged. |

No later DROP was found for the authoritative protections named above. Duplicating ownership verification in a FK and trigger is intentional protection, not a defect. Bounded inspection found no additional distinct infrastructure migration root to count. This is not a PostgreSQL execution/constraint-plan proof. Any proposed schema remedy must be a **new forward migration**, never editing V1–V53.

## J. Configuration-to-code consistency

HKS prefixes `halerp.hks.transport` and `halerp.hks.write` match YAML. The scheduler checks general write and schedule switches; **saleDispatchEnabled has its own Java false default**. Its missing YAML shortcut is not a write-enable defect. Ordinary Spring property binding can supply `halerp.hks.write.sale-dispatch-enabled`; current absence remains fail-closed. Prior Stage8 per-operation gates remain the authoritative detailed write matrix.

Izibiz prefix `halerp.einvoice.transport` matches YAML, and default enablement is false. Java's e-Arşiv endpoint default supplies the omitted third endpoint; configure `halerp.einvoice.transport.earchive-endpoint` explicitly along with authentication/e-Fatura when required. The YAML comment saying production overrides “both” describes only the two listed shortcuts; it is incomplete guidance for all three operation families. This is an operational configuration question, not a claim that current disabled defaults send production credentials anywhere. Account environmentProfile is metadata, as Stage9 established.

Key providers require property families `halerp.hks.encryption`, `halerp.hks.payload-encryption`, `halerp.einvoice.encryption`: `active-key-version` and `keys.<version>`. They reject missing/invalid versions/Base64/non32-byte keys and provide no embedded/fallback key. They resolve lazily rather than reading real environment at review time. No key material is in this report. Configuration must retain old key versions for old ciphertext; rotation behavior stays the prior-stage review.

Desktop main resolves **HALERP_API_BASE_URL → userData/config.json → localhost8080 only in development → clear missing-config error** (:75–109). HTTPS remote/HTTP loopback are permitted; URL userinfo/query/fragment rejected. Previously reviewed renderer startup (:13–20) obtains that runtime value and configures the API client before rendering; it does not independently choose a different Vite env API target. CSP uses the configured origin. Runtime path prefixes are allowed and client concatenation remains its previously reviewed contract.

Multipart2/3MB does not limit sale Base64 JSON bodies. Existing e-document DTO/parser size limits remain independent; general server/proxy request limits need later verification. No evidence of a silently enabled write worker, account-profile-controlled endpoint switch or missing-key fallback was found in these infrastructure sources.

## K. Secret/security hygiene findings

All 32 text targets were inspected for credential/key/token/connection-string behavior. Source contains placeholder names, deliberate development examples and public provider/registry URLs; no usable production credential/private key/certificate was established. Actual .env/userData configuration, OS env values, deployed logs, downloaded packages and git history were not opened. No secret-looking value is reproduced here.

Application resources have no default DB credential, encryption key or enabled provider write switch. Bootstrap passwords default empty and bootstrap disabled. The example JWT text is a development placeholder, not a generated deployment key; copying it is operator misuse that cannot be certified absent or safe from static code. Security startup performs length/known-placeholder checks, not an entropy guarantee for arbitrary strings.

Desktop URL validation rejects credentials in authority/query/fragment; support diagnostic exporter selects named primitives, not tokens/UBL/env objects. That allowlist does not sanitize arbitrary strings placed inside an allowed field or establish maximum JSON size. Narrow callers and local save dialog mitigate; no concrete secret-bearing reviewed caller was found.

Support log redaction is heuristic and has unmatched shapes (R3). Maven download metadata uses HTTPS and npm lock entries integrity hashes; neither establishes current vulnerability status. Default actuator exposure is limited and health details hidden. Explicit future logging/profile/switch overrides need separate deployment checks; no deployed insecure setting is invented.

## L. Confirmed defects

These are **two independent operator-tool roots**, not remotely reachable business authorization defects. The complete static call path supports each consequence without executing a recovery action.

### S11-C1 — Medium: restore safety backup can delete its selected input before replacement

- **Exact locations / component:** [Restore-HalErp.ps1:42](../../scripts/Restore-HalErp.ps1#L42), `Restore-HalErp` safety-backup call; [Backup-HalErp.ps1:63–66](../../scripts/Backup-HalErp.ps1#L63), retention cleanup. Restore input restriction :22 and ordering :34–35/:44–52 complete the path.
- **Evidence:** Restore requires the input archive in the same backup directory, verifies its TOC, then invokes Backup-HalErp with that directory and no retention exception. Backup's default retention is14days (:4); cleanup selects **all** matching dump/json files older than cutoff, including the selected archive. It successfully returns. Restore then drops the target, creates a new database and asks pg_restore to read the now-deleted archive.
- **Realistic scenario:** Operator places a valid older retained/archive backup back into BACKUP_DIRECTORY with an old LastWriteTimeUtc, confirms replacement of an existing database and runs restore. Preflight succeeds; safety backup cleanup deletes the requested old input; replacement proceeds; pg_restore fails because the file disappeared. This path does not require concurrency or malicious input.
- **Affected workflow/data:** Disaster recovery / historical restore. The target has been replaced with an empty newly created database, the selected archive is lost locally and recovery is interrupted. A fresh safety backup of the former target normally survives, so permanent loss of all target data is **not** claimed. Operator privilege/exact confirmation bounds severity to Medium.
- **Smallest safe correction:** Add an explicit no-retention mode for restore's safety backup, or a protected-input exclusion covering archive and metadata. Revalidate selected input immediately before destructive replacement; retain it through successful verification. Do not merely lengthen retention or delete safety history. No application/schema change is required.

### S11-C2 — Low: schema-version default reports a current successful restore as failed

- **Exact locations / component:** [Restore-HalErp.ps1:7](../../scripts/Restore-HalErp.ps1#L7), parameter `ExpectedSchemaVersion`; :54–59, post-restore version comparison/error exit.
- **Evidence:** Default is literal24. After restore, latest successful public Flyway version must equal that value. The current repository migration history reaches53. The supported runbook example ([BACKUP_RESTORE.md:52–55](../production/BACKUP_RESTORE.md#L52)) supplies no ExpectedSchemaVersion; its narrative also retains an older expected-version reference (:44).
- **Realistic scenario:** Operator restores a valid V53 backup using the documented basic invocation, with an otherwise successful pg_restore. The target is already restored, but comparison53 !=24 throws and exits1. Automation/operator receives failure instead of completion and may retry an already completed replacement.
- **Affected workflow/data:** Recovery status and automation reliability. This mismatch alone does not corrupt the restored records or roll them back. A successful source backup still reflects its own schema version; older-version restores may legitimately be intentional.
- **Smallest safe correction:** Require ExpectedSchemaVersion explicitly in recovery invocation and update the runbook to match that input, rather than permanently hardcoding the latest repository version. Perform whatever compatible version/metadata preflight is feasible before replacement and report whether failure occurred before or after restoring data. Changing the default to53 is a smaller immediate patch but retains the same future/older-backup ambiguity.

## M. High-confidence risks requiring later verification

| ID / severity | Source evidence and uncertainty | Bounded later action |
| --- | --- | --- |
| **S11-R1 / Medium — custom-origin navigation/native trust** | Main:156–160 compares Node URL.origin for `halerp://app`. Node WHATWG non-special scheme origins serialize opaquely; comparing them cannot distinguish all other opaque/custom/file origins. Main:173–208 handlers omit frame-origin validation except dirty channel's sender check. No source path proving hostile navigation into the preloaded window was found; actual Chromium navigation/preload behavior was not executed. | Verify packaged scheme/file/data/other-host navigation, redirects/subframes and IPC senderFrame handling offline. If guard admits other documents, require exact scheme+host (safe URL parse), main-frame/document allowlist for native handlers. Preserve sandbox and native dialogs; do not invent XSS/RCE. |
| **S11-R2 / Medium — recovery after post-drop failure remains manual** | Restore:44–55 force-replaces then restores without transaction/automatic recovery; TOC check is not body-integrity validation, expected-version check is after replacement, hash comparison remains runbook step. Non-public DATABASE_SCHEMA is supported by YAML but script checks public history only. | In an authorized disposable environment later, exercise corrupt/truncated archive, restore failure and non-public schema; verify selected archive/hash before replacement, preserve/recover safety backup and keep application stopped. This is intentional privileged replacement with a failure window, not a remote exploit or proof of partial failure today; C1/C2 are counted separately. |
| **S11-R3 / Low — support sanitization is not complete for all log formats** | Collect-SupportBundle:12–20 key-value regex stops at whitespace/comma/semicolon and JSON regex does not parse escaped quoted values; XML credential elements are not a covered shape. Default bounded log tails may contain untrusted diagnostic strings; no actual secret-bearing log was inspected. | Later synthetic fixtures only: multiword/escaped values, SOAP/XML tags and provider error echoes. Preserve bounded collection and presence-only env reporting; sanitize whole structured fields or omit risky diagnostics. No confirmed provider credential leak. |
| **S11-R4 / Low — developer property imports remain eligible in prod** | Base YAML:5–10 imports local .env files unconditionally; prod adds required settings but does not remove imports. If a stale developer file is present in the working directory and a higher-priority setting absent, its values can participate in production configuration. No such deployed file/value was read, and prod does not default-activate itself. | Later isolated property-binding fixtures with dummy values verify precedence/profiles and ensure installer/service uses intended config sources. Decide whether local developer imports should be profile-limited; never silently substitute example key text. Configuration provenance risk only. |
| **S11-R5 / Low — Maven bootstrap distribution has no configured independent digest** | wrapper properties:3 pins HTTPS version but contains no distributionSha256Sum; mvnw:225–245/CMD checksum path validate only if provided. Network download/installed tool integrity was not evaluated. HTTPS/pinned version reduce risk; no tampering/unsafe transport default is alleged. | Later approved build-tool verification checks trusted published digest and wrapper provenance; configure supported digest if policy requires, preserving upstream wrapper behavior. Do not rewrite the wrapper or claim a CVE from dependency metadata. |

These risks are not new confirmed defects and are not a claim that production has the prerequisite configuration/content/failure. Prior Stage10-R6 clock agreement and Stage9 provider error/session/state risks remain in their original records, not added to this count.

## N. Correct protections worth preserving

- Hibernate validate, Flyway validation/clean-disabled, no default dev profile, and required prod datasource/CORS/JWT/storage settings.
- Disabled bootstrap/provisioning/provider switches; additional default-off HKS sale dispatch switch; mandatory deployment encryption keys with no fallback.
- Actuator health/info allowlist, hidden health details/env info, ordinary UTC Clock and explicit graceful shutdown.
- Electron isolation/sandbox/webSecurity, popup denial, packaged resource containment and scoped API CSP; runtime remote HTTPS and credential-bearing URL rejection.
- Narrow frozen preload/native API, safe mailto construction, user save dialogs, CSV bound, support allowlist and no generic Node/exec/filesystem bridge.
- Recovery exact target confirmation, archive directory/naming constraints, temporary backup publication, password-variable restoration, safety backup and immutable historic SQL.
- Persistent UUID/FK/uniqueness/security-version schema, later tenant FK hardening, width-safe business counter and expanded movement CHECKs.
- Locked dependency metadata, generated/data/env exclusions, immutable provider resource bytes and data-preserving NSIS uninstall.

## O. Prior-stage follow-up

| Prior root/question | Stage 11 result; no recount |
| --- | --- |
| **Stage9 S9-C1 HIGH Izibiz session cache isolation** | **Open, unchanged.** YAML transport defaults false, mitigating live provider reachability under untouched defaults. Enabling transport later makes prior complete source path relevant. Session cache was not re-reviewed, fixed or erased. |
| **Stage10 S10-C1 e-document audit metadata mismatch** | **Open, unchanged.** Generic runtime wiring does not change AuditService whitelist. V52 expands SQL entity types, not Java metadata fields. Default-off transport limits live requests but is not an audit correction. |
| **Stage4 C1 transferred-consignment producer loss** | **Open, unchanged.** V40 remains final lot origin CHECK and requires transfer producer NULL. No later migration fixes it. A correction needs a new migration plus the prior application/ancestry/backfill plan. |
| **Stage7 NEEDS_REVIEW reversal/V50 conflict** | **Open, unchanged.** V50 exclusive review metadata CHECK survives through V53; safe transaction failure documented previously remains. Do not edit V50. |
| **Stage9 V52/V53 issuance/identity constraints** | **Unchanged.** Account/sale tenant protection and legal-number uniqueness remain; sale index is not active-document uniqueness. No implicit bootstrap/config lock resolves previously confirmed issue race. |
| **Stage10 C10 subscription number width** | **Open, unchanged.** Separate V35 formatter survives; width-safe V30 counter does not replace it. New forward migration required. |
| **Stage1 R5 assignment database scope** | **Still open as defense-in-depth risk.** Full V11 inspection and later-history search establish independent FKs only. V38 creator scope is specific to orders. Existing writers enforce ownership; no new public foreign assignment path demonstrated. |
| **Stage1 R1 service boundaries** | No new business-ID HTTP service introduced by the two bootstrap/support targets or local ops tools. Conditional provisioning remains a trusted operator startup boundary with prior validation; no new reachable IDOR. |
| **Stage8 provider write gates / Stage5 cancelled sale HKS root** | Default-off general/schedule/sale gates confirmed; no infrastructure bypass found. These defaults mitigate live dispatch, not business lifecycle defects when enabled. Prior per-write matrix remains authoritative. |
| **Stage10 R6 business-day agreement** | Base/prod do not establish JVM/DB/user zone agreement. UTC Clock bean is present but JVM LocalDate callers remain default-zone based. **Still open**, neither a new Stage11 defect nor evidence of an actual off-by-one report. |

## P. Minimal corrections

| Priority | Correction | Preserve |
| --- | --- | --- |
| 1 — S11-C1 | Disable retention during safety backup, protect selected input+metadata and recheck before target replacement. | Named target confirmation, fresh safety backup, ordinary scheduled backup retention, no deletion of recovery history. |
| 2 — S11-C2 | Make expected schema version explicit in script/runbook, distinguish post-restore validation failure from preflight failure. | Legitimate older-schema restoration, Flyway immutable history, no automatic repair/clean. |
| Conditional R1 | After offline runtime verification, exact navigation scheme/host plus requesting frame trust for native IPC. | BrowserWindow sandbox/isolation, denial of popups, scoped CSP, bounded capabilities and user dialogs. |
| Conditional R2/R3 | Preflight archive integrity/schema targets and synthetic redaction coverage; document manual failure recovery. | Secret-free metadata, bounded support tails and operator privilege boundary. |
| Configuration questions R4/R5 | Decide developer property-import scope and trusted wrapper checksum policy using dummy config/artifact fixtures. | Deployment-owned keys/settings and normal framework/upstream wiring. |

No correction was implemented. Any schema response to prior migration findings must use a new migration; none is needed for the two new tooling defects.

Unresolved operational/product questions: who may enable first-admin/provisioning and how is one-shot config removed; whether runtime/migration roles must differ in prod; intended DB schema/business timezone/proxy/body-limit policy; production selection of all three provider endpoints; backup retention/off-host/ACL/encryption and recoverability targets; signing/update/fuse policy; intended native-navigation allowlist and all unsaved reload paths. Source cannot determine actual deployed answers or provider/legal guarantees.

## Q. Regression/runtime checks to perform later

These are recommendations only. None was run, and runtime/provider/database actions require separate authorization.

| Area | Check / expected protection |
| --- | --- |
| C1 selected archive | Fake command/filesystem fixtures or authorized disposable restore: old selected dump+metadata survive nested safety backup retention; no target drop when selected input missing/changed. Same directory can contain old backups for multiple DBs without destroying protected input. |
| C2 schema expectation | Dummy V53 metadata succeeds with explicit53; intentional older expected version remains supported; missing/wrong version is clearly classified and preferably preflighted before destruction. |
| Recovery failure | Authorized disposable DB only: corrupt archive/hash mismatch/pg_restore error/non-public schema/DB client failure; safety backup recoverable, application kept stopped, no success claim on partial restore. |
| Electron trust | Offline packaged window fixture: halerp app vs other host, file/data/custom/HTTPS, navigation/redirect/subframe requests, bridge origin; reject unauthorized native calls while normal mail/PDF/CSV/support flows work. No live ERP/provider required. |
| Runtime URL/CSP | Dummy env/file/dev/packaged combinations; packaged missing-config error; reject credential/query/fragment/remote HTTP, accept HTTPS/loopback; CSP allows only configured origin. |
| Defaults/property binding | Isolated property fixtures: base/prod, all three bootstrap toggles, HKS transport/dispatch/schedule/sale switches, three Izibiz endpoints, missing/invalid dummy key versions. Assert all integration write paths remain default-off; do not call providers. |
| Startup/stop later | Approved disposable run: generated version token, health exposure, disabled provisioning no mutation, explicit opt-in behavior, graceful shutdown and worker interruption; account for automatic Flyway startup. |
| Support sanitization | Synthetic multiline/multiword/escaped/JSON/XML credentials, bearer/JWT/URL userinfo, untrusted diagnostics; no sensitive value copied; environment presence only; bounded output. |
| Migration chain later | Approved disposable V1→V53 upgrade/validation, fresh install vs upgrade, final enum/nullable alias/tenant FK/trigger behavior and expected failures for prior roots. Never repair history/edit applied SQL. |
| Packaging later | Approved build/artifact inspection for resource filtering, no secret/example env injection, expected runtime deps/ASAR/IPC restrictions, signed installer policy, Node compatibility and no surprise update behavior. |
| Clock/UI/export later | Fixed-clock Istanbul-midnight tests for prior R6; supported window sizes/keyboard reload unsaved handling/PDF print cascade/page breaks/large CSV. No static CSS defect is presumed from absence of visual execution. |

## R. FINAL COVERAGE RECONCILIATION

[FINAL_COVERAGE.md](FINAL_COVERAGE.md) and [metrics.json](metrics.json) record the documentation assertions. They compare all identities with Stage0 and all old field values with Stage10; they do not execute or test HAL ERP behavior.

| Completion measure | Result |
| --- | ---: |
| Starting NOT_REVIEWED | 32 |
| Newly fully inspected | 32 |
| Full-file text lines | 10,099 |
| Deduplicated source-context lines | 1,541 |
| Documentary context lines, separate | 87 |
| Cumulative reviewed | **1,107 / 1,107** |
| Remaining NOT_REVIEWED | **0** |
| Duplicate / missing / extra original inventory identities | 0 / 0 / 0 |
| New confirmed Critical / High / Medium / Low | 0 / 0 / 1 / 1 |
| New risks Medium / Low | 2 / 3 |

Every prior Stage0–10 coverage field was preserved, except the authorized cumulative-state transition for the exact32 pending paths. No previously reviewed file receives Stage11 full-file credit. Full original-inventory static coverage was **honestly achieved**; runtime correctness and the existing defects remain unresolved. Review-created documentation/helpers are outside the fixed original1,107-target inventory.

Commands used were read-only git status/rev-parse, rg/type and documentation-only Python source reading/DDL extraction/ledger assertions, plus writes confined to this new report directory. PowerShell was blocked by local group policy; CMD source reads worked. Some overly large source output was truncated and recovered by bounded rereads; failed range/search invocations did not grant inspection credit. No Maven/npm command, application bootstrap, effectful operator script, migration or external request was run.

**Stage11 ends here. Stage12 final reconciliation requires the user's approval.**
