# HKS Implementation Plan

## 1. Purpose and guardrails

This plan turns the Phase 0 contract and architecture findings into an implementation sequence. It does not authorize an HKS mutation, encode a legal rate, or expand the scope into e-Transformation.

The authoritative contract baseline used by Phase 0 is recorded in [HKS_CONTRACT_MATRIX.md](HKS_CONTRACT_MATRIX.md). Every implementation phase must keep these guardrails:

- Pin generated or hand-written SOAP bindings to the reviewed WSDL hashes. Treat a WSDL hash change as a contract-change event, not as an automatic dependency update.
- Keep HKS network calls outside business database transactions.
- Keep local physical inventory (`Lot` and `InventoryMovement`) separate from regulatory identity and quantity (`HksKunye`).
- Keep current purchase `GoodsReceipt` semantics backward-compatible. A commission receipt must not create `PRODUCER_PURCHASE` at receipt completion.
- Default every HKS account and deployment to `READ_ONLY`; enabling writes requires an explicit, audited tenant-level action and a production rollout decision.
- Never hardcode HKS numeric reference identifiers in Java enums.
- Never persist or log unredacted HKS credentials or credential-bearing SOAP envelopes.
- Keep e-Fatura, e-Arşiv, e-İrsaliye and e-Müstahsil adapters outside the HKS module.

## 2. Phase dependency map

```mermaid
flowchart LR
    P0[Phase 0<br/>Contract & architecture] --> P1[Phase 1<br/>Domain foundation]
    P1 --> P2[Phase 2<br/>Read-only HKS core]
    P2 --> P3[Phase 3<br/>Incoming goods]
    P3 --> P4[Phase 4<br/>HKS write]
    P3 --> P5[Phase 5<br/>Künye, sales, settlement, rüsum]
    P4 --> P5
    P5 --> P6[Phase 6<br/>Production hardening]
```

Phase 4 and the early, non-write portions of Phase 5 can be developed behind disabled feature flags after Phase 3 stabilizes. A production Phase 5 rollout must nevertheless depend on the relevant Phase 4 reconciliation behavior and official regulatory confirmation.

## 3. Phase 0 — Contract and architecture

### Delivered scope

- Repository architecture and current posting behavior analysis.
- Complete 24-operation SOAP contract matrix.
- Trader versus commission-agent decision.
- Lot versus künye boundary and target persistence model.
- Incoming-goods, read-only, write/outbox, credential, tenancy and rüsum designs.
- Explicit regulatory and policy assumption register.

### Exit criteria

- All three WSDLs are inventoried and hashed.
- All 24 operations have their action, wrappers, DTOs, occurrence rules and classification recorded.
- No production source, migration, configuration or runtime behavior has changed.
- All unknown policy and legal questions are visible rather than embedded as code assumptions.

## 4. Phase 1 — Domain foundation

### Exact recommended scope

Phase 1 should implement the minimum local domain foundation needed before any SOAP client exists:

1. Add an organization/company/branch operating-mode policy that can express `TRADER_ONLY`, `COMMISSION_AGENT_ONLY`, and `MIXED`, with an explicit default for mixed branches. Keep `ProducerType` as `INDIVIDUAL`/`COMPANY`; it must not carry operating mode.
2. Keep `GoodsReceipt` purchase-only and backward-compatible. Add a separate `ConsignmentReceipt` aggregate and items with draft, completion and reversal flows. Completion creates physical `Lot` and ledger movements but no `PRODUCER_PURCHASE` financial movement.
3. Extract only the small shared inbound validation, numbering, lot-creation and inventory-ledger collaborators justified by the two receipt aggregates. Do not introduce a generic all-purpose receipt aggregate.
4. Add immutable acquisition/ownership provenance to newly created lots so purchase and consignment stock can be reported and settled correctly. Existing lots need a safe migration default corresponding to purchase stock.
5. Add the HKS account configuration boundary: organization ownership, environment, `READ_ONLY`/`READ_WRITE` mode, active/health metadata, encrypted credential envelope and credential version. Implement a `SecretCipher`/`KeyProvider` abstraction backed by an approved deployment secret mechanism; do not invent a static key.
6. Add branch-to-HKS-workplace mapping metadata without synchronizing or hardcoding remote IDs. Mapping activation must require an explicit administrator choice.
7. Add audit event types and safe metadata contracts for operating-mode changes, credential rotation, receipt completion/reversal and workplace mapping. Audit metadata must contain no credential values.
8. Define HKS read and write ports as module boundaries, but do not implement SOAP transport, call a real endpoint, persist fake lookup IDs, or enable any HKS mutation.

