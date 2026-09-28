# Stage 7 workflow and contract trace

Static source at develop `4c356e43d14e35093554b36e650d165703e24445`; see [README.md](README.md) for evidence, classifications and proposed corrections. No runtime/database verification.

## Endpoints and desktop consumers

Prefix `/api/settlement`; every endpoint has controller-level ORG_ADMIN authorization. Service repeats current organization and branch ownership/access. All responses are settlement-owned DTOs mapped by the owned API client/types.

| Method/path suffix | Controller line | Service | Desktop API / visible consumer |
| --- | ---: | --- | --- |
| GET `/branches/{branchId}/eligible-consignment-sales?producerId&cutoffDate` | 27 | findEligible | eligibleSales / new-form preview |
| POST `/branches/{branchId}/producer-settlements` | 33 | createDraft | createDraft / new form |
| GET `/producer-settlements/{id}` | 40 | get | get / detail load |
| GET `/branches/{branchId}/producer-settlements` | 43 | findByBranch | listByBranch / no owned executable caller found |
| GET `/producers/{producerId}/producer-settlements` | 46 | findByProducer | listByProducer / producer history |
| PUT `/producer-settlements/{id}` | 51 | updateDraftAndRecalculate | updateDraft / no owned editor caller found |
| POST `/producer-settlements/{id}/recalculate` | 57 | recalculate | recalculate / DRAFT detail |
| POST `/producer-settlements/{id}/deductions` | 60 | addDeduction | addDeduction / DRAFT detail |
| DELETE `/producer-settlements/{id}/deductions/{deductionId}` | 66 | removeDeduction | removeDeduction / DRAFT detail |
| POST `/producer-settlements/{id}/confirm` | 71 | confirm | confirm / admin DRAFT dialog |
| POST `/producer-settlements/{id}/reverse` | 74 | reverse | reverse / admin CONFIRMED or NEEDS_REVIEW dialog |

No selection UUID list, partial-quantity claim, draft cancellation, review resolution or print/export endpoint is implemented here. Absence alone does not establish a mandated capability.

## Physical and monetary provenance

Producer account route → route producer/global selected branch/cutoff → eligible API → owned active producer and branch access → native query actual allocation/lot/COMPLETED sale/no active claim → preview read-only table. Creation independently reruns eligibility after branch lock and claims all fresh portions; no trusted frontend gross/price/amount enters the header.

Consignment receipt → direct lot (producer retained) → SaleService FIFO → SaleItemLotAllocation(actual consumed lot, quantity) → ProducerSettlementLine(frozen quantity, SaleItem.unitPrice, rounded gross). Transfer path instead leads to actual STOCK_TRANSFER destination lot with null producer: native eligibility excludes it. No origin-ancestry traversal occurs in settlement.

Per-portion gross rounds HALF_UP to cents before summation. Commission is one manual percentage/fixed input, not commercial-rule or HKS derived. Manual positive deductions sum to cents. Net is gross minus commission minus deductions, frozen when confirmed. PRODUCER_SETTLEMENT posts positive net on cutoff date with settlement UUID. ProducerPayment is separate negative pooled-account movement, not a settlement execution. Reversal posts original settlement movement negated on server-local current date with FINANCIAL_MOVEMENT/original UUID.

## Transaction/locking order

| Path | Source lock/write sequence | Consequence |
| --- | --- | --- |
| createDraft | Branch PESSIMISTIC_WRITE → header insert/ICM/audit → eligibility read (no sale/allocation lock) → unique active claims → totals | Same-branch drafts serialized; global active-claim index protects collisions; sale cancellation not coordinated by branch lock |
| update/recalculate | Scoped header PESSIMISTIC_WRITE → DRAFT checks/input flush → old draft lines deleted → fresh eligibility/claims → totals | Own draft mutations serialized; no expected client revision or sale eligibility locks |
| deduction add/remove | Scoped header lock → DRAFT check → scoped deduction insert/delete → totals | No mutation of confirmed deductions via this writer |
| confirm | Scoped header lock → DRAFT/stored amount check → CONFIRMED flush → scoped financial-account resolution/upsert → original movement → audit | Atomic posting; repeated valid confirmation safe; current claim/sale eligibility not rechecked |
| SaleService.cancel | Sale PESSIMISTIC_WRITE → inventory reversal → customer original compensation → CANCELLED persistence → active-claim lookup → unordered affected scoped settlement locks → confirmed-only review flag/audit | DRAFT claim stays stale; confirmed history reviewed. Future reverse lock order could deadlock |
| reverse | Scoped header lock → permitted-state/reason check → REVERSED flush → active claims deactivated → producer original compensation → audit | Atomic; NEEDS_REVIEW header flush fails current V50 before downstream writes |

Observed source has no REQUIRES_NEW separation in these paths. Sale cancellation hook and audit use MANDATORY propagation; ledger joins caller transaction. Account upsert/source uniqueness protect financial identity. Settlement header @Version supplements pessimistic locking, but an HTTP client does not submit its read revision.

## Claim/status matrix

| Sale / settlement | Active claim | Newly eligible? | Confirm/reverse behavior |
| --- | --- | --- | --- |
| COMPLETED / no claim | No | Yes if scope/cutoff/producer/acquisition match | New draft can claim |
| COMPLETED / DRAFT | Yes | No | Recalc replaces; confirm stored values |
| CANCELLED / DRAFT | Yes until recalc | No | Confirm wrongly permitted by existing Stage 5 C4 |
| COMPLETED / CONFIRMED | Yes | No | Confirm no-op; reverse exact money |
| CANCELLED / NEEDS_REVIEW | Yes | No | Amount frozen; reverse fails new S7-C1 |
| COMPLETED / REVERSED | No | Yes intentionally | New draft can claim; old history retained |
| CANCELLED / REVERSED | No | No | Eligibility sale-status predicate remains effective |

Database active-claim uniqueness applies per full allocation UUID; there is no quantity-splitting residual claim model. V50 prevents reactivation of inactive historical lines, and prevents non-DRAFT line/deduction deletion. It does not validate sale status when a header is confirmed. Detailed constraint coverage is in README section J.
