import { useEffect, useRef } from 'react'

interface ConfirmDialogProps {
  title: string
  children: React.ReactNode
  confirmLabel: string
  busyLabel?: string
  danger?: boolean
  busy: boolean
  onConfirm: () => void
  onClose: () => void
}

export function ConfirmDialog({ title, children, confirmLabel, busyLabel, danger = false, busy, onConfirm, onClose }: ConfirmDialogProps): React.JSX.Element {
  const confirmRef = useRef<HTMLButtonElement>(null)

  useEffect(() => {
    confirmRef.current?.focus()
    const closeOnEscape = (event: KeyboardEvent): void => {
      if (event.key === 'Escape' && !busy) onClose()
    }
    window.addEventListener('keydown', closeOnEscape)
    return () => window.removeEventListener('keydown', closeOnEscape)
  }, [busy, onClose])

  return (
    <div className="modal-backdrop" role="presentation" onMouseDown={event => {
      if (event.target === event.currentTarget && !busy) onClose()
    }}>
      <section className="confirm-dialog" role="dialog" aria-modal="true" aria-labelledby="confirm-title">
        <h2 id="confirm-title">{title}</h2>
        <div className="confirm-copy">{children}</div>
        <div className="dialog-actions">
          <button className="secondary-button" type="button" disabled={busy} onClick={onClose}>Vazgeç</button>
          <button ref={confirmRef} className={danger ? 'danger-button' : 'primary-button compact'} type="button"
            disabled={busy} onClick={onConfirm}>{busy ? (busyLabel ?? 'İşleniyor…') : confirmLabel}</button>
        </div>
      </section>
    </div>
  )
}
