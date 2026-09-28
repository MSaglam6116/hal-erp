# Stage 3 — Receiving and consignment

Snapshot: **develop at `4c356e43d14e35093554b36e650d165703e24445`**. Source inspection only. Stage 0–2 records are unchanged and remain authoritative. No application code changed; no tests, builds, application startup, database/external-service connections, migration execution, commits, merges or pushes occurred.

The two receipt aggregates have sound completion/reversal handoffs within the inspected boundaries. Trader completion includes its producer payable in the same transaction as physical inventory; consignment completion deliberately creates no purchase payable. Five confirmed issues concern cancellation state, consignment form identity, list coverage, unit selection and edits during submission. **No cross-tenant HTTP bypass, duplicate completion, unbalanced receipt reversal or preview/completion arithmetic defect was confirmed.** This is not a full inventory, financial, settlement or HKS review.

## A. Files actually reviewed and coverage

[FILES_REVIEWED.md](FILES_REVIEWED.md) enumerates every new full-file inspection by original review group/batch. [reviewed-files.csv](reviewed-files.csv) is the per-file Stage 3 record with extent, purpose, physical line count and SHA-256. [coverage-checklist.csv](coverage-checklist.csv) overlays Stage 3 on all 1,107 authoritative Stage 0 entries, preserving prior-stage fields. [context-files.csv](context-files.csv) records exact consulted dependency/prior-review ranges without awarding new coverage.

| Coverage measure | Result |
| --- | ---: |
| Newly reviewed files | **44** |
| Backend Java: receiving / consignment | **21 / 15** |
| Backend supporting SQL: V4, V5, V14, V39 | **4** |
| Backend total / desktop total | **40 / 4** |
| Full-file physical source lines, backend / desktop | **1,903 / 721** |
| Full-file physical source lines, total | **2,624** |
| Pending boundary dependency files / consulted lines | **23 / 1,494** |
| Previously reviewed context files / consulted lines | **42 / 2,150** |
| Partial/boundary and prior-review context lines, total | **3,644** |
| Cumulative fully reviewed files | **396** |
| Remaining NOT_REVIEWED files | **711** |

All pending production files in B046–B054 and the receiving desktop files in B179–B183 are now fully reviewed. Three receiving request DTOs and seven receiving desktop files already had Stage 2 coverage; they remain credited to Stage 2. GoodsReceiptController, GoodsReceiptService and ConsignmentReceiptPages previously had only partial Stage 2 consultation; their **293 previously consulted lines** are included in the new 2,624 full-file lines, with no duplicate file credit. Lines include blanks/comments; repeated reads count once per file in this Stage. Context lines exclude these now-full files and exclude mere path/grep discovery.

Mixed migrations V40/V42 retain NOT_REVIEWED because only receiving/consignment-relevant portions were consulted. Small inventory/financial dependencies read in full as text also retain NOT_REVIEWED: their consultation establishes this handoff, not a completed review of their own module. The generic NotesSection and print stylesheet likewise remain pending their broader review.

## B. Goods-receipt workflow trace

The detailed input → API/DTO → authorization → transaction → persistence → response → presentation trace and endpoint mapping are in [FLOW_TRACE.md](FLOW_TRACE.md).

The list is branch filtered and paginated. Draft forms send producer/date/notes, physical line fields, unit costs and selected manual rule IDs; company/organization/number are derived or generated. Create validates active hierarchy, branch TRADER mode, producer/product owner and activity, duplicate product/unit lines, default units and weight relationships. Edit locks the document, repeats owner/branch access checks, requires DRAFT and replaces only draft items/selections.

Completion locks the receipt and branch, requires DRAFT, rechecks hierarchy/master eligibility and unit, requires purchase cost on every line, rounds each quantity × cost to two places HALF_UP and sums. It recalculates rules at the receipt date, creates immutable charge snapshots, creates one PURCHASE lot per receipt item, adds positive GOODS_RECEIPT movements, posts one PRODUCER_PURCHASE for subtotal plus signed commercial adjustments, changes status and audits within one transaction. Downstream failure propagates through the transaction; no separate commit or external call was found in this path.

