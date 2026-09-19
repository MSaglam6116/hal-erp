import { usePopover } from './usePopover'

/** "⋯" button that tucks rarely used page actions (print, reminder, ...) into a small panel. */
export function MoreMenu({ children, label = 'Diğer işlemler' }: { children: React.ReactNode; label?: string }): React.JSX.Element {
  const { open, setOpen, ref } = usePopover()
  return (
    <div className="more-menu" ref={ref}>
      <button type="button" className="more-menu-button" aria-haspopup="menu" aria-expanded={open} aria-label={label} title={label} onClick={() => setOpen(value => !value)}>
        <svg viewBox="0 0 24 24" width="18" height="18" fill="currentColor" aria-hidden="true"><circle cx="5" cy="12" r="1.7" /><circle cx="12" cy="12" r="1.7" /><circle cx="19" cy="12" r="1.7" /></svg>
      </button>
      {open && <div className="more-menu-panel" role="menu" onClick={() => setOpen(false)}>{children}</div>}
    </div>
  )
}
