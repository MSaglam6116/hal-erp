import type { UserRole } from '../auth/types'
import { createMenuGroups } from './createMenu'
import { usePopover } from '../shared/usePopover'

/** "+ Yeni" button available on every page; lists only what the signed-in role may create. */
export function QuickCreateMenu({ roles, onNavigate }: { roles: UserRole[]; onNavigate: (path: string) => void }): React.JSX.Element | null {
  const { open, setOpen, ref } = usePopover()
  const visible = createMenuGroups(roles)
  if (visible.length === 0) return null
  return (
    <div className="topbar-menu" ref={ref}>
      <button type="button" className="create-button" aria-haspopup="menu" aria-expanded={open} aria-controls="create-menu"
        onClick={() => setOpen(value => !value)}>
        <span aria-hidden="true" className="create-plus">+</span> Yeni
      </button>
      {open && <div className="menu-panel create-panel" id="create-menu" role="menu">
        {visible.map(group => <div className="menu-group" role="group" aria-label={group.title} key={group.title}>
          <p className="menu-caption">{group.title}</p>
          {group.entries.map(entry => <button key={entry.to} type="button" role="menuitem" className="menu-item"
            onClick={() => { setOpen(false); onNavigate(entry.to) }}>
            <span>{entry.label}</span>{entry.shortcut && <kbd className="menu-kbd">{entry.shortcut}</kbd>}
          </button>)}
        </div>)}
      </div>}
    </div>
  )
}
