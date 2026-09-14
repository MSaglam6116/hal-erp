**IMPLEMENTATION COMPLETE**

Implementation phase only, completed 2026-09-13. This is not a product acceptance verdict. Baseline evidence remains E2E-20260910-1715 at commit `6f71144`.

**1. Initial recovered working-tree state**

The repository was already on `develop`, with HEAD `6f71144 test: add pre-HKS E2E acceptance evidence`, up to date with the recorded `origin/develop` reference. No fetch, branch creation, staging, commit, push, reset, restore, or discard was performed.

Before editing, ran and inspected `git status`, `git diff --stat`, `git diff --check`, `git diff`, and `git ls-files --others --exclude-standard`. Read root AGENTS.md and V39 before any schema-related work.

Recovered **46 modified tracked files and 12 untracked files**. Initial tracked diff: **311 insertions, 95 deletions**. Initial whitespace check exited 0; Git emitted LF-to-CRLF conversion notices.

Every initially modified file is listed here; none was discarded:

- [backend/src/main/java/com/halerp/backend/audit/application/AuditService.java](../backend/src/main/java/com/halerp/backend/audit/application/AuditService.java)
- [backend/src/main/java/com/halerp/backend/customer/api/CustomerController.java](../backend/src/main/java/com/halerp/backend/customer/api/CustomerController.java)
- [backend/src/main/java/com/halerp/backend/customer/application/CustomerService.java](../backend/src/main/java/com/halerp/backend/customer/application/CustomerService.java)
- [backend/src/main/java/com/halerp/backend/dashboard/application/DashboardQueryService.java](../backend/src/main/java/com/halerp/backend/dashboard/application/DashboardQueryService.java)
- [backend/src/main/java/com/halerp/backend/financial/api/FinancialController.java](../backend/src/main/java/com/halerp/backend/financial/api/FinancialController.java)
- [backend/src/main/java/com/halerp/backend/financial/persistence/FinancialMovementRepository.java](../backend/src/main/java/com/halerp/backend/financial/persistence/FinancialMovementRepository.java)
- [backend/src/main/java/com/halerp/backend/inventory/api/InventoryAdjustmentController.java](../backend/src/main/java/com/halerp/backend/inventory/api/InventoryAdjustmentController.java)
- [backend/src/main/java/com/halerp/backend/inventory/api/StockTransferController.java](../backend/src/main/java/com/halerp/backend/inventory/api/StockTransferController.java)
- [backend/src/main/java/com/halerp/backend/operational/application/OperationalNoteService.java](../backend/src/main/java/com/halerp/backend/operational/application/OperationalNoteService.java)
- [backend/src/main/java/com/halerp/backend/operational/application/OperationalReminderService.java](../backend/src/main/java/com/halerp/backend/operational/application/OperationalReminderService.java)
- [backend/src/main/java/com/halerp/backend/producer/api/ProducerController.java](../backend/src/main/java/com/halerp/backend/producer/api/ProducerController.java)
- [backend/src/main/java/com/halerp/backend/producer/application/ProducerService.java](../backend/src/main/java/com/halerp/backend/producer/application/ProducerService.java)
- [backend/src/main/java/com/halerp/backend/receiving/api/GoodsReceiptController.java](../backend/src/main/java/com/halerp/backend/receiving/api/GoodsReceiptController.java)
- [backend/src/main/java/com/halerp/backend/sale/api/SaleController.java](../backend/src/main/java/com/halerp/backend/sale/api/SaleController.java)
- [backend/src/main/java/com/halerp/backend/sale/application/InsufficientStockException.java](../backend/src/main/java/com/halerp/backend/sale/application/InsufficientStockException.java)
- [backend/src/main/java/com/halerp/backend/sale/application/SaleService.java](../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java)
- [backend/src/main/java/com/halerp/backend/shared/api/ApiErrorResponse.java](../backend/src/main/java/com/halerp/backend/shared/api/ApiErrorResponse.java)
- [backend/src/main/java/com/halerp/backend/shared/api/GlobalExceptionHandler.java](../backend/src/main/java/com/halerp/backend/shared/api/GlobalExceptionHandler.java)
- [backend/src/main/java/com/halerp/backend/shared/security/SecurityConfig.java](../backend/src/main/java/com/halerp/backend/shared/security/SecurityConfig.java)
- [backend/src/main/java/com/halerp/backend/treasury/api/TreasuryTransferController.java](../backend/src/main/java/com/halerp/backend/treasury/api/TreasuryTransferController.java)
- [backend/src/test/java/com/halerp/backend/dashboard/application/DashboardQueryServiceTests.java](../backend/src/test/java/com/halerp/backend/dashboard/application/DashboardQueryServiceTests.java)
- [backend/src/test/java/com/halerp/backend/operational/application/OperationalNoteServiceAcceptanceTests.java](../backend/src/test/java/com/halerp/backend/operational/application/OperationalNoteServiceAcceptanceTests.java)
- [backend/src/test/java/com/halerp/backend/operational/application/OperationalReminderServiceAcceptanceTests.java](../backend/src/test/java/com/halerp/backend/operational/application/OperationalReminderServiceAcceptanceTests.java)
- [backend/src/test/java/com/halerp/backend/shared/api/InvalidDateRangeHttpTests.java](../backend/src/test/java/com/halerp/backend/shared/api/InvalidDateRangeHttpTests.java)
- [desktop/src/renderer/auth/types.ts](../desktop/src/renderer/auth/types.ts)
- [desktop/src/renderer/features/audit/AuditPage.tsx](../desktop/src/renderer/features/audit/AuditPage.tsx)
- [desktop/src/renderer/features/audit/types.ts](../desktop/src/renderer/features/audit/types.ts)
- [desktop/src/renderer/features/currentAccounts/api.ts](../desktop/src/renderer/features/currentAccounts/api.ts)
- [desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx](../desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx)
- [desktop/src/renderer/features/definitions/PartyPages.tsx](../desktop/src/renderer/features/definitions/PartyPages.tsx)
- [desktop/src/renderer/features/definitions/api.ts](../desktop/src/renderer/features/definitions/api.ts)
- [desktop/src/renderer/features/inventory/NewStockAdjustmentPage.tsx](../desktop/src/renderer/features/inventory/NewStockAdjustmentPage.tsx)
- [desktop/src/renderer/features/inventory/StockTransferDetailPage.tsx](../desktop/src/renderer/features/inventory/StockTransferDetailPage.tsx)
- [desktop/src/renderer/features/inventory/StockTransferFormPage.tsx](../desktop/src/renderer/features/inventory/StockTransferFormPage.tsx)
- [desktop/src/renderer/features/inventory/api.ts](../desktop/src/renderer/features/inventory/api.ts)
- [desktop/src/renderer/features/receiving/GoodsReceiptDetailPage.tsx](../desktop/src/renderer/features/receiving/GoodsReceiptDetailPage.tsx)
- [desktop/src/renderer/features/receiving/NewGoodsReceiptPage.tsx](../desktop/src/renderer/features/receiving/NewGoodsReceiptPage.tsx)
- [desktop/src/renderer/features/receiving/api.ts](../desktop/src/renderer/features/receiving/api.ts)
- [desktop/src/renderer/features/sales/NewSalePage.tsx](../desktop/src/renderer/features/sales/NewSalePage.tsx)
- [desktop/src/renderer/features/sales/SaleDetailPage.tsx](../desktop/src/renderer/features/sales/SaleDetailPage.tsx)
- [desktop/src/renderer/features/sales/api.ts](../desktop/src/renderer/features/sales/api.ts)
- [desktop/src/renderer/features/subscription/SubscriptionPage.tsx](../desktop/src/renderer/features/subscription/SubscriptionPage.tsx)
- [desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx](../desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx)
- [desktop/src/renderer/features/treasury/api.ts](../desktop/src/renderer/features/treasury/api.ts)
- [desktop/tests/fixtures/unsavedChanges.tsx](../desktop/tests/fixtures/unsavedChanges.tsx)
- [desktop/tests/unsavedChanges.test.cjs](../desktop/tests/unsavedChanges.test.cjs)

