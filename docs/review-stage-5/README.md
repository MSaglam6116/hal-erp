# Stage 5 — Sales and sale lifecycle

Source snapshot: **develop at `4c356e43d14e35093554b36e650d165703e24445`**. Stage 0–4 documents and application sources are unchanged. This is source inspection only; no tests, application startup, database/service access or migration execution occurred.

The local completion path consistently posts its final commercial-adjusted total and consumes locked FIFO stock in one transaction. Local cancellation restores original stock quantities and reverses the original customer receivable. Confirmed gaps concern sale-page identity, outbound HKS eligibility and an existing draft settlement after sale cancellation. The transferred-consignment producer defect from Stage 4 is corroborated by the actual sale consumer, without counting it again.

| Coverage / findings | Result |
| --- | ---: |
| Newly reviewed production files | **30** |
| Backend | **27**: 26 sale Java + V7 sales SQL |
| Desktop | **3**: sales list, sale detail, sale status badge |
| Full-file source lines | **1,407**: 1,126 backend + 281 desktop |
| Partial / context lines | **5,180**, excluding new full-file inspections |
| Cumulative fully reviewed files | **503 / 1,107** |
| Remaining NOT_REVIEWED files | **604** |
| New confirmed defects | **4 Medium, 1 Low; 0 High, 0 Critical** |
| Verification risks | **3 Medium, 2 Low** |

## A. Files actually reviewed

[FILES_REVIEWED.md](FILES_REVIEWED.md) enumerates every new full-file inspection by Stage 0 group/batch, with physical line counts. [reviewed-files.csv](reviewed-files.csv) contains those 30 records. [coverage-checklist.csv](coverage-checklist.csv) preserves all prior-stage columns and original file/batch identities, appending Stage 5 state, extent, purpose, line count and SHA-256. [context-files.csv](context-files.csv) separately records inclusive ranges for 85 consulted files: 39 pending boundary dependencies and 46 previously reviewed sources. [metrics.json](metrics.json) supplies machine-readable counts.

All sale Java entries in B062–B066 and desktop sales entries in B208–B211 are now covered cumulatively. Three request DTOs and six sale desktop form/API/type/create/edit files already had full Stage 2 credit; consulting them adds no new files. Of the newly full-file lines, 329 had earlier partial consultation and receive their first full-file credit here. V7 is wholly sale schema plus the sale movement lot requirement, so its complete static inspection receives coverage. Mixed/later financial, HKS, settlement and e-invoice migrations remain pending. Reading a dependency's small complete text at a sale boundary does not mean its whole implementation/module has been reviewed.

Source-line totals include blanks/comments. Counts are unique physical lines per file in this Stage; repeated reads, grep matches and path discovery add no coverage. No file is marked reviewed solely because it was discovered. Prior findings were neither implemented nor rewritten.

## B. Sale architecture and lifecycle

The aggregate consists of Sale → SaleItem → SaleItemLotAllocation. Header organization/company/branch derive from the selected branch. The customer and products are organization-wide master data, validated against that derived organization. Allocations reference actual branch/product/unit lots, not a parallel sale stock balance. Commercial snapshots and manual selections belong to the already-reviewed commercial module. Inventory and customer financial movements are append-only handoffs.

Public states are DRAFT, COMPLETED and CANCELLED. Create/edit change only drafts. Complete requires DRAFT under a pessimistic sale lock; cancel permits draft cancellation or complete-sale compensation and rejects CANCELLED. There is no sale-specific partial return, reopen, delete or separate REVERSED state in the inspected module. Cancellation retains final totals, items, commercial snapshots and historical allocations; status qualifies their current meaning.

Navigation exposes `/app/sales` to ORG_ADMIN, MANAGER and SALES. The four sales routes inherit authenticated tenant/subscription routing. Backend controllers independently enforce those three roles and branch/sale access; PUT additionally obtains scope validation in SaleService.update. Direct navigation by another role is not authorization. No newly confirmed HTTP IDOR or role escalation was established; service reliance on guarded callers remains R1.

The route/API/authorization matrix and exact handoff references are in [FLOW_TRACE.md](FLOW_TRACE.md).

## C. Draft / create / edit trace

SalesListPage searches one selected branch with page size 25, number/status/date/customer filters and server totals. The server clamps size to 1–100, validates date ordering and sorts by saleDate, createdAt and id. Applying a filter resets page. List loaders lack superseded-request protection (R3).

NewSalePage → SaleForm → active organization customer/product selectors captures sale date, notes, product-derived unit, string quantity and unit price, and selected manual rule IDs. UI line arithmetic uses decimal BigInt with HALF_UP rounding to cents. Required fields, positive quantity, nonnegative price and duplicate product/unit checks run before submit. Backend DTOs additionally cap quantity and unit price at 1,000,000 and enforce three/four decimal places respectively. The UI's wider input grammar can reach a controlled validation rejection; it does not enlarge server limits.

POST locks the branch, checks active organization/company/branch, locks the customer, verifies organization/activity/risk, verifies active owned products/default units, calculates rounded line totals/subtotal, inserts the numbered draft/items, validates/replaces manual selections and audits in one transaction. It reserves no inventory and posts no receivable. Forms omit generated identity from payloads; service inserts a null number and obtains the database-generated `STS-…` number. The organization counter is atomic and identity remains immutable on update/cancellation.

PUT locks sale then branch, checks current organization/branch assignment, requires DRAFT, repeats master/risk/unit validation and replaces the complete draft item set. No posted item edit endpoint exists. The sale has no revision/version field and requests carry no expected revision; serial stale draft overwrite is a policy/verification risk (R2), not proof of double posting. EditSalePage keys its form by loaded id/updatedAt, but a failed or superseded route load can keep A's form while submitting to B (C2).

