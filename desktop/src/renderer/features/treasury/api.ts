import { apiRequest } from '../../api/client'
import type { CreateTreasuryAccountRequest, OpeningBalanceRequest, TreasuryAccount, TreasuryFilters } from './types'

function query(filters: TreasuryFilters): string {
  const params = new URLSearchParams()
  if (filters.branchId) params.set('branchId', filters.branchId)
  if (filters.accountType) params.set('accountType', filters.accountType)
  if (filters.active) params.set('active', filters.active)
  const value = params.toString(); return value ? `?${value}` : ''
}
export const treasuryApi = {
  list: (filters: TreasuryFilters) => apiRequest<TreasuryAccount[]>(`/api/treasury/accounts${query(filters)}`),
  get: (id: string) => apiRequest<TreasuryAccount>(`/api/treasury/accounts/${id}`),
  create: (body: CreateTreasuryAccountRequest) => apiRequest<TreasuryAccount>('/api/treasury/accounts', { method: 'POST', body: JSON.stringify(body) }),
  setActive: (id: string, active: boolean) => apiRequest<TreasuryAccount>(`/api/treasury/accounts/${id}/active`, { method: 'PATCH', body: JSON.stringify({ active }) }),
  openingBalance: (id: string, body: OpeningBalanceRequest) => apiRequest<TreasuryAccount>(`/api/treasury/accounts/${id}/opening-balance`, { method: 'POST', body: JSON.stringify(body) })
}
