# Stage 9 files actually reviewed

Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.

Checked entries mean completed full-file static inspection, not discovery or test execution. Stages 0–8 are unchanged. No runtime, provider, database or statutory behavior was exercised.

**71 newly reviewed files**: 65 backend Java, 4 desktop, 0 standalone runtime/provider resources and 2 SQL migrations. **3,040 full-file physical source lines**. All pending e-invoice entries in B098–B106 and B150–B153, plus V52 and V53 in B236, are covered.

Java configuration/security/Izibiz/XML classes are included in backend credit. No e-invoice-owned WSDL/XML resource exists in the authoritative repository inventory. Only the e-invoice block of mixed application.yaml was consulted. The latest migration is V53; no later e-invoice alteration is present.

801 physical lines in newly credited files were partially consulted in earlier stages; their first full-file credit is Stage 9.

| Review group | Newly reviewed | Full-file physical lines |
| --- | ---: | ---: |
| backend/einvoice/api | 15 | 258 |
| backend/einvoice/application | 11 | 683 |
| backend/einvoice/configuration | 1 | 54 |
| backend/einvoice/domain | 7 | 359 |
| backend/einvoice/integration | 27 | 957 |
| backend/einvoice/persistence | 4 | 93 |
| desktop/einvoice/API client | 1 | 31 |
| desktop/einvoice/component / context | 1 | 121 |
| desktop/einvoice/page | 1 | 275 |
| desktop/einvoice/types | 1 | 31 |
| migration | 2 | 178 |

## backend/einvoice/api

- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/EInvoiceAccountController.java` — B098; 40 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/EInvoiceSaleController.java` — B098; 28 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/EInvoiceSubmissionController.java` — B098; 47 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/dto/CancelEArchiveInvoiceRequest.java` — B098; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/dto/CreateEInvoiceAccountRequest.java` — B098; 20 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/dto/CreateEInvoiceSubmissionRequest.java` — B098; 21 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/dto/EInvoiceAccountResponse.java` — B098; 14 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/dto/EInvoiceConnectionTestResponse.java` — B098; 10 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/dto/EInvoiceCredentialsRequest.java` — B098; 13 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/dto/EInvoiceInvoiceRecordResponse.java` — B098; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/dto/EInvoiceRoutingDecisionResponse.java` — B098; 10 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/dto/EInvoiceSubmissionResponse.java` — B098; 15 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/dto/IssueSaleEInvoiceRequest.java` — B099; 12 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/dto/UpdateEInvoiceAccountEnabledRequest.java` — B099; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/api/dto/UpdateEInvoiceAccountRequest.java` — B099; 13 lines.

## backend/einvoice/application

- [x] `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceAccountService.java` — B100; 110 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceConfigurationConflictException.java` — B100; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceConnectionTestService.java` — B100; 41 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceHealthStateWriter.java` — B100; 46 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceInvalidRequestException.java` — B100; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceResourceNotFoundException.java` — B100; 6 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java` — B100; 133 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java` — B100; 105 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceTaxpayerService.java` — B100; 65 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java` — B100; 125 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/application/port/EInvoiceProviderPort.java` — B100; 42 lines.

## backend/einvoice/configuration

- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizTransportProperties.java` — B101; 54 lines.

## backend/einvoice/domain

- [x] `backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceAccount.java` — B102; 113 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceAccountHealthStatus.java` — B102; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceDocumentType.java` — B102; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceSubmission.java` — B102; 141 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceSubmissionStatus.java` — B102; 9 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceTaxpayerCheck.java` — B102; 64 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/domain/EncryptedEInvoiceCredentials.java` — B102; 22 lines.

## backend/einvoice/integration

- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/security/AesGcmEInvoiceSecretCipher.java` — B103; 58 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/security/EInvoiceCredentialVault.java` — B103; 56 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/security/EInvoiceCredentials.java` — B103; 11 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/security/EInvoiceKeyMaterial.java` — B103; 22 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/security/EInvoiceKeyProvider.java` — B103; 6 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/security/EInvoiceKeyUnavailableException.java` — B103; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/security/EInvoiceSecretCipher.java` — B103; 8 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/security/EnvironmentEInvoiceKeyProvider.java` — B103; 44 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizArchiveSendResult.java` — B103; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizArchiveStatusResult.java` — B103; 4 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizCheckUserResult.java` — B103; 4 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizEInvoiceAdapter.java` — B103; 99 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizFailureCategory.java` — B104; 12 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizHttpExchange.java` — B104; 8 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizIntegrationException.java` — B104; 22 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizInvoiceResult.java` — B104; 8 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizInvoiceStatusResult.java` — B104; 4 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizLoginResult.java` — B104; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSendInvoiceResult.java` — B104; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizService.java` — B104; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSessionCache.java` — B104; 47 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSoapClient.java` — B104; 77 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSoapEnvelopeWriter.java` — B104; 162 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSoapResponseParser.java` — B104; 188 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizTransport.java` — B105; 37 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizTransportResponse.java` — B105; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/integration/soap/JdkIzibizHttpExchange.java` — B105; 58 lines.

## backend/einvoice/persistence

- [x] `backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceAccountRepository.java` — B106; 22 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceNumberAllocator.java` — B106; 38 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceSubmissionRepository.java` — B106; 22 lines.
- [x] `backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceTaxpayerCheckRepository.java` — B106; 11 lines.

## desktop/einvoice/API client

- [x] `desktop/src/renderer/features/einvoice/api.ts` — B150; 31 lines.

## desktop/einvoice/component / context

- [x] `desktop/src/renderer/features/einvoice/SaleEInvoiceSection.tsx` — B151; 121 lines.

## desktop/einvoice/page

- [x] `desktop/src/renderer/features/einvoice/EInvoiceTestPage.tsx` — B152; 275 lines.

## desktop/einvoice/types

- [x] `desktop/src/renderer/features/einvoice/types.ts` — B153; 31 lines.

## migration

- [x] `backend/src/main/resources/db/migration/V52__einvoice_izibiz_phase_1.sql` — B236; 106 lines.
- [x] `backend/src/main/resources/db/migration/V53__einvoice_sale_routing_phase_2.sql` — B236; 72 lines.

## Partial/context coverage

**507 unique physical production context lines**: 13 previously reviewed files / 482 lines and 2 pending boundary files / 25 lines. [context-files.csv](context-files.csv) records exact merged inclusive ranges, SHA-256 and purpose. Neither kind receives new full-file credit; pending boundary files stay NOT_REVIEWED.

**7 supporting business-document lines**, excluded from production counts:

- `docs/domain/REGULATORY_ASSUMPTIONS.md` — 171-177 (7 lines).

Counts include physical blank/comment lines. Searches, repeated reads and administrative review documents do not inflate counts. The initial truncated domain output was repaired by complete smaller reads before full-file credit; raw events alone do not declare review completion. No minified resource character accounting is needed this Stage.

**Cumulative: 911 / 1107 fully reviewed; 196 NOT_REVIEWED.** [coverage-checklist.csv](coverage-checklist.csv) preserves all Stage 0 identities/batches and Stage 1–8 fields. [reviewed-files.csv](reviewed-files.csv) contains only new Stage 9 credit.
