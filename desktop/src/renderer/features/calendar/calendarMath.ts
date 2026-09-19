/** Date helpers for the planner. Everything works on the user's local calendar days, Monday first. */

export const MONTH_NAMES = ['Ocak', 'Şubat', 'Mart', 'Nisan', 'Mayıs', 'Haziran', 'Temmuz', 'Ağustos', 'Eylül', 'Ekim', 'Kasım', 'Aralık']
export const WEEKDAY_SHORT = ['Pzt', 'Sal', 'Çar', 'Per', 'Cum', 'Cmt', 'Paz']
export const WEEKDAY_LONG = ['Pazartesi', 'Salı', 'Çarşamba', 'Perşembe', 'Cuma', 'Cumartesi', 'Pazar']

const pad = (value: number): string => String(value).padStart(2, '0')

export function dateKey(date: Date): string {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

export function startOfDay(date: Date): Date { return new Date(date.getFullYear(), date.getMonth(), date.getDate()) }
export function addDays(date: Date, days: number): Date { return new Date(date.getFullYear(), date.getMonth(), date.getDate() + days) }
export function addMonths(date: Date, months: number): Date { return new Date(date.getFullYear(), date.getMonth() + months, 1) }
export function sameDay(left: Date, right: Date): boolean { return dateKey(left) === dateKey(right) }

/** Index of the weekday with Monday as 0. */
export function weekdayIndex(date: Date): number { return (date.getDay() + 6) % 7 }

export function startOfWeek(date: Date): Date { return addDays(startOfDay(date), -weekdayIndex(date)) }

export function weekDays(date: Date): Date[] {
  const first = startOfWeek(date)
  return Array.from({ length: 7 }, (_, index) => addDays(first, index))
}

/** Whole weeks that cover the month, so the grid always starts on a Monday and ends on a Sunday. */
export function monthGrid(year: number, month: number): Date[][] {
  const first = new Date(year, month, 1)
  const last = new Date(year, month + 1, 0)
  const start = startOfWeek(first)
  const weeks = Math.ceil((weekdayIndex(first) + last.getDate()) / 7)
  return Array.from({ length: weeks }, (_, week) => Array.from({ length: 7 }, (_, day) => addDays(start, week * 7 + day)))
}

/** [from, to) instants covering the given local days. */
export function isoRange(firstDay: Date, lastDay: Date): { from: string; to: string } {
  return { from: startOfDay(firstDay).toISOString(), to: startOfDay(addDays(lastDay, 1)).toISOString() }
}

/** The instant for a local date plus an "HH:MM" time. */
export function dueInstant(day: Date, time: string): string {
  const [hours, minutes] = /^\d{2}:\d{2}$/.test(time) ? time.split(':').map(Number) : [9, 0]
  return new Date(day.getFullYear(), day.getMonth(), day.getDate(), hours, minutes).toISOString()
}

export function timeLabel(instant: string): string {
  const date = new Date(instant)
  return `${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function groupByDay<T extends { dueAt: string }>(items: T[]): Map<string, T[]> {
  const result = new Map<string, T[]>()
  for (const item of items) {
    const key = dateKey(new Date(item.dueAt))
    const list = result.get(key)
    if (list) list.push(item); else result.set(key, [item])
  }
  for (const list of result.values()) list.sort((left, right) => left.dueAt.localeCompare(right.dueAt))
  return result
}

export function longDayLabel(date: Date): string {
  return `${date.getDate()} ${MONTH_NAMES[date.getMonth()]} ${date.getFullYear()}, ${WEEKDAY_LONG[weekdayIndex(date)]}`
}
