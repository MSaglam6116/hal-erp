# Stage 5 workflow and contract trace

Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`. Static source evidence only. Coverage and defect/risk/policy classifications are in [README.md](README.md) and [FILES_REVIEWED.md](FILES_REVIEWED.md). Entries here trace callers; they do not grant full coverage to financial, settlement, HKS or e-invoice dependencies.

## Navigation, routes and authorization

| Desktop path | Actual component | Input/actions | Backend authority |
| --- | --- | --- | --- |
| `/app/sales` | SalesListPage | Selected-branch search, filters, page, New/Aç links | ORG_ADMIN/MANAGER/SALES + branch access |
| `/app/sales/new` | NewSalePage → SaleForm → SaleItemsEditor | Customer/product selection, date/notes, quantity/unit/price, manual IDs, advisory preview/stock/last price | Create role/branch guard, DTO validation, derived scope/master/risk checks, create identity |
| `/app/sales/:saleId/edit` | EditSalePage → keyed SaleForm | Load draft and inventory, replace draft fields/items/manual IDs | PUT role guard; SaleService repeats owner/branch access, lock and DRAFT validation |
| `/app/sales/:saleId` | SaleDetailPage → SaleStatusBadge / ItemWithAllocations / CommercialSummary | Complete/cancel, item/lot history, notes, internal PDF/CSV, completed-only invoice section | Read/complete/cancel role + sale branch access; document state checked under sale lock |
| Embedded completed-sale invoice section | SaleEInvoiceSection, owned by e-invoice module | Existing submission lookup, route preview, manual UBL issue, refresh, successful e-Arşiv cancel | ORG_ADMIN-only invoice controllers; service current organization and issue COMPLETED check |

Sources: [App.tsx:87](../../desktop/src/renderer/App.tsx#L87), [navigation.ts:20](../../desktop/src/renderer/navigation.ts#L20), [AppShell.tsx:54](../../desktop/src/renderer/routes/AppShell.tsx#L54), [SaleController.java:27](../../backend/src/main/java/com/halerp/backend/sale/api/SaleController.java#L27). TenantApplicationRoute at App:181 checks account type/subscription; backend authority does not depend on navigation visibility. AppShell's regular branch switch clears remembered state and returns to `/app/sales`; its Outlet is unkeyed. Same-component parameter reuse and late results remain relevant to C1/C2.

## Sale endpoint → frontend → service matrix

All paths have `/api` prefix. These eight sale-owned functions have controller implementations; five additional salesApi functions call previously reviewed customer/product/inventory/commercial modules.

| Method / path | SaleController line / authorization | Frontend API function / primary caller | Service / response |
| --- | --- | --- | --- |
| POST `/branches/{branchId}/sales` | 27; three sale roles + branch; @Valid; optional Idempotency-Key | `createSale`; NewSalePage:51 via CreateSubmission | `create`:103 inside create-receipt transaction; SaleResponse, 201 with UUID detail URI |
| GET `/branches/{branchId}/sales/last-prices` | 36; sale roles + branch + customer owner | `lastPrices`; SaleForm customer/item advisory lookup | SaleLastPriceService; completed org/branch/customer/product/unit price projection |
| GET `/branches/{branchId}/sales` | 42; sale roles + branch | `listSales`; no call in current sales list | `findByBranch`:185; unpaged SaleResponse[] legacy wrapper |
| GET `/branches/{branchId}/sales/search` | 47; sale roles + branch | `searchSales`; SalesListPage:34 | `search`:191; status/dates/number/customer, bounded Pageable → PageResponse |
| GET `/sales/{id}` | 56; sale roles + sale access | `getSale`; edit/detail | `findById`:205; persisted header/items/allocations/charges/manual summaries |
| PUT `/sales/{id}` | 59; sale roles, @Valid; service scope validation | `updateSale`; EditSalePage:64 | `update`:142; sale/branch lock, current owner/access, DRAFT, replacement items/manual IDs |
| POST `/sales/{id}/complete` | 64; sale roles + sale access | `completeSale`; SaleDetailPage:59 | `complete`:212; locked local stock/receivable/charge/status/audit transaction |
| POST `/sales/{id}/cancel` | 67; sale roles + sale access | `cancelSale`; SaleDetailPage:60 | `cancel`:286; draft cancel or exact original inventory/customer reversal plus settlement hook |

The owning wrapper is [sales/api.ts:4](../../desktop/src/renderer/features/sales/api.ts#L4). Auxiliary calls are organization customer/product lists, branch inventory and organization SALE/date selectable/manual-rule preview. Active customer/product **selection** uses the shared selectors' search endpoints rather than these unrestricted historical label lists.

Last-price native SQL explicitly filters organization/branch/customer, COMPLETED and requested products, returning one row per product/unit ordered saleDate/createdAt descending. Service deduplicates/bounds product IDs to 50. Cancelled sales do not supply new last-price suggestions. Unlike paginated sale search, exact date/creation ties have no sale-ID tiebreaker; verify tie/import behavior before treating this advisory choice as a pricing defect.

## Request, domain and response contract

| Field / invariant | Desktop | Controller DTO / backend | Response / presentation |
| --- | --- | --- | --- |
| Customer | Active organization selector; warning/block metadata | Required UUID; owned active customer under lock; risk blocks today or sale date | Customer ID; list/detail label from current organization data |
| Branch/company/organization | Current accessible selected branch | Branch in path; hierarchy derives owner/company; active hierarchy for create/update/complete | UUID scope fields; detail checks response branch equals selected branch at load time |
| Document identity | Auto-number display; no generated number in mutation body | Requests implement ServerNumberedRequest; service inserts null number; V30 assigns STS sequence | Saved saleNumber/id returned; number immutable; cancel never resets counter |
| Date | Local date input | @NotNull LocalDate; risk/effectivity uses this persisted date | Date shown as date; stock posting uses current Instant, financial posting uses sale date |
| Product/unit | Active organization product search; default-unit selection | Required UUID/unit; active owner and product default-unit equality; distinct product/unit items | Product UUID and exact enum unit retained with item/allocation |
| Quantity | Decimal string, positive, ≤3 places | >0; ≤1,000,000; @Digits integer=16/fraction=3; persisted numeric(19,3) | DTO quantity; quantity display uses 3 places; FIFO exact BigDecimal |
| Unit price | Decimal string, nonnegative, ≤4 places | ≥0; ≤1,000,000; @Digits integer=15/fraction=4; numeric(19,4) | DTO unitPrice; unit-price formatter preserves up to 4 places |
| Line money / subtotal | BigInt lineMoney and moneySum, invalid inputs block submission | HALF_UP 2 places per line, then sum; numeric(19,2), max 17 integer digits | Persisted lineTotal/subtotal, not current catalog price |
| Notes | Trimmed notes and per-item notes; maximum lengths | SafeText; header ≤1000, item ≤500; trimToNull | Nullable stored text, ordinary escaped React text/CSV cell |
| Manual commercial IDs | Selectable manual rules plus persisted selected summaries | Owner/SALE/manual/active/effective checks at draft; locked revalidation at completion | Selected summaries in draft and immutable actual charge snapshots when completed |
| Charge/final amount | Advisory preview in draft, persisted values in list/detail/export | Signed ADD/DEDUCT sum; nonnegative final money; same final value posted to customer | subtotal, chargeTotal, totalAmount and individual snapshot fields align |
| Allocations | Detail renders consumed lot number and quantity | One positive allocation per item/actual lot; unique pair; negative movement keyed to allocation | allocation UUID, actual lot UUID/number, exact taken quantity |
| Status | DRAFT/COMPLETED/CANCELLED badge and action selection | Locked transition state check; no edit/complete of terminal state | Cancelled detail preserves final charges/allocations; current effect is reversed |

Sources: CreateSaleItemRequest:10–16; CreateSaleRequest/UpdateSaleRequest; [SaleService.java:421](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L421); [V7__sales.sql](../../backend/src/main/resources/db/migration/V7__sales.sql); [documentMath.ts:5](../../desktop/src/renderer/shared/documentMath.ts#L5). V32 extends all relevant unit checks to BUNCH without converting quantities.

## Create and edit transaction trace

```text
SalesListPage → NewSalePage/SaleForm → createSale(branchId, payload, key)
  role + branch preauthorization / @Valid request
  CreateSubmission: current org + actor + SALE:branch + key + payload fingerprint
  SaleService.create: branch lock → active hierarchy → locked owned customer/risk
    → owned active products/default units → rounded lines/subtotal
    → sale save/flush (server number) → items → valid manual selection IDs → CREATE audit
  commit numbered DRAFT → navigate to returned ID (no stock or receivable)