Draft cancellation posts nothing. Completed reversal locks the document and its lots, rejects any lot with non-receipt movements or changed remaining quantity, verifies original source movements, appends exact negative reversals, deactivates lots and negates the original producer financial movement in the same transaction. It preserves original commercial values and history. The cancellation guard has one terminal-state gap: C1.

## C. Consignment-receipt workflow trace

The list uses the paginated backend but exposes only page zero: C3. The form selects active organization-wide producers/products; it sends physical measurements and no purchase cost or commercial charge selections. Service reads and writes independently require current organization and assigned/administrator branch access. Create/update/complete validate active hierarchy, COMMISSION_AGENT mode and same-organization active masters. Item validation is shared with trader receiving. The unit control contradicts that shared validator: C4.

DRAFT → COMPLETED creates one CONSIGNMENT-origin/CONSIGNMENT-acquisition lot per item and a positive CONSIGNMENT_RECEIPT movement, then records actor/time/status/audit in the same transaction. It intentionally invokes no purchase-payable posting. Later sales consume these lots through the existing branch/unit FIFO allocation ledger; settlement eligibility uses completed-sale allocations filtered by organization, branch, producer and CONSIGNMENT acquisition. That linkage boundary was inspected, not the full sales or settlement implementation.

COMPLETED → REVERSED requires a nonblank reason, locks the lots, requires untouched inventory, appends exact negative source-linked movements and deactivates lots. Actor/time/reason and original items remain. There is no consignment draft cancel endpoint/status/button; this is recorded as a business-rule question, not a defect. Editing non-DRAFT documents and repeated complete/reverse requests are rejected under the receipt lock.

## D. Confirmed defects

### S3-C1 — Low: cancellation converts a reversed trader receipt to CANCELLED

