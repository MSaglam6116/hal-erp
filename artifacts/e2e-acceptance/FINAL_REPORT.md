# HAL ERP Manual Electron E2E Acceptance Report

## 1. Environment

- Application: HAL ERP current local application state
- Execution date: 10 September 2026 (Europe/Istanbul)
- Client: real Electron desktop renderer, controlled through the Electron Chromium debugging interface and native Windows input for the close guard
- Backend: local Spring Boot application connected to the existing acceptance database
- Organization code: `TESTHAL01`
- Organization: Anadolu Hal Test
- Branch: `MRK / Merkez Şube`
- Screenshot directory: `artifacts/e2e-acceptance/screenshots/`

## 2. Branch / commit tested

- Git branch: `develop`
- Commit: `b08ffbe079f2d0404d1fdd659b04255e743753a2`
- No branch was created, and no reset, commit, or push was performed.

## 3. Test user

- Username: `admin`
- Observed role: `ORG_ADMIN`
- Credentials were used only in the login UI and are not reproduced in this report.

## 4. Test run ID

`E2E-20260910-1715`

## 5–9. Test totals

The detailed source of these counts is [TEST_MATRIX.md](TEST_MATRIX.md).

| Result | Count |
|---|---:|
| Total test cases | **262** |
| PASS | **230** |
| FAIL | **7** |
| BLOCKED | **6** |
| NOT RUN | **19** |

`BLOCKED` and `NOT RUN` cases are not counted as passes.

## 10. Defect summary by severity

| Severity | Count |
|---|---:|
| BLOCKER | 0 |
| HIGH | 3 |
| MEDIUM | 3 |
| LOW | 1 |
| Total | **7** |

### HAL-E2E-001 — MEDIUM — Customer dirty new form is discarded without guard

- Module: Customers
- Page: New Customer
- Preconditions: Open a new customer form and enter data.
- Reproduction:
  1. Open Customers and choose new customer.
  2. Enter customer data without saving.
  3. Choose `Listeye Dön`.
- Expected: The standardized `Kaydedilmemiş değişiklikler` dialog appears and offers `Sayfada Kal` and `Kaydetmeden Çık`.
- Actual: Navigation continued and the entered data was discarded without a dialog.
- Evidence: `012-customer-dirty-form-discarded-without-dialog.png`
- Suspected area: New-customer route/navigation dirty-state registration.
- Blocks further testing: No.

### HAL-E2E-002 — HIGH — Rapid customer save creates duplicate records

- Module: Customers
- Page: New Customer / customer selectors
- Preconditions: Valid new customer form with run data.
- Reproduction:
  1. Enter the valid `E2E-20260910-1715 Müşteri` data.
  2. Rapidly double-click save.
  3. Open a customer selector/list.
- Expected: One request is accepted and one customer is created.
- Actual: Two distinct records were created: `MUS-000001` and `MUS-000002`, with the same run customer data.
- Evidence: `047-sales-list-duplicate-customer-visible.png` (also created-customer evidence in `014-created-customer-detail.png`).
- Suspected area: Save-button pending state and/or server-side idempotency/duplicate protection.
- Blocks further testing: No, but it is a material data-integrity risk.

### HAL-E2E-003 — MEDIUM — Insufficient-stock error exposes internal details in English

- Module: Sales
- Page: Sale completion
- Preconditions: A sale line requests more stock than available.
- Reproduction:
  1. Create a sale using the run customer and product.
  2. Enter a quantity greater than available inventory.
  3. Attempt completion.
- Expected: A localized, user-oriented Turkish message identifies the product and available quantity without internal identifiers.
- Actual: Completion is correctly blocked, but the visible message is untranslated English and includes an internal UUID.
- Evidence: `050-sale-with-product-line-insufficient-quantity.png`, `052-sale-completion-confirmation-insufficient-stock.png`, `053-sale-insufficient-stock-error.png`
- Suspected area: Backend exception-to-UI error mapping/localization.
- Blocks further testing: No.

### HAL-E2E-004 — HIGH — Customer creation is absent from audit history

- Module: Audit / Customers
- Page: Denetim Kaydı
- Preconditions: `MUS-000001` and `MUS-000002` were created in this run.
- Reproduction:
  1. Open Denetim Kaydı.
  2. Set Varlık to `Müşteri`.
  3. Set Eylem to `Oluşturma`.