All 12 initial untracked files are listed in item 14, excluding this report.

**2. Existing partial changes discovered and preserved**

All seven defect fixes already had implementation changes. The interrupted session had introduced:

- A shared frontend synchronous submission lock and per-form request identity helper.
- Idempotency-Key handling across eight controllers covering nine business create operations.
- A transactional PostgreSQL create receipt service and V39.
- Customer and producer CREATE audit calls after saveAndFlush, with business number and name snapshots.
- Shared dirty-state registration on NewPartyPage; create/edit pending locks.
- A structured insufficient-stock exception, API contract, and Turkish renderer presentation.
- Dashboard aggregation including original and reversal financial movements.
- Note/reminder entityLabel snapshots and readable audit presentation.
- Focused backend and frontend tests, including an incomplete isolated PostgreSQL test harness.

No second idempotency system or duplicated migration was found. Existing document form refs, document row locks, and subscription order uniqueness were already valid and were reused.

Narrow corrections made in this resumed phase:

- Explicit `execute<Party>` in NewPartyPage fixes TypeScript inference of the customer/producer response union. The recovered code bundled but failed the focused typecheck.
- PostgreSQL test schema configuration now happens before application initialization through DynamicPropertySource. The recovered BeforeAll migration depended on an already valid default schema and did not isolate application startup. Flyway now creates the test schema before Hibernate validates it; application JDBC connections and JPA use that same schema.
- Added committed-reply replay coverage for producer and commercial operations, authoritative stock rollback/retry checks, and Flyway restart validation.
- Corrected a new branch test fixture to supply its required city.
- Extended focused renderer coverage to document draft locks and actual subscription ordering; supplied complete subscription fixture data after a fixture-only render failure.
- Updated the existing subscription source-contract test to recognize the stronger synchronous ref guard.
- Stock error quantities are formatted directly from decimal strings; large quantities retain exact precision. An incomplete structured stock error uses a safe Turkish fallback.

Temporary/debug review: `desktop/.tmp-remediation-tsconfig.json` was recovered and retained. It is a focused development typecheck configuration, not an application runtime file. The other initial untracked files are implementation or regression-test files. Existing build/test output under ignored target/node_modules directories was not treated as newly authored remediation evidence.

**3. V39 migration review**

Filename: [V39__create_submission_receipts.sql](../backend/src/main/resources/db/migration/V39__create_submission_receipts.sql).

Purpose: arbitrate repeated create requests across concurrent requests and server instances, including retry after a committed response is lost.

It creates only `create_submissions`:

- UUID primary key `id`.
- Required organization, actor user, operation, UUID request key, SHA-256 request hash, and creation timestamp.
- JSONB response snapshot, initially null only within the still-open transaction.
- Foreign key from organization_id to organizations(id).
- Composite actor/organization foreign key `fk_create_submission_actor_scope`, referencing the existing V38 `app_users(id, organization_id)` unique key.
- Unique constraint `uq_create_submission` on organization_id, actor_user_id, operation, request_key.

The primary key and unique constraint supply their own indexes; no duplicate index was added. V38 already provides the referenced actor scope key.

**Required:** yes, for durable arbitration across processes. Frontend refs and business numbering alone cannot identify a repeated creation attempt.

**Correctness:** PostgreSQL INSERT ... ON CONFLICT DO NOTHING waits for a conflicting transaction. A committed identical request replays its stored response; changed input under the same key is rejected with HTTP 409. A failed business transaction rolls back its submission claim, business rows, numbering changes, audit and response together. Retry with the same key then remains possible.

