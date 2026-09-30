# Release Readiness Phase 2 — PostgreSQL concurrency validation

## Status

**PREPARED / RUNTIME DEFERRED**

Docker is unavailable on this workstation. Per the Phase 2 safety boundary, Docker was not checked and no Spring, Testcontainers, PostgreSQL, or concurrency test was executed. Test sources were compiled only.

| Scenario | Finding/root | Test class | Concurrency invariant | Provider involvement | Runtime status |
|---|---|---|---|---|---|
| Sale cancellation vs settlement confirmation | B05 / S5-C4 | `ProducerSettlementRecalculateConcurrencyPostgresTests` | Separate transactions contend through the canonical Sale-before-settlement lock order; the committed Sale/settlement/ledger state cannot retain stale payable eligibility | None | NOT_RUN — Docker unavailable |
| Concurrent e-document issuance | B11 / S9-C2 | `EInvoiceSaleIssuanceReservationPostgresTests` | Two requests for one completed Sale produce one token-owned reservation and one conflict; winning finalization leaves one current submission and no leaked reservation | `EInvoiceProviderPort` is mocked; lower-level reservation harness makes zero provider calls | NOT_RUN — Docker unavailable |
| Concurrent e-Archive cancellation claim | B14 / S9-C4 | `EInvoiceArchiveCancellationPostgresTests` | Two claims for one successful EARSIV submission produce one owner and one conflict; a wrong token cannot release the claim; only the owner crosses the mocked provider boundary and finalizes cancellation | `EInvoiceProviderPort` is mocked and verified once | NOT_RUN — Docker unavailable |
| Branch active state vs operating mode | S13-C1 | `BranchLockOrderPostgresTests` | Real service transactions use the company → branch pessimistic-lock order, finish within bounded time, and retain the branch/company/organization relationship | None | NOT_RUN — Docker unavailable |

## Harness design

- Existing PostgreSQL harnesses were reused; no duplicate test class was created.
- Fixture writes commit before workers start, so both contenders can see the same authoritative rows.
- Worker operations execute on separate executor threads and therefore separate Spring transactions/connections. No test method or class transaction encloses both contenders.
- Starts use `CountDownLatch` or `CyclicBarrier`; all latch/barrier waits, futures, and executor shutdowns have explicit timeouts. No sleep-based synchronization is used.
- The Spring test database isolation environment processor remains authoritative. These tests cannot fall back to an application, localhost, Neon, or external datasource; future runtime requires the guarded disposable `postgres:17-alpine` Testcontainer.

## Scenario assertions

### B05 / S5-C4

The existing settlement race starts cancellation and confirmation against the same completed Sale and draft settlement. It asserts bounded completion/no deadlock, a final cancelled Sale, settlement status `DRAFT` with zero payable posting or `NEEDS_REVIEW` with exactly one frozen posting, and no stale confirmed payable state. The test does not prescribe which contender wins.

### B11 / S9-C2

The issuance race exercises the real Sale pessimistic lock and database reservation row. Exactly one reservation is returned and one contender receives the established conflict. The winner is converted through `createPendingReserved`; the exact reservation is removed and one non-terminal submission remains. A separate fixture proves a terminal `FAILED` historical submission does not block a new reservation. The mocked provider has zero interactions in this deliberately lower-level pre-provider harness, so the losing contender cannot cross the provider boundary.

### B14 / S9-C4

The cancellation race exercises real submission/Sale locks and durable claim persistence. Exactly one claim is returned and one contender conflicts. A random non-owner token is rejected without changing the winning token. The winning claim alone invokes the mocked provider once, then finalizes to `CANCELLED`; the claim token is cleared only by the owner completion.

### S13-C1

The existing branch race invokes `BranchService.updateActive` and `BranchService.updateOperatingMode` concurrently through their real transactional entry points. Both futures have bounded waits. The final row contains both valid changes and still references the original Company, whose Organization relationship is also asserted.

## Verification and future execution

Compile-only command:

```text
mvn -DskipTests test-compile
```

Result: **PASS** — 199 test source files compiled; no tests executed.

Future focused runtime command (do not run until Docker/Testcontainers is available):

```text
mvn -Dtest=ProducerSettlementRecalculateConcurrencyPostgresTests,EInvoiceSaleIssuanceReservationPostgresTests,EInvoiceArchiveCancellationPostgresTests,BranchLockOrderPostgresTests test
```

## Safety and scope

- Runtime tests executed: **NONE**.
- Docker/Testcontainers execution: **NONE**.
- External database calls: **NONE**.
- Provider calls: **NONE**.
- Production code changes: **NONE**.
- Desktop changes: **NONE**.
- Migration changes: **NONE**; V1–V59 remain unchanged.
- Historical repair: **NONE**.

Phase 2 cannot be marked PASS until the focused command completes successfully against the guarded disposable PostgreSQL Testcontainer.
