import { useEffect, useRef } from 'react'

interface ConfirmDialogProps {
  title: string
  children: React.ReactNode
  confirmLabel: string
  cancelLabel?: string
  busyLabel?: string
  danger?: boolean
  busy: boolean
  onConfirm: () => void
  onClose: () => void
}

export function ConfirmDialog({ title, children, confirmLabel, cancelLabel = 'Vazgeç', busyLabel, danger = false, busy, onConfirm, onClose }: ConfirmDialogProps): React.JSX.Element {
  const confirmRef = useRef<HTMLButtonElement>(null)
  const cancelRef = useRef<HTMLButtonElement>(null)
  const dialogRef = useRef<HTMLElement>(null)
  const onCloseRef = useRef(onClose); onCloseRef.current = onClose
  const busyRef = useRef(busy); busyRef.current = busy

  useEffect(() => {
    const opener = document.activeElement instanceof HTMLElement ? document.activeElement : null
    ;(danger ? cancelRef.current : confirmRef.current)?.focus()
    const closeOnEscape = (event: KeyboardEvent): void => {
      if (event.key === 'Escape' && !busyRef.current) { onCloseRef.current(); return }
      if (event.key !== 'Tab' || !dialogRef.current) return
      // Keep keyboard focus inside the dialog while it is open.
      const focusable = Array.from(dialogRef.current.querySelectorAll<HTMLElement>(
        'button:not(:disabled), input:not(:disabled), select:not(:disabled), textarea:not(:disabled), a[href], [tabindex]:not([tabindex="-1"])'))
      if (focusable.length === 0) return
      const first = focusable[0], last = focusable[focusable.length - 1]
      if (!dialogRef.current.contains(document.activeElement)) { event.preventDefault(); first.focus() }
      else if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus() }
      else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus() }
    }
    window.addEventListener('keydown', closeOnEscape)
    return () => { window.removeEventListener('keydown', closeOnEscape); if (opener?.isConnected) opener.focus() }
  }, [danger])

  return (
    <div className="modal-backdrop" role="presentation" onMouseDown={event => {
      if (event.target === event.currentTarget && !busy) onClose()
    }}>
      <section ref={dialogRef} className="confirm-dialog" data-tone={danger ? 'danger' : 'confirmation'} role="dialog" aria-modal="true" aria-labelledby="confirm-title" aria-busy={busy}>
        <h2 id="confirm-title">{title}</h2>
        <div className="confirm-copy">{children}</div>
        <div className="dialog-actions">
          <button ref={cancelRef} className="secondary-button" type="button" disabled={busy} onClick={onClose}>{cancelLabel}</button>
          <button ref={confirmRef} className={danger ? 'danger-button' : 'primary-button compact'} type="button"
            disabled={busy} onClick={onConfirm}>{busy ? (busyLabel ?? 'İşleniyor…') : confirmLabel}</button>
        </div>
      </section>
    </div>
  )
}
