# A-to-Z re-audit Wave 3 remediation

Date: 2026-10-02. Baseline: clean `develop`, HEAD `527691bbe6d39eea4fb42fddb970d913a4ed74c4`.
Scope: F07, F11, D01-D04, T06, RP01, RP02 only. Wave 1/2 closures are preserved. No application, desktop business, provider or migration source was changed. This checkpoint does not authorize live data reconciliation, repair, provider certification or production release. Changes are uncommitted.

| Item | Type | Original problem | Verified correction | Status |
|---|---|---|---|---|
| F07 | MEDIUM tool defect | Stage4:S4-C1 used unsupported MIN(uuid) on PostgreSQL 17. | Aggregate UUID text with cast-back only when identity cardinality proves uniqueness; conflicting producer identity remains null/AMBIGUOUS. | CLOSED |
| F11 | MEDIUM tool defect | Stage8:S8-C6 referenced nonexistent converted_receipt_id. | Select/group by converted_goods_receipt_id, retaining the separate consignment relation and intent-review semantics. | CLOSED |
| D01 | Stale documentation | Installation/release/support described V24. | Use the schema packaged with the selected release; explicit current references are V59 and restore expectation remains operator-supplied. | CLOSED |
| D02 | Stale documentation | Manual organization insertion and implicit bootstrap guidance were obsolete. | Document audited SUPER_ADMIN provisioning, explicit platform/tenant bootstrap switches and safe default/idempotency behavior. | CLOSED |
| D03 | Stale documentation | Prerequisites described log-only write access. | Document persistent media/receipt storage, temporary storage and explicit least-privilege writable locations. | CLOSED |
| D04 | Stale documentation | Desktop config location was inferred from installer display name. | Document authoritative Electron userData/configPath resolution and application-name versus productName distinction. | CLOSED |
| T06 | Test coverage gap | SQL text contracts did not execute the detector. | All 28 sections execute on V59 with a restricted role; seeded classifications and committed nonmutation proof pass. | CLOSED |
| RP01 | Release process gap | No checked-in CI enforced critical contracts. | Two-job GitHub Actions workflow with exact safe selections, disposable PostgreSQL, desktop build/package, source contracts and local provenance verification. | CLOSED |
| RP02 | Release process gap | Artifacts lacked commit/hash provenance. | Pre-build receipt plus write-once manifest and repeatable verification of HEAD/build inputs/artifact identity, sizes and hashes. | CLOSED |

## F07: PostgreSQL-compatible identity evidence

The current detector independently confirmed two MIN(uuid) expressions in Stage4:S4-C1, a PostgreSQL 17 SQLSTATE 42883 failure. The ancestry aggregate needs a proven unique producer and one eligible terminal receipt, not an arbitrary UUID selected from conflicting history.

The producer result uses COUNT(DISTINCT producer_id)=1 before MIN(producer_id::text)::uuid; conflicts return null rather than a misleading representative producer. Terminal receipt extraction similarly requires exactly one eligible terminal row. Existing cycle, missing-source, depth, organization, product and acquisition checks still govern SAFE_PROVEN. Output never authorizes automatic repair: safe proposals still require operator approval.

Real PostgreSQL fixtures prove empty/no candidate, one safe producer-backed chain, repeated identical producer across multiple ancestry rows, conflicting producers (count=2, null proven producer, AMBIGUOUS/NO), and tenant/product lineage mismatches. Fixtures are inserted normally at V56, then migrated through V57-V59, preserving actual historical null ownership. Later intermediate ownership is populated only through valid synthetic V59 fixture updates. No migration, trigger or constraint is edited or disabled.

## F11: conversion relation and historical meaning

V42 defines converted_goods_receipt_id and converted_consignment_receipt_id separately. The current InboundShipmentDraft maps those columns, and convert selects the goods relation for PURCHASE and the consignment relation for CONSIGNMENT. Subsequent migrations do not rename the goods column. The obsolete converted_receipt_id was a DTO-level generic identity, not the database column.

