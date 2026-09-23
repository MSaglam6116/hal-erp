import { apiRequest } from '../../api/client'
import type {
  AddSettlementDeductionRequest, CreateProducerSettlementRequest, EligibleConsignmentSalePortionResponse,
  ProducerSettlementResponse, ReverseProducerSettlementRequest, UpdateProducerSettlementDraftRequest
} from './types'

export const settlementApi = {
  eligibleSales: (branchId: string, producerId: string, cutoffDate: string) =>
    apiRequest<EligibleConsignmentSalePortionResponse[]>(
      `/api/settlement/branches/${branchId}/eligible-consignment-sales?producerId=${producerId}&cutoffDate=${cutoffDate}`),
  createDraft: (branchId: string, payload: CreateProducerSettlementRequest) =>
    apiRequest<ProducerSettlementResponse>(`/api/settlement/branches/${branchId}/producer-settlements`, {
      method: 'POST', body: JSON.stringify(payload)
    }),
  get: (id: string) => apiRequest<ProducerSettlementResponse>(`/api/settlement/producer-settlements/${id}`),
  listByBranch: (branchId: string) =>
    apiRequest<ProducerSettlementResponse[]>(`/api/settlement/branches/${branchId}/producer-settlements`),
  listByProducer: (producerId: string) =>
    apiRequest<ProducerSettlementResponse[]>(`/api/settlement/producers/${producerId}/producer-settlements`),
  updateDraft: (id: string, payload: UpdateProducerSettlementDraftRequest) =>
    apiRequest<ProducerSettlementResponse>(`/api/settlement/producer-settlements/${id}`, {
      method: 'PUT', body: JSON.stringify(payload)
    }),
  recalculate: (id: string) =>
    apiRequest<ProducerSettlementResponse>(`/api/settlement/producer-settlements/${id}/recalculate`, { method: 'POST' }),
  addDeduction: (id: string, payload: AddSettlementDeductionRequest) =>
    apiRequest<ProducerSettlementResponse>(`/api/settlement/producer-settlements/${id}/deductions`, {
      method: 'POST', body: JSON.stringify(payload)
    }),
  removeDeduction: (id: string, deductionId: string) =>
    apiRequest<ProducerSettlementResponse>(`/api/settlement/producer-settlements/${id}/deductions/${deductionId}`, {
      method: 'DELETE'
    }),
  confirm: (id: string) =>
    apiRequest<ProducerSettlementResponse>(`/api/settlement/producer-settlements/${id}/confirm`, { method: 'POST' }),
  reverse: (id: string, payload: ReverseProducerSettlementRequest) =>
    apiRequest<ProducerSettlementResponse>(`/api/settlement/producer-settlements/${id}/reverse`, {
      method: 'POST', body: JSON.stringify(payload)
    })
}
