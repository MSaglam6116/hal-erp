# S9-C2 — Per-Sale E-Document Issuance Reservation

Finding: S9-C2  
Batch: B11  
Severity: Medium  
Status: remediated in current source

## Original race

Sale issuance read the Sale and then performed an unlocked latest-submission lookup. Two application instances could both observe no current submission, independently route the customer, allocate document numbers, create `PENDING` submissions and call Izibiz. Invoice-number uniqueness did not protect the Sale lifecycle because each contender received a different number, and the Sale index was non-unique.

The former latest-row check was also weaker than the domain invariant: an older current row could be missed if a newer terminal row existed.

## Authoritative invariant

A Sale may have multiple historical `EInvoiceSubmission` rows. `FAILED` and `CANCELLED` are terminal lifecycles; `PENDING`, `PROCESSING`, `SUCCESS` and `RETRY_WAIT` represent the one current lifecycle. Technical send retries increment `attempt_count` on that same logical submission rather than creating another row.

At most one of these may exist for a Sale at any instant:

- one pre-provider issuance reservation; or
- one non-terminal/current submission.

The reservation and current-submission constraints apply equally to EFATURA and EARSIV.

## Serialization and transaction design

`EInvoiceSaleIssuanceReservationService.reserve` runs in its own transaction and obtains `PESSIMISTIC_WRITE` on the authoritative Sale row. While holding that lock it revalidates organization ownership, `COMPLETED` status, all non-terminal submission history, and the absence of another reservation. It then persists a Sale-primary-keyed reservation with a random ownership token and commits.

All application instances contend on the same PostgreSQL Sale row and reservation primary key. No JVM lock is used.

After local content/account validation and reservation commit, taxpayer routing, document-number allocation and credential opening run without a database transaction spanning the external call. Finalization runs in a second transaction: it locks the same Sale, verifies the exact `(sale, organization, token)` reservation, rechecks eligibility and current history, creates and audits the `PENDING` submission, and deletes that reservation atomically. Only after this transaction commits does `EInvoiceSubmissionService` call the EFATURA or EARSIV provider send operation.

Sale-linked status/send-attempt/cancellation writes now use the same Sale-before-submission lock order. This prevents lifecycle transitions from bypassing the Sale serialization point. The existing provider-before-local-validation behavior of archive cancellation was not changed; S9-C4 is outside B11.

## Reservation ownership and release

Only the exact random token returned to the winning request can finalize or release its reservation. A different token finds no owned row and cannot delete or convert another request's reservation.

Failures that are known to occur before pending finalization—taxpayer routing, number allocation, credential opening, or rejected finalization—release only the owned reservation. Invalid Base64 and missing account failures occur before reservation creation. A normal retry can then reserve again under the existing lifecycle rules.

After pending finalization, the reservation no longer exists and the current `PENDING` submission is durable. Provider transmission is outside all release catches. An unexpected exception after transmission begins therefore leaves the current lifecycle in place and blocks unsafe fresh issuance; it is not treated as proof that the provider received nothing. Existing `IzibizIntegrationException` handling continues to record the failed attempt as `RETRY_WAIT` on the same submission.

An abrupt process termination while a pre-provider reservation is held leaves that reservation fail-closed. Automatic expiry/reclaim was deliberately not invented because elapsed time cannot prove that no provider interaction occurred. Operator recovery requires confirming external state before removing such a reservation.

## Migration V54

`V54__einvoice_per_sale_issuance_reservation.sql` is the next Flyway version after V53. It:

- creates the durable, tenant-checked reservation table;
- adds a partial unique index permitting unlimited terminal history while allowing only one non-terminal submission per Sale;
- performs a preflight duplicate-current check and fails with an explicit operator message if invalid current data already exists.

The migration does not delete, rewrite or merge any submission. Existing valid historical rows remain unchanged. A deployment containing multiple current submissions for one Sale must resolve that inconsistency deliberately before retrying V54.

Configuration conflicts now map to the established HTTP 409 response rather than leaking persistence exceptions.

## Issuance entry points

The bounded e-document creation search found:

- Sale issuance: `EInvoiceSaleController` → `SaleEInvoiceIssuanceService.issue` → reservation → `issueReserved` → `createPendingReserved`.
- Standalone provider test page: `EInvoiceSubmissionController.create` → `EInvoiceSubmissionService.create` → `createPending`, always with `sale_id = null`.

There is no scheduled job, retry endpoint, or other current Sale-linked submission creator. The standalone connectivity-test flow cannot claim a Sale lifecycle. Sale-linked writer creation requires a valid reservation token.

## Tests and commands

Focused non-Spring tests cover first reservation, existing-current and competing-reservation rejection, tenant and Sale eligibility, exact-token release, wrong-token protection, finalization ownership, audit creation, zero provider sends on rejected finalization, EFATURA, EARSIV, local preparation release, and same-submission attempt history.

Executed:

`mvn -Dtest=EInvoiceSaleIssuanceReservationServiceTests,EInvoiceSubmissionWriterReservationTests,SaleEInvoiceIssuanceServiceTests,EInvoiceSubmissionServiceTests,EInvoiceSubmissionWriterAuditTests,EInvoiceSubmissionTests test`

Final focused result: 47 tests, 0 failures, 0 errors. This includes the explicit unknown-provider-outcome assertion that no reservation release occurs after pending finalization. Earlier iterations found two missing Mockito imports and one test-fixture stubbing error; both were corrected before the final pass.

`mvn -Dtest=EInvoiceAccountServiceTests,EInvoiceSubmissionServiceTests,EInvoiceSubmissionWriterAuditTests,EInvoiceSubmissionWriterReservationTests,SaleEInvoiceIssuanceServiceTests,EInvoiceSubmissionTests,EInvoiceSaleIssuanceReservationServiceTests,IzibizEInvoiceAdapterTests test`

Relevant e-Invoice result: 59 tests, 0 failures, 0 errors. This includes the existing S9-C1 adapter/session tests.

The PostgreSQL concurrency regression uses the guarded Spring `test` profile and disposable PostgreSQL Testcontainer. Two threads synchronize at a barrier and invoke independent reservation transactions for the same Sale; it asserts one reservation, one deterministic conflict, no deadlock and no provider interaction.

PostgreSQL concurrency status: **NOT RUN — Docker unavailable.** The test compiled during the focused Maven runs. No alternative datasource or profile was used.

## Remaining limitations

There is no client idempotency key, automated abandoned-reservation recovery, or defined automatic reissue policy after terminal failure/cancellation. Those policies were not inferred in B11. A request retried after an HTTP timeout receives a conflict while its reservation or current lifecycle exists. Unknown provider-send outcomes remain fail-closed for manual/provider reconciliation.

No external database or provider was contacted. S9-C3, S9-C4, S9-C5, S9-C6, S9-C7 and all other product findings were left unchanged.
