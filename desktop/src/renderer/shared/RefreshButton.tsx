import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react'

interface RefreshButtonProps {
  onClick: () => void
  loading?: boolean
  label?: string
  /** Time of the last successful load; when omitted it is taken from the moment `loading` turns off. */
  updatedAt?: Date | null
  /** Keep the icon where it is (for a section inside a page) instead of handing it to the top bar. */
  inline?: boolean
}

interface Entry { id: symbol; run: () => void; loading: boolean; label: string; updatedAt: number | null }
interface Registry { entry: Entry | null; upsert: (entry: Entry) => void; remove: (id: symbol) => void }

const RefreshContext = createContext<Registry | null>(null)

/** Lets the page's refresh action live in the top bar: pages register it, the bar shows one icon for the current page. */
export function PageRefreshProvider({ children }: { children: React.ReactNode }): React.JSX.Element {
  const [entries, setEntries] = useState<Entry[]>([])
  const upsert = useCallback((entry: Entry): void => {
    setEntries(current => current.some(item => item.id === entry.id) ? current.map(item => item.id === entry.id ? entry : item) : [...current, entry])
  }, [])
  const remove = useCallback((id: symbol): void => { setEntries(current => current.filter(item => item.id !== id)) }, [])
  const value = useMemo<Registry>(() => ({ entry: entries[entries.length - 1] ?? null, upsert, remove }), [entries, upsert, remove])
  return <RefreshContext.Provider value={value}>{children}</RefreshContext.Provider>
}

function clock(time: number): string { return new Date(time).toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' }) }

/** "Son güncelleme 23:24", shown in the top bar next to the icons so it never sits on top of page content. */
export function TopbarUpdated(): React.JSX.Element | null {
  const updatedAt = useContext(RefreshContext)?.entry?.updatedAt ?? null
  return updatedAt === null ? null : <span className="topbar-updated">Son güncelleme {clock(updatedAt)}</span>
}

/** The single refresh icon shown in the top bar; hidden on pages with nothing to refresh. */
export function TopbarRefresh(): React.JSX.Element | null {
  const registry = useContext(RefreshContext)
  const entry = registry?.entry
  if (!entry) return null
  const stamp = entry.updatedAt === null ? '' : ` · Son güncelleme ${clock(entry.updatedAt)}`
  return <RefreshIcon onClick={entry.run} loading={entry.loading} label={`${entry.label}${stamp}`} className="icon-round topbar-refresh" />
}

/**
 * Page refresh control. Inside the app shell it renders nothing in place and appears once in the top bar;
 * with `inline` (or outside the shell) it is an ordinary icon button.
 */
export function RefreshButton({ onClick, loading = false, label = 'Yenile', updatedAt, inline = false }: RefreshButtonProps): React.JSX.Element | null {
  const registry = useContext(RefreshContext)
  const handler = useRef(onClick)
  handler.current = onClick
  const id = useRef(Symbol('refresh')).current
  const upsert = registry?.upsert
  const remove = registry?.remove
  const hosted = !inline && upsert !== undefined
  const [finishedAt, setFinishedAt] = useState<number | null>(null)
  const wasLoading = useRef(false)
  useEffect(() => {
    if (wasLoading.current && !loading) setFinishedAt(Date.now())
    wasLoading.current = loading
  }, [loading])
  const shownAt = updatedAt ? updatedAt.getTime() : finishedAt
  useEffect(() => {
    if (!hosted || !upsert) return
    upsert({ id, run: () => handler.current(), loading, label, updatedAt: shownAt })
  }, [hosted, upsert, id, loading, label, shownAt])
  useEffect(() => () => { remove?.(id) }, [remove, id])
  if (hosted) return null
  return <RefreshIcon onClick={onClick} loading={loading} label={label} className="refresh-button" />
}

function RefreshIcon({ onClick, loading, label, className }: { onClick: () => void; loading: boolean; label: string; className: string }): React.JSX.Element {
  return (
    <button type="button" className={`${className}${loading ? ' spinning' : ''}`} aria-label={label} title={label} disabled={loading} onClick={onClick}>
      <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
        <path d="M20 12a8 8 0 1 1-2.6-5.9" /><path d="M20 4v5h-5" />
      </svg>
    </button>
  )
}
