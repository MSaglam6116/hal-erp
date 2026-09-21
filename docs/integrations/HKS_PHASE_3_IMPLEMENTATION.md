# HKS Phase 3 Implementation

## Phase 3 Scope

Phase 3 turns HKS read observations into a controlled local incoming-goods workflow. It
persists immutable remote evidence, groups selected evidence into an
`InboundShipmentDraft`, resolves existing HAL parties/products/workplaces, records physical
verification, and converts a verified draft to either a **DRAFT** `GoodsReceipt` or a
**DRAFT** `ConsignmentReceipt`.

It does not write HKS, complete a receipt, create stock, post finance, materialize an
`HksKunye`, calculate settlement/İcmal or rüsum, or implement an e-document flow.

## Phase 2 Baseline

Phase 2 remains unchanged: the pinned contracts expose 24 operations classified as 14
`REFERENCE`, 9 `READ`, and 1 `WRITE`. The one write,
`BildirimServisBildirimKaydet`, remains blocked before transport. Phase 3 calls only
`HksReadQueryService`, which delegates through the Phase 2 HAL-owned `HksQueryGateway`.
No second SOAP client, command adapter, command controller, worker, or write allowlist entry
was introduced.

## Deferred Live Verification

Live HKS verification was **NOT EXECUTED — CREDENTIALS/DATA ACCESS AND APPROVAL ARE
INTENTIONALLY DEFERRED**. Implementation and tests use pinned WSDLs, the existing read-only
gateway boundary, synthetic data, local SOAP stubs, and PostgreSQL migration rehearsals.

## Incoming Observation Model

`HksIncomingObservation` is an organization/account-scoped, immutable normalized record of
one HKS read result. It stores source operation, correlation key, SHA-256 content hash,
observation sequence, predecessor, opaque `UniqueId`, external künye string, date lexical
value, vehicle/document context, party/product/workplace evidence, units, production/route
context, and precision-safe decimal quantities/prices.

Every source column is JPA `updatable=false`; V42 also installs a PostgreSQL `BEFORE UPDATE`
trigger that rejects changes. New content creates a new version linked with
`supersedes_observation_id`. No raw credential-bearing XML is stored.

An observation is external evidence only. It is not a receipt, lot, inventory movement,
financial movement, sale, or Phase 5 künye aggregate.

## Observation Identity / Deduplication

Identity is scoped by organization + HKS account + source operation. Correlation uses, in
order:

1. `UniqueId` plus künye when `UniqueId` is present;
2. künye when `UniqueId` is absent;
3. provider row identity when supplied;
4. canonical SHA-256 content fingerprint otherwise.

Exact correlation + content hash is a replay and returns the existing record. Same
correlation with different content creates the next immutable observation sequence. A
duplicate `UniqueId` with a different künye is preserved instead of collapsed. Database
unique constraints protect both replay identity and observation sequence. Import locks the
account row, serializing overlapping imports for that account.

## Import Strategy

`HksIncomingImportService` performs explicit manual, bounded date-window imports from
`BildirimServisBildirimciyeYapilanBildirimListesi`. The Phase 2 query service validates the
window. The remote read completes before `HksIncomingObservationWriter` opens the local
write transaction, so no database transaction waits on HKS network I/O. There is no polling
scheduler and no “import all history” operation.

## InboundShipmentDraft Model

`InboundShipmentDraft` is a HAL workflow aggregate, not a regulatory notification. Its
minimal state machine is:

- `DRAFT`
- `REQUIRES_REVIEW`
- `READY_FOR_VERIFICATION`
- `VERIFIED`
- `CONVERTED`
- `CANCELLED`

The aggregate owns branch/account context, grouping context, party/workplace resolution,
remote-change state, local lines, conversion target, timestamps, actors, audit trail, and an
optimistic-lock version. `InboundShipmentSource` preserves every source observation and its
role (`PRIMARY`, `TOPLU_KUNYE`, or `BILDIRIM_ETIKET`).

## Grouping Strategy

