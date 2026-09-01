import { useAuth } from '../auth/AuthContext'
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useUnsavedChanges } from '../shared/UnsavedChangesContext'
import { activeNavigationPath, navigationItems, roleAllowed } from '../navigation'
import { useShortcutHelp } from '../shortcuts/KeyboardShortcutsContext'

export function AppShell(): React.JSX.Element {
  const { currentUser, selectedBranch, selectBranch, logout } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const { guardAction } = useUnsavedChanges()
  const openShortcutHelp = useShortcutHelp()
  if (!currentUser) return <></>

  const visibleNavigation = navigationItems.filter(item => roleAllowed(currentUser.roles, item.roles))
  const selectedNavigationPath = activeNavigationPath(location.pathname, visibleNavigation)

  return (
    <div className="app-layout">
      <aside className="sidebar">
        <div className="sidebar-brand"><span>HAL</span> ERP</div>
        <nav aria-label="Ana menü">
          {visibleNavigation.map(item => (
            <NavLink key={item.label} to={item.path}
              className={item.path === selectedNavigationPath ? 'nav-item active' : 'nav-item'}>
              <span>{item.label}</span>{item.shortcut && <kbd>{item.shortcut}</kbd>}
            </NavLink>
          ))}
        </nav>
        <button type="button" className="shortcut-help-link" onClick={openShortcutHelp}>Klavye Kısayolları <kbd>F1</kbd></button>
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
