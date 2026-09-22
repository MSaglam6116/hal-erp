# HKS Phase 2 — Read-Only Core Implementation

## Phase 2 Scope

Phase 2 introduces the first executable HKS integration boundary in HAL ERP. It supports
SOAP 1.1 reference and query reads only. Remote results remain reference information or
read-only observations; they cannot create or update goods receipts, consignment receipts,
lots, inventory movements, sales or financial movements.

The runtime contains no HKS command adapter, write API, write worker, notification outbox,
`HksKunye` aggregate, inbound acceptance workflow, settlement/İcmal calculation, statutory
rüsum engine or e-Transformation implementation.

## Phase 1 Baseline

Phase 1 remains intact:

- `GoodsReceipt` is the purchase aggregate and completion creates purchase inventory plus
  exactly one `PRODUCER_PURCHASE` movement.
- `ConsignmentReceipt` is independent; completion creates custody inventory with
  `CONSIGNMENT` provenance and no producer purchase payable.
- Lot provenance remains `PURCHASE` or `CONSIGNMENT`; no HKS künye is stored on `Lot`.
- HKS accounts are organization-owned, default to `READ_ONLY`, and persist only AES-GCM
  credential envelopes under deployment-owned versioned keys.
- HKS workplace mappings remain explicitly approved and tenant scoped.

## WSDL Provenance

The three official WSDLs were retrieved only from the official endpoints recorded by Phase
0, compared byte-for-byte by SHA-256, and pinned under
`backend/src/main/resources/hks/wsdl`. The build and runtime never download contracts.

| Service | Official source | Pinned SHA-256 | Phase 0 baseline | Match |
|---|---|---|---|---|
| BildirimService | `https://ws.gtb.gov.tr:8443/HKSBildirimService?wsdl` | `7c980246e814a311edd1fbab9dcac321545b600e44bcf9fb1ab27989d791907d` | same | YES |
| GenelService | `https://ws.gtb.gov.tr:8443/HKSGenelService?wsdl` | `8913f636eadc4a460f258f08e6d2da518bf16aa3d6a54fd592f6f7f844411e14` | same | YES |
| UrunService | `https://ws.gtb.gov.tr:8443/HKSUrunService?wsdl` | `361be8200bf019c8724c7828ce95fb0d81408be4894e8118581d808c971d4316` | same | YES |

No operation, SOAPAction, namespace, wrapper, DTO field/type, occurrence or nillability drift
was detected.

## Contract Snapshot

`HksContractSnapshotTests` pins all three hashes and verifies the reviewed operation names,
wrappers, SOAPActions, namespaces and authentication field order. Snapshot changes are not
automatic: any mismatch fails the tests and requires human contract review.

The pinned contract contains 24 operations: 14 `REFERENCE`, 9 `READ` and exactly 1 `WRITE`.
The only write is `BildirimServisBildirimKaydet`.

## SOAP Stack / Binding Strategy

The adapter uses JDK `HttpClient` and a small HAL-owned document/literal SOAP 1.1 mapper.
This was chosen instead of generated primitive-heavy DTOs so the boundary can preserve the
difference between absent, nil, empty and actual zero values and can retain XML decimal/date
lexical forms. Provider XML structures do not cross the HKS infrastructure boundary.

Transport properties define explicit connect/read timeouts, maximum response bytes, maximum
result count and maximum query window. Redirects are disabled, endpoints must use HTTPS and
transport execution has a deployment-level opt-in that defaults to disabled. Response bodies
are streamed and rejected after the configured byte limit.

The parser is namespace-aware and enables secure processing while disabling DOCTYPE,
external general/parameter entities, external DTDs and external schemas. SOAP Faults, HTTP
errors, timeouts, TLS failures, malformed XML and HKS business errors are normalized.

## Anti-Corruption Boundary

Application services depend only on HAL-owned `HksReferenceGateway` and `HksQueryGateway`
ports. `HksSoapGatewayAdapter` translates between those records and infrastructure SOAP
requests/results. No receiving, consignment, inventory, sale, finance, producer, customer or
desktop API contract depends on provider-generated or provider-shaped Java types.