**Backward compatibility:** additive table only; no update, renumbering, backfill, or constraint change to V1–V38 business data. The new table starts empty. Existing clients can omit the header. Compatibility of legacy data follows from the additive SQL and the already existing V38 referenced key; an upgrade rehearsal against a populated V38 backup is deferred.

**Repeated Flyway startup:** a fresh isolated application schema migrated through V39 with Hibernate validation. A focused test then ran Flyway validate and migrate again and asserted zero migrations executed. Raw CREATE TABLE SQL is intentionally not manually rerunnable; Flyway history controls versioned execution.

V39 was inspected and retained byte-for-byte in this resumed phase. No V1–V38 changes and no V40 were created.

**4. Defect 1 — Customer rapid double submission**

Root cause from baseline code: React state alone did not synchronously block the next event, and create assigned a new UUID/business number for each request. Number uniqueness protects numbers, not user submission identity.

Existing work: useSubmissionLock, useCreateSubmission/CreateSubmission, API header forwarding, CreateSubmissionService and V39 were already present.

Final implementation: the handler acquires a ref lock synchronously before dispatch; the rendered action becomes disabled while pending. Parallel execute calls share a single promise. The same unchanged failed request retains its key; edited input gets a new key. Success clears the completed attempt. The server claim and business callback share one transaction, so a replay does not create another customer, MUS number or CREATE audit. No name, phone or email deduplication was introduced. UUID identity, organization scoping and existing domain uniqueness remain intact.

Coverage: same-tick renderer submissions, disabled primary action, failed retry with same key, independent form identities, actual concurrent PostgreSQL creation yielding one MUS-000001/customer/audit, changed-input conflict and distinct tenant/new-submission identities.

**5. Defect 2 — Customer CREATE audit**

Root cause: create returned immediately after persistence; update had an explicit audit path but create did not.

Existing work retained: saveAndFlush before audit, organization check, one auditService.record call with CUSTOMER, UUID, CREATE, businessNumber and entityLabel.

Final behavior: the normal audit service supplies organization, current actor and occurred_at metadata under Propagation.MANDATORY. The event commits with the customer. Persistence failure, audit failure or outer transaction rollback cannot leave a successful CREATE event behind. Replayed create responses skip the business callback and therefore skip audit duplication. Existing append-only audit behavior remains unchanged.

Coverage: exact audit metadata/call count, rejected persistence, audit failure propagation, cross-tenant rejection and actual PostgreSQL rollback/retry.

**6. Defect 3 — Producer CREATE audit**

Root cause: producer create had the same early return without explicit create auditing.

Existing work retained: saveAndFlush, tenant validation and one PRODUCER CREATE audit containing the URE number and readable name.

Final behavior: the producer, URE number, submission receipt and audit share the transaction. A replay returns the original producer and creates no second event. Rollback removes the failed create and audit.

Coverage: exact-once unit assertions, persistence failure, audit failure and tenant checks; PostgreSQL producer rollback and committed-response replay with URE-000001 and its label.

**7. Defect 4 — Customer “Listeye Dön” dirty-guard bypass**

Root cause: NewPartyPage did not register its form state with the shared UnsavedChanges provider, so the provider's existing link interception saw a clean page.

Existing work retained: dirty registration for changed party type or entered fields and synchronous setDirty(false) before successful navigation.

Final behavior uses the existing shared dialog and link guard, including create “Listeye Dön” / “Vazgeç” and edit “Detaya Dön” / “Vazgeç”. The same treatment covers producer pages. No customer-specific confirmation component was introduced.

Exact dialog contract:

> Kaydedilmemiş değişiklikler
>
> Kaydedilmemiş değişiklikleriniz var.
> Kaydetmeden çıkarsanız bu değişiklikler kaybolacak.
>
> Sayfada Kal / Kaydetmeden Çık

Focused mounted renderer tests assert that staying preserves the entered values, leaving navigates to the intended destination with zero writes, failed save preserves dirty data, and successful save clears both shared/native dirty state without a stale dialog.

**8. Defect 5 — Insufficient stock user error**

Root cause: a technical exception message including the product UUID reached the tenant UI through generic error handling.

Existing work retained: InsufficientStockException obtains the product's official display label, or legacy product name, plus unit/requested/available values. A dedicated HTTP 409 response exposes `code=INSUFFICIENT_STOCK` and structured details. The technical diagnostic remains available internally.

Final presentation shows “Yetersiz stok”, readable product, requested amount and available amount in Turkish, with multiline rendering. It does not parse arbitrary English exception text. Quantity strings are formatted without a floating-point conversion. An incomplete structured response falls back to Turkish guidance.

The server's availability comparison, lot locks, FIFO allocation and transaction rollback logic were preserved. The sale modal closes on failure so the page error is visible.

Coverage: structured HTTP response with DOMATES · CHERRY, 999.000/100.000 KG, absence of the product UUID/internal code from displayed error fields, precise large decimal formatting, safe fallback, real insufficient-stock rollback and successful completion after stock arrives.

**9. Defect 6 — Dashboard cancelled transaction aggregation**

Root cause: the daily dashboard summed only CUSTOMER_COLLECTION / PRODUCER_PAYMENT original movements and ignored their reversals.

Existing work retained: summarizeEffectiveMovements aggregates each original/reversal pair in the database, scoped by organization and movement date. Dashboard negates the resulting signed ledger amount for its displayed collection/payment total.

This follows existing ledger cancellation semantics: the reversal offsets the original on its original business date. It gives the same effective value as dedicated transaction reports' COMPLETED-only amount. No status mutation, ledger rewrite or new accounting interpretation was introduced. Query count remains two aggregate queries, independent of transaction count; no N+1 entity loading.

Focused PostgreSQL fixture created active 400 TL / 1,000 TL transactions and cancelled 10 TL transactions. Actual dashboard results are **400 TL collection and 1,000 TL producer payment**. Unit tests also ensure original-only aggregation is no longer called by the dashboard.

