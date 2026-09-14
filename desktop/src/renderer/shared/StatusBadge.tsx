export type StatusTone = 'draft' | 'completed' | 'active' | 'inactive' | 'approved' | 'pending' | 'cancelled' | 'reversed' | 'warning' | 'danger' | 'info'

interface StatusBadgeProps {
  children: React.ReactNode
  tone: StatusTone
}

export function StatusBadge({ children, tone }: StatusBadgeProps): React.JSX.Element {
  return <span className={`status-badge status-${tone}`}>{children}</span>
}
