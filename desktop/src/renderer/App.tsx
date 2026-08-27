import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './auth/AuthContext'
import { AppShell } from './routes/AppShell'
import { LoginPage } from './routes/LoginPage'
import { GoodsReceiptDetailPage } from './features/receiving/GoodsReceiptDetailPage'
import { NewGoodsReceiptPage } from './features/receiving/NewGoodsReceiptPage'
import { ReceivingListPage } from './features/receiving/ReceivingListPage'
import { NewSalePage } from './features/sales/NewSalePage'
import { SaleDetailPage } from './features/sales/SaleDetailPage'
import { SalesListPage } from './features/sales/SalesListPage'
import { InventoryListPage } from './features/inventory/InventoryListPage'
import { InventoryProductDetailPage } from './features/inventory/InventoryProductDetailPage'
import { LotDetailPage } from './features/inventory/LotDetailPage'

export default function App(): React.JSX.Element {
  const { authenticated } = useAuth()

  return (
    <Routes>
      <Route path="/login" element={authenticated ? <Navigate to="/app" replace /> : <LoginPage />} />
      <Route path="/app" element={authenticated ? <AppShell /> : <Navigate to="/login" replace />}>
        <Route index element={<DashboardPlaceholder />} />
        <Route path="receiving" element={<ReceivingListPage />} />
        <Route path="receiving/new" element={<NewGoodsReceiptPage />} />
        <Route path="receiving/:receiptId" element={<GoodsReceiptDetailPage />} />
        <Route path="sales" element={<SalesListPage />} />
        <Route path="sales/new" element={<NewSalePage />} />
        <Route path="sales/:saleId" element={<SaleDetailPage />} />
        <Route path="inventory" element={<InventoryListPage />} />
        <Route path="inventory/products/:productId" element={<InventoryProductDetailPage />} />
        <Route path="inventory/lots/:lotId" element={<LotDetailPage />} />
      </Route>
      <Route path="*" element={<Navigate to={authenticated ? '/app' : '/login'} replace />} />
    </Routes>
  )
}

function DashboardPlaceholder(): React.JSX.Element {
  return (
    <div className="placeholder-page">
      <p className="eyebrow">HAL ERP</p>
      <h1>Uygulama çalışma alanı</h1>
      <p>İşlem yapmak için sol menüden bir modül seçin.</p>
    </div>
  )
}
