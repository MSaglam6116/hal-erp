# Stage 5 files actually reviewed

Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.

Checked entries mean full-file source inspection, not tests/runtime verification. Stage 0–4 records are unchanged. The nine sale requests/forms/API/type files already fully reviewed in Stage 2 were consulted without new credit. Financial, settlement, HKS and e-invoice dependencies receive boundary/context ranges only, even where their entire small text was read.

New coverage: **30 files** (27 backend: 26 Java + V7 sales SQL; 3 desktop), **1,407 physical source lines**. 329 unique lines in these files had prior partial consultation and receive their first full-file credit here.

| Review group | Newly reviewed files | Full-file lines |
| --- | ---: | ---: |
| backend/sale/api | 5 | 112 |
| backend/sale/application | 13 | 683 |
| backend/sale/domain | 4 | 183 |
| backend/sale/persistence | 4 | 82 |
| desktop/sales/component / context | 1 | 8 |
| desktop/sales/page | 2 | 273 |
| migration | 1 | 66 |

## backend/sale/api

- [x] `backend/src/main/java/com/halerp/backend/sale/api/SaleController.java` — B062; 70 lines; sale api lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/api/dto/LastPriceResponse.java` — B062; 7 lines; sale api lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/api/dto/SaleAllocationResponse.java` — B062; 6 lines; sale api lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/api/dto/SaleItemResponse.java` — B062; 11 lines; sale api lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/api/dto/SaleResponse.java` — B062; 18 lines; sale api lifecycle, ownership, arithmetic and handoff integrity.

## backend/sale/application

- [x] `backend/src/main/java/com/halerp/backend/sale/application/DuplicateSaleItemException.java` — B063; 11 lines; sale application lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/application/DuplicateSaleNumberException.java` — B063; 9 lines; sale application lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/application/InactiveSaleMasterDataException.java` — B063; 9 lines; sale application lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/application/InsufficientStockException.java` — B063; 37 lines; sale application lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/application/InvalidSaleAmountException.java` — B063; 5 lines; sale application lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/application/InvalidSaleStateException.java` — B063; 5 lines; sale application lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/application/SaleCancellationConflictException.java` — B063; 5 lines; sale application lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/application/SaleCompletionConflictException.java` — B063; 5 lines; sale application lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/application/SaleLastPriceService.java` — B063; 44 lines; sale application lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/application/SaleNotFoundException.java` — B063; 7 lines; sale application lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/application/SaleProductUnitMismatchException.java` — B063; 11 lines; sale application lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/application/SaleService.java` — B063; 530 lines; sale application lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/application/SaleTenantBoundaryViolationException.java` — B064; 5 lines; sale application lifecycle, ownership, arithmetic and handoff integrity.

## backend/sale/domain

- [x] `backend/src/main/java/com/halerp/backend/sale/domain/Sale.java` — B065; 93 lines; sale domain lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/domain/SaleItem.java` — B065; 50 lines; sale domain lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/domain/SaleItemLotAllocation.java` — B065; 37 lines; sale domain lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/domain/SaleStatus.java` — B065; 3 lines; sale domain lifecycle, ownership, arithmetic and handoff integrity.

## backend/sale/persistence

- [x] `backend/src/main/java/com/halerp/backend/sale/persistence/LastPriceProjection.java` — B066; 14 lines; sale persistence lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/persistence/SaleItemLotAllocationRepository.java` — B066; 15 lines; sale persistence lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/persistence/SaleItemRepository.java` — B066; 20 lines; sale persistence lifecycle, ownership, arithmetic and handoff integrity.
- [x] `backend/src/main/java/com/halerp/backend/sale/persistence/SaleRepository.java` — B066; 33 lines; sale persistence lifecycle, ownership, arithmetic and handoff integrity.

## desktop/sales/component / context

- [x] `desktop/src/renderer/features/sales/components/SaleStatusBadge.tsx` — B209; 8 lines; sale desktop lifecycle, route identity, API and persisted totals presentation.

## desktop/sales/page

- [x] `desktop/src/renderer/features/sales/SaleDetailPage.tsx` — B210; 151 lines; sale desktop lifecycle, route identity, API and persisted totals presentation.
- [x] `desktop/src/renderer/features/sales/SalesListPage.tsx` — B210; 122 lines; sale desktop lifecycle, route identity, API and persisted totals presentation.

## migration

- [x] `backend/src/main/resources/db/migration/V7__sales.sql` — B237; 66 lines; sale schema lifecycle, totals and allocation invariants, static source only.

## Context and cumulative coverage

[context-files.csv](context-files.csv) records 39 pending boundary files / 2,578 lines and 46 previously reviewed files / 2,602 lines: **5,180 context lines**. Inclusive ranges count each line once per file in this Stage; repeated reads and grep-only discovery add no lines. Newly full-file inspections are excluded from context totals.

V7 contains only sale/item/allocation definitions and its inventory-required-lot constraint. Its complete static inspection receives coverage, consistently with prior-stage owned migrations. V8/V40/V50/V52/V53 remain NOT_REVIEWED as broader module migrations: only sale-boundary constraints were consulted. Findings in boundary files do not imply their whole financial/settlement/HKS/e-invoice module was reviewed.

Physical lines include blanks/comments and may contain long minified statements; they measure source lines, not logical statements or review difficulty. Context measures the inspected range, not a declaration of full-file coverage.

Cumulative full-file coverage: **503** of 1107; remaining **NOT_REVIEWED: 604**. All sale Java and desktop sale checklist entries are covered. [reviewed-files.csv](reviewed-files.csv) lists new full inspections; [coverage-checklist.csv](coverage-checklist.csv) preserves all earlier fields and original file/batch identities with this Stage's overlay.
