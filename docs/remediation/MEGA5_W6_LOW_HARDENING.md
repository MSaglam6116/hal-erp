# Mega 5 — W6 Low Hardening / Contract Feedback

This campaign closed only B40–B47. It changed no historical data, external provider behavior, or database schema.

| Finding | Status | Root fix | Backend/Desktop | Migration | Focused tests |
|---|---|---|---|---|---|
| Stage1 C2 | DONE | User lists preserve assignments but derive effective access from active branch and company state. | Backend | None | `UserAccessHardeningTests` |
| Stage1 C5 | DONE | Desktop password feedback now mirrors the authoritative backend policy, including UTF-8 bytes, controls, common values, sequences, and username exclusion. | Desktop + existing backend contract | None | `mega5AuthSecurity.test.ts` |
| Stage1 C3 | DONE | Organization active changes and platform password changes write trusted, credential-free audit events; `PLATFORM_USER` has a platform-scoped presentation contract. | Backend + Desktop | None | `SecurityAuditHardeningTests`, `mega5AuthSecurity.test.ts` |
| Stage1 C4 | DONE | Login tracking has a synchronized hard key cap and one bounded aggregate fallback throttle under capacity pressure. | Backend | None | `LoginAttemptLimiterTests` |
| Stage2 C2 | DONE | Customer risk is rendered only for customer results carrying applicable risk evidence. | Desktop | None | `mega5CommercialContracts.test.ts` |
| Stage2 C3 | DONE | Party create payloads null non-applicable hidden identity and tax-office fields. | Desktop | None | `mega5CommercialContracts.test.ts` |
| Stage2 C5 | DONE | Risk edit open/cancel/save and customer changes rebuild from the authoritative server baseline. | Desktop | None | `mega5CommercialContracts.test.ts` |
| Stage2 C4 | DONE | Invalid selected manual rules remain removable, while invalid unselected rules cannot be re-added. | Desktop | None | `mega5CommercialContracts.test.ts` |
| Stage2 C6 | DONE | Rule guidance now describes working manual selection and immutable clone terms truthfully. | Desktop | None | `mega5CommercialContracts.test.ts` |
| Stage2 C7 | DONE | Preview base validation uses the operational 17-integer/2-fraction money range with explicit overflow and scale rejection. | Backend | None | `CommercialRulesV2Tests` |
| S4-C6 | DONE | Inventory summary links carry the applied accessible branch through product and lot drill-down. | Desktop | None | `mega5InventorySettlement.test.ts` |
| S7-C5 | DONE | Settlement entry, list, detail, and pre-load behavior match the existing ORG_ADMIN-only backend policy. | Desktop | None | `mega5InventorySettlement.test.ts` |
| S7-C6 | DONE | Settlement unit prices use four-place unit-price formatting; financial totals retain money formatting. | Desktop | None | `mega5InventorySettlement.test.ts` |
| S9-C6 | DONE | Mixed e-document history shows type-aware statuses, including cancellation, and exposes invoice query only for EFATURA. | Desktop | None | `mega5EDocumentPresentation.test.ts` |

## Verification

- Checkpoint A rerun: backend 22 tests, 0 failures, 0 errors, 0 skipped; desktop 4 tests, 0 failures, 0 errors, 0 skipped.
- Checkpoint B: backend 7 tests, 0 failures, 0 errors, 0 skipped; desktop 5 tests, 0 failures, 0 errors, 0 skipped. The final combined runs reconfirmed this surface.
- Checkpoint C rerun: desktop 3 tests, 0 failures, 0 errors, 0 skipped.
- Checkpoint D: desktop 2 tests, 0 failures, 0 errors, 0 skipped. The final combined run reconfirmed this surface.
- Final focused backend: 29 tests, 0 failures, 0 errors, 0 skipped.
- Final Mega 5 desktop: 14 tests, 0 failures, 0 errors, 0 skipped.
- Desktop typecheck: passed (`tsc --noEmit`).

## Safety and boundaries

- V59 remains the latest Flyway migration; Mega 5 adds no migration and changes no applied migration.
- Historical repair was neither required nor executed.
- External database calls: none.
- External provider calls: none.
- No blocked items remain within B40–B47.