Producer settlement/icmal calculation, HKS künye allocation, live lookup synchronization, SOAP bindings and legal rüsum rates are intentionally not Phase 1 behavior. The Phase 1 consignment aggregate must expose stable source identifiers and accounting hooks so those later modules can attach without changing receipt identity.

### Dependencies

- Approval of the separate `ConsignmentReceipt` decision.
- Product decision on the level at which operating-mode policy may be restricted: organization/company/branch. The transaction remains the authoritative immutable fact regardless of the chosen administrative defaults.
- Approved deployment key provider or external secret-store capability for credential encryption.
- A data migration decision for the acquisition provenance of historical lots.

### Tests

- Unit tests for operating-mode validation and immutable transaction mode.
- Integration tests proving trader receipt completion still posts exactly one `PRODUCER_PURCHASE`, while consignment completion posts none.
- Ledger tests for consignment completion/reversal and untouched-lot reversal constraints.
- Tenant-leakage tests for account/workplace configuration.
- Encryption round-trip, key-version and redaction tests with test-only keys.
- Existing goods receipt, sale, reporting and idempotency regression suites.

### Acceptance criteria

- Existing trader receipt API behavior and reporting remain unchanged.
- Commission stock can be received, physically ledgered and reversed without a purchase payable.
- A transaction's purchase/consignment nature cannot change after completion.
- HKS secrets cannot be read through any desktop/API response, log or audit record.
- There is no executable HKS network path.

## 5. Phase 2 — HKS read-only core

### Scope and order

1. Import or generate SOAP 1.1 document/literal bindings from the pinned WSDL baseline. Keep generated contract objects inside the infrastructure adapter; do not leak them into the domain.
2. Implement the three service clients behind `HksReadGateway`; configure endpoint, timeouts, TLS trust and message redaction centrally.
3. Add a transport-level mutation guard and ensure no `HksWriteGateway` bean is enabled in `READ_ONLY` mode.
4. Implement global reference storage and sync metadata for stable reference families, plus account/organization-scoped storage where results are credential-contextual.
5. Synchronize low-risk reference operations first: GenelService and UrunService references, then sifat, notification type and document type.
6. Add registered-person lookup and notification/künye queries as explicit user actions with bounded date ranges and pagination/size safeguards at the HAL API boundary.
7. Add organization-scoped `HksProductMapping` and workplace mapping verification. `OfficialProduct`/`OfficialProductVariant` remain the HAL catalog; HKS IDs are adapter mappings, not replacements.
8. Add connection-health/status using a non-mutating reference call. Health output must reveal neither credentials nor sensitive response data.

### Live-account verification sequence

The first real-account session must run with all of these controls simultaneously:

- account mode is `READ_ONLY`;
- only the read-gateway component is registered;
- an operation allowlist contains no `BildirimServisBildirimKaydet`;
- a SOAP interceptor rejects the write SOAPAction before transport;
- server and desktop features expose no write control;
- sanitized request metadata is reviewed before and after the session.

Begin with Genel/Urun references and the three Bildirim reference lists. Move to `KayitliKisiSorgu`, `ReferansKunyeler`, notification lists, `TopluKunye` and `BildirimEtiket` only with known non-destructive query parameters and an approved data-access purpose. Their contract is read-only, but their production data sensitivity and query cost still require review.

### Tests

- WSDL snapshot tests that fail on operation, SOAPAction, wrapper or field changes.
- Local SOAP stub tests for success, nil/empty values, SOAP fault, business `HataKodlari`, timeout and malformed responses.
- Golden-wire tests proving exact wrapper and namespace serialization.
- Numeric conversion tests proving `double` enters the domain through a decimal-safe lexical conversion boundary and never becomes persisted binary floating point.
- Date parser tests with captured, sanitized examples; string date formats remain configurable until observed and confirmed.
- Read-only enforcement tests at service, bean, action-allowlist and transport layers.
- Cross-organization query/cache tests.
- Credential and XML redaction tests.
- A manually approved production smoke test restricted to the read sequence above.

