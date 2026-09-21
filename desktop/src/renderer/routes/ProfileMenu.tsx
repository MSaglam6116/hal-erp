import { useMemo, useState } from 'react'
import { roleLabels } from '../features/users/components/RoleBadge'
import type { AccessibleBranch, SessionUser } from '../auth/types'
import { usePopover } from '../shared/usePopover'

export function initialsOf(firstName: string, lastName: string): string {
  const letters = `${firstName.trim().charAt(0)}${lastName.trim().charAt(0)}`.toLocaleUpperCase('tr-TR')
  return letters || '?'
}

/** Up to this many branches are listed flat; more become a collapsible, searchable list. */
const FLAT_BRANCH_LIMIT = 2

interface ProfileMenuProps {
  user: SessionUser
  branches: AccessibleBranch[]
  selectedBranchId: string | null
  onSelectBranch: (branchId: string) => void
  onOpenSecurity: () => void
  onLogout: () => void
}

/** Avatar button with the signed-in person, their organization, branch switching and sign-out. */
export function ProfileMenu({ user, branches, selectedBranchId, onSelectBranch, onOpenSecurity, onLogout }: ProfileMenuProps): React.JSX.Element {
  const { open, setOpen, ref } = usePopover()
  const [branchesOpen, setBranchesOpen] = useState(false)
  const [branchSearch, setBranchSearch] = useState('')
  const collapsible = branches.length > FLAT_BRANCH_LIMIT
  const current = branches.find(branch => branch.id === selectedBranchId) ?? null
  const visibleBranches = useMemo(() => {
    const term = branchSearch.trim().toLocaleLowerCase('tr-TR')
    return term ? branches.filter(branch => `${branch.code} ${branch.name}`.toLocaleLowerCase('tr-TR').includes(term)) : branches
  }, [branches, branchSearch])
  const organization = user.accountType === 'ORGANIZATION'
    ? [user.organizationName, user.organizationCode].filter(Boolean).join(' · ') : 'Platform yönetimi'
  const roles = user.roles.map(role => roleLabels[role]).join(' · ')
  return (
    <div className="topbar-menu" ref={ref}>
      <button type="button" className="avatar-button" aria-haspopup="menu" aria-expanded={open} aria-controls="profile-menu"
        aria-label={`Profil menüsü: ${user.firstName} ${user.lastName}`} onClick={() => setOpen(value => !value)}>
        {initialsOf(user.firstName, user.lastName)}
      </button>
      {open && <div className="menu-panel profile-panel" id="profile-menu" role="menu">
        <div className="profile-summary">
          <span className="avatar-large" aria-hidden="true">{initialsOf(user.firstName, user.lastName)}</span>
          <div>
            <strong>{user.firstName} {user.lastName}</strong>
            {organization && <span>{organization}</span>}
            <span>{roles}</span>
          </div>
        </div>
        {user.accountType === 'ORGANIZATION' && branches.length > 0 && <div className="menu-group" role="group" aria-label="Çalışma şubesi">
          <p className="menu-caption">Çalışma şubesi{branches.length === 1 && <span className="menu-caption-note"> · tek şube</span>}{collapsible && <span className="menu-caption-note"> · {branches.length} şube</span>}</p>
          {collapsible && <button type="button" className="menu-item branch-toggle" aria-expanded={branchesOpen} aria-controls="branch-list" onClick={() => setBranchesOpen(value => !value)}>
            <span>{current ? `${current.code} · ${current.name}` : 'Şube seçin'}</span><span aria-hidden="true" className={`branch-chevron${branchesOpen ? ' open' : ''}`}>⌄</span>
          </button>}
          {(!collapsible || branchesOpen) && <div id="branch-list" className={collapsible ? 'branch-list scrollable' : 'branch-list'}>
            {collapsible && <input type="search" className="branch-search" autoFocus value={branchSearch} placeholder="Şube ara" aria-label="Şube ara" onChange={event => setBranchSearch(event.target.value)} />}
            {visibleBranches.length === 0 && <p className="menu-empty">Eşleşen şube yok.</p>}
            {visibleBranches.map(branch => <button key={branch.id} type="button" role="menuitemradio" aria-checked={branch.id === selectedBranchId}
              className={`menu-item${branch.id === selectedBranchId ? ' selected' : ''}`}
              onClick={() => { setOpen(false); setBranchesOpen(false); setBranchSearch(''); if (branch.id !== selectedBranchId) onSelectBranch(branch.id) }}>
              <span>{branch.code} · {branch.name}</span>{branch.id === selectedBranchId && <span aria-hidden="true">✓</span>}
            </button>)}
          </div>}
        </div>}
        <button type="button" role="menuitem" className="menu-item" onClick={() => { setOpen(false); onOpenSecurity() }}>Şifre değiştir</button>
        <button type="button" role="menuitem" className="menu-item danger" onClick={() => { setOpen(false); onLogout() }}>Çıkış yap</button>
      </div>}
    </div>
  )
}
