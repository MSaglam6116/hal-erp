import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { DayNotes } from '../features/calendar/DayNotes'
import { MonthGrid } from '../features/calendar/MonthGrid'
import { MONTH_NAMES, addMonths, dateKey, monthGrid, startOfDay } from '../features/calendar/calendarMath'
import { useRangeReminders } from '../features/calendar/useRangeReminders'
import { usePopover } from '../shared/usePopover'

/** Calendar icon in the top bar: pick a day, read and add that day's notes. */
export function CalendarMenu(): React.JSX.Element {
  const { open, setOpen, ref } = usePopover()
  const [selected, setSelected] = useState<Date>(() => startOfDay(new Date()))
  const range = useMemo(() => {
    const grid = monthGrid(selected.getFullYear(), selected.getMonth())
    return { first: grid[0][0], last: grid[grid.length - 1][6] }
  }, [selected])
  const { byDay, reload } = useRangeReminders(range.first, range.last, open)

  return (
    <div className="topbar-menu" ref={ref}>
      <button type="button" className="icon-round" aria-haspopup="dialog" aria-expanded={open} aria-controls="calendar-panel" aria-label="Takvim"
        onClick={() => setOpen(value => !value)}>
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <rect x="3.5" y="5" width="17" height="15" rx="2" /><path d="M3.5 10h17" /><path d="M8 3v4" /><path d="M16 3v4" />
        </svg>
      </button>
      {open && <div className="menu-panel calendar-panel" id="calendar-panel" role="dialog" aria-label="Takvim">
        <div className="calendar-panel-head">
          <button type="button" className="row-icon" aria-label="Önceki ay" onClick={() => setSelected(current => addMonths(current, -1))}>‹</button>
          <strong>{MONTH_NAMES[selected.getMonth()]} {selected.getFullYear()}</strong>
          <button type="button" className="row-icon" aria-label="Sonraki ay" onClick={() => setSelected(current => addMonths(current, 1))}>›</button>
        </div>
        <MonthGrid year={selected.getFullYear()} month={selected.getMonth()} selected={selected} byDay={byDay} onSelect={setSelected} />
        <DayNotes compact day={selected} items={byDay.get(dateKey(selected)) ?? []} onChanged={reload} />
        <div className="calendar-panel-foot"><Link to="/app/calendar" onClick={() => setOpen(false)}>Haftalık ve aylık planı aç</Link></div>
      </div>}
    </div>
  )
}
