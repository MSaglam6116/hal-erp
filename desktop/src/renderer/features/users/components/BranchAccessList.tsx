import type { AccessibleBranch } from '../../../auth/types'

export function BranchAccessList({ branches, compact = false }: { branches: AccessibleBranch[]; compact?: boolean }): React.JSX.Element {
  if (!branches.length) return <span className="muted">Şube ataması yok</span>
  const visible = compact ? branches.slice(0, 2) : branches
  const remaining = branches.length - visible.length
  return <div className={`access-chips${compact ? ' compact-chips' : ''}`}>{visible.map(branch =>
    <span className="access-chip" key={branch.id} title={`${branch.code} · ${branch.name}`}>{branch.code} · {branch.name}</span>)}
    {remaining > 0 && <span className="access-chip access-chip-more"
      title={branches.slice(visible.length).map(branch => `${branch.code} · ${branch.name}`).join('\n')}
      aria-label={`${remaining} ek şube: ${branches.slice(visible.length).map(branch => branch.name).join(', ')}`}>
      +{remaining} şube
    </span>}
  </div>
}
