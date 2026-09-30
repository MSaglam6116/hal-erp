# Phase 5A — Provider and Regulatory Certification Preparation

## Status

**PREPARED / EXTERNAL CERTIFICATION DEFERRED**

Phase 5A does not certify Izibiz, GİB, HKS, NES, or any legal rule. It records what HAL ERP proves locally, what authoritative evidence is still required, and which future sandbox/live checks must occur before transport enablement. No provider transport, scheduler, credential, external database, or network service was used.

The authoritative row-level inventory is [PHASE5_CERTIFICATION_MATRIX.csv](PHASE5_CERTIFICATION_MATRIX.csv). No row uses status `CERTIFIED`.

## Matrix summary

| Domain | Total items | Locally verified | External verification required |
|---|---:|---:|---:|
| `EINVOICE_PROVIDER` | 41 | 12 | 29 |
| `HKS_PROVIDER` | 25 | 7 | 18 |
| `HKS_REGULATORY` | 20 | 0 | 20 |
| **Total** | **86** | **19** | **67** |

| Verification category | Count | Phase 5A meaning |
|---|---:|---|
| `LOCAL_CONTRACT_VERIFIABLE` | 19 | Proven by current source and focused offline tests |
| `PROVIDER_DOCUMENTATION_REQUIRED` | 26 | Current authoritative provider material required |
| `SANDBOX_RUNTIME_REQUIRED` | 19 | Authorized provider test environment required |
| `REGULATORY_SOURCE_REQUIRED` | 19 | Current official legal/regulatory source and accountable review required |
| `BUSINESS_DECISION_REQUIRED` | 2 | Product/operating policy approval required |
| `LIVE_CERTIFICATION_REQUIRED` | 1 | Production onboarding/certification evidence required |

## Current marker coverage

Current authoritative source inputs contain three exact `UNVERIFIED_PROVIDER_CONTRACT` occurrences and two exact `UNVERIFIED_REGULATORY_CONTRACT` occurrences. Each is linked by a unique `marker_coverage=` tag in the matrix:

| Marker source | Occurrences | Matrix coverage |
|---|---:|---|
| `S9_C5_PROVIDER_RESPONSE_VALIDATION.md` provider boundary | 1 | Authentication retry; CheckUser; archive acceptance/provider evidence |
| `S9_C4_S9_C7_EARCHIVE_CANCELLATION_SAFETY.md` provider boundary | 1 | Cancellation success/rejection/uncertain outcome |
| `MEGA2_HKS_REGULATORY_INTEGRITY.md` provider boundary | 1 | HKS status; retry/idempotency; correction/cancellation/supersession |
| `MEGA2_HKS_REGULATORY_INTEGRITY.md` regulatory location note | 1 | Official workplace-type completeness |
| `MEGA2_HKS_REGULATORY_INTEGRITY.md` regulatory summary | 1 | Rates; units; mappings; official correction policy |

These markers are certification boundaries, not reopened product defects.

## Izibiz / e-document boundary

### Locally proven HAL ERP invariants

- Account UUID, credential generation, and endpoint set scope the in-memory session cache; bearer sessions are not persisted.
- Credential rotation/account invalidation cannot reuse an obsolete cached session.
- Returned document identifiers must correlate to the submitted/requested ID and UUID.
- Operation-specific parser validation rejects wrong namespaces, wrappers, cardinality, malformed XML, unsafe evidence, and missing identity.
- Malformed/uncertain evidence is never promoted to definite success.
- A sale-scoped issuance reservation is acquired before provider send; only its owner proceeds.
- An e-Archive cancellation claim is acquired before provider cancellation; only its token owner proceeds.
- Uncertain cancellation remains `CANCELLATION_PENDING`; no blind repeat is enabled.
- E-document transport remains disabled by default.

### Provider-specific assumptions still unverified

