import type { Reminder } from '../operational/types'
import { WEEKDAY_SHORT, dateKey, monthGrid, sameDay } from './calendarMath'

interface MonthGridProps {
  year: number
  month: number
  selected: Date
  byDay: Map<string, Reminder[]>
  onSelect: (day: Date) => void
  /** Large cells show note titles; small cells only a dot. */
  large?: boolean
}

export function MonthGrid({ year, month, selected, byDay, onSelect, large = false }: MonthGridProps): React.JSX.Element {
  const today = new Date()
  return (
    <div className={`month-grid${large ? ' large' : ''}`} role="grid" aria-label="Ay takvimi">
      <div className="month-grid-head" role="row">{WEEKDAY_SHORT.map(name => <span key={name} role="columnheader">{name}</span>)}</div>
      {monthGrid(year, month).map(week => <div className="month-grid-week" role="row" key={dateKey(week[0])}>
        {week.map(day => {
          const notes = byDay.get(dateKey(day)) ?? []
          const open = notes.filter(note => note.status === 'OPEN')
          const classes = ['month-cell', day.getMonth() !== month ? 'outside' : '', sameDay(day, today) ? 'today' : '', sameDay(day, selected) ? 'selected' : ''].filter(Boolean).join(' ')
          return <button type="button" role="gridcell" key={dateKey(day)} className={classes} aria-selected={sameDay(day, selected)}
            aria-label={`${day.getDate()} ${notes.length ? `, ${notes.length} not` : ''}`} onClick={() => onSelect(day)}>
            <span className="month-cell-number">{day.getDate()}</span>
            {large
              ? <span className="month-cell-notes">{notes.slice(0, 3).map(note => <span key={note.id} className={`month-note${note.status === 'COMPLETED' ? ' done' : note.overdue ? ' overdue' : ''}`}>{note.title}</span>)}
                {notes.length > 3 && <span className="month-more">+{notes.length - 3} daha</span>}</span>
              : notes.length > 0 && <span className={`month-dot${open.length === 0 ? ' done' : ''}`} aria-hidden="true" />}
          </button>
        })}
      </div>)}
    </div>
  )
}
