import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react'

export type NotificationKind = 'success' | 'error' | 'warning' | 'info'

interface Toast { id: number; kind: NotificationKind; message: string }

interface Notifier {
  success: (message: string) => void
  error: (message: string) => void
  warning: (message: string) => void
  info: (message: string) => void
}

const MAX_VISIBLE = 3
/** Success and information fade on their own; warnings linger; errors stay until dismissed. */
const LIFETIME_MS: Record<NotificationKind, number | null> = { success: 4000, info: 5000, warning: 8000, error: null }
const LABEL: Record<NotificationKind, string> = { success: 'Başarılı', error: 'Hata', warning: 'Uyarı', info: 'Bilgi' }

const NotificationContext = createContext<Notifier | null>(null)

export function NotificationProvider({ children }: { children: React.ReactNode }): React.JSX.Element {
  const [toasts, setToasts] = useState<Toast[]>([])
  const nextId = useRef(1)
  const timers = useRef(new Map<number, ReturnType<typeof setTimeout>>())

  const visible = useRef<Toast[]>([])
  const publish = (next: Toast[]): void => { visible.current = next; setToasts(next) }

  const dismiss = useCallback((id: number): void => {
    const timer = timers.current.get(id)
    if (timer) clearTimeout(timer)
    timers.current.delete(id)
    publish(visible.current.filter(toast => toast.id !== id))
  }, [])

  const push = useCallback((kind: NotificationKind, message: string): void => {
    const text = message.trim()
    if (!text) return
    // The same message twice in a row is one notification, not two.
    if (visible.current.some(toast => toast.kind === kind && toast.message === text)) return
    const id = nextId.current++
    const lifetime = LIFETIME_MS[kind]
    if (lifetime) timers.current.set(id, setTimeout(() => dismiss(id), lifetime))
    const next = [...visible.current, { id, kind, message: text }]
    next.slice(0, Math.max(0, next.length - MAX_VISIBLE)).forEach(old => {
      const timer = timers.current.get(old.id)
      if (timer) clearTimeout(timer)
      timers.current.delete(old.id)
    })
    publish(next.slice(-MAX_VISIBLE))
  }, [dismiss])

  useEffect(() => () => { timers.current.forEach(clearTimeout); timers.current.clear() }, [])

  const notifier = useMemo<Notifier>(() => ({
    success: message => push('success', message),
    error: message => push('error', message),
    warning: message => push('warning', message),
    info: message => push('info', message)
  }), [push])

  return (
    <NotificationContext.Provider value={notifier}>
      {children}
      <div className="toast-region" role="region" aria-label="Bildirimler">
        {toasts.map(toast => (
          <div key={toast.id} className={`toast toast-${toast.kind}`} role={toast.kind === 'error' || toast.kind === 'warning' ? 'alert' : 'status'}>
            <span className="toast-kind">{LABEL[toast.kind]}</span>
            <span className="toast-message">{toast.message}</span>
            <button type="button" className="toast-close" aria-label="Bildirimi kapat" onClick={() => dismiss(toast.id)}>×</button>
          </div>
        ))}
      </div>
    </NotificationContext.Provider>
  )
}

export function useNotify(): Notifier {
  const context = useContext(NotificationContext)
  if (!context) throw new Error('useNotify must be used within NotificationProvider')
  return context
}
