# HKS target architecture

## 1. Architectural position

HKS must be a bounded integration module inside the existing modular monolith. Core receiving, sales, inventory, finance, product, and party code must depend on HAL-owned ports/value objects, never on SOAP-generated classes or HKS numeric IDs.

```mermaid
flowchart LR
    UI[Electron/React desktop] --> API[HAL REST API]
    API --> APP[HKS application services]
    APP --> DOMAIN[HKS domain + policies]
    APP --> DB[(PostgreSQL / Flyway)]
    APP --> PORT[HksGateway port]
    PORT --> SOAP[SOAP adapter]
    SOAP --> EXT[Official HKS HTTPS services]
    APP --> REC[Receiving/Consignment ports]
    APP --> INV[Inventory ledger]
    APP --> SALE[Sales]
    APP --> AUDIT[Audit]
    APP --> FIN[Financial/Settlement]
```

Recommended package boundary:

```text
com.halerp.backend.hks
  api             REST DTO/controllers; never expose credentials/raw XML
  application     orchestration, sync, inbound review, reconciliation, workers
  domain          account mode, mappings, notification/künye lifecycle, policies
  persistence     JPA/repositories and tenant-scoped queries
  integration
    soap           generated/binding DTOs, envelope mapping, redaction, transport
    security       secret cipher/key-provider ports and implementations
```

The SOAP adapter is an anti-corruption layer. No `BildirimKayitIstek`, `xsd:double`, or provider response DTO should escape into core services.

## 2. Current repository fit

| Existing area | Reusable evidence | Required separation/extension |
|---|---|---|
| Organization → Company → Branch | UUID hierarchy; organization/branch access checks; selected branch in desktop | HKS account legal scope is not proven. Add explicit account/workplace mapping rather than fields on `Branch`. |
| Security/tenancy | `CurrentUser`, `AccessControlService`, repository filters, branch assignments, subscription enforcement | Every HKS API/query/repository needs organization predicate and branch/account authorization. Background jobs have no user principal and need an explicit tenant execution context. |
| Producer/Customer | Organization-owned master data, TCKN/VKN strings | Add approved HKS party matching; never auto-merge by remote name. `ProducerType` stays person/company. |
| Product | Tenant `Product`; global `OfficialProduct`/`OfficialProductVariant`; official variant link | Reuse catalogue. Add actual HKS mapping table; `HKS_TEBLIG:*` keys are not HKS IDs. |
| Goods receipt | Draft/complete/reverse, validation, purchase totals, audit | Purchase-specific. Do not run commission receipts or remote intake directly through current completion. |
| Lot/inventory | Ledger-based, BigDecimal, FIFO sale allocations, reversal movements | Add consignment origin and HKS association; never make `Lot` the künye aggregate. |
| Sale | `SaleItemLotAllocation`, inventory/financial reversal | Add separate `HksKunyeAllocation` in Phase 5. |
| Financial | Party accounts, append-only movements and paired reversals | Existing producer purchase is trader-only. Add settlement postings later; no SOAP inside these transactions. |
| Commercial rules | Effective organization-specific charge definitions with immutable calculation snapshots | Reusable for commercial commission/service charges only. Statutory HKS rüsum remains separate. |
| Audit | Tenant/branch/actor-scoped immutable event and safe metadata allowlist | Add HKS entity/action types and safe fields; do not store payload/PII/secrets in generic metadata. |
| Idempotency | `CreateSubmissionService` arbitrates desktop create requests by organization + actor + operation + request key | Reuse concepts/hash discipline, not its table/service as an HKS outbox. It stores a synchronous REST response and has no async claim/retry lifecycle. |
| Reports | Direct SQL, branch scope, purchase/payable and physical-lot cost assumptions | Add HKS/consignment reports separately; prevent current purchase/profit reports from misclassifying consignment. |
| Desktop | Electron renderer calls REST; token stays in memory; branch-scoped navigation; backend URL safety | HKS pages use backend REST only. No credentials, SOAP XML, or direct HKS URL in renderer. |
| Flyway | versioned additive PostgreSQL migrations; `ddl-auto=validate`; clean disabled | Every Phase 1+ schema change uses a new migration and PostgreSQL constraints/indexes. No Phase 0 migration. |

