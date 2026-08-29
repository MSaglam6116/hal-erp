import { useAuth } from '../auth/AuthContext'
import type { UserRole } from '../auth/types'
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useUnsavedChanges } from '../shared/UnsavedChangesContext'

interface NavigationItem {
  label: string
  path?: string
  roles?: UserRole[]
}

const navigation: NavigationItem[] = [
  { label: 'Dashboard', path: '/app' },
  { label: 'Mal Kabul', path: '/app/receiving', roles: ['ORG_ADMIN', 'MANAGER', 'RECEIVING'] },
  { label: 'Satış', path: '/app/sales', roles: ['ORG_ADMIN', 'MANAGER', 'SALES'] },
  { label: 'Stok', path: '/app/inventory', roles: ['ORG_ADMIN', 'MANAGER', 'SALES', 'RECEIVING'] },
  { label: 'Cari', path: '/app/current-accounts', roles: ['ORG_ADMIN', 'MANAGER', 'SALES', 'CASHIER'] },
  { label: 'Kasa ve Hesaplar', path: '/app/treasury', roles: ['ORG_ADMIN', 'MANAGER', 'CASHIER'] },
  { label: 'Hesap Transferleri', path: '/app/treasury/transfers', roles: ['ORG_ADMIN', 'MANAGER', 'CASHIER'] },
  { label: 'Raporlar', path: '/app/reports', roles: ['ORG_ADMIN', 'MANAGER'] },
  { label: 'Tanımlar', path: '/app/definitions', roles: ['ORG_ADMIN', 'MANAGER', 'SALES', 'RECEIVING', 'CASHIER'] },
  { label: 'Kullanıcılar', path: '/app/users', roles: ['ORG_ADMIN'] },
  { label: 'Denetim Kaydı', path: '/app/audit', roles: ['ORG_ADMIN', 'MANAGER'] }
  ,{ label: 'Destek', path: '/app/support' }
]

export function AppShell(): React.JSX.Element {
  const { currentUser, selectedBranch, selectBranch, logout } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const { guardAction } = useUnsavedChanges()
  if (!currentUser) return <></>

  const visibleNavigation = navigation.filter(item =>
    !item.roles || item.roles.some(role => currentUser.roles.includes(role)))

  return (
    <div className="app-layout">
      <aside className="sidebar">
        <div className="sidebar-brand"><span>HAL</span> ERP</div>
        <nav aria-label="Ana menü">
          {visibleNavigation.map(item => item.path ? (
            <NavLink key={item.label} to={item.path} end={item.path === '/app'}
              className={({ isActive }) => isActive ? 'nav-item active' : 'nav-item'}>
              {item.label}
            </NavLink>
          ) : <span key={item.label} className="nav-item nav-item-disabled">{item.label}</span>)}
        </nav>
        <p className="sidebar-note">Masaüstü temel sürümü</p>
      </aside>
      <section className="workspace">
        <header className="topbar">
          <div>
            <p className="eyebrow">Çalışma alanı</p>
            <strong>{selectedBranch ? `${selectedBranch.code} · ${selectedBranch.name}` : 'Şube erişimi bulunmuyor'}</strong>
          </div>
          <div className="topbar-actions">
            {currentUser.accessibleBranches.length > 1 && (
              <label className="branch-select">
                <span>Şube</span>
                <select value={selectedBranch?.id ?? ''} onChange={event => {
                  const branchId = event.target.value
                  event.currentTarget.value = selectedBranch?.id ?? ''
                  guardAction(() => {
                    selectBranch(branchId)
                    if (location.pathname.startsWith('/app/receiving')) navigate('/app/receiving')
                    if (location.pathname.startsWith('/app/sales')) navigate('/app/sales')
                    if (location.pathname.startsWith('/app/inventory')) navigate('/app/inventory')
                  })
                }}>
                  {currentUser.accessibleBranches.map(branch => (
                    <option value={branch.id} key={branch.id}>{branch.code} · {branch.name}</option>
                  ))}
                </select>
              </label>
            )}
            <div className="user-summary">
              <strong>{currentUser.firstName} {currentUser.lastName}</strong>
              <span>{currentUser.roles.join(' · ')}</span>
            </div>
            <button className="secondary-button" type="button" onClick={() => guardAction(logout)}>Çıkış</button>
          </div>
        </header>
        <main className="content-area"><Outlet /></main>
      </section>
    </div>
  )
}
