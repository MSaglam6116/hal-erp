import type { DisplayUnit } from '../../shared/format'

export type UnitOfMeasure = DisplayUnit

export interface BranchInventoryResponse {
  productId: string
  productCode: string
  productName: string
  unit: UnitOfMeasure
  totalQuantity: string | number
}

export interface ProductLotInventoryResponse {
  lotId: string
  lotNumber: string
  productId: string
  branchId: string
  goodsReceiptId: string
  goodsReceiptItemId: string
  unit: UnitOfMeasure
  receivedAt: string
  active: boolean
  totalReceived: string | number
  totalOutgoing: string | number
  remainingQuantity: string | number
}

export interface LotInventoryResponse extends ProductLotInventoryResponse {
  organizationId: string
  companyId: string
  producerId: string
}
