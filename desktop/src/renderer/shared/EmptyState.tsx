interface EmptyStateProps {
  title: string
  description?: string
  action?: React.ReactNode
  compact?: boolean
}

export function EmptyState({ title, description, action, compact = false }: EmptyStateProps): React.JSX.Element {
  return (
    <div className={`empty-state${compact ? ' compact-empty' : ''}`}>
      <strong>{title}</strong>
      {description && <p>{description}</p>}
      {action && <div className="empty-state-action">{action}</div>}
    </div>
  )
}
