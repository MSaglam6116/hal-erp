import { useEffect, useId, useRef } from 'react'

export function PlatformDialog({ title, children, busy = false, onClose, onSubmit, submitLabel = 'Kaydet' }: {
  title: string; children: React.ReactNode; busy?: boolean; onClose: () => void
  onSubmit?: () => void; submitLabel?: string
}): React.JSX.Element {
  const ref = useRef<HTMLDialogElement>(null)
  const titleId = useId()
  useEffect(() => { const element = ref.current; const opener = document.activeElement; element?.showModal(); return () => { element?.close(); if (opener instanceof HTMLElement && opener.isConnected) opener.focus() } }, [])
  return <dialog ref={ref} className="platform-dialog" role="dialog" aria-modal="true" aria-labelledby={titleId} onCancel={event => { event.preventDefault(); if (!busy) onClose() }}>
    <form onSubmit={event => { event.preventDefault(); if (!busy) onSubmit?.() }}>
      <header><h2 id={titleId}>{title}</h2><button type="button" className="secondary-button" disabled={busy} onClick={onClose} aria-label="Kapat">×</button></header>
      <fieldset disabled={busy} className="platform-dialog-body">{children}</fieldset>
      <footer className="dialog-actions"><button type="button" className="secondary-button" disabled={busy} onClick={onClose}>Kapat</button>{onSubmit && <button type="submit" className="primary-button compact" disabled={busy}>{busy ? 'İşleniyor…' : submitLabel}</button>}</footer>
    </form>
  </dialog>
}
