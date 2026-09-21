import { apiRequest } from '../../api/client'
import type { CreateTreasuryAccountRequest, OpeningBalanceRequest, Page, TreasuryAccount, TreasuryFilters, TreasuryMovementType, TreasuryStatement, TreasuryTransfer, TreasuryTransferStatus } from './types'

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
  ,statement:(id:string,filters:{from:string;to:string;movementType:TreasuryMovementType|'';page:number;size?:number})=>{const p=new URLSearchParams({page:String(filters.page),size:String(filters.size??25)});if(filters.from)p.set('from',filters.from);if(filters.to)p.set('to',filters.to);if(filters.movementType)p.set('movementType',filters.movementType);return apiRequest<TreasuryStatement>(`/api/treasury/accounts/${id}/statement?${p}`)}
  ,transfers:(filters:{from:string;to:string;status:TreasuryTransferStatus|'';search:string;page:number})=>{const p=new URLSearchParams({page:String(filters.page),size:'25'});if(filters.from)p.set('from',filters.from);if(filters.to)p.set('to',filters.to);if(filters.status)p.set('status',filters.status);if(filters.search)p.set('search',filters.search);return apiRequest<Page<TreasuryTransfer>>(`/api/treasury/transfers?${p}`)}
  ,transfer:(id:string)=>apiRequest<TreasuryTransfer>(`/api/treasury/transfers/${id}`)
  ,createTransfer:(body:{sourceAccountId:string;destinationAccountId:string;amount:string;transferDate:string;notes:string|null}, submissionKey?: string)=>apiRequest<TreasuryTransfer>('/api/treasury/transfers',{method: 'POST', headers: submissionKey ? { 'Idempotency-Key': submissionKey } : undefined,body:JSON.stringify(body)})
  ,reverseTransfer:(id:string)=>apiRequest<TreasuryTransfer>(`/api/treasury/transfers/${id}/reverse`,{method:'POST'})
}