`HksCommandGateway` remains a Phase 1 interface without a production implementation or
Spring bean.

## Operation Classification

| Service | Operation | Classification | Phase 2 transport |
|---|---|---|---|
| Bildirim | BildirimServisBelgeTipleriListesi | REFERENCE | allowed |
| Bildirim | BildirimServisBildirimEtiket | READ | allowed |
| Bildirim | BildirimServisBildirimKaydet | WRITE | **blocked before transport** |
| Bildirim | BildirimServisBildirimTurleri | REFERENCE | allowed |
| Bildirim | BildirimServisBildirimcininYaptigiBildirimListesi | READ | allowed |
| Bildirim | BildirimServisBildirimciyeYapilanBildirimListesi | READ | allowed |
| Bildirim | BildirimServisKayitliKisiSorgu | READ | allowed |
| Bildirim | BildirimServisReferansKunyeler | READ | allowed |
| Bildirim | BildirimServisSifatListesi | REFERENCE | allowed |
| Bildirim | BildirimServisTopluKunye | READ | allowed |
| Genel | GenelServisIller | REFERENCE | allowed |
| Genel | GenelServisIlceler | REFERENCE | allowed |
| Genel | GenelServisBeldeler | REFERENCE | allowed |
| Genel | GenelServisUlkeler | REFERENCE | allowed |
| Genel | GenelServisHalIciIsyeri | READ | allowed |
| Genel | GenelServisIsletmeTurleri | REFERENCE | allowed |
| Genel | GenelServisDepolar | READ | allowed |
| Genel | GenelServisSubeler | READ | allowed |
| Urun | UrunServiceMalinNiteligi | REFERENCE | allowed |
| Urun | UrunServiceUretimSekilleri | REFERENCE | allowed |
| Urun | UrunServiceUrunBirimleri | REFERENCE | allowed |
| Urun | UrunServiceUrunCinsleri | REFERENCE | allowed |
| Urun | UrunServiceUrunMiktarBirimleri | REFERENCE | allowed |
| Urun | UrunServiceUrunler | REFERENCE | allowed |

`HalIciIsyeri`, `Depolar` and `Subeler` are classified as account-context `READ`, not global
reference data, because the WSDL does not prove global visibility.

## Authentication Handling

The backend resolves an organization-scoped account, decrypts its credentials only at the
SOAP adapter boundary, and writes the exact ordered body elements `Istek`, `Password`,
`ServicePassword`, `UserName`. API and desktop callers submit only the internal HKS account
ID plus query criteria after initial account configuration.

Credentials, ciphertext, nonce and key material are excluded from response DTOs, audit
metadata, exceptions and `toString()` output. SOAP envelopes are neither logged nor stored.

## READ_ONLY Defense in Depth

Independent protections are:

1. Exposed application services depend only on reference/query ports.
2. There is no command controller, command worker or command adapter bean.
3. The reviewed operation catalogue classifies every operation explicitly.
4. The network allowlist contains only the 23 Phase 2 non-write operations.
5. The client guard rejects non-allowlisted/write operations before envelope construction.
6. The final transport guard repeats the same check immediately before HTTP exchange.
7. Phase 2 rejects an account unless it is enabled and its mode is exactly `READ_ONLY`;
   `READ_WRITE` configuration never enables transport writes.
8. Runtime HKS transport is disabled unless deployment explicitly enables it.
9. Tests attempt `BildirimServisBildirimKaydet` and assert network request count remains zero.

## Reference Storage

`hks_reference_entries` stores organization/account-scoped external identities as strings,
with dataset, optional parent ID, optional safe code/name, bounded safe attributes, source
operation, SHA-256 content hash, first/last seen timestamps and current observation state.
External HKS numeric IDs are never Java enums or HAL primary keys.

`hks_reference_sync_states` stores account/dataset/criteria freshness, last attempt, last
success, safe failure category/code and cached count. It distinguishes `NEVER_SYNCED`,
`FRESH`, `STALE` and `SYNC_FAILED`.

## Reference Sync Strategy

