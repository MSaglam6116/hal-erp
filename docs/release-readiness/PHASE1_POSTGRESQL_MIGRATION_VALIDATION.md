# Release Readiness Phase 1 — PostgreSQL migration runtime validation

## Environment

| Item | Result |
|---|---|
| Date | 2026-09-30 |
| Docker | **UNAVAILABLE** — `docker` is not installed/resolvable on this workstation |
| Runtime status | **BLOCKED_BY_ENVIRONMENT** |
| Intended PostgreSQL image | `postgres:17-alpine` |
| PostgreSQL runtime version | **NOT_RUN**; test asserts `server_version` starts with `17.` |
| Testcontainers | 1.20.6 |
| Flyway | 12.4.0 (Spring Boot 4.1.1 dependency management) |
| Focused test | `PostgreSQLMigrationRuntimeValidationTests` |
| Compilation | PASS — `mvn -DskipTests test-compile` |

Docker was checked once. No retry, localhost fallback, external datasource, H2, Neon, or application datasource was used. The focused test constructs its datasource exclusively from a freshly started `PostgreSQLContainer`, checks the exact container JDBC host/mapped port/random database name and running container identity, and configures Flyway directly.

## Runtime scenarios

| Validation | Status | Prepared runtime evidence |
|---|---|---|
| Clean V1 → V59 | NOT_RUN | Fresh PostgreSQL 17 container; full classpath chain; Flyway validate; no pending/failed/duplicate history; resolved versions equal successful history; latest exactly 59 |
| Upgrade V53 → V59 | NOT_RUN | Second fresh PostgreSQL 17 container; target 53 first; full migration second; exact applied order `54,55,56,57,58,59`; validate/latest/history checks |
| Flyway validate | NOT_RUN | `Flyway.validate()` plus pending/history assertions in both scenarios |

Reason for every `NOT_RUN`: **BLOCKED_BY_ENVIRONMENT — Docker/Testcontainers unavailable**.

## V54–V59 migration contract table

| Migration | Purpose from current SQL | Runtime object/contract prepared | Status |
|---|---|---|---|
| V54 | One non-terminal e-document lifecycle and token-owned per-sale issuance reservation | `uk_einvoice_submissions_sale_current` partial unique predicate; reservation table columns; PK, two FKs and token uniqueness; tenant trigger; synthetic PENDING/PROCESSING collision, FAILED history allowance and duplicate-token rejection | NOT_RUN |
| V55 | Durable e-Archive cancellation claim | Cancellation token/reason/requested-at columns; expanded status check; `ck_einvoice_submissions_cancellation_claim`; partial unique token index; coherent claim accepted, missing token and duplicate token rejected | NOT_RUN |
| V56 | Preserve coherent review evidence on reversed producer settlement | Actual `ck_pcs_review` definition; REVERSED with both review fields null accepted; paired evidence accepted; half-paired evidence rejected | NOT_RUN |
| V57 | Forward ownership invariant for transferred consignment lots without fabricating legacy ancestry | Current `ck_lots_origin` is `NOT VALID`; transfer/source/producer indexes; pre-V57 ambiguous transferred lot survives upgrade with null producer; equivalent new row rejected | NOT_RUN |
| V58 | Immutable HKS assessment input provenance | Provenance columns; organization-aware composite FK; pair/length check; lookup index; immutable trigger; legacy null/null accepted; half-pair rejected; bound pair accepted then mutation rejected | NOT_RUN |
| V59 | Subscription reference minimum width without truncation | Production function body and non-cycling sequence; production trigger function exercised through synthetic table for counters `1`, `999999`, `1000000`; pre-V59 historical reference remains unchanged across upgrade | NOT_RUN |

## Prepared V59 boundary expectations

| Counter | Expected reference | Status |
|---:|---|---|
| 1 | `HAL-SIP-000001` | NOT_RUN |
| 999999 | `HAL-SIP-999999` | NOT_RUN |
| 1000000 | `HAL-SIP-1000000` | NOT_RUN |

## Safety and scope

- Focused runtime test count prepared: **8**.
- Focused runtime test result: **NOT RUN — Docker unavailable**.
- Maven test compilation: **PASS**.
- External database calls: **NONE**.
- Provider calls: **NONE**.
- Historical data repair: **NONE**.
- Flyway repair/clean/history mutation: **NONE**.
- Migration files modified: **NONE**.
- Production Java modified: **NONE**.
- Desktop production modified: **NONE**.

Phase 1 cannot be marked PASS until the focused test runs successfully on an environment with Docker/Testcontainers support.
