# Stage 7 files actually reviewed

Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.

Checked entries mean full-file static source inspection. They do not mean runtime, legal or accounting-policy validation. Every pending production entry in B075–B078 and B212–B214 was inspected, plus all of V50. Stage 0–6 records are unchanged.

New coverage: **25 files** (22 backend: 21 Java + 1 SQL; 3 desktop), **1,665 physical source lines**. 549 lines in these files were previously consulted partially; this is their first full-file credit.

| Review group | Newly reviewed | Full-file lines |
| --- | ---: | ---: |
| backend/settlement/api | 9 | 221 |
| backend/settlement/application | 4 | 385 |
| backend/settlement/domain | 5 | 362 |
| backend/settlement/persistence | 3 | 94 |
| desktop/settlement/API client | 1 | 40 |
| desktop/settlement/page | 1 | 217 |
| desktop/settlement/types | 1 | 95 |
| migration | 1 | 251 |

## backend/settlement/api

- [x] `backend/src/main/java/com/halerp/backend/settlement/api/ProducerSettlementController.java` — B075; 78 lines; backend/settlement/api eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/api/dto/AddSettlementDeductionRequest.java` — B075; 12 lines; backend/settlement/api eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/api/dto/CreateProducerSettlementRequest.java` — B075; 11 lines; backend/settlement/api eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/api/dto/EligibleConsignmentSalePortionResponse.java` — B075; 24 lines; backend/settlement/api eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/api/dto/ProducerSettlementLineResponse.java` — B075; 26 lines; backend/settlement/api eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/api/dto/ProducerSettlementResponse.java` — B075; 39 lines; backend/settlement/api eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/api/dto/ReverseProducerSettlementRequest.java` — B075; 5 lines; backend/settlement/api eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/api/dto/SettlementDeductionResponse.java` — B075; 16 lines; backend/settlement/api eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/api/dto/UpdateProducerSettlementDraftRequest.java` — B075; 10 lines; backend/settlement/api eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.

## backend/settlement/application

- [x] `backend/src/main/java/com/halerp/backend/settlement/application/InvalidProducerSettlementStateException.java` — B076; 5 lines; backend/settlement/application eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementConflictException.java` — B076; 15 lines; backend/settlement/application eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementNotFoundException.java` — B076; 7 lines; backend/settlement/application eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java` — B076; 358 lines; backend/settlement/application eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.

## backend/settlement/domain

- [x] `backend/src/main/java/com/halerp/backend/settlement/domain/ProducerConsignmentSettlement.java` — B077; 210 lines; backend/settlement/domain eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/domain/ProducerSettlementLine.java` — B077; 71 lines; backend/settlement/domain eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/domain/ProducerSettlementStatus.java` — B077; 18 lines; backend/settlement/domain eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/domain/SettlementDeduction.java` — B077; 47 lines; backend/settlement/domain eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/domain/SettlementDeductionCategory.java` — B077; 16 lines; backend/settlement/domain eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.

## backend/settlement/persistence

- [x] `backend/src/main/java/com/halerp/backend/settlement/persistence/ProducerConsignmentSettlementRepository.java` — B078; 30 lines; backend/settlement/persistence eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/persistence/ProducerSettlementLineRepository.java` — B078; 50 lines; backend/settlement/persistence eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.
- [x] `backend/src/main/java/com/halerp/backend/settlement/persistence/SettlementDeductionRepository.java` — B078; 14 lines; backend/settlement/persistence eligibility, claims, lifecycle, scope, arithmetic, persistence and errors.

## desktop/settlement/API client

- [x] `desktop/src/renderer/features/settlement/api.ts` — B212; 40 lines; settlement list/new/detail state, inputs, API/types, actions and current-account links.

## desktop/settlement/page

- [x] `desktop/src/renderer/features/settlement/SettlementPages.tsx` — B213; 217 lines; settlement list/new/detail state, inputs, API/types, actions and current-account links.

## desktop/settlement/types

- [x] `desktop/src/renderer/features/settlement/types.ts` — B214; 95 lines; settlement list/new/detail state, inputs, API/types, actions and current-account links.

## migration

- [x] `backend/src/main/resources/db/migration/V50__phase_5f_producer_consignment_settlement.sql` — B236; 251 lines; entire settlement schema, ledger/audit extensions, number allocation, checks and triggers; static SQL inspection only.

## Context and cumulative record

[context-files.csv](context-files.csv) records **808 partial/context physical lines**: 4 pending boundary files / 63 lines and 24 previously reviewed files / 745 lines. Inclusive ranges count each physical line once per file this Stage. Searches, rereads and full-file Stage 7 coverage add no context lines.

AuditService, AdvancedReportService and mixed V40/V52 migrations remain NOT_REVIEWED. Only their settlement-facing snippets were inspected. Prior security/organization/inventory/sale/financial/current-account/shared sources receive no new full-file credit. All settlement sources and V50 were read entirely even if earlier stages had partial consultation.

Supporting business documentation: docs/domain/TRADER_COMMISSION_AGENT_ANALYSIS.md lines 224–237 and 269–278 (24 lines); docs/domain/REGULATORY_ASSUMPTIONS.md lines 108–137 (30 lines). These 54 lines are separate from production source totals and grant no coverage credit. Prior-stage reports/ledgers were consulted as the authoritative record; those administrative reads are not source inspection counts.

Physical source lines include blanks/comments and long minified statements. SHA-256 hashes identify the inspected snapshot. Neither line count nor a checked file implies every runtime behavior is established.

Cumulative full-file coverage: **619 / 1107**; **NOT_REVIEWED: 488**. [coverage-checklist.csv](coverage-checklist.csv) preserves Stage 0 identities/batches and every Stage 1–6 field; only Stage 7 full inspections advance cumulative_state. [reviewed-files.csv](reviewed-files.csv) contains only the 25 new full-file inspections.
