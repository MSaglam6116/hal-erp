# B13 / S9-C5 — Provider/SOAP response evidence validation

## Finding and revalidated root

S9-C5 was a Medium finding. The handwritten Izibiz SOAP parser previously selected the first SOAP Body element without checking the expected operation name or namespace. Most operations then treated the absence of `ERROR_TYPE` as success even when required nested evidence was missing.

This permitted deterministic false interpretations:

- an unrelated empty response could become a negative CheckUser result and be cached for 24 hours;
- SendInvoice and ArchiveInvoiceExtended could return nullable identifiers while the application recorded acceptance;
- status/query results could update or display evidence belonging to another document;
- an unrelated empty archive response could allow local cancellation to be recorded.

B12 added invoice-ID correlation for send responses, but the surrounding operation/wrapper/result contract remained incomplete.

## Normalized provider evidence model

`EInvoiceProviderPort` now has a provider-independent result-or-failure contract:

- a normal return means the adapter validated the operation-specific response evidence;
- explicit provider rejection is `BUSINESS_ERROR`;
- a SOAP Fault is `SOAP_FAULT`;
- transport, TLS, timeout and authentication failures retain their existing categories;
- missing, malformed, ambiguous, wrong-operation or uncorrelated evidence is `MALFORMED_RESPONSE`.

`EInvoiceProviderException` carries this normalized category across the port. `IzibizIntegrationException` remains internal to the Izibiz integration and maps its provider-specific category to that port contract. Application services and the global exception handler no longer depend on Izibiz SOAP exception types.

Malformed evidence is not interpreted as proof that the provider did not process a write. For issuance, the existing PENDING/current B11 lifecycle remains and the failed attempt is recorded as `RETRY_WAIT`; no new lifecycle is opened.

## Common SOAP validation

Every parser entry point now requires:

- a SOAP 1.1 `Envelope` and exactly one SOAP `Body`;
- exactly one response element in the Body;
- the exact expected operation response name;
- the operation's expected Izibiz e-Invoice or e-Archive namespace;
- at most one provider `ERROR_TYPE` element;
- operation-specific required nested evidence.

An expected SOAP Fault remains distinct. Wrong wrapper/namespace, missing wrapper, multiple response elements, duplicate evidence fields, blank required values and invalid field formats fail closed as `MALFORMED_RESPONSE`.

## Accepted evidence by operation

### Login

`LoginResponse` in the e-Invoice WSDL namespace with a nonblank bounded `SESSION_ID`.

### EFATURA SendInvoice

`SendInvoiceResponse` in the e-Invoice namespace with a valid 16-character `INVOICE_ID`. B12's adapter correlation still requires that ID to equal the submitted UBL/local invoice ID.

### EARSIV ArchiveInvoiceExtended

`ArchiveInvoiceExtendedResponse` in the archive namespace with both a valid 16-character `INVOICE_ID` and a nonblank bounded `WEB_KEY`. B12's application-level correlation still requires that ID to equal the submitted UBL/local invoice ID before SUCCESS.

### CheckUser

`CheckUserResponse` in the e-Invoice namespace has two recognized shapes:

- no `USER`: the established repository fixture for a valid unregistered result;
- exactly one `USER`: required 10/11-digit `IDENTIFIER`, required bounded `ALIAS`, optional bounded `TITLE`.

The adapter additionally requires the returned identifier to equal the requested VKN/TCKN. Missing/ambiguous USER evidence fails and therefore is never cached as a negative result.

### EFATURA status and GetInvoice

Status requires one `INVOICE_STATUS` with valid ID/UUID and nonblank status evidence. Optional GİB code/description fields are bounded to persistence limits. The adapter correlates ID and UUID to the request before the writer can update local status.

GetInvoice requires at least one `INVOICE`; each result requires valid ID/UUID, one header with status, and valid Base64 content. Every returned entry must correlate to the requested ID/UUID before it crosses the provider port.

### EARSIV status

The response requires one INVOICE/HEADER with valid invoice ID, UUID and bounded status. The provider-port call now carries both local invoice ID and UUID so the adapter can correlate both before local status evidence is updated.

### Archive cancellation response

