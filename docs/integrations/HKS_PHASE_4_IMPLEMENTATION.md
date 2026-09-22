# HKS Phase 4 implementation

## Phase 4 Scope

Phase 4 adds a durable, tenant-scoped local command pipeline for the single reviewed HKS write operation, `BildirimServisBildirimKaydet`. It does not add a regulatory künye aggregate, stock/finance effects, sale allocation, statutory rüsum calculation, settlement, or e-transformation. No live HKS mutation was executed.

## Phase 3 Baseline

The Phase 1 purchase/consignment aggregates and the Phase 3 incoming-observation-to-draft workflow remain independent of remote write success. No receipt-completion hook automatically creates a notification; an ORG_ADMIN must assemble a typed command from a real local source and approved HKS mappings.

## Deferred Live Write Verification

**NOT EXECUTED.** Approved credentials, a controlled environment, a mutation procedure, and expected regulatory impact were not supplied. Deployment switches remain off by default.

## WSDL Contract Status

The repository-pinned Phase 2 snapshots were checked against the reviewed SHA-256 baselines: BildirimService `7c980246e814a311edd1fbab9dcac321545b600e44bcf9fb1ab27989d791907d`; GenelService `8913f636eadc4a460f258f08e6d2da518bf16aa3d6a54fd592f6f7f844411e14`; UrunService `361be8200bf019c8724c7828ce95fb0d81408be4894e8118581d808c971d4316`. No contract drift was found. The catalogue still has 14 REFERENCE, 9 READ, and exactly 1 WRITE operation.

## BildirimKaydet Wire Contract

`HksBildirimKaydetRequestMapper` creates the pinned SOAP 1.1 document/literal `BaseRequestMessageOf_ListOf_BildirimKayitIstek` wrapper and contract/model namespaces. `HksSoapEnvelopeWriter` preserves the WSDL wrapper order `Istek`, `Password`, `ServicePassword`, `UserName`. The separate write transport allows only the catalogue's exact BildirimKaydet SOAPAction and requires HTTPS. No generated provider DTO escapes the SOAP boundary.

## One-Item-Per-Call Policy

The HAL command request and SOAP mapper reject zero or multiple items. One local command produces exactly one `BildirimKayitIstek` per SOAP exchange; the WSDL does not prove batch atomicity or response matching.

## HksNotification Model

`HksNotification` is a local encrypted immutable command/outbox row, owned by organization/account/branch and linked to a validated local source. It records a deterministic business-command key, command version, payload hash, mapping snapshot/hash, approval, status, claim, safe response evidence, and timestamps. Source and encrypted payload identity cannot change after insertion (JPA updatable flags plus V43 trigger). It is not a `HksKunye` or inventory record.

## HksSubmissionAttempt Model

Each claim creates a tenant-scoped attempt with monotonic number, unique claim token, worker, lease, separate dispatch-start marker, delivery certainty, normalized outcome, retry decision, and safe response identifiers. V43 protects completed attempts from modification. Status and reconciliation histories are append-only.

## Command State Machine

`DRAFT → READY → SENDING → CONFIRMED | FAILED_FINAL | RETRY_WAIT | UNKNOWN_OUTCOME | REQUIRES_REVIEW`; `DRAFT/unsent READY → CANCELLED_BEFORE_SEND`. `RETRY_WAIT` is reserved for proven NOT_SENT retryable failures and pre-dispatch crash recovery. `UNKNOWN_OUTCOME` has no automatic outgoing transition. Conclusive reconciliation may confirm; inconclusive reconciliation requires review. A corrected business payload requires a successor command/version, not mutation of a READY snapshot.

## Local Idempotency

The organization/account/source type/source ID/operation/version tuple is hashed into `business_command_key`. A tenant unique constraint and an account-row lock protect concurrent creation; replay returns the existing command only for the same payload and mapping snapshot hashes. Another payload/version relationship is a conflict. HKS UniqueId is not used as the local key.

## UniqueId Semantics

`UniqueId` is an opaque WSDL string. It is stored exactly as sent/returned and can be a reconciliation filter, but no remote uniqueness, retention, or idempotency guarantee is assumed.

## Payload Encryption

