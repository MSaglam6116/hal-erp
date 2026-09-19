import { NavLink } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'

/** One tab strip shared by the stock pages so users move between list, movements, transfers and summary without hunting for buttons. */
export function InventoryTabs(): React.JSX.Element {
  const { currentUser } = useAuth()
  const summaryAllowed = currentUser?.roles.some(role => ['ORG_ADMIN', 'MANAGER', 'SALES', 'RECEIVING'].includes(role)) ?? false
  return (
    <nav className="account-tabs inventory-tabs" aria-label="Stok bölümleri">
      <NavLink end to="/app/inventory">Stok Listesi</NavLink>
      <NavLink to="/app/inventory/movements">Hareketler</NavLink>
      <NavLink to="/app/inventory/transfers">Şube Transferleri</NavLink>
      {summaryAllowed && <NavLink to="/app/inventory/summary">Satış / Stok Özeti</NavLink>}
    </nav>
  )
}
