# Desktop unsaved-changes UX audit

Scope: existing HAL ERP desktop guards and existing dirty-state tracking. No backend, database, calculation, routing architecture, or unrelated form-tracking changes.

## Shared architecture and behavior

- `renderer/main.tsx` uses `MemoryRouter`, `UnsavedChangesProvider`, and `KeyboardShortcutsProvider`.
- `useUnsavedChanges(dirty)` publishes form state to the provider and to Electron through the existing `unsaved-changes:set` preload IPC bridge.
- The provider intercepts internal link clicks and offers `guardAction` for cancel buttons, keyboard navigation, branch selection, logout, and other existing guarded actions.
- `UnsavedChangesDialog` now supplies the standardized wording to the existing `ConfirmDialog`. Both it and the Electron native dialog import `src/shared/unsavedChanges.ts`.
- Staying only dismisses the pending confirmation. It preserves form state, dirty state, and native close protection.
- Leaving clears the guard and invokes the captured action once. It does not invoke a save, create, update, archive, cancellation, or reversal API on its own.
- Link navigation retains its original path, query, and fragment. Receipt/sale create cancellation returns to the appropriate list; edit cancellation returns to the document detail.
- Dirty clearing is synchronous for subsequent guarded actions. A completed save also clears a pending confirmation so it cannot linger over the saved destination. Failed saves retain protection.

## Standard wording

Title: **Kaydedilmemiş değişiklikler**

Body:

> Kaydedilmemiş değişiklikleriniz var.
> Kaydetmeden çıkarsanız bu değişiklikler kaybolacak.

Actions: **Sayfada Kal** / **Kaydetmeden Çık**.

Application close uses **Uygulamada Kal** / **Kaydetmeden Çık**. Reload uses **Sayfada Kal** / **Kaydetmeden Çık**.

## Forms and components audited

| Area | Existing protection / disposition |
| --- | --- |
| Goods Receipt create/edit (`GoodsReceiptForm`) | Shared dirty guard; actual renderer scenarios cover both modes, cancellation targets, preservation, successful/failed save, and an in-flight save. |
| Sale create/edit (`SaleForm`) | Shared dirty guard; actual renderer scenarios cover both modes, cancellation targets, preservation, and successful save. |
| Stock adjustment (`NewStockAdjustmentPage`) | Shared dirty guard; actual renderer stay/leave scenario. Operational save confirmation remains separate. |
| Stock transfer create/edit (`StockTransferFormPage`) | Existing local dirty flag feeds shared guard; cancel destination and clear-before-save-navigation were inspected. |
| Treasury account creation (`TreasuryPages`) | Shared dirty guard; cancel and successful-save paths inspected. |
| Treasury transfer (`TreasuryTransferPages`) | Shared dirty guard; separate transfer execution confirmation is unchanged. |
| Customer/producer edits (`PartyPages`) | Both share the edit component and shared dirty guard; create forms currently have no dirty guard and were not expanded. |
| Product create/edit (`ProductPages`) | Shared dirty guard includes form/image edits; save paths clear protection before navigation. |
| Company/branch creation (`OrganizationStructurePages`) | Shared dirty guard and explicit guarded cancel actions; save paths clear protection. |
| Commercial rule cloning (`CommercialRulePages`) | Shared dirty guard; new-rule creation currently has no dirty guard. Activation/expiry operations are separate. |
| User profile, access, password (`UserProfileEditPage`, `UserAccessEditPage`, `PasswordChangePage`) | Shared dirty guards; successful saves clear protection before navigation/logout. New-user creation has no existing dirty guard. |
| Reminder create/edit (`ReminderPages`) | Shared baseline comparison and clear-before-save-navigation inspected. Completion/cancellation confirmations are separate. |
| Platform organization wizard (`PlatformOrganizationCreatePage`) | Shared dirty guard; actual renderer stay/leave scenario. Successful provisioning clears dirty state and marks a result. |
| Operational notes (`NotesSection`) | Existing local close confirmation now uses the shared dialog. Tests cover title-only edits, content edits, unchanged notes, safe dismissal, discard, and successful save. Title/content are compared with the original note. |
| Collection / producer payment (`TransactionDialog`, `AccountDetailPage`) | No existing dirty guard or dirty-state tracking; entry-dialog close and persisted transaction cancellation were inspected and left unchanged. |
| Treasury opening balance / customer risk | Existing entry or operation dialogs have no dirty guard; unchanged. |
| Platform packages/prices/subscription administration (`PlatformProductsPanel`, `PlatformSubscriptionsPage`, `PlatformDialog`) | No existing dirty tracking or discard confirmation. Existing form close and operation confirmations remain unchanged. |
| Bank/payment settings (`PlatformPaymentSettingsPage`) | No existing dirty guard; unchanged. |
| Subscription purchase/payment notification and platform review (`SubscriptionPage`, `PlatformSubscriptionOrdersPage`) | No existing dirty guard; payment submission, order cancellation, approval/rejection remain explicit operations and are unchanged. |
| Onboarding/import (`OnboardingPage`) | Persisted import batch actions and an execution confirmation; no unsaved-form guard to standardize. |
| App shell and shortcuts | Shared guarded navigation, logout, branch selection, and keyboard actions inspected; actual sidebar and keyboard tests use these components. |