Both SELECT and GROUP BY now use the actual goods column. This section inventories operator-intent uncertainty; it is not a corruption/coherence detector. Consequently, coherent purchase/consignment conversions are returned as UNKNOWN_OPERATOR_INTENT/AMBIGUOUS, never falsely classified as corrupt. Tests verify both relation identities, an unconverted draft with null relations, a separate organization's draft, and exclusion of a wrong-organization audit entry from the event count. A CONVERTED row with a missing required relation is rejected by the actual current schema rather than inserted as an impossible fixture.

## Executable read-only coverage

`HistoricalReconciliationPostgresTests` owns two disposable PostgreSQL 17.11 Testcontainers: a fresh V59 database and a seeded V56-to-V59 historical database. Connections are derived exclusively from owned container host/mapped-port/database identity. Flyway migration validation remains enabled and clean is disabled.

The harness splits only at the pack's explicit finding-section markers and submits each complete section to PostgreSQL; it does not implement a SQL parser. Twenty-eight named dynamic tests execute all sections on fresh V59. A second full-pack execution on committed seeded V59 compares every public table's data digest, sequences, columns, relation inventory and function definitions before/after commit.

Execution uses a dedicated NOLOGIN/NOSUPERUSER/NOCREATEDB/NOCREATEROLE role through SET ROLE, with schema USAGE and table SELECT only, in read-only transactions. Privilege inspection proves no INSERT/UPDATE/DELETE/TRUNCATE privilege on any business table, without attempted business-table DML. Separate schema/temporary CREATE probes are rejected with SQLSTATE 42501. Neither detector execution creates schema objects nor changes business data or sequence state. Role creation and synthetic fixture writes are deliberate disposable test setup only.

Result: 28/28 sections execute successfully; zero section failures. The class has 37 passing tests including classification/permission/nonmutation checks. The original source contract still reports 28 candidates: seven definite, 21 potential, 28 read-only sections.

Historical reconciliation remains **PREPARED / LIVE DATA NOT SCANNED**. No historical customer classification is certified from synthetic fixtures, and no repair SQL or live query was produced.

## Documentation corrections

Only these production runbooks changed:

- `docs/production/INSTALLATION.md`
- `docs/production/RELEASE.md`
- `docs/production/SUPPORT.md`

V24 assumptions were removed. Operational wording follows the packaged candidate schema, currently V59; restore ExpectedSchemaVersion remains explicit and must match the selected compatible archive/release. Release verification uses focused CI selections rather than an unrestricted Maven suite.

Normal tenant creation uses POST /api/platform/organizations with platform SUPER_ADMIN authorization and a second service identity check. It atomically creates organization/company/branch/admin/access/catalog/subscription. First-platform initialization explicitly uses HALERP_PLATFORM_ADMIN_ENABLED=true; existing-tenant bootstrap explicitly uses HALERP_TENANT_BOOTSTRAP_ENABLED=true. Both default false. Tenant bootstrap alone does not provision organizations or overwrite existing users. The existing one-shot operator provisioning runner is acknowledged without introducing manual database mutation as normal setup.

The service identity needs explicit restricted writable log/media/receipt paths and JVM/multipart temporary space. Production PRODUCT_MEDIA_DIRECTORY and SUBSCRIPTION_RECEIPT_DIRECTORY are required persistent roots, separate from installation. Database dumps alone must not be assumed to contain those bytes. No broad ACL or deployment topology change is prescribed.

Desktop configuration follows join(app.getPath('userData'),'config.json'); the displayed/bridge configPath is authoritative. The package name hal-erp-desktop and installer productName HAL ERP are distinct. Documentation does not infer the writable directory from the window/installer title or prescribe an inaccurate fixed Windows path.

Seven documentation/CI contract tests pass against current source and parsed workflow YAML.

## CI design and local rehearsal

Hosting is GitHub, confirmed from the repository remote. `.github/workflows/critical-verification.yml` runs on develop/main pushes, pull requests and manual dispatch with contents:read, checkout credentials disabled, bounded jobs and concurrency cancellation.

