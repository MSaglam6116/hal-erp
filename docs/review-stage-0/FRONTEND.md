# Desktop inventory

All files, including shared components, hooks, API clients, styles, main and preload, appear below. Page files can export multiple pages. Routes are registration evidence, not proof of authorized runtime reachability.

| Group | Files |
| --- | --- |
| audit | 4 |
| calendar | 5 |
| currentAccounts | 14 |
| dashboard | 10 |
| definitions | 10 |
| einvoice | 4 |
| hks | 5 |
| inventory | 17 |
| main | 1 |
| onboarding | 3 |
| operational | 5 |
| parties | 1 |
| platform | 14 |
| preload | 1 |
| products | 5 |
| receiving | 11 |
| renderer | 4 |
| renderer/api | 1 |
| renderer/auth | 2 |
| renderer/routes | 8 |
| renderer/shared | 31 |
| renderer/shortcuts | 2 |
| renderer/styles | 1 |
| reports | 6 |
| sales | 9 |
| settlement | 3 |
| shared | 3 |
| subscription | 5 |
| support | 3 |
| treasury | 6 |
| users | 12 |

## Navigation to routes

| Entry | Path | Component | Visibility |
| --- | --- | --- | --- |
| Ana Sayfa | /app/platform | PlatformDashboardPage | roles: ['SUPER_ADMIN'], subscriptionRequired: false |
| Organizasyonlar | /app/platform/organizations | PlatformOrganizationsPage | roles: ['SUPER_ADMIN'], subscriptionRequired: false |
| Paketler ve Abonelikler | /app/platform/subscriptions | PlatformSubscriptionsPage | roles: ['SUPER_ADMIN'], subscriptionRequired: false |
| Ödeme Talepleri | /app/platform/subscription-orders | PlatformSubscriptionOrdersPage | roles: ['SUPER_ADMIN'], subscriptionRequired: false |
| Banka Ayarları | /app/platform/payment-settings | PlatformPaymentSettingsPage | roles: ['SUPER_ADMIN'], subscriptionRequired: false |
| Platform Denetimi | /app/platform/audit | PlatformAuditPage | roles: ['SUPER_ADMIN'], subscriptionRequired: false |
| Ana Sayfa | /app | DashboardPage | roles: tenantRoles, shortcut: 'F8' |
| Mal Kabul | /app/receiving | ReceivingListPage | roles: ['ORG_ADMIN', 'MANAGER', 'RECEIVING'], shortcut: 'F4' |
| Emanet Mal Kabulleri | /app/receiving/consignments | ConsignmentReceiptListPage | roles: ['ORG_ADMIN', 'MANAGER', 'RECEIVING'] |
| HKS'den Gelenler | /app/receiving/hks-incoming | HksIncomingPage | roles: ['ORG_ADMIN', 'MANAGER', 'RECEIVING'] |
| Satış | /app/sales | SalesListPage | roles: ['ORG_ADMIN', 'MANAGER', 'SALES'], shortcut: 'F5' |
| Stok | /app/inventory | InventoryListPage | roles: ['ORG_ADMIN', 'MANAGER', 'SALES', 'RECEIVING'], shortcut: 'F6' |
| Cari | /app/current-accounts | CurrentAccountsPage | roles: ['ORG_ADMIN', 'MANAGER', 'SALES', 'CASHIER'] |
| Kasa ve Hesaplar | /app/treasury | TreasuryListPage | roles: ['ORG_ADMIN', 'MANAGER', 'CASHIER'], shortcut: 'F7' |
| Hesap Transferleri | /app/treasury/transfers | TreasuryTransferListPage | roles: ['ORG_ADMIN', 'MANAGER', 'CASHIER'] |
| İzibiz E-Fatura Testi | /app/definitions/einvoice | EInvoiceTestPage | roles: ['ORG_ADMIN'] |
| Hatırlatmalar | /app/reminders | ReminderListPage | roles: tenantRoles |
| Bildirimler | /app/notifications | NotificationsPage | roles: tenantRoles |
| Raporlar | /app/reports | ReportsPage | roles: ['ORG_ADMIN', 'MANAGER'], shortcut: 'F9' |
| Tanımlar | /app/definitions | DefinitionsLandingPage | roles: tenantRoles |
| HKS Ayarları | /app/definitions/hks | HksReadOnlyPage | roles: ['ORG_ADMIN'] |
| HKS Bildirim Kuyruğu | /app/definitions/hks-notifications | HksNotificationQueuePage | roles: ['ORG_ADMIN'] |
| Kullanıcılar | /app/users | UsersListPage | roles: ['ORG_ADMIN'] |
| Aboneliğim | /app/subscription | SubscriptionPage | roles: tenantRoles, subscriptionRequired: false |
| Veri Aktarımı | /app/admin/onboarding | OnboardingPage | roles: ['ORG_ADMIN'] |
| Denetim Kaydı | /app/audit | AuditPage | roles: ['ORG_ADMIN', 'MANAGER'] |
| Destek | /app/support | SupportPage | roles: tenantRoles |

## Route registrations