- Current login request fields, session lifetime, renewal behavior, and the assumption that 401/403 always precedes business processing.
- Current CheckUser wrapper/field contract; empty-result meaning; multiple-USER/alias meaning; taxpayer routing semantics.
- Exact e-Fatura/e-Archive operation names, namespaces, wrapper structures, mandatory fields, size limits, and content rules.
- Provider-defined acceptance/rejection evidence, status meanings, GİB/error-code mapping, retryability, idempotency, duplicate behavior, and timeout reconciliation.
- Whether archive acceptance always supplies `WEB_KEY`.
- Whether an empty exact cancellation response proves success and whether `ERROR_TYPE` conclusively proves no cancellation.
- Production endpoint/TLS/certificate/account/fiscal onboarding.

## Offline Izibiz evidence pack

The synthetic catalog at `scripts/tests/fixtures/phase5/izibizOfflineFixtures.json` contains 17 deliberately non-authoritative shapes:

- authentication success/failure;
- CheckUser empty/single/multiple;
- send success and explicit rejection;
- malformed response, wrong namespace, wrong wrapper, and missing correlation identity;
- status success/rejection/unknown;
- archive cancellation success/rejection/ambiguous.

All identifiers are conspicuously synthetic. The fixture declaration explicitly says it proves only: “HAL ERP behaves safely given this shape.” It does not claim: “This is the provider contract.” Existing parser, writer, adapter, and session tests remain the executable local evidence; Phase 5A adds no live client.

## Future Izibiz sandbox plan — not executed

Execution requires separate authorization and an approved provider sandbox:

1. Obtain sandbox credentials through an authorized company account; never use customer production credentials.
2. Verify official endpoint, certificate chain, TLS requirements, WSDL/XSD versions, and expected checksums.
3. Provision one isolated HAL ERP provider account and record its credential generation without logging secrets.
4. Perform authentication and correlate the response with sanitized transport evidence.
5. Test session reuse, expiry, renewal, rotation, and rejected-session behavior.
6. Run CheckUser for an authorized known sandbox taxpayer.
7. Run CheckUser for an authorized known sandbox non-taxpayer.
8. Issue one synthetic e-Fatura and verify invoice ID/UUID correlation.
9. Query the e-Fatura status and reconcile local/provider state.
10. Issue one synthetic e-Archive invoice and verify ID/UUID/WEB_KEY behavior.
11. Query the e-Archive status and reconcile optional/intermediate fields.
12. Perform one controlled e-Archive cancellation using synthetic data.
13. Exercise an explicit provider rejection if the sandbox supports it.
14. Exercise a controlled timeout/connection interruption and record whether processing occurred.
15. Submit a controlled duplicate/idempotency case under provider-approved conditions.
16. Verify request/response correlation and provider reference permanence for every operation.
17. Preserve sanitized logs with no session IDs, credentials, document content, or personal/tax data.
18. Reconcile HAL ERP database state with provider state after each operation before continuing.

No real customer fiscal document should be used where the sandbox supports synthetic data.

## HKS provider boundary

### Locally proven HAL ERP invariants

- Read transport, write dispatch, scheduling, and sale dispatch gates default off.
- Final pre-network dispatch rechecks account mode, transport/write gates, tenant-owned source evidence, and current sale eligibility.
- Stale/ineligible work makes zero provider calls and never mutates a Sale merely to unblock the queue.
- Delivery certainty distinguishes `NOT_SENT`, `RESPONSE_RECEIVED`, and `MAY_HAVE_BEEN_SENT`; malformed write evidence is never success.
- Physical notification binding uses the actual SaleItem and destination-lot allocation with product, variant, unit, and quantity checks.
- Missing/ambiguous/unobserved mapping fails closed into rejection or explicit review.
- Incoming observations, physical lot bindings, and finalized assessment provenance are immutable/append-only locally.
- V58 freezes the input notification and deterministic evidence hash; mutable mappings do not rewrite finalized history.

### Provider assumptions still unverified

- Authentication/account and endpoint/environment contracts.
- Currency of repository WSDL snapshots, namespaces, wrappers, request cardinality, identifier formats, mandatory fields, and numeric precision.
- Meaning of success, rejection, pending/processing, error codes, returned UniqueId/künye identities, and reconciliation/query capabilities.
- Provider idempotency, duplicate behavior, timeout delivery certainty, retry rules, and authentication-failure processing.
- Provider correction, cancellation, reversal, and supersession technical behavior.

