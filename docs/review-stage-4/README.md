# Stage 4 — Inventory and stock lifecycle

Snapshot: **develop at `4c356e43d14e35093554b36e650d165703e24445`**. Source inspection only. Stage 0–3 documentation and application sources are unchanged. No tests, builds, startup, database/external-service connections, migration execution, commits, merges or pushes occurred.

The inspected inventory writers use signed movement ledgers, transactional posting, pessimistic lot/document locks and source-reference uniqueness. **Six defects were confirmed: four Medium and two Low.** Most materially, transferred consignment lots lose the producer required by settlement eligibility, and outgoing adjustment reversal rejects original consignment lots. Desktop identity and submission issues can also affect the wrong document or discard edits. No reachable cross-tenant HTTP bypass, duplicate completion, overselling race or unbalanced transfer posting was confirmed within this Stage's boundaries. That is a bounded source conclusion, not runtime certification or completion of the sales/settlement/onboarding reviews.

## A. Files actually reviewed

[FILES_REVIEWED.md](FILES_REVIEWED.md) enumerates every full-file inspection by original review group/batch. [reviewed-files.csv](reviewed-files.csv) records each inspection's extent, purpose, physical source lines and SHA-256. [coverage-checklist.csv](coverage-checklist.csv) overlays Stage 4 on all authoritative Stage 0 entries, retaining previous stage fields. [context-files.csv](context-files.csv) records exact consulted ranges without new file credit.

| Measure | Count |
| --- | ---: |
| Newly reviewed production files | **77** |
| Backend Java / inventory SQL | **57 / 3** |
| Backend total / desktop total | **60 / 17** |
| Full-file physical lines, backend / desktop | **1,969 / 1,034** |
| Full-file physical lines, total | **3,003** |
| Pending boundary files / consulted lines | **8 / 330** |
| Previously reviewed context files / consulted lines | **18 / 1,160** |
| Partial/boundary and prior-review context lines, total | **1,490** |
| Cumulative fully reviewed files | **473 / 1,107** |
| Remaining NOT_REVIEWED files | **634** |

All production entries in backend batches B055–B061 and desktop batches B157–B160 were read in full and reviewed. V15–V17 are wholly inventory schema definitions and receive full-file static supporting-source credit, consistent with prior stages. Mixed V25/V40 remain context only. Small sale/settlement dependencies consulted in full as text remain NOT_REVIEWED for their own module review. Previously reviewed files receive no new credit.

The new full-file total includes **409 unique lines** previously consulted partially in Stages 2/3, including inventory lot/movement/repository/schema boundaries and two desktop selector call sites. File discovery alone earns no credit. Physical line counts include comments/blanks; several Java/TSX files are minified into long lines, so counts do not measure logical statements or review effort. Repeated reads count once per file within this Stage; context totals exclude the newly full files.

## B. Inventory architecture and invariants

`Lot` holds physical provenance, tenant hierarchy, product/unit, initial received quantity, acquisition type and lifecycle activity. Available quantity is **not a mutable Lot field**. `InventoryMovement` derives hierarchy/product/unit from its lot; branch, product/unit and lot balances sum signed movements. Adjustment/transfer allocations bind each movement to its immutable operational source. Request DTOs carry product, branches and quantities; services derive organization/company, actor, lot links and server-generated business numbers.

