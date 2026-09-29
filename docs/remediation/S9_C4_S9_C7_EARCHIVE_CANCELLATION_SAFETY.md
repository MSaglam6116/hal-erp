# B14 / S9-C4 + S9-C7 — e-Archive cancellation safety

## Findings and revalidated roots

- **S9-C4 (Medium):** `EInvoiceSubmissionService.cancelArchiveInvoice` loaded an unlocked submission, called the provider, and only afterward asked `EInvoiceSubmissionWriter.recordCancellation` to lock and validate the local transition. A foreign, EFATURA, non-SUCCESS, already-cancelled, or concurrently changed submission could therefore be rejected locally after a remote fiscal side effect.
- **S9-C7 (Medium):** `CancelEArchiveInvoiceRequest` and the audit whitelist accepted 500 characters, while `EInvoiceSubmission.gibStatusDescription` and the database column used to retain the cancellation reason support 300. The provider could accept cancellation before the later local write failed.

## Authoritative cancellation invariant

Only the owner of a durable cancellation claim may call the provider. A claim is available only when the locked submission:

- exists in the authenticated organization;
- is an EARSIV submission;
- is the current non-terminal submission for its Sale, when Sale-linked;
- is in `SUCCESS`;
- has nonblank local/provider invoice number and UUID;
- belongs to an e-document account in the same organization;
- has no prior or competing cancellation claim.

The existing business rule was preserved: the flow does not add a new legal time window, Sale-status rule, or provider-specific eligibility rule.

## Serialization and transaction boundary

`EInvoiceSubmissionWriter.reserveCancellation` is a separate transaction. For Sale-linked submissions it follows the existing B11 hierarchy order:

1. read immutable submission/Sale identity;
2. lock the Sale row with `PESSIMISTIC_WRITE`;
3. lock the submission row with `PESSIMISTIC_WRITE`;
4. revalidate eligibility/current lifecycle;
5. persist `CANCELLATION_PENDING`, a random owner token, normalized reason, and request time;
6. commit.

Standalone submissions lock the submission directly. The SOAP call occurs only after this transaction commits, so no database transaction is held across the provider call. A partial unique index on the claim token and the existing B11 current-lifecycle index provide database-backed protection across application instances.

A second request waits for the same lock and then sees `CANCELLATION_PENDING`; it receives the existing e-document conflict response and makes no provider call. Completion, release, rejection, and uncertain-outcome recording all require the exact persisted owner token.

## Provider and failure boundary

- **Local preparation failure before provider invocation:** the owning token releases the claim back to `SUCCESS`. A different token cannot release it.
- **Validated provider success:** B13's cancellation response validation returns normally, then the token owner changes the local state to `CANCELLED` and writes the CANCEL audit event.
- **Explicit `BUSINESS_ERROR` rejection:** the token owner records bounded rejection evidence and returns the local state to `SUCCESS`; no successful cancellation audit is written.
- **Malformed response, SOAP fault, timeout, HTTP/TLS/authentication failure, or unexpected exception after entering the provider boundary:** the submission stays `CANCELLATION_PENDING`, retains the owner token, and records bounded failure evidence. This deliberately blocks blind duplicate cancellation until operational reconciliation establishes the remote outcome.
- **Local finalization failure after provider success:** the committed claim remains pending and blocks a repeat; remote success is not falsely downgraded to failure.

The application continues to depend only on `EInvoiceProviderPort`. Izibiz wrapper/namespace/error parsing remains in the B13 adapter/parser.

## Cancellation reason contract

The authoritative maximum is **300 characters**, matching the already-supported persistence width. There was no repository requirement establishing a need for 500 characters, so storage was not widened.

`EInvoiceCancellationReason` now owns the required/nonblank, raw maximum-length, trim normalization, and `InputRules.isSafeText` checks. The same constant is used by the API DTO and entity mapping. Audit metadata now enforces 300. Oversized or unsafe input is rejected before claim creation and before provider invocation; no truncation occurs.

V55 adds a dedicated 300-character `cancellation_reason`, rather than overloading provider status evidence while a cancellation is pending. Confirmed cancellation continues to expose the reason through the existing response-compatible description field and retains it in the dedicated column.

## Audit behavior

