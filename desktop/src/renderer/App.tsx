import { Link, Navigate, Outlet, Route, Routes, useParams } from 'react-router-dom'
import { useAuth } from './auth/AuthContext'
import { tenantApplicationRedirect } from './navigation'
import { AppShell } from './routes/AppShell'
import { LoginPage } from './routes/LoginPage'
import { GoodsReceiptDetailPage } from './features/receiving/GoodsReceiptDetailPage'
import { NewGoodsReceiptPage } from './features/receiving/NewGoodsReceiptPage'
import { EditGoodsReceiptPage } from './features/receiving/EditGoodsReceiptPage'
import { ReceivingListPage } from './features/receiving/ReceivingListPage'
import { ConsignmentReceiptDetailPage, ConsignmentReceiptFormPage, ConsignmentReceiptListPage } from './features/receiving/ConsignmentReceiptPages'
import { ProducerSettlementDetailPage, ProducerSettlementListPage } from './features/settlement/SettlementPages'
import { NewSalePage } from './features/sales/NewSalePage'
import { SaleDetailPage } from './features/sales/SaleDetailPage'
import { EditSalePage } from './features/sales/EditSalePage'
import { SalesListPage } from './features/sales/SalesListPage'
import { InventoryListPage } from './features/inventory/InventoryListPage'
import { InventoryOperationSummaryPage } from './features/inventory/InventoryOperationSummaryPage'
import { InventoryMovementsPage } from './features/inventory/InventoryMovementsPage'
import { InventoryProductDetailPage } from './features/inventory/InventoryProductDetailPage'
import { LotDetailPage } from './features/inventory/LotDetailPage'
import { NewStockAdjustmentPage } from './features/inventory/NewStockAdjustmentPage'
import { StockAdjustmentDetailPage } from './features/inventory/StockAdjustmentDetailPage'
import { StockTransfersPage } from './features/inventory/StockTransfersPage'
import { StockTransferFormPage } from './features/inventory/StockTransferFormPage'
import { StockTransferDetailPage } from './features/inventory/StockTransferDetailPage'
import { CurrentAccountsPage } from './features/currentAccounts/CurrentAccountsPage'
import { CustomerAccountsPage } from './features/currentAccounts/CustomerAccountsPage'
import { CustomerAccountDetailPage } from './features/currentAccounts/CustomerAccountDetailPage'
import { ProducerAccountsPage } from './features/currentAccounts/ProducerAccountsPage'
import { ProducerAccountDetailPage } from './features/currentAccounts/ProducerAccountDetailPage'
import { DefinitionsLandingPage } from './features/definitions/DefinitionsLandingPage'
import { EditPartyPage, NewPartyPage, PartyDetailPage, PartyListPage } from './features/definitions/PartyPages'
import { EditProductPage, NewProductPage, ProductDetailPage, ProductListPage } from './features/definitions/ProductPages'
import { CloneCommercialRulePage, CommercialRuleDetailPage, CommercialRuleListPage, NewCommercialRulePage } from './features/definitions/CommercialRulePages'
import { BranchDetailPage, BranchListPage, CompanyDetailPage, CompanyListPage, NewBranchPage, NewCompanyPage } from './features/definitions/OrganizationStructurePages'
import { UsersListPage } from './features/users/UsersListPage'
import { NewUserPage } from './features/users/NewUserPage'
import { UserDetailPage } from './features/users/UserDetailPage'
import { UserAccessEditPage } from './features/users/UserAccessEditPage'
import { UserProfileEditPage } from './features/users/UserProfileEditPage'
import { PasswordChangePage } from './features/users/PasswordChangePage'
import { DashboardPage } from './features/dashboard/DashboardPage'
import { AuditPage } from './features/audit/AuditPage'
import { ReportsPage } from './features/reports/ReportsPage'
import { ReportTablePage } from './features/reports/ReportTablePage'
import { CalendarPage } from './features/calendar/CalendarPage'
import { SupportPage } from './features/support/SupportPage'
import { SupportFaqPage } from './features/support/SupportFaqPage'
import { SupportDiagnosticsPage } from './features/support/SupportDiagnosticsPage'
import { NewTreasuryAccountPage, TreasuryAccountDetailPage, TreasuryListPage } from './features/treasury/TreasuryPages'
import { TreasuryTransferDetailPage, TreasuryTransferListPage } from './features/treasury/TreasuryTransferPages'
import { NewTreasuryTransferPage } from './features/treasury/NewTreasuryTransferPage'
import { ReminderDetailPage, ReminderFormPage, ReminderListPage } from './features/operational/ReminderPages'
import { NotificationsPage } from './features/operational/NotificationsPage'
import { NotesSection } from './features/operational/NotesSection'
import { OnboardingPage } from './features/onboarding/OnboardingPage'
import { SubscriptionPage } from './features/subscription/SubscriptionPage'
import { PlatformOrganizationsPage } from './features/platform/PlatformOrganizationsPage'
import { PlatformOrganizationCreatePage } from './features/platform/PlatformOrganizationCreatePage'
import { PlatformSubscriptionsPage } from './features/platform/PlatformSubscriptionsPage'
import { PlatformAuditPage } from './features/platform/PlatformAuditPage'
import { PlatformDashboardPage } from './features/platform/PlatformDashboardPage'
import { PlatformOrganizationDetailPage } from './features/platform/PlatformOrganizationDetailPage'
import { PlatformPaymentSettingsPage } from './features/platform/PlatformPaymentSettingsPage'
import { PlatformSubscriptionOrdersPage } from './features/platform/PlatformSubscriptionOrdersPage'
import { HksReadOnlyPage } from './features/hks/HksReadOnlyPage'
import { HksNotificationQueuePage } from './features/hks/HksNotificationQueuePage'
import { HksIncomingPage } from './features/hks/HksIncomingPage'
import { EInvoiceTestPage } from './features/einvoice/EInvoiceTestPage'
import { SaleInvoicePreviewPage } from './features/einvoice/SaleInvoicePreviewPage'

