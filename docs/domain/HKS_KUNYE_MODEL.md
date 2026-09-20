# HKS künye target model

## 1. Mandatory boundary

HAL ERP `Lot` and HKS `Künye` solve different problems and must remain separate aggregates.

| Concept | HAL ERP `Lot` | HKS `Künye` |
|---|---|---|
| Purpose | Physical inventory/provenance and stock ledger allocation | Regulatory notification identity and remote quantity lifecycle |
| Identity | HAL UUID plus immutable HAL lot number | HKS `KunyeNo`/`MalinKunyeNo`/`YeniKunyeNo` external identifier |
| Quantity truth | Sum of append-only `InventoryMovement` rows | Remote HKS observation plus local regulatory reservations/allocations; not the inventory ledger |
| Origin | Goods receipt, opening inventory, adjustment, transfer, future consignment | HKS notification/reference-künye chain |
| Consumption | `SaleItemLotAllocation` + SALE movements | Future `HksKunyeAllocation` + notification/reconciliation lifecycle |
| Cancellation | HAL reversal movements and lot activation rules | No cancellation/reversal operation is present in the current 24-operation WSDL; process is **UNKNOWN** |

Adding only `lot.kunyeNo` would incorrectly force one-to-one identity, collapse two quantity systems, and fail transfers, split/merged lots, partial acceptance, and multi-künye sales.

## 2. Required cardinalities

The model must support:

- one `Lot` associated with zero, one, or multiple HKS künyes;
- one `HksKunye` associated with zero, one, or multiple physical lots/allocations;
- one `SaleItem` allocated to multiple lots through existing `SaleItemLotAllocation`;
- one `SaleItem` allocated to multiple HKS künyes through a separate `HksKunyeAllocation`;
- one HKS künye used in multiple sales over time until its regulatory quantity is exhausted/closed;
- a reference-künye chain independent of physical lot lineage (`Lot.sourceLot`).

```mermaid
erDiagram
    SALE_ITEM ||--o{ SALE_ITEM_LOT_ALLOCATION : physical
    LOT ||--o{ SALE_ITEM_LOT_ALLOCATION : consumed_from
    LOT ||--o{ HKS_LOT_ASSOCIATION : associated_with
    HKS_KUNYE ||--o{ HKS_LOT_ASSOCIATION : covers
    SALE_ITEM ||--o{ HKS_KUNYE_ALLOCATION : regulatory
    HKS_KUNYE ||--o{ HKS_KUNYE_ALLOCATION : consumes
    HKS_NOTIFICATION ||--o{ HKS_KUNYE : establishes_or_reports
    HKS_KUNYE o|--o{ HKS_KUNYE : reference_parent
    HKS_KUNYE ||--o{ HKS_KUNYE_OBSERVATION : observed_as
```

`HksKunyeAllocation` must not replace or embed `SaleItemLotAllocation`. A later `HksKunyeAllocationSource` bridge may connect one regulatory allocation to one or more physical allocations when exact pairing is legally required; it should not be added in Phase 1 without that requirement.

## 3. Contract evidence

Current WSDL fields that establish this model include:

- external identity: `KunyeNo`, `MalinKunyeNo`, `YeniKunyeNo`, `ReferansBildirimKunyeNo` (`xsd:long`);
- caller correlation: `UniqueId` (`xsd:string`);
- initial/reported quantities: `MalinMiktari`, `MalinMiktar` (`xsd:double`);
- remaining quantity: `KalanMiktar` (`xsd:double`);
- unit: `MiktarBirimId` plus display name;
- notification identity/context: `BildirimTuru`, `BildirimTarihi`, `KayitTarihi`, `AnalizStatus`;
- product: `MalinKodNo`, `MalinCinsiId`/`MalinCinsKodNo`, names/type fields;
- parties: notifier, owner, producer TCKN/VKN and display names;
- transport/document: `AracPlakaNo`, `BelgeNo`, `BelgeTipi`;
- production/destination context: location IDs, production method, workplace/destination IDs;
- price/rüsum evidence: `MalinSatisFiyati`, `MalinAlisFiyat`, `RusumMiktari`.

The WSDL does not define a standalone künye status enum, künye cancellation endpoint, quantity event history, or uniqueness scope. Those are local design/state and must not be presented as remote HKS facts.

## 4. Proposed `HksKunye` responsibility

`HksKunye` is the stable local identity for one remote regulatory künye within one tenant/HKS account.

Recommended fields:

