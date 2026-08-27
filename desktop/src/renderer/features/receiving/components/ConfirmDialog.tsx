import { useEffect } from 'react'

interface ConfirmDialogProps {
  title: string
  confirmLabel: string
  danger?: boolean
  busy?: boolean
  children: React.ReactNode
  onConfirm: () => void
  onClose: () => void
}

export function ConfirmDialog(props: ConfirmDialogProps): React.JSX.Element {
  useEffect(() => {
    const closeOnEscape = (event: KeyboardEvent): void => {
      if (event.key === 'Escape' && !props.busy) props.onClose()
    }
    window.addEventListener('keydown', closeOnEscape)
    return () => window.removeEventListener('keydown', closeOnEscape)
  }, [props])

  return (
    <div className="modal-backdrop" role="presentation" onMouseDown={event => {
      if (event.currentTarget === event.target && !props.busy) props.onClose()
    }}>
      <section className="confirm-dialog" role="dialog" aria-modal="true" aria-labelledby="confirm-title">
        <h2 id="confirm-title">{props.title}</h2>
        <div className="confirm-copy">{props.children}</div>
        <div className="dialog-actions">
          <button type="button" className="secondary-button" onClick={props.onClose} disabled={props.busy}>Vazgeç</button>
          <button type="button" autoFocus className={props.danger ? 'danger-button' : 'primary-button compact'}
            onClick={props.onConfirm} disabled={props.busy}>
            {props.busy ? 'İşleniyor…' : props.confirmLabel}
          </button>
        </div>
      </section>
    </div>
  )
}
