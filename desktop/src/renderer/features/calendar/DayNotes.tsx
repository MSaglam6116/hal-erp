import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { useAuth } from '../../auth/AuthContext'
import { ApiClientError } from '../../api/client'
import { useNotify } from '../../shared/notifications'
import { operationalApi } from '../operational/api'
import type { Reminder } from '../operational/types'
import { dueInstant, longDayLabel, timeLabel } from './calendarMath'

interface DayNotesProps {
  day: Date
  items: Reminder[]
  /** Called after a note was added, completed or removed so the surrounding views reload. */
  onChanged: () => void
  compact?: boolean
  /** Changing this number moves the cursor into the note field (used by the week view's "+ Not" buttons). */
  focusSignal?: number
}

/** The notes of one day with a quick way to add another; notes are the user's own reminders. */
export function DayNotes({ day, items, onChanged, compact = false, focusSignal = 0 }: DayNotesProps): React.JSX.Element {
  const { currentUser } = useAuth()
  const notify = useNotify()
  const [title, setTitle] = useState('')
  const [time, setTime] = useState('09:00')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const noteField = useRef<HTMLInputElement>(null)
  useEffect(() => { if (focusSignal > 0) noteField.current?.focus() }, [focusSignal])

  async function add(event: FormEvent): Promise<void> {
    event.preventDefault()
    const text = title.trim()
    if (!text) { setError('Not metnini yazın.'); return }
    if (!currentUser || busy) return
    setBusy(true); setError(null)
    try {
      await operationalApi.createReminder({
        title: text, description: '', dueAt: dueInstant(day, time), priority: 'NORMAL',
        assignedToUserId: currentUser.id, entityType: null, entityId: null
      })
      setTitle(''); notify.success('Not eklendi.'); onChanged()
    } catch (caught) {
      setError(caught instanceof ApiClientError ? caught.details.message : 'Not eklenemedi. Lütfen tekrar deneyin.')
    } finally { setBusy(false) }
  }

  async function act(action: 'complete' | 'cancel', item: Reminder): Promise<void> {
    try {
      if (action === 'complete') await operationalApi.complete(item.id); else await operationalApi.cancel(item.id)
      onChanged()
    } catch { notify.error(action === 'complete' ? 'Not tamamlanamadı.' : 'Not kaldırılamadı.') }
  }

  return (
    <section className={`day-notes${compact ? ' compact' : ''}`} aria-label={`${longDayLabel(day)} notları`}>
      <h3>{longDayLabel(day)}</h3>
      {items.length === 0
        ? <p className="day-notes-empty">Bu gün için not yok.</p>
        : <ul className="day-notes-list">{items.map(item => {
          const done = item.status === 'COMPLETED'
          return <li key={item.id} className={done ? 'done' : item.overdue ? 'overdue' : undefined}>
            <label className="note-check"><input type="checkbox" checked={done} disabled={done || !item.editable} onChange={() => void act('complete', item)} />
              <span className="sr-only">Yapıldı olarak işaretle</span></label>
            <span className="note-time">{timeLabel(item.dueAt)}</span>
            <span className="note-title">{item.title}{item.description && <small>{item.description}</small>}</span>
            {item.editable && !done && <button type="button" className="note-remove" aria-label={`${item.title} notunu kaldır`} title="Kaldır" onClick={() => void act('cancel', item)}>×</button>}
          </li>
        })}</ul>}
      <form className="day-notes-form" onSubmit={event => void add(event)}>
        <input type="time" value={time} aria-label="Saat" onChange={event => setTime(event.target.value)} />
        <input ref={noteField} type="text" value={title} maxLength={150} placeholder="Bu güne not ekle" aria-label="Not"
          onChange={event => { setTitle(event.target.value); if (error) setError(null) }} />
        <button type="submit" className="primary-button compact" disabled={busy}>Ekle</button>
      </form>
      {error && <p className="field-error" role="alert">{error}</p>}
    </section>
  )
}