EditSalePage → getSale(routeId) + current branch inventory → loaded draft + keyed SaleForm
  updateSale(routeId, full payload)  [C2: retained loaded ID need not equal routeId]
  role preauthorization / @Valid → locked sale + branch → owner/branch access → DRAFT
    → active hierarchy/customer/risk/products/units → replace items/manual IDs
    → UPDATE audit → commit → navigate to returned ID
```

Same-key/payload create retry returns the committed result; changed payload on the same key conflicts. The desktop retains a failed attempt's key for a lost-response retry and changes it for changed input. Optional key absence permits independent draft creation, not duplicate completion of a single header. Draft edit has no expected revision; database lock serializes saves but does not distinguish a stale full snapshot (R2).

Draft HKS linkage is an explicit policy boundary: the regulatory reserve API accepts DRAFT, the retained allocation FK points to SaleItem, and update physically replaces draft items. V46's FK rejects deleting referenced items even after the allocation is RELEASED. No app fix/foreign-key deletion was attempted; P10 records the intended edit/freeze/identity contract to resolve.

## Completion, quantities and amounts

```text
completeSale(id) → controller role + sale branch guard
  @Transactional complete → locked sale → locked branch → DRAFT + active hierarchy
    → locked owned active customer → risk(today OR saleDate)
    → active owned products → saved qty × price vs saved line totals/subtotal
    → no pre-existing commercial snapshots
    → shared resolver/calculator → signed chargeTotal → nonnegative finalTotal
    → sort items by product UUID string
    → for each item: exact unit → lock active branch/product/unit FIFO lots
        → validate organization/company/branch/product → read signed ledger balance
        → positive availability ≥ requested → exact min(needed, remaining) portions
        → persist SaleItemLotAllocation(actualLot) → one SALE decrement per portion
    → CUSTOMER_SALE(finalTotal, source SALE:id, party owned customer)
    → save chargeTotal/finalTotal/COMPLETED → DRAFT→COMPLETED audit → commit