- Ubuntu backend: Temurin Java 21, Maven cache, Node 24 for provenance, required Docker availability, 11 explicit unit/isolation classes, ten explicit PostgreSQL readiness/regression classes, fresh JAR packaging and local provenance verification.
- Windows desktop/contracts: Node 24, locked npm ci, source contracts, focused desktop tests, mounted user/report tests, typecheck/production build/NSIS package, secure ASAR runtime, local provenance verification.

No unrestricted Maven suite, external datasource fallback, production secrets, provider tests, artifact upload, publishing or deployment is configured. PostgreSQL uses existing disposable Testcontainers guardrails. Dependency/tool downloads are ordinary build preparation, not business datasource/provider calls.

All exact test selections were rehearsed locally on Windows, using offline Maven cache. Backend unit/isolation: 81/81. PostgreSQL readiness selection: 68/68, including all 37 reconciliation tests. Focused desktop: 42/42. Mounted user/report records: 24/24. Secure rebuilt ASAR: 1/1. Locked npm install, typecheck, production build and Windows packaging pass. YAML is parsed and critical command/path/security contracts are checked; hosted GitHub runners have not been executed because this task does not push.

Rehearsal exposed two CI/source-contract issues corrected within this wave. Electron 44 downloads lazily on first require; CI initializes the locked binary once before concurrent workers, preventing competing extraction. The certification source test now excludes wave checkpoint summaries from primary marker counts, because those repeat existing uncertainty labels. Primary marker coverage and the 86-item certification matrix remain unchanged (three provider/two regulatory markers; 17 offline fixtures). No provider/regulatory status was upgraded.

The locked install reported three high dependency advisories. They are recorded for separate dependency verification; no CVE, exploitability or new product defect is asserted, and no dependency was upgraded.

## Artifact provenance

`scripts/release/artifactProvenance.cjs` provides begin, generate and verify commands. Begin captures HEAD, build-input SHA-256, dirty state, versions/expected artifact paths and UTC start time. Default release generation requires a clean checkout. Generate requires the same HEAD/build inputs/dirty state and nonempty artifacts written after that receipt, streams artifact SHA-256 and records filename/relative path/size/version, UTC build interval and allowlisted OS/architecture/Node/Java versions. Receipts and manifests use exclusive creation, never overwriting existing evidence. Verify checks the current commit/build inputs and actual artifact bytes/identities again.

The build-input fingerprint excludes documentation/test evidence so later checkpoint recording does not invalidate built application inputs. No environment-value dump, host/user identity, source bytes or secret is serialized. Generated timestamps are metadata; byte hashing and content verification are deterministic. These records provide traceability/integrity checking, not cryptographic authenticity or code signing.

Seven regression tests prove actual HEAD capture, artifact hash/size/version, missing/stale failure, tampering/removal failure, write-once behavior, safe metadata, forged commit/source/path rejection and repeated unchanged verification. No temporary Git commit is created.

Fresh actual backend and desktop builds were recorded in ignored `desktop/release/wave3-provenance.json`, with receipt `backend/target/wave3-build.json`. Local evidence explicitly uses --allow-dirty and worktreeDirty=true; it is not a clean-commit production-release assertion. Future CI uses the default clean policy.

| Artifact | Version | Bytes | SHA-256 |
|---|---|---|---|
| backend/target/backend-0.1.0.jar | 0.1.0 | 62869390 | 581fd623f5b66afd15435243374355e6edbfb2b3e19965288ff52ec0991f1da6 |
| desktop/release/HAL ERP Setup 0.1.0.exe | 0.1.0 | 111050987 | b06c31c749c2722b35f4e7021b40b544021eb4d675ef02ee6a3e4b5f6d4c7e51 |

Manifest HEAD: 527691bbe6d39eea4fb42fddb970d913a4ed74c4. Build start: 2026-10-02T16:54:40.506Z; manifest time: 2026-10-02T17:03:42.021Z. Environment: win32/x64, Node 24.19.0, Java 21.0.12. Actual hash/size and repeated verification pass. Preserve ignored manifests alongside approved future release artifacts rather than treating them as tracked source or authenticated signatures.