An operator selects observations explicitly. A draft may contain many immutable source
observations. Vehicle, document, notification date, sender identity, conflicting correlation
versions, or conflicting line identities make the grouping ambiguous and force
`REQUIRES_REVIEW`. Individual evidence rows are never overwritten or merged away.

## TopluKunye Enrichment

`InboundShipmentEnrichmentService` reads `BildirimServisTopluKunye` through the Phase 2
query service using the selected draft's vehicle/document/date context. The remote call
finishes first; returned rows are then versioned as observations and attached as
`TOPLU_KUNYE` sources. They may add local review lines, but never create an `HksKunye`,
reserve a regulatory quantity, or create stock.

## BildirimEtiket Enrichment

`BildirimServisBildirimEtiket` follows the same transaction boundary and attaches normalized
`BILDIRIM_ETIKET` evidence. Product/production/quantity/price context is informational. A
remote purchase price is retained as evidence but is never copied into `GoodsReceipt.unitCost`.

## Party Resolution

Resolution is organization scoped. TCKN/VKN-like identifiers may match an existing producer
by exact organization-scoped identifier; zero matches is `UNMATCHED`, multiple matches is
`AMBIGUOUS`. An authorized operator may explicitly select an existing local producer.
Phase 3 never creates, merges, or changes a Producer/Customer from remote names.

## Product Resolution

Phase 3 reuses approved, account-scoped Phase 2 `HksProductMapping` tuples (HKS product,
variety/cins, and quantity-unit IDs). The approved official variant must resolve to an active
tenant `Product`. Missing or multiple mappings remain unresolved. There is no display-name
auto-approval and no duplicate HKS catalog.

## Workplace Resolution

Only active, explicitly approved `HksWorkplaceMapping` records belonging to the same
organization, account, and branch are candidates. Exact external ID is required when remote
workplace evidence exists. An explicitly selected mapping with a different remote ID is
`REQUIRES_REVIEW`, never silently remapped.

## Physical Verification

Every line keeps remote declared quantity/unit separate from local measurements and
acceptance. Local gross, tare, net, accepted, rejected, missing, excess, discrepancy, reason,
note, verifier, and time are recorded with `BigDecimal`/PostgreSQL `NUMERIC`. Browser requests
send decimal strings and never use `parseFloat`/JavaScript `Number` as the business source of
truth.

Zero acceptance, full acceptance, partial acceptance, excess, damage, and rejection are
supported. A non-zero discrepancy/rejection requires a structured reason. Unsupported remote
precision is rejected for review rather than silently rounded.

Example:

```text
Remote declared: 500.000 KG
Accepted:        492.000 KG
Missing:           8.000 KG
Discrepancy:        8.000 KG (SHORTAGE)
```

The 500 KG remote evidence remains immutable; only 492 KG enters the future draft receipt.

## Quantity / Discrepancy Model

Structured reasons are `SHORTAGE`, `EXCESS`, `DAMAGED`, `REJECTED`, `WRONG_PRODUCT`,
`QUALITY_REJECTION`, `UNIT_MISMATCH`, and `OTHER`. They describe physical/business evidence
only and do not claim an HKS legal correction consequence.

## Purchase Conversion

An authorized user explicitly selects `PURCHASE`. The branch must allow `BusinessMode.TRADER`.
The local transaction locks the inbound draft, validates stable `VERIFIED` state and all
resolutions, aggregates only positive accepted quantities, and calls
`GoodsReceiptService.createFromInboundDraft`.

The result is exactly one **DRAFT** `GoodsReceipt`. `unitCost` is deliberately `null`; the user
must enter/confirm purchase cost before the existing completion workflow can run. Phase 3
does not call `complete`, create a lot/inventory movement, or create `PRODUCER_PURCHASE`.

## Consignment Conversion

An authorized user explicitly selects `CONSIGNMENT`. The branch must allow
`BusinessMode.COMMISSION_AGENT`. Only accepted quantities are copied to exactly one **DRAFT**
`ConsignmentReceipt`. Phase 3 does not call completion and creates no lot, inventory movement,
producer payable, settlement, commission, or rüsum.

## Conversion Idempotency

