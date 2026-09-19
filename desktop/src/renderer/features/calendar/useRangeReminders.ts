import { useCallback, useEffect, useMemo, useState } from 'react'
import { operationalApi } from '../operational/api'
import type { Reminder } from '../operational/types'
import { dateKey, groupByDay, isoRange } from './calendarMath'

const PAGE_SIZE = 100
const MAX_PAGES = 5

/** The signed-in user's own notes between two local days (both included), grouped by day. */
export function useRangeReminders(firstDay: Date, lastDay: Date, enabled = true): {
  byDay: Map<string, Reminder[]>
  loading: boolean
  error: boolean
  reload: () => void
} {
  const [items, setItems] = useState<Reminder[]>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(false)
  const rangeKey = `${dateKey(firstDay)}|${dateKey(lastDay)}`

  const load = useCallback(async (): Promise<void> => {
    if (!enabled) return
    const { from, to } = isoRange(firstDay, lastDay)
    setLoading(true); setError(false)
    try {
      const collected: Reminder[] = []
      for (let page = 0; page < MAX_PAGES; page += 1) {
        const result = await operationalApi.reminders(
          `assignedToMe=true&dueFrom=${encodeURIComponent(from)}&dueTo=${encodeURIComponent(to)}&size=${PAGE_SIZE}&page=${page}`)
        collected.push(...result.content)
        if (result.last) break
      }
      setItems(collected.filter(item => item.status !== 'CANCELLED'))
    } catch { setError(true) } finally { setLoading(false) }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [rangeKey, enabled])

  useEffect(() => { void load() }, [load])
  const byDay = useMemo(() => groupByDay(items), [items])
  return { byDay, loading, error, reload: () => void load() }
}