No general encryption-at-rest mechanism or async integration outbox exists. BCrypt password hashes and JWT secrets do not provide reversible, tenant credential encryption.

## 3. Ports and adapter contracts

Split read and write capabilities in HAL-owned interfaces:

```text
HksReferenceGateway
  fetchNotificationTypes, titles, document types
  fetchLocations, countries, workplaces
  fetchProducts, cins, units, methods, qualifications

HksQueryGateway
  queryRegisteredPersons
  queryReferenceKunyes
  queryNotificationsMadeByAccount
  queryNotificationsMadeToAccount
  queryBulkKunyes
  queryLabels

HksCommandGateway          // not enabled before Phase 4
  submitNotification
```

Each method accepts an internal credential handle/account ID and an internal query/command. Only the adapter resolves secrets and constructs the common SOAP body wrapper.

The adapter must return a structured result containing:

- parsed result/status data;
- envelope `HataKodlari` and nested errors without logging secrets;
- `IslemKodu`;
- sanitized payload evidence/hash;
- timing/transport metadata;
- a data-quality list for omitted primitives, unknown lookup IDs, non-finite doubles, or timezone-less dates.

## 4. Code-level READ_ONLY mode

`HksAccount.mode` should be `READ_ONLY` or `READ_WRITE`, with new accounts defaulting to `READ_ONLY`. Phase 2 builds defence in depth:

1. public application services depend only on `HksReferenceGateway`/`HksQueryGateway`;
2. command endpoints and worker beans are absent/disabled;
3. the SOAP adapter maintains an operation metadata allowlist and rejects mutating SOAPAction values before serialization;
4. a transport interceptor rejects `BildirimServisBildirimKaydet` whenever account/runtime mode is read-only;
5. tests record outbound SOAPAction and fail if a write action is emitted;
6. account health check invokes a selected reference read, not a mutation.

The first real-account test sequence should be: notification types, sıfat, document types, countries/provinces, products/units, then account-scoped workplaces, then narrowly filtered read operations using approved real identifiers. No generic “test notification” should be sent.

## 5. Target persistence model

Names are recommendations, not Phase 0 migrations. UUID primary keys and explicit `organization_id` are required on every tenant-owned table, even when organization could be reached through another FK; composite scope constraints prevent accidental cross-tenant joins.

### 5.1 `hks_accounts` — Phase 1

Purpose: backend-only connection/security policy for one HKS credential set and environment.

Ownership: organization-specific; optional company relationship only after credential legal scope is confirmed. Branches map through workplaces, not by embedding secrets.

Important fields:

- `id`, `organization_id`, optional `company_id`;
- `environment` (`TEST`/`PRODUCTION` only if official environments exist; otherwise endpoint profile is configured, not invented);
- non-secret label and normalized username fingerprint/display suffix;
- encrypted secret envelope(s) for `UserName`, `Password`, `ServicePassword`, cipher/key version;
- `mode` (`READ_ONLY` default), `status` (`UNVERIFIED`, `HEALTHY`, `DEGRADED`, `INVALID`, `DISABLED` candidates);
- endpoint profile, last successful check, last error code/category/time, rotation timestamp, optimistic version;
- created/updated metadata, no plaintext getters in REST DTOs.

Constraints/indexes: unique organization/environment/account label or approved legal identity; composite unique `(id, organization_id)`; indexes on organization/status and due health checks. Do not enforce one account per organization until official account scope is known.

Lifecycle: create encrypted/unverified → read-only verify → healthy/degraded/invalid → rotate/disable. No physical deletion while referenced.

### 5.2 `hks_workplace_mappings` — Phase 1/2

Purpose: map HAL branches to HKS `HalIciIsyeri`, `Depo`, or `Sube` records.

Ownership: organization + HKS account; branch-specific mapping.

Fields: account, branch, external type, provider-scoped external ID as string, external display/name/address/location/type snapshots, mapping status, verified time/by, last seen time, active flag/version.

Constraints/indexes: `(organization_id, account_id, external_type, external_id)` unique; `(organization_id, account_id, branch_id, usage_role)` unique when only one mapping per role is allowed; composite scoped FKs; indexes by branch and external key.

Do not assume one external workplace per local branch or vice versa until verified. Mapping is explicit and auditable.

### 5.3 `hks_reference_entries` — Phase 2