Conversion uses a pessimistic lock on the inbound draft. A converted draft returns its
recorded target for a same-type retry and rejects a different-type retry. V42 adds one-to-one
source links and partial unique indexes on `goods_receipts.inbound_shipment_draft_id` and
`consignment_receipts.inbound_shipment_draft_id`, plus conversion lifecycle constraints.
These layers prevent retry/double-click/concurrent conversion from producing duplicate local
receipts.

## Transaction Boundaries

HKS reads and local writes are deliberately separated:

```text
bounded HKS read -> response in memory -> local observation transaction
local verified draft -> local DRAFT receipt conversion transaction
```

No HKS network call occurs inside grouping, verification, or conversion transactions.

## Tenant Isolation

All Phase 3 rows carry explicit `organization_id` and `account_id`; operational drafts also
carry `branch_id`. Composite FKs bind sources/lines to draft and observation scope. Database
triggers validate branch, producer, product, workplace mapping, and actor tenancy. Services
always use current-organization queries, account scope, and branch access checks. Foreign
observations/accounts use not-found behavior and cannot be linked or converted.

## Concurrency

Account-row locking serializes same-account imports. Replay/version unique constraints stop
duplicate evidence. Observation-to-draft unique constraints stop double grouping. Draft
optimistic versions protect edits; conversion additionally uses `PESSIMISTIC_WRITE` and
receipt-source unique indexes.

## Audit

Allowlisted audit events cover observation import/replay/change, draft creation/grouping,
resolution, verification, enrichment, conversion, and cancellation. Metadata contains safe
IDs/counts/statuses/quantities only. It excludes credentials, ciphertext, nonce, raw SOAP,
full TCKN/VKN, and remote result bodies.

## Database Migration

V42 (`V42__hks_phase_3_incoming_goods.sql`) is additive and creates:

- `hks_incoming_observations`
- `inbound_shipment_drafts`
- `inbound_shipment_lines`
- `inbound_shipment_sources`
- nullable one-to-one traceability columns on purchase/consignment receipts
- scoped unique constraints, indexes, tenant triggers, evidence immutability trigger, and
  audit vocabulary additions

It creates no HksKunye, allocation, notification outbox, submission attempt, settlement,
İcmal, rüsum obligation, or Phase 4 write state. The populated V38 → V42 rehearsal applied
V39–V42, kept historical business rows byte/logically unchanged, found all Phase 3 tables
empty, validated 43 known migrations in the rehearsal configuration, passed Hibernate
`ddl-auto=validate`, and applied zero migrations on repeat.

## API Changes

New protected `/api/hks` endpoints provide safe account metadata, bounded incoming import,
observation listing, draft create/list/detail, resolution, line physical verification,
TopluKunye/BildirimEtiket enrichment, remote-change acknowledgement, draft conversion, and
cancellation. Roles are restricted to `ORG_ADMIN`, `MANAGER`, or `RECEIVING`; underlying
organization/account/branch checks remain mandatory. There is no HKS command endpoint.

## UI Changes

`/app/receiving/hks-incoming` adds the minimum **HKS'den Gelenler** workflow: bounded import,
unassigned evidence selection, draft list/detail, resolution state, enrichments, physical
acceptance/discrepancy, remote-change review, explicit purchase/consignment choice, conversion
to local draft, and cancellation. It is linked from receiving and permanently labelled
`SALT-OKUMA` with live verification debt disclosed. It has no HKS-send, quantity-correction,
receipt-completion, or automatic inventory action.

## Reporting Impact

Incoming observations/drafts are not included in purchase, profitability, producer payable,
inventory, or Müstahsil reports. Operational pending/unmapped/discrepancy/converted reporting
can be added later without treating remote declared quantities as stock.

## Security Review

- HKS writes remain structurally unavailable; `BildirimKaydet` is blocked before network.
- No `HksCommandGateway` implementation/bean/controller/worker was added.
- No credentials, ciphertext, nonce, key material, raw SOAP, or real PII fixture was added.
- Account responses remain safe metadata; desktop never receives credentials.
- Phase 3 source contains no receipt completion, inventory posting, or financial posting call.
- All committed test fixtures use visibly synthetic identifiers.