## Test-gap disposition

T06 is CLOSED for current-schema execution, read-only behavior and the corrected seeded classifications. It does not certify every historical semantic outcome or prove live rows were scanned. T01-T05/T07/T08 are not closed or reclassified by this wave; existing coverage gaps remain open, with prior Wave 1/2 evidence preserved. No giant suite was added to imply their closure.

## Commands and counts

The workflow contains the exact unit/runtime/desktop selections, reproduced locally with `mvn -o --batch-mode` and quoted Maven property/selection arguments in PowerShell. Additional focused commands:

```text
mvn -o "-Dtest=HistoricalReconciliationPostgresTests" test
node scripts/reconciliation/tests/historicalReconciliationSql.test.cjs
node scripts/tests/backupRestoreContract.test.cjs
node scripts/tests/phase5CertificationMatrix.test.cjs
node scripts/tests/phase6ReleaseGate.test.cjs
node --test scripts/tests/artifactProvenance.test.cjs scripts/tests/wave3Contracts.test.cjs
npm.cmd ci
node -e "require('electron')"
node --experimental-specifier-resolution=node --test --experimental-test-isolation=none tests/rendererNavigation.test.ts tests/einvoiceEncoding.test.ts tests/reportPresentation.test.ts tests/reportCatalog.test.ts tests/documentExport.test.ts tests/mega3SessionIntegrity.test.ts
node --test tests/userRouteIdentity.test.cjs tests/reportResponseOwnership.test.cjs
node scripts/release/artifactProvenance.cjs begin --kind all --receipt backend/target/wave3-build.json --allow-dirty
mvn -o --batch-mode '-DskipTests' '-Dmaven.jar.forceCreation=true' package
npm.cmd run package:win
node --test tests/packagedNavigation.test.cjs
node scripts/release/artifactProvenance.cjs generate --receipt backend/target/wave3-build.json --output desktop/release/wave3-provenance.json
node scripts/release/artifactProvenance.cjs verify --manifest desktop/release/wave3-provenance.json
git diff --check
git diff --stat
git status --short
docker ps -a
```

Final unique/latest results: 81 backend unit/isolation + 68 PostgreSQL + 42 desktop focused + 24 mounted records + one packaged record + 14 provenance/documentation/CI + 12 backup/restore contracts + three single-program reconciliation/Phase5/Phase6 contracts = **245 passed**, zero final failures/errors/skips. Reruns are not counted twice; packaging intentionally skips already-verified tests and is a separate build check. Intermediate synthetic-fixture omissions, cold Electron extraction and source-marker counting failures were corrected and are not counted as final passes. A PowerShell Maven argument-quoting failure was corrected before successful JAR packaging.

Changes: zero production application files; two reconciliation/provenance script files; four documentation files including this checkpoint; one CI file; four test files; zero migrations. Eleven tracked/new review files total. Source/runtime scope remains unchanged for backend business logic, desktop business logic, provider logic, V1-V59, dependency manifests, deployment configuration and isolation guardrails.

External database calls: 0. Provider calls: 0. Live data scans: 0. New product findings: 0. Disposable containers and temporary test/runtime directories are cleaned; final diff check passes. No commit, push, historical repair or live reconciliation occurred.

WAVE3_REMEDIATION = PASS

F07 = CLOSED

F11 = CLOSED

D01 = CLOSED

D02 = CLOSED

D03 = CLOSED

D04 = CLOSED

T06 = CLOSED

RP01 = CLOSED

RP02 = CLOSED

A_TO_Z_CONFIRMED_DEFECTS_REMAINING = 0

PRODUCTION_RELEASE_GATE = NOT_READY

Live historical scan, RR-10/RR-11 PowerShell runtime, RR-19 deployment configuration, RR-20 final post-gate smoke, Izibiz/HKS provider and HKS regulatory certification, and business-decision gates remain unchanged and unsatisfied by this wave.
