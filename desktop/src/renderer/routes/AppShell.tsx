import { useState } from 'react'
import { useAuth } from '../auth/AuthContext'
import { Link, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useUnsavedChanges } from '../shared/UnsavedChangesContext'
import { activeNavigationPath, navigationItems, navigationSections, roleAllowed, type NavigationItem } from '../navigation'
import { useShortcutHelp } from '../shortcuts/KeyboardShortcutsContext'
import { CalendarMenu } from './CalendarMenu'
import { NotificationBell } from './NotificationBell'
import { ProfileMenu } from './ProfileMenu'
import { QuickCreateMenu } from './QuickCreateMenu'
import { usePendingCounts, type PendingCounts } from './usePendingCounts'
import { clearRememberedState } from '../shared/rememberedState'
import { PageRefreshProvider, TopbarRefresh, TopbarUpdated } from '../shared/RefreshButton'

const NAV_STATE_KEY = 'hal-erp-nav-open'

/** Which sidebar groups the user left open. Purely a per-viewer convenience, so storage failures are ignored. */
function loadOpenGroups(): Record<string, boolean> {
  try {
    const raw = localStorage.getItem(NAV_STATE_KEY)
    const parsed: unknown = raw ? JSON.parse(raw) : {}
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed as Record<string, boolean> : {}
  } catch { return {} }
}

function saveOpenGroups(state: Record<string, boolean>): void {
  try { localStorage.setItem(NAV_STATE_KEY, JSON.stringify(state)) } catch { /* storage unavailable */ }
}

const badgeFor = (counts: PendingCounts, path: string): number =>
  path === '/app/receiving' ? counts.receipts : path === '/app/sales' ? counts.sales : path === '/app/reminders' ? counts.reminders : 0

function NavLink({ item, selectedPath, nested, badge = 0 }: { item: NavigationItem; selectedPath: string | null; nested?: boolean; badge?: number }): React.JSX.Element {
  const active = item.path === selectedPath
  return (
    <Link to={item.path} aria-current={active ? 'page' : undefined}
      className={`nav-item${active ? ' active' : ''}${nested ? ' nav-item-nested' : ''}`}>
      <span>{item.label}</span>
      {badge > 0 && <span className="nav-badge" aria-label={`${badge} bekleyen`}>{badge > 99 ? '99+' : badge}</span>}
      {item.shortcut && <kbd>{item.shortcut}</kbd>}
    </Link>
  )
}

export function AppShell(): React.JSX.Element {
  const { currentUser, platformUser, sessionUser, subscription, selectedBranch, selectBranch, logout } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const { guardAction } = useUnsavedChanges()
  const openShortcutHelp = useShortcutHelp()
  const [openGroups, setOpenGroups] = useState<Record<string, boolean>>(loadOpenGroups)
  if (!sessionUser) return <></>

  const visibleNavigation = navigationItems.filter(item => roleAllowed(sessionUser.roles, item.roles)
    && (!currentUser || subscription?.usable || item.subscriptionRequired === false))
  const selectedNavigationPath = activeNavigationPath(location.pathname, visibleNavigation)
  const pending = usePendingCounts(selectedBranch?.id ?? null, !!currentUser && (subscription?.usable ?? false), location.pathname.split('/').slice(0, 3).join('/'))
  const supportItem = visibleNavigation.find(item => item.path === '/app/support') ?? null
  const sections = navigationSections(visibleNavigation.filter(item => item !== supportItem))

  // Top-level screens (menu entries and the home page) have no back button; everything opened from them does.
  const isNested = location.pathname !== '/app' && !visibleNavigation.some(item => item.path === location.pathname)
  function goBack(): void {
    guardAction(() => {
      // A page opened directly (no history) falls back to its parent path.
      if (location.key === 'default') navigate(location.pathname.replace(/\/[^/]+$/, '') || '/app', { replace: true })
      else navigate(-1)
    })
  }

  function changeBranch(branchId: string): void {
    guardAction(() => {
      clearRememberedState()
      selectBranch(branchId)
      if (location.pathname.startsWith('/app/receiving')) navigate('/app/receiving')
      if (location.pathname.startsWith('/app/sales')) navigate('/app/sales')
      if (location.pathname.startsWith('/app/inventory')) navigate('/app/inventory')
    })
  }

  return (
    <PageRefreshProvider>
    <div className="app-layout">
      <aside className="sidebar">
        <div className="sidebar-brand"><span>HAL</span> ERP</div>
        <nav aria-label="Ana menü">
          {sections.map(section => {
            if (section.kind === 'link') return <NavLink key={section.item.path} item={section.item} selectedPath={selectedNavigationPath} badge={badgeFor(pending, section.item.path)} />
            // The group holding the current page is always expanded so the user never loses their place.
            const holdsActive = section.items.some(item => item.path === selectedNavigationPath)
            const expanded = holdsActive || openGroups[section.group] === true
            const panelId = `nav-group-${section.items[0].path.replace(/\W+/g, '-')}`
            return (
              <div className="nav-group" key={section.group}>
                <button type="button" className="nav-group-toggle" aria-expanded={expanded} aria-controls={panelId}
                  onClick={() => {
                    if (holdsActive) return
                    const next = { ...openGroups, [section.group]: !expanded }
                    setOpenGroups(next); saveOpenGroups(next)
                  }}>
                  <span>{section.label}</span><span className="nav-chevron" aria-hidden="true" />
                </button>
                {expanded && <div className="nav-group-items" id={panelId}>
                  {section.items.map(item => <NavLink key={item.path} item={item} selectedPath={selectedNavigationPath} nested badge={badgeFor(pending, item.path)} />)}
                </div>}
              </div>
            )
          })}
        </nav>
        <div className="sidebar-bottom">
          {supportItem && <NavLink item={supportItem} selectedPath={selectedNavigationPath} />}
          <button type="button" className="nav-item shortcut-help-link" onClick={openShortcutHelp}><span>Klavye Kısayolları</span><kbd>F1</kbd></button>
          <p className="sidebar-copyright">© 2026 HAL ERP<br />Tüm hakları saklıdır</p>
        </div>
      </aside>
      <section className="workspace">
        <header className="topbar">
          <div className="topbar-context">
            {isNested && <button type="button" className="back-button" aria-label="Geri" title="Geri" onClick={goBack}>
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M19 12H5" /><path d="M11 6l-6 6 6 6" /></svg>
            </button>}
            <div className="topbar-context-stack">
              {platformUser
                ? <strong>HAL ERP Platform Yönetimi</strong>
                : currentUser && selectedBranch && currentUser.accessibleBranches.length > 1
                  ? <span className="branch-chip" title="Çalışma şubesi. Değiştirmek için profil menüsünü kullanın.">{selectedBranch.name}</span>
                  : null}
              <TopbarUpdated />
            </div>
          </div>
          <div className="topbar-actions">
            {currentUser && (subscription?.usable ?? true) && <QuickCreateMenu roles={currentUser.roles} onNavigate={path => guardAction(() => navigate(path))} />}
            <TopbarRefresh />
            {currentUser && <CalendarMenu />}
            {currentUser && <NotificationBell />}
            <ProfileMenu user={sessionUser} branches={currentUser?.accessibleBranches ?? []} selectedBranchId={selectedBranch?.id ?? null}
              onSelectBranch={changeBranch} onOpenSecurity={() => guardAction(() => navigate('/app/profile/security'))}
              onLogout={() => guardAction(logout)} />
          </div>
        </header>
        <main className="content-area"><Outlet /></main>
      </section>
    </div>
    </PageRefreshProvider>
  )
}
