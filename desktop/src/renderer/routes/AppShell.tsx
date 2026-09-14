import { useAuth } from '../auth/AuthContext'
import { Link, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useUnsavedChanges } from '../shared/UnsavedChangesContext'
import { activeNavigationPath, navigationGroup, navigationItems, roleAllowed } from '../navigation'
import { useShortcutHelp } from '../shortcuts/KeyboardShortcutsContext'

export function AppShell(): React.JSX.Element {
  const { currentUser, platformUser, sessionUser, subscription, selectedBranch, selectBranch, logout } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const { guardAction } = useUnsavedChanges()
  const openShortcutHelp = useShortcutHelp()
  if (!sessionUser) return <></>

  const visibleNavigation = navigationItems.filter(item => roleAllowed(sessionUser.roles, item.roles)
    && (!currentUser || subscription?.usable || item.subscriptionRequired === false))
  const selectedNavigationPath = activeNavigationPath(location.pathname, visibleNavigation)

  return (
    <div className="app-layout">
      <aside className="sidebar">
        <div className="sidebar-brand"><span>HAL</span> ERP</div>
        <nav aria-label="Ana menü">
          {visibleNavigation.map((item, index) => (
            <div className="nav-row" key={item.path}>
            {navigationGroup(item.path) !== navigationGroup(visibleNavigation[index - 1]?.path ?? '') && <p className="nav-section-label">{navigationGroup(item.path)}</p>}
            <Link to={item.path} aria-current={item.path === selectedNavigationPath ? 'page' : undefined}
              className={item.path === selectedNavigationPath ? 'nav-item active' : 'nav-item'}>
              <span>{item.label}</span>{item.shortcut && <kbd>{item.shortcut}</kbd>}
            </Link>
            </div>
          ))}
        </nav>
        <button type="button" className="shortcut-help-link" onClick={openShortcutHelp}>Klavye Kısayolları <kbd>F1</kbd></button>
        <p className="sidebar-note">{platformUser ? 'Platform yönetimi' : 'Masaüstü temel sürümü'}</p>
      </aside>
      <section className="workspace">
        <header className="topbar">
          <div>
            <p className="eyebrow">{platformUser ? 'Platform' : 'Çalışma alanı'}</p>
            <strong>{platformUser ? 'HAL ERP Platform Yönetimi' : selectedBranch ? `${selectedBranch.code} · ${selectedBranch.name}` : 'Şube erişimi bulunmuyor'}</strong>
          </div>
          <div className="topbar-actions">
            {currentUser && currentUser.accessibleBranches.length > 1 && (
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
              <strong>{sessionUser.firstName} {sessionUser.lastName}</strong>
              <span>{sessionUser.roles.join(' · ')}</span>
            </div>
            <button className="secondary-button" type="button" onClick={() => guardAction(logout)}>Çıkış</button>
          </div>
        </header>
        <main className="content-area"><Outlet /></main>
      </section>
    </div>
  )
}
