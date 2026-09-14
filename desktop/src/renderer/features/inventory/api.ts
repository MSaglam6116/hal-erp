import { apiRequest } from '../../api/client'
import type { BranchInventoryResponse, InventoryMovementFilters, InventoryMovementResponse, LotInventoryResponse,
  CreateStockAdjustmentRequest, PagedResponse, ProductLotInventoryResponse, StockAdjustmentResponse,
  StockTransferListResponse, StockTransferRequest, StockTransferResponse, UnitOfMeasure } from './types'
import type { InventoryOperationSummaryFilters, InventoryOperationSummaryResponse } from './types'

export const inventoryApi = {
  getOperationSummary: (filters: InventoryOperationSummaryFilters) =>
    apiRequest<PagedResponse<InventoryOperationSummaryResponse>>(`/api/inventory/operation-summary?${query(filters)}`),
  getBranchInventory: (branchId: string) =>
    apiRequest<BranchInventoryResponse[]>(`/api/branches/${branchId}/inventory`),
  getProductLots: (branchId: string, productId: string, unit?: UnitOfMeasure) => {
    const query = unit ? `?unit=${encodeURIComponent(unit)}` : ''
    return apiRequest<ProductLotInventoryResponse[]>(`/api/branches/${branchId}/products/${productId}/lots${query}`)
  },
  getLotInventory: (lotId: string) => apiRequest<LotInventoryResponse>(`/api/lots/${lotId}/inventory`),
  getBranchMovements: (branchId: string, filters: InventoryMovementFilters) =>
    apiRequest<PagedResponse<InventoryMovementResponse>>(`/api/branches/${branchId}/inventory-movements?${query(filters)}`),
  getProductMovements: (productId: string, branchId: string, filters: InventoryMovementFilters) =>
    apiRequest<PagedResponse<InventoryMovementResponse>>(`/api/products/${productId}/inventory-movements?${query({ ...filters, branchId })}`),
  getLotMovements: (lotId: string, filters: InventoryMovementFilters) =>
    apiRequest<PagedResponse<InventoryMovementResponse>>(`/api/lots/${lotId}/inventory-movements?${query(filters)}`),
  createAdjustment: (branchId: string, payload: CreateStockAdjustmentRequest, submissionKey?: string) =>
    apiRequest<StockAdjustmentResponse>(`/api/branches/${branchId}/inventory-adjustments`, {
      method: 'POST', headers: submissionKey ? { 'Idempotency-Key': submissionKey } : undefined, body: JSON.stringify(payload)
    }),
  getAdjustment: (adjustmentId: string) =>
    apiRequest<StockAdjustmentResponse>(`/api/inventory-adjustments/${adjustmentId}`),
  reverseAdjustment: (adjustmentId: string) =>
    apiRequest<StockAdjustmentResponse>(`/api/inventory-adjustments/${adjustmentId}/reverse`, { method: 'POST' }),
  listTransfers: (branchId: string, page = 0) => apiRequest<PagedResponse<StockTransferListResponse>>(`/api/stock-transfers?branchId=${branchId}&page=${page}&size=25`),
  getTransfer: (id: string) => apiRequest<StockTransferResponse>(`/api/stock-transfers/${id}`),
  createTransfer: (payload: StockTransferRequest, submissionKey?: string) => apiRequest<StockTransferResponse>('/api/stock-transfers', { method: 'POST', headers: submissionKey ? { 'Idempotency-Key': submissionKey } : undefined, body: JSON.stringify(payload) }),
  updateTransfer: (id: string, payload: StockTransferRequest) => apiRequest<StockTransferResponse>(`/api/stock-transfers/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  completeTransfer: (id: string) => apiRequest<StockTransferResponse>(`/api/stock-transfers/${id}/complete`, { method: 'POST' }),
  cancelTransfer: (id: string) => apiRequest<StockTransferResponse>(`/api/stock-transfers/${id}/cancel`, { method: 'POST' }),
  reverseTransfer: (id: string) => apiRequest<StockTransferResponse>(`/api/stock-transfers/${id}/reverse`, { method: 'POST' })
}

function query(values: InventoryMovementFilters | InventoryOperationSummaryFilters | (InventoryMovementFilters & { branchId?: string })): string {
  const params = new URLSearchParams()
  Object.entries(values).forEach(([key, value]) => { if (value !== undefined && value !== '') params.set(key, String(value)) })
  return params.toString()
}