| Invariant | Current source implementation | Limit |
| --- | --- | --- |
| Exact quantities | Java BigDecimal; NUMERIC(19,3); positive request quantity, max 1,000,000 and three fractional digits | Frontend sends quantity strings; Number is used for advisory comparisons. Backend remains authoritative. |
| Movement sign / nonzero | [InventoryMovement.java:74](../../backend/src/main/java/com/halerp/backend/inventory/domain/InventoryMovement.java#L74); final SQL signs in V40:179–185 | Ledger sums do not independently enforce an aggregate nonnegative balance in SQL. Writers must obey locking/allocation rules. |
| Source uniqueness | V4:114–115 `(reference_type,reference_id,movement_type)`; V15:50 adjustment/lot; V17:7,15 transfer item/unit, item/source and destination lot | Each transfer allocation legitimately has one IN and one OUT, plus distinct reversal types. |
| Tenant hierarchy | Adjustment service derives branch organization/company and checks current owner/access; transfer checks both branch owners/access and product organization | Read services depend on controller scope checks: R1. SQL FKs alone are not a complete composite hierarchy guarantee. |
| Availability | Allocation selects active branch/product/unit lots, locks them, sums movements, ignores nonpositive balances and checks the requested total | `active=true` means not invalidated by source reversal, not necessarily positive stock. Exhausted active lots are valid. |
| Atomic posting | Public adjustment/transfer mutations are transactional; audit participates with MANDATORY propagation | Broader writers in later modules are not fully audited here. |
| Provenance preservation | Original allocations/movements are retained; reversal appends compensating types and deactivates created lots | Consignment producer inheritance is broken at transfer creation: C1. |

Migrations were inspected as source, never executed. V15 → V16 → V17 → V25 → V32 → V40 evolution was followed where it affects inventory. V30's organization-scoped numbering supersedes the original global lot-number constraint; V32 already permits BUNCH, so V15's historical five-unit check is not a current unit defect. Later migration searches did not find a replacement of V40's transfer producer constraint.

## C. Lot lifecycle trace

[FLOW_TRACE.md](FLOW_TRACE.md) contains the complete bounded traces, endpoint/API mapping and desktop route/role comparison.

Receiving creates PURCHASE lots with producer and receipt/item links; consignment creates CONSIGNMENT lots with producer and consignment receipt/item links. Those previously reviewed creators post positive source movements within their own completion transactions. Incoming adjustments create PURCHASE adjustment-origin lots with one allocation and positive movement. Transfers create a new destination-company/branch lot for each consumed source portion, with transfer/source-lot links and copied acquisition type; producer is omitted (C1). Opening inventory construction copies its adoption record's quantity/unit/cost; the broader onboarding lifecycle remains deferred.

Ordinary consumption leaves a lot active, even at zero balance. Reversing an untouched creating source deactivates its lot after a compensating movement. There is no standalone inventory endpoint for editing lot quantity, product, unit, activity or FIFO order. Lot detail returns raw cumulative signed-ledger totals, lifecycle activity and source IDs. Product detail lists positive-balance lots in receivedAt/id order. Its repository does not filter activity, but no positive inactive lot was established through the inspected normal reversal paths; this is not promoted into a defect.

## D. Movement and balance trace

`summarizeByBranch` groups movement quantities by product/unit; `summarizeByLot` reports positive entries, absolute negative entries and signed remaining quantity. `summarizeRemainingByLotIds` supplies writers after lot locks. Reversal entries legitimately contribute to totalReceived/totalOutgoing; those values are gross ledger entries, not the original lot's initial receipt quantity.

History queries constrain branch plus optional product/lot/type/reference/time, sort occurredAt/createdAt/id descending and cap pages at 100. Product and lot filters are checked against their branch/product boundaries before querying. Controller guards bind the branch or lot to the current user. Provenance resolution maps receiving/consignment, sale allocations and sale reversals, adjustment allocations, transfer allocations and opening records into source DTOs. History is read-only; no movement edit/delete endpoint was found.

The operation summary uses **Europe/Istanbul business dates**: start inclusive, next-day end exclusive. Opening + periodNet = closing; currentStock sums all dates independently. Each current movement enum has a presentation bucket, including legacy TRANSFER_IN/OUT and consignment/opening/reversal types. SQL aggregates the same signed quantities; DTO/type/badge fields align. Movement drill-down uses desktop-local date conversion, creating the timezone boundary risk R4. Product drill-down drops the summary's explicit branch (C6).

There is no dedicated reconciliation command/repair endpoint in this module. Branch sums, product lots, lot totals, period summary and source history provide read-side reconciliation evidence. A formal persisted discrepancy scan, SQL-wide tenant consistency audit and broader stock writers are later verification questions, not assumed missing required features.

## E. Adjustment workflow trace

The desktop offers ORG_ADMIN/MANAGER incoming, outgoing and waste adjustments. Product selection searches active organization products; unit derives from product. Quantity is a string, reason is required and trimmed, projected stock is explicitly advisory. Editable controls and cancellation are disabled while posting. Create uses a synchronous submission lock plus retry identity, then navigates to the created adjustment detail.

POST `/branches/{branchId}/inventory-adjustments` is role/branch authorized and DTO validated. Service locks the branch, checks current organization/branch access and active organization/company/branch, and checks product owner/activity/default unit. Incoming posting creates a lot/allocation; outgoing/waste locks FIFO lots and allocates no more than positive balance. Allocation, signed movement, adjustment and audit are in one transaction. There is no draft, edit or separate post step: create immediately posts ACTIVE. Detail is independently scoped by service owner/branch checks.

Reverse locks the adjustment and affected lots, permits only ACTIVE, verifies allocation total and exact original source movements, then appends the correct opposite-sign reversal and records REVERSED/audit. Incoming reversal requires one untouched lot with exactly one movement and full remaining quantity. Outgoing reversal restores original allocated lots; consignment-origin validation is erroneous (C2). There is no mutation of original quantities/reasons or physical deletion of posted records. The detail page can target a different route document from its displayed data (C4).

## F. Transfer workflow trace

Create/edit select two accessible branches, date, active products, positive string quantities, product-derived units and optional notes. The UI forbids duplicate product rows and equal branches; the server also enforces distinct branches, same current organization, both access assignments, active hierarchy, product owner/activity/unit and unique product/unit items. Company is derived separately from each branch; same-company restriction is **not** present and the UI explicitly describes same-organization transfers. No company restriction is invented.

Create/update lock the selected branches in UUID order. Update locks the transfer, requires DRAFT and checks access to both existing and replacement branches. Draft item replacement posts no movements. Completion locks the transfer, requires DRAFT, revalidates both branch hierarchies/products, locks source FIFO lots, checks balances and creates one destination lot/allocation for each taken source portion. Each allocation writes equal negative OUT and positive IN quantities. All items, movement flush, COMPLETED status and audit commit together; an exception rolls back the entire operation. No financial-ledger posting or external call is invoked by this inventory path.

Draft cancellation locks the document and transitions only DRAFT → CANCELLED without lots/movements. Reversal permits only COMPLETED, locks source/destination lots in deterministic order, verifies exact original IN/OUT records, allocation-source identity, active destination, exactly one destination movement and full balance. It restores the original source quantities, negates destination quantities, deactivates destination lots and records REVERSED atomically. Any later destination movement blocks reversal even if its net quantity was subsequently restored; the UI describes this conservative rule. A second completion/reversal cannot pass the locked lifecycle check.

Completion does not take the branch locks used by create/update; its stock exclusion is the lot lock. No incorrect stock race is established from that difference. Branch/product status races and all other module writers need their own bounded verification. Transfers do not reserve stock while DRAFT. Date is a document date; posted movements/receivedAt use posting time, which is recorded as a business-date/FIFO policy question.

The explicit producer-preservation check is in [FLOW_TRACE.md](FLOW_TRACE.md). The prior allegation is **confirmed in this snapshot**, not accepted from an earlier audit: acquisition and source-lot ancestry survive, producer does not, and settlement eligibility has no ancestor fallback.

## G. FIFO / allocation boundary trace

[LotRepository.java:34](../../backend/src/main/java/com/halerp/backend/inventory/persistence/LotRepository.java#L34) selects **active, same branch, same product, same unit** lots ordered by receivedAt then id with PESSIMISTIC_WRITE. Writers read signed balances after locking, sum only positive values, reject insufficient quantity, allocate `min(needed,remaining)` across as many lots as needed and assert needed reaches zero. Transfer and sale primitive callers order products by UUID before taking these locks; reversal ordering is product/receivedAt/id.

Only [SaleService.java:345](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L345) allocation, its product ordering and lot boundary helper were consulted. The helper additionally checks organization/company/branch/product. Full sale authorization, transitions, returns, finance and commercial/HKS effects are not reviewed. Transfer/adjustment versus this sale primitive share the same lot locks; overlapping consumers therefore serialize around the stock they inspect. Incoming insertion and other stock writer behavior do not justify claiming every possible concurrency path safe. No runtime race tests were performed.

## H. Confirmed defects

### S4-C1 — Medium: consignment transfer loses the producer required by settlement

- **File/line/class/method:** [Lot.java:112](../../backend/src/main/java/com/halerp/backend/inventory/domain/Lot.java#L112), transfer constructor, especially **117**; called by [StockTransferService.java:12](../../backend/src/main/java/com/halerp/backend/inventory/application/StockTransferService.java#L12), `complete`.
- **Source evidence:** The constructor copies sourceLot and acquisitionType, but never assigns producer. Direct consignment construction assigns producer at Lot:92. The current [V40 constraint:158](../../backend/src/main/resources/db/migration/V40__hks_phase_1_domain_foundation.sql#L158) actually requires `producer_id IS NULL` for every STOCK_TRANSFER lot, irrespective of acquisition. [ProducerSettlementLineRepository.java:36](../../backend/src/main/java/com/halerp/backend/settlement/persistence/ProducerSettlementLineRepository.java#L36) requires destination lot organization, branch, **producer_id = selected producer**, CONSIGNMENT acquisition, completed sale/date and no active claim. It does not walk sourceLot. Both eligibility and draft recalculation invoke that query at [ProducerSettlementService.java:92](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L92) and [271](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L271).
- **Realistic scenario:** Producer P consigns 20 KG at commission-capable branch A. An authorized manager transfers 5 KG to commission-capable branch B in the same organization. The destination retains CONSIGNMENT but has no producer. A later completed sale allocating that destination lot is absent from P's eligible settlement portions at B. Another transfer of that lot retains the loss.
- **Affected data/workflow:** Consignment ownership metadata → transfer → subsequent sale allocation → producer settlement eligibility/proceeds. Physical transfer quantities still balance and source ancestry remains, so this is not claimed as erased history or a direct duplicate payable.
- **Smallest reasonable correction:** Inherit the producer for CONSIGNMENT destination lots and use a **new** Flyway migration to change the origin check accordingly. Existing transfer chains need a scoped ancestry backfill/recovery decision, since copying a null producer from a previously affected transfer is insufficient. Preserve physical origin/source references and acquisition semantics. A Java-only copy is insufficient under the current SQL constraint; do not modify historical migrations.

### S4-C2 — Medium: outgoing adjustment reversal rejects original consignment lots

- **File/line/class/method:** [StockAdjustmentService.java:191](../../backend/src/main/java/com/halerp/backend/inventory/application/StockAdjustmentService.java#L191), `validateRestorationLots`, especially **210–212**, called from `reverse` at 119–120.
- **Source evidence:** FIFO outgoing/waste creation at 238–259 has no origin restriction and can allocate active consignment lots. Restoration explicitly handles GOODS_RECEIPT, OPENING_INVENTORY and STOCK_TRANSFER. Every other origin goes to a stockAdjustment presence/status test. A valid CONSIGNMENT_RECEIPT lot has no stockAdjustment (Lot:88–103; V40:148–152), so it always throws the reversed-stock-entry conflict. [StockAdjustmentDetailPage.tsx:59](../../desktop/src/renderer/features/inventory/StockAdjustmentDetailPage.tsx#L59) describes returning outgoing quantities to those same lots without excluding consignment stock.
- **Realistic scenario:** An operator posts a mistaken 2 KG waste or outgoing adjustment against a completed, active consignment receipt's lot, then immediately reverses it. Exact original movement/allocation checks pass, but the service rejects restoration despite a valid live source receipt. A mixed-origin adjustment also fails as a whole if one allocation has this origin.
- **Affected data/workflow:** Consignment physical stock remains reduced; supported adjustment/waste correction is unavailable. The failed transaction does not post a partial reversal.
- **Smallest reasonable correction:** Add an explicit CONSIGNMENT_RECEIPT source check for a present, appropriately completed/live consignment receipt, and make STOCK_ADJUSTMENT explicit rather than the catch-all. Preserve lot locking, movement identity and parent-state protection.

### S4-C3 — Medium: transfer edit can overwrite route B using retained form A

- **File/line/component:** [StockTransferFormPage.tsx:33](../../desktop/src/renderer/features/inventory/StockTransferFormPage.tsx#L33), load effect; **37** `save`; **43** form gate.
- **Source evidence:** A transferId change does not clear form state, reset ready/immutable or store a verified loaded ID. The effect's `active` flag suppresses obsolete successful results, but ready remains true while the new GET is pending. A failed GET sets an error and ready=true, leaving the old form. Submit targets the current transferId with the retained fields. [App.tsx:99](../../desktop/src/renderer/App.tsx#L99) and the unkeyed [AppShell outlet:141](../../desktop/src/renderer/routes/AppShell.tsx#L141) permit component reuse for edit A → edit B.
- **Realistic scenario:** A manager visits two draft edit URLs using history navigation. B loads slowly or fails transiently after A was loaded. The still-enabled A fields can be saved to PUT B, replacing B's source/destination/date/items/notes. Both documents can be legitimately accessible and DRAFT, so backend authorization/state validation cannot identify the user's wrong-document intent.
- **Affected data/workflow:** Transfer draft editing and subsequent stock destination/quantity when B is completed. This is not cross-tenant IDOR.
- **Smallest reasonable correction:** Reset state/readiness on route change; ignore stale success, failure and finally results; retain a loaded transfer ID and require it equals the route ID before rendering/enabling save. Submit only against that verified entity and reset create-mode state explicitly.

### S4-C4 — Medium: stale adjustment/transfer detail can mutate another route document

- **File/line/components:** [StockTransferDetailPage.tsx:21](../../desktop/src/renderer/features/inventory/StockTransferDetailPage.tsx#L21) `load`, **22** `run`, **24–28** retained-data actions; [StockAdjustmentDetailPage.tsx:27](../../desktop/src/renderer/features/inventory/StockAdjustmentDetailPage.tsx#L27) `load`, **39** `reverse`, **47–52** actions.
- **Source evidence:** Neither loader clears loaded data/action state on route change or rejects superseded responses. Failed loading clears loading, leaving old data displayed/actionable. Transfer mutations use current transferId; adjustment reversal uses current adjustmentId. No loaded-data ID comparison guards either. Both detail routes render unkeyed components at App:95/98. This is one shared failure pattern at two newly reviewed sites.
- **Realistic scenario:** An authorized manager reuses detail A → B through browser history. B's GET fails, or late A data wins. The screen/confirmation describes A; completing/cancelling/reversing a transfer sends POST B. Similarly, a displayed ACTIVE adjustment A can lead to reversing accessible ACTIVE B. If B has the state required by the requested action, its stock changes even though the operator confirmed A.
- **Affected data/workflow:** Wrong-document transfer completion/cancellation/reversal or adjustment reversal, within otherwise valid authorization boundaries.
- **Smallest reasonable correction:** Clear data/dialogs on identity change; reject superseded loads; disable actions until loaded ID equals route ID. Bind confirmed actions to that verified loaded ID and prevent stale action responses from populating another route. Server transition locks must remain.

### S4-C5 — Low: transfer form accepts edits during save and then discards them

- **File/line/component:** [StockTransferFormPage.tsx:37](../../desktop/src/renderer/features/inventory/StockTransferFormPage.tsx#L37), `save`; editable controls **44–46**, action buttons **53**.
- **Source evidence:** Save captures a payload before awaiting create/update. Only the submit button is disabled by busy; branch/date/notes/product/quantity/item controls and the cancel action remain enabled. Success unconditionally clears both dirty states and navigates away. The synchronous submission lock prevents duplicate request submission, but does not freeze captured form input.
- **Realistic scenario:** While an edit save is delayed, the manager changes a destination or quantity. Those changes are accepted visually, but were not in the sent payload. Success clears the dirty flag and navigates, silently losing those later edits.
- **Affected data/workflow:** Transfer draft form integrity; the saved draft contains the original captured payload, not the later displayed input. No extra stock posting is implied.
- **Smallest reasonable correction:** Disable all mutable fields/item actions/cancel while saving, using a disabled fieldset plus selector disabled state, or preserve a post-submit revision as explicitly unsaved. Keep the submission identity and lock.

### S4-C6 — Low: summary product drill-down opens the global branch instead

- **File/line/components:** [InventoryOperationSummaryPage.tsx:65](../../desktop/src/renderer/features/inventory/InventoryOperationSummaryPage.tsx#L65), product link; [InventoryProductDetailPage.tsx:18](../../desktop/src/renderer/features/inventory/InventoryProductDetailPage.tsx#L18), selectedBranch; **32** branch-scoped requests.
- **Source evidence:** The summary supports an explicit applied branch selector at 51–53 independently of selectedBranch. Its product link includes product/unit but omits applied.branchId. Product detail always queries selectedBranch. The summary's separate movement link correctly passes branchId at 73, and movement page resolves that authorized linked branch at 19–20.
- **Realistic scenario:** The global branch is A. A user with A/B access filters the summary to B and clicks a product row. Product detail loads A's balance/lots, or shows no stock if that product has no history at A. The page does label A, so the issue is a broken drill-down, not concealed cross-tenant data.
- **Affected data/workflow:** Summary → inventory product/lot reconciliation and stock investigation.
- **Smallest reasonable correction:** Pass applied branch in the product link and have product detail resolve/check that accessible branch for all requests/presentation, carrying the scope through subsequent lot navigation. Alternatively use an explicit guarded branch-switch-and-navigation action consistently.

## I. High-confidence risks requiring later verification

These are **not confirmed defects** and are counted separately: one Medium, three Low.

| ID / severity | Source evidence and verification boundary | Recommended next check |
| --- | --- | --- |
| S4-R1 / Medium — read service boundary relies on callers | InventoryQueryService:37–48/71–81, InventoryMovementQueryService:54–77 and InventoryOperationSummaryService:34–46 take branch/lot IDs without CurrentUser owner/access checks. Master/lot filter compatibility is validated but caller access is not. Discovered HTTP calls are all guarded in InventoryController:37–105. | Carry forward Stage 1 R1; define trusted internal entrypoints and audit new noncontroller callers when their modules are reviewed. No presently reachable unauthorized HTTP read is asserted. Adjustment/transfer service owner/branch checks mitigate this risk locally. Mutation role checks still live at controllers. |
| S4-R2 / Low — concurrent draft editors can overwrite each other | StockTransferService:10 locks and replaces DRAFT items; StockTransfer:4–7 has no version and request DTO has no expected revision. Two previously loaded editors serialize but the later stale payload still replaces the earlier update. | Extends Stage 3 S3-R3, not a duplicate completion claim. Confirm whether last-save-wins is accepted or stale-save conflict is required; only then choose an expected revision/version. |
| S4-R3 / Low — overlapping inventory loaders can present stale scope/balances | InventoryListPage:23–31 clears rows but has no generation guard; InventoryProductDetailPage:27–44 and LotDetailPage:22–36 similarly accept late results. Movement/summary/transfer list loaders retain data with no generation/identity tag. StockTransferFormPage:34 loads source stock without cancellation and finds displayed stock by product alone at 46. | Later controlled UI verification should delay/reorder requests for different scopes/filters. Keep query results attached to branch/product/unit/filter identity and clear/reset history page when scope changes. AppShell's ordinary global branch switch navigates back to inventory and mitigates some reuse paths; this does not dismiss late same-component requests or the separate confirmed mutation identity issues. |
| S4-R4 / Low — summary/history day boundaries use different timezones | Summary service:19/40–41 uses Europe/Istanbul; InventoryMovementsPage:72–73 turns the linked dates into Instants using the desktop's local timezone. | Verify supported desktop timezone configurations. Outside Istanbul-equivalent offsets, a summary's “Hareketleri Gör” can include/exclude different near-midnight movements. Normalize the shared business-day contract if other local timezones are supported. |

No missing @Version, lack of runtime evidence, foreign-key preference or absence of a database aggregate stock CHECK was itself labeled a concurrency defect. Later onboarding and full sales writers remain to be reviewed; their path discovery receives no coverage credit.

## J. Correct protections worth preserving

- Branch/product organization checks and derived company/organization on new adjustments/transfers; no user-supplied organization/company/lot/producer/acquisition fields override those values. Transfer creation/update requires access to both selected branches and prevents equal branches; completion repeats active hierarchy/product/unit validation.
- FIFO locks shared with the inspected sale allocation primitive, deterministic lot/product ordering, ledger balance rereads, positive availability and exact BigDecimal multi-lot allocation. UI source balances/projected quantities are advisory and do not authorize decrements.
- Pessimistic document transition locks and aggregate DRAFT/COMPLETED/ACTIVE checks; immutable posted item paths and distinct terminal states. Draft cancellation has no physical effect; repeated complete/reverse conflicts without creating more movements.
- Equal transfer IN/OUT quantities, exact original source checks before reversal, lot locks during reversal and untouched-destination restrictions. Reversal appends, rather than deletes/updates, movements; original documents/allocations survive.
- Same-transaction posting and MANDATORY audit. CreateSubmissionService's actor/organization/operation/key/payload scope participates in that transaction; both create UI paths use retry identity. The lack of a required key for other clients does not defeat locked transition checks.
- Signed/nonzero movement validation in both domain and final SQL, positive lot/allocation quantities, allocation/destination uniqueness, branch distinction and organization-scoped server numbering. Historical unit constraints are correctly evolved for BUNCH.
- Role-scoped backend controllers for reads and mutations. Navigation visibility is not relied on as authorization. Error mapping uses 400 for filters, 403 for tenant mismatch, 404 for missing entities and 409 for business conflicts within the consulted mappings.

## K. UI / backend contract findings

The endpoint and route matrices are in [FLOW_TRACE.md](FLOW_TRACE.md). All reviewed inventory API functions have real controller paths; all ten page components have routes (eleven route definitions including create/edit transfer). Read/mutation role sets align with navigation/action visibility. Authenticated tenant routes are subscription-gated; direct navigation by another tenant role does not bypass backend authorization.

DTOs/enums align for six units, all 20 movement types, lot origin/acquisition, adjustment status/types and four transfer states. Optional references are nullable on both sides. Adjustment reason/quantity and transfer branch/product/unit validation ultimately execute at the backend. Forms omit generated numbers from mutation payloads. Server responses include allocation IDs and lot IDs used for provenance links.

Confirmed UI contract failures are C3–C6. Other limitations require business decisions: transfer list checks one involved branch while detail requires both; cross-branch transfer lot links currently need the global selected branch to match the lot; opening-source history has no dedicated “open” path; backend transfer status/date/number filters are not surfaced by its list API wrapper/UI. These behaviors are not declared bugs without an intended access/navigation/filter contract. There is no separate adjustment list endpoint; posted adjustments are discoverable through source-linked movement history.

## L. Prior-stage follow-up

| Prior concern | Stage 4 result | Status |
| --- | --- | --- |
| Stage 1 R1 service authorization | Actual adjustment/transfer public business methods check organization/branch at service level. Inventory read services still rely on scoped controller entrypoints; no additional caller bypass was discovered. Controller role checks remain essential. | **Locally mitigated for mutation ownership; strengthened for read-service boundaries (S4-R1); overall still open.** |
| Stage 1 branch active/scope concern | New adjustments and transfer create/update/complete validate active hierarchy. Reads/reversals use historical owner/access semantics. No inventory service uses branchScope sentinel values. | **New-operation active validation preserved; historical access policy remains open.** |
| Stage 3 S3-R3 concurrent draft edits | Transfer update uses the same serialization-without-stale-revision pattern, while completion/reversal have locked state checks. | **Strengthened for transfer drafts (S4-R2); no confirmed double-completion race.** |
| Stage 3 receiving/consignment inventory handoff | Direct receipt lot constructors preserve producer/product/unit/acquisition; source movement uniqueness and untouched reversal checks align with inventory repositories. Sale/adjustment/transfer movements block original receipt reversal, even after a net restoration. | **Direct handoff supported within inspected boundaries; full sales/onboarding follow later.** |
| Transferred consignment producer allegation | Transfer constructor plus current SQL plus actual settlement query establish the lost producer and exclusion from settlement. | **Confirmed here as S4-C1; direct receipt preservation does not cover subsequent transfer.** |
| Stage 3 consignment form problems | Inventory transfer form/detail have their own identity/pending-edit sites (C3–C5). Prior receipt findings remain unchanged. | **Newly reviewed instances only; prior findings not reopened or implemented.** |

## M. Unresolved business-rule questions

1. Should an assigned user with access to only one participating branch read the transfer's full detail? List includes it for either branch; StockTransferService requires both. AccessControlService.stockTransfer uses OR, but this helper is not used by this controller. Decide read versus mutation scope explicitly before changing it.
2. Are same-organization, cross-company transfers meant to be physically/financially neutral as the UI says? Current inventory source permits them and sets destination company correctly; no intercompany financial workflow is inferred as required.
3. Must a CONSIGNMENT transfer's destination support COMMISSION_AGENT mode? Transfer does not check mode; settlement draft creation does. Use a commission-capable destination in C1's confirmed scenario so this question does not weaken its evidence.
4. Does FIFO age at the destination start at transfer posting time or preserve the original acquisition time? Current destination receivedAt is posting time; sourceLot retains original ancestry. No original-age policy is established here.
5. Is transferDate solely a reference date, or should history/period reporting use it? Current movements use Instant.now at posting. Opening inventory boundary supports business-date posting, but the contracts differ and no defect is inferred from that alone.
6. Should inactive branches/products/producers remain readable/reversible? Stock cleanup/reversal uses historical activity/access policies; producer activity is not checked during physical transfer. Requiring an active producer for moving existing consignment stock needs a custody policy, not an assumed master-selection rule.
7. Is “never subsequently touched” reversal intentionally permanent after a later operation is itself reversed? Current incoming/transfer/receipt reversal counts/types conservatively reject such history, consistently with transfer/incoming UI explanations.
8. Is last-save-wins acceptable for drafts? If not, define stale revision handling narrowly (R2).
9. Which inventory reconciliation discrepancies should be diagnosed by a dedicated UI/report, and should positive-lot lists distinguish inactive positive anomalies explicitly? No normal positive inactive state was confirmed here.
10. Should cross-branch lot links carry an authorized scope rather than require global branch switching, and which opening/transfer filters need intended desktop surfaces? Resolve alongside C6's explicit summary drill-down correction.

## N. Minimal corrections, not implemented

Prioritize C1's consignment ownership/schema compatibility and C3/C4's verified document identity before stock mutations. Add C2's explicit consignment restoration branch while preserving original movement checks. Freeze the transfer form during pending submission (C5), and carry explicit authorized branch scope through summary product drill-down (C6).

Each finding above specifies the smallest correction and affected workflow. No application fix, new migration, data backfill or test was made. Do not broaden these corrections into a financial, sales, HKS or onboarding redesign. R1 requires an agreed trusted service boundary; R2 requires a draft revision policy; R3/R4 can be verified with bounded later UI scenarios before expanding scope.

## O. Regression tests to add later

No tests were run or added. These are future behavior scenarios.

| Target | Future meaningful regression coverage |
| --- | --- |
| C1 consignment provenance | Transfer one/multiple source portions and chained consignments; destination acquisition and producer match, sale allocation is eligible for that producer at the destination and excluded for others. Cover source ancestry recovery and new schema check; purchase transfers stay excluded from consignment settlement. |
| C2 adjustment restoration | Reverse outgoing/waste consuming direct consignment, purchased, opening, incoming-adjustment and transferred lots, including mixed origins. Assert exact restored quantities and preserved provenance; reversed/inactive creating sources reject without partial writes. |
| C3/C4 route identity | Reuse edit/detail A → B with delayed, rejected and reordered loads. No stale form or confirmation can PUT/complete/cancel/reverse B while showing A. Include failed B GET with accessible documents and late mutation responses. |
| C5 pending input | Delay create/update; every mutable transfer field/item action is frozen or later edits stay explicitly dirty. Success must not discard input accepted after payload capture. |
| C6 scoped drill-down | Global A, summary B, product and unit shared or absent at A. Product/lot/history drill-down retains B and checks its access. |
| Tenant/role boundaries | Forged foreign branch/product; same-tenant unassigned branch; equal branches; both old/new branch access on edit; direct detail/reverse IDs; mutation attempts by SALES/RECEIVING/CASHIER. Service-entrypoint expectations follow the R1 decision. |
| Adjustment quantities | Positive min/max/precision, zero/negative/excess decrement, reason trim/length, unit mismatch, inactive hierarchy/product, deterministic multi-lot split. Assert controlled rejection and zero partial allocations/movements. |
| Transfer quantities and transaction | Multi-item/multi-lot conservation, same-org destination company/branch/unit/product, exact allocation sums; inject later item/audit failure and assert all lots/movements/status roll back. No finance movement should be added by the currently neutral inventory contract. |
| Repeated requests | Same create key/payload returns one document; changed payload conflicts; lost-response retry does not post twice. Parallel complete/reverse yields one accepted transition and the exact original/reversal movement count. |
| Concurrent consumers | Later authorized database tests should contend sale primitive versus adjustment/transfer on limited stock, and reversal versus consumption. Confirm locks prevent negative committed balance and lock ordering/retry failures do not create partial state. This Stage did not run such tests. |
| Reversal restrictions | Untouched destination/incoming lots reverse; partial sale, waste, further transfer or adjustment prevents reversal according to agreed policy. Repeated reversal rejects; original quantities/references remain unchanged. |
| Ledger/report parity | Positive and negative movement types, fractional quantities, all six units; branch total equals lot ledger sums under valid invariants; opening + net = closing; currentStock includes later movements; gross incoming/outgoing includes reversals consistently. |
| Time and pagination | Istanbul midnight boundaries, linked history on other supported desktop timezones, tie ordering, page/filter/scope resets, empty last page, no stale results after overlapping loads. Source labels/links and generated references agree with documents. |
| Draft stale edits | Two loaded transfer drafts saved serially/concurrently; enforce the agreed last-save-wins or expected-revision contract without weakening completion locks. |

## Execution record and stop point

Only `docs/review-stage-4/` was added: this report, workflow trace, reviewed-file/context/cumulative ledgers, metrics and documentation-only reader/formatter helpers. **Application files changed: none. Migrations added/executed: none. Architectural implementation decisions: none.** Review recommendations are recorded for later approval.

Commands executed were read-only `git status`, `git rev-parse`, `git diff --stat`, `git diff --check`, `rg`, `type` and Python `read_sources.py`; `generate_record.py` formatted/checked the documentation without importing/executing application code. `apply_patch` wrote new Stage 4 documentation/helpers only. Some bounded reads/searches failed due to nonexistent guessed paths or command quoting; successful checklist-based reads replaced them, and truncated output was reread in smaller ranges. No Maven/npm/test/application/network/database commands were used.

Documentation checks preserve all 1,107 original file/batch identities and prior-stage fields, verify all 77 new full-file records and exact counts, retain context-only dependencies as pending, and verify local source links. The branch/snapshot and absence of tracked source changes were checked.

**Stage 4 is complete. Stop here and await approval for the next Stage. No existing findings have been implemented.**