## HKS official-source validation plan — not executed

An accountable legal/regulatory review must obtain dated authoritative material and map citations to matrix rows. It must establish independently:

- mandatory inbound and sale reporting fields;
- official workplace/location/product/variety/unit mappings;
- quantity precision and unit conversions;
- producer and transferred-stock reporting requirements;
- rüsum applicability/exemption classifications;
- current rates, adjustment decisions, and effective dates;
- assessment base and rounding rules;
- correction/cancellation/supersession procedure and deadlines;
- immutable evidence, audit, and retention requirements.

Seeded percentages, code comments, variable names, UI labels, and current mappings are not authoritative evidence. No rate or mapping is changed in Phase 5A.

## Future HKS test-environment plan — not executed

After official-source review establishes legal inputs:

1. Obtain an authorized HKS test account and official environment endpoints/certificates.
2. Compare issued WSDL/XSD and operation catalog to the repository snapshots.
3. Validate account authentication, modes, workplace/reference/product queries, and result limits.
4. Validate one synthetic inbound observation and immutable evidence correlation.
5. Validate one synthetic sale notification using an approved official mapping and actual local physical binding.
6. Exercise success, explicit rejection, pending/processing if supported, SOAP fault, and malformed/unknown evidence.
7. Exercise provider-approved duplicate and idempotency scenarios.
8. Exercise controlled timeout/retry behavior and reconcile remote/local status before retry.
9. Validate returned reference identities and authoritative reconciliation/query capability.
10. Validate correction/cancellation flows only after their legal and provider contracts are approved.
11. Preserve sanitized evidence without credentials, personal identifiers, or raw protected payloads.

Provider schema/status evidence and legal truth must be signed off separately; one cannot substitute for the other.

## Transport enablement gate

### E-document

Production readiness is blocked while any `EINVOICE_PROVIDER` row with `blocking_for_transport_enablement=true` remains:

- `PROVIDER_DOC_REQUIRED`;
- `SANDBOX_REQUIRED`; or
- `LIVE_CERTIFICATION_REQUIRED`.

### HKS

HKS transport/write/scheduling/sale dispatch must remain disabled while any blocking HKS row remains:

- `PROVIDER_DOC_REQUIRED`;
- `SANDBOX_REQUIRED`;
- `REGULATORY_SOURCE_REQUIRED`; or
- `LIVE_CERTIFICATION_REQUIRED`.

Local tests do not override these gates. Default-off configuration remains unchanged.

## Certification stop conditions

Future certification must stop and open a separately reviewed defect/change request if:

- authoritative documentation disagrees with current request/parser behavior;
- sandbox shapes materially differ from fixtures or current validation;
- provider idempotency/retry guarantees are weaker than assumed;
- cancellation, correction, or supersession semantics differ;
- official HKS mappings, rates, dates, units, or rounding differ;
- a mandatory field is not modeled;
- an ambiguous provider outcome cannot be represented safely.

Certification activity must not silently patch production code or migrations.

## Focused offline verification

- Matrix/marker/fixture/default-gate source contract: **1 script passed**; 86 matrix items, 3 provider markers, 2 regulatory markers, and 17 synthetic fixtures verified.
- Izibiz provider-independent writer/parser/adapter/session tests: **53 tests, 0 failures, 0 errors, 0 skipped**.
- HKS provider-independent contract/envelope/write-boundary/eligibility/provenance/rüsum tests: **66 tests, 0 failures, 0 errors, 0 skipped**.
- Combined focused Java evidence: **119 tests, 0 failures, 0 errors, 0 skipped**.

All tests were offline and non-PostgreSQL. Provider behavior was represented only by mocks or synthetic response shapes.

## Phase 5A safety record

- Production code modified: **NONE**
- Migrations modified: **NONE**; V59 remains latest
- Transport settings modified: **NONE**
- E-document transport enabled: **NO**
- HKS transport/write/scheduler/sale dispatch enabled: **NO**
- External database calls: **NONE**
- Provider calls: **NONE**
- Credentials used: **NONE**
- Live provider certification: **NOT PERFORMED**