Sync is explicit/manual; Phase 2 adds no scheduler or aggressive polling assumption. Network
I/O occurs outside the database write transaction. Successful non-empty results are upserted
without changing their external identity. A timeout/failure preserves all cached entries. An
unexpected empty result where cached entries already exist is treated as a data-quality
failure and does not delete or deactivate the cache. APIs return freshness/failure metadata
so stale data is visible to users.

## HKS Error Model

The adapter distinguishes transport success/business success, transport success/business
error, SOAP Fault, HTTP error, TLS error, timeout, malformed response, data-quality error,
authentication failure and unknown remote error. HTTP 200 alone is never considered business
success. `HataKodlari`, `IslemKodu`, `Sonuc`, and nested `HataKodu`/`Mesaj` are evaluated
without assigning undocumented meanings to remote codes.

## Numeric / Date / Nil Handling

- `xsd:double` lexical values are converted at the adapter boundary to `BigDecimal`; NaN,
  Infinity and invalid lexical values are rejected. No persisted/domain `double` is used.
- Künye `xsd:long` values are retained as opaque external `String` values.
- `UniqueId` is an opaque `String`; it is not parsed as UUID or treated as universally unique.
- Timezone-less `dateTime` and unconstrained string dates remain raw lexical values; no zone
  is guessed.
- Presence-aware values retain missing, XML nil, empty string, actual zero and actual false as
  distinct states. Missing/empty/nil collections and nil collection members are preserved.

## Product Mapping

`hks_product_mappings` bridges observed, account-scoped HKS product/variety/quantity-unit IDs
to the existing `OfficialProduct`/`OfficialProductVariant` catalogue. It does not duplicate
the catalogue and does not overwrite `HKS_TEBLIG:*` source keys. Mappings begin
`PENDING_APPROVAL`; an organization administrator must approve explicitly. Display-name
equality never auto-approves a mapping. Database/service checks keep the variant under its
official product and the approver inside the organization.

## Workplace Verification

Phase 1 mappings can be verified against exact type/ID observations from `HalIciIsyeri`,
`Depolar` and `Subeler`. Remote verification records `NOT_CHECKED`, `OBSERVED`, `MISSING`,
`CHANGED` or `REQUIRES_REVIEW`, safe display snapshot and timestamps. It does not change the
administrator's local approval and never remaps to another external ID.

## Registered Person Query

`BildirimServisKayitliKisiSorgu` is exposed as an explicit, authorized, account-scoped read.
TCKN/VKN criteria are excluded from logs/audit metadata. Results are returned as HAL-owned
presence-aware values and never auto-create or auto-merge a producer/customer.

## Reference Künye Query

`BildirimServisReferansKunyeler` accepts only contract-proven criteria and enforces the HAL
query window/result limits. Results are read-only observations. No `HksKunye`, quantity
reservation, inventory update or sale change is created.

## Notification Queries

Both `BildirimServisBildirimcininYaptigiBildirimListesi` and
`BildirimServisBildirimciyeYapilanBildirimListesi` support bounded inspection. Results are not
persisted as business transactions and do not implement the Phase 3 HKS'den Gelenler flow.

## Toplu Künye

`BildirimServisTopluKunye` is available through the read query port with its contract fields.
It returns HAL-owned query rows only; it performs no grouping, physical acceptance, receipt
creation, stock creation or financial posting.

## Bildirim Etiket

`BildirimServisBildirimEtiket` is available as a read query and preserves returned context as
presence-aware values. Any remote price remains regulatory/read evidence and is never copied
to HAL purchase cost or accounting state.

## Connection Health

Health checking uses only `BildirimServisBildirimTurleri`, a low-risk reference operation.
It updates safe local account metadata: health status, last checked time, sanitized failure
category/code and latency. Credentials, SOAP XML and business records are never returned.

## Sanitized Evidence / Redaction

Phase 2 deliberately does not persist raw request/response XML. Structured reference cache or
ephemeral query results plus safe hashes/metadata provide the required evidence without
retaining credential-bearing envelopes. Normal logs contain no SOAP body. Exceptions expose
only normalized category and opaque safe remote code; credential DTOs and SOAP requests have
redacted `toString()` implementations.

## Tenant Isolation