| Path | Component | Source | Props |
| --- | --- | --- | --- |
| /login | Navigate | desktop/src/renderer/App.tsx | to="/app" |
| /app | AppShell | desktop/src/renderer/routes/AppShell.tsx |  |
| /app | DashboardPage | desktop/src/renderer/features/dashboard/DashboardPage.tsx |  |
| /app/receiving | ReceivingListPage | desktop/src/renderer/features/receiving/ReceivingListPage.tsx |  |
| /app/receiving/new | NewGoodsReceiptPage | desktop/src/renderer/features/receiving/NewGoodsReceiptPage.tsx |  |
| /app/receiving/:receiptId | GoodsReceiptDetailPage | desktop/src/renderer/features/receiving/GoodsReceiptDetailPage.tsx |  |
| /app/receiving/:receiptId/edit | EditGoodsReceiptPage | desktop/src/renderer/features/receiving/EditGoodsReceiptPage.tsx |  |
| /app/receiving/consignments | ConsignmentReceiptListPage | desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx |  |
| /app/receiving/consignments/new | ConsignmentReceiptFormPage | desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx |  |
| /app/receiving/consignments/:receiptId | ConsignmentReceiptDetailPage | desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx |  |
| /app/receiving/consignments/:receiptId/edit | ConsignmentReceiptFormPage | desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx |  |
| /app/receiving/hks-incoming | HksIncomingPage | desktop/src/renderer/features/hks/HksIncomingPage.tsx |  |
| /app/sales | SalesListPage | desktop/src/renderer/features/sales/SalesListPage.tsx |  |
| /app/sales/new | NewSalePage | desktop/src/renderer/features/sales/NewSalePage.tsx |  |
| /app/sales/:saleId | SaleDetailPage | desktop/src/renderer/features/sales/SaleDetailPage.tsx |  |
| /app/sales/:saleId/edit | EditSalePage | desktop/src/renderer/features/sales/EditSalePage.tsx |  |
| /app/inventory | InventoryListPage | desktop/src/renderer/features/inventory/InventoryListPage.tsx |  |
| /app/inventory/summary | InventoryOperationSummaryPage | desktop/src/renderer/features/inventory/InventoryOperationSummaryPage.tsx |  |
| /app/inventory/movements | InventoryMovementsPage | desktop/src/renderer/features/inventory/InventoryMovementsPage.tsx |  |
| /app/inventory/adjustments/new | NewStockAdjustmentPage | desktop/src/renderer/features/inventory/NewStockAdjustmentPage.tsx |  |
| /app/inventory/adjustments/:adjustmentId | StockAdjustmentDetailPage | desktop/src/renderer/features/inventory/StockAdjustmentDetailPage.tsx |  |
| /app/inventory/transfers | StockTransfersPage | desktop/src/renderer/features/inventory/StockTransfersPage.tsx |  |
| /app/inventory/transfers/new | StockTransferFormPage | desktop/src/renderer/features/inventory/StockTransferFormPage.tsx |  |
| /app/inventory/transfers/:transferId | StockTransferDetailPage | desktop/src/renderer/features/inventory/StockTransferDetailPage.tsx |  |
| /app/inventory/transfers/:transferId/edit | StockTransferFormPage | desktop/src/renderer/features/inventory/StockTransferFormPage.tsx |  |
| /app/inventory/products/:productId | InventoryProductDetailPage | desktop/src/renderer/features/inventory/InventoryProductDetailPage.tsx |  |
| /app/inventory/lots/:lotId | LotDetailPage | desktop/src/renderer/features/inventory/LotDetailPage.tsx |  |
| /app/current-accounts | CurrentAccountsPage | desktop/src/renderer/features/currentAccounts/CurrentAccountsPage.tsx |  |
| /app/current-accounts/customers | CustomerAccountsPage | desktop/src/renderer/features/currentAccounts/CustomerAccountsPage.tsx |  |
| /app/current-accounts/customers/:customerId | CustomerAccountDetailPage | desktop/src/renderer/features/currentAccounts/CustomerAccountDetailPage.tsx |  |
| /app/current-accounts/producers | ProducerAccountsPage | desktop/src/renderer/features/currentAccounts/ProducerAccountsPage.tsx |  |
| /app/current-accounts/producers/:producerId | ProducerAccountDetailPage | desktop/src/renderer/features/currentAccounts/ProducerAccountDetailPage.tsx |  |
| /app/current-accounts/producers/:producerId/settlements | ProducerSettlementListPage | desktop/src/renderer/features/settlement/SettlementPages.tsx |  |
| /app/current-accounts/producers/:producerId/settlements/:settlementId | ProducerSettlementDetailPage | desktop/src/renderer/features/settlement/SettlementPages.tsx |  |
| /app/treasury | TreasuryListPage | desktop/src/renderer/features/treasury/TreasuryPages.tsx |  |
| /app/treasury/new | NewTreasuryAccountPage | desktop/src/renderer/features/treasury/TreasuryPages.tsx |  |
| /app/treasury/transfers | TreasuryTransferListPage | desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx |  |
| /app/treasury/transfers/new | NewTreasuryTransferPage | desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx |  |
| /app/treasury/transfers/:id | TreasuryTransferDetailPage | desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx |  |
| /app/treasury/:accountId | TreasuryAccountDetailPage | desktop/src/renderer/features/treasury/TreasuryPages.tsx |  |
| /app/reminders | ReminderListPage | desktop/src/renderer/features/operational/ReminderPages.tsx |  |
| /app/reminders/new | ReminderFormPage | desktop/src/renderer/features/operational/ReminderPages.tsx |  |
| /app/reminders/:reminderId | ReminderDetailPage | desktop/src/renderer/features/operational/ReminderPages.tsx |  |
| /app/reminders/:reminderId/edit | ReminderFormPage | desktop/src/renderer/features/operational/ReminderPages.tsx |  |
| /app/notifications | NotificationsPage | desktop/src/renderer/features/operational/NotificationsPage.tsx |  |
| /app/definitions | DefinitionsLandingPage | desktop/src/renderer/features/definitions/DefinitionsLandingPage.tsx |  |
| /app/definitions/customers | PartyListPage | desktop/src/renderer/features/definitions/PartyPages.tsx | kind="customer" |
| /app/definitions/customers/new | NewPartyPage | desktop/src/renderer/features/definitions/PartyPages.tsx | kind="customer" |
| /app/definitions/customers/:customerId | PartyDetailWithNotes | desktop/src/renderer/App.tsx | kind="customer" |
| /app/definitions/customers/:customerId/edit | EditPartyPage | desktop/src/renderer/features/definitions/PartyPages.tsx | kind="customer" |
| /app/definitions/producers | PartyListPage | desktop/src/renderer/features/definitions/PartyPages.tsx | kind="producer" |
| /app/definitions/producers/new | NewPartyPage | desktop/src/renderer/features/definitions/PartyPages.tsx | kind="producer" |
| /app/definitions/producers/:producerId | PartyDetailWithNotes | desktop/src/renderer/App.tsx | kind="producer" |
| /app/definitions/producers/:producerId/edit | EditPartyPage | desktop/src/renderer/features/definitions/PartyPages.tsx | kind="producer" |
| /app/definitions/products | ProductListPage | desktop/src/renderer/features/definitions/ProductPages.tsx |  |
| /app/definitions/products/new | NewProductPage | desktop/src/renderer/features/definitions/ProductPages.tsx |  |
| /app/definitions/products/:productId | ProductDetailPage | desktop/src/renderer/features/definitions/ProductPages.tsx |  |
| /app/definitions/products/:productId/edit | EditProductPage | desktop/src/renderer/features/definitions/ProductPages.tsx |  |
| /app/definitions/commercial-rules | CommercialRuleListPage | desktop/src/renderer/features/definitions/CommercialRulePages.tsx |  |
| /app/definitions/commercial-rules/new | NewCommercialRulePage | desktop/src/renderer/features/definitions/CommercialRulePages.tsx |  |
| /app/definitions/commercial-rules/:definitionId | CommercialRuleDetailPage | desktop/src/renderer/features/definitions/CommercialRulePages.tsx |  |
| /app/definitions/commercial-rules/:definitionId/clone | CloneCommercialRulePage | desktop/src/renderer/features/definitions/CommercialRulePages.tsx |  |
| /app/definitions/companies | CompanyListPage | desktop/src/renderer/features/definitions/OrganizationStructurePages.tsx |  |
| /app/definitions/companies/new | NewCompanyPage | desktop/src/renderer/features/definitions/OrganizationStructurePages.tsx |  |
| /app/definitions/companies/:companyId | CompanyDetailPage | desktop/src/renderer/features/definitions/OrganizationStructurePages.tsx |  |
| /app/definitions/branches | BranchListPage | desktop/src/renderer/features/definitions/OrganizationStructurePages.tsx |  |
| /app/definitions/branches/new | NewBranchPage | desktop/src/renderer/features/definitions/OrganizationStructurePages.tsx |  |
| /app/definitions/branches/:branchId | BranchDetailPage | desktop/src/renderer/features/definitions/OrganizationStructurePages.tsx |  |
| /app/definitions/hks | HksReadOnlyPage | desktop/src/renderer/features/hks/HksReadOnlyPage.tsx |  |
| /app/definitions/hks-notifications | HksNotificationQueuePage | desktop/src/renderer/features/hks/HksNotificationQueuePage.tsx |  |
| /app/definitions/einvoice | EInvoiceTestPage | desktop/src/renderer/features/einvoice/EInvoiceTestPage.tsx |  |
| /app/users | UsersListPage | desktop/src/renderer/features/users/UsersListPage.tsx |  |
| /app/users/new | NewUserPage | desktop/src/renderer/features/users/NewUserPage.tsx |  |
| /app/users/:userId | UserDetailPage | desktop/src/renderer/features/users/UserDetailPage.tsx |  |
| /app/users/:userId/access | UserAccessEditPage | desktop/src/renderer/features/users/UserAccessEditPage.tsx |  |
| /app/users/:userId/profile | UserProfileEditPage | desktop/src/renderer/features/users/UserProfileEditPage.tsx |  |
| /app/audit | AuditPage | desktop/src/renderer/features/audit/AuditPage.tsx |  |
| /app/reports | ReportsPage | desktop/src/renderer/features/reports/ReportsPage.tsx |  |
| /app/reports/sales | ReportTablePage | desktop/src/renderer/features/reports/ReportTablePage.tsx | kind="sales" |
| /app/reports/product-sales | ReportTablePage | desktop/src/renderer/features/reports/ReportTablePage.tsx | kind="product-sales" |
| /app/reports/customer-sales | ReportTablePage | desktop/src/renderer/features/reports/ReportTablePage.tsx | kind="customer-sales" |
| /app/reports/goods-receipts | ReportTablePage | desktop/src/renderer/features/reports/ReportTablePage.tsx | kind="goods-receipts" |
| /app/reports/producer-purchases | ReportTablePage | desktop/src/renderer/features/reports/ReportTablePage.tsx | kind="producer-purchases" |
| /app/reports/customer-collections | ReportTablePage | desktop/src/renderer/features/reports/ReportTablePage.tsx | kind="customer-collections" |
| /app/reports/producer-payments | ReportTablePage | desktop/src/renderer/features/reports/ReportTablePage.tsx | kind="producer-payments" |
| /app/reports/customer-receivables | ReportTablePage | desktop/src/renderer/features/reports/ReportTablePage.tsx | kind="customer-receivables" |
| /app/reports/producer-payables | ReportTablePage | desktop/src/renderer/features/reports/ReportTablePage.tsx | kind="producer-payables" |
| /app/reports/customer-risk | ReportTablePage | desktop/src/renderer/features/reports/ReportTablePage.tsx | kind="customer-risk" |
| /app/reports/profitability/sales | ReportTablePage | desktop/src/renderer/features/reports/ReportTablePage.tsx | kind="profitability/sales" |
| /app/reports/profitability/products | ReportTablePage | desktop/src/renderer/features/reports/ReportTablePage.tsx | kind="profitability/products" |
| /app/reports/profitability/customers | ReportTablePage | desktop/src/renderer/features/reports/ReportTablePage.tsx | kind="profitability/customers" |
| /app/calendar | CalendarPage | desktop/src/renderer/features/calendar/CalendarPage.tsx |  |
| /app/support | SupportPage | desktop/src/renderer/features/support/SupportPage.tsx |  |
| /app/support/faq | SupportFaqPage | desktop/src/renderer/features/support/SupportFaqPage.tsx |  |
| /app/admin/onboarding | OnboardingPage | desktop/src/renderer/features/onboarding/OnboardingPage.tsx |  |
| /app/profile/security | PasswordChangePage | desktop/src/renderer/features/users/PasswordChangePage.tsx |  |
| /app/subscription | SubscriptionPage | desktop/src/renderer/features/subscription/SubscriptionPage.tsx |  |
| /app/platform/organizations | PlatformOrganizationsPage | desktop/src/renderer/features/platform/PlatformOrganizationsPage.tsx |  |
| /app/platform | PlatformDashboardPage | desktop/src/renderer/features/platform/PlatformDashboardPage.tsx |  |
| /app/platform/organizations/:id | PlatformOrganizationDetailPage | desktop/src/renderer/features/platform/PlatformOrganizationDetailPage.tsx |  |
| /app/platform/organizations/new | PlatformOrganizationCreatePage | desktop/src/renderer/features/platform/PlatformOrganizationCreatePage.tsx |  |
| /app/platform/subscriptions | PlatformSubscriptionsPage | desktop/src/renderer/features/platform/PlatformSubscriptionsPage.tsx |  |
| /app/platform/subscription-orders | PlatformSubscriptionOrdersPage | desktop/src/renderer/features/platform/PlatformSubscriptionOrdersPage.tsx |  |
| /app/platform/payment-settings | PlatformPaymentSettingsPage | desktop/src/renderer/features/platform/PlatformPaymentSettingsPage.tsx |  |
| /app/platform/audit | PlatformAuditPage | desktop/src/renderer/features/platform/PlatformAuditPage.tsx |  |
| * | Navigate | desktop/src/renderer/App.tsx |  |

