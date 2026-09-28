# Root causes and cross-module failure chains

All 69 confirmed headings remain separate, with original severity and ID. Earlier stages deliberately excluded repeated roots from their own counts. Stage 12 found no additional pair of confirmed headings that can honestly be deleted as the same root. Repeated UI symptoms are primarily **SAME PATTERN**, not one shared defective implementation. [FINAL_FINDINGS.md](FINAL_FINDINGS.md) and [final-findings.csv](final-findings.csv) preserve each root.

## Primary roots and corroborating evidence

| Primary root | Later evidence / relationship | Final classification and remediation |
| --- | --- | --- |
| Stage 4 S4-C1 transfer producer loss | Stage 5 F/H: allocation keeps the actual destination lot. Stage 7 C/transfer trace: eligibility uses that lot's producer, with no sourceLot producer ancestry fallback. Stage 11 O: V40 CHECK survives through V53. | SAME ROOT, Medium, open. B07 fixes Java and SQL plus historical ancestry reconciliation. Do not manufacture a separate sales/settlement defect for its consequences. |
| Stage 5 S5-C4 stale settlement claims | Stage 7 D/F/G: recalculation removes cancelled allocations, but confirmation without recalculation can post the old net; DRAFT hook skipped. SQL active-claim uniqueness does not validate current sale status. | SAME ROOT, Medium, open. B05 coordinates claim eligibility and sale cancellation; Stage 7 is corroboration, not another confirmed ID. |
| Stage 5 S5-C3 cancelled-sale HKS dispatch | Stage 8 full creation/approval/worker/prepare/marker/send/retry trace; Stage 11 provider defaults mitigate actual sending, without supplying a current sale-status guard. | SAME ROOT, Medium, open. B15 adds current owned COMPLETED validation. Regulatory allocation release/reversal is a separate operational policy. |
| Stage 6 S6-C1 branch financial source scope | Stage 7 report follow-up and Stage 10 E/J: receivables, producer payables and risk-position reports, their CSV and report-center financial headlines inherit the whitelist. Reversal and settlement branch sources are omitted. | SAME ROOT, Medium, open. B30. Canonical org-wide accounts, treasury and dashboard sums do not need ledger repair. |
| Stage 6 S6-C2 missing movement labels | Stage 7 K/O current-account links surface the same missing settlement/opening enum coverage. | SAME ROOT, Low, open. B32 fixes types, labels, filters and export; no settlement-specific recount. |
| Stage 5 S5-C1 embedded invoice identity | Stage 9 P/T confirms the same parent/child retained sale/submission state. | SAME ROOT for that embedded occurrence, Medium, open. B24 covers the sale page and child, not a new S9 defect. |
| Stage 5 S5-C5 hidden invoice lookup/role mismatch | Stage 9 P/T follows the same early empty return and admin API contract. | SAME ROOT, Low, open. B24 includes role/error behavior. |
| Stage 5 S5-R4 issue/cancellation timing | Stage 9 S9-C2 supplies the complete reservation interleaving; S9-R2 retains distributed uncertainty, and S5-Q1/S9-Q7 retain legal/local cancellation policy. | SUPERSEDED/SPLIT risk record; one confirmed root S9-C2. Original risk row retained, excluded from the 53 remaining risks. |
| Stage 9 S9-C1 session isolation | Stage 10 explicitly defers re-review; Stage 11 default-off transport limits reachability. | High remains unchanged. SAME ROOT, B03; no configuration or audit mitigation erases it. |
| Stage 9 issuance/cancel defects and Stage 10 S10-C1 audit contract | Audit whitelist independently rejects valid submission metadata. It can fail pending before fiscal send or fail outcome persistence after a provider result. | INDEPENDENT ROOTS. B01 removes a local blocker; it must not enable providers or close any S9 finding. |
| Stage 7 S7-C1 NEEDS_REVIEW reversal | Stage 11 confirms surviving V50 state/review CHECK. | SAME ROOT, Medium, safe full rollback. B06 requires a new migration, not deleting review evidence. |
| Stage 10 S10-C10 order formatter | Stage 11 distinguishes surviving V35 formatter from the separate width-safe V30 business counter. | SAME ROOT, Low, open. B36 forward migration; no sequence reset or historical renumber. |
| Stage 1 R1 service boundary discipline | S3-R1, S4-R1, S5-R1, S6-R1, S8-R4, S10-R1 inspect different public/internal service sites. Controller guards and tenant validation remain on discovered HTTP paths. | SAME PATTERN, not a demonstrated public IDOR and not one permission patch. Retain each risk's site/caller obligations. |
| Stage 1 R2/R5 branch semantics/assignment ownership | Later new operations commonly validate active branch/company; historical access policies differ. Stage 11 finds independent assignment FKs, with reviewed writers validating ownership. | Risks remain policy/defense-in-depth questions. No new reachable cross-tenant assignment is established. |

