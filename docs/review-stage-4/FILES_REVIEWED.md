# Stage 4 files actually reviewed

Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.

Checked entries represent full-file source inspection, not tests or runtime verification. Existing Stage 0–3 records are unchanged. Consulted sales, settlement, onboarding and audit dependencies receive no new file credit even where their complete text was read at a boundary.

New coverage: **77 files** (60 backend: 57 Java + 3 inventory SQL; 17 desktop), **3,003 physical source lines**. 409 unique lines in these files had previously been consulted partially; they receive their first full-file credit here.

| Review group | Newly reviewed files | Full-file lines |
| --- | ---: | ---: |
| backend/inventory/api | 17 | 313 |
| backend/inventory/application | 12 | 713 |
| backend/inventory/domain | 14 | 429 |
| backend/inventory/persistence | 14 | 416 |
| desktop/inventory/API client | 1 | 44 |
| desktop/inventory/component / context | 5 | 135 |
| desktop/inventory/page | 10 | 674 |
| desktop/inventory/types | 1 | 181 |
| migration | 3 | 98 |

## backend/inventory/api

- [x] `backend/src/main/java/com/halerp/backend/inventory/api/InventoryAdjustmentController.java` — B055; 46 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/InventoryController.java` — B055; 108 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/StockTransferController.java` — B055; 11 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/dto/BranchInventoryResponse.java` — B055; 9 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/dto/CreateStockAdjustmentRequest.java` — B055; 15 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/dto/InventoryMovementResponse.java` — B055; 30 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/dto/InventoryOperationSummaryResponse.java` — B055; 19 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/dto/LotInventoryResponse.java` — B055; 21 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/dto/ProductLotInventoryResponse.java` — B055; 21 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/dto/StockAdjustmentAllocationResponse.java` — B055; 4 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/dto/StockAdjustmentResponse.java` — B055; 13 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/dto/StockTransferAllocationResponse.java` — B055; 2 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/dto/StockTransferItemRequest.java` — B056; 4 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/dto/StockTransferItemResponse.java` — B056; 2 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/dto/StockTransferListResponse.java` — B056; 2 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/dto/StockTransferRequest.java` — B056; 4 lines; inventory api stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/api/dto/StockTransferResponse.java` — B056; 2 lines; inventory api stock lifecycle, scope and ledger integrity.

## backend/inventory/application

- [x] `backend/src/main/java/com/halerp/backend/inventory/application/InvalidInventoryMovementFilterException.java` — B057; 5 lines; inventory application stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/application/InventoryMovementQueryService.java` — B057; 221 lines; inventory application stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/application/InventoryOperationSummaryService.java` — B057; 58 lines; inventory application stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/application/InventoryQueryService.java` — B057; 93 lines; inventory application stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/application/InventoryTenantBoundaryException.java` — B057; 7 lines; inventory application stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/application/LotNotFoundException.java` — B057; 7 lines; inventory application stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/application/StockAdjustmentConflictException.java` — B057; 4 lines; inventory application stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/application/StockAdjustmentNotFoundException.java` — B057; 5 lines; inventory application stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/application/StockAdjustmentService.java` — B057; 282 lines; inventory application stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/application/StockTransferConflictException.java` — B057; 1 lines; inventory application stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/application/StockTransferNotFoundException.java` — B057; 1 lines; inventory application stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/application/StockTransferService.java` — B057; 29 lines; inventory application stock lifecycle, scope and ledger integrity.

## backend/inventory/domain

- [x] `backend/src/main/java/com/halerp/backend/inventory/domain/InventoryMovement.java` — B058; 89 lines; inventory domain stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/domain/InventoryMovementType.java` — B058; 24 lines; inventory domain stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/domain/InventoryOperationBucket.java` — B058; 46 lines; inventory domain stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/domain/Lot.java` — B058; 152 lines; inventory domain stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/domain/LotAcquisitionType.java` — B058; 7 lines; inventory domain stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/domain/LotOriginType.java` — B058; 3 lines; inventory domain stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/domain/StockAdjustment.java` — B058; 58 lines; inventory domain stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/domain/StockAdjustmentAllocation.java` — B058; 24 lines; inventory domain stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/domain/StockAdjustmentStatus.java` — B058; 6 lines; inventory domain stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/domain/StockAdjustmentType.java` — B058; 3 lines; inventory domain stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/domain/StockTransfer.java` — B058; 9 lines; inventory domain stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/domain/StockTransferAllocation.java` — B058; 3 lines; inventory domain stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/domain/StockTransferItem.java` — B059; 3 lines; inventory domain stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/domain/StockTransferStatus.java` — B059; 2 lines; inventory domain stock lifecycle, scope and ledger integrity.

## backend/inventory/persistence

