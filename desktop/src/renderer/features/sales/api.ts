import { apiRequest } from '../../api/client'
import type { LastPrice, BranchInventoryResponse, CommercialRulePreviewResponse, CreateSaleRequest, CustomerResponse, ManualCommercialRuleSummary, PageResponse, ProductResponse, SaleResponse, UpdateSaleRequest } from './types'

export const salesApi = {
  listSales: (branchId: string) => apiRequest<SaleResponse[]>(`/api/branches/${branchId}/sales`),
  searchSales: (branchId: string, query: string) => apiRequest<PageResponse<SaleResponse>>(`/api/branches/${branchId}/sales/search?${query}`),
  createSale: (branchId: string, payload: CreateSaleRequest, submissionKey?: string) =>
    apiRequest<SaleResponse>(`/api/branches/${branchId}/sales`, { method: 'POST', headers: submissionKey ? { 'Idempotency-Key': submissionKey } : undefined, body: JSON.stringify(payload) }),
  lastPrices: (branchId: string, customerId: string, productIds: string[]) => apiRequest<LastPrice[]>(
    `/api/branches/${branchId}/sales/last-prices?customerId=${customerId}&${productIds.map(id => `productIds=${id}`).join('&')}`),
  getSale: (saleId: string) => apiRequest<SaleResponse>(`/api/sales/${saleId}`),
  updateSale: (saleId: string, payload: UpdateSaleRequest) =>
    apiRequest<SaleResponse>(`/api/sales/${saleId}`, { method: 'PUT', body: JSON.stringify(payload) }),
  completeSale: (saleId: string) => apiRequest<SaleResponse>(`/api/sales/${saleId}/complete`, { method: 'POST' }),
  cancelSale: (saleId: string) => apiRequest<SaleResponse>(`/api/sales/${saleId}/cancel`, { method: 'POST' }),
  listCustomers: (organizationId: string) =>
    apiRequest<CustomerResponse[]>(`/api/organizations/${organizationId}/customers`),
  listProducts: (organizationId: string) =>
    apiRequest<ProductResponse[]>(`/api/organizations/${organizationId}/products`),
  getInventory: (branchId: string) =>
    apiRequest<BranchInventoryResponse[]>(`/api/branches/${branchId}/inventory`),
  selectableManualRules: (organizationId:string,date:string) => apiRequest<ManualCommercialRuleSummary[]>(`/api/organizations/${organizationId}/commercial-charge-definitions/selectable?transactionType=SALE&transactionDate=${date}`),
  previewRules: (organizationId:string,date:string,baseAmount:string,selectedManualCommercialRuleIds:string[]) => apiRequest<CommercialRulePreviewResponse>(`/api/organizations/${organizationId}/commercial-charge-definitions/preview`,{method:'POST',body:JSON.stringify({transactionType:'SALE',transactionDate:date,baseAmount,selectedManualCommercialRuleIds})})
}
