# Stage 4 bounded workflow traces

Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`. See [README.md](README.md) for findings, severity, fixes, risks and coverage. All source line references below are physical lines in this snapshot, including long minified lines. These traces do not grant coverage to dependencies consulted only at boundaries.

## Endpoint → frontend contract

Role shorthand: **read** = ORG_ADMIN/MANAGER/SALES/RECEIVING; **write** = ORG_ADMIN/MANAGER. These are backend role requirements, independent of UI visibility. URL prefixes below include `/api`.

| Method/path | Controller / physical line | Frontend inventoryApi function / api.ts line | Authorization / service validation |
| --- | --- | --- | --- |
| GET `/inventory/operation-summary` | InventoryController:37–47 | getOperationSummary:8 | Read + branch guard; dates validated; caller scope relied on by summary service |
| GET `/branches/{branchId}/inventory` | InventoryController:49–52 | getBranchInventory:10 | Read + branch guard; service checks branch exists |
| GET `/lots/{lotId}/inventory` | InventoryController:54–57 | getLotInventory:16 | Read + lot branch-owner guard; service resolves lot |
| GET `/branches/{branchId}/products/{productId}/lots` | InventoryController:59–64 | getProductLots:12 | Read + branch guard; service verifies product's organization matches branch |
| GET `/branches/{branchId}/inventory-movements` | InventoryController:67–81 | getBranchMovements:17 | Read + branch guard; product owner and lot branch filters validated |
| GET `/products/{productId}/inventory-movements?branchId=…` | InventoryController:84–94 | getProductMovements:19 | Read + branch guard; product owner and optional lot branch/product validated |
| GET `/lots/{lotId}/inventory-movements` | InventoryController:97–106 | getLotMovements:21 | Read + lot guard; service derives branch/product from resolved lot |
| POST `/branches/{branchId}/inventory-adjustments` | InventoryAdjustmentController:25–32 | createAdjustment:23 | Write + branch guard, @Valid request, optional Idempotency-Key; service independently checks current owner/branch |
| GET `/inventory-adjustments/{adjustmentId}` | InventoryAdjustmentController:35–38 | getAdjustment:27 | Read; service checks resolved adjustment organization/branch |
| POST `/inventory-adjustments/{adjustmentId}/reverse` | InventoryAdjustmentController:41–44 | reverseAdjustment:29 | Write; service owner/branch check plus ACTIVE/document/lot locks |
| POST `/stock-transfers` | StockTransferController:4 | createTransfer:33 | Write + both request branch guards, @Valid request, optional Idempotency-Key; service checks both owner/access/active hierarchies |
| PUT `/stock-transfers/{id}` | StockTransferController:5 | updateTransfer:34 | Write; service checks old and replacement branch scopes, DRAFT and locks |
| POST `/stock-transfers/{id}/cancel` | StockTransferController:6 | cancelTransfer:36 | Write; service both branch access and DRAFT/document lock |
| POST `/stock-transfers/{id}/complete` | StockTransferController:7 | completeTransfer:35 | Write; service both branch access, active hierarchy/product/unit, DRAFT/document lock and lot locks |
| POST `/stock-transfers/{id}/reverse` | StockTransferController:8 | reverseTransfer:37 | Write; service both branch access, COMPLETED/document lock and source/destination lot locks |
| GET `/stock-transfers/{id}` | StockTransferController:9 | getTransfer:32 | Read; service requires both branches |
| GET `/stock-transfers?branchId=…` | StockTransferController:10 | listTransfers:31 | Read + requested branch guard; service scopes current organization and either involved branch |

Files: [InventoryController.java](../../backend/src/main/java/com/halerp/backend/inventory/api/InventoryController.java), [InventoryAdjustmentController.java](../../backend/src/main/java/com/halerp/backend/inventory/api/InventoryAdjustmentController.java), [StockTransferController.java](../../backend/src/main/java/com/halerp/backend/inventory/api/StockTransferController.java), [api.ts](../../desktop/src/renderer/features/inventory/api.ts).

All 17 endpoint contracts have frontend functions. Transfer list controller additionally supports status/date/number filters that its current desktop wrapper does not expose. All inventory backend production files were reviewed, including unused/helper repository methods, response records and exceptions; method discovery is not substituted for full-file inspection.

## Desktop navigation → route → backend scope

Navigation's `/app/inventory` entry is visible to the same four read roles ([navigation.ts:21](../../desktop/src/renderer/navigation.ts#L21)); InventoryTabs supplies list, movements, transfers and summary. All inventory routes inherit authenticated AppShell and TenantApplicationRoute's account/subscription gate ([App.tsx:75](../../desktop/src/renderer/App.tsx#L75), [181](../../desktop/src/renderer/App.tsx#L181)). Those route ancestors are previously reviewed context. Inventory routes do not independently replace backend role/access enforcement. A hidden button is not an authorization mechanism.

| Route suffix under `/app` / App.tsx line | Page | UI entry/action visibility | Backend path/scope |
| --- | --- | --- | --- |
| inventory / 91 | InventoryListPage | Navigation/read roles; adjustment button write roles | Branch inventory: authorized selected branch |
| inventory/summary / 92 | InventoryOperationSummaryPage | Read roles; InventoryTabs | Summary: explicit authorized applied branch |
| inventory/movements / 93 | InventoryMovementsPage | InventoryTabs and summary links | Authorized linked branch or selected branch |
| inventory/adjustments/new / 94 | NewStockAdjustmentPage | Write roles, otherwise redirect | Authorized selected branch; product same organization/unit |
| inventory/adjustments/:adjustmentId / 95 | StockAdjustmentDetailPage | Source history links; reverse visible for write + ACTIVE | Service resolved entity owner/branch plus write endpoint guard |
| inventory/transfers / 96 | StockTransfersPage | InventoryTabs; new button write roles | Current organization, selected branch on either side |
| inventory/transfers/new / 97 | StockTransferFormPage | Write roles, otherwise redirect | Both selected branches independently authorized |
| inventory/transfers/:transferId / 98 | StockTransferDetailPage | List and source links; actions write + state | Both resolved branches required |
| inventory/transfers/:transferId/edit / 99 | StockTransferFormPage | Write + DRAFT edit link; loaded non-DRAFT blocked | Existing and replacement branches + DRAFT |
| inventory/products/:productId / 100 | InventoryProductDetailPage | Stock list and summary product links | Selected branch and same-org product/unit; C6 drops summary branch |
| inventory/lots/:lotId / 101 | LotDetailPage | Product/history/transfer allocation links | Backend lot owner/access; UI additionally requires selected branch match |

No inventory page/route or API function was orphaned in this scope. Mutation actions have effective backend paths. CASHIER/directly navigated unauthorized routes receive backend denial; SUPER_ADMIN's platform routing/tenant role policy is inherited from Stage 1, not reopened. List-versus-detail transfer access is stricter on detail, not a UI-granted bypass; the intended read scope remains a question.

## 1. Lot creation, availability and upstream boundaries

| Layer | Source trace |
| --- | --- |
| Upstream source/transaction | GoodsReceiptService:241–304 creates receipt lots/movements and producer purchase posting; ConsignmentReceiptService:164–201 creates consignment lots/movements with no purchase payable. These files retain Stage 3 coverage. |
| Domain | Lot:72–103 derives organization/company/branch, producer/product, receipt/item, quantities/units and PURCHASE versus CONSIGNMENT. Adjustment constructor:104–111, transfer:112–119 and opening:120–127 create the other supported origins. |
| Database | V4 lot positive quantity/source-item uniqueness; V15 adjustment origin/allocation; V17 transfer source/destination links; V25 opening origin; V32 unit evolution; V40 acquisition and consignment/source origin conditions. V30 generates/protects organization-scoped numbers. |
| Operational eligibility | LotRepository:34–43 locks active branch/product/unit lots; consumers calculate ledger remaining rather than treating receivedQuantity as remaining. Product eligibility is checked by adjustment/transfer services; producer status is not a physical transfer selector field. |
| Reversal boundary | Receipt reversals require untouched lots; transfer/adjustment creation writes non-receipt movements, so original receipt reversal is blocked. Incoming adjustment/transfer reversal validates original movements and remaining quantity, then deactivates destination/created lots. |
| Read/response | InventoryQueryService:46–67 returns lot hierarchy, nullable source IDs, producer, acquisition, activity and signed-ledger totals. Product lots:71–91 use positive-balance projection and FIFO order. |
| Desktop | InventoryProductDetailPage:27–58 shows selected product/unit balance and positive lots; LotDetailPage:22–46 validates displayed branch, shows provenance/activity/quantities and history. No lot-edit UI/endpoint. |

The non-filtering of active in the positive-lot projection is recorded as a diagnostic/invariant question. The inspected reversal paths deactivate only after bringing the newly created lot to zero, so a selectable positive inactive lot is not asserted as confirmed. Exhausted active lots are expected to be skipped by allocation, not deleted or falsely treated as available.

## 2. Movement history, balance and reconciliation

Input/state → API: InventoryListPage calls branch aggregate once and applies local product search; export uses the displayed filtered rows. Product/lot pages call their inventories plus branch inventory. InventoryMovementsPage:31–48 sends date Instants, optional product/type/lot search and page 25; history section uses product or lot scope. Summary:33–41 sends explicit branch, business dates, search and page 25. All request parameters map to controller contracts.

Authorization/validation → query: InventoryController applies role plus branch/lot checks. Movement query service validates product organization, lot branch/product, ordered date range, normalized reference type/search and clamped page size. InventoryOperationSummaryService converts business dates in Istanbul. Queries group by product/unit and never sum incompatible units. No independently writable balance cache exists.

DTO → presentation: Numeric quantities remain BigDecimal in backend records; desktop accepts JSON number/string and formats them. Movement table displays signs and source paths for goods/consignment receipts, sales, adjustments and transfers. Opening movements resolve a source ID but have no dedicated source link. All enum labels align. Summary columns expose originals and reversals separately and net signed period/current values.

Reconciliation identities for valid ledger data:

- Lot remaining = SUM(all signed lot movement quantities).
- Branch product/unit stock = SUM(all signed branch/product/unit movement quantities).
- Summary openingStock + periodNetMovement = closingStock; currentStock includes movements after a chosen end date.
- Each transfer allocation has OUT = −q at source and IN = +q at destination; reversal restores +q at source and −q at destination.
- Gross totalReceived/totalOutgoing includes positive/negative reversal entries; receivedQuantity on Lot remains the originally created quantity.

These are source formulas, not database measurements. No database connection was made and no persisted reconciliation discrepancy is claimed. Later writers in sales/onboarding must still be assessed in their assigned stages.

## 3. Adjustment create → post → detail → reverse

1. **Desktop input and validation:** NewStockAdjustmentPage:56–62 checks product, finite positive quantity and trimmed reason/length. Default unit comes from active ProductSelector; backend enforces it again. Projected balances are decimal-string calculations from previously reviewed documentMath, consulted only through the caller here. Controls are disabled while busy; create has useSubmissionLock/useCreateSubmission. No client-specified number is sent.
2. **Contract/controller:** CreateStockAdjustmentRequest:9–15 requires product/type/unit, positive quantity ≤1,000,000 with ≤3 decimal digits, nonblank reason ≤500 and notes ≤1000. Controller:25–32 enforces write roles and branch access, then runs optional retry receipt inside its transaction wrapper.
3. **Service/transaction:** StockAdjustmentService:53–87 locks branch and checks current tenant/assignment and active hierarchy; validates active same-org product and default unit. The service trims reason/notes and creates ACTIVE adjustment with current actor. There is no DRAFT state or edit/post endpoint.
4. **Domain/repository writes:** ADJUSTMENT_IN creates one PURCHASE lot/allocation. OUT/WASTE call allocateOutgoing:238–259, taking active lot locks before balances and splitting exact positive quantities. Each allocation produces one signed movement with STOCK_ADJUSTMENT_ALLOCATION source ID. Adjustment, allocations, movements and audit share the transaction. SQL positive quantity/reason and unique allocation/source movement checks backstop service contracts.
5. **Returned DTO/detail:** toResponse:271–280 includes server number, branch/product/unit/type/status/reason/actor and original allocated lot IDs/quantities. Detail GET validates adjustment ownership/branch before loading allocations. Desktop shows the immutable adjustment and offers reverse for write roles and ACTIVE.
6. **Reverse:** Service:98–141 locks adjustment and lots, validates allocation total and exact original movement/lot/reference/sign. Incoming reversal requires its untouched single lot and full original balance. Outgoing reversal uses live source validation, with the consignment-origin gap C2. Appends opposite-sign type under the original allocation source, deactivates incoming lot if applicable and marks REVERSED/audits. Atomic failure leaves original posting intact. Stale route/data mutation is C4.

No reverse reason is required by the current DTO/endpoint; imposing one without an agreed audit policy is not labeled a defect. The original reason and actor remain preserved, and the reversal audit supplies the reversing actor/time.

## 4. Transfer draft → edit → complete → reverse/cancel

1. **Input/state:** StockTransferFormPage:25–35 holds branches/date/notes/items and separately fetches advisory source stock. Accessible branches and active ProductSelector are used; product derives read-only unit. It validates distinct branches, positive quantities, at least one item and duplicate products. Server date/text/max/precision validation is stronger; rejected invalid inputs cannot post stock. Transfer stock selection is by product/unit quantity, with exact lots selected by backend FIFO at completion, not reserved in draft.
2. **API/DTO:** StockTransferRequest requires source/destination/date, safe notes ≤1000 and valid nonempty items. Each item requires product, positive capped three-digit quantity, unit and safe notes ≤1000. Create uses retry identity; update uses the route ID (C3). No organization/company/number/source-lot/destination-lot IDs enter this DTO.
3. **Create/edit service:** scope/lockBranches/validateBranches at StockTransferService:19–23 locks branches in UUID order, rejects same/foreign/inactive hierarchy and checks both access scopes. Product must be active in current organization with requested default unit. create:9 saves DRAFT; update:10 locks parent, requires DRAFT, revalidates old/new access and replaces only draft items. Domain:7 repeats transition checks. Audit belongs to the posting transaction.
4. **Complete:** Service:12 locks parent and rechecks DRAFT, both access scopes, active branches/company/org and active products/unit. Product UUID ordering precedes LotRepository FIFO locks. Balances are read from movement sums, requested available quantity checked, and each take=min(needed,positive balance). It creates destination lot + allocation + matching OUT/IN, flushes movements and marks COMPLETED. Exception/insufficient later item means rollback of earlier items too. Source selection and returned allocations identify both lots precisely.
5. **Constraints/provenance:** V17 item/product/unit, allocation item/source and unique destination lot; V4 source movement/type unique; numeric/positive checks; V40 transfer origin condition requires transfer/source-lot and forbids direct receipt/adjustment/opening refs. C1 concerns economic producer ownership under this condition, not lost physical sourceLot identity.
6. **Detail/list:** Response includes header/status, both branch IDs/names/codes, actor/time/items and lot allocation pairs. Detail requires access to both branches; list scopes current organization and selected branch on either side, pages deterministically at 25 in UI. UI action states match backend transitions, but loaded-data/route identity is not checked (C4), and edits remain enabled during form save (C5).
7. **Cancel:** Only DRAFT; locked parent and both branch access. No lot, allocation or movement is created. Cancelled records remain stored.
8. **Reverse:** Service:13/16 locks parent/source/destination, requires COMPLETED and validates one exact original IN/OUT per allocation. Destination must belong to this transfer/source, be active, have exactly one movement and its original positive balance. Source must be active with live creating source where checked. Appends source OUT_REVERSAL +q and destination IN_REVERSAL −q, deactivates destination and marks REVERSED. Later use or repeated reversal conflicts before another physical effect. Consignment source branch is not explicitly enumerated in validSource, but original consignment reversal cannot deactivate a transferred source because it detects transfer movements; no reachable restoration-to-reversed-consignment failure is confirmed here.

## 5. Explicit transferred CONSIGNMENT preservation check

This check uses current source, not the prior session's allegation. Relevant files: [Lot.java:112](../../backend/src/main/java/com/halerp/backend/inventory/domain/Lot.java#L112), [StockTransferService.java:12](../../backend/src/main/java/com/halerp/backend/inventory/application/StockTransferService.java#L12), [V40:142](../../backend/src/main/resources/db/migration/V40__hks_phase_1_domain_foundation.sql#L142), [ProducerSettlementLineRepository.java:31](../../backend/src/main/java/com/halerp/backend/settlement/persistence/ProducerSettlementLineRepository.java#L31). Only the eligibility/recalculation linkage was consulted in settlement.

| Required fact / linkage | Transfer result | Consequence for the inspected downstream boundary |
| --- | --- | --- |
| Organization | transfer organization, validated same as source/destination hierarchy | Settlement organization filter can match |
| Company / branch | destination company/branch derived from destination | Settlement branch filter and sale allocation boundary can match at the destination |
| Acquisition | source acquisition copied unchanged | CONSIGNMENT test still matches |
| **Producer** | **not assigned; current SQL requires NULL for STOCK_TRANSFER** | **Selected producer filter never matches this transferred lot: C1** |
| Product / unit / quantity | item product/unit and exact allocated portion; validated against source FIFO | Physical future sale can allocate this stock correctly |
| Physical origin | STOCK_TRANSFER, parent transfer and sourceLot retained | Source ancestry remains visible/recoverable |
| Direct consignment receipt/item | null by transfer origin contract | Query does not require these direct links; absence alone is not a separate defect |
| Destination lot ID / future sale allocation | unique new destination per transfer allocation; later SaleItemLotAllocation targets that lot | Eligibility joins the destination, not sourceLot |
| Completed-sale status/date, active settlement claim | properties of future sale/settlement allocation records, not fields copied by transfer | Eligibility enforces these independently; they provide no producer fallback |

**Conclusion:** Every transfer field needed by the inspected settlement eligibility boundary is retained/derivable except producer. A completed consignment sale from the destination lot is excluded from settlement for its real producer even with valid status/date/branch and no active claim. Full pricing, commission, payment and settlement reversal behavior remain pending their later Stage. The smallest producer-copy fix must also change the SQL check and address existing null-producer transfer ancestry.

## 6. FIFO primitive and concurrency boundary

- LotRepository:34–43 has PESSIMISTIC_WRITE with branch/product/unit/activity filter and receivedAt/id tie break. Existing zero-balance active lots are locked but skipped, not consumed. Received quantity is not used as current stock.
- Adjustment:238–259, transfer:12/25 and SaleService:345–367 use signed sums after locking, exact BigDecimal split, insufficient-total checks and zero-needed final assertion.
- SaleService:450–456 additionally checks allocated lot organization/company/branch/product. Only this helper, allocation and product lock ordering (252–263) were consulted; the complete SaleService workflow was not reviewed.
- Transfer header and adjustment reversal locks prevent repeated transition races. SQL uniqueness prevents duplicated source/type movement and destination/allocation records in their intended paths.
- The inspected sale primitive, adjustment and transfer consumer contend on the same lots; reversal also locks affected lots. This is concrete stock concurrency protection, not a runtime race claim.
- Locks serialize stock consumers; they do not reject a stale DRAFT form revision (S4-R2). Create retry receipts and form locks address request identity; normal GET/page async sequencing is a separate UI problem (S4-R3).
- Opening reversal's single boundary line shows a source-lot lock and untouched balance check. Broader import/posting is deliberately deferred; path discovery of ImportChunkService is not inspection or proof of its full locking contract.

No application was executed and no database or external service was contacted to construct these traces.