**10. Defect 7 — Readable note/reminder audit labels**

Root cause: audit snapshots contained technical linked-entity identity but no readable note/reminder label, and the audit table emphasized the UUID.

Existing work retained: entityLabel is an allowed metadata key. Reminder events snapshot the title. Note events snapshot the title or a whitespace-normalized concise content identity, capped at 120 characters.

Final display adds note/reminder entity types and filters, shows snapshot labels and business numbers where available, and keeps UUIDs behind “Teknik kimlik”. Historical events are not rewritten or enriched with request-time entity fetches; missing historical snapshots are displayed honestly as missing labels.

Coverage: note title/content fallback and bounded label, reminder CREATE/UPDATE/COMPLETE/CANCEL labels, and frontend snapshot presentation. No new per-event lookup is performed.

**11. Mandatory double-submit audit**

“Submission receipt” below means the single V39/CreateSubmissionService implementation, scoped to organization + actor + operation + key, with the claim, business effect and response in one transaction. A rejected/rolled-back mutation releases the claim through rollback.

| Operation | Frontend pending/action/repeated-event protection | Backend transaction, constraints and commercial effects | Result / focused coverage |
|---|---|---|---|
| Customer create | Shared synchronous ref lock, disabled Save, per-form key | Submission receipt; existing domain uniqueness and MUS numbering preserved; one customer/audit | Concurrent DB create, renderer same-tick lock and failure retry |
| Producer create | Same shared party lock, disabled Save, per-form key | Submission receipt; URE numbering; one producer/audit | Renderer lock/retry, DB replay and rollback |
| Goods Receipt draft create | Existing submittingRef + disabled action; shared per-form key added | Submission receipt wraps transactional draft/items/number/audit create; no stock posting until completion | Renderer repeated submit; DB committed-response replay |
| Goods Receipt finalize | Shared synchronous action lock; ConfirmDialog disables both actions while acting | Existing pessimistic receipt lock + DRAFT state validation; unique lot per receipt item and movement provenance; one stock/financial posting | Actual duplicate completion rejected in commercial regression |
| Sale draft create | Existing submittingRef + disabled action; shared per-form key added | Submission receipt wraps draft/items/number/audit; existing branch/customer locks preserved | Renderer repeated submit; DB committed-response replay |
| Sale finalize | Shared synchronous action lock; busy confirmation | Existing sale row lock, DRAFT check, locked FIFO lots, allocation/movement uniqueness; stock/cari effects atomic | Duplicate completion rejected; insufficient-stock rollback and retry |
| Customer Collection | Shared synchronous parent lock; TransactionDialog disables submit and fields; per-form key | Submission receipt wraps THS, financial/treasury movements and audit; provenance uniqueness retained | DB replay leaves one collection, one financial and one treasury effect |
| Producer Payment | Same dialog lock/disable lifecycle; per-form key | Submission receipt wraps ODM, ledger/treasury movements and audit; account balance checks/locks retained | DB replay leaves one payment and single commercial effects |
| Stock Adjustment | Shared synchronous lock; disabled confirmation/save; per-form key | Submission receipt wraps adjustment, lot allocations/movements and audit; existing lot locks/provenance constraints retained | DB replay of actual stock-out adjustment |
| Stock Transfer | Shared create/edit lock and per-form key; shared complete/reverse/cancel action lock | Receipt protects draft creation. Existing transfer row lock + DRAFT check, FIFO/lot locks and unique allocations/movements protect completion. Both branches authorized before create replay | DB create replay, duplicate completion rejection, exact resulting stock |
| Treasury Transfer | Shared synchronous create lock, busy confirmation and per-form key | Submission receipt; both accounts authorized before replay; ordered account locks/balance check; one transfer plus two ledger entries under existing provenance constraints | DB replay keeps source balance 4,300 TL after the fixture's collection/payment/transfer |
| Subscription Order | Recovered synchronous orderingRef blocks same-tick events; all package buttons disabled while ordering; finally permits retry | Existing organization lock, open-order lookup and V35 partial unique index permit one open order per organization; same product returns existing order; transactional audit/numbering | Actual renderer same-tick/failure retry; existing backend implementation inspected and retained |

For finalize operations, repeated completion returns the existing state conflict and cannot post again. A failure rolls back and leaves the draft eligible for a legitimate retry. Subscription order retains its existing domain-specific protection; no competing request-receipt system was added to it.

**12. Backend tracked files changed relative to baseline**

