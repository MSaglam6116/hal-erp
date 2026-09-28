# Stage 3 files actually reviewed

Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.

Checked entries are full-file source inspections in this Stage, not tests or runtime verification. Previously reviewed files receive no new coverage. Broader inventory, financial, settlement, HKS, operational and style dependencies remain pending their own reviews even where a small source was consulted in full as boundary context.

Newly reviewed: **44 files** (40 backend: 36 Java + 4 SQL; 4 desktop). **2,624 physical lines** including comments/blanks. **293** of these lines had been partially consulted in Stage 2; this is their first full-file coverage credit.

| Review group | New files | Full-file lines |
| --- | ---: | ---: |
| backend/consignment/api | 6 | 151 |
| backend/consignment/application | 4 | 382 |
| backend/consignment/domain | 3 | 188 |
| backend/consignment/persistence | 2 | 42 |
| backend/receiving/api | 3 | 101 |
| backend/receiving/application | 13 | 632 |
| backend/receiving/domain | 3 | 181 |
| backend/receiving/persistence | 2 | 53 |
| desktop/receiving/component / context | 1 | 10 |
| desktop/receiving/page | 3 | 711 |
| migration | 4 | 173 |

## backend/consignment/api

- [x] `backend/src/main/java/com/halerp/backend/consignment/api/ConsignmentReceiptController.java` — B051; 76 lines; receiving/consignment api contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/consignment/api/dto/ConsignmentReceiptItemRequest.java` — B051; 21 lines; receiving/consignment api contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/consignment/api/dto/ConsignmentReceiptItemResponse.java` — B051; 11 lines; receiving/consignment api contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/consignment/api/dto/ConsignmentReceiptRequest.java` — B051; 19 lines; receiving/consignment api contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/consignment/api/dto/ConsignmentReceiptResponse.java` — B051; 15 lines; receiving/consignment api contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/consignment/api/dto/ReverseConsignmentReceiptRequest.java` — B051; 9 lines; receiving/consignment api contracts, lifecycle and handoff integrity.

## backend/consignment/application

- [x] `backend/src/main/java/com/halerp/backend/consignment/application/ConsignmentReceiptConflictException.java` — B052; 11 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/consignment/application/ConsignmentReceiptNotFoundException.java` — B052; 7 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/consignment/application/ConsignmentReceiptService.java` — B052; 359 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/consignment/application/InvalidConsignmentReceiptStateException.java` — B052; 5 lines; receiving/consignment application contracts, lifecycle and handoff integrity.

## backend/consignment/domain

- [x] `backend/src/main/java/com/halerp/backend/consignment/domain/ConsignmentReceipt.java` — B053; 125 lines; receiving/consignment domain contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/consignment/domain/ConsignmentReceiptItem.java` — B053; 56 lines; receiving/consignment domain contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/consignment/domain/ConsignmentReceiptStatus.java` — B053; 7 lines; receiving/consignment domain contracts, lifecycle and handoff integrity.

## backend/consignment/persistence