Purpose: synchronized dynamic reference cache for notification types, sıfat, document types, locations, countries, business types, product units, production methods, goods qualifications, products, cins, and allowed quantity-unit relations.

Ownership: initially organization/account-scoped because calls require credentials and equal visibility across accounts is unproven. A future reviewed global cache may deduplicate proven-global datasets without changing mappings.

Fields: dataset code, external ID, optional parent external ID, optional external code (`UrunKodu`), display name, normalized search text, typed metadata JSON limited to non-secret reference attributes (`Ithalmi`, `UretimSekliId`, `Halicimi`, etc.), first/last seen, last sync run, active/stale state.

Constraints/indexes: unique `(organization_id, account_id, dataset, external_id, coalesce(parent_external_id,''))`; for product/unit relation the composite source key includes both `UrunId` and `MiktarBirimId`; indexes for dataset/parent, normalized search, stale rows.

Lifecycle: upsert from successful complete snapshot; omitted prior rows become `STALE`/`NOT_SEEN`, never hard-deleted or immediately deactivated. Existing notification snapshots retain external IDs/display text.

### 5.4 `hks_reference_sync_runs` — Phase 2

Purpose: operational record for each dataset synchronization/window.

Ownership: organization/account.

Fields: dataset, status, started/completed time, counts, cursor/window/request hash, HKS `IslemKodu`, error category/code, sanitized payload links.

Unique/indexes: optional dedupe key for scheduled window; indexes on account/dataset/time/status. Retain for support according to policy.

### 5.5 `hks_product_mappings` — Phase 2

Purpose: map actual HKS product/cins/unit identities to the existing official catalogue.

Ownership: organization/account initially; mapping target `OfficialProduct`/`OfficialProductVariant` is global. Optional tenant `Product` is derived through its existing official variant link, not duplicated.

Fields: HKS `UrunId`, cins `Id`, `UrunKodu`, quantity-unit identity, official product/variant IDs, mapping state (`SUGGESTED`, `APPROVED`, `REJECTED`, `STALE`), confidence/reason, approved by/time, version.

Constraints/indexes: unique HKS source tuple per account; prevent two approved HKS cins mappings to contradictory official variants unless explicitly supported; indexes by official variant and mapping state.

Name matching may propose; only approved mappings unlock inbound conversion/writes. Existing `HKS_TEBLIG` row IDs remain unchanged.

### 5.6 `hks_remote_notifications` — Phase 2/3

Purpose: normalized, tenant-scoped snapshots returned by list/reference/toplu/etiket queries.

Ownership: organization/account; optional destination branch after workplace resolution.

Fields: source operation, remote künye number, `UniqueId`, notification type/date, remote parties, product/cins/unit, declared/remaining quantities, price/rüsum evidence, vehicle/document, destination/workplace, production context, observed time, source payload hash, mapping/review status.

Constraints/indexes: do not use plate/document/date as uniqueness. Preferred unique key `(organization_id, account_id, source_operation, external_kunye_no, remote_notification_discriminator)` once the discriminator is verified. Until then, keep a content fingerprint plus `(account, künye, observed window)` and never merge contradictory rows silently. Index künye, UniqueId, date, document, plate, review status, branch.

Lifecycle: discovered → mapped/review → associated with inbound draft/notification evidence. Remote refresh creates observations/history rather than overwriting critical facts invisibly.

### 5.7 `hks_inbound_batches` and `hks_inbound_lines` — Phase 3

Purpose: HKS'den Gelenler / Toplu Mal Kabul staging and physical verification.

Ownership: organization/account and selected branch.

Batch fields: query/group context (vehicle/document/date), status, selected branch, source account, created/verified/completed actor/time, target transaction type.

Line fields: remote notification/künye reference, mapped producer/product, HKS declared quantity/unit, physical measured quantity, accepted quantity, rejected/missing quantity, discrepancy reason/status, mapping state, target receipt/item link after conversion.

Constraints/indexes: a remote notification/kunye line cannot be actively imported twice for the same account; completion has a unique target source key; indexes on status/branch/date, remote identity, target transaction.

Lifecycle: `DRAFT` → `AWAITING_MAPPING`/`AWAITING_VERIFICATION` → `VERIFIED` → `CONVERTED`; alternatives `REJECTED`, `PARTIALLY_ACCEPTED`, `CANCELLED`. Conversion is idempotent and commits local receipt/lot associations atomically; no HKS network call is inside that transaction.