- [backend/src/main/java/com/halerp/backend/audit/application/AuditService.java](../backend/src/main/java/com/halerp/backend/audit/application/AuditService.java)
- [backend/src/main/java/com/halerp/backend/customer/api/CustomerController.java](../backend/src/main/java/com/halerp/backend/customer/api/CustomerController.java)
- [backend/src/main/java/com/halerp/backend/customer/application/CustomerService.java](../backend/src/main/java/com/halerp/backend/customer/application/CustomerService.java)
- [backend/src/main/java/com/halerp/backend/dashboard/application/DashboardQueryService.java](../backend/src/main/java/com/halerp/backend/dashboard/application/DashboardQueryService.java)
- [backend/src/main/java/com/halerp/backend/financial/api/FinancialController.java](../backend/src/main/java/com/halerp/backend/financial/api/FinancialController.java)
- [backend/src/main/java/com/halerp/backend/financial/persistence/FinancialMovementRepository.java](../backend/src/main/java/com/halerp/backend/financial/persistence/FinancialMovementRepository.java)
- [backend/src/main/java/com/halerp/backend/inventory/api/InventoryAdjustmentController.java](../backend/src/main/java/com/halerp/backend/inventory/api/InventoryAdjustmentController.java)
- [backend/src/main/java/com/halerp/backend/inventory/api/StockTransferController.java](../backend/src/main/java/com/halerp/backend/inventory/api/StockTransferController.java)
- [backend/src/main/java/com/halerp/backend/operational/application/OperationalNoteService.java](../backend/src/main/java/com/halerp/backend/operational/application/OperationalNoteService.java)
- [backend/src/main/java/com/halerp/backend/operational/application/OperationalReminderService.java](../backend/src/main/java/com/halerp/backend/operational/application/OperationalReminderService.java)
- [backend/src/main/java/com/halerp/backend/producer/api/ProducerController.java](../backend/src/main/java/com/halerp/backend/producer/api/ProducerController.java)
- [backend/src/main/java/com/halerp/backend/producer/application/ProducerService.java](../backend/src/main/java/com/halerp/backend/producer/application/ProducerService.java)
- [backend/src/main/java/com/halerp/backend/receiving/api/GoodsReceiptController.java](../backend/src/main/java/com/halerp/backend/receiving/api/GoodsReceiptController.java)
- [backend/src/main/java/com/halerp/backend/sale/api/SaleController.java](../backend/src/main/java/com/halerp/backend/sale/api/SaleController.java)
- [backend/src/main/java/com/halerp/backend/sale/application/InsufficientStockException.java](../backend/src/main/java/com/halerp/backend/sale/application/InsufficientStockException.java)
- [backend/src/main/java/com/halerp/backend/sale/application/SaleService.java](../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java)
- [backend/src/main/java/com/halerp/backend/shared/api/ApiErrorResponse.java](../backend/src/main/java/com/halerp/backend/shared/api/ApiErrorResponse.java)
- [backend/src/main/java/com/halerp/backend/shared/api/GlobalExceptionHandler.java](../backend/src/main/java/com/halerp/backend/shared/api/GlobalExceptionHandler.java)
- [backend/src/main/java/com/halerp/backend/shared/security/SecurityConfig.java](../backend/src/main/java/com/halerp/backend/shared/security/SecurityConfig.java)
- [backend/src/main/java/com/halerp/backend/treasury/api/TreasuryTransferController.java](../backend/src/main/java/com/halerp/backend/treasury/api/TreasuryTransferController.java)
- [backend/src/test/java/com/halerp/backend/dashboard/application/DashboardQueryServiceTests.java](../backend/src/test/java/com/halerp/backend/dashboard/application/DashboardQueryServiceTests.java)
- [backend/src/test/java/com/halerp/backend/operational/application/OperationalNoteServiceAcceptanceTests.java](../backend/src/test/java/com/halerp/backend/operational/application/OperationalNoteServiceAcceptanceTests.java)
- [backend/src/test/java/com/halerp/backend/operational/application/OperationalReminderServiceAcceptanceTests.java](../backend/src/test/java/com/halerp/backend/operational/application/OperationalReminderServiceAcceptanceTests.java)
- [backend/src/test/java/com/halerp/backend/shared/api/InvalidDateRangeHttpTests.java](../backend/src/test/java/com/halerp/backend/shared/api/InvalidDateRangeHttpTests.java)

Backend untracked additions are listed in item 14.

**13. Desktop tracked files changed relative to baseline**

- [desktop/src/renderer/auth/types.ts](../desktop/src/renderer/auth/types.ts)
- [desktop/src/renderer/features/audit/AuditPage.tsx](../desktop/src/renderer/features/audit/AuditPage.tsx)
- [desktop/src/renderer/features/audit/types.ts](../desktop/src/renderer/features/audit/types.ts)
- [desktop/src/renderer/features/currentAccounts/api.ts](../desktop/src/renderer/features/currentAccounts/api.ts)
- [desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx](../desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx)
- [desktop/src/renderer/features/definitions/PartyPages.tsx](../desktop/src/renderer/features/definitions/PartyPages.tsx)
- [desktop/src/renderer/features/definitions/api.ts](../desktop/src/renderer/features/definitions/api.ts)
- [desktop/src/renderer/features/inventory/NewStockAdjustmentPage.tsx](../desktop/src/renderer/features/inventory/NewStockAdjustmentPage.tsx)
- [desktop/src/renderer/features/inventory/StockTransferDetailPage.tsx](../desktop/src/renderer/features/inventory/StockTransferDetailPage.tsx)
- [desktop/src/renderer/features/inventory/StockTransferFormPage.tsx](../desktop/src/renderer/features/inventory/StockTransferFormPage.tsx)
- [desktop/src/renderer/features/inventory/api.ts](../desktop/src/renderer/features/inventory/api.ts)
- [desktop/src/renderer/features/receiving/GoodsReceiptDetailPage.tsx](../desktop/src/renderer/features/receiving/GoodsReceiptDetailPage.tsx)
- [desktop/src/renderer/features/receiving/NewGoodsReceiptPage.tsx](../desktop/src/renderer/features/receiving/NewGoodsReceiptPage.tsx)
- [desktop/src/renderer/features/receiving/api.ts](../desktop/src/renderer/features/receiving/api.ts)
- [desktop/src/renderer/features/sales/NewSalePage.tsx](../desktop/src/renderer/features/sales/NewSalePage.tsx)
- [desktop/src/renderer/features/sales/SaleDetailPage.tsx](../desktop/src/renderer/features/sales/SaleDetailPage.tsx)
- [desktop/src/renderer/features/sales/api.ts](../desktop/src/renderer/features/sales/api.ts)
- [desktop/src/renderer/features/subscription/SubscriptionPage.tsx](../desktop/src/renderer/features/subscription/SubscriptionPage.tsx)
- [desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx](../desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx)
- [desktop/src/renderer/features/treasury/api.ts](../desktop/src/renderer/features/treasury/api.ts)
- [desktop/tests/fixtures/unsavedChanges.tsx](../desktop/tests/fixtures/unsavedChanges.tsx)
- [desktop/tests/subscriptionPurchase.test.mjs](../desktop/tests/subscriptionPurchase.test.mjs)
- [desktop/tests/unsavedChanges.test.cjs](../desktop/tests/unsavedChanges.test.cjs)