### Acceptance criteria

- All 23 non-write operations are callable only through the read boundary and classified as in the matrix.
- The single write action is demonstrably blocked before network transport.
- Reference results record sync time/source and tolerate a prior-cache fallback without turning remote names into business keys.
- No HKS response can create completed inventory, financial movement or sale state.
- Product/workplace mappings are organization-scoped and explicitly approved.

## 6. Phase 3 — HKS incoming goods / Toplu Mal Kabul

### Scope and order

1. Persist normalized remote-notification observations and import checkpoints without treating them as local business transactions.
2. Evaluate remote identity within organization/account/source operation. Treat `UniqueId`, when present, as the strongest notification-correlation candidate but not a proven universal key; treat künye number as regulatory identity; preserve content-fingerprint observations when facts conflict. Never deduplicate by plate or document number alone.
3. Build `InboundShipmentDraft` grouping around vehicle/document/sender context while preserving each remote record independently.
4. Require product, producer/person and workplace resolution. Unmapped or ambiguous records enter `REQUIRES_REVIEW`.
5. Add physical verification lines recording declared quantity, measured quantity, accepted quantity, rejected/missing quantity, reason and evidence.
6. Convert an approved draft explicitly to either existing purchase `GoodsReceipt` or `ConsignmentReceipt` based on the selected business model. Conversion is idempotent and audited.
7. Create lots only from accepted physical quantity, then associate the resulting lots with separately persisted `HksKunye` observations.

### Discrepancy invariant

For an HKS-declared 500 KG and physically accepted 492 KG, usable inventory is 492 KG. The original 500 KG remains immutable integration evidence; the 8 KG difference is a structured discrepancy. Missing, rejected, partial and wrong-product cases follow the same rule and cannot be auto-completed.

### Tests

- Replay and overlapping-window imports.
- Duplicate `UniqueId`, same künye under distinct observations and missing-identifier cases.
- 500/492, zero acceptance, partial acceptance, rejection and wrong mapping scenarios.
- Concurrent draft conversion and idempotent retry.
- Purchase versus consignment conversion and correct financial side effects.
- Cross-organization and cross-account deduplication isolation.

### Acceptance criteria

- Remote data alone never creates sellable inventory.
- Every accepted inventory quantity has a local verification actor/time and a receipt/lot ledger trail.
- Re-importing a remote observation cannot duplicate receipts, lots or financial movements.
- Physical and regulatory discrepancies remain explainable and reconcilable.

## 7. Phase 4 — HKS write / Bildirim

### Prerequisites

- Written approval of the mutation test procedure and account policy.
- Official confirmation of field semantics and the exact supported cancellation/correction process; the current WSDL exposes no cancellation operation.
- Stable Phase 2 read reconciliation and Phase 3 identity/mapping behavior.
- Operational dashboards and credential rotation procedure.

### Scope and order

1. Add `HksNotification` as the durable local command/outbox record and `HksSubmissionAttempt` as attempt history.
2. In the local business transaction, validate mappings and persist business state plus a `READY` command. Commit before any SOAP call.
3. A worker claims work in a short transaction, marks it `SENDING`, commits, then calls `BildirimServisBildirimKaydet` with no database transaction open.
4. In a new transaction, persist the sanitized response, returned `UniqueId`/new künye/error information, status history and domain linkage.
5. On a transport timeout or connection loss after send, enter `UNKNOWN_OUTCOME`; reconcile with read operations before any resubmission.
6. Retry only demonstrably retryable failures with capped exponential backoff and jitter. Permanent business errors enter `REQUIRES_REVIEW` or `FAILED_FINAL`.
7. Manual retry requires authorization, reason and audit, and must honor the same reconciliation gate.

### Idempotency model