export default function App(): React.JSX.Element {
  const { authenticated } = useAuth()

  return (
    <Routes>
      <Route path="/login" element={authenticated ? <Navigate to="/app" replace /> : <LoginPage />} />
      <Route path="/app" element={authenticated ? <AppShell /> : <Navigate to="/login" replace />}>
        <Route element={<TenantApplicationRoute />}>
          <Route index element={<DashboardPage />} />
        <Route path="receiving" element={<ReceivingListPage />} />
        <Route path="receiving/new" element={<NewGoodsReceiptPage />} />
        <Route path="receiving/:receiptId" element={<GoodsReceiptDetailPage />} />
        <Route path="receiving/:receiptId/edit" element={<EditGoodsReceiptPage />} />
        <Route path="receiving/consignments" element={<ConsignmentReceiptListPage />} />
        <Route path="receiving/consignments/new" element={<ConsignmentReceiptFormPage />} />
        <Route path="receiving/consignments/:receiptId" element={<ConsignmentReceiptDetailPage />} />
        <Route path="receiving/consignments/:receiptId/edit" element={<ConsignmentReceiptFormPage />} />
        <Route path="receiving/hks-incoming" element={<HksIncomingPage />} />
        <Route path="sales" element={<SalesListPage />} />
        <Route path="sales/new" element={<NewSalePage />} />
        <Route path="sales/:saleId" element={<SaleDetailPage />} />
        <Route path="sales/:saleId/edit" element={<EditSalePage />} />
        <Route path="sales/:saleId/invoice-preview" element={<SaleInvoicePreviewPage />} />
        <Route path="inventory" element={<InventoryListPage />} />
        <Route path="inventory/summary" element={<InventoryOperationSummaryPage />} />
        <Route path="inventory/movements" element={<InventoryMovementsPage />} />
        <Route path="inventory/adjustments/new" element={<NewStockAdjustmentPage />} />
        <Route path="inventory/adjustments/:adjustmentId" element={<StockAdjustmentDetailPage />} />
        <Route path="inventory/transfers" element={<StockTransfersPage />} />
        <Route path="inventory/transfers/new" element={<StockTransferFormPage />} />
        <Route path="inventory/transfers/:transferId" element={<StockTransferDetailPage />} />
        <Route path="inventory/transfers/:transferId/edit" element={<StockTransferFormPage />} />
        <Route path="inventory/products/:productId" element={<InventoryProductDetailPage />} />
        <Route path="inventory/lots/:lotId" element={<LotDetailPage />} />
        <Route path="current-accounts" element={<CurrentAccountsPage />} />
        <Route path="current-accounts/customers" element={<CustomerAccountsPage />} />
        <Route path="current-accounts/customers/:customerId" element={<CustomerAccountDetailPage />} />
        <Route path="current-accounts/producers" element={<ProducerAccountsPage />} />
        <Route path="current-accounts/producers/:producerId" element={<ProducerAccountDetailPage />} />
        <Route path="current-accounts/producers/:producerId/settlements" element={<ProducerSettlementListPage />} />
        <Route path="current-accounts/producers/:producerId/settlements/:settlementId" element={<ProducerSettlementDetailPage />} />
        <Route path="treasury" element={<TreasuryListPage />} />
        <Route path="treasury/new" element={<NewTreasuryAccountPage />} />
        <Route path="treasury/transfers" element={<TreasuryTransferListPage />} />
        <Route path="treasury/transfers/new" element={<NewTreasuryTransferPage />} />
        <Route path="treasury/transfers/:id" element={<TreasuryTransferDetailPage />} />
        <Route path="treasury/:accountId" element={<TreasuryAccountDetailPage />} />
        <Route path="reminders" element={<ReminderListPage />} />
        <Route path="reminders/new" element={<ReminderFormPage />} />
        <Route path="reminders/:reminderId" element={<ReminderDetailPage />} />
        <Route path="reminders/:reminderId/edit" element={<ReminderFormPage />} />
        <Route path="notifications" element={<NotificationsPage />} />
        <Route path="definitions" element={<DefinitionsLandingPage />} />
        <Route path="definitions/customers" element={<PartyListPage kind="customer" />} />
        <Route path="definitions/customers/new" element={<NewPartyPage kind="customer" />} />
        <Route path="definitions/customers/:customerId" element={<PartyDetailWithNotes kind="customer" />} />
        <Route path="definitions/customers/:customerId/edit" element={<EditPartyPage kind="customer" />} />
        <Route path="definitions/producers" element={<PartyListPage kind="producer" />} />
        <Route path="definitions/producers/new" element={<NewPartyPage kind="producer" />} />
        <Route path="definitions/producers/:producerId" element={<PartyDetailWithNotes kind="producer" />} />
        <Route path="definitions/producers/:producerId/edit" element={<EditPartyPage kind="producer" />} />
        <Route path="definitions/products" element={<ProductListPage />} />
        <Route path="definitions/products/new" element={<NewProductPage />} />
        <Route path="definitions/products/:productId" element={<ProductDetailPage />} />
        <Route path="definitions/products/:productId/edit" element={<EditProductPage />} />
        <Route path="definitions/commercial-rules" element={<CommercialRuleListPage />} />
        <Route path="definitions/commercial-rules/new" element={<NewCommercialRulePage />} />
        <Route path="definitions/commercial-rules/:definitionId" element={<CommercialRuleDetailPage />} />
        <Route path="definitions/commercial-rules/:definitionId/clone" element={<CloneCommercialRulePage />} />
        <Route path="definitions/companies" element={<CompanyListPage />} />
        <Route path="definitions/companies/new" element={<NewCompanyPage />} />
        <Route path="definitions/companies/:companyId" element={<CompanyDetailPage />} />
        <Route path="definitions/branches" element={<BranchListPage />} />
        <Route path="definitions/branches/new" element={<NewBranchPage />} />
        <Route path="definitions/branches/:branchId" element={<BranchDetailPage />} />
        <Route path="definitions/hks" element={<HksReadOnlyPage />} />
        <Route path="definitions/hks-notifications" element={<HksNotificationQueuePage />} />
        <Route path="definitions/einvoice" element={<EInvoiceTestPage />} />
        <Route path="users" element={<UsersListPage />} />
        <Route path="users/new" element={<NewUserPage />} />
        <Route path="users/:userId" element={<UserDetailPage />} />
        <Route path="users/:userId/access" element={<UserAccessEditPage />} />
        <Route path="users/:userId/profile" element={<UserProfileEditPage />} />
        <Route path="audit" element={<AuditPage />} />
        <Route path="reports" element={<ReportsPage />} />
        <Route path="reports/sales" element={<ReportTablePage kind="sales" />} /><Route path="reports/product-sales" element={<ReportTablePage kind="product-sales" />} /><Route path="reports/customer-sales" element={<ReportTablePage kind="customer-sales" />} />
        <Route path="reports/goods-receipts" element={<ReportTablePage kind="goods-receipts" />} /><Route path="reports/producer-purchases" element={<ReportTablePage kind="producer-purchases" />} />
        <Route path="reports/customer-collections" element={<ReportTablePage kind="customer-collections" />} /><Route path="reports/producer-payments" element={<ReportTablePage kind="producer-payments" />} />
        <Route path="reports/customer-receivables" element={<ReportTablePage kind="customer-receivables" />} /><Route path="reports/producer-payables" element={<ReportTablePage kind="producer-payables" />} /><Route path="reports/customer-risk" element={<ReportTablePage kind="customer-risk" />} />
        <Route path="reports/profitability/sales" element={<ReportTablePage kind="profitability/sales" />} />
        <Route path="reports/profitability/products" element={<ReportTablePage kind="profitability/products" />} />
        <Route path="reports/profitability/customers" element={<ReportTablePage kind="profitability/customers" />} />
        <Route path="calendar" element={<CalendarPage />} />
        <Route path="support" element={<SupportPage />} />
        <Route path="support/faq" element={<SupportFaqPage />} />
        <Route path="support/diagnostics" element={<SupportDiagnosticsPage />} />
        <Route path="admin/onboarding" element={<OnboardingPage />} />
        </Route>
        <Route path="profile/security" element={<PasswordChangePage />} />
        <Route path="subscription" element={<SubscriptionPage />} />
        <Route path="platform/organizations" element={<PlatformOrganizationsPage />} />
        <Route path="platform" element={<PlatformDashboardPage />} />
        <Route path="platform/organizations/:id" element={<PlatformOrganizationDetailPage />} />
        <Route path="platform/organizations/new" element={<PlatformOrganizationCreatePage />} />
        <Route path="platform/subscriptions" element={<PlatformSubscriptionsPage />} />
        <Route path="platform/subscription-orders" element={<PlatformSubscriptionOrdersPage />} />
        <Route path="platform/payment-settings" element={<PlatformPaymentSettingsPage />} />
        <Route path="platform/audit" element={<PlatformAuditPage />} />
      </Route>
      <Route path="*" element={<Navigate to={authenticated ? '/app' : '/login'} replace />} />
    </Routes>
  )
}

function TenantApplicationRoute(): React.JSX.Element {
  const { sessionUser, subscription } = useAuth()
  if (!sessionUser) return <Navigate to="/login" replace />
  const redirect = tenantApplicationRedirect(sessionUser.accountType, subscription?.usable ?? false)
  return redirect ? <Navigate to={redirect} replace /> : <Outlet />
}

function PartyDetailWithNotes({kind}:{kind:'customer'|'producer'}):React.JSX.Element {const params=useParams();const id=kind==='customer'?params.customerId:params.producerId,type=kind==='customer'?'CUSTOMER':'PRODUCER';return <><PartyDetailPage kind={kind}/>{id&&<div className="feature-page"><div className="toolbar-actions"><Link className="primary-link" to={`/app/reminders/new?entityType=${type}&entityId=${id}`}>Hatırlatma Oluştur</Link></div><NotesSection entityType={type} entityId={id}/></div>}</>}