- Expected: Customer creation events show actor, organization, timestamp, entity and summary.
- Actual: The filtered result says `Kayıt bulunamadı`; later customer update activity exists, so the audit view itself is operational.
- Evidence: `145-audit-customer-create-filter.png`
- Suspected area: Customer creation audit publication/persistence.
- Blocks further testing: No, but it violates the required audit trail.

### HAL-E2E-005 — HIGH — Producer creation is absent from audit history

- Module: Audit / Producers
- Page: Denetim Kaydı
- Preconditions: `URE-000001` was created in this run.
- Reproduction:
  1. Open Denetim Kaydı.
  2. Set Varlık to `Müstahsil`.
  3. Set Eylem to `Oluşturma`.
- Expected: The producer creation event is present with actor, organization, timestamp, entity and summary.
- Actual: The filtered result says `Kayıt bulunamadı`; later producer updates are present.
- Evidence: `146-audit-producer-create-filter.png`
- Suspected area: Producer creation audit publication/persistence.
- Blocks further testing: No, but it violates the required audit trail.

### HAL-E2E-006 — MEDIUM — Dashboard daily totals include cancelled collection/payment amounts

- Module: Dashboard / Finance
- Page: Dashboard
- Preconditions: `THS-000001` 400 TL and `ODM-000001` 1000 TL completed; `THS-000002` 10 TL and `ODM-000002` 10 TL created and cancelled.
- Reproduction:
  1. Cancel THS-000002 and ODM-000002.
  2. Verify collection/payment reports and treasury ledger.
  3. Return to Dashboard.
- Expected: Daily collection/payment cards show net effective totals of 400 TL and 1000 TL, consistent with reports and cash.
- Actual: Dashboard shows 410 TL and 1010 TL, while reports correctly net to 400 TL and 1000 TL and cash remains 4400 TL.
- Evidence: `172-report-collections-after-cancellation.png`, `173-report-payments-after-cancellation.png`, `179-final-dashboard.png`
- Suspected area: Dashboard aggregation does not exclude `CANCELLED` transactions.
- Blocks further testing: No, but it presents misleading operational totals.

### HAL-E2E-007 — LOW — Note/reminder audit rows have blank entity labels

- Module: Audit / Notes / Reminders
- Page: Denetim Kaydı
- Preconditions: Run note and reminder were created, edited and archived/cancelled.
- Reproduction:
  1. Open the unfiltered audit page.
  2. Locate the note/reminder UUID rows.
- Expected: The entity type and a meaningful entity label/title are displayed.
- Actual: The entity label is blank and a raw UUID is the main identifier; technical-detail expansion is offered.
- Evidence: `143-audit-page.png`, `182-final-audit-reversals.png`
- Suspected area: Audit entity-type mapping and summary formatter for note/reminder events.
- Blocks further testing: No.

## 11. Business references created

| Type | References / identifiers | Final state |
|---|---|---|
| Customers | `MUS-000001`, `MUS-000002` | Active; second is unintended duplicate |
| Producer | `URE-000001` | Active |
| Goods receipts | `MKB-000001`, `MKB-000002` | Completed; reversed |
| Lots | `LOT-000001`, `LOT-000002`, `LOT-000003`, `LOT-000004` | First two operational; adjustment and reversal-test lots netted by ledger |
| Sales | `STS-000001`, `STS-000002` | Completed; cancelled |
| Collections | `THS-000001`, `THS-000002` | Completed; cancelled |
| Producer payments | `ODM-000001`, `ODM-000002` | Completed; cancelled |
| Stock adjustment | `SDZ-000001` | Reversed |
| Treasury transfer | `KTR-000001` | Reversed |
| Subscription orders | `HAL-SIP-000058`, `HAL-SIP-000059` | Previously approved; cancelled and never approved |
| Treasury accounts | `E2E-1715-KASA`, `E2E-1715-BANKA` | 4400 TL; 0 TL |

## 12. Customer created

The intended customer `E2E-20260910-1715 Müşteri` was created as `MUS-000001`. Rapid double-click created the unintended duplicate `MUS-000002`. Detail, edit, validation, current-account and note flows were exercised. The intended customer's final receivable is **350 TL**.