The immutable JSON payload containing possible PII is encrypted before persistence with AES-256-GCM, fresh 12-byte nonce, 128-bit tag, and submission-specific AAD `HAL_ERP:HKS_SUBMISSION_PAYLOAD:V1`. Ciphertext, nonce, format version, and external key version are persisted. No plaintext JSON/XML payload is stored or returned. The submission key namespace is separate from the Phase 1 credential key namespace. Old key versions must remain available for historical command decryption; rotation does not silently rewrite snapshots.

## Worker Claim / Lease

PostgreSQL `FOR UPDATE SKIP LOCKED` selects eligible READY/RETRY_WAIT rows in deterministic order, bounded per poll and effectively one per account. A short transaction sets SENDING, claim token/lease, and attempt row. A second short transaction authenticates the immutable snapshot and sets `dispatch_started_at`. Expired claims without this marker are recoverable as NOT_SENT; expired claims with it become UNKNOWN_OUTCOME. Claim-token checks reject stale finalization.

## Transaction Boundaries

The orchestrating worker is not transactional. Its claim, preparation, dispatch marker, and result finalization are separate transactional collaborators. The gateway call occurs after the marker transaction commits. Both worker and transport assert that no Spring database transaction is active at network dispatch. No source receipt or stock/finance lock spans SOAP.

## Delivery Certainty

Attempts distinguish `NOT_SENT`, `RESPONSE_RECEIVED`, and `MAY_HAVE_BEEN_SENT`. Connection establishment failures may be NOT_SENT; read timeouts, resets, malformed/truncated replies after dispatch, generic SSL exchange failures, and HTTP 5xx are treated as uncertain. HTTP 200 alone is not a business success; parsed envelope/item errors are evaluated separately.

## Retry Policy

Only a proven NOT_SENT connection/TLS establishment failure receives capped exponential backoff (`max-safe-retry-attempts`, `base-retry-delay`, `max-retry-delay`). HTTP/business/auth responses are not automatically retried. Manual same-command retry is limited to a prior NOT_SENT attempt, privileged approval, a reason hash, account readiness, and unchanged mappings. There is no blanket exception retry.

## UNKNOWN_OUTCOME

This is durable uncertainty, not failure. It is never claimable and never automatically resent. Its only safe route is read reconciliation or human investigation. Even zero outgoing-read matches do not prove the original write was absent.

## Reconciliation

The Phase 2 outgoing-notification read gateway queries by the sent opaque UniqueId, outside a database transaction. A single row must also match notification type, product, quantity unit, decimal quantity, and any sent plate/document before confirmation. Missing UniqueId, zero/multiple matches, conflict, truncated/error response, or unavailable payload yields review; read failure retains UNKNOWN_OUTCOME. Criteria and matched identifiers are hashed in history, not logged as PII.

## Manual Review / Retry

ORG_ADMIN may inspect safe metadata and histories, approve a DRAFT, cancel before any claim, request read reconciliation, or approve a proven-NOT_SENT retry with a reason. The API and desktop expose neither direct send nor force resend. A business correction requires a separately reviewed successor command/version.

## Account READ_WRITE Semantics

READ_ONLY accounts may read but cannot write. READ_WRITE accounts retain Phase 2 read access for reconciliation; mode alone cannot cause a write. Account enabled state, exact tenant ownership, status, mappings, transport, credentials, HTTPS, and deployment switches remain independent gates.

## Write Kill Switch

`HALERP_HKS_WRITE_DISPATCH_ENABLED` and `HALERP_HKS_WRITE_SCHEDULING_ENABLED` both default `false`. `HALERP_HKS_TRANSPORT_ENABLED` also defaults `false`. With dispatch off, durable commands remain local and no network mutation occurs. Enabling must be an explicit deployment decision after controlled verification; the desktop cannot change these switches.

## Response Evidence

The parser normalizes process/error codes and exactly one result item. Missing or ambiguous status is not confirmation. The command/attempt retain safe response hash, returned UniqueId, YeniKunyeNo string, and RusumMiktari BigDecimal. Raw credential-bearing SOAP envelopes are not logged or persisted.

## YeniKunyeNo Handling

`YeniKunyeNo` is an opaque external string result only. No HksKunye record, Lot association, regulatory allocation, or stock change is made.

## RusumMiktari Handling