Only subscriptionPurchase.test.mjs was newly modified among tracked files during this resumed phase; the other tracked files above already contained remediation changes. PartyPages.tsx and the existing fixture/test files were completed narrowly as described in item 2.

**14. New/untracked files**

The first 12 files were already present on recovery; this report is the only additional untracked file authored in the resumed phase.

- [backend/src/main/java/com/halerp/backend/shared/application/CreateSubmissionService.java](../backend/src/main/java/com/halerp/backend/shared/application/CreateSubmissionService.java)
- [backend/src/main/resources/db/migration/V39__create_submission_receipts.sql](../backend/src/main/resources/db/migration/V39__create_submission_receipts.sql)
- [backend/src/test/java/com/halerp/backend/hardening/PreHksRemediationPostgresTests.java](../backend/src/test/java/com/halerp/backend/hardening/PreHksRemediationPostgresTests.java)
- [backend/src/test/java/com/halerp/backend/masterdata/PartyCreateAuditTests.java](../backend/src/test/java/com/halerp/backend/masterdata/PartyCreateAuditTests.java)
- [backend/src/test/java/com/halerp/backend/shared/api/InsufficientStockHttpTests.java](../backend/src/test/java/com/halerp/backend/shared/api/InsufficientStockHttpTests.java)
- [desktop/.tmp-remediation-tsconfig.json](../desktop/.tmp-remediation-tsconfig.json)
- [desktop/src/renderer/features/audit/presentation.ts](../desktop/src/renderer/features/audit/presentation.ts)
- [desktop/src/renderer/shared/createSubmission.ts](../desktop/src/renderer/shared/createSubmission.ts)
- [desktop/src/renderer/shared/stockError.ts](../desktop/src/renderer/shared/stockError.ts)
- [desktop/src/renderer/shared/useCreateSubmission.ts](../desktop/src/renderer/shared/useCreateSubmission.ts)
- [desktop/src/renderer/shared/useSubmissionLock.ts](../desktop/src/renderer/shared/useSubmissionLock.ts)
- [desktop/tests/preHksRemediation.test.cjs](../desktop/tests/preHksRemediation.test.cjs)
- [docs/PRE_HKS_REMEDIATION_IMPLEMENTATION_REPORT.md](../docs/PRE_HKS_REMEDIATION_IMPLEMENTATION_REPORT.md)

**15. Migration changes and architectural decisions**

One uncommitted migration in the entire remediation: V39. Its contents were preserved during recovery. V1–V38 remain unchanged; no V40 exists from this task.

The solution stays a modular monolith with ordinary Spring transactions and PostgreSQL uniqueness. It adds no dependency, message broker, external service or integration call. JDBC submission arbitration participates in the same JPA transaction manager as business mutations. Customer/producer identity is UUID-based and business numbering remains server-assigned and immutable. Financial amounts and authoritative quantities remain BigDecimal. Ledger cancellation/reversal and subscription/official-catalog business rules are preserved.

**16. Focused tests added/updated and minimum coverage map**

| Required regression | Coverage |
|---|---|
| Customer repeated submission | preHksRemediation.test.cjs; mounted party renderer tests; PreHksRemediationPostgresTests concurrent create |
| Customer CREATE exactly once | PartyCreateAuditTests + real audit/database assertion |
| Producer CREATE exactly once | PartyCreateAuditTests + committed producer replay |
| Failed create produces no false audit | Persistence/audit failure unit cases + PostgreSQL rollback of customer/producer and retry |
| Dirty Listeye Dön uses shared guard | Mounted create and edit party pages |
| Sayfada Kal preserves values | Shared dialog renderer assertions |
| Kaydetmeden Çık leaves without save | Intended path + zero writes assertions |
| Successful save clears dirty state | Shared/native dirty flag and no stale dialog assertions |
| Insufficient stock still blocked | Actual service/database rejection and zero partial postings |
| No tenant-facing product UUID | InsufficientStockHttpTests + renderer structured/fallback checks |
| Turkish readable error | HTTP label/message assertions + renderer output tests |
| Cancelled THS excluded | Actual 400 + cancelled 10 fixture |
| Cancelled ODM excluded | Actual 1,000 + cancelled 10 fixture |
| Readable note/reminder audit label | OperationalNoteServiceAcceptanceTests, OperationalReminderServiceAcceptanceTests, presentation test |
| Representative double-submit safeguards | Document/subscription renderer tests; commercial create replay and repeated-finalize database tests |

InvalidDateRangeHttpTests was updated for the recovered controller constructor signatures. The focused typecheck configuration and bundling regression cover all changed renderer entry points. Tests with “AcceptanceTests” in their existing class names here are focused service tests, not the full acceptance campaign.

**17. Focused tests actually executed and command record**

Final successful results in this resumed session:

| Command / working directory | Result |
|---|---|
| `mvn -q -Dtest=PartyCreateAuditTests,InsufficientStockHttpTests,DashboardQueryServiceTests,OperationalNoteServiceAcceptanceTests,OperationalReminderServiceAcceptanceTests,InvalidDateRangeHttpTests test` / backend | 25 tests; 0 failures/errors |
| `mvn -q -Dtest=PreHksRemediationPostgresTests -Dlogging.level.root=ERROR test` / backend | Final expanded run: 8 tests; 0 failures/errors, ~128 seconds |
| `node --test tests/preHksRemediation.test.cjs` / desktop | Initial 5 tests passed |
| `node --test tests/preHksRemediation.test.cjs tests/subscriptionPurchase.test.mjs` / desktop | Final 14 tests passed |
| `node tests/unsavedChanges.test.cjs --parties-only` / desktop | Customer/producer create/edit navigation, same-tick lock, retry and dirty clearing passed |
| `node tests/unsavedChanges.test.cjs --remediation-only` / desktop | Final 5 operation groups passed: customer, producer, receiving draft, sale draft, subscription order |
| `npx tsc --noEmit -p .tmp-remediation-tsconfig.json` / desktop | Final focused typecheck passed |
| `git diff --exit-code -- artifacts/e2e-acceptance` / repository | Exit 0, no evidence changes |