- [x] `backend/src/main/java/com/halerp/backend/inventory/persistence/BranchInventoryProjection.java` — B060; 14 lines; inventory persistence stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/persistence/DashboardInventoryProjection.java` — B060; 7 lines; inventory persistence stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/persistence/InventoryMovementRepository.java` — B060; 199 lines; inventory persistence stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/persistence/InventoryOperationSummaryProjection.java` — B060; 33 lines; inventory persistence stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/persistence/LotInventoryProjection.java` — B060; 9 lines; inventory persistence stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/persistence/LotRemainingProjection.java` — B060; 9 lines; inventory persistence stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/persistence/LotRepository.java` — B060; 61 lines; inventory persistence stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/persistence/ProductLotInventoryProjection.java` — B060; 33 lines; inventory persistence stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/persistence/StockAdjustmentAllocationRepository.java` — B060; 8 lines; inventory persistence stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/persistence/StockAdjustmentRepository.java` — B060; 14 lines; inventory persistence stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/persistence/StockTransferAllocationRepository.java` — B060; 3 lines; inventory persistence stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/persistence/StockTransferItemCountProjection.java` — B060; 8 lines; inventory persistence stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/persistence/StockTransferItemRepository.java` — B061; 9 lines; inventory persistence stock lifecycle, scope and ledger integrity.
- [x] `backend/src/main/java/com/halerp/backend/inventory/persistence/StockTransferRepository.java` — B061; 9 lines; inventory persistence stock lifecycle, scope and ledger integrity.

## desktop/inventory/API client

- [x] `desktop/src/renderer/features/inventory/api.ts` — B157; 44 lines; inventory desktop state/input, API contract, routing and presentation.

## desktop/inventory/component / context

- [x] `desktop/src/renderer/features/inventory/InventoryTabs.tsx` — B158; 16 lines; inventory desktop state/input, API contract, routing and presentation.
- [x] `desktop/src/renderer/features/inventory/components/InventoryMovementSection.tsx` — B158; 49 lines; inventory desktop state/input, API contract, routing and presentation.
- [x] `desktop/src/renderer/features/inventory/components/InventoryMovementTable.tsx` — B158; 44 lines; inventory desktop state/input, API contract, routing and presentation.
- [x] `desktop/src/renderer/features/inventory/components/InventoryMovementTypeBadge.tsx` — B158; 22 lines; inventory desktop state/input, API contract, routing and presentation.
- [x] `desktop/src/renderer/features/inventory/components/StockLevelBadge.tsx` — B158; 4 lines; inventory desktop state/input, API contract, routing and presentation.

## desktop/inventory/page

- [x] `desktop/src/renderer/features/inventory/InventoryListPage.tsx` — B159; 74 lines; inventory desktop state/input, API contract, routing and presentation.
- [x] `desktop/src/renderer/features/inventory/InventoryMovementsPage.tsx` — B159; 81 lines; inventory desktop state/input, API contract, routing and presentation.
- [x] `desktop/src/renderer/features/inventory/InventoryOperationSummaryPage.tsx` — B159; 91 lines; inventory desktop state/input, API contract, routing and presentation.
- [x] `desktop/src/renderer/features/inventory/InventoryProductDetailPage.tsx` — B159; 74 lines; inventory desktop state/input, API contract, routing and presentation.
- [x] `desktop/src/renderer/features/inventory/LotDetailPage.tsx` — B159; 58 lines; inventory desktop state/input, API contract, routing and presentation.
- [x] `desktop/src/renderer/features/inventory/NewStockAdjustmentPage.tsx` — B159; 110 lines; inventory desktop state/input, API contract, routing and presentation.
- [x] `desktop/src/renderer/features/inventory/StockAdjustmentDetailPage.tsx` — B159; 70 lines; inventory desktop state/input, API contract, routing and presentation.
- [x] `desktop/src/renderer/features/inventory/StockTransferDetailPage.tsx` — B159; 31 lines; inventory desktop state/input, API contract, routing and presentation.
- [x] `desktop/src/renderer/features/inventory/StockTransferFormPage.tsx` — B159; 57 lines; inventory desktop state/input, API contract, routing and presentation.
- [x] `desktop/src/renderer/features/inventory/StockTransfersPage.tsx` — B159; 28 lines; inventory desktop state/input, API contract, routing and presentation.

## desktop/inventory/types

- [x] `desktop/src/renderer/features/inventory/types.ts` — B160; 181 lines; inventory desktop state/input, API contract, routing and presentation.

## migration

- [x] `backend/src/main/resources/db/migration/V15__stock_adjustments_and_lot_origins.sql` — B233; 57 lines; inventory schema invariants and migration evolution, static source only.
- [x] `backend/src/main/resources/db/migration/V16__stock_adjustment_reversal.sql` — B233; 21 lines; inventory schema invariants and migration evolution, static source only.
- [x] `backend/src/main/resources/db/migration/V17__stock_transfers.sql` — B233; 20 lines; inventory schema invariants and migration evolution, static source only.

## Context and cumulative coverage

[context-files.csv](context-files.csv) records 8 pending boundary dependencies / 330 lines and 18 prior-reviewed files / 1160 lines: **1490 context lines** total. Inclusive ranges count each line once per file in this Stage; repeated reads and grep-only discovery do not add lines. Context excludes newly full-file inspections.

V15–V17 are wholly inventory schema definitions and were reviewed fully as static supporting production sources. V25/V40 are mixed schema dependencies consulted in ranges only and remain NOT_REVIEWED. Receiving/consignment, shared security, shared desktop and product selector files retain their existing coverage.

Physical lines include blanks/comments. Minified Java and TSX contain long physical lines; these totals measure source lines, not review difficulty or logical statements.

Cumulative full-file coverage: **473** of 1107; remaining **NOT_REVIEWED: 634**. All inventory Java and inventory desktop checklist entries are covered. [reviewed-files.csv](reviewed-files.csv) records new full inspections; [coverage-checklist.csv](coverage-checklist.csv) is the cumulative overlay, preserving previous stage fields and file/batch identities.