All persisted Phase 2 data contains explicit `organization_id` and `account_id`. Repositories
query by the current organization. Composite foreign keys bind account and organization in
the database. Service checks prevent cross-organization account, mapping, branch, product and
approver use. Foreign-tenant lookup is deliberately indistinguishable from not-found and does
not invoke SOAP.

## Authorization

Account configuration, health, reference synchronization, product mapping and workplace
verification require `ORG_ADMIN`. Operational read queries require one of `ORG_ADMIN`,
`MANAGER` or `RECEIVING`, in addition to account/organization ownership checks. No endpoint
accepts a SOAPAction or arbitrary operation name.

## Database Migration

`V41__hks_phase_2_read_only_core.sql` is the next migration after Phase 1 V40. It:

- adds safe health metadata to `hks_accounts`;
- adds remote verification metadata and tenant/status index to `hks_workplace_mappings`;
- creates `hks_reference_entries` with composite tenant/account identity and lookup indexes;
- creates `hks_reference_sync_states` with scoped uniqueness and freshness/failure indexes;
- creates `hks_product_mappings` with scoped external uniqueness, approval invariants,
  catalogue consistency checks and target lookup index;
- extends the audit allowlists for reference sync, product mapping, verification and query.

It creates no künye, notification, submission attempt, outbox, inbound workflow, settlement,
İcmal or rüsum obligation table. No prior migration was edited. `ddl-auto` remains `validate`.
The PostgreSQL migration test proves clean validation/restart and a populated V38 → V41 path
while preserving historical business rows.

## API Changes

The backend adds organization-scoped endpoints for safe HKS account metadata/credentials,
read-only health, manual reference sync/cache reads, six bounded Bildirim query families,
product mapping approval/rejection, and exact workplace verification. Configuration and sync
are administrator-only; operational queries use the explicit read role policy. There is no
public command endpoint and no API accepts `BildirimKaydet`.

## UI Changes

The desktop adds a minimal ORG_ADMIN HKS definition page. It shows an explicit READ_ONLY
surface, safe account/health/sync states, credential configuration/rotation inputs, manual
reference sync and read-only query tools. Stored username/password/service password,
ciphertext and nonce are absent from desktop response types. There is no send-notification,
HKS write, automatic import or inventory-creation action.

## Live Verification

NOT EXECUTED — CREDENTIALS/APPROVAL NOT PROVIDED.

No production HKS request or production personal/business data was used or captured. The
implementation is ready for the separately approved staged live READ_ONLY sequence.

## Security Review

- Contract hashes match Phase 0 and the write operation is absent from the allowlist.
- `BildirimKaydet` is rejected by both client and transport guards before the HTTP exchange;
  the test network-request count is zero.
- There is no `HksCommandGateway` implementation/bean, command API or write worker.
- HTTPS, finite timeouts, bounded streaming responses, disabled redirects and hardened XML
  parsing are enforced.
- AES-GCM credentials remain encrypted at rest. Production has no default/static key and the
  versioned key provider fails closed when deployment key material is missing/invalid.
- API/desktop output contains configuration booleans/version metadata only, never credentials,
  ciphertext, nonce or keys.
- No SOAP body or credential-bearing evidence is logged/persisted; audit metadata is
  allowlisted and excludes identifiers/criteria that may contain TCKN/VKN.
- Static boundary tests find no HKS dependency on operational/financial repositories and no
  Phase 3/4/5 aggregate/runtime implementation.

Result: **PASS** for offline security and write isolation.

## Test Results

Measured on 2026-09-21:

- The first post-constructor-fix PostgreSQL rerun reached the tests but reported 2 errors
  because the pre-existing migration rehearsal still stopped at V40 while Phase 2 entities
  and Flyway validation require V41. The test harness alone was updated to rehearse V38 →
  V41, include the three Phase 2 tables in its additive-table exclusions/assertions and
  expect three migrations. The immediate rerun below passed.
- `mvn -Dtest=PreHksRemediationPostgresTests test`: 12 tests, 0 failures, 0 errors,
  0 skipped. This includes Flyway populated V38 → V41, repeat validation, tenant security,
  credential ciphertext and purchase/consignment financial assertions.