The current repository fixture establishes an empty, correctly named `CancelEArchiveInvoiceResponse` wrapper as success. The parser now requires that exact wrapper and archive namespace and still maps `ERROR_TYPE` to explicit rejection. No undocumented success code was invented.

This changes response evidence validation only. It does not change cancellation invocation order, local eligibility checks, concurrency, or cancellation-reason width.

## Rejection and diagnostic safety

An `ERROR_TYPE` inside the correct operation wrapper remains authoritative rejection. Its code is retained only when it matches a bounded safe token. The short description is whitespace-normalized, capped at 300 characters, and replaced with a generic message when it contains markup. Raw SOAP/XML and credentials are never copied into application errors or audit metadata.

The submission audit continues to store only the bounded failure-category code, not provider diagnostics or payloads.

## B11 and B12 preservation

- B11 Sale serialization, reservation token ownership, current-lifecycle uniqueness and provider-after-PENDING boundary are unchanged.
- B12 local UBL parsing, sender/receiver binding, document ID/UUID adoption and send-response invoice-ID correlation remain intact.
- Malformed post-send evidence does not release a reservation or create a new issuance lifecycle.

## B14 boundary

B14/S9-C4 and S9-C7 remain open. B13 does not add cancellation preflight, reorder provider/local operations, reserve cancellation, change local cancellation eligibility, or align reason length with persistence. A malformed cancellation response now blocks local CANCELLED recording, but the external outcome can still be uncertain because the existing provider-first order remains.

## Files changed

- `backend/src/main/java/com/halerp/backend/einvoice/application/port/EInvoiceProviderException.java`
- `backend/src/main/java/com/halerp/backend/einvoice/application/port/EInvoiceProviderPort.java`
- `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceConnectionTestService.java`
- `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java`
- `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSoapResponseParser.java`
- `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizEInvoiceAdapter.java`
- `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizIntegrationException.java`
- `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizCheckUserResult.java`
- `backend/src/main/java/com/halerp/backend/shared/api/GlobalExceptionHandler.java`
- focused parser, adapter and submission-service tests
- this remediation record

## Migration status

Migration added: none. B13 changes adapter/parser contracts and requires no persistence change. V54 and all earlier migrations remain unchanged.

## Verification

Focused B13 tests:

```text
mvn -Dtest=IzibizSoapResponseParserTests,IzibizEInvoiceAdapterTests,EInvoiceSubmissionServiceTests test
Tests run: 51, Failures: 0, Errors: 0, Skipped: 0
```

Relevant non-Spring e-document unit suite:

```text
mvn -Dtest=EInvoiceAccountServiceTests,EInvoiceDocumentIdentityValidatorTests,EInvoiceSaleIssuanceReservationServiceTests,EInvoiceSubmissionServiceTests,EInvoiceSubmissionWriterAuditTests,EInvoiceSubmissionWriterReservationTests,SaleEInvoiceIssuanceServiceTests,EInvoiceSubmissionTests,IzibizEInvoiceAdapterTests,IzibizSessionCacheTests,IzibizSoapEnvelopeWriterTests,IzibizSoapResponseParserTests test
Tests run: 119, Failures: 0, Errors: 0, Skipped: 0
```

No Spring/PostgreSQL test was required. No external database or provider was contacted.

## UNVERIFIED_PROVIDER_CONTRACT

The repository contains no Izibiz WSDL/XSD, generated Izibiz response classes, captured certified responses, or provider-contract document for these operations. The implemented evidence contract is therefore based only on the current request writer, result types, persistence bounds, and repository SOAP fixtures.

The following remain specifically unverified against a live/test provider:

- whether a correct empty CheckUser response always and only means “not registered”;
- whether ArchiveInvoiceExtended always returns a WEB_KEY on accepted writes;
- whether multiple USER entries represent legitimate multiple aliases rather than ambiguity;
- whether the empty expected cancellation wrapper is sufficient provider success evidence;
- which optional status/description/email fields are guaranteed at every intermediate provider state;
- the existing assumption that HTTP 401/403 proves no business processing and is safe for one session refresh retry.

No live certification is claimed. Numeric/status semantics not established by current source were not invented.

S9-C4, S9-C6, S9-C7 and every other finding were left unchanged.