The initial four-case PostgreSQL run passed before expanding coverage. During development the expanded test found the incomplete branch fixture; it was corrected and all eight cases passed. The first focused typecheck found the Party union inference problem, now corrected. The first subscription renderer fixture lacked required subscription display data; the fixture was corrected and the focused run passed. These intermediate failures are not hidden as successful checks.

Windows PowerShell startup was blocked by group policy. Read-only commands were run through cmd.exe. Node/Electron child-process EPERM failures were retried through the required escalation flow with approval; final tests passed. No application secrets or environment-variable values were inspected or printed.

Other commands were scoped repository inspection: `git log -3 --oneline`, `git diff --numstat`, `git diff --shortstat`, `git status --short`, `rg` / `rg --files`, `type`, `dir /b` and tool-path checks for psql/postgres/pwsh/docker. Edits used apply_patch. No package installation, production build, full Maven suite, live acceptance app automation, screenshot capture or HKS operation was executed.

**18. git diff --check**

Exit 0, no whitespace errors. Git's LF/CRLF conversion notices are not whitespace failures. The final commands are rerun after writing this report.

**19. git status and git diff --stat**

Final intended working-tree inventory: **47 modified tracked files; 13 untracked files including this report; no staged changes**. Still on develop at baseline HEAD. All initial work remains present.

Tracked diff stat (untracked files are not included by git diff --stat):

```text
 .../backend/audit/application/AuditService.java    |   2 +-
 .../backend/customer/api/CustomerController.java   |  11 ++-
 .../customer/application/CustomerService.java      |   6 +-
 .../application/DashboardQueryService.java         |   2 +-
 .../backend/financial/api/FinancialController.java |  17 +++-
 .../persistence/FinancialMovementRepository.java   |   7 ++
 .../api/InventoryAdjustmentController.java         |  11 ++-
 .../inventory/api/StockTransferController.java     |   6 +-
 .../application/OperationalNoteService.java        |   3 +-
 .../application/OperationalReminderService.java    |   2 +-
 .../backend/producer/api/ProducerController.java   |  11 ++-
 .../producer/application/ProducerService.java      |   6 +-
 .../receiving/api/GoodsReceiptController.java      |  11 ++-
 .../halerp/backend/sale/api/SaleController.java    |  11 ++-
 .../application/InsufficientStockException.java    |  32 ++++++-
 .../backend/sale/application/SaleService.java      |   2 +-
 .../backend/shared/api/ApiErrorResponse.java       |   8 +-
 .../backend/shared/api/GlobalExceptionHandler.java |  12 ++-
 .../backend/shared/security/SecurityConfig.java    |   2 +-
 .../treasury/api/TreasuryTransferController.java   |   4 +-
 .../application/DashboardQueryServiceTests.java    |  28 +++++-
 .../OperationalNoteServiceAcceptanceTests.java     |   3 +-
 .../OperationalReminderServiceAcceptanceTests.java |   4 +-
 .../shared/api/InvalidDateRangeHttpTests.java      |   7 +-
 desktop/src/renderer/auth/types.ts                 |   2 +
 desktop/src/renderer/features/audit/AuditPage.tsx  |   6 +-
 desktop/src/renderer/features/audit/types.ts       |   2 +-
 .../src/renderer/features/currentAccounts/api.ts   |   4 +-
 .../components/AccountDetailPage.tsx               |  13 ++-
 .../renderer/features/definitions/PartyPages.tsx   |  18 ++--
 desktop/src/renderer/features/definitions/api.ts   |   4 +-
 .../features/inventory/NewStockAdjustmentPage.tsx  |   9 +-
 .../features/inventory/StockTransferDetailPage.tsx |   5 +-
 .../features/inventory/StockTransferFormPage.tsx   |   7 +-
 desktop/src/renderer/features/inventory/api.ts     |   6 +-
 .../features/receiving/GoodsReceiptDetailPage.tsx  |   5 +-
 .../features/receiving/NewGoodsReceiptPage.tsx     |   4 +-
 desktop/src/renderer/features/receiving/api.ts     |   4 +-
 .../src/renderer/features/sales/NewSalePage.tsx    |   4 +-
 .../src/renderer/features/sales/SaleDetailPage.tsx |  12 ++-
 desktop/src/renderer/features/sales/api.ts         |   4 +-
 .../features/subscription/SubscriptionPage.tsx     |   8 +-
 .../features/treasury/TreasuryTransferPages.tsx    |   4 +-
 desktop/src/renderer/features/treasury/api.ts      |   2 +-
 desktop/tests/fixtures/unsavedChanges.tsx          |  27 +++++-
 desktop/tests/subscriptionPurchase.test.mjs        |   5 +-
 desktop/tests/unsavedChanges.test.cjs              | 102 ++++++++++++++++++++-
 47 files changed, 367 insertions(+), 98 deletions(-)
```

Complete short status:

```text
 M backend/src/main/java/com/halerp/backend/audit/application/AuditService.java
 M backend/src/main/java/com/halerp/backend/customer/api/CustomerController.java
 M backend/src/main/java/com/halerp/backend/customer/application/CustomerService.java
 M backend/src/main/java/com/halerp/backend/dashboard/application/DashboardQueryService.java
 M backend/src/main/java/com/halerp/backend/financial/api/FinancialController.java
 M backend/src/main/java/com/halerp/backend/financial/persistence/FinancialMovementRepository.java
 M backend/src/main/java/com/halerp/backend/inventory/api/InventoryAdjustmentController.java
 M backend/src/main/java/com/halerp/backend/inventory/api/StockTransferController.java
 M backend/src/main/java/com/halerp/backend/operational/application/OperationalNoteService.java
 M backend/src/main/java/com/halerp/backend/operational/application/OperationalReminderService.java
 M backend/src/main/java/com/halerp/backend/producer/api/ProducerController.java
 M backend/src/main/java/com/halerp/backend/producer/application/ProducerService.java
 M backend/src/main/java/com/halerp/backend/receiving/api/GoodsReceiptController.java
 M backend/src/main/java/com/halerp/backend/sale/api/SaleController.java
 M backend/src/main/java/com/halerp/backend/sale/application/InsufficientStockException.java
 M backend/src/main/java/com/halerp/backend/sale/application/SaleService.java
 M backend/src/main/java/com/halerp/backend/shared/api/ApiErrorResponse.java
 M backend/src/main/java/com/halerp/backend/shared/api/GlobalExceptionHandler.java
 M backend/src/main/java/com/halerp/backend/shared/security/SecurityConfig.java
 M backend/src/main/java/com/halerp/backend/treasury/api/TreasuryTransferController.java
 M backend/src/test/java/com/halerp/backend/dashboard/application/DashboardQueryServiceTests.java
 M backend/src/test/java/com/halerp/backend/operational/application/OperationalNoteServiceAcceptanceTests.java
 M backend/src/test/java/com/halerp/backend/operational/application/OperationalReminderServiceAcceptanceTests.java
 M backend/src/test/java/com/halerp/backend/shared/api/InvalidDateRangeHttpTests.java
 M desktop/src/renderer/auth/types.ts
 M desktop/src/renderer/features/audit/AuditPage.tsx
 M desktop/src/renderer/features/audit/types.ts
 M desktop/src/renderer/features/currentAccounts/api.ts
 M desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx
 M desktop/src/renderer/features/definitions/PartyPages.tsx
 M desktop/src/renderer/features/definitions/api.ts
 M desktop/src/renderer/features/inventory/NewStockAdjustmentPage.tsx
 M desktop/src/renderer/features/inventory/StockTransferDetailPage.tsx
 M desktop/src/renderer/features/inventory/StockTransferFormPage.tsx
 M desktop/src/renderer/features/inventory/api.ts
 M desktop/src/renderer/features/receiving/GoodsReceiptDetailPage.tsx
 M desktop/src/renderer/features/receiving/NewGoodsReceiptPage.tsx
 M desktop/src/renderer/features/receiving/api.ts
 M desktop/src/renderer/features/sales/NewSalePage.tsx
 M desktop/src/renderer/features/sales/SaleDetailPage.tsx
 M desktop/src/renderer/features/sales/api.ts
 M desktop/src/renderer/features/subscription/SubscriptionPage.tsx
 M desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx
 M desktop/src/renderer/features/treasury/api.ts
 M desktop/tests/fixtures/unsavedChanges.tsx
 M desktop/tests/subscriptionPurchase.test.mjs
 M desktop/tests/unsavedChanges.test.cjs
?? backend/src/main/java/com/halerp/backend/shared/application/CreateSubmissionService.java
?? backend/src/main/resources/db/migration/V39__create_submission_receipts.sql
?? backend/src/test/java/com/halerp/backend/hardening/PreHksRemediationPostgresTests.java
?? backend/src/test/java/com/halerp/backend/masterdata/PartyCreateAuditTests.java
?? backend/src/test/java/com/halerp/backend/shared/api/InsufficientStockHttpTests.java
?? desktop/.tmp-remediation-tsconfig.json
?? desktop/src/renderer/features/audit/presentation.ts
?? desktop/src/renderer/shared/createSubmission.ts
?? desktop/src/renderer/shared/stockError.ts
?? desktop/src/renderer/shared/useCreateSubmission.ts
?? desktop/src/renderer/shared/useSubmissionLock.ts
?? desktop/tests/preHksRemediation.test.cjs
?? docs/PRE_HKS_REMEDIATION_IMPLEMENTATION_REPORT.md
```

**20. Remaining risks and limits**

- Request replay protection requires Idempotency-Key. The desktop supplies it on all audited create operations using this mechanism. Legacy clients that omit it retain their earlier behavior; independent keys intentionally allow distinct business records with the same name.
- Submission identity is retained within the mounted form. Closing/reopening the form or restarting the client creates a new identity. Crash-persistent draft/request recovery is outside this implementation.
- Receipts preserve the committed create response. Later updates or cancellation do not rewrite that response. New reads remain the source of current entity state.
- No receipt retention/purge policy was introduced. Receipts currently accumulate; eventual operational retention decisions must account for replay guarantees and existing data-retention rules.
- Historical note/reminder audit events without labels remain historical. They are not backfilled.
- The dashboard fix uses original-date reversal semantics already implemented by the ledger. The separate existing OperationalReportService.summary method still requests original movement types only; changing that separate summary endpoint was not included in the seven confirmed dashboard/dedicated-report defects.
- Focused tests cover the listed behaviors, not every HTTP/concurrency permutation or deployed multi-instance/network-loss scenario. A populated V38 upgrade rehearsal, full application build and final acceptance remain for the separate verification phase.
- The recovered temporary typecheck configuration remains in the working tree for implementation review.

**21. Intentionally deferred verification**

Full 262-case acceptance run; real application/Electron remediation walkthrough; screenshot campaign; complete remediation GUI report; broad backend regression campaign; production desktop build/package; populated-database migration rehearsal and final product acceptance decision.

The immutable artifacts/e2e-acceptance evidence, including its screenshots, FINAL_REPORT.md, TEST_MATRIX.md and SCREENSHOT_INDEX.md, was not modified. No HKS implementation work was started.
