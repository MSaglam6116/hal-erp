# Trader vs commission-agent analysis

## 1. Repository-proven current behaviour

The current HAL ERP receiving flow is a purchase flow, not a neutral “goods arrived” flow.

`GoodsReceiptService.complete` currently performs one database transaction that:

1. requires every receipt item to have `unitCost`;
2. computes `purchaseSubtotal = Σ(quantity × unitCost)`;
3. resolves organization-specific `GOODS_RECEIPT` commercial charges and calculates `producerPayableAmount = purchaseSubtotal + signed charge total`;
4. creates one `Lot` per `GoodsReceiptItem` with origin `GOODS_RECEIPT`;
5. appends a positive `GOODS_RECEIPT` inventory movement per lot;
6. appends a positive `PRODUCER_PURCHASE` financial movement for the producer payable;
7. changes the receipt from `DRAFT` to `COMPLETED` and audits completion.

`GoodsReceiptService.reverse` is deliberately restrictive: all created lots must still be active and untouched except for the original receipt movements. It then appends `GOODS_RECEIPT_REVERSAL`, deactivates the lots, appends `PRODUCER_PURCHASE_REVERSAL`, sets `REVERSED`, and audits the transition.

This confirms the conceptual flow:

```text
GoodsReceipt
  -> purchase subtotal
  -> organization commercial charges
  -> producer payable
  -> PRODUCER_PURCHASE ledger movement
  -> owned Lot / inventory
```

Additional repository consequences:

- `GoodsReceipt` persists `purchaseSubtotal`, `chargeTotal`, and `producerPayableAmount`.
- `GoodsReceiptItem.unitCost` is the cost basis used by `ProfitabilityReportService` through physical lot allocations.
- the “Müstahsil Alım” report includes only completed goods receipts and sums producer payables;
- `ProducerPayment` is a payment against the producer financial account; it is not a producer settlement/icmal aggregate;
- `FinancialMovementType` has purchase/payment and reversal types but no consignment, gross proceeds, settlement, commission payable, or statutory rüsum obligation types;
- the codebase contains no `ConsignmentReceipt`, `Settlement`, or `Icmal` model;
- the existing `CommercialChargeType.COMMISSION` and `MARKET_FEE` are tenant-defined commercial adjustments. They do not establish statutory HKS rüsum or a commission-agent settlement lifecycle.

Therefore, using the current completion method for consigned goods would create a false payable at receipt and a false purchase cost.

## 2. `ProducerType` is not the distinction

`ProducerType` contains only:

- `INDIVIDUAL`
- `COMPANY`

It classifies the legal/person form of the producer master record. It says nothing about whether HAL ERP is buying the goods or acting as an agent. It must remain unchanged and must not be overloaded with `TRADER`/`COMMISSION_AGENT`.

The accounting distinction belongs to the operating business and the transaction, not to the producer.

## 3. Trader model

In a trader transaction, the business purchases goods for its own account.

```mermaid
flowchart LR
    P[Producer] --> GR[GoodsReceipt: purchase]
    GR --> L[Owned Lot]
    GR --> PP[Producer purchase payable]
    L --> S[Sale]
    S --> CR[Customer receivable]
```

Current HAL ERP already supports most of this model:

- one producer and multiple items per receipt;
- lot creation and ledger-based inventory;
- FIFO physical allocation at sale completion;
- producer payable and later producer payment;
- customer receivable and later collection;
- reversal instead of physical deletion;
- profitability cost derived from originating receipt item cost.

HKS introduces additional regulatory identity/quantity and notification obligations, but it does not invalidate the purchase accounting semantics of existing completed receipts.

## 4. Commission-agent model

In a commission-agent transaction the goods are entrusted to the business. Receipt creates custody/physical inventory, not a normal purchase payable.

```mermaid
flowchart LR
    P[Producer] --> CR[ConsignmentReceipt]
    CR --> L[Consigned Lot / custody stock]
    L --> S[Sales allocated to consignment]
    S --> GP[Gross proceeds]
    GP --> SET[Producer settlement / İcmal]
    SET --> C[Commission]
    SET --> R[Statutory rüsum]
    SET --> D[Other documented deductions]
    SET --> NP[Producer net payable]
    NP --> PAY[Producer payment]
```

Key differences from the current purchase flow:

| Concern | Trader/purchase | Commission agent/consignment |
|---|---|---|
| Ownership/economic position at receipt | Business purchase | Producer-owned/entrusted goods; exact legal title wording needs confirmation |
| Producer liability at receipt | Normal purchase payable | No normal purchase payable merely because goods arrived |
| Cost basis | Receipt item unit cost | Settlement/proceeds model; purchase-cost profitability is not automatically applicable |
| Sale effect | Customer receivable and business revenue | Customer receivable plus proceeds attributable to producer/consignment |
| Producer payable creation | Receipt completion | Settlement/icmal completion after eligible sales and deductions |
| Commission | Optional commercial charge in current model | Core settlement component, snapshotted and auditable |
| Rüsum | Not fully modelled | Separate statutory obligation, rule/version/evidence required |
| Cancellation | Reverse purchase, stock, financial movement | Reverse/reopen allocations and settlement consequences; cannot be treated as purchase reversal |
| Reporting | Purchases, payables, gross profit | Custody stock, unsettled sales, gross proceeds, deductions, net producer payable |

The exact legal recognition and posting rules are **REQUIRES OFFICIAL/ACCOUNTING CONFIRMATION**. Phase 0 defines separation and auditability, not chart-of-account/legal rates.

## 5. Where the operating distinction should live

No single scope is sufficient.

### Organization

Useful as a default and entitlement/policy boundary, but too broad as the sole source of truth. One organization can contain companies and branches with different roles, and a mixed business can transact in both modes.

### Company

Potentially important because the legal HKS identity and credentials may belong to a company. The WSDL does not prove credential ownership scope, so company ownership is not assumed in Phase 0.

### Branch

Best place for an operational default and allowed capabilities because users work in selected branches and HKS workplaces map naturally to branches. A branch should eventually declare an allowed mode such as `TRADER_ONLY`, `COMMISSION_AGENT_ONLY`, or `MIXED`, plus a default for new transactions.

### Transaction/receipt

Must be the authoritative accounting choice. The transaction records the mode immutably once completed, so later branch configuration changes cannot reinterpret history. For a separate-aggregate design, aggregate type itself provides the strongest invariant: `GoodsReceipt` means purchase and `ConsignmentReceipt` means consignment.

### Recommendation

Use a combination:

- organization/company: optional administrative default and credential/legal mapping;
- branch: allowed modes and default UI choice;
- completed transaction: immutable authoritative mode/aggregate type;
- producer: no trader/commission field.

HKS `Sifat` or `IsletmeTuru` may assist validation but must not silently choose the financial model. They are dynamic external reference IDs and the WSDL does not state their accounting meaning.

## 6. Goods receipt vs consignment receipt options

### Option A — add acquisition/ownership mode to `GoodsReceipt`

Benefits:

- reuses current item UI, numbering, lot creation, search, reversal, and branch security;
- fewer new tables and endpoints;
- lowest initial schema surface.

Costs/risks:

- the aggregate name and persisted totals are purchase-specific;
- completion currently requires cost and posts `PRODUCER_PURCHASE` in the same method;
- reports assume every completed row is a producer purchase;
- consignment would make `purchaseSubtotal` and `producerPayableAmount` nullable or semantically misleading;
- future settlement state would make the receipt aggregate responsible for two materially different financial lifecycles;
- branching in completion/reversal/report code would grow around a legacy purchase model.

Verdict: not recommended as the complete design.

### Option B — separate `ConsignmentReceipt` aggregate

Benefits:

- makes “no purchase payable at receipt” an aggregate invariant;
- permits an independent consignment lifecycle, discrepancy handling, settlement eligibility, and reversal rules;
- preserves all existing GoodsReceipt/report semantics and historical data;
- minimizes regression risk for trader tenants;
- gives future settlement/icmal a clear root and audit trail.

Costs/risks:

- new persistence/API/UI/report paths;
- naïve implementation could duplicate item validation, product/unit checks, numbering, lot creation, and inventory posting;
- inventory `Lot` currently has a direct `goodsReceipt` origin and requires a new origin/link.

Verdict: recommended, with shared application components to prevent duplication.

### Option C — replace both with a new generic inbound aggregate

Benefits:

- theoretically unified inbound lifecycle;
- mode-specific posting policies can be plugged into one root.

Costs/risks:

- requires migrating a mature `GoodsReceipt` model, reports, UI, tests, links, and numbering;
- high backwards-compatibility risk for no Phase 0 business gain;
- a generic aggregate can hide, rather than remove, the accounting distinction.

Verdict: do not replace the current aggregate. A small generic **staging** aggregate is useful, but a wholesale rewrite is not.

## 7. Recommended architecture

Keep `GoodsReceipt` as the purchase/trader aggregate and introduce a separate `ConsignmentReceipt` in Phase 1. Extract/reuse focused services rather than inheriting entities:

- inbound item validation (tenant, product, unit, quantity/weight);
- branch/company/organization boundary validation;
- business numbering conventions;
- lot/inventory intake posting through an explicit origin descriptor;
- audit metadata and reversal guards;
- shared desktop editor components where presentation is identical.

Extend `LotOriginType` later with `CONSIGNMENT_RECEIPT` and give the lot an explicit consignment receipt/item relationship. Do not force a consignment row into `goods_receipt_id`. A future neutral `InboundShipmentDraft` can stage HKS incoming data and be converted, after physical verification, into exactly one purchase or consignment aggregate.

```mermaid
flowchart TB
    HKS[HKS remote notification] --> D[InboundShipmentDraft]
    D --> V[Physical verification + product mapping]
    V -->|purchase| GR[GoodsReceipt]
    V -->|consignment| CR[ConsignmentReceipt]
    GR --> LP[Purchase-origin Lots]
    CR --> LC[Consignment-origin Lots]
    GR --> FP[PRODUCER_PURCHASE]
    CR --> NS[No receipt-time purchase payable]
```

The conversion must be idempotent and retain a link back to the draft/remote notification. A draft may be rejected or partially accepted without creating usable stock for the rejected quantity.

## 8. Settlement implications

Phase 1 should define, but not prematurely complete, a `ConsignmentSettlement`/`ProducerSettlement` boundary with these invariants:

- settlement belongs to organization, company/branch, producer, and one or more consignment sources;
- eligible sale proceeds are derived through existing `SaleItemLotAllocation` to consignment-origin lots;
- the same sale allocation cannot be settled twice;
- gross proceeds, commission, statutory rüsum, other deductions, and net payable are immutable snapshots at completion;
- draft settlement is editable; completed settlement is corrected by reversal/superseding settlement, not deletion;
- producer payable arises only on completed settlement;
- settlement completion/reversal and manual changes are audited;
- HKS rüsum evidence and commercial commission definitions remain separate even if both contribute to a settlement.

The existing `ProducerPayment` can eventually pay a settlement-created producer balance, but it cannot represent the settlement calculation itself. New financial movement types should be introduced only with an approved accounting design and paired reversal types.

## 9. Reporting and desktop impact

Immediate Phase 1 impacts:

- add branch operating mode/default configuration;
- add consignment receipt list/form/detail with an explicit “emanet/komisyon” identity;
- keep existing Mal Kabul screen and endpoints purchase-only;
- add a combined inbound navigation/view only if it clearly labels source/mode;
- extend inventory/lot detail to display purchase vs consignment origin;
- prevent purchase reports from including consignment rows.

Later impacts:

- custody/consignment stock report;
- unsettled sales and producer settlement reports;
- commission/rüsum/net payable breakdown;
- profitability reporting must not interpret a missing consignment purchase cost as zero profit cost;
- dashboard cards must separate purchase payables from settlement payables.

Modules that should not change in Phase 1 solely for HKS: customer collection, treasury transfer, subscription purchasing, platform product catalogue, and e-transformation provider logic.

## 10. Migration and backward compatibility

- All existing completed `GoodsReceipt` rows have purchase semantics in stored totals and financial movements, so backward-compatible migration must classify them as purchase. If users historically used that flow for entrusted goods, that is a separate data-remediation review; the system must not infer or silently reclassify those rows.
- Do not add a nullable mode then guess old values. If a compatibility column is chosen for reporting, backfill existing rows explicitly as `PURCHASE` through Flyway.
- Existing `ProducerType` data and APIs remain unchanged.
- Existing receipt numbers, lot numbers, UUIDs, financial movements, reports, and reversal links remain valid.
- New consignment lots need additive origin/link constraints; existing goods-receipt lot constraints must remain valid.
- A mixed-mode branch default affects only new drafts and must never rewrite completed transactions.
- Product and producer master records are reusable across both transaction types, subject to organization/branch access checks.

## 11. Open confirmations

| Question | Status | Affected phase |
|---|---|---|
| Exact legal ownership/custody terminology and accounting postings for commission agents | REQUIRES OFFICIAL/ACCOUNTING CONFIRMATION | 1, 5 |
| Whether an HKS account/legal role is organization-, company-, workplace-, or branch-scoped | UNKNOWN from WSDL | 1, 2 |
| Which HKS notification/sıfat values correspond to trader or commission activity | Dynamic lookup names can be observed, but legal mapping requires confirmation | 2, 4 |
| Settlement timing, eligible sale set, tax/rüsum bases, rounding, and corrections | REQUIRES OFFICIAL CONFIRMATION | 5 |
| Whether one physical inbound batch can mix purchase and consignment rows | UNKNOWN; Phase 1 should prohibit mixed conversion unless confirmed | 1, 3 |