`RusumMiktari` is precision-safe remote evidence only. It creates no MARKET_FEE, legal obligation, percentage, settlement, or financial movement.

## Tenant Isolation

V43 gives each command/attempt/history/reconciliation row explicit organization ownership and composite tenant FKs. Source and branch scope are checked by service and database trigger. Account, product/workplace mapping, predecessor, and actor links are scoped; administrative API lookups use organization-qualified repositories. Worker claims carry organization/account IDs and never combine tenants in one SOAP call.

## Authorization

`HksNotificationController` requires ORG_ADMIN for metadata and actions. No generic authenticated user can submit/send. Runtime write flags are read-only metadata in the API.

## Database Migration

V43 follows V42 without editing older migrations. It creates `hks_notifications`, `hks_submission_attempts`, `hks_notification_status_history`, and `hks_reconciliation_attempts`, with tenant FKs, unique command/source/attempt keys, checks, dispatch/review/history indexes, immutable-payload and append-only-history triggers. It adds no Phase 5 table. The populated V38→V43 rehearsal and clean V43 `ddl-auto=validate` check are recorded below.

## API Changes

`/api/hks/notifications` supports safe list/detail, attempts/history, draft creation, approve, cancel-before-send, read reconciliation, proven-safe retry approval, and read-only runtime-write status. Responses omit payload plaintext, ciphertext, nonce, credentials, and key material. There is no `/send-now`, raw SOAP, arbitrary-operation, or force-resend route.

## UI Changes

The existing HKS settings page links to a minimal Bildirim Kuyruğu screen. It shows safe command/account/status/attempt metadata, explicit account-mode acknowledgement, separate deployment-switch status, and only allowed actions. It has no raw command editor or send-now button. Phase 2 read/query controls remain usable with READ_WRITE accounts.

## Audit

Command creation, approval, cancellation, safe retry and account-mode changes use safe allowlisted IDs, status, attempt number, command hash, and reason hash. No secret, ciphertext, nonce, full person identifier, or SOAP body enters audit metadata.

## Security Review

**PASS for local Phase 4 scope; live mutation NOT EXECUTED.** Static inspection of the final HKS tree and targeted tests found exactly one executable write operation, `BildirimServisBildirimKaydet`. The separate read transport excludes it; the write guard excludes the other 23 operations. There is no direct-send/force-send/force-resend API or generic SOAP mutation route. READ_ONLY accounts and READ_WRITE accounts with dispatch disabled produce zero write requests. Dispatch, scheduling, and underlying transport all default off. UNKNOWN_OUTCOME is not eligible for automatic resend; same-command manual retry requires a conclusively NOT_SENT prior attempt.

The persisted command contains AES-GCM ciphertext/nonce and safe indexed metadata, not plaintext JSON/XML; response DTOs omit plaintext, ciphertext, nonce and keys. Submission payload and credential records have redacted `toString` forms; audit metadata is allowlisted. Neither the write transport nor the worker logs SOAP envelopes, credentials, or payloads. The deployment-owned payload key provider has no embedded production fallback. Phase 4 fixtures use synthetic identifiers only. Phase 4 command/worker/reconciliation code does not call receipt completion or create inventory/financial movements. No `HksKunye`, Lot allocation, sale HKS allocation, settlement/İcmal, statutory rüsum engine, or e-transformation implementation was added.

## Test Results

All counts below are tests/failures/errors/skips. The user-reported final full-backend run on this working tree is the authoritative result:

