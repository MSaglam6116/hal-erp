import { apiRequest } from '../../api/client'
import type { CreateCollectionRequest, CreateProducerPaymentRequest, CustomerResponse, FinancialMovementResponse, FinancialTransactionResponse, PartyBalanceResponse, ProducerResponse } from './types'

export const currentAccountsApi = {
  customers: (organizationId: string) => apiRequest<CustomerResponse[]>(`/api/organizations/${organizationId}/customers`),
  customer: (id: string) => apiRequest<CustomerResponse>(`/api/customers/${id}`),
  customerBalances: (organizationId: string) => apiRequest<PartyBalanceResponse[]>(`/api/organizations/${organizationId}/customers/balances`),
  producers: (organizationId: string) => apiRequest<ProducerResponse[]>(`/api/organizations/${organizationId}/producers`),
  producer: (id: string) => apiRequest<ProducerResponse>(`/api/producers/${id}`),
  producerBalances: (organizationId: string) => apiRequest<PartyBalanceResponse[]>(`/api/organizations/${organizationId}/producers/balances`),
  customerBalance: (id: string) => apiRequest<PartyBalanceResponse>(`/api/customers/${id}/balance`),
  customerMovements: (id: string) => apiRequest<FinancialMovementResponse[]>(`/api/customers/${id}/financial-movements`),
  producerBalance: (id: string) => apiRequest<PartyBalanceResponse>(`/api/producers/${id}/balance`),
  producerMovements: (id: string) => apiRequest<FinancialMovementResponse[]>(`/api/producers/${id}/financial-movements`),
  createCollection: (id: string, request: CreateCollectionRequest) => apiRequest<FinancialTransactionResponse>(`/api/customers/${id}/collections`, { method: 'POST', body: JSON.stringify(request) }),
  cancelCollection: (id: string) => apiRequest<FinancialTransactionResponse>(`/api/collections/${id}/cancel`, { method: 'POST' }),
  createPayment: (id: string, request: CreateProducerPaymentRequest) => apiRequest<FinancialTransactionResponse>(`/api/producers/${id}/payments`, { method: 'POST', body: JSON.stringify(request) }),
  cancelPayment: (id: string) => apiRequest<FinancialTransactionResponse>(`/api/producer-payments/${id}/cancel`, { method: 'POST' })
}
