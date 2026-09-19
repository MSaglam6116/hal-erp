import { useCallback, useEffect, useState } from 'react'
import { dashboardApi } from '../features/dashboard/api'
import { operationalApi } from '../features/operational/api'

export interface PendingCounts { receipts: number; sales: number; reminders: number }
const NONE: PendingCounts = { receipts: 0, sales: 0, reminders: 0 }
const REFRESH_MS = 120_000

/** Numbers shown on menu rows: draft receipts and sales of the selected branch, and reminders that need attention. */
export function usePendingCounts(branchId: string | null, enabled: boolean, refreshKey: string): PendingCounts {
  const [counts, setCounts] = useState<PendingCounts>(NONE)
  const load = useCallback(async (): Promise<void> => {
    if (!enabled || !branchId) { setCounts(NONE); return }
    const [summary, reminders] = await Promise.allSettled([dashboardApi.get(branchId), operationalApi.summary()])
    setCounts({
      receipts: summary.status === 'fulfilled' ? summary.value.operations.draftGoodsReceiptCount ?? 0 : 0,
      sales: summary.status === 'fulfilled' ? summary.value.operations.draftSaleCount ?? 0 : 0,
      reminders: reminders.status === 'fulfilled' ? reminders.value.overdue + reminders.value.dueToday : 0
    })
  }, [branchId, enabled])
  useEffect(() => {
    void load()
    const timer = window.setInterval(() => void load(), REFRESH_MS)
    return () => window.clearInterval(timer)
  }, [load])
  // Leaving a create/edit page is the moment counts are most likely to have changed.
  useEffect(() => { void load() }, [refreshKey, load])
  return counts
}
