# Stage 6 files actually reviewed

Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.

Checked entries represent full-file source inspection for Stage 6, not runtime/test validation. Stage 0–5 documentation is unchanged. Every still-pending production entry in B067–B074, B136–B140 and B223–B226 was inspected, plus five owned schema migrations. V51 already has full Stage 2 credit and is context only.

New coverage: **91 files** (71 backend: 66 Java + 5 SQL; 20 desktop), **2,255 physical source lines**. 390 lines in now-full files had earlier partial consultation; this Stage gives their first full-file credit.

| Review group | New files | Full-file lines |
| --- | ---: | ---: |
| backend/financial/api | 9 | 212 |
| backend/financial/application | 12 | 518 |
| backend/financial/domain | 8 | 259 |
| backend/financial/persistence | 7 | 205 |
| backend/treasury/api | 11 | 37 |
| backend/treasury/application | 8 | 119 |
| backend/treasury/domain | 7 | 60 |
| backend/treasury/persistence | 4 | 32 |
| desktop/currentAccounts/API client | 1 | 31 |
| desktop/currentAccounts/component / context | 3 | 112 |
| desktop/currentAccounts/page | 7 | 258 |
| desktop/currentAccounts/shared utility / configuration | 2 | 40 |
| desktop/currentAccounts/types | 1 | 54 |
| desktop/treasury/API client | 1 | 22 |
| desktop/treasury/component / context | 2 | 22 |
| desktop/treasury/page | 2 | 54 |
| desktop/treasury/types | 1 | 15 |
| migration | 5 | 205 |

## backend/financial/api

- [x] `backend/src/main/java/com/halerp/backend/financial/api/FinancialController.java` — B067; 100 lines; backend/financial/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/api/dto/CreateCustomerCollectionRequest.java` — B067; 19 lines; backend/financial/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/api/dto/CreateProducerPaymentRequest.java` — B067; 19 lines; backend/financial/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/api/dto/CustomerCollectionResponse.java` — B067; 11 lines; backend/financial/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/api/dto/FinancialBalanceResponse.java` — B067; 9 lines; backend/financial/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/api/dto/FinancialMovementResponse.java` — B067; 12 lines; backend/financial/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/api/dto/FinancialStatementResponse.java` — B067; 22 lines; backend/financial/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/api/dto/PartyBalanceResponse.java` — B067; 9 lines; backend/financial/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/api/dto/ProducerPaymentResponse.java` — B067; 11 lines; backend/financial/api posting, scope, amounts, lifecycle, locking and query integrity.

## backend/financial/application

- [x] `backend/src/main/java/com/halerp/backend/financial/application/CollectionNotFoundException.java` — B068; 7 lines; backend/financial/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/application/DuplicateFinancialMovementException.java` — B068; 5 lines; backend/financial/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/application/FinancialAmountException.java` — B068; 5 lines; backend/financial/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/application/FinancialLedgerService.java` — B068; 109 lines; backend/financial/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/application/FinancialQueryService.java` — B068; 163 lines; backend/financial/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/application/FinancialReversalConflictException.java` — B068; 5 lines; backend/financial/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/application/FinancialTenantBoundaryException.java` — B068; 5 lines; backend/financial/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/application/FinancialTransactionService.java` — B068; 189 lines; backend/financial/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/application/InactiveFinancialMasterDataException.java` — B068; 9 lines; backend/financial/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/application/InvalidFinancialTransactionStateException.java` — B068; 5 lines; backend/financial/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/application/MissingPurchaseCostException.java` — B068; 9 lines; backend/financial/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/application/ProducerPaymentNotFoundException.java` — B068; 7 lines; backend/financial/application posting, scope, amounts, lifecycle, locking and query integrity.

## backend/financial/domain

- [x] `backend/src/main/java/com/halerp/backend/financial/domain/CustomerCollection.java` — B069; 67 lines; backend/financial/domain posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/domain/FinancialAccount.java` — B069; 31 lines; backend/financial/domain posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/domain/FinancialMovement.java` — B069; 67 lines; backend/financial/domain posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/domain/FinancialMovementType.java` — B069; 18 lines; backend/financial/domain posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/domain/FinancialPartyType.java` — B069; 3 lines; backend/financial/domain posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/domain/FinancialTransactionStatus.java` — B069; 3 lines; backend/financial/domain posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/domain/PaymentMethod.java` — B069; 3 lines; backend/financial/domain posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/domain/ProducerPayment.java` — B069; 67 lines; backend/financial/domain posting, scope, amounts, lifecycle, locking and query integrity.

