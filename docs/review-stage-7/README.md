# Stage 7 — Producer consignment settlement

Source snapshot: **develop at `4c356e43d14e35093554b36e650d165703e24445`**. Stage 0–6 inventories, ledgers and findings are authoritative and unchanged. This review inspected text only. No application code was changed, no tests/builds/application/migrations were run, and no database or external service was contacted. Stage 8 has not begun.

**Six new confirmed defects: two Medium and four Low; no High or Critical findings.** The NEEDS_REVIEW reversal allegation is **CONFIRMED**, with safe transaction rollback rather than partial financial posting. Stage 4 C1, Stage 5 C4 and Stage 6 C1/C2 are followed through here without being counted again. Portion-level cent divergence is possible, but its required reconciliation rule remains a business question.

## A. Files actually reviewed

All pending settlement production files in **B075–B078 and B212–B214**, plus the entire settlement migration V50, received full-file inspection. [FILES_REVIEWED.md](FILES_REVIEWED.md) names every file; [reviewed-files.csv](reviewed-files.csv) records extent, purpose, line count and SHA-256. [context-files.csv](context-files.csv) records exact inclusive ranges consulted in dependencies without new full-file credit. [coverage-checklist.csv](coverage-checklist.csv) preserves all 1,107 Stage 0 identities and Stage 1–6 fields, then adds Stage 7 columns.

| Coverage measure | Result |
| --- | ---: |
| Newly reviewed production files | 25 |
| Backend | 22: 21 Java + V50 SQL |
| Desktop | 3: API client, types, combined list/new/detail pages |
| Full-file physical source lines | 1,665: backend 1,313; desktop 352 |
| Partial/context physical source lines | 808: prior-reviewed sources 745; pending boundary sources 63 |
| Previously consulted lines in now-full files | 549; included in the 1,665, not additional coverage |
| Cumulative fully reviewed files | 619 / 1,107 |
| Remaining NOT_REVIEWED | 488 |

Exact partial/context totals and prior partial overlap are in [metrics.json](metrics.json) and FILES_REVIEWED.md. Context includes only settlement-facing sale/inventory/financial/report/security/audit/organization/UI contracts and V40/V52 snippets. Audit, reporting and mixed V40/V52 files remain pending. Supporting business documentation adds 54 lines, separately counted and with no production credit. Discovery/search hits, rereads and prior report reads are not credited as source inspection.

## B. Settlement architecture and lifecycle

The module is a local producer payable calculation over **existing physical SaleItemLotAllocation records**, not a second stock allocator. A header belongs to one organization/company/branch/producer and carries an organization-unique generated ICM number. Lines claim complete allocation records and freeze quantity, four-decimal unit price and two-decimal gross. Manual commission and positive deductions produce net payable; confirmation posts one producer current-account movement. It does not pay the producer or perform an HKS legal deduction/payment.

