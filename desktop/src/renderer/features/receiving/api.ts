import { apiRequest } from '../../api/client'
import type {
  CreateGoodsReceiptRequest, GoodsReceiptResponse, ProducerResponse, ProductResponse, UpdateGoodsReceiptRequest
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
  listProducers: (organizationId: string) =>
    apiRequest<ProducerResponse[]>(`/api/organizations/${organizationId}/producers`),
  listProducts: (organizationId: string) =>
    apiRequest<ProductResponse[]>(`/api/organizations/${organizationId}/products`)
}