### 5.8 `hks_kunyes`, `hks_kunye_observations`, `hks_lot_associations` — Phase 3

Purpose: regulatory identity, remote quantity evidence, and many-to-many physical provenance association.

Ownership: organization/account; lot relationship additionally implies branch/company and must be scope-checked.

Core uniqueness: `(organization_id, account_id, external_kunye_no)`. Observations are append-only and indexed by künye/observed time. Lot associations use positive BigDecimal quantities and unique source keys; no physical deletes.

See `HKS_KUNYE_MODEL.md` for fields, lifecycle, quantity separation, and concurrency.

### 5.9 `hks_notification_commands` — Phase 4

Purpose: local business command and embedded transactional outbox for future `BildirimKaydet`.

Ownership: organization/account/branch where applicable.

Fields:

- source business entity type/id/action/version;
- stable locally generated opaque `UniqueId` string;
- notification type and normalized request snapshot references;
- state, `next_attempt_at`, attempt count, last error category;
- payload fingerprint/schema version;
- confirmed response fields/new künye link;
- created/approved/confirmed timestamps, actor, optimistic version.

Constraints/indexes: unique `(organization_id, account_id, source_type, source_id, command_kind, source_version)`; unique `(organization_id, account_id, unique_id)`; indexes for worker `(state, next_attempt_at, id)`, source lookup, manual review.

The row itself is the outbox: business transaction and `READY` command commit together. A worker claims it in a short transaction, ends that transaction, calls SOAP, then persists the result in a new transaction.

### 5.10 `hks_submission_attempts` — Phase 4

Purpose: immutable network attempt evidence.

Ownership: same scope as command.

Fields: command, attempt number, started/completed time, endpoint profile, SOAPAction, request/response sanitized payload references/hashes, HTTP/transport result, HKS envelope/result codes, `IslemKodu`, outcome classification, duration, worker instance.

Constraints/indexes: unique command/attempt number; indexes by outcome/time/error code/IslemKodu. Never store plaintext credentials, Authorization data, or unredacted body.

### 5.11 `hks_status_history` — Phase 4

Purpose: append-only transition history for commands/künyes/inbound batches.

Fields: organization, entity type/id, from/to state, reason/category, attempt, actor/worker, timestamp, safe metadata. Unique transition identity or command/version protects double writes; index entity/time and organization/time.

### 5.12 `hks_kunye_allocations` — Phase 5

Purpose: regulatory quantity allocation from `SaleItem` to `HksKunye`, separate from physical lot allocation.

Ownership: organization/account; sale branch and künye scope validated.

Fields/constraints/indexes/lifecycle are defined in `HKS_KUNYE_MODEL.md`. Index by sale item, künye/state, and pending notification. Prevent duplicate active allocation for the same sale item/künye/source version.

### 5.13 `hks_raw_payloads` — Phase 2 (minimal), expanded Phase 4

Purpose: sanitized integration evidence for support/reconciliation.

Ownership: organization/account; access restricted to backend support/admin services.

Fields: related entity/attempt, direction, service/operation, content type/encoding, sanitized content or protected object-storage locator, SHA-256, size, created/expires time, redaction/schema version, PII classification.

Constraints/indexes: content hash is diagnostic, not globally deduplicated across tenants; index related entity/time and expiry. Retention jobs mark/purge only under approved policy and audit.

### 5.14 `hks_rusum_obligations` — Phase 5

Purpose: statutory, explainable rüsum calculation/evidence independent of commercial `MARKET_FEE`.

Ownership: organization/branch/account and source transaction/notification.

Fields: transaction date, seller/buyer roles, inside/outside-hal context, product/certification/notification context, basis amount/quantity, rate and rate unit, calculated/remote amount, currency, rule key/version/effective dates, explanation facts JSON, status, notification/settlement links, reversal/superseding link.

Constraints/indexes: unique source/version obligation; immutable completed snapshot; indexes by organization/status/date/source/rule. Legal rates are not seeded until officially verified.

## 6. Dynamic lookup synchronization

Do not hardcode HKS IDs in Java enums. Recommended scheduling after successful account verification:

- daily: small global-looking lists (notification types, sıfat, document types, business types, countries, product units, methods, qualifications);
- daily or on-demand: products, product cins, product/quantity-unit relation;
- weekly/on-demand: provinces/districts/towns unless operational changes require more;
- on credential/workplace change and daily: account-specific workplaces, depots, branches;
- immediately before a write: validate referenced mappings are active/not stale within a configured age.

Refresh is replace-by-observation, not delete-and-reinsert. If refresh fails, serve the last successful cache with a visible stale timestamp for read-only selection; block a write when a required mapping is missing, contradictory, or older than the approved maximum. Failed sync must not clear usable cache.

Store provider ID and display name separately. Display changes update the current reference entry and leave transaction snapshots untouched. Lookup sync and mapping approval are audited.

## 7. Incoming HKS / Toplu Mal Kabul

```mermaid
sequenceDiagram
    actor U as Operator
    participant UI as Desktop HKS'den Gelenler
    participant A as HKS application
    participant H as HKS query adapter
    participant D as PostgreSQL
    participant R as Receiving/Consignment

    U->>UI: Search incoming notifications / vehicle-document
    UI->>A: Narrow read query
    A->>H: READ_ONLY SOAP query
    H-->>A: Notifications/künyes + errors/evidence
    A->>D: Upsert remote snapshots/observations
    A-->>UI: Mapped rows + warnings
    U->>UI: Select rows and enter physical measurements
    UI->>A: Save/verify inbound draft
    A->>D: Store accepted/rejected/discrepancy facts
    U->>UI: Convert as purchase or consignment
    A->>R: Create local aggregate in one transaction
    R->>D: Receipt/items/lots/inventory + HKS associations
    A-->>UI: Completed local receipt; HKS remains separately reconciled
```

Source roles:

- `BildirimciyeYapilanBildirimListesi`: primary incoming discovery/history;
- `TopluKunye`: expand/group by vehicle, document, and notification date;
- `BildirimEtiket`: enrich/verify label, producer, production, price/quantity context;
- `ReferansKunyeler`: select/reconcile eligible source künye relationships.

The workflow must never turn remote quantity directly into completed stock. Required operator decisions: local branch, producer match, product/cins mapping, physical quantity, accepted/rejected quantity, unit compatibility, purchase vs consignment, and discrepancy reason.

Discrepancies:

- HKS 500 KG / physical 492 KG: accept at most 492 KG to lots, preserve HKS 500 KG, record -8 KG discrepancy and review/required notification status;
- missing goods: reject or leave pending; no lot/movement;
- wrong product mapping: block conversion, allow mapping workflow, retain remote evidence;
- partial acceptance: create stock only for accepted quantity and retain rejected/missing remainder with reason;
- extra physical goods: do not silently attach excess to a künye; separate unassociated review or approved local receipt path.

Identity and deduplication hierarchy:

1. a künye entity is identified locally by tenant + account + external künye number;
2. a notification is a different identity: within tenant/account/source operation, remote `UniqueId` is the strongest correlation candidate when present, but the WSDL does not prove its uniqueness or idempotency scope;
3. source operation/content fingerprint retains repeated or contradictory observations safely instead of silently merging them;
4. vehicle, document, and notification date are grouping/search attributes only.

The import therefore errs toward retaining two observations for manual reconciliation rather than collapsing two notifications that happen to share a künye or shipment context.

## 8. Write/outbox architecture

```mermaid
sequenceDiagram
    participant B as Business transaction
    participant D as PostgreSQL
    participant W as HKS worker
    participant H as HKS SOAP
    participant Q as HKS read reconciliation

    B->>D: Commit business state + READY notification command
    W->>D: Short claim transaction: READY/RETRY_WAIT -> SENDING
    W->>H: SOAP request (no DB transaction open)
    alt confirmed response
        H-->>W: item response + UniqueId + YeniKunyeNo
        W->>D: New short transaction: attempt + CONFIRMED + künye
    else definitive business error
        H-->>W: HKS error
        W->>D: FAILED_FINAL or REQUIRES_REVIEW
    else timeout/connection lost after possible send
        W->>D: UNKNOWN_OUTCOME
        W->>Q: Query made notifications by UniqueId/window
        Q-->>W: match / no conclusive match
        W->>D: CONFIRMED or REQUIRES_REVIEW
    end
```

