# Stage 6 workflow and endpoint trace

Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`. Source-only trace; no application execution. This supplements sections B–I/M of [README.md](README.md). [context-files.csv](context-files.csv) distinguishes prior-reviewed and pending boundary excerpts from full Stage 6 files.

## Financial endpoint-to-desktop contract

Controller: [FinancialController.java](../../backend/src/main/java/com/halerp/backend/financial/api/FinancialController.java). Client: [currentAccounts/api.ts](../../desktop/src/renderer/features/currentAccounts/api.ts).

| Endpoint / controller method line | Desktop API and consumer | Authorization / application path |
| --- | --- | --- |
| POST `/api/customers/{customerId}/collections`, 27–34 | createCollection:27 → AccountDetailPage.submit:72 | ORG_ADMIN/MANAGER/CASHIER + customer ownership + transaction branch access → CreateSubmissionService → createCollection:51 |
| POST `/api/collections/{id}/cancel`, 36–39 | cancelCollection:28 → AccountDetailPage.cancel:100 | Same three roles + collection branch access → cancelCollection:76 |
| POST `/api/producers/{producerId}/payments`, 41–48 | createPayment:29 → AccountDetailPage.submit:72 | Same three roles + producer ownership + transaction branch access → submission receipt → createPayment:102 |
| POST `/api/producer-payments/{id}/cancel`, 50–53 | cancelPayment:30 → AccountDetailPage.cancel:100 | Same three roles + payment branch access → cancelPayment:126 |
| GET `/api/customers/{id}/balance`, 55–58 | customerBalance:21 → AccountDetailPage.load:50 | Three roles + SALES, customer ownership → FinancialQueryService.customerBalance:49 |
| GET `/api/customers/{id}/financial-movements`, 60–63 | customerMovements:22; current detail uses paged statement | Same customer-read roles/owner → customerMovements:55, legacy unpaged history |
| GET `/api/producers/{id}/balance`, 65–68 | producerBalance:24 → AccountDetailPage.load | Three roles, producer ownership → producerBalance:61 |
| GET `/api/producers/{id}/financial-movements`, 70–73 | producerMovements:25; current detail uses statement | Same producer-read roles/owner → producerMovements:67, legacy unpaged history |
| GET `/api/customers/{id}/statement`, 75–81 | customerStatement:23 → detail/filter/pagination/export | Customer-read roles/owner → customerStatement:74 → common statement:122 |
| GET `/api/producers/{id}/statement`, 83–89 | producerStatement:26 → detail/filter/pagination/export | Producer-read roles/owner → producerStatement:84 → common statement |
| GET `/api/organizations/{id}/customers/balances`, 91–94 | customerBalances:17 → AccountsListPage.load:22 | Customer-read roles + current organization → customerBalances:92 |
| GET `/api/organizations/{id}/producers/balances`, 96–99 | producerBalances:20 → AccountsListPage.load | Producer-read roles + current organization → producerBalances:99 |

Master customer/producer list/detail reads use previously reviewed master-data endpoints; only their financial consumers receive new coverage. No generic manual financial-entry, financial account create, collection/payment edit or individual transaction GET endpoint exists in FinancialController. Collection/payment creation is immediate COMPLETED, not a draft workflow. Location headers identify the created UUID but are not evidence of an implemented GET transaction detail screen.

## Treasury endpoint-to-desktop contract

Client: [treasury/api.ts](../../desktop/src/renderer/features/treasury/api.ts). TreasuryAccess wraps three read roles; canAdminTreasury exposes ORG_ADMIN/MANAGER mutations. Backend enforcement remains independent.

| Endpoint / controller line | Desktop function / consumer | Application validation and writes |
| --- | --- | --- |
| GET `/api/treasury/accounts`, TreasuryController:5 | list:12; TreasuryListPage and new transfer; currentAccountsApi.treasuryAccounts:14 for transaction dialog | TreasuryAccountService.list:14–17: current org, visible accounts, optional accessible branch/type/active, organization-wide account inclusion |
| GET `/api/treasury/accounts/{id}`, :6 | get:13 → TreasuryAccountDetailCore.load:40 | owned/current-org/branch-visible account; all-movement balance and opening eligibility |
| POST `/api/treasury/accounts`, :7 | create:14 → NewTreasuryAccountPage.submit:33 | current-org + accessible active branch/company if supplied; normalized/custom or generated code; save/audit |
| PATCH `/api/treasury/accounts/{id}/active`, :8 | setActive:15 → detail.toggle:40 | locked owner/visibility; deactivation requires zero SUM; audit |
| POST `/api/treasury/accounts/{id}/opening-balance`, :9 | openingBalance:16 → OpeningBalanceDialog/detail:41/44 | locked account before any movement; positive normalized opening, account reference, audit |
| GET `/api/treasury/accounts/{id}/statement`, TreasuryStatementController:2 | statement:17 → TreasuryStatementSection:8 | TreasuryQueryService:27 checks dates, accounts.get owner/access, opening/period/closing and paged rows |
| POST `/api/treasury/transfers`, TreasuryTransferController:2 | createTransfer:20 → NewTreasuryTransferPage.save:9 | two controller account access guards + two service owner/access checks; ordered account locks, positive DTO amount, sufficient source balance, paired movements/audit; submission key replay |
| GET `/api/treasury/transfers`, same physical line | transfers:18 → TreasuryTransferListPage:8 | current org + each account branch visibility via assignment query, filters, bounded page, stable order |
| GET `/api/treasury/transfers/{id}`, same line | transfer:19 → TreasuryTransferDetailPage:10 | current org + both account branch access; no active requirement for reading history |
| POST `/api/treasury/transfers/{id}/reverse`, same line | reverseTransfer:21 → detail confirmation:10 | locked COMPLETED transfer; ordered pair, owner/active/access, both originals verified, sufficient destination funds, paired compensation/status/audit |

There is no owned manual treasury cash-in/out mutation endpoint, treasury transfer draft/edit/complete, opening reverse/correction, account retype/rebranch/rename/delete endpoint. Do not count absent lifecycle steps as implemented workflows.

## Collection / payment transaction sequence

1. Desktop loads current-organization party and organization-wide balance/statement. Selected branch identifies new transaction scope. Compatible active treasury options are fetched with that branch; method changes clear the chosen account.
2. Dialog validates positive money text, at most two decimals, date and selected account. Parent synchronous submission lock and form-owned retry key prevent duplicate UI create requests. Pending inputs are disabled here.
3. Controller validates DTO, role, party ownership and branch access; optional key is scoped to actor/org/operation and payload. CreateSubmissionService's transaction joins the business service.
4. FinancialTransactionService derives organization/company from active branch, validates owned active party, normalizes positive amount, and obtains a locked current-org active/type-compatible treasury account. A branch-specific account must equal transaction branch; a global account is deliberately compatible.
5. Save COMPLETED collection/payment with immutable generated business number. Append party movement with source document UUID and negative amount; append treasury movement with that same UUID/date and collection positive or payment negative amount. Outgoing treasury balance checked under lock.
6. Audit, response and submission receipt commit with both ledgers. Any downstream local exception rolls back all participating writes. No network call occurs.
7. Cancellation controller guards source branch; service locks source and requires COMPLETED. Treasury compensation uses stored source amount/date/account/method; party compensation reads/negates actual original financial movement and links its UUID. Save CANCELLED/audit in the same transaction. Repeated cancellation rejects; legacy nullable treasury association skips the treasury side deliberately.
8. Reload detail after successful create/cancel. Displayed customer and producer directions follow signed SUM. C3 is the wrong-route identity gap; C6 is page/filter-local cancellation eligibility. They do not negate backend atomicity.

## Treasury opening / lifecycle sequence

Create account → generated KSA or deliberately supplied normalized immutable code → optional owned active branch scope → list/detail. New accounts start active. Deactivation locks and requires zero ledger sum; activation does not delete history. Opening is one positive immutable movement, before any other account movement. Lock and movement/source constraints prevent repeated opening. There is no replayed success or correction endpoint. C5 is missing statement invalidation after successful opening; C4 is retained wrong-route detail/modal state. Both are UI integrity defects with correctly persisted backend movements.

## Transfer sequence and conservation

Draft UI inputs (no backend draft) → active scoped accounts → advisory projected balances → confirmation → keyed create request. Controller guards both account IDs. Service locks accounts ordered by UUID text, validates tenant/access/active, checks source funds, saves one COMPLETED KTR document, writes OUT=-A and IN=+A, audits. V22 composite account/org foreign keys and source≠destination/positive amount/status checks reinforce service validation. Total net treasury change across the pair is zero.

Reverse → transfer lock/status → same ordered accounts → current access/active → verify OUT=-original A and IN=+original A → sufficient destination funds → OUT_REVERSAL=+A, IN_REVERSAL=-A → REVERSED/audit. Both compensations preserve original date/reference UUID. Uniqueness allows one row per account/reference/type; status lock rejects repeated reversal. No financial party movement accompanies treasury transfer. UI always-busy=false reverse confirmation can issue redundant requests, but no demonstrated duplicate compensation succeeds.

## Financial/treasury reconciliation boundaries

- Completed sale: persisted final sale total, including signed commercial charges, equals CUSTOMER_SALE. Cancellation references original SALE identity and negates actual movement; no price recalculation. Prior sale coverage remains unchanged.
- Completed trader receipt: persisted producerPayableAmount = rounded purchaseSubtotal + signed chargeTotal = PRODUCER_PURCHASE. Receipt reversal references original GOODS_RECEIPT and negates actual financial amount.
- Current-account opening import: `IMPORT_ROW` reference, signed nonzero amount, batch adoption date, account org/type/party. Opening correction locks original, checks opening type/current-org account and invokes original-based reversal. Import orchestration/UI not reviewed.
- Settlement posting only: `PRODUCER_SETTLEMENT` reference/settlement UUID, nonnegative net payable, cutoff date; compensation uses original movement and separate reversal business date. No full settlement lifecycle or calculation review/coverage.
- Financial statements and organization balance summaries include all types. Treasury sums all types. Type-filtered rows do not change whole-period summary. All statements order by business date, creation instant and UUID; balance response and statement may be from separate HTTP read snapshots.
- Requested branch-report verification: AdvancedReportService financial scope has only four original reference types. Non-wide callers exclude FINANCIAL_MOVEMENT reversals and PRODUCER_SETTLEMENT sources; C1 is confirmed. Original/reversal branch association must be preserved when fixing attribution. Opening branch policy remains a question.

Source inspections do not certify deployment state, runtime isolation/contention or provider behavior. Full reporting, onboarding, audit and settlement review stays in its later stage. Stage 6 stops here.
