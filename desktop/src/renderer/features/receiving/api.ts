import { apiRequest } from '../../api/client'
import type {
  CommercialRulePreviewResponse, ConsignmentReceiptRequest, ConsignmentReceiptResponse, CreateGoodsReceiptRequest, GoodsReceiptResponse, ManualCommercialRuleSummary, PageResponse, ProducerResponse, ProductResponse, UpdateGoodsReceiptRequest
} from './types'

export const receivingApi = {
  listReceipts: (branchId: string) =>
    apiRequest<GoodsReceiptResponse[]>(`/api/branches/${branchId}/goods-receipts`),
  searchReceipts: (branchId: string, query: string) =>
    apiRequest<PageResponse<GoodsReceiptResponse>>(`/api/branches/${branchId}/goods-receipts/search?${query}`),
  createReceipt: (branchId: string, payload: CreateGoodsReceiptRequest, submissionKey?: string) =>
    apiRequest<GoodsReceiptResponse>(`/api/branches/${branchId}/goods-receipts`, {
      method: 'POST', headers: submissionKey ? { 'Idempotency-Key': submissionKey } : undefined, body: JSON.stringify(payload)
    }),
  getReceipt: (receiptId: string) =>
    apiRequest<GoodsReceiptResponse>(`/api/goods-receipts/${receiptId}`),
  updateReceipt: (receiptId: string, payload: UpdateGoodsReceiptRequest) =>
    apiRequest<GoodsReceiptResponse>(`/api/goods-receipts/${receiptId}`, {
      method: 'PUT', body: JSON.stringify(payload)
    }),
  completeReceipt: (receiptId: string) =>
    apiRequest<GoodsReceiptResponse>(`/api/goods-receipts/${receiptId}/complete`, { method: 'POST' }),
  reverseReceipt: (receiptId: string) =>
    apiRequest<GoodsReceiptResponse>(`/api/goods-receipts/${receiptId}/reverse`, { method: 'POST' }),
  cancelReceipt: (receiptId: string) =>
    apiRequest<GoodsReceiptResponse>(`/api/goods-receipts/${receiptId}/cancel`, { method: 'POST' }),
  searchConsignmentReceipts: (branchId: string, query: string) =>
    apiRequest<PageResponse<ConsignmentReceiptResponse>>(`/api/branches/${branchId}/consignment-receipts/search?${query}`),
  createConsignmentReceipt: (branchId: string, payload: ConsignmentReceiptRequest, submissionKey?: string) =>
    apiRequest<ConsignmentReceiptResponse>(`/api/branches/${branchId}/consignment-receipts`, {
      method: 'POST', headers: submissionKey ? { 'Idempotency-Key': submissionKey } : undefined, body: JSON.stringify(payload)
    }),
  getConsignmentReceipt: (id: string) =>
    apiRequest<ConsignmentReceiptResponse>(`/api/consignment-receipts/${id}`),
  updateConsignmentReceipt: (id: string, payload: ConsignmentReceiptRequest) =>
    apiRequest<ConsignmentReceiptResponse>(`/api/consignment-receipts/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  completeConsignmentReceipt: (id: string) =>
    apiRequest<ConsignmentReceiptResponse>(`/api/consignment-receipts/${id}/complete`, { method: 'POST' }),
  reverseConsignmentReceipt: (id: string, reason: string) =>
    apiRequest<ConsignmentReceiptResponse>(`/api/consignment-receipts/${id}/reverse`, {
      method: 'POST', body: JSON.stringify({ reason })
    }),
  listProducers: (organizationId: string) =>
    apiRequest<ProducerResponse[]>(`/api/organizations/${organizationId}/producers`),
  listProducts: (organizationId: string) =>
    apiRequest<ProductResponse[]>(`/api/organizations/${organizationId}/products`),
  selectableManualRules: (organizationId:string,date:string) => apiRequest<ManualCommercialRuleSummary[]>(`/api/organizations/${organizationId}/commercial-charge-definitions/selectable?transactionType=GOODS_RECEIPT&transactionDate=${date}`),
  previewRules: (organizationId:string,date:string,baseAmount:string,selectedManualCommercialRuleIds:string[]) => apiRequest<CommercialRulePreviewResponse>(`/api/organizations/${organizationId}/commercial-charge-definitions/preview`,{method:'POST',body:JSON.stringify({transactionType:'GOODS_RECEIPT',transactionDate:date,baseAmount,selectedManualCommercialRuleIds})})
}