There is no message broker requirement. PostgreSQL row claiming with deterministic ordering and `FOR UPDATE SKIP LOCKED` is adequate for the modular monolith. Network calls occur after the claim transaction commits.

The existing `CreateSubmissionService` may inspire request hashing and database uniqueness but cannot be called as the outbox. Its scope includes actor ID, assumes synchronous callback/result in one transaction, and has no retry/unknown-outcome model.

### Proposed command lifecycle

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> READY: approved and local source committed
    DRAFT --> CANCELLED_BEFORE_SEND: withdrawn locally
    READY --> SENDING: worker claim
    SENDING --> CONFIRMED: conclusive success
    SENDING --> RETRY_WAIT: proven safe transient failure
    RETRY_WAIT --> SENDING: backoff elapsed
    SENDING --> FAILED_FINAL: definitive non-retryable HKS error
    SENDING --> UNKNOWN_OUTCOME: timeout/ambiguous transport
    UNKNOWN_OUTCOME --> CONFIRMED: read reconciliation finds match
    UNKNOWN_OUTCOME --> REQUIRES_REVIEW: inconclusive
    FAILED_FINAL --> READY: explicit corrected/manual retry creates approved next attempt
    REQUIRES_REVIEW --> READY: operator resolves and retry is safe
```

Do not use a generic `FAILED` state that permits blind resend. No current WSDL cancellation/reversal operation exists; remote correction should be a separately linked command only after an official process is confirmed.

Idempotency controls:

- stable local source-version unique key;
- one opaque `UniqueId` per logical command retained across safe retries;
- request fingerprint/schema version;
- unique attempt numbers;
- response item matching by `UniqueId` and only then returned context;
- timeout reconciliation before retry;
- manual retry requires audited reason and cannot mutate the historical attempt.

## 9. Credential and secret security

Requirements:

- credentials exist only in backend memory at call time;
- never return them to desktop after persistence; write APIs accept new values but read APIs return only presence/status/rotation metadata;
- encrypted at rest with authenticated encryption and per-record nonce;
- a versioned `SecretCipher` + `KeyProvider` abstraction supports rotation;
- root/key-encryption key comes from an approved external secret manager/KMS/deployment keystore, not source code, database, a static application property, or the desktop;
- separate TEST/PRODUCTION credential records only when those environments are officially supplied;
- tenant/account authorization is checked before decrypting;
- decrypted values have the smallest possible lifetime and are never interpolated into exceptions/logs;
- health errors are categorized/redacted;
- rotation writes a new envelope/key version, verifies read-only, then retires the old envelope under audit.

SOAP redaction must occur before logging or payload persistence. Redact by XML namespace/local field name (`UserName`, `Password`, `ServicePassword`) rather than fragile text replacement. Also redact authorization headers, cookies, tokens if a future transport introduces them.

The WSDL does not prove whether concurrent use by multiple products is legal. Account sharing/locking policy is an HKS policy question and requires written confirmation.

## 10. Raw payload and audit strategy

Retain structured domain data for operations/search/reporting and sanitized raw evidence for support/regulatory investigation.

Structured data:

- external IDs, normalized quantities/money, parsed dates;
- mapping decisions and business links;
- errors/outcome/state transitions;
- remote observations and calculated rüsum explanation facts.

Raw evidence:

- exact sanitized SOAP request/response body or an encrypted/protected object reference;
- SOAPAction, endpoint profile, timestamps, hashes, byte size;
- redaction/parser/schema version.

Never store unredacted credentials. Minimize PII in ordinary logs; raw payload access should be privileged and audited. Define separate retention for reference sync, PII-heavy queries, submission evidence, and legal records. Retention duration is **REQUIRES LEGAL/OFFICIAL CONFIRMATION**; Phase 2 should use a conservative configurable policy and avoid indefinite debug storage.

## 11. Multi-tenancy

| Concept | Scope |
|---|---|
| Official HKS endpoint profile/operation metadata | global configuration/code |
| Existing `OfficialProduct`/`OfficialProductVariant` | global HAL reference |
| HKS references | account/organization cache initially; may later share proven-global data |
| HKS account/credentials | organization; optional company link after confirmation |
| Workplace mapping | organization/account/branch |
| Product mapping approvals | organization/account to global official catalogue |
| Remote notifications, inbound batches, künyes, observations | organization/account; branch when resolved |
| Commands, attempts, status, raw payload | organization/account/branch as applicable |
| Sale künye allocations, rüsum obligations | organization/account plus source branch/transaction |

Every externally addressable HKS row requires an organization-scoped repository method. Composite FKs should assert child and parent share `organization_id`; account IDs alone are not accepted as tenant proof. Worker queries claim rows across tenants but enter an explicit tenant/account context per row and must never batch data from different organizations into one SOAP request.

Cross-organization uniqueness is not a substitute for isolation. Even if künye is globally unique, UI/API error messages must not reveal that another tenant owns the same value.

## 12. Rüsum boundary

The current WSDL exposes `RusumMiktari: double` in save/query responses but no legal rule/rate table. Existing `MARKET_FEE` is a tenant-configured commercial charge and is insufficient as statutory evidence.

A future versioned rule engine must consider and snapshot:

- transaction/effective date;
- seller and buyer HKS roles/sıfat;
- inside/outside-hal and workplace context;
- product, production/certification context;
- notification type/reference künye context;
- basis amount/quantity, rate, rounding;
- calculated amount and HKS-returned amount;
- rule source/version and an explanation trace.

Do not seed percentages in Phase 0/1. If HKS returns an amount, store it as external evidence and reconcile against a verified local obligation; do not reverse-engineer a legal rate from one response.

## 13. Module impact

| Module | Phase 1 | Phase 2 | Later | Must not do |
|---|---|---|---|---|
| Organization/Branch | operating mode/default; account/workplace ownership model | settings/health visibility | multi-account administration | store plaintext credentials on branch |
| Producer/Customer | mapping boundary only | read-only registered-person match | notification/settlement validation | overload `ProducerType`; auto-merge by name |
| Product | preserve official catalogue; mapping entity | sync/approve HKS IDs/cins/units | notification validation | replace catalogue or hardcode IDs |
| Goods Receipt | remain purchase-only; shared inbound validation extraction | no HKS runtime side effects | convert verified incoming draft | call HKS inside completion transaction |
| Consignment | introduce aggregate foundation | no HKS mutation | incoming conversion/settlement | create purchase payable at receipt |
| Inventory/Lot | consignment origin + association boundary | no remote-driven stock | verified lot association/reconciliation | use künye as lot or mutate stock from remote quantity |
| Sale | no immediate behaviour change | read-only display at most | separate künye allocation and commands | replace physical lot allocation |
| Financial/Treasury | define settlement boundary | unchanged | settlement/rüsum postings and reversals | post remote reads directly to ledger |
| Commercial rules | unchanged | unchanged | commercial commission can feed settlement | treat `MARKET_FEE` as complete legal rüsum |
| Reports/Dashboard | exclude/separate consignment correctly | HKS health/read status | reconciliation/rüsum/settlement KPIs | combine purchase and custody metrics silently |
| Audit | add safe HKS entity/action vocabulary | mapping/sync/account actions | retry/reconciliation/settlement actions | store XML, credentials, full PII in metadata |
| Notifications | keep operational notification module separate | optional safe alerts | worker failures/review tasks | reuse business notifications as integration state |
| Subscription | no change unless HKS entitlement is a product requirement | optional feature gate only | commercial packaging | couple tenant isolation to subscription alone |
| Desktop | consignment/settings foundations | read-only settings/lookups/query screens | incoming/write/reconciliation UI | direct SOAP or credential readback |

## 14. E-transformation boundary

HKS does not depend on QNB, NES, or a future e-document provider. Later HAL documents (`SATIS`/`KOMISYON`, HAL scenario, HKS künye numbers) should consume a provider-neutral immutable document context assembled from sales, settlements, and confirmed künye allocations.

```text
HAL business event
  -> confirmed HKS identities/allocations (provider-neutral domain)
  -> e-document command/port (separate module)
  -> QNB/NES/other adapter
```

HKS notifications and e-document submissions require separate outboxes, credentials, status machines, retries, and raw evidence. They may correlate by sale/document number and künye, but neither adapter calls the other.

## 15. Non-goals for Phase 0

- no SOAP client generation;
- no dependency addition;
- no database migration/entity/source change;
- no legal rate implementation;
- no HKS account test or mutation;
- no e-invoice/e-archive/e-dispatch/e-producer-receipt design beyond the boundary above.
