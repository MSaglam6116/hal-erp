import { apiRequest } from '../../api/client'
import type {
  CreateGoodsReceiptRequest, GoodsReceiptResponse, ProducerResponse, ProductResponse
} from './types'

export const receivingApi = {
  listReceipts: (branchId: string) =>
    apiRequest<GoodsReceiptResponse[]>(`/api/branches/${branchId}/goods-receipts`),
  createReceipt: (branchId: string, payload: CreateGoodsReceiptRequest) =>
    apiRequest<GoodsReceiptResponse>(`/api/branches/${branchId}/goods-receipts`, {
      method: 'POST', body: JSON.stringify(payload)
    }),
  getReceipt: (receiptId: string) =>
    apiRequest<GoodsReceiptResponse>(`/api/goods-receipts/${receiptId}`),
  completeReceipt: (receiptId: string) =>
    apiRequest<GoodsReceiptResponse>(`/api/goods-receipts/${receiptId}/complete`, { method: 'POST' }),
  cancelReceipt: (receiptId: string) =>
    apiRequest<GoodsReceiptResponse>(`/api/goods-receipts/${receiptId}/cancel`, { method: 'POST' }),
  listProducers: (organizationId: string) =>
    apiRequest<ProducerResponse[]>(`/api/organizations/${organizationId}/producers`),
  listProducts: (organizationId: string) =>
    apiRequest<ProductResponse[]>(`/api/organizations/${organizationId}/products`)
}