- Claim creation is an UPDATE audit containing only `status=CANCELLATION_PENDING`.
- Rejection/uncertainty is an UPDATE audit containing only bounded status and failure category.
- The CANCEL audit is written only after validated provider success and contains the normalized reason, capped by the common 300-character contract.
- Provider diagnostics, SOAP/XML, credentials, session identifiers, and tokens are never placed in audit metadata.

## B11, B12, and B13 preservation

- B11 Sale locking, issuance reservation, token ownership, current-lifecycle uniqueness, and provider-after-PENDING issuance boundary remain in place. `CANCELLATION_PENDING` remains a non-terminal current lifecycle under the existing partial unique index.
- B12 UBL/local identity binding and provider response identity correlation are unchanged.
- B13's exact cancellation wrapper/namespace and explicit rejection validation still runs before local cancellation completion.
- S9-C6 and all unrelated findings remain open and unchanged.

## Migration

Migration added: `V55__einvoice_archive_cancellation_reservation.sql`.

It adds nullable claim token, reason, and request-time columns; extends the status constraint with `CANCELLATION_PENDING`; enforces coherent pending-claim fields; and makes non-null claim tokens unique. Historical rows, including historical `CANCELLED` rows, remain valid and are not deleted or rewritten. V54 and older migrations are unchanged.

## Tests

Focused non-Spring coverage exercises:

- provider-after-claim ordering;
- tenant/type/status/current-document/provider-identity preflight;
- token ownership and wrong-token rejection;
- one-winner competing claims;
- local release, explicit rejection, and uncertain outcome behavior;
- success-only completion and audit ordering;
- 300-character API/domain/persistence/audit agreement without truncation;
- B13 cancellation parser validation;
- preservation of B11/B12 issuance tests through the broader e-document suite.

Commands and results:

```text
mvn -Dtest=EInvoiceSubmissionServiceTests,EInvoiceArchiveCancellationWriterTests,EInvoiceSubmissionWriterAuditTests,EInvoiceSubmissionTests,IzibizSoapResponseParserTests test
Tests run: 72, Failures: 0, Errors: 0, Skipped: 0

mvn -Dtest=AuditServiceTests,EInvoiceAccountServiceTests,EInvoiceArchiveCancellationWriterTests,EInvoiceDocumentIdentityValidatorTests,EInvoiceSaleIssuanceReservationServiceTests,EInvoiceSubmissionServiceTests,EInvoiceSubmissionWriterAuditTests,EInvoiceSubmissionWriterReservationTests,SaleEInvoiceIssuanceServiceTests,EInvoiceSubmissionTests,IzibizEInvoiceAdapterTests,IzibizSoapEnvelopeWriterTests,IzibizSoapResponseParserTests test
Tests run: 136, Failures: 0, Errors: 0, Skipped: 0

mvn -Dtest=IzibizSessionCacheTests test
Tests run: 8, Failures: 0, Errors: 0, Skipped: 0
```

Two attempts to combine all 144 tests in one Maven invocation produced one timeout assertion in the
pre-existing `IzibizSessionCacheTests.concurrentDifferentAccountsWithSameUsernameLoginIndependently`
2-second scheduling latch. That unchanged class, including the failing case, passes in isolation (8/8).
No S9-C1 code or test timing was changed as part of B14.

`EInvoiceArchiveCancellationPostgresTests` adds a real two-thread, separate-transaction regression using the repository's guarded disposable PostgreSQL setup. It asserts one claim, one conflict, one provider-boundary call, coherent pending state, and no deadlock.

PostgreSQL concurrency execution: **NOT RUN — Docker unavailable** (`docker` is not installed). The test compiles with the normal test source set. The test guardrail was not bypassed and no external PostgreSQL database was used.

## UNVERIFIED_PROVIDER_CONTRACT

No live or certified Izibiz environment was contacted. The following B13-era assumptions remain unverified against an authoritative current provider contract:

- an empty, correctly named `CancelEArchiveInvoiceResponse` is sufficient success evidence;
- an `ERROR_TYPE` response conclusively means cancellation was rejected and did not occur;
- HTTP authentication rejection is always before business processing, including the adapter's one session-refresh retry;
- exact legal retry/reconciliation procedure after a timeout, transport failure, SOAP fault, or malformed response.

The implementation therefore fails closed for ambiguous outcomes and requires operator/provider reconciliation; it does not invent automatic resubmission or legal cancellation policy.