- A unique organization-scoped business command key prevents two commands for the same local intent.
- The WSDL's `UniqueId` is optional on the request and is not proven to be a universal HKS idempotency key. Its role must be confirmed before it is used as one.
- Request canonical hash, business source identity and mapping versions are persisted so an operator can distinguish identical retry from changed intent.
- The existing REST `CreateSubmissionService` can inspire request-hash and replay rules, but cannot serve as the async integration outbox because it stores a synchronous HTTP response inside the request transaction.

### Tests

- Worker claim/lease concurrency and crash recovery.
- Timeout before send, timeout after send, SOAP fault, business error and malformed response.
- Unknown-outcome reconciliation before retry.
- Duplicate command key and response replay.
- Mapping change after command creation.
- Sanitized raw evidence and status transition audit.
- Controlled non-production mutation only after separate approval; no automated production mutation smoke test.

### Acceptance criteria

- A source business transaction commits independently of HKS availability.
- No SOAP call holds a database transaction or lock.
- Unknown outcomes are never blindly retried.
- Every send attempt and status transition is durable and auditable.
- Enabling `READ_WRITE` is organization/account scoped, explicit and reversible without deleting history.

## 8. Phase 5 — Künye, sales, commission settlement and rüsum

### Scope

- Implement `HksKunye`, `HksLotAssociation` and quantity-event reconciliation without changing `Lot` into a regulatory entity.
- Add `HksKunyeAllocation` as a separate sale allocation dimension alongside `SaleItemLotAllocation`.
- Reserve and consume regulatory quantity with locking/version checks independently from physical FIFO allocation.
- Implement commission-agent settlement/icmal: gross attributed sale proceeds, commission, statutory rüsum, other itemized deductions, net producer payable and payment linkage.
- Implement versioned `HksRusumObligation` evaluation with effective dates, inputs, basis, rate, calculated amount, explanation and rule source. No rate is valid until officially verified.
- Make reporting distinguish owned/purchase inventory, consigned inventory, producer purchase payable, settlement payable and statutory obligation.

### Dependencies

- Official confirmation of notification/referenced-künye quantity behavior and correction/reversal workflow.
- Approved legal rule sources and versioning ownership.
- Stable sale completion/cancellation hooks and Phase 4 notification reconciliation.
- Product/party/workplace mappings complete enough for the pilot.

### Tests

- Many-to-many lot/künye and sale allocation scenarios.
- Concurrent reservation/consumption and oversubscription prevention.
- Sale cancellation/reversal of both physical and regulatory effects.
- Settlement calculation, adjustment, reversal and payment application.
- Effective-dated rule fixtures and full calculation explanation snapshots.
- Reporting reconciliation from sale through settlement and finance.

### Acceptance criteria

- Physical and regulatory quantities reconcile independently and discrepancies are visible.
- A sale cannot over-allocate either physical stock or known available künye quantity.
- Rüsum is not represented solely as generic `MARKET_FEE`.
- Producer payable for consignment is created through settlement, never through receipt purchase posting.
- Cancellation preserves append-only evidence and uses reversal/correction flows.

## 9. Phase 6 — Production hardening

### Scope

- Capacity, timeout, rate-limit and large-response testing.
- Operational dashboards for sync lag, retry wait, unknown outcomes, mapping gaps and reconciliation differences.
- Alerting, runbooks, backup/restore tests, key rotation and payload-retention jobs.
- WSDL/certificate/endpoint change monitoring.
- Tenant pilot, staged enablement and rollback drills.
- Security review, authorization review, PII retention review and disaster-recovery exercise.

### Acceptance criteria

- SLOs, alert ownership and incident procedures are approved.
- Key rotation works without credential downtime or plaintext exposure.
- A WSDL drift blocks release until reviewed.
- Pilot reconciliation has no unexplained inventory, künye or finance difference.
- Rollback disables new calls without deleting local evidence.

## 10. Rollout strategy

1. **Offline contract gate:** build from pinned WSDLs and local stubs; no real account.
2. **Read-only test account:** reference calls only, with defense-in-depth write blocking.
3. **Read-only production account:** one organization, bounded queries, shadow storage, no inventory effects.
4. **Incoming pilot:** import to drafts; operators verify and compare against existing manual process before conversion is allowed.
5. **Local consignment pilot:** local inventory/settlement behavior with HKS writes still disabled.
6. **Controlled write test:** separately approved non-production or officially designated test scenario, one command at a time with before/after read reconciliation.
7. **Production write pilot:** one account/branch, allowlisted operation, low volume, immediate monitoring and kill switch.
8. **Gradual expansion:** increase branches and operation coverage only after reconciliation sign-off.