- HAL UUID primary key;
- `organizationId` and `hksAccountId` (mandatory tenant/account boundary);
- `externalKunyeNo` as opaque string;
- nullable `sourceNotificationId`;
- nullable self-reference `referenceKunyeId` and raw unresolved reference number;
- nullable `remoteUniqueId` copied only when the response establishes an association;
- product/cins mapping references, with raw external IDs retained;
- quantity-unit external reference;
- initial remote quantity as `BigDecimal` only when actually observed;
- regulatory lifecycle status local to HAL (`DISCOVERED`, `VERIFIED`, `ACTIVE`, `EXHAUSTED`, `REQUIRES_REVIEW`, `SUPERSEDED` are candidate names, to be finalized with Phase 3 evidence);
- first/last observed timestamps, source operation, row version;
- no credentials and no full SOAP body.

Recommended uniqueness: `(organization_id, hks_account_id, external_kunye_no)`. If official confirmation shows künye is globally unique, keep the tenant/account columns anyway for isolation and use an additional non-unique diagnostic index rather than a cross-tenant unique constraint.

`HksKunye` should not contain every response display field. It owns identity and current local lifecycle pointers; observations and notifications own evidence/context.

## 5. Responsibilities of related concepts

### `HksNotification`

Owns one inbound remote notification snapshot or one locally requested outbound notification:

- direction and source operation;
- `BildirimTuru`, notification/record time;
- notifier/second party/owner/producer references and redacted/raw identifiers;
- product/cins/unit references;
- declared quantity and price;
- document/vehicle/destination/production context;
- local business source (`GoodsReceipt`, `ConsignmentReceipt`, `Sale`, settlement, or manual action);
- local submission lifecycle and response correlation.

For implementation, inbound remote records and outbound commands may use separate tables/read models if one table would create mostly-null write-only fields. They remain one conceptual boundary.

### `HksProductMapping`

Owns the mapping between actual HKS `UrunId`/cins ID/`UrunKodu` and existing `OfficialProduct`/`OfficialProductVariant`. Tenant `Product` is reached through its existing official-variant link. It does not store transaction quantities.

### Person/producer relation

`Producer` and `Customer` remain tenant master data. A separate mapping/match record can associate an HKS TCKN/VKN with a master record, retaining match method and approval. Do not copy all producer/customer fields into `HksKunye`, and do not automatically merge records based only on remote display name.

### `HksWorkplaceMapping`

Owns external `HalIciIsyeri`, `Depo`, or `Sube` IDs linked to a HAL branch/account. Künye/notification keeps the external workplace identity used at the time, not a mutable branch display snapshot only.

### `HksKunyeObservation`

Append-only evidence from each successful read:

- source operation and observed time;
- remote initial/reported quantity and `KalanMiktar` when present;
- unit/product/status-related values;
- response `IslemKodu` and sanitized raw payload reference/hash;
- parsed-value quality flags (missing, default-looking, invalid, precision warning).

This preserves remote drift/history instead of overwriting one mutable remaining quantity.

### `HksStatusHistory`

Append-only local lifecycle transition history: old/new state, reason, actor/worker, attempt, and timestamp. It is not a substitute for the existing general `AuditEvent`; critical user actions should also be written to the audit module with safe metadata.

### `HksRawPayload`

Stores sanitized integration evidence linked to notification/attempt/observation. Credentials are redacted before persistence. Details are in `HKS_TARGET_ARCHITECTURE.md`.

## 6. Quantity accounting

Four different quantities must be explicit:

1. **Remote declared/initial quantity** — what HKS returned for the notification/künye.
2. **Remote remaining quantity observation** — the value HKS reported as `KalanMiktar` at a point in time; authority, consistency and delay semantics require official confirmation.
3. **Local physical quantity** — accepted stock and its inventory movements/lots.
4. **Local regulatory allocation/reservation** — quantities HAL plans/submits against künyes.

The last three must never be collapsed into one mutable `remainingQuantity` column.

Example:

```text
HKS declared:              500.000 KG
Physical measured:         492.000 KG
Physical accepted to Lot:  492.000 KG
Inbound discrepancy:        -8.000 KG (reason required)
HKS remote remaining:      observed separately
```

HAL creates at most 492 KG of usable inventory after verification. The `HksKunye` continues to preserve the 500 KG regulatory declaration and the latest remote remaining observation. Whether the 8 KG discrepancy requires an HKS notification is not defined by the WSDL and is **REQUIRES OFFICIAL CONFIRMATION**.

### `HksLotAssociation`

Recommended fields: organization/account, künye, lot, associated quantity/unit, source inbound line, status, created/released timestamps, version. Unique `(hks_kunye_id, lot_id, source_inbound_line_id)` or another explicit source key prevents accidental duplicate association. It describes provenance coverage; it does not post stock.

### `HksKunyeAllocation`

