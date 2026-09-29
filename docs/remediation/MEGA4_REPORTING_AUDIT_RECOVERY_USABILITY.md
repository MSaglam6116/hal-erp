# Mega 4 — Reporting / Audit / Recovery Usability

## Outcome

| Finding | Status | Root fix | Surface | Migration | Focused proof |
|---|---|---|---|---|---|
| S6-C1 | DONE | Branch reporting resolves direct sources, producer settlements, and financial reversals through tenant-safe business ancestry. | Backend | None | `AdvancedReportServiceTests` |
| S10-C8 | DONE | Operational cash summaries sum original collection/payment movements together with their exact reversals and retain source-branch scope. | Backend | None | `OperationalReportServiceTests` |
| S6-C2 | DONE | Desktop movement types and Turkish labels match the current backend enum; unknown future values have a readable fallback. | Desktop | None | `mega4FinancialIntegrity.test.ts` |
| S6-C6 | DONE | Statement rows receive authoritative server-side `cancellable` state derived from persisted reversals, independent of page/filter visibility. | Backend + Desktop | None | `FinancialStatementServiceTests`; Mega 4 desktop tests |
| S6-C7 | DONE | Current-account and treasury exports page until the server's `last` marker and fail on non-advancing pagination. | Desktop | None | `mega4FinancialIntegrity.test.ts` |
| S10-C2 | DONE | Audit action/entity parity covers current backend enums and table/filter/CSV paths use bounded unknown-value fallbacks. | Desktop | None | `mega4AuditRecovery.test.ts` |
| S10-C9 | DONE | Inventory opening correction reason is validated and retained in mandatory append-only audit metadata without replacing the original opening reason. | Backend | None | `OpeningCorrectionServiceTests`; `AuditServiceTests` |
| S10-C10 | DONE | Subscription reference formatting pads to a minimum of six digits without truncating longer counters. | Schema | V59 | `mega4AuditRecovery.test.ts` |
| S3-C3 | DONE | Consignment receipt list retains page metadata, supports navigation, resets on filters, and rejects stale context results. | Desktop | None | `mega4RecoveryUx.test.ts` |
| S10-C6 | DONE | Reminder filter changes reset to page zero while page navigation preserves the requested page. | Desktop | None | `mega4RecoveryUx.test.ts` |
| S10-C7 | DONE | Platform subscription orders retain page metadata, navigate all pages, reset on status changes, and reject stale page/status results. | Desktop | None | `mega4RecoveryUx.test.ts` |
| S8-C7 | DONE | HKS attempts are owned by the selected notification; stale attempts cannot control retry visibility. | Desktop | None | `mega4RecoveryUx.test.ts` |
| S8-C8 | DONE | HKS reference/query results are bound to captured account/dataset/parent/query/criteria context; export uses the verified result context. | Desktop | None | `mega4RecoveryUx.test.ts` |
| S6-C8 | DONE | Treasury transfer account selectors distinguish loading, failed, retryable, and successful-empty states; submit requires a successful current load. | Desktop | None | `mega4RecoveryUx.test.ts` |

## Implemented invariants

- Financial report attribution is read-side only. Ledger rows and canonical amounts are unchanged. Direct source rows are organization-checked; `FINANCIAL_MOVEMENT` rows resolve the authoritative original movement in the same organization; producer settlement rows resolve their settlement branch.
- Effective cash uses movement-date period semantics and resolves reversal branch scope through the original collection/payment source. Original plus exact reversal nets to zero before the existing display sign conversion.
- Cancellation eligibility is computed for the visible original IDs by a repository query over all persisted reversal rows, so a reversal on another page or excluded by a filter still disables cancellation.
- `collectAllPages` has no fixed page ceiling. A server response whose page number differs from the requested page fails explicitly instead of returning a partial “complete” export.
- Correction reason provenance uses the narrowly whitelisted `correctionReason` audit field (SafeText, maximum 500), in the same transaction as the reversal. Existing opening reason data is never changed.
- V59 replaces only `assign_and_protect_subscription_order_reference`. It retains every digit using a dynamic minimum width, does not reset `subscription_order_reference_seq`, and does not update historical references.
- Desktop paging and HKS result ownership reuse the existing `RouteIdentityGuard`; stale success, error, and completion paths cannot replace the current context.
- HKS transport and provider gates remain unchanged and disabled by default.

## Tests and commands

- Checkpoint A backend: 10 tests, 0 failures, 0 errors, 0 skipped.
- Checkpoint A desktop: 6 tests, 0 failures, 0 errors, 0 skipped.
- Checkpoint B backend: 12 tests, 0 failures, 0 errors, 0 skipped.
- Checkpoint B desktop/migration contracts: 4 tests, 0 failures, 0 errors, 0 skipped.
- Checkpoint C desktop: 7 tests, 0 failures, 0 errors, 0 skipped.
- Final commands are the combined five-class Maven selection, `npm run test:mega4-ui-integrity`, and `npm run typecheck`; final observed results are recorded in the task handoff.
- No unrestricted Maven or desktop suite was run. PostgreSQL/Testcontainers execution was not required; the V59 contract is statically verified without a database connection.

## Historical and external safety

No historical repair was executed. No financial movement, opening reason, subscription reference, settlement history, or HKS external history was rewritten. No external database or provider was contacted. Stage 0–13 reports were not modified. B34, B02, B40+, and every finding outside Mega 4 remain untouched.