## Test Results

- `mvn -Dtest=InboundShipmentDomainTests,HksPhase3ScopeTests,HksIncomingObservationWriterTests,InboundShipmentWorkflowTests,InboundShipmentConversionTests test`: **32 tests, 0 failures, 0 errors, 0 skipped**.
- `mvn -Dtest=PreHksRemediationPostgresTests test`: **12 tests, 0 failures, 0 errors, 0 skipped**; populated V38 → V42, empty new tables, historical preservation, Flyway/Hibernate validation, repeat migration 0.
- `mvn clean test`: **583 tests, 0 failures, 0 errors, 1 skipped; BUILD SUCCESS in
  22:11**. The one skip is the maintained opt-in desktop smoke bridge, not an HKS test.
- `npm run typecheck`: PASS.
- `npm run build`: PASS (typecheck plus Electron/Vite main, preload, and renderer production
  bundles; 207 renderer modules transformed).
- `npm run test:hks-incoming`: **3 tests, 3 passed, 0 failed, 0 skipped**.
- Complete maintained desktop regression: **109 checks/tests, 0 failed, 0 skipped** across
  all 16 maintained scripts (106 existing checks plus 3 Phase 3 incoming-workflow checks).

## Phase 2 Regression

- Phase 2 established target: **44 tests, 0 failures, 0 errors, 0 skipped**.
- Operation catalogue: `REFERENCE=14`, `READ=9`, `WRITE=1`, total 24.
- `BildirimServisBildirimKaydet` transport allowed: **NO**; zero network requests in the
  mutation-firewall test.
- HKS reads remain side-effect free; WSDL snapshots and credential security remain intact.

## Phase 1 Regression

- Phase 1 established target: **35 tests, 0 failures, 0 errors, 0 skipped**.
- `GoodsReceipt` completion → `PRODUCER_PURCHASE`: **YES**.
- `ConsignmentReceipt` completion → `PRODUCER_PURCHASE`: **NO**.
- Lot acquisition provenance, consignment reversal, AES-GCM/redaction, and tenant isolation
  remain intact.

## Business Side-Effect Matrix

| Action | GoodsReceipt | ConsignmentReceipt | Lot | InventoryMovement | FinancialMovement / PRODUCER_PURCHASE |
|---|---:|---:|---:|---:|---:|
| HKS import | NO | NO | NO | NO | NO |
| Physical verification | NO | NO | NO | NO | NO |
| Purchase conversion | DRAFT only | NO | NO | NO | NO |
| Consignment conversion | NO | DRAFT only | NO | NO | NO |
| Existing GoodsReceipt completion | completed | NO | YES | YES | YES |
| Existing ConsignmentReceipt completion | NO | completed | YES | YES | NO |

## Live Verification Debt

Before production rollout, approved live read-only verification must still confirm Phase 2
TLS/authentication, real reference shapes, nil/date/numeric behavior, workplace/product
references, and bounded-query behavior. Phase 3 must then confirm actual incoming notification
shape, TopluKunye grouping, BildirimEtiket enrichment, observed `UniqueId` semantics,
replay/window behavior, vehicle/document behavior, live mappings, and quantity/unit behavior.
These remain `UNKNOWN`/`REQUIRES OFFICIAL CONFIRMATION`, not inferred facts.

## Phase 0/1/2 Deviations

NONE. Current Phase 1/2 documents and the Phase 3 scope defer `HksKunye` materialization to
Phase 5; an older Phase 0 roadmap sentence that mentioned earlier materialization is not
followed because the later authoritative phase decisions explicitly preserve that boundary.

## Deferred to Phase 4

`BildirimKaydet`, outbound notification aggregate/outbox, command adapter, worker, retries,
unknown-outcome handling, reconciliation, cancellation/reversal writes, and every HKS mutation.

## Deferred to Phase 5+

`HksKunye`, `HksKunyeAllocation`, lot association, regulatory quantity reservation/consumption,
sale HKS flow, commission settlement/İcmal, statutory rüsum rules, production hardening and
monitoring, and all e-Transformation/provider integration.