## 13. Producer created

`E2E-20260910-1715 Üretici` was created as `URE-000001`. Detail, edit, dirty form, deactivate/reactivate, payable and payment flows were exercised. Final payable is **1262.50 TL**.

## 14. Goods Receipt created

`MKB-000001` completed with two lines:

- 100 KG DOMATES · CHERRY at 12.50 TL = 1250 TL
- 50 KG ADAÇAYI at 20.25 TL = 1012.50 TL
- Total: **2262.50 TL**

Draft/reload, optional details, validation, completion and navigation passed. `MKB-000002` (1 KG adaçayı at 20 TL) was created only to test reversal; it completed and then reversed successfully.

## 15. Lots created

- `LOT-000001`: 100 KG domates source lot for MKB-000001; 30 KG consumed by STS-000001; final 70 KG.
- `LOT-000002`: 50 KG adaçayı source lot for MKB-000001; final 50 KG.
- `LOT-000003`: +10 KG stock-adjustment lot; its reversal contributes -10 KG, net zero.
- `LOT-000004`: +1 KG MKB-000002 lot; receipt reversal contributes -1 KG, net zero.

Lot/product/producer provenance and FIFO use were visible in the GUI.

## 16. Sale created

`STS-000001` completed for 30 KG DOMATES · CHERRY at 25 TL, total **750 TL**. Inventory decreased from 100 to 70 KG and FIFO consumed `LOT-000001`. `STS-000002` (1 KG) was completed and cancelled to verify restoration; its -1/+1 ledger entries net to zero.

## 17. Collection created

`THS-000001` collected **400 TL** into `E2E-1715-KASA`. The customer receivable changed from 750 to **350 TL**, and cash changed from 5000 to 5400 TL before the producer payment. `THS-000002` 10 TL was created and cancelled; customer and cash effects were restored.

## 18. Producer payment created

`ODM-000001` paid **1000 TL** from `E2E-1715-KASA`. Producer payable changed from 2262.50 to **1262.50 TL**, and cash changed from 5400 to **4400 TL**. `ODM-000002` 10 TL was created and cancelled; payable and cash effects were restored.

## 19. Stock adjustment created

`SDZ-000001` increased DOMATES · CHERRY by 10 KG with a run-specific reason/note and generated `LOT-000003`. It was reversed through the UI. The stock movement report shows equal +10/-10 movements, and final domates inventory is 70 KG.

## 20. Stock transfer result

Only `MRK / Merkez Şube` exists. The list and form loaded, and same-source/destination validation correctly rejected MRK-to-MRK. A real branch-to-branch transfer, its inventory effects, reversal, audit event and `STR` number are **BLOCKED** because no second branch is available. No fake branch was created.

## 21. Treasury result

- `E2E-1715-KASA`: opening 5000 TL; +400 collection; -1000 producer payment; final **4400 TL**.
- `E2E-1715-BANKA`: opening/final **0 TL**.
- `KTR-000001`: 250 TL cash-to-bank transfer completed, then reversed; both account balances returned to their pre-transfer values.
- Zero and insufficient-balance transfer validations passed.

## 22. Subscription result

The current `HALERP-1M` subscription is active, with UI dates 9 September–9 November 2026 and 60 days remaining. Snapshot price is 2500 TL net, 20% VAT, 3000 TL total. The package section showed the active visible 1M, 6M and 1Y offers. Existing approved order `HAL-SIP-000058` remained intact. Opening the bank-transfer purchase flow created `HAL-SIP-000059`; it was cancelled through the UI and was never approved.

## 23. Data consistency reconciliation

