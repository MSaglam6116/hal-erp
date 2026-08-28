import type { AccessibleBranch } from '../../../auth/types'

export function BranchAccessList({ branches, compact = false }: { branches: AccessibleBranch[]; compact?: boolean }): React.JSX.Element {
  if (!branches.length) return <span className="muted">Şube ataması yok</span>
  return <div className={`access-chips${compact ? ' compact-chips' : ''}`}>{branches.map(branch =>
    <span className="access-chip" key={branch.id}>{branch.code} · {branch.name}</span>)}</div>
}