Rollback at every HKS stage means disabling scheduling/gateway dispatch and preserving commands/evidence for later reconciliation. It must not delete remote observations, attempts, status history or business records.

## 11. Cross-phase test strategy

| Layer | Purpose |
|---|---|
| Contract snapshot | Detect WSDL, namespace, action, wrapper, occurrence and type drift. |
| Domain unit | Prove acquisition mode, state transitions, quantities, mappings and settlement rules without SOAP. |
| PostgreSQL integration | Prove tenant constraints, uniqueness, optimistic locking, worker claims and ledger invariants. |
| SOAP adapter stub | Prove exact XML, nil handling, faults, timeouts, redaction and retry classification. |
| API/security | Prove branch authorization, HKS role permissions and absence of credential exposure. |
| Desktop | Prove read-only/write UI gates, verification workflow and discrepancy handling. |
| Live read-only smoke | Validate endpoint/TLS/credentials and observed values without mutation. |
| Reconciliation | Compare remote observations, local commands, künye quantities, inventory and finance. |

Production-account tests must never use a mutation as a generic health check.

## 12. Major risks and controls

| Risk | Consequence | Control / decision gate |
|---|---|---|
| Task-supplied WSDL bytes were not available in the workspace | Reviewed official endpoint WSDL might differ from intended attachment | Compare hashes before implementation; stop on any difference. |
| Optional/nillable contract fields and string dates | Runtime parse/mapping failures | Preserve absence, capture sanitized samples, use explicit parsers and contract fixtures. |
| WSDL `double` for money/quantity | Precision loss | Convert at adapter boundary to `BigDecimal`; never persist a Java `double`. |
| Unknown HKS idempotency semantics | Duplicate remote mutation | Durable local command key, unknown-outcome state and read reconciliation before retry. |
| No cancellation operation in WSDL | Local cancellation could diverge from HKS | Obtain official correction procedure before enabling cancellation-dependent writes. |
| Current GoodsReceipt always creates producer purchase payable | Incorrect accounting for consignment | Separate ConsignmentReceipt aggregate and settlement-based payable. |
| HKS IDs confused with HKS_TEBLIG catalog source keys | Wrong product identity | Explicit organization-scoped mapping to current OfficialProductVariant. |
| Cross-tenant background work | Data/credential leakage | Explicit organization/account keys in every job, constraint and query. |
| Credential or PII leakage in XML/logs | Security and legal incident | Pre-serialization redaction rules, sanitized evidence, access control and retention. |
| Unverified rüsum rates/roles | Incorrect statutory calculation | Versioned rule model; no rate activation without official source and sign-off. |
| Remote data auto-creates inventory | Incorrect stock and finance | Draft plus physical verification gate; accepted quantity only. |

## 13. Implementation readiness checklist

Before Phase 1 begins:

- [ ] Separate consignment aggregate and operating-mode policy decision approved.
- [ ] Historical lot acquisition-mode migration rule approved.
- [ ] Encryption/key-provider deployment option approved.
- [ ] Task-supplied WSDL hashes compared with the Phase 0 baseline, if those files become available.

Before Phase 2 live access:

- [ ] Read-only defenses tested at all four layers.
- [ ] Credentials and endpoint environment verified out of logs.
- [ ] Sanitized real-response retention approved.
- [ ] Query data-access purpose and operator role approved.

Before Phase 4 writes:

- [ ] Official field semantics and mutation/correction policy confirmed.
- [ ] Unknown-outcome reconciliation exercised.
- [ ] Manual retry authorization and runbook approved.
- [ ] Production mutation requires a separate explicit release decision.

Before Phase 5 legal calculation:

- [ ] Versioned official rüsum sources and interpretation ownership approved.
- [ ] Commission settlement accounting reviewed by domain/accounting stakeholders.
- [ ] Regulatory and physical quantity reconciliation signed off.
