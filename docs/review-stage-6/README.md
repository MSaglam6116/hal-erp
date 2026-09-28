# Stage 6 — financial, current accounts and treasury

Snapshot: **develop at `4c356e43d14e35093554b36e650d165703e24445`**. Source inspection only. Stage 0–5 records and application code are unchanged. No tests, builds, application startup, database/external-service connections, migration execution, commits, merges or pushes occurred. Stage 7 has not started.

## A. Files actually reviewed

[FILES_REVIEWED.md](FILES_REVIEWED.md) lists every new full-file inspection by original group and batch. [reviewed-files.csv](reviewed-files.csv), [context-files.csv](context-files.csv) and [coverage-checklist.csv](coverage-checklist.csv) record exact extents, purposes, physical lines and hashes. The cumulative checklist preserves all Stage 0 identities and Stage 1–5 fields. A discovered path or consulted boundary file does not receive full-file review credit.

| Measure | Count |
| --- | ---: |
| Newly fully reviewed files | **91** |
| Backend | **71: 66 Java + 5 owned SQL migrations** |
| Desktop | **20** |
| Full-file source lines | **2,255: 1,647 backend + 608 desktop** |
| Partial/context lines, excluding full files | **1,103** |
| Pending boundary context | **8 files / 228 lines** |
| Previously reviewed context | **16 files / 875 lines** |
| Cumulative fully reviewed | **594 / 1,107** |
| Remaining NOT_REVIEWED | **513** |
| Confirmed defects | **3 Medium, 5 Low; 0 High/Critical** |
| High-confidence risks | **1 Medium, 4 Low** |

Every pending production entry in backend B067–B074, desktop B136–B140 and B223–B226 was inspected in full. V8/V9/V20/V21/V22 receive owned-schema coverage, consistently with earlier stages. V51 already has full Stage 2 credit and receives context only. Of the new full-file lines, 390 had earlier partial consultation; this is their first full-file coverage credit. Physical counts include comments/blanks and long minified statements, not logical statement counts.

The report query, import opening/correction and settlement financial posting boundaries were consulted for the specifically requested ledger allegations. Their modules remain pending. No full settlement eligibility, calculation, confirmation/reversal lifecycle or settlement UI review occurred. [FLOW_TRACE.md](FLOW_TRACE.md) gives the endpoint and workflow trace.

## B. Financial ledger model and sign invariants