| Chain | Expected | GUI-observed result | Status |
|---|---|---|---|
| MKB-000001 → inventory | +100 KG domates, +50 KG adaçayı | LOT-000001/2 and inventory match | PASS |
| MKB-000001 → producer payable | +2262.50 TL | Initial payable 2262.50 TL | PASS |
| STS-000001 → inventory | -30 KG domates FIFO | LOT-000001 consumed; final baseline 70 KG | PASS |
| STS-000001 → customer receivable | +750 TL | Account showed 750 TL | PASS |
| THS-000001 → receivable/cash | -400 receivable, +400 cash | Receivable 350 TL; cash reached 5400 TL | PASS |
| ODM-000001 → payable/cash | -1000 payable, -1000 cash | Payable 1262.50 TL; cash 4400 TL | PASS |
| SDZ-000001 + reversal | +10 then -10 KG | Net zero, visible in movements/report | PASS |
| MKB/STS/THS/ODM 000002 cancellation tests | Net zero | Stock and balances restored | PASS |
| KTR-000001 + reversal | Net zero between accounts | Cash 4400 TL, bank 0 TL | PASS |
| Final inventory | Adaçayı 50 KG, domates 70 KG | GUI list and nine-movement ledger match | PASS |
| Dashboard daily financial cards | Net collection 400, payment 1000 | Shows gross 410/1010 including cancelled items | **FAIL** |

## 24. Reports result

Every available report link on the report center was opened. Sales, profitability, product/customer sales, goods receipt, producer purchase, inventory, stock movement/summary/transfer, receivable, payable, collection, payment, risk, treasury balance/ledger/transfer pages all loaded without fatal error. Current-run totals reconcile with operational data and ledgers. The exception is the dashboard aggregation defect described in HAL-E2E-006; the dedicated collection/payment reports themselves show cancelled rows and correct net totals.

## 25. Audit result

Audit history contains actor, branch/organization scope, timestamp and event type for goods receipts, sales, collections, producer payments, stock adjustment, treasury transfer, subscription orders and their tested completion/cancellation/reversal actions. `MKB-000002`, `STS-000002`, `THS-000002`, `ODM-000002`, `SDZ-000001`, `KTR-000001` and `HAL-SIP-000059` final actions are visible in screenshot 182. Customer and producer creation events are missing when filtered, and note/reminder entity labels are blank.

## 26. Tenant isolation result

**NOT RUN.** No safe, authorized second-tenant credentials were available. Cross-tenant customer, producer, product/configuration and subscription visibility were not manually executed and are not marked pass. No security bypass or fake tenant was created.

## 27. Screenshot count

**182 PNG files**, consecutively numbered 001–182 with no missing number. Files 176 and 177 are retained diagnostic capture attempts; file 178 is the valid native Electron close-guard evidence. See [SCREENSHOT_INDEX.md](SCREENSHOT_INDEX.md).

## 28. Manual limitations

- Real stock transfer and its reversal were blocked by the one-branch tenant.
- Tenant isolation was not run without a safe second tenant.
- Receipt/sale/collection/payment duplicate-click protection was not conclusively repeated; the customer double-click failure already demonstrated a data-integrity problem.
- Negative values were not separately captured on every form where zero validation was already exercised.
- Collection/payment amounts greater than open balances were not posted to avoid unintended overpayment state.
- Invalid subscription proof file and invalid date cases were not executed.
- Default/current-run data was checked on every report, but interactive filter changes were not performed on every individual report.
- The Electron close guard's stay path was verified; its discard-and-exit action was not selected because that would terminate the running desktop test session. The equivalent standardized discard/navigation path was verified on multiple forms.

## 29. Production-readiness concerns

The main business lifecycle works and reconciles, including receipt, FIFO sale, current accounts, cash, reversal and reporting. Production readiness is held back by the repeatable duplicate-customer creation risk and missing create audit events for customers/producers. The dashboard's inclusion of cancelled amounts can mislead daily operations. The untranslated stock error and inconsistent dirty-create guard also need correction before treating this build as accepted.

No production source files were changed. No Flyway migration was added. No architecture decision or application behavior change was made during this test. Test-only screenshot/automation artifacts remain untracked under `artifacts/e2e-acceptance/`.

Commands used for the acceptance environment and evidence included the existing Maven Spring Boot launch, Electron/Vite launch with the remote-debugging port, GUI-driver interactions, native Windows close-guard helpers, screenshot directory verification, and final `git status` / `git diff --check`. No commit or push command was run.

## 30. Final recommendation

# FAIL

Critical lifecycle transactions completed and the final ledger balances reconcile, but the run has **3 HIGH-severity findings**, including duplicate record creation and missing required audit events. In addition, six stock-transfer cases are blocked and nineteen cases remain not run under the stated safe-environment constraints. This application state should not be accepted as a complete pre-HKS release candidate until the HIGH findings are fixed and rerun.