Recommended fields: organization/account, `saleItemId`, `hksKunyeId`, quantity/unit, lifecycle (`RESERVED`, `SUBMISSION_PENDING`, `CONFIRMED`, `RELEASED`, `REVERSED`, `REQUIRES_REVIEW` candidates), notification link, version, timestamps.

Invariant checks:

- sale item, künye, and all mapped records belong to the same organization/account context;
- product/cins mapping and unit are compatible;
- allocation is positive and precision-safe;
- sum of active allocations for a sale item equals the regulatory quantity required for that item before send;
- local available regulatory quantity is checked under lock but is never asserted to equal remote remaining without reconciliation;
- release/reversal is append-only/stateful, not physical deletion.

## 7. Reference künye

`BildirimKayitIstek.ReferansBildirimKunyeNo` and `ReferansKunyeDTO.KunyeNo` prove that a notification may refer to a prior künye. They do not define allowable graph shapes.

Model both:

- resolved nullable self-FK `reference_kunye_id` when the referenced row exists in the same tenant/account;
- immutable raw `reference_external_kunye_no` for unresolved/history cases.

Reject a direct self-reference locally. Cycle/depth rules beyond that are **UNKNOWN**; detect and flag cycles during synchronization rather than deleting data. Reference-künye lineage is regulatory and distinct from `Lot.sourceLot`, which represents physical transfer lineage.

## 8. Lifecycle and reconciliation

Suggested local discovery lifecycle:

```mermaid
stateDiagram-v2
    [*] --> DISCOVERED
    DISCOVERED --> VERIFIED: product/party/unit mapped
    DISCOVERED --> REQUIRES_REVIEW: missing/contradictory mapping
    VERIFIED --> ACTIVE: accepted/available for regulatory allocation
    ACTIVE --> EXHAUSTED: confirmed remaining is zero or lifecycle completed
    ACTIVE --> REQUIRES_REVIEW: remote/local drift
    REQUIRES_REVIEW --> VERIFIED: operator resolves
    ACTIVE --> SUPERSEDED: confirmed reference/replacement process
```

Names are local design, not WSDL values. Do not infer remote cancellation from `SUPERSEDED`.

Reconciliation should:

- query relevant notification/reference operations in bounded windows;
- upsert identity using tenant/account + external künye;
- append observations even when values did not change, subject to retention policy;
- compare product/unit/party/document context and remote remaining with confirmed local allocations;
- create review tasks for unexplained divergence;
- never “fix” inventory movements to match remote HKS automatically;
- preserve a sanitized payload hash/evidence link.

## 9. Concurrency

Existing sale completion locks candidate lots and derives remaining stock from inventory movements. Regulatory allocation needs an analogous but separate lock discipline:

1. acquire künye rows in deterministic ID order;
2. calculate active local reservations/confirmed allocations using `BigDecimal`;
3. reject or review over-allocation;
4. persist allocation plus outbox/notification command in the same local transaction;
5. commit;
6. call SOAP outside the transaction;
7. update allocation/notification status in a new short transaction.

Use optimistic `version` columns for operator edits and either pessimistic row locks or atomic conditional updates for worker allocation/claiming. Unique constraints must protect logical duplicates. A timeout after send is `UNKNOWN_OUTCOME`; do not release quantity or resend until remote reconciliation by `UniqueId`/künye evidence has been attempted.

## 10. Data-type rules

- Persist all quantities as `NUMERIC`/`BigDecimal`, with scale chosen only after live data profiling and official precision confirmation. The current HAL inventory scale is 3, but HKS `double` has no declared scale; do not silently truncate at the adapter.
- Persist künye numbers and `UniqueId` as strings with explicit normalization and generous bounded lengths chosen after profiling. Do not parse `UniqueId` as UUID.
- Preserve external lookup IDs as provider-scoped strings in persistent mappings, even though current SOAP DTOs use `int`.
- Store remote timestamps as parsed instant/offset plus raw lexical/timezone quality where needed. Never assume timezone-less XSD values are UTC.
- Prices and rüsum are `BigDecimal` snapshots. Statutory calculation uses a separate versioned obligation/rule model; a returned amount is evidence, not a reusable rate.

## 11. Phase placement

- Phase 1: define boundaries, branch operating modes, consignment support, integration account/mapping foundations; do not create fake künye data.
- Phase 2: read-only identity/reference synchronization, remote notification snapshots, and observations.
- Phase 3: inbound drafts, physical verification, lot association, discrepancies, and künye materialization.
- Phase 4: notification commands/attempts and confirmed new künye creation.
- Phase 5: sale regulatory allocations, rüsum obligations, settlement interactions, concurrency/reconciliation.
- Phase 6: load, retention, disaster recovery, operational metrics, and production policy verification.