FinancialAccount is organization-wide, identified by `(organization, partyType, partyId)`; it has no mutable balance or branch column. FinancialMovement carries that account, organization, signed two-decimal amount, business date, source identity and optional original reversal link. [FinancialAccountStore:15](../../backend/src/main/java/com/halerp/backend/financial/persistence/FinancialAccountStore.java#L15) atomically inserts/resolves the account with an upsert; its conflict update serializes concurrent account creation/posting against that row. Read-side balance queries do not create an account; a party without one has zero balance.

Balance is **SUM(amount)**, not an inferred debit/credit field. Desktop [presentation:9](../../desktop/src/renderer/features/currentAccounts/presentation.ts#L9) calls a positive customer balance “Müşteriden Alacak,” a negative one customer advance/credit; a positive producer balance is “Müstahsile Borç,” a negative one advance/excess payment. Treasury balance independently sums signed treasury movements.

| Movement | Party ledger sign / meaning | Treasury effect |
| --- | --- | --- |
| CUSTOMER_SALE | Positive or zero: customer receivable increases | None at sale posting |
| CUSTOMER_COLLECTION | Negative: receivable decreases; can become customer advance | Positive collection receipt |
| PRODUCER_PURCHASE | Positive or zero: producer payable increases | None at receipt completion |
| PRODUCER_PAYMENT | Negative: payable decreases; can become advance | Negative payment |
| PRODUCER_SETTLEMENT | Positive or zero: producer payable increases by posted net payable | No treasury call in the inspected posting contract |
| CUSTOMER_SALE_REVERSAL / PRODUCER_PURCHASE_REVERSAL / PRODUCER_SETTLEMENT_REVERSAL | Exact negative original amount | None in these ledger calls |
| CUSTOMER_COLLECTION_REVERSAL | Exact positive original collection magnitude | Negative original collection magnitude |
| PRODUCER_PAYMENT_REVERSAL | Exact positive original payment magnitude | Positive original payment magnitude |
| CUSTOMER/PRODUCER_OPENING_BALANCE | Either nonzero sign; import amount establishes the party's initial receivable/payable or credit/advance | Independent of treasury opening |
| Party opening reversals | Exact opposite of original; nonzero | None in inspected correction call |
| Treasury OPENING_BALANCE | No party ledger effect | Strictly positive; money in |
| TREASURY_TRANSFER_OUT / IN | No party ledger effect | Equal negative / positive magnitude |
| TRANSFER_OUT_REVERSAL / IN_REVERSAL | No party ledger effect | Equal positive / negative original magnitude |

[FinancialLedgerService:73](../../backend/src/main/java/com/halerp/backend/financial/application/FinancialLedgerService.java#L73) normalizes HALF_UP to scale 2, rejects more than 17 integral digits, validates customer/producer type prefix and sign. Opening movements reject zero; ordinary financial sale/purchase/settlement postings may be zero. Collection/payment request DTOs and service checks require strictly positive amounts, at most two decimal places and the request ceiling of 1,000,000,000. Treasury normalizes HALF_UP to scale 2, rejects zero and excessive precision, and checks direction by type. Treasury opening DTO is less restrictive than collection/transfer DTOs on scale/ceiling, but ledger normalization still bounds stored amounts; this is not proof of financial precision loss.

[FinancialLedgerService.reverseMovement:48](../../backend/src/main/java/com/halerp/backend/financial/application/FinancialLedgerService.java#L48) finds the original by type/source, validates its organization/party/type, and negates the stored amount. It does not recalculate current document prices or rules. Financial reversal source becomes `FINANCIAL_MOVEMENT` / original movement UUID, with `reversalOfMovement` set. Unique original source and unique reversal-of keys prevent repeated posting/compensation. V25 and V50 widen V8's type/sign/link constraints for openings and settlements.

Treasury has no direct reversal-of column. Original and compensation share business reference type/UUID and account, distinguished by movement type; V20's unique provenance key allows one of each. Transfer reversal additionally verifies both original stored amounts. Financial domain exposes no amount mutation method, and inspected application paths append reversals; V20 also enforces treasury immutability with an UPDATE/DELETE rejection trigger. A corresponding financial database append-only trigger was not established in the inspected definitions; this is a protection difference, not a demonstrated application mutation defect.

Financial responses explicitly use TRY; desktop formats TL. Treasury has no currency field or conversion path. The implemented model is a single-currency ledger, not a multicurrency transfer engine.

## C. Customer account trace

The customer current-account list loads organization-owned master records and organization-wide balance summaries. Detail loads the customer, current balance and paged statement. The UI explicitly says branch selection does not filter the current account; selected branch is used for new transactions. Inactive customers remain readable but have new collection disabled; backend independently validates active customer/hierarchy on create. Sales risk blocking is not a collection prohibition in this implementation.

Already-reviewed [SaleService.complete:271](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L271) passes exactly the rounded final total, including signed commercial effects, to CUSTOMER_SALE. The same value is persisted by `sale.complete` immediately afterward in the same transaction. [SaleService.cancel:319](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L319) reverses that original movement by sale identity; draft cancellation posts no financial movement. Customer balance and statement sums include the original and reversal. No new amount omission or recomputation defect was found at this handoff.

Collection then reduces the party balance and increases the chosen treasury account. Cancellation compensates both. Current-account reads are organization-wide by design and guarded by controller customer ownership/role predicates; service-entrypoint reliance remains R1. Source labels resolve SALE/GOODS_RECEIPT/collection/payment/treasury-transfer business references within organization. Financial reversal/settlement/opening source labels are not resolved to a business number by the existing shared label query; raw fallback is a presentation limitation, not proof of a broken financial link.

## D. Producer account trace

Producer list/detail has equivalent organization-wide balances and statement handling, with ORG_ADMIN/MANAGER/CASHIER access rather than SALES. Inactive producers are readable but cannot receive new payments. Prior-reviewed [GoodsReceiptService.complete:279](../../backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptService.java#L279) computes rounded purchase subtotal plus signed commercial charge total, passes exactly `producerPayableAmount` to PRODUCER_PURCHASE at 296–299, and persists the same value at 300. Receipt reversal at 362–365 negates the original movement rather than recomputing costs. No new mismatch was established.

The bounded settlement posting call at [ProducerSettlementService:175](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L175) passes netPayableAmount to PRODUCER_SETTLEMENT with the settlement UUID and cutoff date. The reversal posting contract at 207–211 invokes the same original-based financial reversal with its correction date. This establishes ledger signs and query inclusion only; Stage 7 must establish settlement eligibility, calculation, lifecycle and UI correctness. Stage 5 C4 is unchanged.

## E. Collection workflow

AccountDetailPage → TransactionDialog uses the selected accessible branch, positive money text, date, payment method, compatible active treasury selector and optional bank/document reference/notes. Inputs are disabled during submission. A ref-backed submission lock and form-owned idempotency key protect duplicate local submissions and unchanged retry payloads. Backend @Valid DTO checks, role/party/branch authorization and scoped idempotency occur before the service call.

[FinancialTransactionService.createCollection:51](../../backend/src/main/java/com/halerp/backend/financial/application/FinancialTransactionService.java#L51) derives company/organization from the active branch, requires an active same-organization customer, normalizes positive amount and locks a treasury account. Treasury validates current organization, active account, branch compatibility and CASH→CASH / BANK_TRANSFER→BANK / CREDIT_CARD→POS / OTHER→OTHER. The collection is saved with a generated THS number. Party posting is `-amount`; treasury posting is `+amount`, both with the same collection date and source UUID. Audit and response belong to the transaction.

Treasury `recordBusinessMovement` is MANDATORY and FinancialLedgerService uses normal joining transactions. There is no REQUIRES_NEW side-ledger commit or exception suppression in this path. A failure writing either movement, status or audit rolls back the business record and both ledgers. Organization-wide treasury accounts are deliberately compatible with any authorized transaction branch: treasury movement branch is the **account branch**, possibly null, while collection stores the **transaction branch**. Date, absolute amount and business source agree; branch columns need not be identical under the existing account-scope model. See O for report attribution policy.

[cancelCollection:76](../../backend/src/main/java/com/halerp/backend/financial/application/FinancialTransactionService.java#L76) locks the collection, requires COMPLETED, appends treasury `-original collection amount`, invokes financial original-based compensation, changes status to CANCELLED and audits in one transaction. Legacy records without a treasury account skip treasury compensation; V21 deliberately adds nullable links without historical backfill. This is not evidence of a new one-ledger commit. Repeated cancellation rejects and unique movement sources are a second guard. Cancelling a collection requires active treasury and sufficient current balance for its outgoing compensation; policy is discussed in O.

## F. Producer payment workflow

The same dialog/request structure posts a selected branch's producer payment. [createPayment:102](../../backend/src/main/java/com/halerp/backend/financial/application/FinancialTransactionService.java#L102) validates active hierarchy, same-organization active producer, positive amount and compatible locked treasury account. ODM identity is server-generated. Both party and treasury amounts are `-amount`, with identical business date/source UUID. Treasury rejects insufficient funds while holding its account lock. Advance/excess producer payment is allowed and explicitly warned about by the UI; there is no current-account debt ceiling.

[cancelPayment:126](../../backend/src/main/java/com/halerp/backend/financial/application/FinancialTransactionService.java#L126) locks COMPLETED payment, writes positive treasury compensation, reverses exact original negative financial movement, saves CANCELLED and audits atomically. It does not require the producer to remain active for historical compensation. Payment cancellation still requires its treasury account active. No path inspected commits only one side or changes the preserved original date/amount/source.

## G. Treasury account / opening workflow

New account accepts name, CASH/BANK/POS/OTHER, organization-wide or owned accessible branch scope, and optional normalized code. Server derives current organization; branch-scoped creation checks organization, assignment, branch and company active flags. V51 intentionally accepts custom immutable codes and otherwise generates KSA numbers through the shared atomic allocator; UI help and DTO agree. This resolves Stage 2's deferred supplied-code policy question without changing that stage.

List is current-organization scoped and filters visible accounts, branch/type/active, including organization-wide accounts under any branch filter. Detail repeats current-organization and branch visibility checks. Activation/deactivation locks the account; deactivation requires ledger SUM exactly zero. No rename/retype/rebranch/delete API exists. Controllers restrict create/status/opening to ORG_ADMIN/MANAGER and read/statement to those roles plus CASHIER; service ownership/branch checks are independent of navigation visibility.

Opening locks the owned account and requires no treasury movements, calls the MANDATORY ledger for one positive OPENING_BALANCE referenced by account UUID, and audits. Concurrent/repeated requests serialize; the later one sees movements and rejects, including a retry after a lost response. It is duplicate-safe but does not replay the first success response. Opening must precede **any** movement, not merely another opening. No owned opening correction/reversal endpoint exists; the dialog explicitly calls it immutable. Missing correction capability is a business question, not an assumed defect. The successful opening does leave the already-mounted statement stale (C5).

## H. Treasury transfer workflow

New transfer selects two visible active accounts, amount/date/notes and shows advisory balances; user checks a confirmation then submits with synchronous lock/idempotency identity. Account-loading failures are currently unhandled (C8). Backend DTO rejects absent/equal-invalid references, nonpositive/overprecision/oversized amounts; service additionally rejects equal IDs.

[TreasuryTransferService.create:4](../../backend/src/main/java/com/halerp/backend/treasury/application/TreasuryTransferService.java#L4) locks both accounts via a native `ORDER BY id::text FOR UPDATE` query, then verifies organization, active account and branch access. Cross-company/branch transfers within the current organization are permitted if both accounts are accessible; treasury accounts have no currency/company field. It checks sufficient source balance under lock, creates an immediately COMPLETED KTR document, appends equal negative source and positive destination movements with the same date/reference UUID, and audits atomically. There is no transfer DRAFT/edit/complete endpoint; those lifecycle steps do not exist here.

Reversal locks the transfer, checks current organization and COMPLETED, locks the same pair in the same order, repeats active/access checks, verifies both original amounts and sufficient destination funds, and appends opposite original magnitudes. Status becomes REVERSED with audit in the same transaction. Repeated reversal rejects and unique provenance guards each side. Original movements and document values remain preserved. UI detail lacks pending reversal state, so repeated clicks can send redundant requests, but server locks/status/unique keys prevent demonstrated duplicate compensation.

Collection/payment, opening, activation and transfer all use the treasury account lock before balance-dependent decisions/writes. Two-account transfer order is deterministic in create/reverse. Ordinary business posting locks one treasury account, then obtains its party-account upsert; no opposite financial→treasury locking path was established in the inspected callers. Runtime contention/deadlock guarantees are not asserted without tests. No confirmed stale-balance overspend or partial transfer was found.

## I. Balance / statement / query reconciliation

| Query | Source behavior / result |
| --- | --- |
| Financial single-party balance and movements | Organization + party type/UUID resolves account; SUM and rows include all movement types. Controller guards party ownership. |
| Financial organization lists/dashboard repository summaries | Party organization joins account organization/type/UUID; no movement-type restriction. Reversals, openings and settlements are included. No branch balance is claimed. |
| Financial statement | Opening sums all rows strictly before `from`; period includes all rows inclusively from/to; closing = opening + period. Row movement-type filter intentionally does not change balance totals (`null` passed at FinancialQueryService:135). |
| Treasury balance/list summary | Account SUM includes all movement types; list summary scoped to account organization and visible accounts. |
| Treasury statement | Owned/visible account; same inclusive period and before-from opening formula. Movement-type filter affects rows, not totals. |
| Statement order/pagination | Descending business date, creation time, UUID; page ≥0, size 1–100. Empty account has zero opening/period/closing. Date inversion rejected. |
| Branch-attributed receivable/payable/risk report boundary | **C1:** original reference whitelist excludes financial reversals and settlement postings when `allBranches=false`. ORG_ADMIN organization-wide branchScope bypass includes all rows. |

With no row-type filter, summing all statement pages reproduces the period movement total; opening plus period reproduces balance as of `to`. With a movement-type filter, the visible rows intentionally do not sum to the all-type balance cards. AccountDetailPage help explicitly explains all-period balance totals. Independent balance/list/statement reads can observe different instants during concurrent posting; no shared read snapshot across their separate HTTP calls is claimed.

The prior report allegation is **confirmed only for the branch-scoped report query**, not FinancialMovementRepository's organization balance/statement sums. [AdvancedReportService:5](../../backend/src/main/java/com/halerp/backend/report/application/AdvancedReportService.java#L5) recognizes SALE, GOODS_RECEIPT, CUSTOMER_COLLECTION and PRODUCER_PAYMENT originals. Financial reversals use FINANCIAL_MOVEMENT, and settlement postings use PRODUCER_SETTLEMENT; neither can satisfy that branch predicate. Controller balance/risk requests have no branch parameter, so non-ORG_ADMIN callers use their assigned-branch scope via `base`. Those reports differ from the intentionally organization-wide current-account screens. Full reporting review remains deferred.

The desktop settlement-type allegation is **confirmed** (C2), also affecting opening movements. Treasury enum/labels include all nine backend treasury types. No customer-vs-producer sign inversion was found in current-account balance labels. CSV/PDF collection over 10,000 rows silently truncates (C7).

## J. Confirmed defects

### S6-C1 — Medium: branch-scoped financial reports omit compensations and settlement postings

- **Exact file/method:** [AdvancedReportService.java:5](../../backend/src/main/java/com/halerp/backend/report/application/AdvancedReportService.java#L5), `FINANCIAL_MOVEMENT_SCOPE`; `receivables` at 14 and `risk` at 15; branch parameterization at 16. This is a bounded reporting dependency finding, not full reporting coverage.
- **Source evidence:** Scope recognizes only four original reference types. [FinancialLedgerService.java:65](../../backend/src/main/java/com/halerp/backend/financial/application/FinancialLedgerService.java#L65) writes reversals with FINANCIAL_MOVEMENT/original UUID. Settlement ledger call at ProducerSettlementService:175–178 writes PRODUCER_SETTLEMENT/settlement UUID. Both report queries SUM only rows admitted by that scope. AccessControlService:149–165 produces a non-wide assigned-branch scope for non-ORG_ADMIN callers; ReportController:34–38/46–48 reaches these queries and exports.
- **Realistic scenario:** A branch-assigned cashier sees a 100 TL sale, then its valid cancellation. Current account is 0; branch-attributed receivables/risk report remains 100 because the -100 reversal is excluded. Separately, a 300 TL consignment payable posted by settlement is absent from that branch's payable report; a 30 TL payment is included, making the report -30 instead of 270 (and potentially hiding the party under positiveOnly). An organization-wide ORG_ADMIN report includes these types.
- **Affected data/workflow:** Report rows, totalBalance/receivableTotal, positive-only filtering and CSV reports; ledger postings themselves remain correct.
- **Smallest safe correction:** Attribute reversals through their original movement's business source; add settlement-reference branch attribution using settlement ownership/branch. Preserve current organization/assignment gates. Define organization-wide opening attribution separately rather than arbitrarily assigning it to a branch.

### S6-C2 — Low: current-account enum, labels and filters omit six valid movement types

- **Exact file/component:** [types.ts:6](../../desktop/src/renderer/features/currentAccounts/types.ts#L6), `FinancialMovementType`; [format.ts:9](../../desktop/src/renderer/features/currentAccounts/format.ts#L9), `movementLabels`; [AccountDetailPage.tsx:171](../../desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx#L171), `movementOptions`; table label lookup at FinancialMovementTable:13 and export lookup at AccountDetailPage:122.
- **Source evidence:** Desktop declares only eight legacy types. Backend FinancialMovementType:8–17 adds four opening types and PRODUCER_SETTLEMENT / PRODUCER_SETTLEMENT_REVERSAL; statement returns them without narrowing. Label lookup has no fallback.
- **Realistic scenario:** A producer with confirmed settlement and its reversal sees their amounts in balance/statement but empty movement badges and export labels; cannot select those types in filters. Imported customer/producer opening and correction rows have the same problem.
- **Affected balances/workflow:** Amounts remain included; statement identification, type filtering and CSV interpretation are incomplete.
- **Smallest safe correction:** Add all six backend values, explicit Turkish labels and party-appropriate options; provide a safe unknown-type fallback. No settlement calculation/UI implementation change is needed.

### S6-C3 — Medium: current-account detail can post to a route party different from the displayed party

- **Exact file/component:** [AccountDetailPage.tsx:50](../../desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx#L50), `load` through 61; `submit` at 72–77; retained render/actions at 111–114/166. App.tsx:104/106 supplies unkeyed detail components.
- **Source evidence:** Route UUID is read separately from retained party state; loading does not clear/associate party identity; overlapping loads have no request-generation check. UI still renders/action-enables an old party while loading. Submission uses current `partyId`, not a verified match to `party.id`. An already-open dialog is reset on branch change only, not party route change.
- **Realistic scenario:** Detail A is loaded, user navigates to B, and B's request is delayed, or A's earlier response resolves after B. Header/balance show A while route is B. Operator submits a collection/payment believing it applies to A; request posts to B if B is an active owned party. Backend correctly authorizes B and cannot infer the UI identity mistake.
- **Affected balances/workflow:** Wrong customer's receivable/advance or wrong producer's payable/advance, plus treasury movement and business document.
- **Smallest safe correction:** Reset party/balance/statement/dialog/cancel/export state on route/type change, ignore obsolete responses, and require loaded party UUID/type to match the current route before mutations/exports. Capture that verified identity for the pending request.

### S6-C4 — Medium: treasury detail retains actionable old accounts/transfers across routes

- **Exact file/component:** [TreasuryPages.tsx:37](../../desktop/src/renderer/features/treasury/TreasuryPages.tsx#L37), detail wrapper; `TreasuryAccountDetailCore` load/toggle/actions at 39–41; [TreasuryTransferPages.tsx:10](../../desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx#L10), `TreasuryTransferDetailPage`. Routes at App.tsx:113–114 are unkeyed.
- **Source evidence:** Account/transfer loads neither clear retained entity/modal state nor ignore obsolete responses. Errors retain the old entity. Account status/opening and transfer reversal use retained `row.id`; the account statement independently takes the current route `accountId`. No loaded-route equality gate exists.
- **Realistic scenario:** Navigate account A → B while loading or after B load fails. B's statement can appear beneath A's retained header/balance and A's opening/status actions. An opening entered while examining B's statement posts to A. Transfer A → B can leave A's reverse action available after a failed/late load.
- **Affected balances/workflow:** Wrong treasury account opening/status change or wrong transfer reversal; inconsistent account header/statement identity. Backend still checks ownership/lifecycle and prevents unauthorized/duplicate movement; those protections do not correct the selected-record error.
- **Smallest safe correction:** Reset/key account/transfer detail and dialog state by route; reject stale responses; render actionable detail only for a matching loaded ID and disable actions during route loading. Ensure statement identity matches the same verified account.

### S6-C5 — Low: successful treasury opening leaves its statement unchanged

- **Exact file/component:** [TreasuryPages.tsx:37](../../desktop/src/renderer/features/treasury/TreasuryPages.tsx#L37), detail wrapper; opening success at 41; [TreasuryStatementSection.tsx:8](../../desktop/src/renderer/features/treasury/TreasuryStatementSection.tsx#L8), load effect dependencies.
- **Source evidence:** Opening success updates only the detail core's row and closes its dialog. Its sibling statement reloads only when accountId/applied filters/page change; no mutation revision/invalidation flows to it.
- **Realistic scenario:** Load an empty account with a zero statement; add opening 1,000 TL. Header balance becomes 1,000, but statement shows no opening movement and zero closing balance. Immediate statement export fetches new rows while using retained zero summary metadata.
- **Affected balances/workflow:** Detail/statement/CSV summary consistency after first posting; stored ledger is correct.
- **Smallest safe correction:** Publish a successful mutation revision or shared refresh callback to reload both account and statement and use freshly fetched summaries for exports.

### S6-C6 — Low: cancelled collections/payments remain offered for cancellation in filtered or paged statements

- **Exact file/component:** [FinancialMovementTable.tsx:8](../../desktop/src/renderer/features/currentAccounts/components/FinancialMovementTable.tsx#L8), `reversed`/`cancellable`; AccountDetailPage:160 passes only the visible page.
- **Source evidence:** Cancellation availability derives exclusively from reversal IDs found in the current supplied rows. Filtering by CUSTOMER_COLLECTION / PRODUCER_PAYMENT necessarily excludes the reversal type; pagination can put the original and reversal on separate pages. No source-status/already-reversed flag is returned on the original row.
- **Realistic scenario:** Cancel a collection, then filter statement to collections. The preserved original again displays “Tahsilatı İptal Et”; request fails because the document is CANCELLED. Producer payments behave identically.
- **Affected balances/workflow:** Misleading lifecycle action and avoidable conflict; no second compensation succeeds.
- **Smallest safe correction:** Return authoritative cancellation eligibility/original reversal status per row independent of row filters/pages, and use it for action visibility. Preserve backend lock/status/unique guards.

### S6-C7 — Low: statement exports silently stop at 10,000 movements while claiming the complete period

- **Exact file/method:** [AccountDetailPage.tsx:84](../../desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx#L84), `fetchAllMovements` loop 87–93; [TreasuryStatementSection.tsx:8](../../desktop/src/renderer/features/treasury/TreasuryStatementSection.tsx#L8), `allMovements` loop.
- **Source evidence:** Both iterate at most 100 pages of size 100 and return accumulated rows even if the last response says `last=false`. Export surfaces call these helpers with “Dönemin tüm hareketleri” and no truncation indication/error. Backend page cap is 100; no backend total-period cap exists on statements.
- **Realistic scenario:** A multi-year customer/producer or treasury statement contains 10,050 movements. PDF/CSV claims all-period rows, exports only the first 10,000, and retains full-period opening/closing summary. Missing historical amounts cannot reconcile with the claimed row set.
- **Affected balances/workflow:** Shared/exported statements and reconciliation; database balances are unchanged.
- **Smallest safe correction:** Enforce and clearly reject an explicit export limit before returning incomplete data, or page to completion under an agreed bounded-export contract. Never present silent truncation as a full statement.

### S6-C8 — Low: new treasury transfer hides account-selector request failures

- **Exact file/component:** [TreasuryTransferPages.tsx:9](../../desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx#L9), `NewTreasuryTransferPage` account-loading effect.
- **Source evidence:** `treasuryApi.list(...).then(setAccounts)` has no catch/loading/error assignment. `accounts` starts empty; only save/submit failures set the displayed error. No selector-load retry is supplied.
- **Realistic scenario:** Account list request fails due to a temporary connection failure or backend error. Transfer form appears with empty selectors and no error; operator cannot distinguish failure from absence of accounts or recover in the page.
- **Affected balances/workflow:** Transfer creation blocked without actionable explanation; no ledger mutation.
- **Smallest safe correction:** Handle the selector promise with loading/error state and retry; disable submission until options load successfully.

## K. High-confidence risks requiring later verification

| Risk | Source evidence / limit | Next verification / minimal direction |
| --- | --- | --- |
| **S6-R1 / Medium — financial service entrypoints rely on controller scope/role gates** | FinancialQueryService:49–103 loads UUID/org arguments without CurrentUser validation. FinancialTransactionService:51/102 checks party against branch-derived org, not caller branch assignment; cancel:76/126 relies on controller branch access. TreasuryLedgerService:26 checks current organization/active account but not branch assignment. Audit indirectly rolls back foreign-org mutations; it does not supply role/branch policy. Actual HTTP FinancialController has independent role/owner/branch guards. | Stage 1 R1 strengthened, no newly reachable HTTP IDOR established. Keep guarded callers; add narrow owner/branch contracts for public request-facing application entrypoints or explicitly isolate trusted internal ledger operations. Treasury account/transfer services already repeat owner/access checks, but mutation roles remain at controllers. |
| **S6-R2 / Low — active-party/hierarchy decision is not serialized with deactivation** | FinancialTransactionService activeBranch:151–155 and customer/producer reads at 54/105 use unlocked findById; account lock serializes treasury funding but not party/branch deactivation. | If policy requires active at commit, interleave deactivation with collection/payment create before choosing master/branch lock or version validation. Current source does validate active at the check; a runtime race was not demonstrated. Historical cancellation need not require the party active. |
| **S6-R3 / Low — overlapping filter/page/list requests can retain out-of-order results** | AccountsListPage:22–32, TreasuryPages:23, TreasuryStatementSection:8 and TreasuryTransferPages:8 have no latest-request check. Treasury statement/transfer pagination remains clickable during fetch; refresh/filter state and returned data may diverge. | Delay/reorder requests and assert newest party/filter/page/account identity. Apply a small request generation/abort guard and pending pagination policy. Wrong-route mutations are already confirmed separately as C3/C4; this risk concerns list/filter/period presentation. |
| **S6-R4 / Low — treasury account create has no retry identity** | TreasuryController:7 and treasury API:14 do not use CreateSubmissionService/key. NewTreasuryAccountPage:33 uses only React busy state. Blank code yields a fresh generated KSA code for each request; explicit code uniqueness is a guard only for that supplied code. | A lost success followed by retry can create two separate accounts with identical name/scope and distinct generated codes. Decide whether account-creation retries require replay identity; if so use the existing narrow submission mechanism. Do not deduplicate intentional accounts by name. No duplicate ledger posting follows merely from this risk. |
| **S6-R5 / Low — some treasury form fields remain editable during a pending save** | NewTreasuryAccountPage:34, OpeningBalanceDialog:44 and NewTreasuryTransferPage:9 disable action buttons but not form inputs. Success navigates/closes and clears dirty state without comparing edits made after request capture; transfer reverse dialog always passes busy=false at :10. | Verify delayed save plus input edits/navigation. Freeze inputs while posting or preserve an explicit request snapshot and unsaved changes until resolved; add actual pending state to reverse confirmation. Server locking/unique keys prevent repeated reversal, so no duplicate compensation defect is asserted. |

## L. Correct protections worth preserving

- Organization/party/type account uniqueness with atomic resolution; BigDecimal two-decimal normalization and explicit movement signs; account-owned balances derived entirely from ledger sums.
- Exact original financial compensation, unique source/reversal keys and SQL type/sign/link constraints; original amounts/history preserved after cancellation.
- Collection/payment atomic business record, two ledgers, audit and submission receipt; MANDATORY treasury participation; nullable legacy treasury links handled deliberately.
- Treasury account lock before sufficient-balance checks, opening eligibility and deactivation; deterministic UUID-string lock order for transfers and reversals; paired equal-magnitude transfer sources and original checks.
- Current organization + branch visibility enforced inside treasury account/transfer services; branch-derived company/org and active same-org party checks for new financial operations; payment method/account type matching.
- Server-generated immutable THS/ODM/KTR/KSA identities; atomic allocator, per-organization uniqueness and deliberate custom treasury-code policy.
- Complete treasury movement enum/labels, clear customer/producer balance semantics, explicit advance warnings, organization-wide current-account scope notices and advisory treasury projections.
- Independent backend authorization regardless of hidden navigation; create keys bound to actor/org/operation/payload; synchronous UI submission lock in collection/payment/transfer creation.

## M. UI / backend contract findings

| Desktop navigation → route/action | Backend/controller and service | Assessment |
| --- | --- | --- |
| Cari: ORG_ADMIN/MANAGER/SALES/CASHIER → customer list/detail | Customer balance/statement/list reads same roles + owner/org guard | Roles/scope match. No route-specific role guard is needed as the sole mechanism; backend rejects direct unauthorized calls. C3 affects entity identity. |
| Producer current account tab/detail: ORG_ADMIN/MANAGER/CASHIER | Producer financial reads same roles + owner/org guard | Matches financial role visibility; directly forcing SALES route does not authorize backend data. Settlement link points to Stage 7 surface, not reviewed here. |
| Collection/payment buttons same three mutation roles, active party and selected branch | Controller same roles + party/branch; service active hierarchy/party/treasury validation | Matches create contract. Risk-blocked customer warns but collection remains allowed; risk blocks sales, not collections. No UI-only authorization. |
| Cancellation from movement table | Controller branch access; locked COMPLETED source; exact compensations | Backend safe; page/filter-derived UI eligibility is wrong (C6). Organization-wide statement can show another branch's original while controller correctly denies cancellation without that branch access. |
| Treasury read navigation/access wrapper three roles; admin create/status/opening/transfer actions | Reads three roles; mutations ORG_ADMIN/MANAGER; services owned account/pair access | Visibility/action roles align. C4 retains stale entities; C5 statement invalidation; C8 selectors fail silently. |
| Type filters/labels and statements/export | Backend financial types include openings/settlements; treasury types match | C2 financial enum mismatch. Balance totals are deliberately unfiltered by movement type. C7 export row limit is silent. |

Collection/payment request IDs, dates, amount text and enums agree with backend DTOs. `FinancialTransactionResponse` is a used-field desktop projection of the two backend responses and omits unused party/date fields; that alone is not a defect. No server financial amount is recomputed from the UI's projected balance. Selectors are advisory; backend revalidates active/scope/type and funds. Transfer UI does not fully reproduce backend decimal/date validation, but server errors are enforced and displayed on submit; missing selector error handling is C8.

Large backend NUMERIC(19,2) values and shared formatMoney's Number conversion remain the prior decimal presentation/wire risk. CurrentAccountsList uses bigint cents for total accumulation, but a value already rounded during JSON number parsing cannot be restored. Treasury statement output also converts outgoing amount to Number/Math.abs. No stored-ledger precision defect was established; a wire representation/maximum-display contract still needs verification. Current-account transaction dialogs do not participate in global dirty navigation guards, and branch changes deliberately close them; unsaved dialog retention is a business/UX question.

## N. Prior-stage follow-up

| Prior item | Stage 6 evidence / status |
| --- | --- |
| Stage 1 R1 service authorization | Strengthened for financial public read/write entrypoints (S6-R1); controller guards preserved, no confirmed new HTTP bypass. Treasury account/transfer owner/access checks mitigate locally; trusted treasury ledger helper still relies on its guarded caller for branch policy. |
| Stage 1 R2 active/scope semantics | New collection/payment checks hierarchy active; new branch-scoped treasury account checks branch/company active. AdvancedReportService consumes branchScope booleans correctly, including no-access sentinel behavior; its movement attribution is separately defective C1. Existing inactive branch/account historical access and transfer/cancellation policy remain open. |
| Stage 2 numbering policy | V51, request DTO/service and UI explicitly permit custom treasury codes while generating blank ones; resolved locally. Collection/payment/transfer identities remain server-generated. Prior Stage 2 findings unchanged. |
| Stage 3 receiving financial handoff | Final persisted producer payable equals PRODUCER_PURCHASE amount; receipt reversal negates original. No omitted/duplicated commercial charge found in these inspected handoffs. |
| Stage 4 locking context | Treasury has its own account locks and deterministic paired order. No inventory or FIFO work reopened; no stale draft edit lifecycle exists in immediate collection/payment/treasury transfer documents. |
| Stage 5 sale financial handoff | Final sale amount equals CUSTOMER_SALE; cancellation uses original reversal. Existing unrelated sale findings unchanged. |
| Stage 5 C4 settlement boundary | Ledger type/net-payable/sign/link inspected only. C4 remains recorded and is deferred to Stage 7; no eligibility/calculation/confirmation/reversal lifecycle follow-up claimed here. |
| Prior broad-audit balance omission allegation | Confirmed branch-attributed report query C1; rejected for owned organization-wide financial balance/statement sums. |
| Prior desktop settlement enum allegation | Confirmed C2, expanded to opening movement types; treasury types are complete. |
| Recurring Stage 2–5 route/state pattern | Confirmed new current-account and treasury instances C3/C4; prior stage records unchanged. |

## O. Unresolved business-rule questions

1. Are assigned-branch financial reports intended to be branch-attributed while current accounts remain organization-wide? Whatever that choice, originals and their compensations must share attribution, and settlement branch sources must be included in a payable report. How should organization-wide imported opening balances be attributed?
2. Should treasury movement.branch denote account scope, as implemented, or the transaction's branch? Organization-wide accounts create null treasury branch even for branch collections/payments; source documents preserve their branch. Do future reports require both fields? Transfers between companies are within organization; no company ledger/currency exists.
3. Should historical collection/payment/transfer compensation require accounts active and outgoing funds available? Current source does. Reactivation or restoring funds can permit correction; inability to cancel under those conditions is not classified as a bug without policy. Should transfer proceed using an active account attached to a now-inactive branch/company? Creation validates account and branch access, not branch/company active state.
4. Is an immutable positive treasury opening without correction endpoint sufficient? Current-account imported openings permit both signs and have separate original-based correction. The two concepts should not be assumed interchangeable.
5. Is two-decimal TRY the complete supported currency/precision contract? Are maximum NUMERIC values expected in desktop statements? Should treasury opening align its DTO scale/ceiling with collection/transfer requests?
6. Should account creation replay lost-response retries, and should collection/payment/transfer idempotency remain optional for non-desktop clients? A new UUID source is a new event; source uniqueness is not semantic deduplication by amount/date.
7. Should dirty transaction/opening dialogs block branch/route/window navigation? Which account/statement refresh guarantees are expected after other operators post concurrently? Decide this separately from confirmed wrong-entity mutations and missing successful-opening invalidation.

## P. Minimal corrections

No correction was implemented. Correct C3/C4 first with loaded-route identity gates, stale-response rejection and reset/keyed modal state. Correct C1's original/reversal/settlement source attribution while retaining organization and branch predicates. Add C2's six enum/label/filter entries. Then invalidate the statement after opening (C5), expose authoritative original cancellation state (C6), enforce an explicit complete-export limit (C7), and handle selector loading errors (C8).

For R1, define narrow request-facing service access contracts without adding request-role restrictions indiscriminately to trusted shared ledger helpers. Resolve active-at-commit, account retry identity, pending-input and history/funds policies before broader locking or lifecycle changes. Preserve existing atomicity, source uniqueness, original compensation, treasury locks and immutable numbering. No new infrastructure or provider integration is needed for these corrections.

## Q. Regression tests to add later

Tests were **not run or added**. Future tests should establish actual invariants rather than mirror implementation:

| Area | Required scenario / assertion |
| --- | --- |
| Signs and amounts | Customer sale/collection and producer purchase/payment/settlement, both signs of party opening, each reversal; party type mismatch, zero/negative inputs, 2-decimal HALF_UP boundary and maximum precision. Stored reversal = exact negated original, not recalculated price. |
| Cross-ledger atomicity | Inject failure after party movement, after treasury movement and at audit/status save for collection/payment create/cancel; neither ledger/document/submission receipt commits alone. Legacy nullable treasury link handled without fabricated cash movement. |
| Replay and cancellation | Same org/actor/operation/key/payload retry including lost success replays one create; changed payload rejects. Parallel cancel/reverse adds one compensation per original/pair. No-key/new-key semantics explicit. |
| Treasury contention | Parallel payments/transfers/opening/deactivation use locked balances, no overspend where policy applies. Opposite-direction transfers use deterministic lock order; exactly equal paired magnitudes survive failure/retry. |
| Ownership/access | Foreign party/branch/treasury/transfer IDs; same-tenant unassigned branch; organization-wide account; wrong payment type; inactive account/party/hierarchy; direct service callers under the agreed boundary contract. |
| Reconciliation / C1 | Cancelled sale/receipt/collection/payment contributes zero net for the same attributed branch. Settlement + settlement reversal included by their original branch; no branch assignment excludes all. ORG_ADMIN wide sums match owned account sums. Opening attribution covered once policy is agreed. |
| Statements | All pages sum to inclusive period; opening strictly before from; closing = opening + all-type period. Filtered rows do not alter full balance summaries. Date inversion, stable tie ordering, empty pages, separate concurrent-read expectations. |
| C2 / C6 | Every backend financial type has label/filter/export handling. Already-cancelled original has no cancellation action when reversal is on a different page or excluded by movement-type filter. Backend still rejects repeat cancellation. |
| C3 / C4 | A→B route change with delayed/failed B and late A response: header/statement/modal/target share verified current ID; no old collection/payment/opening/status/transfer reverse request can run. Route/type changes clear retained dialogs/export rows. |
| C5 / C7 / C8 | Opening success refreshes header and statement/export summaries. 10,001+ statement rows either export completely or explicitly reject. Transfer selector failure is visible/retryable; no empty-success appearance. |
| UI pending / R3–R5 | Reordered list/filter/page requests cannot overwrite newer results. Save delay plus edits/navigation preserves agreed input state; transfer reverse pending blocks duplicate UI sends. Blank-code treasury create lost-response retry follows agreed account identity contract. |
| Upstream amounts | Completed sale stored total = CUSTOMER_SALE; receipt stored producerPayableAmount = PRODUCER_PURCHASE, with signed commercial effects. Cancellation/reversal exactly compensates original; broader settlement calculation remains Stage 7. |

Only `docs/review-stage-6/` files were created: this report, workflow trace, per-file lists/ledgers/metrics and static text/record helpers. No migrations added, no application/architectural changes. Commands used: read-only Git status/rev-parse/diff; `rg` discovery/source searches; `type` documentation; Python text reading/CSV/hash/document consistency generation; `apply_patch` for Stage 6 documentation/helpers. Some discovery guesses/range calls were corrected; truncated source reads were reread before credit. No application imports or application checks were executed. Remaining concerns are K/O and the deferred modules, including Stage 7 settlement. **Stop here; approval is required before Stage 7.**
