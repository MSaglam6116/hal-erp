import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { operationalApi } from '../features/operational/api'
import type { NotificationRow } from '../features/operational/types'
import { formatDateTime } from '../shared/format'
import { usePopover } from '../shared/usePopover'

const REFRESH_MS = 120_000
const PREVIEW_SIZE = 5
const severityLabel: Record<NotificationRow['severity'], string> = { CRITICAL: 'Kritik', WARNING: 'Uyarı', INFO: 'Bilgi' }

export function badgeText(count: number): string { return count > 99 ? '99+' : String(count) }

/** Bell with the number of open operational notifications and a preview of the most important ones. */
export function NotificationBell(): React.JSX.Element {
  const { open, setOpen, ref } = usePopover()
  const [rows, setRows] = useState<NotificationRow[]>([])
  const [notificationTotal, setNotificationTotal] = useState(0)
  const [dueToday, setDueToday] = useState(0)
  const [failed, setFailed] = useState(false)

  const load = useCallback(async (): Promise<void> => {
    try {
      const [page, reminders] = await Promise.all([
        operationalApi.notifications(`page=0&size=${PREVIEW_SIZE}`),
        operationalApi.summary().catch(() => null)
      ])
      setRows(page.content); setNotificationTotal(page.totalElements); setDueToday(reminders?.dueToday ?? 0); setFailed(false)
    } catch { setFailed(true) }
  }, [])

  useEffect(() => {
    void load()
    const timer = window.setInterval(() => void load(), REFRESH_MS)
    return () => window.clearInterval(timer)
  }, [load])
  useEffect(() => { if (open) void load() }, [open, load])

  const total = notificationTotal + dueToday
  return (
    <div className="topbar-menu" ref={ref}>
      <button type="button" className="icon-round" aria-haspopup="dialog" aria-expanded={open} aria-controls="notification-panel"
        aria-label={total > 0 ? `Bildirimler, ${total} açık bildirim` : 'Bildirimler'} onClick={() => setOpen(value => !value)}>
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M6 9a6 6 0 1 1 12 0c0 6 2.5 7.5 2.5 7.5h-17S6 15 6 9Z" /><path d="M10 20a2 2 0 0 0 4 0" />
        </svg>
        {total > 0 && <span className="icon-badge" aria-hidden="true">{badgeText(total)}</span>}
      </button>
      {open && <div className="menu-panel notification-panel" id="notification-panel" role="dialog" aria-label="Bildirimler">
        <div className="notification-head"><strong>Bildirimler</strong><Link to="/app/notifications" onClick={() => setOpen(false)}>Tümünü gör</Link></div>
        {dueToday > 0 && <Link className="notification-today" to="/app/reminders" onClick={() => setOpen(false)}>Bugün vadesi gelen <strong>{dueToday}</strong> hatırlatma var</Link>}
        {failed ? <p className="menu-empty">Bildirimler yüklenemedi.</p>
          : rows.length === 0 && dueToday === 0 ? <p className="menu-empty">Açık bildirim yok.</p>
          : <ul className="notification-list">{rows.map(row => <li key={`${row.category}-${row.sourceId}`}>
            <Link to="/app/notifications" onClick={() => setOpen(false)}>
              <span className={`severity-dot ${row.severity.toLowerCase()}`} aria-hidden="true" />
              <span><strong>{row.title}</strong><small>{severityLabel[row.severity]} · {row.message}</small><small>{formatDateTime(row.occurredAt)}</small></span>
            </Link>
          </li>)}</ul>}
      </div>}
    </div>
  )
}