SaleForm freezes mutable inputs during submission, uses a synchronous ref to prevent duplicate submissions and clears dirty state only after success. Create uses per-form retry identity with actor/organization/operation/payload deduplication. Shared link, back, branch and logout guards consult dirty state; a general router/history blocking contract is not inferred from that. Advisory stock/last-price reads do not authorize completion.

## D. Completion trace

[SaleService.complete:212](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L212) locks the sale and branch, requires DRAFT and active hierarchy, locks/reloads the customer and rechecks ownership/activity/risk. Risk blocks when effective today **or on the persisted sale date**, closing the draft-to-completion risk change. WARNING remains advisory. Customer risk updates take the same customer lock. Products are loaded and organization/activity/default-unit checked again; they are not separately pessimistically locked by this method.

Completion verifies saved line totals equal rounded quantity × unit price and verifies their sum equals persisted subtotal. It rejects an existing charge snapshot, resolves effective automatic and selected manual rules, computes signed charges/final nonnegative money, orders items by product UUID string, and locks FIFO lots. It persists immutable charge snapshots, actual-lot allocations, negative SALE movements and the customer receivable, then saves final totals/COMPLETED and audits DRAFT → COMPLETED. All local work shares the transaction. Any exception rolls back the document, inventory, financial posting and audit; no provider network call occurs here.

Repeated completion observes the locked terminal status and rejects. Database item/allocation/source uniqueness is additional defense. There is no demonstrated duplicate-completion or negative-stock defect in this path. Required-key replay applies to creation only; completion/cancellation use lifecycle/source guards rather than returning the previous success response.

## E. Pricing / commercial / financial trace

Implemented arithmetic is:

```text
lineTotal[i] = HALF_UP_2(quantity[i] × unitPrice[i])
subtotal = sum(lineTotal[i]) at scale 2
rule amount = HALF_UP_2(subtotal × rate / 100), or HALF_UP_2(fixed amount)
signed rule amount = +amount for ADD, −amount for DEDUCT
chargeTotal = sum(signed rule amounts) at scale 2
totalAmount = HALF_UP_2(subtotal + chargeTotal), nonnegative, ≤17 integer digits
CUSTOMER_SALE amount = totalAmount
CUSTOMER_SALE_REVERSAL amount = −original CUSTOMER_SALE amount
```

No separate sale/line discount, tax or VAT calculation is implemented in these sale inputs/totals. A DEDUCT commercial rule is the implemented signed reduction. All percentage rules use the same sale subtotal, not a compounding running total. Effective automatic rules are organization/SALE/date filtered with inclusive endpoints; compatible overlapping rules stack. Manual selection validates ownership, SALE applicability, active/manual flags and effective date, and completion locks/revalidates selected definitions. Rule IDs are deduplicated across resolution. No branch/company applicability field or branch-specific precedence is invented.

Preview and completion use the same CommercialRuleResolver automatic query, manual applicability checks and CommercialChargeCalculationService per-rule calculation/sign/rounding. Completion adds locked manual validation, persisted amount verification and final nonnegative/precision checks. Preview is advisory and may display a negative final projection; that documented Stage 2 business question is not relabeled a defect. Automatic terms may change between preview/draft and completion; the detail confirmation explicitly says rules are recalculated. Stage 2 C7 preview ceiling and C4 invalid persisted manual-rule chip remain unchanged.

