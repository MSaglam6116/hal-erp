import { apiRequest } from '../../api/client'
import type { BranchInventoryResponse, CreateSaleRequest, CustomerResponse, ProductResponse, SaleResponse, UpdateSaleRequest } from './types'

export const salesApi = {
  listSales: (branchId: string) => apiRequest<SaleResponse[]>(`/api/branches/${branchId}/sales`),
  createSale: (branchId: string, payload: CreateSaleRequest) =>
    apiRequest<SaleResponse>(`/api/branches/${branchId}/sales`, { method: 'POST', body: JSON.stringify(payload) }),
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
    apiRequest<BranchInventoryResponse[]>(`/api/branches/${branchId}/inventory`)
}