## All production desktop files

| Group | Role | File | Symbols |
| --- | --- | --- | --- |
| main | Electron runtime | desktop/src/main/index.ts | registerApplicationProtocol; serveIndexWithScopedCsp; safeSupportDiagnostics; runtimeConfiguration; createWindow |
| preload | Electron runtime | desktop/src/preload/index.ts |  |
| renderer | component / context | desktop/src/renderer/App.tsx | App; TenantApplicationRoute; PartyDetailWithNotes |
| renderer/api | API client | desktop/src/renderer/api/client.ts | configureApiBaseUrl; apiHost; apiTarget; setAccessToken; setUnauthorizedHandler; setForbiddenHandler; apiRequest; apiBlob; messageForStatus; authApi |
| renderer/auth | component / context | desktop/src/renderer/auth/AuthContext.tsx | AuthProvider; useAuth; subscriptionStatusOrNull |
| renderer/auth | types | desktop/src/renderer/auth/types.ts |  |
| renderer | types | desktop/src/renderer/env.d.ts |  |
| audit | page | desktop/src/renderer/features/audit/AuditPage.tsx | sourcePath; metadataSummary; whenLabel; statusLabel; auditError; AuditPage; recordsForCsv; clearAll |
| audit | API client | desktop/src/renderer/features/audit/api.ts | auditApi |
| audit | shared utility / configuration | desktop/src/renderer/features/audit/presentation.ts | auditActionPresentation; auditEntityLabel |
| audit | types | desktop/src/renderer/features/audit/types.ts |  |
| calendar | page | desktop/src/renderer/features/calendar/CalendarPage.tsx | CalendarPage; step |
| calendar | component / context | desktop/src/renderer/features/calendar/DayNotes.tsx | DayNotes; add; act |
| calendar | component / context | desktop/src/renderer/features/calendar/MonthGrid.tsx | MonthGrid |
| calendar | shared utility / configuration | desktop/src/renderer/features/calendar/calendarMath.ts | MONTH_NAMES; WEEKDAY_SHORT; WEEKDAY_LONG; dateKey; startOfDay; addDays; addMonths; sameDay; weekdayIndex; startOfWeek; weekDays; monthGrid; isoRange; dueInstant; timeLabel; groupByDay; longDayLabel |
| calendar | hook | desktop/src/renderer/features/calendar/useRangeReminders.ts | useRangeReminders |
| currentAccounts | page | desktop/src/renderer/features/currentAccounts/CurrentAccountsPage.tsx | CurrentAccountsPage |
| currentAccounts | page | desktop/src/renderer/features/currentAccounts/CustomerAccountDetailPage.tsx | CustomerAccountDetailPage |
| currentAccounts | page | desktop/src/renderer/features/currentAccounts/CustomerAccountsPage.tsx | CustomerAccountsPage |
| currentAccounts | page | desktop/src/renderer/features/currentAccounts/ProducerAccountDetailPage.tsx | ProducerAccountDetailPage |
| currentAccounts | page | desktop/src/renderer/features/currentAccounts/ProducerAccountsPage.tsx | ProducerAccountsPage |
| currentAccounts | API client | desktop/src/renderer/features/currentAccounts/api.ts | statementQuery; currentAccountsApi |
| currentAccounts | page | desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx | AccountDetailPage; openTransactionDialog; submit; fetchAllMovements; applyFilters; cancel; partyType; movementOptions; errorMessage |
| currentAccounts | page | desktop/src/renderer/features/currentAccounts/components/AccountsListPage.tsx | AccountsListPage; partyTypeLabel; balanceState; errorMessage; toCents; centsToDecimal |
| currentAccounts | component / context | desktop/src/renderer/features/currentAccounts/components/BalanceCard.tsx | BalanceCard |
| currentAccounts | component / context | desktop/src/renderer/features/currentAccounts/components/FinancialMovementTable.tsx | FinancialMovementTable; sourcePath; referenceLabel |
| currentAccounts | component / context | desktop/src/renderer/features/currentAccounts/components/TransactionDialog.tsx | TransactionDialog; submit; normalizeMoney; localToday; compatibleType |
| currentAccounts | shared utility / configuration | desktop/src/renderer/features/currentAccounts/format.ts | paymentMethodLabels; movementLabels; formatSignedMoney; decimalExceeds; scaled |
| currentAccounts | shared utility / configuration | desktop/src/renderer/features/currentAccounts/presentation.ts | decimalSign; balanceLabel |
| currentAccounts | types | desktop/src/renderer/features/currentAccounts/types.ts |  |
| dashboard | page | desktop/src/renderer/features/dashboard/DashboardPage.tsx | DashboardPage; DashboardSummary; dashboardError |
| dashboard | API client | desktop/src/renderer/features/dashboard/api.ts | dashboardApi |
| dashboard | component / context | desktop/src/renderer/features/dashboard/components/BarList.tsx | BarList |
| dashboard | component / context | desktop/src/renderer/features/dashboard/components/MetricCard.tsx | MetricCard |
| dashboard | component / context | desktop/src/renderer/features/dashboard/components/OverviewSection.tsx | OverviewSection |
| dashboard | component / context | desktop/src/renderer/features/dashboard/components/QuickActions.tsx | PrimaryActions |
| dashboard | component / context | desktop/src/renderer/features/dashboard/components/RecentActivity.tsx | RecentActivity; RecentPanel |
| dashboard | component / context | desktop/src/renderer/features/dashboard/components/TrendChart.tsx | compactMoney; niceMax; dayLabel; longDay; TrendChart; move |
| dashboard | shared utility / configuration | desktop/src/renderer/features/dashboard/presentation.ts | dashboardLayout |
| dashboard | types | desktop/src/renderer/features/dashboard/types.ts |  |
| definitions | page | desktop/src/renderer/features/definitions/CommercialRulePages.tsx | effectiveState; CommercialRuleListPage; runPreview; NewCommercialRulePage; submit; CommercialRuleDetailPage; toggle; expire; CloneCommercialRulePage; submit |
| definitions | component / context | desktop/src/renderer/features/definitions/CustomerRiskPanel.tsx | RiskBadge; CustomerRiskPanel; save |
| definitions | page | desktop/src/renderer/features/definitions/DefinitionsLandingPage.tsx | DefinitionsLandingPage |
| definitions | component / context | desktop/src/renderer/features/definitions/DefinitionsTabs.tsx | DefinitionsTabs |
| definitions | page | desktop/src/renderer/features/definitions/OrganizationStructurePages.tsx | AdminOnly; CompanyListPage; NewCompanyPage; submit; CompanyDetailPage; toggle; BranchListPage; NewBranchPage; submit; BranchDetailPage; toggle; BranchOperatingModePanel; save |
| definitions | page | desktop/src/renderer/features/definitions/PartyPages.tsx | partyType; allowed; PartyListPage; NewPartyPage; submit; PartyDetailPage; toggle; EditPartyPage; submit |
| definitions | page | desktop/src/renderer/features/definitions/ProductPages.tsx | ProductListPage; OrganizationProductListPage; NewProductPage; submit; ProductDetailPage; toggle; EditProductPage; submit; ProductForm; CatalogField; payload; loadOptions; usePreview |
| definitions | API client | desktop/src/renderer/features/definitions/api.ts | active; definitionsApi |
| definitions | component / context | desktop/src/renderer/features/definitions/shared.tsx | StatusBadge; OrganizationNotice; Field; canMutate; useCanMutate; errorMessage; clean |
| definitions | types | desktop/src/renderer/features/definitions/types.ts |  |
| einvoice | page | desktop/src/renderer/features/einvoice/EInvoiceTestPage.tsx | randomInvoiceNumber; randomUuid; toBase64; fromBase64; EInvoiceTestPage; load; clearSecrets; createAccount; rotate; toggleEnabled; testConnection; send; refreshStatus; inspect; safeDecode; message |
| einvoice | component / context | desktop/src/renderer/features/einvoice/SaleEInvoiceSection.tsx | toBase64; SaleEInvoiceSection; checkRouting; issue; refreshStatus; cancelArchive; message |
| einvoice | API client | desktop/src/renderer/features/einvoice/api.ts | einvoiceApi |
| einvoice | types | desktop/src/renderer/features/einvoice/types.ts |  |
| hks | page | desktop/src/renderer/features/hks/HksIncomingPage.tsx | HksIncomingPage; importRows; createDraft; refreshDraft; mutate; confirmCancel; DraftDetail; message |
| hks | page | desktop/src/renderer/features/hks/HksNotificationQueuePage.tsx | HksNotificationQueuePage; load; action; confirmModeChange; message |
| hks | page | desktop/src/renderer/features/hks/HksReadOnlyPage.tsx | HksReadOnlyPage; load; action; clearSecrets; create; rotate; forceReadOnly; sync; query; SecretFields; QueryTable; queryResultRows; queryCriteria; message |
| hks | API client | desktop/src/renderer/features/hks/api.ts | hksApi |
| hks | types | desktop/src/renderer/features/hks/types.ts |  |
| inventory | page | desktop/src/renderer/features/inventory/InventoryListPage.tsx | InventoryListPage; errorMessage |
| inventory | page | desktop/src/renderer/features/inventory/InventoryMovementsPage.tsx | InventoryMovementsPage; startOfDay; endOfDay; historyError |
| inventory | page | desktop/src/renderer/features/inventory/InventoryOperationSummaryPage.tsx | InventoryOperationSummaryPage; Quantity; localDate; summaryError |
| inventory | page | desktop/src/renderer/features/inventory/InventoryProductDetailPage.tsx | InventoryProductDetailPage; BlockingState; errorMessage |
| inventory | component / context | desktop/src/renderer/features/inventory/InventoryTabs.tsx | InventoryTabs |
| inventory | page | desktop/src/renderer/features/inventory/LotDetailPage.tsx | LotDetailPage; errorMessage |
| inventory | page | desktop/src/renderer/features/inventory/NewStockAdjustmentPage.tsx | NewStockAdjustmentPage; confirmation; message |
| inventory | page | desktop/src/renderer/features/inventory/StockAdjustmentDetailPage.tsx | StockAdjustmentDetailPage; confirmation; reverseError |
| inventory | page | desktop/src/renderer/features/inventory/StockTransferDetailPage.tsx | StockTransferDetailPage; explanation; msg |
| inventory | page | desktop/src/renderer/features/inventory/StockTransferFormPage.tsx | StockTransferFormPage; msg; setInputRef |
| inventory | page | desktop/src/renderer/features/inventory/StockTransfersPage.tsx | StockTransfersPage; message |
| inventory | API client | desktop/src/renderer/features/inventory/api.ts | inventoryApi; query |
| inventory | component / context | desktop/src/renderer/features/inventory/components/InventoryMovementSection.tsx | InventoryMovementSection; historyError |
| inventory | component / context | desktop/src/renderer/features/inventory/components/InventoryMovementTable.tsx | InventoryMovementTable; isPositive; signedQuantity; source; sourcePath; referenceLabel |
| inventory | component / context | desktop/src/renderer/features/inventory/components/InventoryMovementTypeBadge.tsx | movementTypeLabels; movementTypes; InventoryMovementTypeBadge |
| inventory | component / context | desktop/src/renderer/features/inventory/components/StockLevelBadge.tsx | StockLevelBadge |
| inventory | types | desktop/src/renderer/features/inventory/types.ts |  |
| onboarding | page | desktop/src/renderer/features/onboarding/OnboardingPage.tsx | OnboardingPage; loadRows; loadReconciliation; failure; chooseFile; chooseType; startOver; upload; decide; confirm; cancel; template; Metric; canCreate |
| onboarding | API client | desktop/src/renderer/features/onboarding/api.ts | onboardingApi |
| onboarding | types | desktop/src/renderer/features/onboarding/types.ts |  |
| operational | component / context | desktop/src/renderer/features/operational/NotesSection.tsx | NotesSection; close; show; save; archive |
| operational | page | desktop/src/renderer/features/operational/NotificationsPage.tsx | NotificationsPage |
| operational | page | desktop/src/renderer/features/operational/ReminderPages.tsx | ReminderListPage; change; ReminderFormPage; set; save; ReminderDetailPage; action; loadOptions; loadSelected; toLocalInput; localInputToIso; istanbulTodayRange; reminderSource |
| operational | API client | desktop/src/renderer/features/operational/api.ts | operationalApi |
| operational | types | desktop/src/renderer/features/operational/types.ts |  |
| parties | component / context | desktop/src/renderer/features/parties/PartySelector.tsx | PartySelector; choose; clear; search; get; label; details |
| platform | page | desktop/src/renderer/features/platform/PlatformAuditPage.tsx | PlatformAuditPage; summary; summaryValue |
| platform | page | desktop/src/renderer/features/platform/PlatformDashboardPage.tsx | PlatformDashboardPage |
| platform | component / context | desktop/src/renderer/features/platform/PlatformDialog.tsx | PlatformDialog |
| platform | page | desktop/src/renderer/features/platform/PlatformOrganizationCreatePage.tsx | createEmptyForm; PlatformOrganizationCreatePage; formProblems; submit; CommercialSummary; text |
| platform | page | desktop/src/renderer/features/platform/PlatformOrganizationDetailPage.tsx | PlatformOrganizationDetailPage |
| platform | page | desktop/src/renderer/features/platform/PlatformOrganizationsPage.tsx | PlatformOrganizationsPage; toggle |
| platform | page | desktop/src/renderer/features/platform/PlatformPaymentSettingsPage.tsx | PlatformPaymentSettingsPage; save |
| platform | component / context | desktop/src/renderer/features/platform/PlatformProductsPanel.tsx | PlatformProductsPanel; save; changeStatus; edit; PriceDialog; save |
| platform | page | desktop/src/renderer/features/platform/PlatformSubscriptionOrdersPage.tsx | PlatformSubscriptionOrdersPage; approve; reject; receipt |
| platform | page | desktop/src/renderer/features/platform/PlatformSubscriptionsPage.tsx | PlatformSubscriptionsPage; ExpirationBadge; OrganizationSubscriptionsPanel; SubscriptionDialog; save |
| platform | API client | desktop/src/renderer/features/platform/api.ts | platformApi |
| platform | shared utility / configuration | desktop/src/renderer/features/platform/presentation.ts | productStatusLabels; expirationLabels; lifecycleLabels; auditActionLabels; money; priceLabel; businessDate; dateLabel |
| platform | shared utility / configuration | desktop/src/renderer/features/platform/shared.ts | platformError; toIso; datetimeLocal |
| platform | types | desktop/src/renderer/features/platform/types.ts |  |
| products | component / context | desktop/src/renderer/features/products/OfficialCatalogGroups.tsx | OfficialCatalogGroups |
| products | page | desktop/src/renderer/features/products/OfficialCatalogPage.tsx | OfficialCatalogPage; configure |
| products | component / context | desktop/src/renderer/features/products/ProductSelector.tsx | ProductSelector; choose; label |
| products | component / context | desktop/src/renderer/features/products/ProductThumbnail.tsx | ProductThumbnail |
| products | API client | desktop/src/renderer/features/products/catalog.ts | productCatalogApi |
| receiving | page | desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx | ConsignmentReceiptListPage; ConsignmentReceiptFormPage; updateItem; selectProduct; submit; ConsignmentReceiptDetailPage; execute; toRequest; validate; updateWeights; emptyItem; decimal; positive; nonNegative; scaledQuantity; formatScaledQuantity; nullable; value; today; formatDate; errorMessage |
| receiving | page | desktop/src/renderer/features/receiving/EditGoodsReceiptPage.tsx | EditGoodsReceiptPage; loadError |
| receiving | page | desktop/src/renderer/features/receiving/GoodsReceiptDetailPage.tsx | GoodsReceiptDetailPage; executeAction; CommercialSection; Detail; Summary; detailError; actionError; actionFallback |
| receiving | page | desktop/src/renderer/features/receiving/NewGoodsReceiptPage.tsx | NewGoodsReceiptPage; todayLocal |
| receiving | page | desktop/src/renderer/features/receiving/ReceivingListPage.tsx | rangeFor; dateRangeLabel; queryFor; ReceivingListPage; change; clearFilters; openRow; rowKey; errorMessage |
| receiving | API client | desktop/src/renderer/features/receiving/api.ts | receivingApi |
| receiving | component / context | desktop/src/renderer/features/receiving/components/GoodsReceiptForm.tsx | GoodsReceiptForm; submit; CommercialRulesSection; ruleValue; validateForm; validPositive; validNonNegative; decimalPattern; compareDecimal; nullable; serialize; requestErrorMessage |
| receiving | component / context | desktop/src/renderer/features/receiving/components/ReceiptItemsEditor.tsx | emptyReceiptItem; ReceiptItemsEditor; update; updateWeights; addLine; removeLine; setRef; normalizeDecimalInput; calculateNetWeight; toScaledInteger; isDecimal |
| receiving | component / context | desktop/src/renderer/features/receiving/components/ReceiptStatusBadge.tsx | ReceiptStatusBadge |
| receiving | shared utility / configuration | desktop/src/renderer/features/receiving/format.ts |  |
| receiving | types | desktop/src/renderer/features/receiving/types.ts |  |
| reports | page | desktop/src/renderer/features/reports/ReportTablePage.tsx | cfg; presetRange; initial; ReportTablePage; change; reset; labelFor; dateLabel; FilterControl; source; cell; money; numeric; display |
| reports | page | desktop/src/renderer/features/reports/ReportsPage.tsx | readFavorites; writeFavorites; toNumber; useMonthFigures; ReportsPage; toggleFavorite; ReportCard |
| reports | shared utility / configuration | desktop/src/renderer/features/reports/catalog.ts | reportCatalog; roleCanSee |
| reports | component / context | desktop/src/renderer/features/reports/components/ProfitabilityChart.tsx | ProfitabilityChart |
| reports | component / context | desktop/src/renderer/features/reports/components/ReportSummaryStrip.tsx | ReportSummaryStrip; display |
| reports | shared utility / configuration | desktop/src/renderer/features/reports/presentation.ts | reportSummaryEntries; valueKind; profitabilityChartData; finite |
| sales | page | desktop/src/renderer/features/sales/EditSalePage.tsx | EditSalePage; State; loadError |
| sales | page | desktop/src/renderer/features/sales/NewSalePage.tsx | NewSalePage; localToday; errorMessage |
| sales | page | desktop/src/renderer/features/sales/SaleDetailPage.tsx | SaleDetailPage; runAction; ItemWithAllocations; CommercialSummary; errorMessage |
| sales | page | desktop/src/renderer/features/sales/SalesListPage.tsx | SalesListPage; apply; BlockingState; errorMessage |
| sales | API client | desktop/src/renderer/features/sales/api.ts | salesApi |
| sales | component / context | desktop/src/renderer/features/sales/components/SaleForm.tsx | SaleForm; submit; CommercialRulesSection; ruleValue; validate; validDecimal; nullable; serialize; requestErrorMessage |
| sales | component / context | desktop/src/renderer/features/sales/components/SaleItemsEditor.tsx | lastPriceKey; SaleItemsEditor; addLine; removeLine; setRef; emptySaleItem; formatDate; normalizeDecimalInput; isGreaterDecimal; toScaled |
| sales | component / context | desktop/src/renderer/features/sales/components/SaleStatusBadge.tsx | SaleStatusBadge |
| sales | types | desktop/src/renderer/features/sales/types.ts |  |
| settlement | page | desktop/src/renderer/features/settlement/SettlementPages.tsx | ProducerSettlementListPage; loadPreview; createDraft; ProducerSettlementDetailPage; addDeduction; removeDeduction; recalculate; execute; today; formatDate; errorMessage |
| settlement | API client | desktop/src/renderer/features/settlement/api.ts | settlementApi |
| settlement | types | desktop/src/renderer/features/settlement/types.ts |  |
| subscription | page | desktop/src/renderer/features/subscription/SubscriptionPage.tsx | SubscriptionPage; refresh; createOrder; replaceOrder; scrollToPackages; progressPercent; heroTone; heroMessage; CurrentSubscriptionCard; PackageCard; stepState; OrderPanel; report; cancel; downloadReceipt; copyIban; orderStatusTone |
| subscription | component / context | desktop/src/renderer/features/subscription/SubscriptionStatusBadge.tsx | SubscriptionStatusBadge |
| subscription | API client | desktop/src/renderer/features/subscription/api.ts | subscriptionApi |
| subscription | shared utility / configuration | desktop/src/renderer/features/subscription/presentation.ts | subscriptionStatusLabels; subscriptionStatusClass; subscriptionDurationLabel; subscriptionRemainingLabel; subscriptionMoney |
| subscription | types | desktop/src/renderer/features/subscription/types.ts |  |
| support | page | desktop/src/renderer/features/support/SupportFaqPage.tsx | SupportFaqPage |
| support | page | desktop/src/renderer/features/support/SupportPage.tsx | CardIcon; SupportPage; composeMail |
| support | shared utility / configuration | desktop/src/renderer/features/support/supportContact.ts | supportContact; supportFaq |
| treasury | page | desktop/src/renderer/features/treasury/TreasuryPages.tsx | TreasuryListPage; NewTreasuryAccountPage; submit; TreasuryAccountDetailPage; TreasuryAccountDetailCore; toggle; OpeningBalanceDialog; submit |
| treasury | component / context | desktop/src/renderer/features/treasury/TreasuryStatementSection.tsx | TreasuryStatementSection; allMovements; applyFilters |
| treasury | page | desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx | TreasuryTransferListPage; NewTreasuryTransferPage; save; submit; TreasuryTransferDetailPage |
| treasury | API client | desktop/src/renderer/features/treasury/api.ts | query; treasuryApi |
| treasury | component / context | desktop/src/renderer/features/treasury/shared.tsx | treasuryTypeLabels; TreasuryAccess; canAdminTreasury; scopeLabel; treasuryError; localToday |
| treasury | types | desktop/src/renderer/features/treasury/types.ts |  |
| users | page | desktop/src/renderer/features/users/NewUserPage.tsx | NewUserPage; toggleRole; toggleBranch; submit |
| users | page | desktop/src/renderer/features/users/PasswordChangePage.tsx | PasswordChangePage |
| users | page | desktop/src/renderer/features/users/UserAccessEditPage.tsx | UserAccessEditPage; signature |
| users | page | desktop/src/renderer/features/users/UserDetailPage.tsx | UserDetailPage; toggle; resetPassword |
| users | page | desktop/src/renderer/features/users/UserProfileEditPage.tsx | UserProfileEditPage; submit |
| users | page | desktop/src/renderer/features/users/UsersListPage.tsx | UsersListPage |
| users | API client | desktop/src/renderer/features/users/api.ts | usersApi |
| users | component / context | desktop/src/renderer/features/users/components/BranchAccessList.tsx | BranchAccessList |
| users | component / context | desktop/src/renderer/features/users/components/RoleBadge.tsx | roleLabels; RoleBadge |
| users | component / context | desktop/src/renderer/features/users/components/UserStatusBadge.tsx | UserStatusBadge |
| users | shared utility / configuration | desktop/src/renderer/features/users/shared.ts | userError |
| users | types | desktop/src/renderer/features/users/types.ts |  |
| renderer | component / context | desktop/src/renderer/main.tsx | start |
| renderer | shared utility / configuration | desktop/src/renderer/navigation.ts | tenantRoles; navigationItems; navigationGroup; roleAllowed; homePathForRoles; tenantApplicationRedirect; activeNavigationPath; navigationGroupLabels; navigationSections |
| renderer/routes | component / context | desktop/src/renderer/routes/AppShell.tsx | loadOpenGroups; saveOpenGroups; NavLink; AppShell; goBack; changeBranch |
| renderer/routes | component / context | desktop/src/renderer/routes/CalendarMenu.tsx | CalendarMenu |
| renderer/routes | page | desktop/src/renderer/routes/LoginPage.tsx | readRemembered; writeRemembered; LoginPage; submit |
| renderer/routes | component / context | desktop/src/renderer/routes/NotificationBell.tsx | badgeText; NotificationBell |
| renderer/routes | component / context | desktop/src/renderer/routes/ProfileMenu.tsx | initialsOf; ProfileMenu |
| renderer/routes | component / context | desktop/src/renderer/routes/QuickCreateMenu.tsx | QuickCreateMenu |
| renderer/routes | shared utility / configuration | desktop/src/renderer/routes/createMenu.ts | createMenuGroups |
| renderer/routes | hook | desktop/src/renderer/routes/usePendingCounts.ts | usePendingCounts |
| renderer/shared | component / context | desktop/src/renderer/shared/BusinessNumberField.tsx | BusinessNumberField |
| renderer/shared | component / context | desktop/src/renderer/shared/ConfirmDialog.tsx | ConfirmDialog |
| renderer/shared | component / context | desktop/src/renderer/shared/DetailCard.tsx | DetailCard |
| renderer/shared | component / context | desktop/src/renderer/shared/DocumentSummary.tsx | DocumentSummary |
| renderer/shared | component / context | desktop/src/renderer/shared/EmptyState.tsx | EmptyState |
| renderer/shared | component / context | desktop/src/renderer/shared/ErrorBoundary.tsx |  |
| renderer/shared | component / context | desktop/src/renderer/shared/ExportMenu.tsx | that; ExportMenu; report; exportPdf; exportCsv |
| renderer/shared | component / context | desktop/src/renderer/shared/InfoTip.tsx | InfoTip |
| renderer/shared | component / context | desktop/src/renderer/shared/KeyFigures.tsx | KeyFigures |
| renderer/shared | component / context | desktop/src/renderer/shared/MoreMenu.tsx | MoreMenu |
| renderer/shared | component / context | desktop/src/renderer/shared/PasswordInput.tsx | PasswordInput |
| renderer/shared | component / context | desktop/src/renderer/shared/PrintLetterhead.tsx | PrintLetterhead |
| renderer/shared | component / context | desktop/src/renderer/shared/PrintSignatures.tsx | PrintSignatures |
| renderer/shared | component / context | desktop/src/renderer/shared/RefreshButton.tsx | PageRefreshProvider; clock; TopbarUpdated; TopbarRefresh; RefreshButton; RefreshIcon |
| renderer/shared | component / context | desktop/src/renderer/shared/StatusBadge.tsx | StatusBadge |
| renderer/shared | component / context | desktop/src/renderer/shared/UnsavedChangesContext.tsx | UnsavedChangesProvider; useUnsavedChanges |
| renderer/shared | component / context | desktop/src/renderer/shared/UnsavedChangesDialog.tsx | UnsavedChangesDialog |
| renderer/shared | shared utility / configuration | desktop/src/renderer/shared/createSubmission.ts |  |
| renderer/shared | shared utility / configuration | desktop/src/renderer/shared/dateRanges.ts | localDateString |
| renderer/shared | shared utility / configuration | desktop/src/renderer/shared/documentMath.ts | lineMoney; moneySum; subtractMoney; addMoney; projectedQuantity; quantitySummary; validEnteredMoney; parseDecimal; parseAtScale; roundScaled; scaledString; displayDecimal |
| renderer/shared | shared utility / configuration | desktop/src/renderer/shared/export.ts | downloadCsv; csvCell |
| renderer/shared | shared utility / configuration | desktop/src/renderer/shared/exportDocument.ts | todayStamp; savePdf; saveCsv; saveCsvContent |
| renderer/shared | shared utility / configuration | desktop/src/renderer/shared/format.ts | formatMoney; formatQuantity; formatUnitPrice; formatDate; formatDateTime |
| renderer/shared | component / context | desktop/src/renderer/shared/notifications.tsx | NotificationProvider; useNotify |
| renderer/shared | shared utility / configuration | desktop/src/renderer/shared/rememberedState.ts | clearRememberedState; useRememberedState |
| renderer/shared | shared utility / configuration | desktop/src/renderer/shared/stockError.ts | quantity; stockErrorMessage |
| renderer/shared | shared utility / configuration | desktop/src/renderer/shared/unit.ts | unitLabel |
| renderer/shared | hook | desktop/src/renderer/shared/useCreateSubmission.ts | useCreateSubmission |
| renderer/shared | hook | desktop/src/renderer/shared/usePopover.ts | usePopover |
| renderer/shared | hook | desktop/src/renderer/shared/useSubmissionLock.ts | useSubmissionLock |
| renderer/shared | shared utility / configuration | desktop/src/renderer/shared/validation.ts | MESSAGES; isLetterOrDigit; isValidEmail; isTurkishNational; normalizePhone; isValidTcKn; isValidVkn; isValidTaxNumber; isSafeText; optional; rules; validateFields; fieldErrorsFrom; maskIdentifier; passwordViolation; describeProblems |
| renderer/shortcuts | component / context | desktop/src/renderer/shortcuts/KeyboardShortcutsContext.tsx | isEditableTarget; KeyboardShortcutsProvider; cancelDestination; useShortcutActions; useShortcutHelp; ShortcutHelp |
| renderer/shortcuts | shared utility / configuration | desktop/src/renderer/shortcuts/shortcutDefinitions.ts | shortcutDefinitions; shortcutSignature; shortcutDisplay |
| renderer/styles | style | desktop/src/renderer/styles/app.css |  |
| shared | shared utility / configuration | desktop/src/shared/documentExport.ts | safeFileName; buildCsv; MAX_CSV_CHARS; PDF_FOOTER_TEMPLATE; pdfOptions |
| shared | shared utility / configuration | desktop/src/shared/mailto.ts | buildMailtoUrl |
| shared | shared utility / configuration | desktop/src/shared/unsavedChanges.ts | unsavedChangesCopy |