```

Evidence: [SaleService.java:211](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L211), [LotRepository.java:34](../../backend/src/main/java/com/halerp/backend/inventory/persistence/LotRepository.java#L34), [InventoryMovementRepository.java:158](../../backend/src/main/java/com/halerp/backend/inventory/persistence/InventoryMovementRepository.java#L158). Product UUID ordering orders lock acquisition across products; it does not mean product rows themselves are locked. FIFO orders by receivedAt/id, not mutable received quantity or sale date. Same-unit lot balances derive from signed movements; receivedQuantity is provenance, not the stock ledger.

Illustrative arithmetic from the source formula, **not an executed test**: 100 KG × 25.1234 = 2,512.34. A 2% ADD rounds to 50.25; a fixed 10 DEDUCT is −10.00. Charge total = 40.25, final total/customer receivable = 2,552.59. FIFO can consume 50 + 20 + 30 KG from three ordered lots with three allocation IDs and exactly −100 KG of SALE movements. Cancellation restores those original quantities and −2,552.59 customer reversal, independent of later commercial/master changes.

FinancialLedgerService joins the caller's transaction, atomically obtains the scoped customer account and persists finalTotal normalized to scale 2. V8 enforces composite account/organization scope, source uniqueness and unique original reversal link. V4 enforces movement source uniqueness; V7 enforces allocation/item uniqueness and positive quantities. Schema FKs do not replace sale service validation of lot/master ownership.

## Commercial parity and immutable results

| Evaluation | Preview | Production completion |
| --- | --- | --- |
| Automatic rules | Same effective organization/SALE/date repository query | Same query; all compatible matches stack |
| Manual rules | Validate owned, modern, manual, active, effective IDs | Same applicability predicates, plus PESSIMISTIC_READ selected-rule lookup |
| Calculation | Same shared percentage/fixed calculator, scale-2 HALF_UP, ADD/DEDUCT sign | Same calculator on verified saved subtotal |
| Deduplication | Resolver combines by rule UUID | Same UUID map |
| Result | Advisory automatic/manual/signed totals; may project negative final total | Reject negative/overflow final money, store frozen rule terms/amounts, post final customer amount |
| Time | Current terms at preview request | Current applicable terms at completion; draft does not reserve them |

Sources: [CommercialRuleResolver.java:23](../../backend/src/main/java/com/halerp/backend/commercial/application/CommercialRuleResolver.java#L23), [CommercialChargeDefinitionService.java:146](../../backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeDefinitionService.java#L146), [CommercialChargeCalculationService.java:11](../../backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeCalculationService.java#L11), [SaleCharge.java:53](../../backend/src/main/java/com/halerp/backend/commercial/domain/SaleCharge.java#L53). Negative informational preview and prior Stage 2 base-ceiling/chip issues retain their original classification. Completed response/detail uses stored charge snapshot code/name/effect/rate/base/amount/signed amount, not recalculated live definitions.

## Cancellation and downstream boundaries

```text
cancelSale(id) → role + sale branch guard → locked sale
  if CANCELLED: conflict, no new effects
  if DRAFT: CANCELLED + DRAFT→CANCELLED audit, no stock/finance
  otherwise COMPLETED:
    retained items → actual allocations → one original SALE movement per allocation
    reject existing SALE_RETURN sources
    append positive SALE_RETURN on each original lot, reference original movement UUID
    CUSTOMER_SALE_REVERSAL = −original receivable, unique original reversal link
    retain totals/charges/items/allocations → save CANCELLED
    settlement flagForCancelledAllocations(actual allocation IDs)
    COMPLETED→CANCELLED audit → one local commit
  no HKS allocation mutation or e-document state check in this local method
