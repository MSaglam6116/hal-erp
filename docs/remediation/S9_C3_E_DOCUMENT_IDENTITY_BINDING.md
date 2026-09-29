# B12 / S9-C3 — E-document external/legal identity binding

## Finding and original root cause

S9-C3 was a Medium finding. Sale issuance accepted a caller-produced UBL-TR XML/ZIP document, but the application did not parse or bind the document's legal identity to the server-loaded Sale, customer, e-document account, or logical submission. The sale path allocated an unrelated invoice number and UUID after the caller had already produced the UBL. e-Archive then sent only the supplied content while persisting those unrelated local identifiers, and the returned archive invoice ID was discarded.

A realistic pre-fix mismatch was:

1. the B11 reservation authoritatively identified Sale S and customer A;
2. the supplied UBL identified receiver B and document X/U;
3. HAL allocated different local identity N/R;
4. the provider received the unchanged X/U document;
5. HAL could associate N/R and customer A metadata with the legal document for B, X/U.

## Authoritative identity contract

The existing explicit external-document workflow is retained: HAL still does not generate arbitrary UBL-TR business content. Instead, the validated UBL document ID and UUID are adopted as the submission's identity. This avoids silently rewriting legal content and avoids comparing a completed external document with identifiers that did not exist when it was prepared.

The following server-loaded values remain authoritative and cannot be selected by the payload:

- current organization and owned, enabled `EInvoiceAccount`;
- account sender VKN/TCKN;
- B11-owned Sale and reservation token;
- Sale customer VKN/TCKN captured by the locked reservation transaction;
- EFATURA versus EARSIV routing from the GİB taxpayer lookup;
- EFATURA receiver mailbox alias from that lookup.

The validator securely extracts and checks:

- UBL Invoice root namespace;
- `cbc:ID` (16-character document number) and canonical UUID-shaped `cbc:UUID`;
- supplier and receiver `PartyIdentification/ID`, including VKN/TCKN scheme consistency;
- `cbc:ProfileID` against the authoritative EFATURA/EARSIV route;
- an optional receiver `EndpointID` against the authoritative EFATURA mailbox. For EARSIV there is no GİB mailbox route in this implementation, so its legal receiver is bound by VKN/TCKN and other endpoint content is not reclassified as a provider mailbox.

XML parsing disables DTDs, external entities, XInclude, and external schema access. XML and single-document ZIP input are supported. ZIP expansion is bounded to 6,000,000 bytes and multiple-document archives are rejected. Payload bytes and identity values are not included in validation errors or audit metadata.

## Validation and lifecycle timing

For Sale issuance the sequence is now:

1. B11 atomically reserves the Sale and captures the authoritative customer identifier;
2. the owned account and GİB route are resolved;
3. the UBL identity is validated against that context;
4. provider credentials are opened;
5. B11 token-authorized `createPendingReserved` persists the validated UBL ID/UUID and replaces the reservation;
6. only then may the provider call begin.

A local validation/preparation failure occurs before PENDING creation and releases only the caller's B11 token through the existing token-scoped release operation. Once PENDING has been created and provider interaction may have occurred, the reservation is not restored or released; the existing unknown-outcome/retry lifecycle remains intact.

The standalone EFATURA test endpoint also validates the UBL against its organization-scoped account and its explicitly requested number, UUID, receiver identity, and receiver alias before PENDING creation.

## Provider-returned identity

- EFATURA: the Izibiz adapter requires the send response invoice ID to equal the submitted UBL/local invoice ID before returning acceptance.
- EARSIV: the application requires the returned archive invoice ID to equal the submitted UBL/local invoice ID before recording an accepted send.

A missing or different response invoice ID is recorded through the existing failure-attempt path as `MALFORMED_RESPONSE`; it cannot produce PROCESSING/SUCCESS. The error is bounded and does not include the returned identifier or document payload.

## B11 preservation

The Sale pessimistic lock, issuance reservation, ownership token, partial unique current-lifecycle index, token-authorized PENDING finalization, and provider-after-PENDING boundary are unchanged. Only the source of the document number/UUID changed: the external legal document's validated identity replaces the previously unrelated post-upload allocation.

The bounded creation-path search found only `EInvoiceSubmissionService.create` and `issueReserved` calling the two writer creation methods. Both now pass through the identity validator. Provider sends remain private to the same service/adapter path.

## Boundary with S9-C5 / B13

B12 checks only the provider-returned invoice ID needed to correlate a send response to this submission. It does not validate SOAP operation wrapper/namespace, generic status/result evidence, cancellation evidence, taxpayer-response protocol shape, or optional provider protocol fields. Those broader response-contract checks remain S9-C5/B13.

## Files changed

- `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceDocumentIdentityValidator.java`
- `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java`
- `backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java`
- `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizEInvoiceAdapter.java`
- focused tests under the matching application and SOAP adapter test packages
- this remediation record

## Migration status

Migration added: none. Existing submission columns already store the validated document number, UUID, document type, Sale ID, receiver identity, alias, account, and organization. V54 and all earlier migrations remain unchanged.

## Verification

Focused B12 run:

```text
mvn -Dtest=EInvoiceDocumentIdentityValidatorTests,EInvoiceSubmissionServiceTests,SaleEInvoiceIssuanceServiceTests,IzibizEInvoiceAdapterTests test
Tests run: 41, Failures: 0, Errors: 0, Skipped: 0
```

Relevant non-Spring e-document unit suite:

```text
mvn -Dtest=EInvoiceAccountServiceTests,EInvoiceDocumentIdentityValidatorTests,EInvoiceSaleIssuanceReservationServiceTests,EInvoiceSubmissionServiceTests,EInvoiceSubmissionWriterAuditTests,EInvoiceSubmissionWriterReservationTests,SaleEInvoiceIssuanceServiceTests,EInvoiceSubmissionTests,IzibizEInvoiceAdapterTests,IzibizSessionCacheTests,IzibizSoapEnvelopeWriterTests,IzibizSoapResponseParserTests test
Tests run: 100, Failures: 0, Errors: 0, Skipped: 0
```

No Spring/PostgreSQL test was required for this application/adapter change. No external database or provider was contacted.

## Remaining uncertainty

HAL still relies on an externally prepared UBL-TR document. A canonical Sale-to-UBL generation/mapping policy for monetary totals, tax details, line content, titles/addresses, and the full set of legally permitted EFATURA profiles is not present in current source. B12 therefore binds the critical organization/customer/document identity and route, but does not invent those broader accounting/legal content policies. Provider response-contract assurance beyond invoice-ID correlation remains B13/S9-C5.

S9-C4, S9-C5, S9-C6, S9-C7 and all other findings were left unchanged.