| Command | Result |
| --- | --- |
| `mvn clean test` | **606/0/0/1 — BUILD SUCCESS — total time 25:41** |
| `mvn -Dtest=HksPhase4WriteBoundaryTests,HksSubmissionWorkerTests,HksReconciliationServiceTests,HksManualRetrySafetyTests,HksSubmissionPayloadSecurityTests test` | 21/0/0/0 — BUILD SUCCESS |
| `mvn -Dtest=PreHksRemediationPostgresTests,HksPhase4SchemaValidationTests test` | 14/0/0/0 — BUILD SUCCESS; populated V38→V43, clean migration with `ddl-auto=validate`, and repeated migration covered |
| `mvn -Dtest=HksIncomingObservationWriterTests,InboundShipmentConversionTests,InboundShipmentWorkflowTests,InboundShipmentDomainTests,HksPhase3ScopeTests test` | 32/0/0/0 — BUILD SUCCESS |
| `mvn -Dtest=HksContractSnapshotTests,HksPhase2BoundaryTests,HksReadOnlyTransportTests,HksReadOnlySoapClientTests,HksSoapGatewayCoverageTests,HksSoapGatewayTenantTests,HksSoapEnvelopeGoldenTests,HksSoapResponseParserTests,HksReadQueryServiceTests,HksReferenceCacheWriterTests,HksWorkplaceVerificationServiceTests,HksApiRedactionTests,JdkHksHttpExchangeTests test` | 44/0/0/0 — BUILD SUCCESS |
| `mvn -Dtest=ConsignmentReceiptServiceTests,GoodsReceiptUpdateServiceTests,GoodsReceiptReversalServiceTests,HksAccountServiceTests,HksCredentialSecurityTests,HksAccountDomainTests,HksProductAndWorkplaceMappingTests,HksWorkplaceMappingServiceTests test` | 30/0/0/0 — BUILD SUCCESS |

Full backend result exactly as supplied: `mvn clean test`; Tests run: **606**; Failures: **0**; Errors: **0**; Skipped: **1**; **BUILD SUCCESS**; Total time: **25:41**. The skipped test is retained as a skip, not counted as a pass. No production backend code was changed after this final full-suite result.

Desktop: `npm run typecheck` and `npm run build` passed. `npm run test:hks-write` passed 3/0/0/0, `npm run test:hks-read-only` passed 2/0/0/0, and `npm run test:hks-incoming` passed 3/0/0/0. All other maintained scripts in `desktop/package.json` also completed successfully on the final frontend tree: `test:document-summary`, `test:receipt-weights`, `test:unsaved-changes`, `test:p5`, `test:navigation`, `test:create-menu`, `test:report-catalog`, `test:mailto`, `test:calendar`, `test:validation`, `test:business-numbering`, `test:official-catalog`, `test:tenant-subscription`, and `test:subscription-purchase`. Individual test counts for the two legacy `.cjs` scripts were not retained; their process exit codes were zero. No desktop regression command remained outstanding.

## Phase 3 Regression

Incoming observations remain read evidence. Physical 500→492 acceptance and both conversions still create DRAFT receipts only; this Phase 4 pipeline does not invoke receipt completion or post stock/finance.

## Phase 2 Regression

The catalogue remains REFERENCE 14 / READ 9 / WRITE 1 / TOTAL 24. The read transport continues rejecting BildirimKaydet. READ_WRITE now retains safe read access, specifically for reconciliation.

## Phase 1 Regression

GoodsReceipt completion still posts a PRODUCER_PURCHASE movement; ConsignmentReceipt completion does not. Lot provenance and consignment reversal remain in their Phase 1 aggregates.

## Live Verification Debt

Phase 2: TLS/authentication, actual read shapes, nil/date/decimal behavior, reference visibility, and query limits. Phase 3: incoming structure, TopluKunye grouping, BildirimEtiket enrichment, UniqueId replay behavior, date/quantity/unit semantics. Phase 4: actual write authorization and acceptance, business error codes, UniqueId/YeniKunyeNo/RusumMiktari semantics, duplicate behavior, eventual consistency, reconciliation delay, timeout behavior, batch semantics, official correction/cancellation procedure, and safe operational retry policy. All require approved controlled testing before rollout.

## Known Unknowns

The WSDL does not prove legal notification-type/role rules, remote UniqueId idempotency, batch atomicity, server retry safety, reconciliation consistency, or official cancellation. Phase 4 does not guess them.

## Phase 0/1/2/3 Deviations

NONE. Allowing READ_WRITE accounts to continue Phase 2 reads is the Phase 4 account-mode evolution explicitly required for reconciliation, not a change to the read transport allowlist.

## Deferred to Phase 5

HksKunye, HksLotAssociation, HksKunyeAllocation, regulatory quantity reservation/consumption, sale HKS flow, commission settlement/İcmal, statutory rüsum obligation/calculation/accounting, and e-transformation remain deferred.

## Deferred to Phase 6

Controlled live write rollout, operational monitoring, load/recovery drills, validated rate/timeout policy, secret rotation operations, and production runbooks remain deployment hardening work.
