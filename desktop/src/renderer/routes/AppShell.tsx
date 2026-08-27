import { useAuth } from '../auth/AuthContext'
import type { UserRole } from '../auth/types'

interface NavigationItem {
  label: string
  roles?: UserRole[]
}

const navigation: NavigationItem[] = [
  { label: 'Dashboard' },
  { label: 'Mal Kabul', roles: ['ORG_ADMIN', 'MANAGER', 'RECEIVING'] },
  { label: 'Satış', roles: ['ORG_ADMIN', 'MANAGER', 'SALES'] },
  { label: 'Stok', roles: ['ORG_ADMIN', 'MANAGER', 'SALES', 'RECEIVING'] },
  { label: 'Cari', roles: ['ORG_ADMIN', 'MANAGER', 'SALES', 'CASHIER'] },
  { label: 'Tanımlar', roles: ['ORG_ADMIN', 'MANAGER'] },
  { label: 'Kullanıcılar', roles: ['ORG_ADMIN'] }
]

export function AppShell(): React.JSX.Element {
  const { currentUser, selectedBranch, selectBranch, logout } = useAuth()
  if (!currentUser) return <></>

  const visibleNavigation = navigation.filter(item =>
    !item.roles || item.roles.some(role => currentUser.roles.includes(role)))

  return (
    <div className="app-layout">
      <aside className="sidebar">
        <div className="sidebar-brand"><span>HAL</span> ERP</div>
        <nav aria-label="Ana menü">
          {visibleNavigation.map((item, index) => (
            <button key={item.label} className={index === 0 ? 'nav-item active' : 'nav-item'} type="button">
              {item.label}
            </button>
          ))}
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
                <select value={selectedBranch?.id ?? ''} onChange={event => selectBranch(event.target.value)}>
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
            <button className="secondary-button" type="button" onClick={logout}>Çıkış</button>
          </div>
        </header>
        <main className="content-area">
          <p className="eyebrow">HAL ERP</p>
          <h1>Uygulama temeli hazır</h1>
          <p>İş modülleri sonraki masaüstü geliştirme adımlarında bu çalışma alanına eklenecek.</p>
        </main>
      </section>
    </div>
  )
}
