# HAL ERP E2E Acceptance Screenshot Index

Run ID: `E2E-20260910-1715`  
Directory: `artifacts/e2e-acceptance/screenshots/`

| Filename | Module / page | Test case | Context | Description |
|---|---|---|---|---|
| 001-login.png | Login | Initial render | PASS | Tenant login screen. |
| 002-login-missing-organization.png | Login | Missing organization | PASS | Required organization validation. |
| 003-login-invalid-organization.png | Login | Invalid organization | PASS | Invalid tenant rejected. |
| 004-login-wrong-password.png | Login | Wrong password | PASS | Incorrect credential error. |
| 005-dashboard-initial.png | Dashboard | Successful login | PASS | Initial cards and tenant context. |
| 006-company-visibility.png | Organization | Company visibility | PASS | Test company context. |
| 007-branch-visibility.png | Organization | Branch visibility | PASS | MRK / Merkez Şube. |
| 008-customer-list.png | Customers | List | PASS | Customer list before creation. |
| 009-customer-create-form.png | Customers | Create form | PASS | Empty new customer form. |
| 010-customer-required-validation.png | Customers | Required validation | PASS | Required errors. |
| 011-customer-invalid-values.png | Customers | Invalid values | PASS | Invalid input errors. |
| 012-customer-dirty-form-discarded-without-dialog.png | Customers | Dirty create navigation | FAIL | Listeye Dön discarded data without dialog. |
| 013-customer-filled-form.png | Customers | Valid create | PASS | Run customer data entered. |
| 014-created-customer-detail.png | Customers | Saved detail | PASS | MUS-000001 detail. |
| 015-unsaved-changes-customer.png | Customers | Dirty edit guard | PASS | Standard unsaved dialog. |
| 016-unsaved-changes-stay-preserves-data.png | Customers | Stay action | PASS | Edited field preserved. |
| 017-producer-list.png | Producers | List | PASS | Producer list. |
| 018-producer-create-form.png | Producers | Create form | PASS | Empty form. |
| 019-producer-required-validation.png | Producers | Validation | PASS | Required errors. |
| 020-created-producer-detail.png | Producers | Saved detail | PASS | URE-000001 detail. |
| 021-producer-passive-confirmation.png | Producers | Deactivate confirmation | PASS | Confirmation dialog. |
| 022-producer-passive-state.png | Producers | Deactivate result | PASS | Passive state in detail. |
| 023-producer-passive-state-confirmed.png | Producers | Passive list/state | PASS | Passive status confirmed. |
| 024-producer-reactivated.png | Producers | Reactivate | PASS | Active state restored. |
| 025-producer-edit-form.png | Producers | Edit form | PASS | Existing producer edit. |
| 026-producer-edit-filled.png | Producers | Edit values | PASS | Changed producer values. |
| 027-official-catalog-page.png | Products | Catalog | PASS | Official catalog and distinction. |
| 028-official-catalog-domates-search.png | Products | Search domates | PASS | Domates results. |
| 029-official-catalog-adacayi-search.png | Products | Search adaçayı | PASS | Adaçayı result. |
| 030-official-product-passive.png | Products | Deactivate | PASS | Official product passive. |
| 031-official-product-reactivated.png | Products | Reactivate | PASS | Same product active again. |
| 032-goods-receipt-list.png | Goods Receipt | List | PASS | Receipt list. |
| 033-new-goods-receipt-form.png | Goods Receipt | New form | PASS | Empty receipt form. |
| 034-goods-receipt-required-validation.png | Goods Receipt | Required fields | PASS | Producer/product/quantity errors. |
| 035-goods-receipt-zero-negative-validation.png | Goods Receipt | Numeric validation | PASS | Invalid zero/negative state. |
| 036-goods-receipt-optional-details-collapsed.png | Goods Receipt | Optional details default | PASS | Ek detaylar collapsed. |
| 037-goods-receipt-optional-details-expanded.png | Goods Receipt | Optional details | PASS | Expanded note/weight fields. |
| 038-goods-receipt-multiple-lines.png | Goods Receipt | Two lines | PASS | Domates and adaçayı totals. |
| 039-goods-receipt-unsaved-changes.png | Goods Receipt | Dirty guard | PASS | Unsaved changes dialog. |
| 040-saved-goods-receipt-draft-detail.png | Goods Receipt | Save draft | PASS | MKB-000001 draft. |
| 041-goods-receipt-reloaded-edit-draft.png | Goods Receipt | Reload draft | PASS | Draft reopened for edit. |
| 042-goods-receipt-completion-confirmation.png | Goods Receipt | Complete confirmation | PASS | Completion dialog. |
| 043-completed-goods-receipt-detail.png | Goods Receipt | Completed detail | PASS | MKB-000001, 2262.50 TL. |
| 044-inventory-after-receipt.png | Inventory | Receipt result | PASS | 100 KG domates, 50 KG adaçayı. |
| 045-inventory-product-detail.png | Inventory | Product detail | PASS | Inventory detail view. |
| 046-lot-detail-after-receipt.png | Lots | Lot detail | PASS | LOT provenance/FIFO details. |
| 047-sales-list-duplicate-customer-visible.png | Sales / Customers | Duplicate customer evidence | FAIL | MUS-000001 and MUS-000002 both selectable. |
| 048-new-sale-form.png | Sales | New form | PASS | Empty sale form. |
| 049-sale-required-validation.png | Sales | Required fields | PASS | Required errors. |
| 050-sale-with-product-line-insufficient-quantity.png | Sales | Insufficient stock setup | PASS | Excess quantity entered. |
| 051-saved-sale-draft.png | Sales | Draft | PASS | Sale draft saved. |
| 052-sale-completion-confirmation-insufficient-stock.png | Sales | Complete excess sale | PASS | Confirmation before backend check. |
| 053-sale-insufficient-stock-error.png | Sales | Insufficient stock response | FAIL | English error exposes internal UUID. |
| 054-sale-valid-product-line.png | Sales | Valid line | PASS | 30 KG at 25 TL. |
| 055-completed-sale-detail.png | Sales | Completed detail | PASS | STS-000001, total 750 TL. |
| 056-inventory-after-sale.png | Inventory | Sale result | PASS | Domates reduced to 70 KG. |
| 057-customer-current-account-list.png | Current Account | Customer list | PASS | Current accounts. |
| 058-customer-current-account-detail.png | Current Account | Receivable | PASS | 750 TL after sale. |
| 059-collection-form-no-treasury-account.png | Collection | Account prerequisite | PASS | No account available before creation. |
| 060-treasury-account-create-form.png | Treasury | New account | PASS | Cash account form. |
| 061-treasury-account-required-validation.png | Treasury | Required validation | PASS | Account required errors. |
| 062-treasury-cash-account-detail.png | Treasury | Created account | PASS | E2E-1715-KASA detail. |
| 063-treasury-opening-zero-validation.png | Treasury | Opening zero | PASS | Zero opening blocked. |
| 064-treasury-opening-balance-result.png | Treasury | Opening 5000 | PASS | Cash balance created. |
| 065-collection-zero-validation.png | Collection | Zero amount | PASS | Zero collection blocked. |
| 066-session-expired-login.png | Session | Expiry recovery | PASS | Session returned to login. |
| 067-collection-form-valid-400.png | Collection | Valid form | PASS | 400 TL and cash selected. |
| 068-collection-result-ths-000001.png | Collection | Saved result | PASS | THS-000001 and balance 350 TL. |
| 069-producer-current-account.png | Producer Account | Payable | PASS | 2262.50 TL before payment. |
| 070-producer-payment-zero-validation.png | Producer Payment | Zero amount | PASS | Zero blocked. |
| 071-producer-payment-form-1000.png | Producer Payment | Valid form | PASS | 1000 TL payment. |
| 072-producer-payment-result.png | Producer Payment | Saved result | PASS | ODM-000001; payable 1262.50 TL. |
| 073-inventory-after-sale-before-adjustment.png | Inventory | Adjustment baseline | PASS | Domates 70 KG. |
| 074-stock-adjustment-form.png | Stock Adjustment | New form | PASS | Adjustment form. |
| 075-stock-adjustment-required-validation.png | Stock Adjustment | Required fields | PASS | Required errors. |
| 076-stock-adjustment-zero-validation.png | Stock Adjustment | Zero quantity | PASS | Zero blocked. |
| 077-stock-adjustment-valid.png | Stock Adjustment | Valid increase | PASS | +10 KG with reason/note. |
| 078-stock-adjustment-result.png | Stock Adjustment | Save confirmation | PASS | Adjustment confirmation state. |
| 079-stock-adjustment-saved-sdz.png | Stock Adjustment | Saved result | PASS | SDZ-000001 active. |
| 080-stock-adjustment-reversal-confirmation.png | Stock Adjustment | Reverse confirmation | PASS | Reversal dialog. |
| 081-stock-adjustment-reversed.png | Stock Adjustment | Reverse result | PASS | SDZ-000001 reversed. |
| 082-inventory-after-adjustment-reversal.png | Inventory | Restored stock | PASS | Domates back to 70 KG. |
| 083-stock-transfer-list.png | Stock Transfer | List | PASS | Empty list, one-branch tenant. |
| 084-stock-transfer-form-one-branch.png | Stock Transfer | Form | PASS | Only MRK available. |
| 085-stock-transfer-same-branch-validation.png | Stock Transfer | Invalid relationship | PASS | Same source/destination rejected. |
| 086-treasury-after-collection-and-payment.png | Stock Transfer | Dirty guard dialog | PASS | Standard unsaved confirmation (legacy filename). |
| 087-unsaved-transfer-stay-preserves-data.png | Stock Transfer | Stay | PASS | Dirty data preserved. |
| 088-unsaved-transfer-leave-confirmation.png | Stock Transfer | Leave | PASS | Discard and navigation. |
| 089-treasury-after-collection-and-payment.png | Treasury | Cash reconciliation | PASS | Cash 4400 after collection/payment. |
| 090-treasury-account-create-form.png | Treasury | Bank create form | PASS | Second treasury account form. |
| 091-treasury-bank-account-valid.png | Treasury | Valid bank data | PASS | E2E-1715-BANKA entered. |
| 092-treasury-bank-account-created.png | Treasury | Bank result | PASS | Bank account created at zero. |
| 093-treasury-transfer-list.png | Treasury Transfer | List | PASS | Transfer list. |
| 094-treasury-transfer-form.png | Treasury Transfer | New form | PASS | Cash-to-bank transfer form. |
| 095-treasury-transfer-zero-validation.png | Treasury Transfer | Zero amount | PASS | Zero blocked. |
| 096-treasury-transfer-insufficient-balance.png | Treasury Transfer | Insufficient setup | PASS | 9999 TL preview. |
| 097-treasury-transfer-insufficient-blocked.png | Treasury Transfer | Insufficient result | PASS | Backend blocked transaction. |
| 098-treasury-transfer-confirmation-250.png | Treasury Transfer | Valid confirmation | PASS | 250 TL confirmation. |
| 099-treasury-transfer-saved-ktr.png | Treasury Transfer | Saved result | PASS | KTR-000001 completed. |
| 100-treasury-transfer-reversal-confirmation.png | Treasury Transfer | Reverse confirmation | PASS | Reversal dialog. |
| 101-treasury-transfer-reversed.png | Treasury Transfer | Reverse result | PASS | KTR-000001 reversed. |
| 102-treasury-balances-after-transfer-reversal.png | Treasury | Restored balances | PASS | Cash 4400, bank 0. |
| 103-reminders-list.png | Reminders | List | PASS | Reminder list. |
| 104-reminder-create-form.png | Reminders | Create form | PASS | Empty form. |
| 105-reminder-required-validation.png | Reminders | Required fields | PASS | Validation shown. |
| 106-reminder-unsaved-confirmation.png | Reminders | Dirty guard | PASS | Standard dialog. |
| 107-reminder-unsaved-stay-preserves.png | Reminders | Stay | PASS | Values preserved. |
| 108-notifications-page-after-unsaved-leave.png | Notifications | Leave/empty state | PASS | Navigation continued; page loaded. |
| 109-reminder-valid-form.png | Reminders | Valid data | PASS | Run title/date/priority. |
| 110-reminder-saved-detail.png | Reminders | Save result | PASS | Open high-priority reminder. |
| 111-reminder-edit-form.png | Reminders | Edit form | PASS | Existing reminder edit. |
| 112-reminder-edit-saved.png | Reminders | Edit result | PASS | Changes persisted. |
| 113-reminder-cancel-confirmation.png | Reminders | Cancel confirmation | PASS | Confirmation dialog. |
| 114-reminder-cancelled.png | Reminders | Cancel result | PASS | Cancelled status. |
| 115-customer-note-form.png | Customer Notes | Form | PASS | New note form. |
| 116-customer-note-required-validation.png | Customer Notes | Required fields | PASS | Validation shown. |
| 117-customer-note-saved.png | Customer Notes | Save result | PASS | Run note created. |
| 118-customer-note-edit-form.png | Customer Notes | Edit form | PASS | Existing note edit. |
| 119-customer-note-edit-saved.png | Customer Notes | Edit result | PASS | Change persisted. |
| 120-customer-note-archive-confirmation.png | Customer Notes | Archive confirmation | PASS | Native confirmation. |
| 121-customer-note-archived.png | Customer Notes | Archive result | PASS | Archived state. |
| 122-reports-home.png | Reports | Report center | PASS | All report links. |
| 123-report-sales-profitability.png | Reports | Sales profitability | PASS | 750 revenue / 375 gross. |
| 124-report-product-profitability.png | Reports | Product profitability | PASS | Domates profitability. |
| 125-report-customer-profitability.png | Reports | Customer profitability | PASS | Run customer profitability. |
| 126-report-sales.png | Reports | Sales report | PASS | Sale rows/totals. |
| 127-report-product-sales.png | Reports | Product sales | PASS | 30 KG / 750 TL. |
| 128-report-customer-sales.png | Reports | Customer sales | PASS | Run customer sales. |
| 129-report-goods-receipts.png | Reports | Goods receipts | PASS | Receipt totals. |
| 130-report-producer-purchases.png | Reports | Producer purchases | PASS | 2262.50 TL. |
| 131-report-current-inventory.png | Reports | Current inventory | PASS | 50/70 KG. |
| 132-report-stock-movements.png | Reports | Stock movements | PASS | Ledger report. |
| 133-report-stock-summary-adjustments.png | Reports | Stock summary | PASS | Adjustment/reversal net zero. |
| 134-report-stock-transfers.png | Reports | Stock transfers | PASS | Correct empty state. |
| 135-report-customer-receivables.png | Reports | Receivables | PASS | 350 TL. |
| 136-report-producer-payables.png | Reports | Payables | PASS | 1262.50 TL. |
| 137-report-customer-collections.png | Reports | Collections | PASS | THS-000001 400 TL. |
| 138-report-producer-payments.png | Reports | Payments | PASS | ODM-000001 1000 TL. |
| 139-report-customer-risk.png | Reports | Customer risk | PASS | Duplicate customers exposed; total 350. |
| 140-report-treasury-balances.png | Reports | Treasury balances | PASS | Cash 4400, bank 0. |
| 141-report-treasury-ledger.png | Reports | Treasury ledger | PASS | Opening/THS/ODM/KTR reconcile. |
| 142-report-treasury-transfers.png | Reports | Treasury transfers | PASS | KTR-000001 reversed. |
| 143-audit-page.png | Audit | Recent events | PASS/FAIL | Business events shown; blank note/reminder labels observed. |
| 144-audit-page-2-customer-producer-create.png | Audit | Older/subscription events | PASS | HAL-SIP-000058 approval history. |
| 145-audit-customer-create-filter.png | Audit | Customer CREATE filter | FAIL | No record found for created customers. |
| 146-audit-producer-create-filter.png | Audit | Producer CREATE filter | FAIL | No record found for created producer. |
| 147-subscription-page.png | Subscription | Current state/history | PASS | Active HALERP-1M and HAL-SIP-000058. |
| 148-subscription-package-section.png | Subscription | Package visibility | PASS | Active visible 1M/6M/1Y offers. |
| 149-subscription-bank-transfer-purchase-ui.png | Subscription | Purchase UI | PASS | HAL-SIP-000059 bank-transfer instructions. |
| 150-subscription-order-cancelled.png | Subscription | Cancel order | PASS | HAL-SIP-000059 cancelled, not approved. |
| 151-goods-receipt-reversal-test-form.png | Goods Receipt | Reversal test setup | PASS | 1 KG adaçayı form. |
| 152-goods-receipt-mkb-000002-draft.png | Goods Receipt | Draft | PASS | MKB-000002. |
| 153-goods-receipt-completion-confirmation.png | Goods Receipt | Complete confirmation | PASS | Completion dialog. |
| 154-goods-receipt-mkb-000002-completed.png | Goods Receipt | Completed | PASS | MKB-000002 active. |
| 155-goods-receipt-reversal-confirmation.png | Goods Receipt | Reverse confirmation | PASS | Reversal dialog. |
| 156-goods-receipt-mkb-000002-reversed.png | Goods Receipt | Reverse result | PASS | MKB-000002 reversed. |
| 157-sale-cancellation-test-form.png | Sales | Cancellation setup | PASS | 1 KG domates form. |
| 158-sale-sts-000002-draft.png | Sales | Draft | PASS | STS-000002. |
| 159-sale-completion-confirmation.png | Sales | Complete confirmation | PASS | Completion dialog. |
| 160-sale-sts-000002-completed.png | Sales | Completed | PASS | STS-000002 active. |
| 161-sale-cancellation-confirmation.png | Sales | Cancel confirmation | PASS | Cancellation dialog. |
| 162-sale-sts-000002-cancelled.png | Sales | Cancel result | PASS | STS-000002 cancelled. |
| 163-collection-ths-000002-saved.png | Collection | Cancellation test create | PASS | THS-000002, 10 TL. |
| 164-collection-cancellation-confirmation.png | Collection | Cancel confirmation | PASS | Cancellation dialog. |
| 165-collection-ths-000002-cancelled.png | Collection | Cancel result | PASS | Balance restored to 350 TL. |
| 166-producer-payment-odm-000002-saved.png | Producer Payment | Cancellation test create | PASS | ODM-000002, 10 TL. |
| 167-producer-payment-cancellation-confirmation.png | Producer Payment | Cancel confirmation | PASS | Cancellation dialog. |
| 168-producer-payment-odm-000002-cancelled.png | Producer Payment | Cancel result | PASS | Payable restored to 1262.50 TL. |
| 169-final-inventory-reconciled.png | Inventory | Final reconciliation | PASS | Adaçayı 50 KG, domates 70 KG. |
| 170-final-treasury-reconciled.png | Treasury | Final reconciliation | PASS | Cash 4400 TL, bank 0 TL. |
| 171-dashboard-before-logout.png | Dashboard | Pre-logout state | PASS/FAIL | Renders; cancelled daily totals included. |
| 172-report-collections-after-cancellation.png | Reports | Collection net after cancel | PASS | Two rows, net 400 TL. |
| 173-report-payments-after-cancellation.png | Reports | Payment net after cancel | PASS | Two rows, net 1000 TL. |
| 174-logout-login-screen.png | Session | Logout | PASS | Login screen returned. |
| 175-relogin-dashboard-session-verified.png | Session | Re-login | PASS | Tenant/role/branch restored. |
| 176-electron-close-guard.png | Test tooling | Close-guard capture attempt | NOT RUN | Diagnostic desktop capture; app dialog not captured. |
| 177-electron-close-guard-dialog.png | Test tooling | Close-guard capture attempt | NOT RUN | Second diagnostic capture; superseded by 178. |
| 178-electron-close-guard-dialog.png | Electron | Native close guard | PASS | Correct title/body and stay/discard actions. |
| 179-final-dashboard.png | Dashboard | Final state | PASS/FAIL | Final cards; 410/1010 cancelled-total defect. |
| 180-final-stock-movements-reconciliation.png | Inventory | Movement page loading | PASS | Final navigation/loading state. |
| 181-final-stock-movements-loaded.png | Inventory | Final ledger | PASS | Nine movements reconcile stock. |
| 182-final-audit-reversals.png | Audit | Final lifecycle evidence | PASS/FAIL | Reversals/cancels present; blank note/reminder labels visible. |

Total files: **182**. Screenshots 176 and 177 are retained diagnostic attempts because existing captures were never overwritten; screenshot 178 is the valid Electron close-guard evidence.
