import { apiRequest } from '../../api/client'
import type { DashboardResponse, DashboardTrend } from './types'

export const dashboardApi = {
  get: (branchId: string) => apiRequest<DashboardResponse>(`/api/dashboard?branchId=${encodeURIComponent(branchId)}`),
  trend: (branchId: string, days: number) => apiRequest<DashboardTrend>(`/api/dashboard/trend?branchId=${encodeURIComponent(branchId)}&days=${days}`)
}
