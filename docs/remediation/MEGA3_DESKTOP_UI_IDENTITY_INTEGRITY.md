# Mega 3 — Desktop Session and UI Identity Integrity

Scope: B04 and B21–B29 only. Historical Stage 0–13 review artifacts were not changed.

| Finding | Status | Affected UI | Final invariant / fix | Focused coverage |
|---|---|---|---|---|
| Stage1 C1 | DONE | Auth context and JSON/blob API client | Every request captures a monotonic session/token generation; stale success, error, finalization, and unauthorized responses cannot mutate a later session. | Session generation plus JSON/blob unauthorized tests |
| Stage2 C1 | DONE | Commercial rule detail | Loaded rule ID must equal the current route before display or mutation; stale generations are ignored. | Commercial identity contract |
| S3-C2 | DONE | Consignment receipt edit | Route change clears the loaded receipt; only a response and save target matching the route are accepted. | Receiving identity contract |
| S3-C4 | DONE | Consignment receipt item unit | Unit is derived from the selected product's authoritative default physical unit and is not an arbitrary enum selector. | Unit contract test |
| S3-C5 | DONE | Consignment receipt save | Editable controls are disabled while saving and mutation completion remains bound to the loaded receipt generation. | Busy/save contract test |
| S4-C3 | DONE | Stock transfer edit | Form state and update target are owned by the current transfer route generation. | Inventory identity contract |
| S4-C4 | DONE | Transfer and adjustment detail | Route change clears actionable detail and dialogs; reverse actions use the verified displayed record. | Inventory detail identity contract |
| S4-C5 | DONE | Stock transfer save | Editable transfer fields are frozen while a save is pending; the loaded transfer ID is the update target. | Busy/save contract test |
| S5-C1 | DONE | Sale detail | Complete/cancel actions and child sections are available only for the verified current Sale. | Sale identity contract |
| S5-C2 | DONE | Sale edit | Route change invalidates the old draft; PUT uses the verified loaded Sale ID and ignores stale completion. | Sale edit identity contract |
| S5-C5 | DONE | Embedded Sale e-document panel | Panel is keyed and guarded by Sale ID, checks returned submission ownership, exposes lookup errors/retry, and does not call admin-only operations for non-admin users. | Embedded e-document UI contract |
| S6-C3 | DONE | Customer/producer current account | Party type, party ID, branch, statement, dialogs, export, and mutations share one verified context key. | Current-account context contract |
| S6-C4 | DONE | Treasury account/transfer detail | Detail state, dialogs, opening/status/reversal targets, and stale completions are account/transfer-route bound. | Treasury identity contract |
| S6-C5 | DONE | Treasury opening balance | Successful opening/status mutation increments the detail revision, remounting the statement so statement, summary, and export reload together. | Sibling refresh contract |
| S7-C2 | DONE | Settlement list/preview/detail | Preview is bound to producer + branch + cutoff; create requires that exact preview, and detail actions require the routed settlement/producer. | Settlement context contract |
| S8-C6 | DONE | Incoming HKS draft UI | Organization, branch, account, and selected draft own observations, producer override, verification, dialogs, and mutations; switching context resets prior actionability. | HKS incoming context contract |
| S10-C5 | DONE | Reminder form/detail and NotesSection | Create/edit routes, reminder dialogs, and note parent/dialog/archive state carry explicit verified identities and reset on route/parent change. | Reminder/note context contract |

## Shared identity model

`RouteIdentityGuard` now exposes a current-generation check for composite contexts built with `identityKey`. A stale async success, failure, or `finally` block cannot update a later route/context. Identity-owned state is cleared when the context changes, and current-load failure does not restore the previous entity.

Desktop authentication uses a separate monotonic `SessionGeneration`. Logout and successful login advance it. Auth refresh, subscription refresh, JSON requests, and blob requests retain the generation/token that initiated them. An unauthorized response affects the session only when that captured generation and token are still current.

Dialogs capture a record/context target and are reset when its generation changes. Mutations require the loaded identity to equal the active route/context and submit the captured verified target. Settlement preview additionally binds producer, branch, and cutoff. Treasury opening/status changes invalidate the sibling statement with a scoped revision.

## Verification

- Checkpoint A: `npm run test:mega3-session` — 3 tests, 0 failures, 0 errors, 0 skipped.
- Checkpoint B: `node --experimental-specifier-resolution=node --test --experimental-test-isolation=none tests/mega3CommercialIntegrity.test.ts` — 5 tests, 0 failures, 0 errors, 0 skipped.
- Checkpoint C: `node --experimental-specifier-resolution=node --test --experimental-test-isolation=none tests/mega3OperationalIntegrity.test.ts` — 6 tests, 0 failures, 0 errors, 0 skipped.
- Combined: `npm run test:mega3-ui-integrity` — 14 tests, 0 failures, 0 errors, 0 skipped.
- Typecheck: `npm run typecheck` — passed.

## Scope and infrastructure

- Migration: none. V58 remains the latest Flyway migration.
- Backend production changes: none.
- External database calls: none.
- External provider calls: none.
- Historical data reconciliation: not applicable and not executed.
- Findings outside B04/B21–B29, including B02, B30+, S8-C7, and S8-C8, remain untouched.