## backend/financial/persistence

- [x] `backend/src/main/java/com/halerp/backend/financial/persistence/CustomerCollectionRepository.java` — B070; 14 lines; backend/financial/persistence posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/persistence/DashboardFinancialProjection.java` — B070; 8 lines; backend/financial/persistence posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/persistence/FinancialAccountRepository.java` — B070; 11 lines; backend/financial/persistence posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/persistence/FinancialAccountStore.java` — B070; 32 lines; backend/financial/persistence posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/persistence/FinancialMovementRepository.java` — B070; 117 lines; backend/financial/persistence posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/persistence/PartyBalanceProjection.java` — B070; 9 lines; backend/financial/persistence posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/financial/persistence/ProducerPaymentRepository.java` — B070; 14 lines; backend/financial/persistence posting, scope, amounts, lifecycle, locking and query integrity.

## backend/treasury/api

- [x] `backend/src/main/java/com/halerp/backend/treasury/api/TreasuryController.java` — B071; 10 lines; backend/treasury/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/api/TreasuryStatementController.java` — B071; 2 lines; backend/treasury/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/api/TreasuryTransferController.java` — B071; 2 lines; backend/treasury/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/api/dto/CreateTreasuryAccountRequest.java` — B071; 5 lines; backend/treasury/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/api/dto/CreateTreasuryTransferRequest.java` — B071; 3 lines; backend/treasury/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/api/dto/TreasuryAccountResponse.java` — B071; 5 lines; backend/treasury/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/api/dto/TreasuryActiveRequest.java` — B071; 2 lines; backend/treasury/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/api/dto/TreasuryMovementResponse.java` — B071; 1 lines; backend/treasury/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/api/dto/TreasuryOpeningBalanceRequest.java` — B071; 5 lines; backend/treasury/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/api/dto/TreasuryStatementResponse.java` — B071; 1 lines; backend/treasury/api posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/api/dto/TreasuryTransferResponse.java` — B071; 1 lines; backend/treasury/api posting, scope, amounts, lifecycle, locking and query integrity.

## backend/treasury/application

