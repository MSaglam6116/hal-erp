import { apiRequest } from '../../api/client'
import type { CreateCollectionRequest, CreateProducerPaymentRequest, CustomerResponse, FinancialMovementResponse, FinancialStatementResponse, FinancialTransactionResponse, PartyBalanceResponse, ProducerResponse, FinancialMovementType, TreasuryAccountResponse } from './types'

interface StatementFilters { from: string; to: string; movementType: FinancialMovementType | ''; page: number; size: number }
function statementQuery(filters: StatementFilters): string {
  const params = new URLSearchParams({ page: String(filters.page), size: String(filters.size) })
  if (filters.from) params.set('from', filters.from)
  if (filters.to) params.set('to', filters.to)
  if (filters.movementType) params.set('movementType', filters.movementType)
  return params.toString()
}

export const currentAccountsApi = {
  treasuryAccounts: (branchId: string) => apiRequest<TreasuryAccountResponse[]>(`/api/treasury/accounts?branchId=${encodeURIComponent(branchId)}&active=true`),
  customers: (organizationId: string) => apiRequest<CustomerResponse[]>(`/api/organizations/${organizationId}/customers`),
  customer: (id: string) => apiRequest<CustomerResponse>(`/api/customers/${id}`),
  customerBalances: (organizationId: string) => apiRequest<PartyBalanceResponse[]>(`/api/organizations/${organizationId}/customers/balances`),
  producers: (organizationId: string) => apiRequest<ProducerResponse[]>(`/api/organizations/${organizationId}/producers`),
  producer: (id: string) => apiRequest<ProducerResponse>(`/api/producers/${id}`),
  producerBalances: (organizationId: string) => apiRequest<PartyBalanceResponse[]>(`/api/organizations/${organizationId}/producers/balances`),
  customerBalance: (id: string) => apiRequest<PartyBalanceResponse>(`/api/customers/${id}/balance`),
  customerMovements: (id: string) => apiRequest<FinancialMovementResponse[]>(`/api/customers/${id}/financial-movements`),
  customerStatement: (id: string, filters: StatementFilters) => apiRequest<FinancialStatementResponse>(`/api/customers/${id}/statement?${statementQuery(filters)}`),
  producerBalance: (id: string) => apiRequest<PartyBalanceResponse>(`/api/producers/${id}/balance`),
  producerMovements: (id: string) => apiRequest<FinancialMovementResponse[]>(`/api/producers/${id}/financial-movements`),
  producerStatement: (id: string, filters: StatementFilters) => apiRequest<FinancialStatementResponse>(`/api/producers/${id}/statement?${statementQuery(filters)}`),
  createCollection: (id: string, request: CreateCollectionRequest, submissionKey?: string) => apiRequest<FinancialTransactionResponse>(`/api/customers/${id}/collections`, { method: 'POST', headers: submissionKey ? { 'Idempotency-Key': submissionKey } : undefined, body: JSON.stringify(request) }),
  cancelCollection: (id: string) => apiRequest<FinancialTransactionResponse>(`/api/collections/${id}/cancel`, { method: 'POST' }),
  createPayment: (id: string, request: CreateProducerPaymentRequest, submissionKey?: string) => apiRequest<FinancialTransactionResponse>(`/api/producers/${id}/payments`, { method: 'POST', headers: submissionKey ? { 'Idempotency-Key': submissionKey } : undefined, body: JSON.stringify(request) }),
  cancelPayment: (id: string) => apiRequest<FinancialTransactionResponse>(`/api/producer-payments/${id}/cancel`, { method: 'POST' })
}