- **File/line/method:** [GoodsReceiptService.java:379](../../backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptService.java#L379), `cancel`, especially 381–392; [GoodsReceipt.java:91](../../backend/src/main/java/com/halerp/backend/receiving/domain/GoodsReceipt.java#L91), `cancel`.
- **Evidence:** The service rejects only COMPLETED and CANCELLED. REVERSED passes those checks and `receipt.cancel()` unconditionally sets CANCELLED. The audit then reports `fromStatus=DRAFT`, even though the record was REVERSED. The UI explicitly offers cancellation only for drafts at [GoodsReceiptDetailPage.tsx:103](../../desktop/src/renderer/features/receiving/GoodsReceiptDetailPage.tsx#L103), and completion/reversal retain distinct historical states.
- **Realistic scenario:** An authorized receiving operator reverses an untouched completed receipt, then a client sends POST `/api/goods-receipts/{id}/cancel` for that same ID. The authorized endpoint accepts it, relabeling a reversed purchase as a cancelled draft and writing an incorrect audit transition.
- **Affected workflow/data:** Trader receipt lifecycle, status-filtered history and audit provenance. Existing inventory/financial reversals remain balanced; this is not a second financial reversal or tenant bypass.
- **Smallest correction:** Require exactly DRAFT before cancellation, and preferably enforce that transition in the aggregate too. Audit the actual validated previous status. No implementation was made.

### S3-C2 — Medium: consignment edit can save stale entity A into route entity B

- **File/line/component:** [ConsignmentReceiptPages.tsx:104](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx#L104), `ConsignmentReceiptFormPage` load effect at 104–116, submission target at [139](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx#L139), render guard at 147.
- **Evidence:** A receipt-ID change sets `loading=true` but does not clear the previously loaded receipt/form or bind them to the new route ID. GET failure only sets an error, then clears loading. Late responses are not cancelled or rejected. Submission uses the current `receiptId`, while its payload comes from whichever form was last loaded. The status gate tests the retained `receipt`, with no `receipt.id === receiptId` check. The edit route uses the same unkeyed component at [App.tsx:85](../../desktop/src/renderer/App.tsx#L85); the outlet is unkeyed at [AppShell.tsx:141](../../desktop/src/renderer/routes/AppShell.tsx#L141).
- **Realistic scenario:** An operator has visited edit pages for two same-branch drafts. Browser/history navigation reuses the edit component from A to B; B's load fails transiently, or an older A response wins. The error and A's retained fields render under B's edit URL. Saving sends A's producer/date/items to PUT B. Valid same-organization references let the backend correctly authorize B and replace B's draft content.
- **Affected workflow/data:** Consignment draft producer, date, notes, items and manual measurements. This is wrong-document mutation within the user's permitted scope, not an IDOR.
- **Smallest correction:** Clear entity/form/error state on route change, ignore superseded load results, and render/enable submit only when the loaded receipt ID equals the route ID. Bind the submit target to that verified loaded entity. A route key can supplement but should not replace identity checks.

### S3-C3 — Low: consignment list silently truncates history at 100 records

- **File/line/component:** [ConsignmentReceiptPages.tsx:52](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx#L52), `ConsignmentReceiptListPage`, request/response at 52–60 and render at 68–76.
- **Evidence:** Every request fixes `page=0,size=100`; only `page.content` is stored. No total count, last-page handling, next page or load-more control is rendered. The backend explicitly caps size at 100 and sorts newest first at [ConsignmentReceiptService.java:149](../../backend/src/main/java/com/halerp/backend/consignment/application/ConsignmentReceiptService.java#L149).
- **Realistic scenario:** A branch has 101 consignment receipts matching a status or unfiltered view. The oldest matching receipt is absent from the ordinary list, with no indication that another page exists. An operator needs its number or a direct URL to recover it through search/navigation.
- **Affected workflow/data:** Consignment list/history discovery; persisted records are not lost.
- **Smallest correction:** Retain backend page metadata and expose paging or load-more, resetting the page when filters change.

### S3-C4 — Low: consignment unit selector offers choices that the server always rejects

- **File/line/component:** [ConsignmentReceiptPages.tsx:153](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx#L153), `ConsignmentReceiptFormPage` unit select; frontend validation at [231](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx#L231).
- **Evidence:** Product selection initially copies `defaultUnit`, but the visible unit control permits every unit in UNITS. Frontend validation checks only a nonempty unit. [ReceivingItemValidator.java:23](../../backend/src/main/java/com/halerp/backend/receiving/application/ReceivingItemValidator.java#L23) requires exact product default-unit equality, and consignment create/update call it at service lines 96/122. Completion rechecks equality too.
- **Realistic scenario:** The operator selects a KG product, then changes the offered unit to CRATE and enters its received crate quantity. The form treats the input as valid, but saving always returns ProductUnitMismatchException. No conversion exists in this flow.
- **Affected workflow/data:** Consignment create/edit input contract; invalid-unit inventory is correctly prevented.
- **Smallest correction:** Show the selected product's unit as fixed, matching trader receiving, or constrain the select to that unit and explain it. Do not add conversion behavior without a business contract.

### S3-C5 — Low: edits made during consignment submission are discarded as saved

- **File/line/component:** [ConsignmentReceiptPages.tsx:135](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx#L135), `ConsignmentReceiptFormPage.submit`, especially 135–142; editable fields/actions at 151–156.
- **Evidence:** The payload is captured before awaiting create/update. `busy` disables only the save button; producer/date/notes/items, remove/add and unit/weight inputs remain editable. On success the handler unconditionally calls `setDirty(false)` and navigates away, irrespective of edits after payload capture. The shared dirty flag is cleared synchronously at [UnsavedChangesContext.tsx:19](../../desktop/src/renderer/shared/UnsavedChangesContext.tsx#L19).
- **Realistic scenario:** After clicking Save on a slow connection, the operator corrects the gross weight or note while “Kaydediliyor…” is visible. The original payload commits, success reports the draft saved and navigation discards the later edit without an unsaved-change prompt.
- **Affected workflow/data:** Consignment draft input and unsaved-change integrity. The server saves the submitted snapshot correctly; there is no duplicate inventory/financial posting.
- **Smallest correction:** Disable form controls and add/remove actions for the submission lifetime, using the synchronous submission guard pattern already present in trader receiving. If continued editing is deliberately supported, retain unsaved differences instead of clearing dirty state/navigating unconditionally.

Confirmed severity totals: **Critical 0, High 0, Medium 1, Low 4**. Prior-stage findings are not counted again.

## E. High-confidence risks requiring later verification

| Risk | Source evidence and bounded implication | Later verification / minimal direction |
| --- | --- | --- |
| S3-R1 / Medium — trader service entrypoints depend on caller authorization | GoodsReceiptService `createFromInboundDraft` 115–150, `findByBranch` 198–201, `search` 220–230, `findById` 234–238, `complete` 242–309 and `cancel` 379–394 lack independent current-user owner/branch checks. `getForUpdate` 397–399 is ID-only. Update and reverse explicitly check access. AuditService.record 55–66 indirectly rejects a foreign organization in mutating paths, but does not validate branch assignment or caller role; it does not protect reads. | Every production caller found is either the guarded GoodsReceiptController or the organization/branch-checked HKS conversion path. No reachable unguarded HTTP caller was found. Stage 1 R1 is strengthened specifically for service reads and same-organization branch/role policy, with cross-organization mutation mitigated by audit rollback. Verify trusted internal contracts; consider narrow receipt/branch guards. Do not invent a SUPER_ADMIN tenant bypass. |
| S3-R2 / Low — list/detail loaders can retain superseded responses | ReceivingListPage 76–105 and consignment list 49–64 lack request generations/cleanup. GoodsReceiptDetailPage 35–55 keeps the old receipt while loading; consignment detail 171–180 has neither entity reset nor loading identity gate. | Overlapping filter/refresh requests or same-component route changes can present stale rows/counts/detail; verify normal navigation and response ordering in future UI checks. Detail mutations use the loaded entity's ID, so they do not reproduce C2's route-ID write mismatch, but stale actions/dialogs can remain available. Clear/gate stale identity and ignore superseded requests. This is separate from prior session-state findings. |
| S3-R3 / Low — concurrent draft edits have no stale-write contract | Receipt repository write locks serialize update/complete/reverse; both receipt aggregates have no version field, and update DTOs contain no expected revision or timestamp. Each update replaces the full draft item set. | Two operators can submit different snapshots sequentially after loading the same draft. Determine whether last-save-wins is intended before calling this a defect. If conflict detection is required, use a small expected-revision/optimistic-concurrency contract. There is no evidence of duplicate completion from this absence. |

Risks are source-backed concerns, not runtime reproductions or confirmed exploits. Unrelated Stage 1/2 risks were not reopened.

## F. Correct protections worth preserving

- **Trusted hierarchy/master ownership:** Neither receipt request accepts organization/company IDs. Branch resolves its company/organization; producer/products must share it and be active. Organization-wide masters are intentionally usable across branches within that organization. Consignment adds service-level current-user/branch validation and organization-filtered repository locks/reads.
- **API authorization:** Every receipt mutation has ORG_ADMIN/MANAGER/RECEIVING role authorization. Trader create/list/search/detail/complete/cancel also have access predicates; update/reverse enforce owner and branch in the service. Consignment ID endpoints use service owner/branch checks. Hidden navigation is not used as an authorization mechanism.
- **Active operation checks:** Both aggregates validate branch/company/organization activity and operating mode on create/update/complete. Both recheck producer/product activity before completion. Historical read/reversal does not demand currently active masters; that preserves the ability to inspect/correct old documents, pending the policy question below.
- **Atomic lifecycle/locking:** Document pessimistic write locks serialize edits and state transitions. Original-lot locks protect reversal against FIFO sale consumers using the same lot locks. Non-DRAFT completion and non-COMPLETED reversal fail; repeated requests do not create second lots or payables.
- **Audit coupling:** AuditService.record requires an existing business transaction, checks the actor's organization and filters metadata through an allowlist. Audit failure rolls back the receipt operation rather than leaving unaudited inventory/payable writes; this indirect organization check does not replace branch/role authorization.
- **Database arbitration:** One lot per receipt item, source/movement uniqueness, unique financial original/reversal references and consignment lifecycle checks backstop application state. These are existing SQL protections, not migrations executed during review.
- **Ledger reversals:** Physical quantity is derived from movements. Reversal validates originals and unchanged balance, appends negative movements and deactivates lots. Trader financial reversal negates the original posted amount instead of recomputing rules/current costs. Original charges/items remain.
- **Commercial fidelity:** Preview and completion share automatic rule selection, manual applicability validation and the same calculator. Completion locks manual definitions, revalidates activity/type/date/owner, deduplicates IDs and freezes per-rule/base/rate/amount/sign snapshots. Overlap means additive stacking in the source, not unexplained “winner” precedence.
- **Submission/number identity:** New forms use persistent per-attempt keys; the backend claim/result shares the business transaction and is scoped by organization, actor, operation including branch, and request key. Body changes with a reused key conflict. Server number fields are rejected; database numbering atomically allocates organization-wide references and protects them on update.
- **Presentation/export precision and safety:** Draft line arithmetic uses BigInt decimal calculations consistent with server BigDecimal/HALF_UP. Receipt DTO enum/field names match desktop contracts. Local export names are sanitized, CSV fields are quoted/formula-neutralized and PDF uses the owner window plus an explicit save dialog. Printouts identify themselves as internal operational documents, not legal e-documents.

## G. UI/backend contract findings

Navigation roles and backend receipt controller roles agree. React receipt routes have tenant/subscription ancestry rather than a per-receiving-role wrapper; a direct route can mount for another tenant role, but data/mutation requests are rejected by backend authorization. This is a presentation mismatch already implied by the foundation architecture, not an authorization bypass or new defect.

Consignment units, missing page metadata consumption and stale edit identity are confirmed C2–C4. The response DTOs agree on lifecycle, owner IDs, items, actor/timestamps/reversal reason, charge names and commercial-rate percentage points. Trader draft costs can be null in the backend (needed by HKS-derived drafts), while the ordinary desktop save form requires a cost; the completion service explicitly rejects missing cost. That different draft-entry behavior is supported by the HKS caller and is not a DTO defect.

Other bounded presentation observations:

- Consignment numeric validators accept up to 16 whole digits while request DTOs cap quantity/weights at 1,000,000; trader forms also accept larger values than their DTO limits. The server remains authoritative and rejects excess values. Align client limits when addressing the forms; no persisted overflow was confirmed.
- Active-only consignment dropdowns omit a previously selected master that became inactive. The retained ID may remain in form state without its label; service update/completion correctly rejects it. Preserve historical labels while requiring replacement for a new operation. This extends the prior stale-selector risk, not a bypass.
- Trader detail mutations target `receipt.id` and trader edit keys the form by `id:updatedAt`, then updates the loaded ID. These reduce the specific wrong-route-write risk found in C2; their loaders still need superseded-response handling under R2.
- Consignment detail says settlement/icmal is “sonraki fazdadır” at [ConsignmentReceiptPages.tsx:210](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx#L210), while a settlement module/eligibility path exists. Receipt completion correctly posts no purchase payable. Reconcile the help text during the later settlement UI review; no additional severity is assigned here.
- Goods receipt detail exports item costs and aggregate commercial totals; consignment exports physical lines. Both use currently loaded master labels, not immutable producer/product name snapshots. Renames therefore affect later presentation/printing; whether historical names must be frozen is a business question.

## H. Inventory and financial handoff findings

| Handoff | Source-backed result | Limit of this Stage |
| --- | --- | --- |
| Trader receipt → lot → inventory | GoodsReceiptService 283–295 constructs one Lot per item; Lot 72–87 copies receipt scope/producer/product/quantity/unit with GOODS_RECEIPT origin and PURCHASE acquisition. Positive source-linked movements match lot quantity. | Other inventory producers and adjustment/transfer reversal policies were not reviewed. |
| Trader receipt → producer payable | Service 269–280 computes per-line rounded purchase subtotal plus signed snapshots; 296–299 sends exactly that payable amount/date/producer/source to FinancialLedgerService. The receipt stores the same numbers at 300. | No double-entry general-ledger journal is invoked here; the inspected accounting handoff is the producer financial/current-account movement. Broader accounting requirements are deferred. |
| Failure/duplicate request | Receipt write lock, unique lot/item and source movements, unique financial source, single outer transaction. Ledger/account upsert participates through default REQUIRED transactions and the same persistence stack. | This is source transaction tracing, not a database fault-injection proof. Zero-cost/zero-payable operations are allowed by the present contract. |
| Trader reversal | Original lots locked; non-receipt activity is forbidden even if net balance later returns to the original quantity. Exact negative inventory movements and original financial amount are linked to their originals; original totals/snapshots retained. | “Never consumed” is stricter than “currently fully in stock” and matches the UI wording. Later treasury/payment reconciliation policy is not reviewed. |
| Consignment receipt → inventory | ConsignmentReceiptService 187–201 creates CONSIGNMENT lots and movements, actor/time/status/audit together. No FinancialLedgerService call exists in this service. | Absence of purchase payable is intentional, confirmed by UI and settlement boundary documentation. |
| Consignment lot → sale/settlement | SaleService 345–367 locks active branch/product/unit lots and allocates using movement balances; 450–457 checks organization/company/branch/product. ProducerSettlementLineRepository 31–49 selects completed sale allocations by organization/branch/producer and CONSIGNMENT acquisition. | Full sales cancellation, consignment transfers, settlement calculations/confirmation and HKS allocations remain future review work. |
| HKS incoming → local receipt draft | Conversion 220–277 uses a scoped locked inbound draft, verifies status/resolution/accepted lines, groups by product and invokes the normal receipt draft services in its transaction. Purchase cost is null until edited. Repeated same-type conversion returns the existing conversion. V42 has per-receipt-table inbound-draft unique indexes. | HKS import/enrichment/network/notification pipelines were not reviewed or invoked. Aggregate request-limit validation and mixed measurement inputs need that later review; no defect is inferred here. |

No missing receipt inventory movement, wrong receipt acquisition type, duplicated charge/payable or uncompensated original amount was confirmed in the inspected direct paths.

## I. Prior-stage follow-up

| Prior issue | Result from actual Stage 3 callers | Status |
| --- | --- | --- |
| Stage 1 R1 — service-entrypoint authorization | Trader receiving illustrates the read and same-organization branch/role gap under S3-R1; its mutations additionally have an indirect actor-organization check through MANDATORY audit. All discovered HTTP controllers are role/scoped, and the only additional production creator is HKS conversion; its scoped lock and `requireBranch` verify access first. Consignment independently checks current organization/branch on all public business paths. | **Strengthened for trader service read/branch/role boundaries, narrowed by audit's cross-organization rollback; locally mitigated for consignment/current HKS caller. No new reachable HTTP IDOR.** |
| Stage 1 R2 — inactive branches and branchScope semantics | Neither receipt module calls `branchScope`; searches take a concrete authorized branch. Create/update/complete validate active hierarchy and mode. Read/reverse use owner/assignment checks without active gates. | **New-operation concern mitigated in these workflows. Sentinel handling not consumed here; historic access policy remains open.** |
| Stage 2 stale master/selector risk S2-R2 | Both services recheck owner/activity/default unit at completion, not just at initial selection. Consignment dropdown state can omit newly inactive saved IDs; previously selected trader metadata can remain stale. | **Persisted eligibility protected; UI freshness remains open.** |
| Stage 2 commercial integration concerns | Receiving uses the same calculator and rule applicability path for preview/completion; manual selections are persisted as IDs and revalidated at completion. Snapshot uniqueness and the receipt lock prevent duplicate charges. Rules are organization-wide; no request company/branch rule selector is trusted. | **Calculation parity verified at this caller. Business questions about stacked rules and negative informational preview remain policy questions.** |
| Stage 2 confirmed C4 / C7 | The invalid persisted-rule chip remains selectable in GoodsReceiptForm 148–152; backend still rejects it. Receiving preview also uses the same 1,000,000,000 base-amount DTO limit noted in Stage 2 C7, whereas receipt completion accepts larger valid subtotal ranges. | **Existing findings extend to this workflow; not counted as new Stage 3 findings.** |

No unrelated Stage 1/2 finding was reopened, changed or implemented.

## J. Unresolved business-rule questions

1. Should users be able to cancel/archive abandoned consignment drafts? The current aggregate has only DRAFT/COMPLETED/REVERSED, with no cancellation capability in controller or UI. No unsupported feature is assumed.
2. Should an inactive branch/company remain readable and reversible for assigned users? Current source allows historic read/reversal but blocks new/create/update/complete operations. Neither behavior is called a defect without policy.
3. Are quantity, net KG and optional unit weight independent measurements, or must KG quantity equal measured net weight? Shared validation checks gross/tare/net relationships only when sufficient inputs exist; there is no documented cross-field conversion contract.
4. Is a zero-cost or zero-net-payable trader receipt acceptable? Current DTO, commercial calculation and financial sign rules allow zero. Negative final payable is rejected, even though informational preview can display a negative calculated total.
5. Are additive overlapping commercial rules and changes between draft/preview/completion acceptable? Source/UI explicitly recalculate at completion and freeze final snapshots; preview is not a reservation. No precedence or frozen-draft guarantee is inferred.
6. Should concurrent draft editors receive a stale-revision conflict rather than last-save-wins? See S3-R3; pessimistic transition locking and stale-form conflict detection solve different problems.
7. Must historical PDF/CSV producer/product labels be snapshots? Existing records preserve IDs and numeric/commercial values but render live master labels.
8. Which downstream HKS association/notification and treasury reconciliation states must block receipt reversal beyond physical consumption? The receipt services themselves do not consult those modules. Resolve this at their stages; do not assume network cancellation is part of the current receipt reversal contract.
9. Should HKS product-grouped input also be validated against ordinary DTO quantity/measurement maximums at the service boundary? Conversion constructs request records directly, so controller Bean Validation is not automatically applied to those aggregate values. This is a later HKS boundary question, not a claim of actual corrupt input.

## K. Minimal corrections, not implemented

Address C2 first: reset and verify consignment entity identity across route loads and submissions. Then restrict trader cancellation to DRAFT (C1), consume consignment page metadata (C3), constrain its unit control to the product unit (C4), and disable mutable form controls while a request is pending (C5). Keep existing transaction/lock/source uniqueness, master eligibility, immutable number/snapshot and original-movement reversal protections intact.

For S3-R1, agree on the trusted internal service boundary before adding narrow owner/branch checks; current guarded callers must remain compatible. R2 can use small request-generation/identity guards. R3 requires a business choice about draft stale-write handling, not a broad rewrite. Retain Stage 2 fixes for invalid manual-rule selection and preview input limits in their existing records.

## L. Regression tests to add later

No tests were executed or added. These are future scenarios, sized around workflow behavior rather than mirroring implementation.

| Target | Meaningful future regression coverage |
| --- | --- |
| C1 lifecycle | DRAFT cancellation succeeds without movements; COMPLETED/CANCELLED/REVERSED cancellation fails and leaves original status, reversal links and audit untouched. |
| C2 route identity | Load edit A, reuse component for edit B; delay/reject/reorder responses. Old fields never become an enabled payload targeting B. Cover B 403/404 and normal same-branch navigation. |
| C3 discovery | More than 100 matching consignments; every page reachable, totals accurate, filters reset page, and no history silently omitted. |
| C4 unit contract | Selecting product copies its unit; incompatible units cannot be chosen/submitted. Direct forged API units are rejected for create, update and completion with no lot/movement creation. |
| C5 pending form | Delay create/update response; controls cannot modify the captured submission, or later edits remain explicitly dirty if supported. Success never discards accepted post-submit edits as saved. |
| Tenant/role scope | Foreign branch, producer/product, same-tenant unassigned branch, wrong tenant role and server-owned number fields. Include actual HKS conversion caller and direct application-service contracts targeted by R1. |
| Master/mode eligibility | Inactive producer/product/hierarchy after draft save; completion rejects atomically. TRADER_ONLY versus COMMISSION_AGENT_ONLY/MIXED mode. Historical reads/reversal follow the agreed policy. |
| Quantities/measurements | Zero/negative quantities, max/precision boundaries, duplicate products, unit mismatch, gross < tare, inconsistent net and optional measurement cases. Assert meaningful controlled errors and no partial writes. |
| Numbering/submission retry | Parallel drafts across same-organization branches and across organizations; no duplicate references, no reused number after reversal. Same idempotency key/payload returns one document; altered payload conflicts; failed transaction leaves a retryable claim. |
| Completion transaction | Parallel/repeated completion creates exactly one lot/item, one source movement/item, one charge/rule and one purchase payable. Inject a financial/audit failure and verify receipt, items, charges, lots and movements roll back together. Consignment creates no purchase payable. |
| Reversal transaction | Untouched lots reverse once with exact negative quantity/original amount; consumed/adjusted/transferred/returned lots follow the “never consumed” rule. Financial reversal failure rolls back physical reversal/deactivation/status. Original values and snapshots remain. |
| Commercial integration | Fixed/percentage ADD/DEDUCT, fractional costs and line HALF_UP rounding, inclusive date edges, automatic overlap stacking, manual owner/type/activity/date validation, rule changes between preview/draft/completion and prior C4/C7 scenarios. |
| Handoff boundary | CONSIGNMENT origin/acquisition/producer survives receiving handoff; FIFO allocations reference these lots; settlement eligibility excludes purchase lots and foreign organization/branch/producer allocations. Full financial/HKS tests belong to later stages. |
| Presentation/export | Superseded searches cannot replace current filters' data; stale detail action dialogs reset. CSV/PDF display loaded record identity, historical status and agreed labels/totals. Exercise long documents visually when runtime review is authorized. |

## Execution record and stop point

Only `docs/review-stage-3/` was added: this report, workflow trace, per-file checklist/ledger, context ledger, metrics and two documentation-only Python helpers. **Application files changed: none. Migrations added/executed: none. Architectural implementation decisions: none.** Coverage is deliberately limited to this Stage; consulted dependencies remain pending their own review.

Commands used were read-only `git status`, `git rev-parse`, `rg`, `type` and Python `read_sources.py`; `generate_record.py` formatted/checked documentation without importing or executing the application. `apply_patch` wrote only the new Stage 3 documentation/helpers. A few read-only searches of nonexistent wrapper/configuration paths or incorrectly quoted patterns failed and were replaced with bounded source reads. No Maven/npm/application/database/network commands were used.

Documentation checks confirm all 1,107 original file identities/batches, preservation of prior ledger fields, all Stage 3 core files fully covered, no credit to context-only dependencies, exact counts and local source-link targets. The checkout remains on the stated develop commit with no tracked application diff.

**Stage 3 is complete. Stop here and await approval for the next Stage; do not implement findings.**