## UI identity pattern: separate sites, common engineering approach

| Original finding | Independent state owner | Proposed batch |
| --- | --- | --- |
| Stage 1 C1 | Authentication provider/global token error callbacks; session generation | B04 |
| Stage 2 C1 | Commercial rule detail/expiry/status dialogs | B21 |
| S3-C2 | Consignment form loaded draft versus route ID | B22 |
| S4-C3 / S4-C4 | Transfer form; transfer and adjustment detail/dialog state | B23 |
| S5-C1 / S5-C2 | Sale detail plus embedded invoice; sale edit form | B24 |
| S6-C3 / S6-C4 | Party account transaction dialogs; treasury account/transfer details | B25 / B26 |
| S7-C2 | Settlement detail and producer/branch/cutoff eligibility preview | B27 |
| S8-C6 | Incoming HKS draft/account/branch producer override | B28 |
| S10-C5 | Reminder detail/edit; shared NotesSection parent-bound dialog | B29 |

Use verified loaded identity, request generations, context resets and captured confirmation identity. Abort alone does not guard an already delivered response. A common small helper may be useful only after its exact contract is chosen; it does not magically fix every independently retained form/dialog. S10-C5's shared note occurrence is already counted once across its callers. S8-C7/C8 are proof/read/export ordering roots, not a proven wrong backend mutation. Pending-edit-loss findings are distinct from route targeting and server stale-revision policy.

## A. Consignment chain

`receipt → source lot → transfer → actual destination lot → sale allocation → eligibility → producer payable`

Today, completion creates a producer-linked CONSIGNMENT lot; stock movement sums and common pessimistic lot locks conserve quantities. Transfer records source ancestry and destination branch/company/acquisition correctly. Sale allocations keep the **actual consumed destination UUID**. Fresh settlement discovery requires owned lot, selected branch/producer, CONSIGNMENT acquisition, COMPLETED sale, cutoff and unclaimed active allocation.

**Breakpoint S4-C1:** destination producer is null under both construction and surviving SQL CHECK. This prevents eligibility rather than creating negative stock or immediately posting a wrong payable. Every chained transfer preserves the omission. Profitability's cost ancestry traversal is not an alternative producer-eligibility path. No amount rule can repair missing producer identity.

Recovery order: B05 stale-claim protection and B06 usable review compensation → B07 compatible schema/writer deployment → scoped ancestry reconciliation and ambiguous-line quarantine → enforce producer invariants → operator-visible eligibility review. Backfilling the actual destination lot can expose historical completed sales to settlement; do not rewrite their allocation to an ancestor or automatically post payables. The producer identity must be proven through same-tenant ancestry. Sale cancellation and fresh eligibility must still be enforced after recovery.

## B. Sale cancellation chain

`completion → stock + customer receivable → cancellation → exact stock/financial compensation → settlement/HKS/e-document boundaries`

Local completion owns one transaction covering final commercial snapshots, exact FIFO quantities, CUSTOMER_SALE and audit/status. Cancellation restores each original consumed lot and negates the exact original financial amount, preserving allocation/charge history. Lifecycle locks and source uniqueness protect ordinary repetition. These mechanisms should remain intact.