```

Evidence: [SaleService.java:285](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L285), [FinancialLedgerService.java:48](../../backend/src/main/java/com/halerp/backend/financial/application/FinancialLedgerService.java#L48). Allocation records are historical consumption evidence, not independently marked reversed; sale status and compensating movements qualify them. Cancellation's positive inventory credit is not evidence of a negative-stock race merely because it lacks the consumption lot lock.

| Boundary | Correct current behavior | Confirmed gap / deferred scope |
| --- | --- | --- |
| Direct consignment sale | Actual consumed lot retains producer/acquisition/branch/unit | No direct producer-loss defect found |
| Transferred consignment sale | Actual destination allocation ID/lot/source ancestry preserved | Stage 4 C1 persists: destination producer null; producer eligibility query has no ancestor fallback |
| Newly calculated producer settlement | Actual lot producer + org/branch + CONSIGNMENT + COMPLETED sale + cutoff + no active claim | Cancelled sale excluded even after an old claim is released |
| Existing confirmed settlement | Sale cancellation locks/flags matching CONFIRMED claim as NEEDS_REVIEW, retains posted amounts | Intentional manual review, not silent automatic payable reversal |
| Existing draft settlement | Claim remains until optional recalculation | C4: confirm posts stored net without checking cancelled sale; broader settlement calculation/payment/UI deferred |
| HKS regulatory reserve/confirm | Reserve rejects already-CANCELLED; confirm locks sale and requires COMPLETED; explicit reverse locks and requires CANCELLED | Local cancel leaves RESERVED/CONFIRMED capacity and history; intentional separate action, coordination question |
| HKS notification admit/dispatch | Confirmed account/physical bindings/mapping checks; separate default-off sale switch; short transactions before network | C3: current sale status absent; cancelled sale's still-confirmed allocation passes. Later post-marker race protocol deferred |
| Invoice issue | Sale-facing issue rejects already-DRAFT/CANCELLED, verifies org/customer identity, registry routes EFATURA/EARSIV | Unlocked precheck is not an atomic per-sale claim; race/retry behavior R4; no automatic sale-content generation |
| Sale cancel with invoice | Local operational cancellation completes its own physical/customer compensation | No existing submission-state guard/cancel; legal coordination policy unresolved; e-Arşiv cancel independent, e-Fatura cancel unsupported in consulted service |

Consignment references: [Lot.java:88](../../backend/src/main/java/com/halerp/backend/inventory/domain/Lot.java#L88), [Lot.java:112](../../backend/src/main/java/com/halerp/backend/inventory/domain/Lot.java#L112), [V40:158](../../backend/src/main/resources/db/migration/V40__hks_phase_1_domain_foundation.sql#L158), [ProducerSettlementLineRepository.java:31](../../backend/src/main/java/com/halerp/backend/settlement/persistence/ProducerSettlementLineRepository.java#L31). Monetary settlement boundary: [ProducerSettlementLine.java:41](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerSettlementLine.java#L41). It uses portion quantity × item unit price; source deliberately separates settlement commission from customer-side commercial rules. Per-portion cents need an explicit reconciliation policy, not an assumed share of sale total.

## Sale-facing integration endpoint contracts

| Path / authority | Immediate sale contract | Desktop / boundary caller |
| --- | --- | --- |
| GET `/api/einvoice/sales/{saleId}/routing-decision`, ORG_ADMIN | Owned sale; VKN else TCKN; current registry/cache membership and alias | `einvoiceApi.routingDecision`; embedded check button |
| POST `/api/einvoice/sales/{saleId}/issue`, ORG_ADMIN | Owned COMPLETED sale, latest active-submission rejection; caller Base64 UBL; fresh route decision; legal counter | `einvoiceApi.issueForSale`; embedded manual XML confirmation |
| GET `/api/einvoice/submissions`, ORG_ADMIN | Current organization submission list | Embedded filters by actual saleId; missing reset/early-error defects C1/C5 |
| POST `/api/einvoice/submissions/{id}/refresh-status`, ORG_ADMIN | Owned submission, independent legal status refresh | Embedded existing document; provider internals deferred |
| POST `/api/einvoice/submissions/{id}/cancel-archive`, ORG_ADMIN | Owned EARSIV submission; independent provider cancellation and persisted result | Embedded successful e-Arşiv cancel; not a local sale cancel |
| POST `/api/hks/accounts/{accountId}/kunye-allocations`, ORG_ADMIN | Owned sale item/account/künye, non-CANCELLED, unit/capacity checks | Regulatory boundary API; no allocation button in normal SaleDetailPage |
| POST `/api/hks/kunye-allocations/{id}/confirm`, ORG_ADMIN | Owned allocation, locked COMPLETED sale, exact physical binding evidence | Regulatory confirmation, separate from sale completion |
| POST `/api/hks/kunye-allocations/{id}/release` or `/reverse`, ORG_ADMIN | Reserve release or confirmed reversal after locked CANCELLED sale | Separate explicit regulatory action; does not reverse local stock/receivable |
| POST `/api/hks/notifications` then `/{id}/approve`, ORG_ADMIN | Sale-source allocation account/CONFIRMED/binding/quantity checks; approved mapping/account | Durable notification boundary; C3 current sale lifecycle omission |
| GET `/api/settlement/branches/{branchId}/eligible-consignment-sales`, ORG_ADMIN | Producer/branch owner/access, actual-lot eligibility query | Existing downstream selection boundary only |
| POST `/api/settlement/branches/{branchId}/producer-settlements`, ORG_ADMIN | Scoped active commission-agent branch; draft computes current eligible allocation claims | Needed to establish retained DRAFT claim in C4; full settlement create review deferred |
| POST `/api/settlement/producer-settlements/{id}/confirm`, ORG_ADMIN | Scoped locked DRAFT header; positive stored amounts → producer ledger | C4 immediate stale-claim consumer; no full settlement audit credit |

HKS current-lifecycle evidence: [HksKunyeAllocationService.java:146](../../backend/src/main/java/com/halerp/backend/hks/application/HksKunyeAllocationService.java#L146), [HksNotificationService.java:222](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java#L222), [HksDispatchTransactions.java:263](../../backend/src/main/java/com/halerp/backend/hks/application/HksDispatchTransactions.java#L263), [HksSubmissionWorker.java:41](../../backend/src/main/java/com/halerp/backend/hks/application/HksSubmissionWorker.java#L41). Invoice boundary evidence: [SaleEInvoiceIssuanceService.java:64](../../backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java#L64), [EInvoiceSubmissionWriter.java:31](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java#L31), [V53:18](../../backend/src/main/resources/db/migration/V53__einvoice_sale_routing_phase_2.sql#L18). None of these calls were executed.

## Detail, export and errors

SaleDetail renders current master labels, immutable item price/line totals, actual lot allocations, stored charge terms and persisted subtotal/charge/final total. Cancelled detail retains those facts and displays reversal context. SalesList shows the same persisted three monetary fields. CSV includes header identity/status, item quantity/unit/price/line totals/notes and aggregate totals; individual charges/allocations are visible on detail but not item CSV rows. PDF captures the rendered internal document through the shared desktop export port, not a backend invoice endpoint. Source lists no separate sale-owned legal document generation/issuance on completion.

ExportMenu reports save/cancel/failure; CSV builder quotes fields and neutralizes formula prefixes; PDF configuration identifies an internal operational document. Master label snapshot requirements and large monetary Number-formatting limits remain questions. Print/export inherits C1's entity identity requirement: even where export itself uses loaded sale ID/number, an old retained document must not be mistaken for the route's new one.

Insufficient stock has a controlled 409 code and scoped product/unit/requested/available metadata; business lifecycle/duplicate/inactive/risk conflicts map to controlled responses. Missing sale is 404, ownership checks enforce existing access policy, and sale tenant-boundary mismatch maps to 400 in the shared handler. Generic integrity responses omit raw SQL rejected-row data; unexpected errors use a support reference. No new sensitive error leakage was established in the inspected sale paths.

## Stop boundary

The review ends at sale-facing handoffs. Financial account/payment/treasury behavior, complete producer settlement recalculation/commission/legal semantics, complete HKS jobs/transport/security, and full e-invoice provider/UBL validation remain later-stage work. Context ranges do not clear those modules from NOT_REVIEWED coverage. See [README.md](README.md) for exact confirmed findings, future risks/questions/minimal corrections and regression scenarios. **No tests or implementation followed these traces.**