All eleven HTTP endpoints require ORG_ADMIN at [ProducerSettlementController:22](../../backend/src/main/java/com/halerp/backend/settlement/api/ProducerSettlementController.java#L22). Public service reads/mutations independently check current organization and branch access; locked header queries include organization. New drafts also validate active hierarchy, owned active producer and COMMISSION_AGENT branch mode ([service:98](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L98), 309–349). A supplied allocation UUID is not accepted by the draft API: the server discovers allocations itself. Deduction removal scopes its UUID to the locked settlement. No cross-tenant HTTP access was established in these paths.

| State | Calculation/claims | Allowed application actions | Financial state |
| --- | --- | --- | --- |
| DRAFT | Inputs/lines can be replaced; claims active | Update inputs, recalculate, add/remove deductions, confirm | No settlement movement |
| CONFIRMED | Amounts/line snapshots frozen; claims active | Repeat confirm is a no-op; reverse; cancellation hook can flag review | One positive PRODUCER_SETTLEMENT |
| NEEDS_REVIEW | Confirmed historical amounts/claims retained | Reverse advertised; no update/recalculate/confirm/resolve action | Original payable remains; reversal currently fails C1 |
| REVERSED | Original header/line amounts retained; claims inactive | Repeat reverse is a no-op | Exact negative compensation |

Header locks serialize local settlement mutations. `@Version` is present, but no client expected-version contract exists. See [FLOW_TRACE.md](FLOW_TRACE.md) for endpoint/UI mapping and lock order.

## C. Eligibility trace

[ProducerSettlementLineRepository:31](../../backend/src/main/java/com/halerp/backend/settlement/persistence/ProducerSettlementLineRepository.java#L31) joins allocation → sale item → sale and allocation → **actual consumed lot**. The predicates are:

| Requirement | Source enforcement |
| --- | --- |
| Current organization | `l.organization_id = :organizationId`, supplied from CurrentUser |
| Selected branch | `l.branch_id = :branchId`, following service branch ownership/access check |
| Selected producer | `l.producer_id = :producerId`; producer loaded by current organization and active flag |
| Consignment acquisition | `l.acquisition_type = 'CONSIGNMENT'` |
| Current completed sale | `s.status = 'COMPLETED'` |
| Cutoff inclusive | `s.sale_date <= :cutoffDate` using LocalDate |
| Unclaimed portion | No active producer_settlement_line for the allocation UUID |
| Actual lot identity | `l.id = sila.lot_id`; no receipt/product-total substitution |

The quantity is the entire immutable allocation, not residual lot balance or a partial unclaimed decimal. A unique active claim prevents another active settlement from claiming that allocation. The predicate uses lot organization/branch rather than duplicating sale scope; the inspected [SaleService:450](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L450) verifies sale/lot organization, company, branch and product during allocation. The V50 line-insert trigger additionally checks allocation-sale organization against the settlement organization. SQL does not independently assert producer/branch/acquisition/current sale status at confirmation.

The ID query orders by sale date and allocation UUID. Subsequent `findAllByIdIn` has no explicit ordering, so returned line order is not guaranteed to preserve that order. Arithmetic does not depend on ordering; this is not a FIFO defect because settlement never consumes inventory.

Reversal deliberately deactivates claims. A previously claimed **still-COMPLETED** allocation becomes eligible again; a CANCELLED sale remains excluded regardless of claim release. This matches [ProducerSettlementStatus](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerSettlementStatus.java#L1), not accidental claim reactivation. The original settlement history and reversal movement remain.

## D. Draft creation and recalculation

The producer current-account link opens the settlement history route. The new form uses the route producer, global selected branch and cutoff date, then asks for eligible portions. It offers a read-only preview: there is **no individual allocation selection**. Creating a draft sends producer/date/manual commission inputs, and the server automatically claims **all currently eligible allocations** for that context. Preview is advisory, not an expected-allocation or expected-total contract.

Draft creation locks the branch, checks scope/active hierarchy/mode/producer, inserts the header and generated ICM reference, records CREATE, then recalculates in one transaction. [Recalculation:269](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L269) deletes the draft's old lines, discovers current eligibility, recreates full claims and recalculates totals. Existing deductions remain; percentage/fixed commission inputs remain unless PUT changes them. Active-claim uniqueness converts collisions into a conflict; transaction rollback restores the previous draft if recalculation fails.

After a sale cancellation, explicit recalculation drops that sale's claims and gross. It can also add newly eligible completed sales up to the cutoff. The UI replaces values/lines and shows a success toast, but no before/after difference summary. Empty or over-deducted drafts remain possible and cannot be confirmed. There is no draft cancel/delete/release-claims action; whether an abandoned draft should have one is an open workflow rule, not a proven defect.

The API/client implement PUT draft-input editing, but the owned UI provides no existing-draft commission/cutoff/notes editor. Recalculate does not change those inputs. `listByBranch` is also implemented without a current owned desktop caller. These are capability gaps requiring intended-UI confirmation; minimal UI comments and documentation do not establish a mandatory editor/branch list. They are not classified as defects solely because endpoints exist.

## E. Gross, commission and net calculation

[ProducerSettlementLine:41](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerSettlementLine.java#L41) snapshots the actual allocation quantity and SaleItem.unitPrice:

`portionGross = HALF_UP(quantity × unitPrice, 2)`

[Service:286](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L286) sums active line gross, computes either `HALF_UP(gross × rate / 100, 2)` or `HALF_UP(fixedAmount, 2)`, sums manual deductions to two decimals and stores `net = gross − commission − deductions`. All backend arithmetic uses BigDecimal. There is no statutory tax/rüsum rate lookup, automatic legal deduction, or separate settlement discount algorithm.

Commission is **operator supplied**, percentage or fixed amount mutually exclusive. Create validates percentage 0–100 inclusive and fixed amount nonnegative; neither input gives zero commission. UI requires one nonempty commission input, but explicit `0` permits zero. SQL enforces the same bounds/exclusivity. `updateDraftInputs` omits the Java bound checks while SQL rejects invalid values at flush; this is safe data rejection but inconsistent error behavior (C3). Amounts become immutable on leaving DRAFT; recalculation adjusts percentage commission with gross, while a fixed commission stays fixed. Excessive fixed commission/deductions can make draft net zero/negative, and domain confirmation refuses both gross <= 0 and net <= 0. SQL deliberately allows negative draft net, while preserving the exact net formula.

**Cent divergence is possible:** one sale item of quantity 1 at price 0.01 has sale line total 0.01 ([SaleService:229](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L229)). Two actual FIFO allocations of quantity 0.5 each produce settlement portions `HALF_UP(0.005,2)=0.01` each. If both belong to the producer, gross is 0.02. With zero commission/deductions, producer payable is 0.02. With different producers, the combined producer gross can likewise exceed the sale line by one cent. Source DTO precision permits these inputs.

This establishes the calculation result, **not a new confirmed accounting defect**. The module explicitly calculates physical portions, and [regulatory assumptions:108](../domain/REGULATORY_ASSUMPTIONS.md#L108) / [analysis:269](../domain/TRADER_COMMISSION_AGENT_ANALYSIS.md#L269) leave basis/rounding decisions open. No repository contract specifies cent apportionment or equality to sale line gross. Do not invent that rule; obtain business approval before changing it.

Sale-level signed commercial charges contribute to final customer receivable, but settlement gross is quantity × SaleItem.unitPrice and **does not apportion those charges**. Settlement commission is expressly independent of SALE/RECEIPT commercial charge definitions ([domain:21](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerConsignmentSettlement.java#L21)). No omitted component exists between frozen settlement net and its producer ledger posting. Whether sale-level charges should alter producer gross is an unresolved contract, not proof of a missing statutory deduction.

## F. Confirmation and financial posting

[confirm:165](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L165) locks the current-organization header, checks branch access, returns unchanged if already CONFIRMED, requires DRAFT, verifies stored gross/net positivity in the domain, flushes the final state, posts the producer movement and audits CONFIRM in the same transaction.

The ledger call receives **exact frozen netPayableAmount**, party type PRODUCER, the header's producer and organization, movement type PRODUCER_SETTLEMENT, business date **cutoffDate**, reference type **PRODUCER_SETTLEMENT** and source UUID **settlement.id**. Current-account creation/resolution is organization/party/type scoped. Stage 6's unique financial source and V50 sign constraints prevent a second original posting. Ledger amounts are cents/TRY; cutoff attribution is not the confirmation date. Branch attribution is via the referenced settlement header, not a direct FinancialMovement.branch field.

The scoped pessimistic header lock plus repeat-confirm shortcut protect repeated confirmation of the same valid document. Header, claims, financial record and audit participate in the transaction; a later posting/audit failure rolls back the status change. No network call or independent ledger transaction occurs here.

**Confirmation does not recalculate or revalidate claims, completed sale state, current producer active state, or current branch mode/hierarchy.** The stale cancelled-sale case is existing Stage 5 C4; current active/mode changes are separately policy questions. A UI confirmation of stored totals is not current-eligibility validation.

## G. Sale cancellation interaction

| Timing | Actual source behavior | Conclusion |
| --- | --- | --- |
| Before new draft | Eligibility filters out CANCELLED sale | Protected |
| After DRAFT creation | Sale cancellation hook finds claims but skips non-CONFIRMED header; lines/totals remain | Existing Stage 5 C4 confirmed in full |
| DRAFT recalculated after cancellation | Deletes old draft lines; fresh query excludes cancelled sale | Explicit recalculation removes stale claims |
| Stale DRAFT confirmed without recalculation | Domain sees positive stored amounts; producer ledger posts those values | Existing Stage 5 C4 remains exploitable |
| After CONFIRMED | Cancellation marks header NEEDS_REVIEW with reason/time and audit; money/claims unchanged | Explicit manual resolution design; C1 blocks advertised reversal |
| Already NEEDS_REVIEW, another sale cancelled | Hook skips it; first review reason/time remains | No automatic additional recalculation or payable reversal |

[SaleService.cancel:285](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L285) holds the sale lock, reverses its inventory/customer money, saves CANCELLED, then calls [flagForCancelledAllocations:229](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L229) inside the same transaction. Hook propagation is MANDATORY. It locks affected headers by current organization, but processes an unsorted set and flags only CONFIRMED. There is no DRAFT invalidation hook or confirmation-time SQL trigger checking linked sale status.

The sale-cancellation/confirmation window therefore shares the same stale-eligibility root as Stage 5 C4: confirmation can read stored claims while cancellation waits or skips a still-DRAFT header. Merely adding a header lock cannot solve it; both paths already use it. A correction needs a coordinated sale/settlement eligibility protocol, preserving atomicity and avoiding opposite lock order.

## H. NEEDS_REVIEW lifecycle

Only cancellation of an allocation claimed by a CONFIRMED settlement enters NEEDS_REVIEW through the inspected application path. The domain preserves original calculated amounts and confirmation actor/time, sets review reason/time, and is idempotent when already in review. The cancellation hook audits the first flagging. JPA persists those fields, and V50 requires both review metadata fields for this state.

The UI has a distinct status label/banner, shows original frozen totals and offers reverse for ORG_ADMIN. It does **not** offer recalculation, reconfirmation, editing or a mark-reviewed operation; the backend likewise does not accept them for NEEDS_REVIEW. That constrained lifecycle is consistent with immutable confirmed financial history. It becomes operationally blocked by C1 because its sole advertised resolution fails the current SQL constraint.

## I. Reversal trace

[reverse:190](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L190) locks/scopes the header, returns unchanged if REVERSED, accepts CONFIRMED or NEEDS_REVIEW, records actor/time/reason and flushes the header **before** deactivating active claims or reversing money. For ordinary CONFIRMED headers this path satisfies the current review-null constraint. The ledger looks up the original PRODUCER_SETTLEMENT reference and writes **the exact original amount negated**, not a recomputed amount. Reference becomes FINANCIAL_MOVEMENT/originalMovement.id with original↔reversal linkage and unique compensation; type is PRODUCER_SETTLEMENT_REVERSAL.

Reversal movement date is the current instant converted through **server ZoneId.systemDefault()**, not a request-selectable correction date or the cutoff date. No separate treasury money is reversed: confirmation was a payable posting, not payment. Header/line/deduction history remains; only claim active flags change. Already-made ProducerPayment transactions remain independent pooled account movements. Whether a user-specified business reversal date is required is a policy question.

**Prior allegation classification: CONFIRMED.** Reversing NEEDS_REVIEW changes status to REVERSED but keeps review metadata. [V50:107](../../backend/src/main/resources/db/migration/V50__phase_5f_producer_consignment_settlement.sql#L107) forbids any non-NEEDS_REVIEW row with those fields populated. The header flush fails before claim deactivation and ledger reversal. The entire transaction rolls back: no partial payable compensation, no released claims, no persistent REVERSED header, no reverse audit. The original review header, original payable and active claims remain. Source ordering establishes the safe failure without executing SQL. Remediation must be a **new migration**, never an edit to V50.

## J. Database invariant trace

The entire **251-line V50** was inspected. Search across later migration definitions found no later settlement-table correction. The settlement-related V52 audit constraint retains the settlement audit entity; it does not amend V50's state constraint. Historical migrations were read, never executed/changed.

| V50 area | Invariant / limit |
| --- | --- |
| 1–37 financial constraints | Settlement/reversal movement types, signs, originals/reversal linkage admitted |
| 39–49 audit extension | Settlement is an auditable entity; later V52 replacement retains it |
| 56–114 header schema | UUID ownership FKs, money/rate scales, status fields, unique organization+ICM, commission bounds, arithmetic equality, confirmation/reversal/review field shapes |
| 116–119 number allocation | Shared organization allocator provides ICM; client has no supplied-number field |
| 123–139 calculation freeze | When OLD status is non-DRAFT, changing cutoff, commission inputs or computed amounts is rejected |
| 146–163 line schema/index | Positive full-allocation quantity, nonnegative price/gross; **one active claim per allocation UUID** |
| 166–182 line scope trigger | Allocation's sale organization equals header organization; no current-sale/status/producer/branch assertion |
| 186–202 line update trigger | Snapshot identity/quantity/price/gross immutable; inactive line cannot be reactivated; deactivation permitted |
| 206–216 line delete trigger | Hard deletion allowed only while parent DRAFT |
| 221–244 deduction schema/delete rule | Positive contractual/manual amount, nonblank description; deletion allowed only while DRAFT |
| 246–251 comments | Local payable snapshot; commission/manual deductions not automatically HKS/legal-derived |

State-field shape is not a complete state-transition trigger. Neither the header confirmation checks nor the calculation-freeze trigger inspect linked sale eligibility. Active-claim uniqueness prevents simultaneous duplicate claims; it cannot invalidate an already active claim when its sale is cancelled. JPA's deduction fields are non-updatable and service writers are DRAFT-only, but SQL is not a universal parent-state guard for every possible deduction insert/update or line insertion. No uncontrolled application writer bypassing those service restrictions was found; these limits are not classified as independent defects.

The transfer ownership constraint in **V40:158** also matters: STOCK_TRANSFER currently requires producer and direct consignment-receipt columns to be null. A Java-only producer-copy correction or direct data backfill would conflict with that constraint. See O for the forward migration/recovery requirements.

## K. UI/backend contract findings

Both owned routes exist in [App:107](../../desktop/src/renderer/App.tsx#L107): `/app/current-accounts/producers/:producerId/settlements` and `.../:settlementId`. The intended entry is producer account → İcmaller, and detail → list/current-account is implemented. Backend settlement states and deduction categories are complete in settlement-owned desktop types/labels. There is no settlement-owned print/export endpoint/button; current-account statement/export is the related financial-owned surface already reviewed in Stage 6.

| Contract comparison | Outcome |
| --- | --- |
| Preview → create | Same gross formula; fresh server-wide eligible selection, not a promised preview snapshot. Wrong retained context is C2 |
| Backend eleven endpoints → API client | All mapped; PUT inputs and branch list have no owned UI caller |
| Existing DRAFT edit controls | Recalculate/deduction actions present; commission/cutoff/notes editor absent; intended surface unresolved |
| Roles → routes/actions | All backend reads/mutations admin-only; account link/new form are broader, C5 |
| State → actions | DRAFT recalc/deduct/confirm; CONFIRMED/review reverse; terminal state has no mutation. NEEDS_REVIEW reverse is blocked C1 |
| Confirmation validation → error | Nonpositive gross/net is safe domain rejection but unexpected HTTP 500, C3 |
| Quantity/price → display | Quantity formatter has up to 3 decimals; unit price incorrectly uses money's 2 decimals, C6 |
| Current-account settlement movement → labels | Ledger/statement includes both types; desktop financial union/labels omit them, existing Stage 6 C2 |
| Lists | Arrays without page parameters/pagination. No broken page-next implementation; volume/order limits remain operational considerations |
| Request state | No response-generation/identity guard, C2; pending/dirty/duplicate behavior discussed R2/R4 |

## L. Confirmed defects

These six defects are **new Stage 7 roots**. Existing Stage 4 C1, Stage 5 C4 and Stage 6 C1/C2 keep their prior IDs/severity and are excluded from this count.

### S7-C1 — Medium: NEEDS_REVIEW reversal conflicts with the database state constraint

- **Class/method and exact locations:** [ProducerConsignmentSettlement.reverse:158](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerConsignmentSettlement.java#L158); [ProducerSettlementService.reverse:201](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L201); [V50 ck_pcs_review:107](../../backend/src/main/resources/db/migration/V50__phase_5f_producer_consignment_settlement.sql#L107).
- **Evidence:** `flagNeedsReview` populates reviewReason/flaggedForReviewAt (175–177). Reverse sets status/actor/time/reason (158–161) without clearing them. SQL requires both null whenever status is not NEEDS_REVIEW. Service flushes that contradictory header before deactivating lines or reversing the payable.
- **Scenario:** Confirm an icmal containing a consignment sale, cancel that sale, then use the advertised Tersine Al action. The status update fails its CHECK constraint, every attempt rolls back, and the producer payable/claims remain active.
- **Affected data/workflow:** Manual resolution after cancellation of settled sales; producer payable cannot be compensated by the supported review-reversal path. Severity is Medium because it blocks correction but does not partially write or silently corrupt the ledger.
- **Smallest safe correction:** Add a **new Flyway migration** aligning ck_pcs_review with permitted NEEDS_REVIEW → REVERSED history, allowing preserved paired review metadata in REVERSED while retaining state/confirmation/reversal invariants. Preserve review history. Do not edit applied V50 or simply discard review information without an agreed audit/archive design.

### S7-C2 — Medium: settlement route and preview changes leave old entities actionable

- **Components and exact locations:** [ProducerSettlementDetailPage.load:118](../../desktop/src/renderer/features/settlement/SettlementPages.tsx#L118), [execute:158](../../desktop/src/renderer/features/settlement/SettlementPages.tsx#L158), [ProducerSettlementListPage.loadPreview:51](../../desktop/src/renderer/features/settlement/SettlementPages.tsx#L51), create at 66, and [unkeyed App routes:107](../../desktop/src/renderer/App.tsx#L107).
- **Evidence:** Detail route changes do not clear row/action/reason, set loading true, or reject obsolete responses; mutations use retained `row.id` without matching settlementId/producerId. A pending action can outlive a route change. List preview is not invalidated on producer/global branch change; its late response is not keyed to context. Create uses the current producer/branch instead of the displayed preview context.
- **Scenario:** Open DRAFT A, navigate to DRAFT B while B loads or fails, and click confirm on the retained A. Request confirms A while the route identifies B. Alternatively open A's confirmation, navigate to B, let B replace row, and submit the still-open action: B is confirmed using an action initiated for A. In the new flow, a preview for branch A can remain while creation claims fresh branch B allocations.
- **Affected data/workflow:** Wrong icmal confirmation/reversal/deduction/recalculation or misleading producer/branch draft creation. Organization/branch authorization remains effective; this is an entity-identity/UI integrity failure, not cross-tenant authorization bypass.
- **Smallest safe correction:** Reset/key route-owned state, cancel or reject late responses, and gate every action on loaded identity matching current route/producer. Key eligible previews by producer+branch+cutoff and invalidate on each change. Bind confirmation target/context at dialog opening and block navigation/pending mutations as appropriate; do not allow a stale response to restore actionability.

### S7-C3 — Low: expected settlement validation failures become unexpected HTTP 500 errors

- **Class/method and exact locations:** [ProducerConsignmentSettlement.confirm:139](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerConsignmentSettlement.java#L139), [service.confirm:172](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L172), [GlobalExceptionHandler.handleUnexpected:407](../../backend/src/main/java/com/halerp/backend/shared/api/GlobalExceptionHandler.java#L407), [detail confirm button:172](../../desktop/src/renderer/features/settlement/SettlementPages.tsx#L172).
- **Evidence:** Empty gross and zero/negative net throw plain IllegalStateException. No settlement service translation or specific global handler covers that exception; the generic handler returns 500/UNEXPECTED_ERROR. UI enables Onayla for any DRAFT. Out-of-range create commission similarly throws plain IllegalArgumentException; PUT instead reaches SQL bound rejection.
- **Scenario:** Create a valid draft with commission rate 100%, leaving net 0, then press Onayla. The predictable refusal is presented as an unexpected failure with retry/support reference, without the domain's reduce-commission/deduction explanation.
- **Affected data/workflow:** Draft validation/confirmation feedback. Transaction rollback preserves claims/ledger/status; no invalid payable is posted.
- **Smallest safe correction:** Use the existing typed settlement validation/state exception for known user-correctable failures and apply matching create/update DTO/domain bounds. Disable/explain nonconfirmable totals in UI. Do not globally turn every IllegalStateException into a client error, since unexpected invariants should remain server errors.

### S7-C4 — Low: material draft changes and deduction removal omit required audit records

- **Class/method and exact locations:** [updateDraftAndRecalculate:116](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L116), recalculate at 128, [removeDeduction:152](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L152); requirement [analysis:234](../domain/TRADER_COMMISSION_AGENT_ANALYSIS.md#L234) and root AGENTS.md critical producer-settlement change rule.
- **Evidence:** These complete mutation methods update inputs/claims/totals or delete a deduction and return without AuditService.record. Their helpers (269–295) also do not audit. CREATE, deduction addition, CONFIRM, review flag and REVERSE do explicitly audit. Draft line/deduction deletions erase the removed data; version/updatedAt do not preserve actor or old values.
- **Scenario:** An administrator changes commission/cutoff through PUT or removes a contractual expense in the UI, recalculates, and later confirms. The final snapshot exists, but the mandated audit trail cannot establish the earlier material change/removal or its actor.
- **Affected data/workflow:** Settlement adjustment accountability and reconstruction of draft calculation decisions. Low because these are unposted draft changes, not missing financial reversal history.
- **Smallest safe correction:** Record transaction-bound audit entries for input changes, deduction removal and recalculation, with useful before/after input/amount/claim summaries and removed deduction identity. Preserve existing transaction rollback semantics; no need to prohibit legitimate disposable draft lines.

### S7-C5 — Low: settlement entry and draft controls expose an admin-only backend to broader roles

- **Components/class and exact locations:** [AccountDetailPage İcmaller link:114](../../desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx#L114); [new settlement action:79](../../desktop/src/renderer/features/settlement/SettlementPages.tsx#L79), draft recalc at 171/deduction controls at 193–200; [ProducerSettlementController:22](../../backend/src/main/java/com/halerp/backend/settlement/api/ProducerSettlementController.java#L22).
- **Evidence:** The financial producer account is available to ORG_ADMIN/MANAGER/CASHIER ([Stage 6 record](../review-stage-6/README.md#L67)). İcmaller and the new form are not admin-gated; only confirm/reverse use the owned admin predicate. All settlement endpoints, including history and eligibility, require ORG_ADMIN.
- **Scenario:** A branch-authorized cashier follows the producer account's İcmaller link. History and preview return 403, while the page still presents Yeni İcmal and form controls for operations that the backend forbids.
- **Affected data/workflow:** Producer current-account navigation and settlement discoverability/action feedback. Backend authorization remains correct; no privilege escalation is established.
- **Smallest safe correction:** Align entry, route access and all action visibility with the existing ORG_ADMIN policy. If broader settlement read access is intended, approve that policy separately and implement matching scoped backend read rules; do not infer it by weakening controller authorization.

### S7-C6 — Low: settlement unit prices hide supported decimal precision

- **Components and exact locations:** [preview unit price:92](../../desktop/src/renderer/features/settlement/SettlementPages.tsx#L92), [detail line price:186](../../desktop/src/renderer/features/settlement/SettlementPages.tsx#L186); [shared formatMoney:6](../../desktop/src/renderer/shared/format.ts#L6); [line snapshot:53](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerSettlementLine.java#L53).
- **Evidence:** Both tables call two-decimal formatMoney for unitPrice, although sale input and the persisted settlement snapshot support four decimals. The existing formatUnitPrice supports up to four decimals.
- **Scenario:** An allocation of quantity 100 at unit price 1.2345 has gross 123.45. UI shows unit price 1.23, so multiplying the displayed inputs suggests 123.00 and obscures the calculation basis.
- **Affected data/workflow:** Eligible-sale preview and immutable settlement line explanation. Persisted gross/net and ledger amount are unchanged/correct under the implemented formula.
- **Smallest safe correction:** Use shared formatUnitPrice in both settlement tables; retain formatMoney for gross, commission, deductions and net.

## M. High-confidence risks requiring later verification

These are not confirmed defects and do not add to the six confirmed counts.

- **S7-R1 / Medium — Commission input precision can diverge from its persisted rate.** Rate NUMERIC(7,4) and money NUMERIC(19,2) coexist with unnormalized request BigDecimals, no @Digits guards and immediate calculations on the managed object ([domain:53](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerConsignmentSettlement.java#L53), constructor 99; [service:298](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L298)). For gross 100000 and input rate 1.23444, raw calculation gives 1234.44 while persisted rate 1.2344 implies 1234.40. Whether Hibernate refreshes these ordinary fields at the relevant flush must be verified later; no ORM/DB experiment was run. Define/reject precision or canonicalize before all calculations, rather than relying on database rounding.
- **S7-R2 / Low — Serialized updates do not reject stale operator snapshots.** @Version/header locks protect overlapping database writes, but DTOs carry no expected revision. A stale PUT obtains the latest row then replaces its inputs; another operator's recalc can change totals after this UI loaded them, and confirm does not carry expected approved values. Whether confirmation requires explicit approval of a specific revision is a business contract to resolve. This is separate from confirmed route identity C2 and sale eligibility Stage 5 C4.
- **S7-R3 / Low — Multi-header cancellation locks lack deterministic ordering.** Cancellation is sale → affected settlement headers; the hook uses a Set and locks headers without sorting (service 232–237). Settlements can contain different portions of multiple sales. Concurrent cancellations touching overlapping headers need a lock-order/deadlock test; deadlock outcome was not observed or asserted. The database would roll back a victim, not leave a partial cancellation. Future C4 fixes must avoid header → sale locking opposite the existing sale → header order.
- **S7-R4 / Low — Request identity and pending-form protections are incomplete.** Draft creation has a synchronous UI submission lock but no persistent request key; a successful response lost in transit then retried can create an additional empty/new-eligibility draft and ICM, while claim uniqueness prevents duplicate active portions. Detail uses asynchronous busy state without a synchronous submission guard; fields remain editable during mutations, and there is no dirty-navigation guard. Duplicate financial confirmation/reversal remains protected. Later verify retry/deduction behavior and input-loss expectations before deciding whether idempotency or a pending-form guard is required.

## N. Correct protections worth preserving

- Controller role enforcement and service organization/branch ownership are independent of hidden buttons. Header access uses organization-scoped queries; deduction UUIDs are settlement-scoped; producer IDs cannot cross the current organization.
- Draft creation enforces active organization/company/branch, active producer and COMMISSION_AGENT-compatible mode. Foreign branch IDs are checked after acquiring the branch lock; failure rolls back without writes.
- Settlement consumes actual sale allocations, not a parallel stock quantity estimate. Whole-portion active uniqueness protects claim collisions; reversed lines are not reactivated or destroyed.
- Header locks and versioning serialize lifecycle changes. Repeat CONFIRMED confirmation and REVERSED reversal are safe no-ops; financial original/reversal uniqueness remains a second protection.
- Confirmation/payable/audit and reversal/claim release/ledger/audit are atomic. Ledger reversal negates the immutable original amount and keeps original linkage; no amount recomputation or external call is introduced.
- Confirmed amounts and physical snapshots are frozen by service/domain and SQL, while draft replacement remains intentionally supported. Sale cancellation marks history for review rather than silently rewriting an already posted producer amount.
- Settlement UI correctly labels all four owned states and explicitly explains that net is a local payable, not actual payment, HKS notification or rüsum payment. Errors do not expose rejected SQL rows.

## O. Prior-stage follow-up

| Prior finding/risk | Stage 7 determination; no duplicate severity/count |
| --- | --- |
| **Stage 4 C1 transferred consignment producer loss** | Strengthened with exact settlement consequences below. Not a new settlement root |
| **Stage 5 C4 stale DRAFT confirmation** | Fully confirmed: draft hook skip, fresh recalc repair, stored-only confirm, absent SQL sale check; sequential and conflicting paths remain open |
| **Stage 6 C1 branch-report attribution** | Confirmed: original reference PRODUCER_SETTLEMENT/settlement UUID and reversal FINANCIAL_MOVEMENT/original UUID remain outside AdvancedReportService's four-original-type branch predicate. Org-wide current-account queries include both; reporting correction still pending |
| **Stage 6 C2 missing desktop movement labels** | Confirmed: currentAccounts/types.ts 6–8 and format.ts 9–17 omit PRODUCER_SETTLEMENT/REVERSAL; FinancialMovementTable 13 directly indexes the label map. Settlement-owned status/category types are complete. No new C2 severity |
| Stage 1 service-boundary authorization | Real settlement entrypoints repeat org/branch checks and owned producer loading, mitigating tenant-ID risks. Role is enforced by controller, not every service method; cancellation hook is intentionally an internal MANDATORY caller. No unguarded HTTP path found; future role-sensitive internal consumers remain prior context |
| Stage 1 active/scope semantics | Create repeats active hierarchy/mode; read/history and existing-draft confirmation do not all share those predicates. Whether current deactivation blocks historical confirmation remains unresolved policy |

**Transferred consignment consequences:** [Lot stock-transfer constructor:112](../../backend/src/main/java/com/halerp/backend/inventory/domain/Lot.java#L112) retains acquisition and sourceLot, but producer/direct receipt links are null; Stage 5 allocation points at that destination. Settlement eligibility demands **that actual lot's producer_id** at repository line 38. Such portions are therefore absent for every producer; their gross is entirely omitted from producer settlement discovery/calculation, even though the customer sale can complete and post normally. If a sale mixes direct and transferred portions, only the direct attributable portions contribute.

There is **no sourceLot ancestry fallback** in settlement query, service or response mapping. A → B → C chained transfer preserves an ancestry chain but leaves B/C producer null, so both destination sales remain unclaimable. Merely fixing future copies from the immediate parent will not repair a chain whose parent is already null.

Recovery requires a forward schema migration first: [V40:158](../../backend/src/main/resources/db/migration/V40__hks_phase_1_domain_foundation.sql#L158) currently enforces null producer on STOCK_TRANSFER. Then preserve producer ownership for future transfers and backfill existing affected chains only after resolving a valid same-organization consignment ancestor with product/unit/provenance validation. Flag ambiguous or broken ancestry for manual review; do not guess a producer. Existing actual destination allocation IDs/branch attribution must stay intact, rather than changing allocation to the origin lot. Recovered COMPLETED, unclaimed portions can then become eligible; cancelled sales remain excluded. Existing drafts need explicit recalculation; confirmed snapshots must not be silently rewritten. This extends Stage 4 C1's recovery scope without counting it twice.

## P. Unresolved business/legal-rule questions

1. Must combined producer gross reconcile exactly to rounded sale-item totals, and if so how are residual cents apportioned across allocations/producers/dates? Current portion rounding is established; an apportionment rule is not.
2. Should signed sale-level commercial charges be included in producer gross, and which producer/portion bears them? Current formula excludes them and manual commission does not derive from catalog rules.
3. Is 0 net confirmation intentionally forbidden, and how should abandoned/empty drafts release claims? Source currently requires positive gross and net and offers no draft cancellation.
4. Should an inactive producer's historical settlement list remain available? `findByProducer` calls active-only loadProducer, whereas direct historical get remains allowed. Should later producer/branch/mode deactivation block confirmation or only new drafts?
5. Is UI editing of existing cutoff/commission/notes, branch settlement lists, per-allocation selection, explicit recalculation differences or an alternative review-resolution action required? Current backend capabilities and minimal UI do not settle those contracts.
6. Should reversal use an operator-selected business date or a configured tenant timezone instead of server date? How should settlement reversal interact with independently posted payments? Source reverses the payable only, not treasury/payment history.
7. What precision may operators enter for rate/fixed commission/deductions and what expected revision must be approved? These contracts affect R1/R2 corrections.
8. **Legal assumptions remain unverified.** No statutory commission percentage, rüsum liability allocation, producer deduction requirement or certificate compliance is certified here. [REGULATORY_ASSUMPTIONS:108](../domain/REGULATORY_ASSUMPTIONS.md#L108) explicitly records unresolved assumptions. Categories are manual CONTRACTUAL_EXPENSE/OTHER; the module deliberately does not automatically deduct HKS rüsum. That behavior is documented, not labelled a statutory defect without independently verified requirements.

## Q. Minimal recommended corrections

No correction was implemented. Resolve **S7-C1 with a new migration** preserving review history during reversal. For the existing Stage 5 C4, revalidate every active claim against current sale/lot/producer/branch/cutoff eligibility before posting, reject stale drafts with an actionable recalculate requirement, and coordinate that validation with sale cancellation. Cancellation of a claimed DRAFT must invalidate or safely remove/recalculate its stale claims; do not repurpose NEEDS_REVIEW for unconfirmed drafts without a new state contract. Use a deliberate lock protocol instead of blindly adding inverse sale locks. Repair **C2** with route/context identity gates and obsolete-response rejection. Correct **C3** through typed expected-validation errors and positive-net/gross feedback; **C4** through transaction-bound audit entries; **C5** by matching the established role policy; **C6** by using formatUnitPrice.

Prior Stage 4 C1 additionally requires a **new** lot-origin constraint migration, safe ancestry backfill and future producer preservation. Stage 6 C1/C2 remain separate reporting/label corrections. Do not alter immutable applied V40/V50 or recompute confirmed financial history in place. Business/legal/precision rules in P must be agreed before implementing calculation-policy changes.

## R. Regression tests to add later

No tests were written or run for this review. Recommended later checks are:

| Area | Required scenario/invariant |
| --- | --- |
| Eligibility | Wrong org/branch/producer/acquisition, DRAFT/CANCELLED sale, after-cutoff date and active claim excluded; actual consumed destination lot used; no forged IDs cross scope |
| Claim collisions | Two drafts attempting same allocation admit one active claim; losing transaction leaves no half-created header/claims; reverse releases only its claims |
| Draft recalculation | Cancelled sale removed, new eligible portions included, deductions preserved, empty/negative-net state explained; changed inputs/removals/recalc audited |
| Existing Stage 5 C4 | Cancel before creation; cancel after draft then confirm without recalc; both cancellation/confirmation commit orders; no payable for ineligible claims |
| Confirmation | Frozen positive net equals one PRODUCER_SETTLEMENT amount/date/reference/party; repeated request posts once; financial/audit failure rolls back header |
| NEEDS_REVIEW / C1 | Confirm → cancel linked sale → review → reverse succeeds after a **forward** migration; review/confirmation/reversal metadata preserved; claims and payable compensated atomically; repeat reverse safe |
| Reversal | Exact original negation despite later master/input changes; correct original↔reversal identity; ordinary confirmed reversal; failure on either ledger/claim/audit side rolls everything back |
| Released claims | Reversed COMPLETED sale portion becomes eligible intentionally; CANCELLED sale stays ineligible; prior original/reversal history retained |
| Transfer recovery | Direct, one-hop, chained and mixed consignment allocations; correct same-org ancestor producer; broken/foreign ancestry blocked; historical backfill and future transfer preserve actual destination identity |
| Rounding policy | 1 × .01 split into .5/.5 reproduces current .02 gross; after business approval verify the specified residual-cent rule across producers; percentage/fixed/zero/excessive commission and deduction precision boundaries |
| UI identity / C2 | A → B slow/failed/reordered response, pending confirmation/reversal across routes, producer prefix mismatch, branch/producer/cutoff preview changes; no wrong target remains actionable |
| UI contracts | Four-decimal price visible; admin-only links/actions align; expected nonpositive-net errors actionable; producer current-account link uses correct party; all financial settlement movement labels present once Stage 6 C2 fixed |
| Concurrency/retries | Confirm/recalc/reverse header serialization, multi-settlement cancellation lock order, stale-version approval policy, lost create response, duplicate deduction submit, pending input/navigation behavior |
| Reports / Stage 6 C1 | Settlement/reversal branch attribution agrees with full account statements while maintaining access scope; organization-wide sums remain all-type |

Only documentation was created under `docs/review-stage-7/` (report, flow trace, file list, ledgers, metrics and static reading/formatting helpers). No application architecture was changed and no migrations were added. Commands used were read-only git status/revision/branch checks, `rg` discovery/search, text reads through the Python reader, `apply_patch` for these documentation files, and the static record generator/consistency checks. Some invalid guessed ranges/paths or shell-quoted searches failed harmlessly and were corrected; they grant no coverage credit. Final documentation verification is not an application test.

**Stage 7 ends here. Approval is required before Stage 8.**