**Breakpoints:** S5-C4 allows a stale DRAFT settlement to post cancelled proceeds. Confirmed settlements enter NEEDS_REVIEW with frozen claims/payable retained, but S7-C1 blocks its legal local compensation by rolling back at flush. S5-C3 permits HKS send from a cancelled sale when regulatory allocations remain confirmed. HKS RESERVED release and CONFIRMED reversal are explicit separate operations; local cancellation is not established as an official cancellation. E-document local cancellation has no coordinated submission check; that policy remains S5-Q1/S9-Q7, while S9-C2 independently violates issue's own current-COMPLETED entry contract through a stale reservation window.

Order: define consistent sale → ordered affected headers/reservations coordination; B05/B06 before historical settlement correction; B15 before enabling outgoing HKS; B11 before legal issue reservation; explicit operator/official policy for already-sent HKS and e-documents. Do not introduce header → sale locks opposite existing sale → header locks, or put provider calls inside the local stock/financial transaction. UI identity fixes are a prerequisite for operators using the corrected workflows to reconcile history safely.

## C. E-document chain and masked failures

`owned completed sale → registry/account routing → number/pending → mandatory audit → session-backed SOAP → provider result → local outcome → refresh/cancel`

Routing can invoke provider login/registry **before pending insertion**. S10-C1 therefore does not make S9-C1 unreachable when transport is enabled. Pending metadata rejection rolls back before fiscal send, but an existing submission's cancel/status/result call can already have contacted the provider before the later writer rejects its metadata. Default-off transport is the stronger baseline mitigation, not the audit failure.

When audit is corrected, S9-C2 unlocked per-sale reservation permits distinct pending numbers/UUIDs; S9-R1 leaves the current number-allocation transaction boundary unresolved. S9-C1 can substitute a cached bearer from another trusted account sharing a username. S9-C3 can send externally prepared content whose identity differs from the local sale document, particularly archive identity. S9-C5 can accept an unrelated SOAP wrapper as successful or not-taxpayer. S9-C4 can call archive cancellation in an invalid/repeated local state; S9-C7 can fail storage after accepted cancellation. S9-R2 retains crash/timeout uncertainty and incomplete archive reconciliation, with no proven automatic blind resend.

B01 audit contract with providers kept off → B03 scoped authentication → B11 explicit reservation/number transaction → B12 external document identity and B13 response contract → B14 cancellation preflight/storage → authorized fault fixtures and reconciliation policy → any separately approved provider enablement. B12/B13 may proceed in parallel after their prerequisites. Do not treat local FAILED as evidence of no remote document, or “fix” uniqueness by deleting an uncertain active row. UBL generation is deliberately external; validation of its agreed association is the required correction, not an invented tax generator.

## D. Imports/opening chain

`strict CSV staging → owned validated rows → independent chunks → opening stock/current accounts → failed batch → same-batch recovery → reports/dashboard`

Normal master-data services are used. Opening stock is owned PURCHASE/OPENING_INVENTORY with ledger provenance; opening party balances preserve signed amounts. Corrections append exact original compensation and refuse subsequently touched stock under the existing conservative policy. Opening adoption intentionally differs from producer goods receipt/consignment.

S10-C3 reports zero progress after earlier REQUIRES_NEW chunks commit; S10-C4 hides supported FAILED same-UUID resume. A new upload is a new source and can legitimately apply again, so a confused replay may add duplicate business effects; same-batch uniqueness is not broken. S10-R2 separately covers interruption leaving IMPORTING without controlled recovery. S10-C9 loses required stock correction explanation, not stock conservation. Opening branch attribution/precision/re-upload intent remain policy questions.

B10 accurate committed counters and resume together, explicit live-worker-safe recovery contract for R2 before large rollout, B35 reason evidence, then canonical all-type balances/history and scoped report policy. Do not automatically erase committed chunks, deduplicate by amount/name, or compensate already-consumed opening stock. Counter repair recomputes persisted row progress; duplicate business entries require operator proof and ordinary supported compensation, not bulk deletion.

## E. Cash chain

`collection/payment → party account → treasury → document/source links → exact paired cancellation → statements/reports/dashboard`