- [x] `backend/src/main/java/com/halerp/backend/consignment/persistence/ConsignmentReceiptItemRepository.java` — B054; 18 lines; receiving/consignment persistence contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/consignment/persistence/ConsignmentReceiptRepository.java` — B054; 24 lines; receiving/consignment persistence contracts, lifecycle and handoff integrity.

## backend/receiving/api

- [x] `backend/src/main/java/com/halerp/backend/receiving/api/GoodsReceiptController.java` — B046; 69 lines; receiving/consignment api contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/api/dto/GoodsReceiptItemResponse.java` — B046; 12 lines; receiving/consignment api contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/api/dto/GoodsReceiptResponse.java` — B046; 20 lines; receiving/consignment api contracts, lifecycle and handoff integrity.

## backend/receiving/application

- [x] `backend/src/main/java/com/halerp/backend/receiving/application/DuplicateReceiptItemException.java` — B047; 11 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/application/DuplicateReceiptNumberException.java` — B047; 9 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptNotFoundException.java` — B047; 7 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptReversalConflictException.java` — B047; 7 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptService.java` — B047; 497 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/application/InactiveMasterDataException.java` — B047; 9 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/application/InboundReceiptItemData.java` — B047; 17 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/application/InvalidGoodsReceiptStateException.java` — B047; 5 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/application/InvalidWeightException.java` — B047; 5 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/application/ProductUnitMismatchException.java` — B047; 11 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/application/ReceiptCompletionConflictException.java` — B047; 7 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/application/ReceivingItemValidator.java` — B047; 42 lines; receiving/consignment application contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/application/TenantBoundaryViolationException.java` — B048; 5 lines; receiving/consignment application contracts, lifecycle and handoff integrity.

## backend/receiving/domain

- [x] `backend/src/main/java/com/halerp/backend/receiving/domain/GoodsReceipt.java` — B049; 113 lines; receiving/consignment domain contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/domain/GoodsReceiptItem.java` — B049; 65 lines; receiving/consignment domain contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/domain/GoodsReceiptStatus.java` — B049; 3 lines; receiving/consignment domain contracts, lifecycle and handoff integrity.

## backend/receiving/persistence

- [x] `backend/src/main/java/com/halerp/backend/receiving/persistence/GoodsReceiptItemRepository.java` — B050; 21 lines; receiving/consignment persistence contracts, lifecycle and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/receiving/persistence/GoodsReceiptRepository.java` — B050; 32 lines; receiving/consignment persistence contracts, lifecycle and handoff integrity.

## desktop/receiving/component / context

- [x] `desktop/src/renderer/features/receiving/components/ReceiptStatusBadge.tsx` — B180; 10 lines; receiving desktop lifecycle, state, API and detail/list/export behavior.

## desktop/receiving/page

- [x] `desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx` — B181; 268 lines; receiving desktop lifecycle, state, API and detail/list/export behavior.
- [x] `desktop/src/renderer/features/receiving/GoodsReceiptDetailPage.tsx` — B181; 193 lines; receiving desktop lifecycle, state, API and detail/list/export behavior.
- [x] `desktop/src/renderer/features/receiving/ReceivingListPage.tsx` — B181; 250 lines; receiving desktop lifecycle, state, API and detail/list/export behavior.

## migration

- [x] `backend/src/main/resources/db/migration/V14__goods_receipt_reversal.sql` — B233; 17 lines; receiving/consignment schema or submission/numbering support.
- [x] `backend/src/main/resources/db/migration/V39__create_submission_receipts.sql` — B235; 15 lines; receiving/consignment schema or submission/numbering support.
- [x] `backend/src/main/resources/db/migration/V4__goods_receipt_and_inventory.sql` — B236; 134 lines; receiving/consignment schema or submission/numbering support.
- [x] `backend/src/main/resources/db/migration/V5__lot_number_sequence.sql` — B237; 7 lines; receiving/consignment schema or submission/numbering support.

## Context and retained coverage

[context-files.csv](context-files.csv) records **23** pending dependency files / **1,494** consulted lines and **42** previously reviewed context files / **2,150** consulted lines; **3,644** context lines total. Ranges are inclusive, merged per file, and counted once in this Stage. File discovery/grep matches do not grant coverage or enter these line counts.

The three receiving request DTOs already inspected in Stage 2 remain Stage 2 coverage. GoodsReceiptService, GoodsReceiptController and ConsignmentReceiptPages were previously partial callers and are now fully reviewed. Every prior ledger field except the current cumulative state is preserved. All 1,107 Stage 0 identities/batches remain unchanged.

Cumulative full-file coverage: **396**. Remaining **NOT_REVIEWED: 711**. [coverage-checklist.csv](coverage-checklist.csv) is the cumulative overlay; [reviewed-files.csv](reviewed-files.csv) contains only the new full inspections.
