# Release Readiness Phase 1 — PostgreSQL migration runtime validation

## Environment

| Item | Result |
|---|---|
| Date | 2026-10-01 |
| Docker | PASS — Docker Desktop 4.89.0 / Engine 29.7.2; test-only Docker API 1.44 override retained |
| Runtime status | **PASS_RUNTIME** |
| Intended PostgreSQL image | `postgres:17-alpine` |
| PostgreSQL runtime version | **17.11**; `postgres:17-alpine`; runtime assertion passed |
| Testcontainers | 1.20.6 |
| Flyway | 12.4.0 (Spring Boot 4.1.1 dependency management) |
| Focused test | `PostgreSQLMigrationRuntimeValidationTests` |
| Compilation | PASS — `mvn -DskipTests test-compile` |

The focused migration suite passed 8/8, then passed again in the complete 16-test runtime invocation. No persistent localhost fallback, external datasource, H2, Neon, or application datasource was used. The focused test constructs its datasource exclusively from a freshly started `PostgreSQLContainer`, checks the exact container JDBC host/mapped port/random database name and running container identity, and configures Flyway directly.

## Runtime scenarios

| Validation | Status | Prepared runtime evidence |
|---|---|---|
| Clean V1 → V59 | PASS_RUNTIME | Fresh PostgreSQL 17 container; full classpath chain; Flyway validate; no pending/failed/duplicate history; resolved versions equal successful history; latest exactly 59 |
| Upgrade V53 → V59 | PASS_RUNTIME | Second fresh PostgreSQL 17 container; target 53 first; full migration second; exact applied order `54,55,56,57,58,59`; validate/latest/history checks |
| Flyway validate | PASS_RUNTIME | `Flyway.validate()` plus pending/history assertions in both scenarios |

All prepared scenarios executed successfully on disposable PostgreSQL 17.11. The V53 fixture uses replica mode only for the minimal historical lot insert, then restores origin before exercising the reference function already present at V53; `HAL-SIP-000041` survives the V54–V59 upgrade.

## V54–V59 migration contract table

| Migration | Purpose from current SQL | Runtime object/contract prepared | Status |
|---|---|---|---|
| V54 | One non-terminal e-document lifecycle and token-owned per-sale issuance reservation | `uk_einvoice_submissions_sale_current` partial unique predicate; reservation table columns; PK, two FKs and token uniqueness; tenant trigger; synthetic PENDING/PROCESSING collision, FAILED history allowance and duplicate-token rejection | PASS_RUNTIME |
| V55 | Durable e-Archive cancellation claim | Cancellation token/reason/requested-at columns; expanded status check; `ck_einvoice_submissions_cancellation_claim`; partial unique token index; coherent claim accepted, missing token and duplicate token rejected | PASS_RUNTIME |
| V56 | Preserve coherent review evidence on reversed producer settlement | Actual `ck_pcs_review` definition; REVERSED with both review fields null accepted; paired evidence accepted; half-paired evidence rejected | PASS_RUNTIME |
| V57 | Forward ownership invariant for transferred consignment lots without fabricating legacy ancestry | Current `ck_lots_origin` is `NOT VALID`; transfer/source/producer indexes; pre-V57 ambiguous transferred lot survives upgrade with null producer; equivalent new row rejected | PASS_RUNTIME |
| V58 | Immutable HKS assessment input provenance | Provenance columns; organization-aware composite FK; pair/length check; lookup index; immutable trigger; legacy null/null accepted; half-pair rejected; bound pair accepted then mutation rejected | PASS_RUNTIME |
| V59 | Subscription reference minimum width without truncation | Production function body and non-cycling sequence; production trigger function exercised through synthetic table for counters `1`, `999999`, `1000000`; pre-V59 historical reference remains unchanged across upgrade | PASS_RUNTIME |

## Prepared V59 boundary expectations

| Counter | Expected reference | Status |
|---:|---|---|
| 1 | `HAL-SIP-000001` | PASS_RUNTIME |
| 999999 | `HAL-SIP-999999` | PASS_RUNTIME |
| 1000000 | `HAL-SIP-1000000` | PASS_RUNTIME |

## Safety and scope

- Focused runtime test count prepared: **8**.
- Focused runtime test result: **8/8 PASS_RUNTIME**, zero failures/errors/skips.
- Maven test compilation: **PASS**.
- External database calls: **NONE**.
- Provider calls: **NONE**.
- Historical data repair: **NONE**.
- Flyway repair/clean/history mutation: **NONE**.
- Migration files modified: **NONE**.
- Production Java modified: **NONE**.
- Desktop production modified: **NONE**.

Phase 1 is **PASS_RUNTIME** for the prepared synthetic migration scope. Historical live-data reconciliation, restore, provider, regulatory, deployment, and production smoke gates remain open.

Executed from `backend`:

```text
mvn -Dtest=PostgreSQLMigrationRuntimeValidationTests test
```

The same class passed in the complete runtime command recorded in `PHASE6_FINAL_RELEASE_GATE.md`.
