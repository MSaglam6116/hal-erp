import assert from 'node:assert/strict'
import test from 'node:test'
import { dateKey, dueInstant, groupByDay, isoRange, longDayLabel, monthGrid, startOfWeek, timeLabel, weekDays, weekdayIndex } from '../src/renderer/features/calendar/calendarMath.ts'

test('weeks start on Monday', () => {
  assert.equal(weekdayIndex(new Date(2026, 8, 21)), 0)
  assert.equal(weekdayIndex(new Date(2026, 8, 20)), 6)
  assert.equal(dateKey(startOfWeek(new Date(2026, 8, 19))), '2026-09-14')
  assert.deepEqual(weekDays(new Date(2026, 8, 19)).map(dateKey), ['2026-09-14', '2026-09-15', '2026-09-16', '2026-09-17', '2026-09-18', '2026-09-19', '2026-09-20'])
})

test('the month grid is whole Monday-to-Sunday weeks that contain every day of the month', () => {
  const grid = monthGrid(2026, 8)
  assert.ok(grid.every(week => week.length === 7))
  assert.equal(weekdayIndex(grid[0][0]), 0)
  const keys = grid.flat().map(dateKey)
  assert.equal(new Set(keys).size, keys.length)
  assert.ok(keys.includes('2026-09-01') && keys.includes('2026-09-30'))
  assert.equal(grid.length, 5)
})

test('short Februaries fit four weeks and a Sunday start can need six', () => {
  assert.equal(monthGrid(2027, 1).length, 4)
  assert.equal(monthGrid(2026, 2).length, 6)
})

test('day ranges are half open and due instants keep the local time', () => {
  const range = isoRange(new Date(2026, 8, 19), new Date(2026, 8, 19))
  assert.equal(new Date(range.to).getTime() - new Date(range.from).getTime(), 24 * 3600 * 1000)
  const instant = dueInstant(new Date(2026, 8, 19), '14:30')
  assert.equal(timeLabel(instant), '14:30')
  assert.equal(timeLabel(dueInstant(new Date(2026, 8, 19), 'garbage')), '09:00')
})

test('notes are grouped by local day and sorted by time', () => {
  const late = { dueAt: dueInstant(new Date(2026, 8, 19), '17:00'), id: 'late' }
  const early = { dueAt: dueInstant(new Date(2026, 8, 19), '08:15'), id: 'early' }
  const other = { dueAt: dueInstant(new Date(2026, 8, 20), '10:00'), id: 'other' }
  const grouped = groupByDay([late, other, early])
  assert.deepEqual(grouped.get('2026-09-19')?.map(item => item.id), ['early', 'late'])
  assert.deepEqual(grouped.get('2026-09-20')?.map(item => item.id), ['other'])
})

test('long labels are Turkish', () => {
  assert.equal(longDayLabel(new Date(2026, 8, 19)), '19 Eylül 2026, Cumartesi')
})