- [x] `backend/src/main/java/com/halerp/backend/treasury/application/TreasuryAccountService.java` — B072; 24 lines; backend/treasury/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/application/TreasuryConflictException.java` — B072; 2 lines; backend/treasury/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/application/TreasuryLedgerService.java` — B072; 35 lines; backend/treasury/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/application/TreasuryNotFoundException.java` — B072; 2 lines; backend/treasury/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/application/TreasuryQueryService.java` — B072; 46 lines; backend/treasury/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/application/TreasuryRequestException.java` — B072; 1 lines; backend/treasury/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/application/TreasuryTenantBoundaryException.java` — B072; 2 lines; backend/treasury/application posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/application/TreasuryTransferService.java` — B072; 7 lines; backend/treasury/application posting, scope, amounts, lifecycle, locking and query integrity.

## backend/treasury/domain

- [x] `backend/src/main/java/com/halerp/backend/treasury/domain/TreasuryAccount.java` — B073; 25 lines; backend/treasury/domain posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/domain/TreasuryAccountType.java` — B073; 2 lines; backend/treasury/domain posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/domain/TreasuryMovement.java` — B073; 18 lines; backend/treasury/domain posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/domain/TreasuryMovementType.java` — B073; 2 lines; backend/treasury/domain posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/domain/TreasuryReferenceType.java` — B073; 2 lines; backend/treasury/domain posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/domain/TreasuryTransfer.java` — B073; 10 lines; backend/treasury/domain posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/domain/TreasuryTransferStatus.java` — B073; 1 lines; backend/treasury/domain posting, scope, amounts, lifecycle, locking and query integrity.

## backend/treasury/persistence

- [x] `backend/src/main/java/com/halerp/backend/treasury/persistence/TreasuryAccountRepository.java` — B074; 9 lines; backend/treasury/persistence posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/persistence/TreasuryBalanceProjection.java` — B074; 3 lines; backend/treasury/persistence posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/persistence/TreasuryMovementRepository.java` — B074; 18 lines; backend/treasury/persistence posting, scope, amounts, lifecycle, locking and query integrity.
- [x] `backend/src/main/java/com/halerp/backend/treasury/persistence/TreasuryTransferRepository.java` — B074; 2 lines; backend/treasury/persistence posting, scope, amounts, lifecycle, locking and query integrity.

## desktop/currentAccounts/API client

- [x] `desktop/src/renderer/features/currentAccounts/api.ts` — B136; 31 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.

## desktop/currentAccounts/component / context

- [x] `desktop/src/renderer/features/currentAccounts/components/BalanceCard.tsx` — B137; 11 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.
- [x] `desktop/src/renderer/features/currentAccounts/components/FinancialMovementTable.tsx` — B137; 27 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.
- [x] `desktop/src/renderer/features/currentAccounts/components/TransactionDialog.tsx` — B137; 74 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.

## desktop/currentAccounts/page

- [x] `desktop/src/renderer/features/currentAccounts/CurrentAccountsPage.tsx` — B138; 13 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.
- [x] `desktop/src/renderer/features/currentAccounts/CustomerAccountDetailPage.tsx` — B138; 2 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.
- [x] `desktop/src/renderer/features/currentAccounts/CustomerAccountsPage.tsx` — B138; 2 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.
- [x] `desktop/src/renderer/features/currentAccounts/ProducerAccountDetailPage.tsx` — B138; 2 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.
- [x] `desktop/src/renderer/features/currentAccounts/ProducerAccountsPage.tsx` — B138; 2 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.
- [x] `desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx` — B138; 176 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.
- [x] `desktop/src/renderer/features/currentAccounts/components/AccountsListPage.tsx` — B138; 61 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.

## desktop/currentAccounts/shared utility / configuration

- [x] `desktop/src/renderer/features/currentAccounts/format.ts` — B139; 26 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.
- [x] `desktop/src/renderer/features/currentAccounts/presentation.ts` — B139; 14 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.

## desktop/currentAccounts/types

- [x] `desktop/src/renderer/features/currentAccounts/types.ts` — B140; 54 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.

## desktop/treasury/API client

- [x] `desktop/src/renderer/features/treasury/api.ts` — B223; 22 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.

## desktop/treasury/component / context

- [x] `desktop/src/renderer/features/treasury/TreasuryStatementSection.tsx` — B224; 8 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.
- [x] `desktop/src/renderer/features/treasury/shared.tsx` — B224; 14 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.

## desktop/treasury/page

- [x] `desktop/src/renderer/features/treasury/TreasuryPages.tsx` — B225; 44 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.
- [x] `desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx` — B225; 10 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.

## desktop/treasury/types

- [x] `desktop/src/renderer/features/treasury/types.ts` — B226; 15 lines; current-account/treasury desktop state, forms, labels, API contracts, actions and statements.

## migration

- [x] `backend/src/main/resources/db/migration/V20__treasury_foundation.sql` — B233; 54 lines; financial/treasury owned SQL constraints and migration definitions, statically inspected only.
- [x] `backend/src/main/resources/db/migration/V21__collection_payment_treasury_integration.sql` — B234; 11 lines; financial/treasury owned SQL constraints and migration definitions, statically inspected only.
- [x] `backend/src/main/resources/db/migration/V22__treasury_transfers.sql` — B234; 20 lines; financial/treasury owned SQL constraints and migration definitions, statically inspected only.
- [x] `backend/src/main/resources/db/migration/V8__financial_ledger.sql` — B237; 65 lines; financial/treasury owned SQL constraints and migration definitions, statically inspected only.
- [x] `backend/src/main/resources/db/migration/V9__collections_and_payments.sql` — B237; 55 lines; financial/treasury owned SQL constraints and migration definitions, statically inspected only.

## Context and cumulative record

[context-files.csv](context-files.csv) records 8 pending boundary files / 228 lines and 16 prior-reviewed files / 875 lines: **1,103 partial/context lines**. Each physical line is counted once per file this Stage; rereads and searches add no lines. Full-file coverage is excluded from context totals.

ReportController was read as financial query entrypoint context, including surrounding endpoint declarations; this grants no reporting implementation credit. AdvancedReportService was limited to financial scope/query helpers. Opening imports/corrections, audit and settlement posting snippets remain NOT_REVIEWED for their later module review. No full settlement calculation, eligibility, confirmation/reversal lifecycle or settlement UI review occurred. V25/V50 remain mixed boundary migrations, not full inspections.

Physical lines include blanks/comments and long minified Java/TSX statements. Counts measure text, not logical statement count or complexity. Inclusive ranges and SHA-256 hashes make the record reproducible without running application code.

Cumulative full-file coverage: **594 / 1107**; **NOT_REVIEWED: 513**. [coverage-checklist.csv](coverage-checklist.csv) preserves all original identities, batches and Stage 1–5 fields. [reviewed-files.csv](reviewed-files.csv) lists only new full-file inspections.