## Electron and accessibility

Native `showMessageBoxSync` remains in place. Close still calls `preventDefault` until explicit discard is selected; the existing re-entry flag prevents recursive confirmation. Reload protection, sender/type validation on IPC, and listener cleanup remain in place.

`defaultId` and `cancelId` remain zero, so Enter, Escape, and native dialog dismissal select the safe action. Renderer dialogs retain the destructive styling, safe initial focus, Escape/backdrop dismissal, and focus restoration. The shared renderer confirmation has no X button; none was introduced. Existing X controls in unguarded platform entry dialogs retain their original behavior.

The note editor and its discard confirmation are displayed alternately, avoiding two simultaneous Escape handlers while retaining controlled field values in the parent component.

## Verification

| Command | Result |
| --- | --- |
| `npm run test:unsaved-changes` | 18 passing scenarios: 14 real Electron renderer scenarios and 4 native handler scenarios using Electron API doubles. |
| `npm run test:document-summary` | 3 passed |
| `npm run test:p5` | 8 passed |
| `npm run test:business-numbering` | 5 passed |
| `npm run test:official-catalog` | 6 passed |
| `npm run test:tenant-subscription` | 11 passed |
| `npm run test:subscription-purchase` | 9 passed |
| `npm run test:receipt-weights` | 6 passed |
| `npm run typecheck` | Passed |
| `npm run build` | Passed, including its typecheck |
| `git diff --check` | Passed |

Total: 66 passing tests/scenarios, including 48 existing desktop regression tests. The backend-dependent `p51-ui-smoke.cjs` harness was not run; it requires `P51DesktopSmokeTests` and a disposable backend schema. No backend code was changed or backend tests run.

## Final wording inspection and existing limitations

- No previous confusing destructive wording remains in desktop source/tests or existing documentation at the final inspection.
- `Vazgeç` remains as the generic `ConfirmDialog` default for unrelated confirmations: execution, activation/deactivation, reversal/cancellation, import, password reset, and note editing. Dirty/discard confirmations explicitly override it with the safe label.
- Collection/payment and opening-balance entry dialogs retain their existing `Vazgeç` close actions. These are entry forms, not stay-versus-discard confirmation dialogs.
- The remaining native JavaScript `confirm` in `NotesSection` archives an existing note. It is unrelated to discarding unsaved input and was retained.
- No new tracking was added to the unguarded forms listed above. Notes retain local close protection; their unsaved text is not newly registered with the global/native guard.
- `MemoryRouter` has no OS/browser history blocker. History tests exercise `guardAction(() => navigate(-1))`; arbitrary unwrapped programmatic navigation remains outside the existing guard's contract. No existing `navigate(-1)` production call was found.
- The existing shared provider assumes a single active dirty form, and the existing generic renderer modal does not add a browser-native focus trap. This task retains those architectural limits.
- Native handler tests verify production close/reload wiring with controlled dialog responses; they do not automate visible operating-system dialog chrome.
- No migrations, new dependencies, commits, pushes, branches, or resets were introduced. Existing Phase 2 work was preserved.
