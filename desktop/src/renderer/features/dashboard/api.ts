import { apiRequest } from '../../api/client'
import type { DashboardResponse } from './types'

export const dashboardApi = {
  get: (branchId: string) => apiRequest<DashboardResponse>(`/api/dashboard?branchId=${encodeURIComponent(branchId)}`)
}
