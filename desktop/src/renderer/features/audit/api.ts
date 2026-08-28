import { apiRequest } from '../../api/client'
import type { AuditFilters, AuditPageResponse } from './types'

export const auditApi = {
  list: (filters: AuditFilters) => {
    const query = new URLSearchParams()
    Object.entries(filters).forEach(([key, value]) => {
      if (value !== undefined && value !== '') query.set(key, String(value))
    })
    return apiRequest<AuditPageResponse>(`/api/audit-events?${query.toString()}`)
  }
}