Both ledgers/document/audit join one transaction; treasury account checks/locks preserve funds policy. Customer collection is negative receivable and positive treasury; producer payment is negative payable and negative treasury. Reversal is exact opposite original on original business date. Transfer locks accounts deterministically and preserves paired magnitudes. Original/source uniqueness prevents repeated compensation.

S6-C3/C4 can target the wrong owned party/account/document through retained UI identity while still atomically balancing both ledgers. S6-C5 keeps statement summary stale after a correct opening. S6-C2 labels omit real movement types; C6 offers a backend-refused repeat action; C7 silently caps exports. S6-C1 omits branch-attributed reversal/settlement sources; **independent S10-C8** sums original cash types without compensations. Canonical dashboard treasury/all-type positions and dedicated COMPLETED cash summaries are not the same defective query.

B25/B26 before operator corrections; B30 branch attribution and B31 effective cash in separate patches; B32 labels/cancellation eligibility/complete exports. Recompute reports, do not “repair” a sound ledger to match a wrong report. Use canonical source-linked movements for reconciliation until reporting corrections are validated.

### Exact S6-C1 report consumers

[Stage 10 O:319–321](../review-stage-10/README.md#L319) completes the affected-consumer inventory:

| Consumer | Final consequence |
| --- | --- |
| `customer-receivables` | Restricted rows/counts/totals/CSV omit unmatched reversal references. |
| `producer-payables` | Same scope omits purchase/payment compensations and settlement payable/reversal attribution. |
| `customer-risk` | Receivable balance/total is affected; configured/effective risk status itself is not this root. |
| Report-center receivable headline | Calls the affected summary for restricted roles, inheriting the same wrong scope. |
| Main dashboard, ordinary statements, broad ORG_ADMIN balances/reports | Use canonical all-type sums/broad scope and do not inherit the whitelist omission. |

The recognized direct sources are SALE, GOODS_RECEIPT, CUSTOMER_COLLECTION and PRODUCER_PAYMENT. FINANCIAL_MOVEMENT compensation ancestry and PRODUCER_SETTLEMENT branch attribution are missing. IMPORT_ROW openings/compensations and manual OPENING_BALANCE references are also excluded under restricted scope, but those organization-wide records lack an established branch attribution policy; do not invent one as a new defect. Table totals and CSV share the defective query rather than independently disagreeing. S10-C8 is a separate original-only cash summary, whose main-dashboard equivalent already nets reversals.

## Security priority reconciliation

**S9-C1 remains High.** Supported preconditions are: shared running singleton cache; account A warms a session; an authorized ORG_ADMIN can configure owned B with the same username; transport-enabled/session-backed path; scope absent from cache key. B's different or invalid password may never be evaluated before A's bearer is returned. This proves session substitution, not a particular provider-side acceptance, data breach or unauthenticated internet exploit. CheckUser, sends, status/fetch and archive cancellation using that session adapter inherit the risk.

Tenant UUID/ORG_ADMIN controller checks, encrypted credential storage and default-off transport reduce reachability but cannot make username a unique tenant/account authentication identity. Account disable and credential rotation need an explicit scoped token lifecycle; clearing a browser is irrelevant to the backend singleton.

B03 must carry trusted organization/account, credential revision and effective provider endpoint context into the cache; use no raw password as a cache key. Invalidate affected generations and legacy in-memory entries on deployment; prevent an old in-flight login from reseeding the new generation. Keep independent accounts isolated on TTL, login concurrency and 401 invalidation. Existing encrypted credential storage can remain; no mandatory migration or automatic credential re-encryption is established. A new encryption-key or provider-password rotation is not a substitute for cache isolation. If affected provider access is suspected from trusted evidence, use scoped session invalidation/rotation and provider-side historical investigation; never assume an incident happened from code alone.

Other confirmed security-related findings are Stage 1 C1 session presentation, C3 missing critical audit and C4 unbounded login keys. C2/C5 are consistency issues. The service-boundary, assignment-FK, issuer/environment, Electron trust and error-redaction items remain risks/questions with their original classification. No severity was raised or lowered. Controller/UI hiding must never replace backend authorization.