- `mvn -Dtest=HksContractSnapshotTests,HksReadOnlyTransportTests,HksSoapEnvelopeGoldenTests,HksSoapResponseParserTests,JdkHksHttpExchangeTests,HksReadOnlySoapClientTests,HksSoapGatewayCoverageTests,HksReferenceCacheWriterTests,HksProductAndWorkplaceMappingTests,HksWorkplaceVerificationServiceTests,HksReadQueryServiceTests,HksSoapGatewayTenantTests,HksPhase2BoundaryTests test`:
  44 tests, 0 failures, 0 errors, 0 skipped.
- `mvn -Dtest=BranchOperatingModeTests,GoodsReceiptUpdateServiceTests,GoodsReceiptReversalServiceTests,ConsignmentReceiptServiceTests,LotAcquisitionTypeTests,HksCredentialSecurityTests,HksAccountDomainTests,HksAccountServiceTests,HksWorkplaceMappingServiceTests,HksApiRedactionTests test`:
  35 tests, 0 failures, 0 errors, 0 skipped.
- `mvn clean test`: 551 tests, 0 failures, 0 errors, 1 skipped; BUILD SUCCESS in
  22:39. The skip is the maintained opt-in `P51DesktopSmokeTests`, not an HKS test.
- `npm run typecheck`: PASS.
- `npm run build`: PASS (typecheck plus Electron/Vite main, preload and renderer production
  bundles; 206 renderer modules transformed).
- `npm run test:hks-read-only`: 2 tests, 2 passed, 0 failed/skipped. The first sandboxed
  attempt could not start the Node worker (`spawn EPERM`); the identical approved command
  executed successfully.
- All 14 pre-existing maintained desktop test scripts passed: 104 checks/tests, 0 failed,
  0 skipped. Together with the HKS script: 106 passed, 0 failed, 0 skipped.

## Phase 1 Regression Results

- GoodsReceipt → `PRODUCER_PURCHASE`: **YES**, exactly one for the tested completed purchase.
- ConsignmentReceipt → `PRODUCER_PURCHASE`: **NO**, including after append-only reversal.
- Purchase and consignment lot provenance: preserved.
- Consignment safe reversal: preserved.
- AES-GCM encryption, key-version persistence and API redaction: preserved.
- HKS account/workplace tenant isolation: preserved.

## Known Contract Unknowns

- HKS pagination, maximum date window, maximum response size and rate limits remain
  `REQUIRES OFFICIAL CONFIRMATION`; HAL applies conservative configurable limits.
- Whether reference visibility is globally identical across accounts remains `UNKNOWN`;
  cache/storage therefore stays organization/account scoped.
- Time-zone meaning for timezone-less HKS `dateTime` and unconstrained string dates remains
  `REQUIRES OFFICIAL CONFIRMATION`; raw lexical values are preserved.
- Specific HKS error-code meanings remain `UNKNOWN` unless officially documented or safely
  observed; codes are kept opaque.
- Live TLS/credential/encoding/real-response behavior remains pending the separately approved
  READ_ONLY smoke test.

## Phase 0/1 Deviations

NONE.

The implementation uses the Phase 0 operation contract and Phase 1 security/tenant/domain
foundation without changing settled goods-receipt, consignment, lot or künye boundaries.

## Deferred to Phase 3

- HKS'den Gelenler operational workflow
- `InboundShipmentDraft`
- vehicle/document grouping and discrepancy review
- physical measurement/acceptance
- conversion to draft `GoodsReceipt` or `ConsignmentReceipt`
- any automatic stock or financial consequence from HKS data

## Deferred to Phase 4+

- `BildirimKaydet`, command adapter, write outbox, worker, retries, unknown-outcome handling and
  write reconciliation (Phase 4)
- `HksKunye`, lot association/allocation, regulatory quantity accounting, sale HKS flow,
  commission settlement/İcmal and statutory rüsum rules (Phase 5)
- production load/concurrency/recovery monitoring and staged rollout hardening (Phase 6)
- e-Fatura, e-Arşiv, e-İrsaliye, e-Müstahsil and provider integration (separate roadmap)
