import { useMemo, useState } from 'react'
import { RefreshButton } from '../../shared/RefreshButton'
import { DayNotes } from './DayNotes'
import { MonthGrid } from './MonthGrid'
import { MONTH_NAMES, WEEKDAY_SHORT, addDays, addMonths, dateKey, longDayLabel, monthGrid, sameDay, startOfDay, weekDays } from './calendarMath'
import { useRangeReminders } from './useRangeReminders'

type View = 'day' | 'week' | 'month'
const VIEWS: { key: View; label: string }[] = [{ key: 'day', label: 'Gün' }, { key: 'week', label: 'Hafta' }, { key: 'month', label: 'Ay' }]

/** Planner: notes of the signed-in user on a day, week or month view. */
export function CalendarPage(): React.JSX.Element {
  const [view, setView] = useState<View>('month')
  const [selected, setSelected] = useState<Date>(() => startOfDay(new Date()))
  const [focusSignal, setFocusSignal] = useState(0)

  const range = useMemo(() => {
    if (view === 'day') return { first: selected, last: selected }
    if (view === 'week') { const days = weekDays(selected); return { first: days[0], last: days[6] } }
    const grid = monthGrid(selected.getFullYear(), selected.getMonth())
    return { first: grid[0][0], last: grid[grid.length - 1][6] }
  }, [view, selected])
  const { byDay, loading, error, reload } = useRangeReminders(range.first, range.last)

  function step(direction: -1 | 1): void {
    setSelected(current => view === 'month' ? addMonths(current, direction) : addDays(current, direction * (view === 'week' ? 7 : 1)))
  }
  const title = view === 'day' ? longDayLabel(selected)
    : view === 'week' ? `${range.first.getDate()} ${MONTH_NAMES[range.first.getMonth()]} – ${range.last.getDate()} ${MONTH_NAMES[range.last.getMonth()]} ${range.last.getFullYear()}`
    : `${MONTH_NAMES[selected.getMonth()]} ${selected.getFullYear()}`
  const notesOf = (day: Date) => byDay.get(dateKey(day)) ?? []

  return (
    <div className="feature-page calendar-page">
      <header className="page-header">
        <div className="title-row"><h1>Takvim</h1><RefreshButton onClick={reload} loading={loading} /></div>
<div className="toolbar-actions">
          <div className="view-switch" role="tablist" aria-label="Görünüm">
            {VIEWS.map(item => <button key={item.key} type="button" role="tab" aria-selected={view === item.key} className={view === item.key ? 'on' : ''} onClick={() => setView(item.key)}>{item.label}</button>)}
          </div>
        </div>
      </header>

      <div className="calendar-bar">
        <div className="calendar-nav">
          <button type="button" className="row-icon" aria-label="Önceki" onClick={() => step(-1)}>‹</button>
          <strong aria-live="polite">{title}</strong>
          <button type="button" className="row-icon" aria-label="Sonraki" onClick={() => step(1)}>›</button>
        </div>
        <button type="button" className="secondary-button" onClick={() => setSelected(startOfDay(new Date()))}>Bugün</button>
      </div>
      {error && <div className="page-error" role="alert">Notlar yüklenemedi. Yenile simgesiyle tekrar deneyin.</div>}

      {view === 'month' && <div className="calendar-split">
        <div className="dashboard-panel calendar-main"><MonthGrid large year={selected.getFullYear()} month={selected.getMonth()} selected={selected} byDay={byDay} onSelect={setSelected} /></div>
        <div className="dashboard-panel"><DayNotes day={selected} items={notesOf(selected)} onChanged={reload} /></div>
      </div>}

      {view === 'week' && <div className="week-grid">
        {weekDays(selected).map((day, index) => {
          const notes = notesOf(day)
          const open = (): void => { setSelected(day); setFocusSignal(value => value + 1) }
          return <section key={dateKey(day)} className={`week-day clickable${sameDay(day, new Date()) ? ' today' : ''}${sameDay(day, selected) ? ' selected' : ''}`} aria-label={`${longDayLabel(day)}. Not eklemek için tıklayın, gün görünümü için çift tıklayın.`}
            onClick={open} onDoubleClick={() => { setSelected(day); setView('day') }}>
            <button type="button" className="week-day-head" aria-pressed={sameDay(day, selected)} onClick={event => { event.stopPropagation(); open() }}>
              <span>{WEEKDAY_SHORT[index]}</span><strong>{day.getDate()}</strong>
            </button>
            {notes.length === 0 ? <p className="week-empty">—</p>
              : <ul>{notes.map(note => <li key={note.id} className={note.status === 'COMPLETED' ? 'done' : note.overdue ? 'overdue' : undefined}><span>{new Date(note.dueAt).toTimeString().slice(0, 5)}</span> {note.title}</li>)}</ul>}
            <button type="button" className="week-add" onClick={event => { event.stopPropagation(); open() }}>+ Not ekle</button>
          </section>
        })}
      </div>}
      {view === 'week' && <div className="dashboard-panel week-notes"><DayNotes day={selected} items={notesOf(selected)} onChanged={reload} focusSignal={focusSignal} /></div>}

      {view === 'day' && <div className="dashboard-panel calendar-day"><DayNotes day={selected} items={notesOf(selected)} onChanged={reload} /></div>}
    </div>
  )
}