[FinancialLedgerService:27](../../backend/src/main/java/com/halerp/backend/financial/application/FinancialLedgerService.java#L27) receives exactly the computed final total and checks account organization/party/type, amount precision/sign and source uniqueness. Reversal reads and negates the original movement rather than recomputing from current rules. Sale totals, list/detail totals and CSV summary fields all use the persisted subtotal/chargeTotal/totalAmount. There is no confirmed omitted commercial charge in the customer receivable. Very large wire/presentation decimals remain a verification question; form arithmetic itself avoids floating-point money multiplication.

Settlement gross uses each physical allocation's quantity × original SaleItem.unitPrice, rounded to cents per portion. Sale-level commercial charges are **not** passed into that gross. [ProducerConsignmentSettlement:21](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerConsignmentSettlement.java#L21) explicitly separates settlement commission from SALE/GOODS_RECEIPT commercial definitions, so their omission is not established as a defect. Allocation-level versus sale-line cent reconciliation remains a policy question. HKS's consulted assessment similarly uses its regulatory allocation quantity × line unit price; legal bases are deferred. The e-invoice path accepts operator-produced UBL content and does not generate or reconcile it to sale totals; it cannot be credited with automatic charge/tax parity.

## F. Inventory / FIFO allocation trace

[SaleService.allocateItem:345](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L345) uses the Stage 4 PESSIMISTIC_WRITE lot query filtered by exact branch/product/unit/active and ordered receivedAt then id. It checks each lot's organization/company/branch/product against the sale, rereads signed movement sums after obtaining locks, treats nonpositive balances as unavailable and rejects insufficient total stock. Each taken portion is `min(needed, lotRemaining)` and success requires needed exactly zero. Quantity never converts between units.

Each allocation retains that lot object/ID, uses positive BigDecimal quantity and has one negative SALE movement keyed to allocation ID. Allocation `(saleItem,lot)` and movement `(referenceType,referenceId,movementType)` are unique. Item product ordering and the shared lot locks align with reviewed transfer/adjustment consumption primitives. No product-row lock is claimed merely because product IDs are sorted. Branch/header locks provide additional sale serialization; stock exclusion against transfer/adjustment is the lot lock.

No producer is synthesized or copied by sale allocation. Therefore a transferred CONSIGNMENT destination lot with null producer remains the actual consumed lot and stays unassignable to a producer in the current settlement query. This confirms Stage 4 C1's consumer effect, not a new Stage 5 defect.

## G. Cancellation / reversal trace

[SaleService.cancel:286](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L286) locks the sale. DRAFT cancellation changes status/audit without stock or financial posting. Complete-sale cancellation requires allocations, one original SALE movement per allocation and no existing SALE_RETURN against those original movement IDs. It appends positive returns to the original lots, reverses the original customer movement, preserves totals/snapshots/items/allocations, saves CANCELLED, invokes the settlement hook and records COMPLETED → CANCELLED in one transaction. Repeated cancellation rejects without adding another compensation.

Cancellation takes no additional lot locks; its inventory effect is additive. This alone does not prove overselling: decrements still lock/read the ledger, and sale/source uniqueness serializes repeats. Later contention checks must distinguish conservative insufficient-stock rejection before a credit commits from negative committed stock.

The settlement hook flags existing CONFIRMED claims for manual review, preserving their already-posted payable. It skips DRAFT claims, creating the sequential gap C4. No HKS allocation release/reverse, notification update or e-document state check is called by local cancellation. The explicit HKS manual reversal contract is discussed below; e-document cancellation coordination is an unresolved policy/race boundary, not an assumed automatic provider cancellation requirement.

## H. Consignment / settlement boundary trace

Direct consignment lots retain producer, branch, unit and CONSIGNMENT acquisition. Actual sale allocations keep the consumed lot ID. The eligibility query requires lot organization/branch/producer, CONSIGNMENT acquisition, **COMPLETED sale**, cutoff date and no active settlement claim. A sale already CANCELLED cannot enter a freshly calculated settlement, even if an old claim is released. Returning stock does not delete the original allocation evidence.

Transferred consignment destination lots preserve acquisition/sourceLot ancestry but omit producer, and the current SQL requires producer null for STOCK_TRANSFER. The settlement query has no ancestor fallback. Stage 4 C1 is therefore **strengthened by the real sale path**. This Stage adds no duplicate severity count or unrelated inventory finding.

Existing confirmed settlement claims are flagged NEEDS_REVIEW in the sale cancellation transaction; posted amounts are not silently recomputed or reversed. Existing draft claims remain active until a recalculation, but confirmation currently posts their frozen positive amount without checking current sale status (C4). Settlement eligibility, cancellation-claim handling and this immediate confirmation consumer were inspected; the complete settlement calculation/UI/payment workflow was not.

## I. HKS sale-boundary findings

The two prior allegations were evaluated independently:

| Allegation | Current-source conclusion |
| --- | --- |
| Local cancellation may leave künye allocation occupied | **Confirmed as behavior.** SaleService.cancel has no regulatory hook. RESERVED/CONFIRMED/REQUIRES_REVIEW remain capacity-occupying. Reserved release is an explicit action; confirmed reversal explicitly requires a cancelled sale and is never automatic. Source intentionally separates local sale and regulatory bookkeeping. This fact alone is a policy/operational coordination question, not an extra confirmed defect. |
| Notification/dispatch may omit current sale lifecycle | **Confirmed defect C3.** Creation checks CONFIRMED allocation, account and full bindings; prepare/final dispatch recheck those conditions, but none checks underlying Sale.status. Local cancellation leaves those conditions true, so the queued original can pass after cancellation. |

Preserve the existing protections: reservation rejects an already cancelled sale; confirmation locks the sale and requires COMPLETED; reversal locks the sale and requires CANCELLED; physical HKS binding references actual SaleItemLotAllocation and caps unclaimed quantity. Regulatory state does not itself mutate stock or customer financial records.

Sale-specific dispatch defaults off and is separately checked at claim and final dispatch marker. Thus C3 does not claim current deployment transmits anything. Its dispatch scenario requires deliberate enablement after the outbound contract is verified. Network submission follows short committed database steps and explicitly rejects an active database transaction. Provider/transport/security/legal/rüsum correctness is deferred. Even after a lifecycle gate is corrected, the committed-marker-to-network cancellation window needs an agreed protocol (R5).

A separate draft-edit policy boundary is visible: reserve permits a DRAFT sale item, V46:15 gives every regulatory allocation a noncascading sale-item FK, and released rows remain history. Sale update deletes/recreates all draft items, so an existing reservation, including a released one, prevents that replacement through the FK. The generic integrity handler reports a safe conflict rather than exposing SQL row diagnostics. Whether regulatory reservation must intentionally freeze a draft, or edits must preserve/coordinate item identity, needs an explicit contract (P10); no automatic deletion of regulatory history is recommended and this is not promoted to a confirmed policy defect.

## J. E-invoice sale-boundary findings

The completed sale detail embeds SaleEInvoiceSection. It uses a sale-linked submission list, routing decision and issue endpoints. Backend access is ORG_ADMIN, whereas normal sale visibility includes MANAGER/SALES. The component does not role-gate that lookup; a 403 is currently hidden by C5. This is UI/backend visibility mismatch, not an authorization bypass.

[SaleEInvoiceIssuanceService.issue:64](../../backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java#L64) verifies current organization and requires COMPLETED before issuance. An already CANCELLED/DRAFT sale is rejected at that entrypoint. The customer VKN is preferred, TCKN is fallback; missing identity rejects. Registry membership selects EFATURA with registry alias or EARSIV; default enabled organization account supplies sender context. Routing preview itself is not issuance and does not require COMPLETED. Taxpayer lookups can refresh a 24-hour cache; issuance makes its own routing decision rather than trusting the desktop preview.

An existing latest non-FAILED/non-CANCELLED sale submission rejects a repeat request with conflict; it does not replay the previous success. The sale check and duplicate check are not an atomic per-sale claim. The later writer checks invoice-number uniqueness, and V53 has a nonunique sale index plus tenant trigger, not a one-active-document-per-sale constraint. Concurrent issuance/cancellation timing is R4; no provider execution was attempted to prove it.

Content is caller-supplied Base64 UBL XML/zip, explicitly documented in DTO/UI; no sale-to-UBL generator or sale-total/content reconciliation was found in this boundary. Pending write and final result write are separate from the network call. Local sale cancellation does not check existing e-Fatura/e-Arşiv state or cancel the document; e-Arşiv cancellation is a separate submission action, and this service explicitly does not support e-Fatura cancellation. Whether local cancellation must be blocked, reviewed or coordinated with an issued document needs a business contract. Provider transport/security/error-finality review remains deferred.

The embedded component can retain A's submission when loaded sale props become B (related C1 site), and a first submission-lookup failure suppresses its own error (C5). Its issue state uses a React busy flag rather than the sale's synchronous submission lock; end-to-end request identity is part of R4's verification scope.

## K. Confirmed defects

### S5-C1 — Medium: sale detail actions are not bound to displayed sale identity

- **Exact file/line and component:** [SaleDetailPage.tsx:59](../../desktop/src/renderer/features/sales/SaleDetailPage.tsx#L59), `SaleDetailPage.runAction`; retained entity/load/render at 28, 36–47, 71 and actions at 85–88. Route reuse is supported by [App.tsx:89](../../desktop/src/renderer/App.tsx#L89) and the unkeyed Outlet at AppShell:141.
- **Source evidence:** Route `saleId` targets complete/cancel, while displayed document/status derive from retained `sale`. A route change sets loading without clearing it; loading blocks only when no sale exists. There is no `sale.id === saleId` gate or superseded-response rejection, and confirmations are not reset on identity change.
- **Realistic scenario:** On same-component history/deep-link navigation from accessible draft A to accessible draft B in the same branch, B's GET is delayed/fails, or A's old GET finishes last. A remains displayed. Confirming “complete” or “cancel” posts to B; the server validly changes B and its stock/receivable when its lifecycle permits.
- **Related sale-facing site:** [SaleEInvoiceSection.tsx:37](../../desktop/src/renderer/features/einvoice/SaleEInvoiceSection.tsx#L37) keeps old `submission`, decision and dialogs as `saleId` changes. After parent details successfully become completed B, A's prior invoice remains until lookup completes/fails; refresh/cancel at 66/74 uses A's submission ID. The server validates that invoice's owner, not that it belongs to displayed B. This is the same missing identity binding, recorded as one finding, with boundary-only file coverage.
- **Affected data/workflow:** Completion/cancellation of the wrong sale, corresponding physical/customer ledger effects, and possible cancellation of the wrong e-Arşiv document in the related site. Medium: authorized same-tenant wrong-document mutation; no tenant bypass asserted.
- **Smallest correction:** Clear/gate entity and pending dialogs by route/branch identity; ignore superseded loads; disable actions until matching identity is loaded and use that verified loaded ID. Reset/key the embedded invoice section by sale ID and require `submission.saleId === saleId` for document actions. A key alone does not replace mutation identity checks.

### S5-C2 — Medium: stale sale edit form can overwrite another route's draft

- **Exact file/line and component:** [EditSalePage.tsx:64](../../desktop/src/renderer/features/sales/EditSalePage.tsx#L64), `EditSalePage` onSubmit; load at 23–38 and render guards at 53–62.
- **Source evidence:** Load retains `loaded`; errors/loading replace the form only when `!loaded`. Form payload/branch/key come from loaded A, but PUT uses current route `saleId`. A failed B load clears loading and suppresses the error state because A exists. No loaded-ID equality or request-generation guard exists.
- **Realistic scenario:** A clean loaded draft A is followed by same-route edit navigation to accessible DRAFT B. B load fails transiently; A's form becomes save-enabled again. Editing/saving submits A's customer/date/items/manual IDs to B. All values can be valid owned master data, so service scope/state validation accepts a full replacement of B's draft.
- **Affected data/workflow:** Another sale draft's customer, date, notes, prices, items and manual rules are replaced. This differs from R2's two-editor revision policy: the UI presents the wrong document identity even for one operator.
- **Smallest correction:** Clear loaded/form state on route/scope change, discard old responses, require loaded sale ID equals route ID before rendering/saving, and target the verified loaded ID. Preserve the existing id/updatedAt form key and busy/dirty protections. This previously reviewed Stage 2 file receives context only; this is a new sale-flow finding, not a rewrite of a previous Stage report.

### S5-C3 — Medium: HKS notification can remain eligible after local sale cancellation

- **Exact file/line and method:** [HksDispatchTransactions.java:271](../../backend/src/main/java/com/halerp/backend/hks/application/HksDispatchTransactions.java#L271), `saleSourceNoLongerEligible`; creation counterpart [HksNotificationService.java:231](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java#L231), `source(SALE_KUNYE_ALLOCATION)`.
- **Source evidence:** The helper rejects missing/wrong-account/non-CONFIRMED/under-bound allocation, then returns based on binding quantity at 272–273. It never reads current Sale.status. Prepare:72 and markDispatchStarted:128 use it. SaleService.cancel:285–337 leaves HKS allocation/binding state unchanged. Explicit reverse requires a separately committed local cancellation at HksKunyeAllocationService:180–191. The dispatch helper's own comment at 249–254 states the purpose of blocking an original queued notification when its sale was subsequently cancelled.
- **Realistic scenario:** Complete a sale, confirm a fully bound regulatory allocation and approve its notification. Cancel the local sale; do not yet explicitly reverse the regulatory allocation. With the sale-specific and general write switches deliberately enabled and mappings valid, a later worker prepare/final marker still passes, and HksSubmissionWorker:41–47 calls the gateway for the cancelled sale. No concurrency interleaving is necessary. A new notification source lookup can also accept that retained confirmed allocation.
- **Affected data/workflow:** Original outbound HKS sale notification inconsistent with already reversed local stock/customer receivable. Medium; default-off outbound switch materially limits current exposure, and external delivery is not claimed observed.
- **Smallest correction:** Require a fresh owned underlying sale in COMPLETED state when admitting the sale source and at the final dispatch gate, coordinated with cancellation's sale lock. Route ineligible queued work to existing review handling. Preserve explicit regulatory reversal and network-outside-transaction design; do not automatically represent local reversal as an official HKS cancellation.

### S5-C4 — Medium: a draft settlement can confirm cancelled sale proceeds

- **Exact file/line and method:** [ProducerSettlementService.java:235](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L235), `flagForCancelledAllocations`, and [ProducerSettlementService.java:172](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L172), `confirm`.
- **Source evidence:** Cancellation passes actual allocation IDs at SaleService:330. The hook locks matching settlement headers but immediately skips every non-CONFIRMED settlement. Existing DRAFT lines/totals remain. `confirm`:165–186 neither recalculates eligible allocations nor checks their Sale.status before changing status and posting the stored net payable. Domain confirm:137–148 checks only DRAFT and positive stored gross/net. Eligibility explicitly requires COMPLETED at ProducerSettlementLineRepository:40. V50:123–139/166–182 protects snapshots/tenant scope but supplies no sale-status check on header confirmation.
- **Realistic scenario:** Complete a direct consignment sale with positive price; create a draft settlement with positive net that includes its allocations. Cancel the sale successfully. Without clicking a separate recalculation, confirm that draft settlement through the authorized confirmation endpoint. It posts a producer payable from cancelled sale proceeds and is not marked NEEDS_REVIEW, because the cancellation hook already skipped it while DRAFT.
- **Affected data/workflow:** Sale cancellation → existing settlement claim → new producer payable. A freshly recalculated/new settlement correctly excludes the sale; the defect is the retained draft's immediate confirmation, not all settlement eligibility.
- **Smallest correction:** Before confirming/posting, validate each active claim's current sale eligibility and reject stale claims with a required-recalculation response. Coordinate confirmation/cancellation locking in a documented order to close the corresponding race without introducing a sale/settlement lock inversion. Preserve manual review for already confirmed payables; no automatic producer payment reversal is assumed required.

### S5-C5 — Low: embedded e-document lookup failure hides its error and retry path

- **Exact file/line and component:** [SaleEInvoiceSection.tsx:81](../../desktop/src/renderer/features/einvoice/SaleEInvoiceSection.tsx#L81), `SaleEInvoiceSection`; initial state at 28 and fetch/catch at 37–44.
- **Source evidence:** The initial lookup failure sets `error` but leaves `submission === undefined`. The component returns an empty fragment before reaching its error display at 85. There is no loading failure/retry rendering for this state.
- **Realistic scenario:** An ORG_ADMIN opens a completed sale and the submission-list request fails transiently. The e-document panel disappears with no explanation/retry. A MANAGER/SALES user consistently receives the backend's ORG_ADMIN-only 403 through the same hidden path.
- **Affected workflow:** Sale detail → existing invoice visibility/routing/issuance controls; usability/contract observability only. No issuance or permission bypass follows from it.
- **Smallest correction:** Represent loading and failure separately and show a retry/error state before the early return. Gate admin-only actions/lookup against the existing role policy; do not broaden backend permissions merely to conceal the mismatch.

## L. High-confidence risks requiring later verification

| Risk / severity | Concrete source evidence | Verification / minimal direction |
| --- | --- | --- |
| **S5-R1 / Medium — sale service entrypoints depend on caller authorization** | SaleService.create:103, branch reads/search:185–203, findById:205, complete:212 and cancel:286 lack independent caller branch/role checks. Only update calls requireSaleAccess:463. AuditService.record:55–66 indirectly rolls back foreign-organization mutations but does not enforce branch assignment or role; reads lack that guard. SaleLastPriceService checks organization but relies on the controller for branch assignment/customer authorization. | Production executable SaleService callers discovered are the guarded SaleController; HKS references are lifecycle comments. No additional unguarded HTTP caller was found. Carry Stage 1 R1 forward as trusted service-boundary risk. Preserve controller guards; define narrow service owner/branch expectations for future internal callers without blindly imposing request roles on every trusted helper. |
| **S5-R2 / Low — serialized stale draft overwrite** | Sale has no version; UpdateSaleRequest has no expected revision; update:141–181 locks DRAFT and replaces the full item set. | Extends S3-R3/S4-R2. Two editors' old snapshots can save serially; decide whether last-save-wins is accepted. If conflicts are required, add a narrow expected revision contract. This is distinct from confirmed wrong-route C2 and does not establish duplicate completion. |
| **S5-R3 / Low — stale lists and advisory lookups** | SalesListPage:28–42 accepts responses without generation/cleanup and retains prior rows/counts on failure. EditSalePage:40–48 stock refresh similarly accepts late results. SaleForm last-price/preview effects do reject late effects, but retain advisory values while a replacement request is pending. | Verify reordered filter/refresh/customer/branch requests and pagination after scope changes. Ordinary AppShell branch switching clears remembered state/navigates to the list, mitigating some reuse. Keep displayed result identity tied to its query and label advisory values appropriately. Backend stock/risk/price input checks remain authoritative; detail/edit mutation identity is already C1/C2. |
| **S5-R4 / Medium — e-invoice per-sale claim and cancellation timing are not atomic** | SaleEInvoiceIssuanceService:65–94 performs unlocked sale/status/latest-submission reads, registry work, separate number allocation and writer call. Writer:31–50 checks only invoice number. V53:18 is a nonunique sale index. Local sale cancellation has no submission check. Embedded issue uses state busy without request identity. | Under later authorized controlled persistence/provider-stub tests, check concurrent issue calls, cancellation during registry lookup/pending creation and lost-response retries. Two prechecks can both pass; no runtime duplicate/invalid invoice is claimed here. Establish a short atomic per-sale issue reservation with current lifecycle/repeat identity, then perform network work outside it. Decide which existing document states block or flag local cancellation. |
| **S5-R5 / Medium — downstream cancellation serialization remains incomplete** | Cancellation locks sale then matching settlement headers; eligibility reads COMPLETED without locking the sale. A newly inserted/confirmed claim can race cancellation's claim discovery. HKS final marker commits before network, and local cancellation does not lock/change the HKS allocation/notification. | Verify cancellation versus draft-claim creation/confirmation and the HKS final-marker-to-send window. C3/C4 are sequential source defects, not speculative race findings; correcting their gates does not alone define every concurrent outcome. Agree on lock order/reservation/review protocol without provider calls inside stock transactions. |

No missing lot lock, absence of optimistic versioning or lack of executed tests is by itself classified as a stock/concurrency defect. No full e-invoice provider or settlement financial verification is credited here.

## M. Correct protections worth preserving

- Controller role plus branch/sale guards independently protect normal reads and mutations. Update repeats current-user organization/branch validation. Header scope derives from branch; customer/product/manual-rule references are checked against that owner rather than trusting request organization/company IDs.
- Active hierarchy, customer and product/unit checks repeat at create/update/complete. Customer risk is rechecked under the shared customer lock for today and sale date; blocked customer data in a previously saved draft does not bypass completion.
- Exact BigDecimal/BigInt input arithmetic, per-line cents, signed commercial effects and one final persisted/financial total. Customer reversal negates the original posting, preserving historical rule terms and amounts.
- Pessimistic sale transition lock, DRAFT-only edit/complete and repeated cancellation rejection; no mutation of posted items or deletion of posted sale/allocation history. Source/allocation uniqueness adds protection against duplicate effects.
- Deterministic exact-unit FIFO, locked ledger rereads, positive availability and exact multi-lot quantity conservation. Actual allocation IDs/lot IDs provide inventory, HKS and settlement provenance; UI stock is advisory.
- Local completion/cancellation, financial writes and MANDATORY audit share transactions. Creation retry scope includes actor/organization/operation/key/payload. Existing forms freeze inputs and guard synchronous duplicate submission.
- Existing COMPLETED-only new settlement eligibility and single active claim uniqueness; explicit NEEDS_REVIEW for confirmed settlements after local sale cancellation. Keep these while fixing retained draft confirmation.
- HKS sale confirmation/reversal lock sale lifecycle, immutable physical bindings and default-off outbound switch; committed worker steps precede untransacted network calls. Regulatory bookkeeping is distinct from physical sale posting.
- Already-cancelled/draft sale rejection and current-organization ownership at the sale-facing invoice entrypoint; caller-supplied UBL is disclosed, not presented as automatically generated sale content. Legal invoice identity remains separate from operational sale number.
- Persisted list/detail/export totals, four-decimal unit-price display, quoted/formula-neutralized CSV cells, safe document filenames and an internal-document PDF footer. Operational export is not represented as a legal e-invoice.

## N. UI / backend contract findings

All eight sale API functions have matching controller paths. Four sale routes have their actual list/new/detail/edit components. Existing sale form/type/API files retain prior full-file credit. Auxiliary customer/product/inventory/manual-rule preview APIs have their previously reviewed owning modules; no sale UI action without an effective local backend mutation path was found.

Statuses, six units, allocation references, nullable notes, signed commercial amounts and `ratePercent` fields align across DTOs/types. Unit prices display up to four decimals. Draft list totals intentionally exclude unposted commercial snapshots; the form separately presents an advisory preview and the detail explains allocation/rules happen at completion. Completed/cancelled detail/export use persisted totals and historical allocations, not recalculated current-rule amounts.

C1/C2 are confirmed identity mismatches; C5 is a sale-facing error-state failure. E-document visibility extends to sale roles while its endpoints are admin-only; preserve backend authorization and make the UI contract explicit. UI blocked-risk display reflects the latest retrieved today's risk response; backend additionally checks the chosen transaction date. A backdated sale can therefore receive a legitimate server risk rejection without a today's-risk block banner. No client-only block is credited as enforcement.

The unpaged list endpoint/wrapper has no caller in the inspected sales list, which uses search. This is a legacy capability, not a defect. There is no separate backend sale PDF/print/export endpoint: detail-owned CSV is built from loaded response and PDF captures the rendered internal document. Current customer/product labels are fetched live, while prices/totals/charge names are historical; whether issued operational documents must freeze those master labels needs a business contract. Existing charge/rule controls and advisory lookup limitations are not turned into missing-feature reports.

## O. Prior-stage follow-up

| Prior concern | Stage 5 result | Status |
| --- | --- | --- |
| Stage 1 R1 service boundary | Real SaleController callers are role/scope guarded; update independently checks scope. Other sale public methods and reads rely on callers, with audit owner rollback on mutations only. | **Strengthened specifically as S5-R1; no reachable HTTP bypass confirmed.** |
| Stage 1 branch active/scope semantics | Create/update/complete validate active organization/company/branch. Historical reads/cancellation use controller owner/assignment policy. Sale core does not call branchScope. | **Mitigated for new sale writes; historical access policy and other consumers remain open.** No assignment writer was added to this scope, so Stage 1 R5 is not globally dismissed. |
| Stage 2 commercial preview/application parity | Actual complete uses the same resolver/calculator; selected manual definitions get locked revalidation. Final validation/snapshot checks are deliberately stronger than advisory preview. Customer receivable includes all signed charge snapshots. | **Calculation parity supported within the sale caller.** Prior C4/C7 and negative-preview policy remain unchanged; preview cannot reserve rule terms. |
| Stage 4 FIFO/concurrency | Full sale allocation uses shared exact-unit lot locks, deterministic FIFO, ledger rereads and positive splits. Header lock plus source uniqueness prevents repeated completion effects. Cancellation is additive without extra lot locks. | **Inspected local primitive assumptions corroborated.** Wider downstream races remain R4/R5; no additional negative-stock defect established. |
| Stage 4 C1 transferred consignment producer loss | SaleItemLotAllocation keeps the actual destination lot, and settlement uses that lot's producer without ancestor recovery. | **Confirmed consumer effect / strengthened, not counted as a new defect.** |
| Stage 3 S3-R3 / Stage 4 S4-R2 draft concurrency | Sale uses the same no-expected-revision full replacement pattern. | **Carried into S5-R2, subject to revision policy.** |
| Recurring route-state pattern | Sale detail and previously credited sale edit callers reproduce the retained-entity/current-route write mismatch; invoice subsection retains its own stale identity. | **New sale-flow defects C1/C2; prior documents/findings untouched.** |

## P. Unresolved business-rule questions

1. Must a local sale cancellation be blocked or reviewed when an e-Fatura/e-Arşiv submission is pending, accepted or successful? Which actor performs the independent legal cancellation, and how should uncertain provider outcomes appear? Source currently has separate operations; no automatic legal reversal is assumed.
2. What operator-visible coordination is required for reserved/confirmed HKS quantities after local cancellation? Explicit release/reverse is supported and intentionally separate; decide prompts/review requirements and the post-marker cancellation protocol before outbound sale dispatch is enabled.
3. Should settlement draft confirmation validate existing claims and require explicit recalculation, or recalculate automatically with operator approval of changed totals? C4 requires preventing stale posting either way; confirmed settlements should retain the current review/history contract.
4. How should allocation rounding reconcile to a sale line across multiple lots/producers? For quantity 1 at unit price 0.01 split into 0.5 + 0.5, the sale rounds to 0.01 while two independently rounded settlement portions sum to 0.02. Source defines portion-rounded gross; no agreed cent-apportionment rule was established, so this is a policy question for the settlement Stage, not a new arithmetic defect here.
5. Do any SALE commercial ADD/DEDUCT charges economically belong to a consignment producer? Current settlement source explicitly separates them and snapshots gross unit-price proceeds; define any exception before allocating customer-side charges into producer payables.
6. Is last-save-wins acceptable for drafts? What master/rule eligibility snapshot should be guaranteed against concurrent deactivation at the precise completion boundary? Locks protect customer risk and stock; product/automatic-rule terms are sampled at completion rather than reserved in a draft.
7. What is the supported monetary wire/presentation ceiling? Form computation is decimal-exact, but JSON number decoding and Number-based formatters can lose cents at unusually large valid totals. Define and verify the decimal serialization/presentation contract before changing common types.
8. Must internal sale exports freeze customer/product names, show every charge individually in CSV, or allow e-document history to remain visible after local cancellation? Current behavior is live master labels, aggregate commercial CSV total, and completed-only invoice section. No documented mandatory alternative was found.
9. Should UI risk blocking include transaction-date windows, and should optional admin-only invoice functionality be explicitly described to other sale roles? Backend enforcement already handles both date/risk and role authority.
10. Are DRAFT sales intentionally no longer editable after any HKS reservation, even after its explicit release? [V46:15](../../backend/src/main/resources/db/migration/V46__hks_phase_5c_kunye_allocation.sql#L15), retained allocation identity and the full item replacement currently enforce that outcome without a specific preflight explanation. Decide whether to restrict reservation timing, explain a frozen draft, or preserve coordinated item identity before changing history or scope.

## Q. Minimal corrections, not implemented

Prioritize verified document identity gates/reset/response generation in C1/C2. Add the narrow current-sale lifecycle check at HKS source admission and dispatch (C3), preserving its kill switch and separate reversal semantics. Reject stale cancelled-sale draft claims before settlement posting (C4), with an agreed lock order. Render invoice lookup failure/retry and align embedded visibility to existing endpoint roles (C5).

Do not silently reinterpret customer commercial terms as producer commission or legal invoice/HKS charges. Do not weaken FIFO/source/audit protections while adding lifecycle checks. Resolve R2's draft revision policy and R4/R5's short reservation/coordination contracts before choosing concurrency changes. Stage 4 C1 retains its prior producer/schema correction; this Stage adds consumer evidence, not an implementation or backfill.

## R. Regression tests to add later

No tests were executed or added. These are future behavior scenarios, with database/provider stubs only after authorization in a later task.

| Target | Meaningful regression scenarios |
| --- | --- |
| C1 / C2 route identity | Reuse detail/edit A → B with delayed, failed and reordered loads, retained confirmation and late mutation response. No action can complete/cancel/update a different sale from displayed verified identity. B-load failure must not revive A's form against B. Include embedded A invoice → completed B with failed lookup; archive cancellation must target only B's verified submission. |
| C3 HKS lifecycle / draft linkage | Complete/confirm/bind/queue, cancel local sale before prepare and before final marker without regulatory reversal; creation/dispatch rejects current CANCELLED state. Keep current reversed-allocation, account/mapping/binding rejection and default-off sale switch checks. Separately exercise the agreed marker/network cancellation protocol and DRAFT edit with reserved/released historical allocation under the P10 decision. |
| C4 cancellation claims | Completed direct consignment sale → DRAFT settlement → sale cancel → confirm without recalculation must reject without producer posting. Recalculation excludes the allocation. Confirmed settlement → sale cancel flags review and preserves posted history. Fresh/released-claim selection still requires COMPLETED sale. |
| C5 invoice error / role | Initial submission-list outage renders visible error/retry; successful retry restores the section. MANAGER/SALES do not see unusable admin-only actions or silently trigger their protected lookup. Existing admin issue/refresh/archive paths remain usable. |
| Pricing / commercial / financial | Fractional quantity and four-decimal price; per-line HALF_UP ties; multi-item subtotal; fixed/percentage ADD/DEDUCT stacking; inclusive date boundaries; automatic/manual deduplication and foreign/inactive/expired manual rules. Assert exact snapshot sum = persisted total = CUSTOMER_SALE, including zero-priced sale and excessive-deduction rejection. Preserve original amount under later rule changes and cancellation. |
| Preview parity / prior findings | Same valid base/date/rules yields same per-rule signed rounded amounts in preview and completion. Cover prior Stage 2 large-base ceiling and invalid persisted chip after its later authorized correction. Informational negative projection behavior follows the agreed policy. |
| Ownership / role / risk | Forged foreign customer/product/manual/branch IDs; same-tenant unassigned branch; inactive hierarchy/customer/product; wrong unit; blocked today and on backdated sale date; risk changed after draft; WARNING allowed. Direct HTTP roles reject independently of navigation. Service-boundary tests follow the R1 decision. |
| Completion / transaction | Multiple products/lots, exact units/FIFO ties, remaining balance, partial availability, zero/negative/excess quantities, inactive lots. Inject failure after a later item, financial posting or audit; assert no partial allocations/movements/totals/status. Parallel/repeated complete creates one final local posting. |
| Shared stock contention | Sales versus transfer/adjustment on scarce lots; opposing multi-product order and fractional splits. Confirm deterministic shared locks prevent negative committed stock. Cancellation adds exact original quantities and preserves provenance; inspect additive-credit timing without conflating conservative rejection with corruption. |
| Cancellation / repeat | Draft cancels with no stock/receivable; completed sale returns each original allocation and negates original ledger movement once; repeated cancellation conflicts. Totals/snapshots/allocations survive. Existing downstream references use agreed legal/regulatory/settlement policy. |
| Consignment / Stage 4 C1 | Direct lots retain producer and settlement eligibility at actual branch; transferred/chained destination lots retain actual allocation identity. After the separately approved C1 correction, producer recovery and schema agree; purchased portions remain excluded. Allocate-rounding reconciliation follows an explicit producer policy. |
| E-invoice boundary | DRAFT/already-CANCELLED issue rejects; current org/customer identity/registry route correct; missing identity rejects. Sequential duplicate gives controlled conflict or agreed replay; concurrent issue/lost-response/cancel-during-check scenarios produce one agreed reservation/outcome. Provider work stays outside critical inventory transactions; UBL generation/reconciliation is separately scoped. |
| UI state / precision / export | Freeze fields while saving, duplicate clicks/keyboard submission, dirty-state guard/cancel/success behavior, query generation/pagination/filter reset, advisory lookup refresh. Assert persisted list/detail/CSV totals and four-decimal price; large decimal wire/formatter boundaries; master label/history policy and internal PDF identity. |
| Draft / downstream races | Two editors enforce the accepted revision policy. Cancellation versus settlement claim insertion/confirmation and HKS/e-invoice readiness uses the accepted locking/reservation/review contract and never silently posts stale proceeds. These require later controlled concurrency tests; none ran here. |

## Execution record and stop point

Only `docs/review-stage-5/` was added: this report, workflow trace, reviewed/context/cumulative ledgers, metrics, and documentation-only reader/formatter helpers. **Application code changed: none. Migrations added/executed: none. Architectural implementation decisions: none.** Recommendations are recorded for later approval.

Commands executed: read-only `git status --short --branch`, `git rev-parse HEAD`, `git diff --stat`, `git diff --check`, `rg`, `type`, and the Stage 5 Python source reader. The Stage 5 generator writes/checks documentation only and does not import/run application code. `apply_patch` writes only new Stage 5 documentation/helpers. Some guessed paths/ranges/search quoting failed and were replaced by successful inventory-based reads; truncated source output was reread in bounded ranges. No Maven/npm/test/build/startup/network/database/migration commands were used.

Documentation checks verify all 1,107 original identities/batches, untouched prior ledger fields, 30 new full inspections, unchanged pending state for boundary dependencies, sale directory/checklist completeness, exact counts and source links. Branch/snapshot and absence of tracked application changes were checked.

**Stage 5 is complete. Stop and await approval for the next Stage. No existing or new finding has been implemented.**
