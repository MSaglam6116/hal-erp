import { apiRequest } from '../../api/client'
import type { BranchInventoryResponse, LotInventoryResponse, ProductLotInventoryResponse, UnitOfMeasure } from './types'

export const inventoryApi = {
  getBranchInventory: (branchId: string) =>
    apiRequest<BranchInventoryResponse[]>(`/api/branches/${branchId}/inventory`),
  getProductLots: (branchId: string, productId: string, unit?: UnitOfMeasure) => {
    const query = unit ? `?unit=${encodeURIComponent(unit)}` : ''
    return apiRequest<ProductLotInventoryResponse[]>(`/api/branches/${branchId}/products/${productId}/lots${query}`)
  },
  getLotInventory: (lotId: string) => apiRequest<LotInventoryResponse>(`/api/lots/${lotId}/inventory`)
}
