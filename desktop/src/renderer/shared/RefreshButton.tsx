interface RefreshButtonProps {
  onClick: () => void
  loading?: boolean
  label?: string
}

/** Icon-only refresh control; spins while loading and keeps an accessible name. */
export function RefreshButton({ onClick, loading = false, label = 'Yenile' }: RefreshButtonProps): React.JSX.Element {
  return (
    <button type="button" className={`refresh-button${loading ? ' spinning' : ''}`} aria-label={label} title={label}
      disabled={loading} onClick={onClick}>
      <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
        <path d="M20 12a8 8 0 1 1-2.6-5.9" /><path d="M20 4v5h-5" />
      </svg>
    </button>
  )
}
