import type { DisplayUnit } from '../../shared/format'

export type UnitOfMeasure = DisplayUnit
export type InventoryMovementType = 'GOODS_RECEIPT' | 'GOODS_RECEIPT_REVERSAL' |
  'CONSIGNMENT_RECEIPT' | 'CONSIGNMENT_RECEIPT_REVERSAL' | 'SALE' | 'SALE_RETURN' |
  'ADJUSTMENT_IN' | 'ADJUSTMENT_OUT' | 'WASTE' | 'ADJUSTMENT_IN_REVERSAL' |
  'ADJUSTMENT_OUT_REVERSAL' | 'WASTE_REVERSAL' | 'TRANSFER_IN' | 'TRANSFER_OUT' | 'STOCK_TRANSFER_OUT' |
  'STOCK_TRANSFER_IN' | 'STOCK_TRANSFER_OUT_REVERSAL' | 'STOCK_TRANSFER_IN_REVERSAL' |
  'OPENING_INVENTORY' | 'OPENING_INVENTORY_REVERSAL'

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
  goodsReceiptId: string | null
  goodsReceiptItemId: string | null
  consignmentReceiptId: string | null
  consignmentReceiptItemId: string | null
  originType: 'GOODS_RECEIPT' | 'CONSIGNMENT_RECEIPT' | 'STOCK_ADJUSTMENT' | 'STOCK_TRANSFER' | 'OPENING_INVENTORY'
  acquisitionType: 'PURCHASE' | 'CONSIGNMENT'
  stockAdjustmentId: string | null
  stockTransferId: string | null
  sourceLotId: string | null
  openingInventoryId: string | null
  openingCostKnown: boolean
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
  producerId: string | null
  stockTransferNumber: string | null
  transferSourceBranchCode: string | null
  transferDestinationBranchCode: string | null
  sourceLotNumber: string | null
}

export interface InventoryMovementResponse {
  id: string
  branchId: string
  branchCode: string
  branchName: string
  productId: string
  productCode: string
  productName: string
  lotId: string | null
  lotNumber: string | null
  movementType: InventoryMovementType
  quantity: string | number
  unit: UnitOfMeasure
  occurredAt: string
  createdAt: string
  referenceType: string
  referenceId: string
  sourceType: 'GOODS_RECEIPT' | 'CONSIGNMENT_RECEIPT' | 'SALE' | 'STOCK_ADJUSTMENT' | 'STOCK_TRANSFER' | 'OPENING_INVENTORY' | null
  sourceId: string | null
  sourceNumber: string | null
}

export type StockAdjustmentType = 'ADJUSTMENT_IN' | 'ADJUSTMENT_OUT' | 'WASTE'

export interface CreateStockAdjustmentRequest {
  productId: string
  type: StockAdjustmentType
  quantity: string
  unit: UnitOfMeasure
  reason: string
  notes: string | null
}

export interface StockAdjustmentAllocationResponse {
  id: string
  lotId: string
  lotNumber: string
  quantity: string | number
}

export interface StockAdjustmentResponse {
  businessNumber: string;
  id: string
  branchId: string
  branchCode: string
  branchName: string
  productId: string
  productCode: string
  productName: string
  type: StockAdjustmentType
  status: 'ACTIVE' | 'REVERSED'
  quantity: string | number
  unit: UnitOfMeasure
  reason: string
  notes: string | null
  createdByUserId: string
  createdByUsername: string
  createdAt: string
  allocations: StockAdjustmentAllocationResponse[]
}

export type StockTransferStatus = 'DRAFT' | 'COMPLETED' | 'REVERSED' | 'CANCELLED'
export interface StockTransferItemRequest { productId: string; quantity: string; unit: UnitOfMeasure; notes: string | null }
export interface StockTransferRequest { sourceBranchId: string; destinationBranchId: string; transferDate: string; notes: string | null; items: StockTransferItemRequest[] }
export interface StockTransferItemResponse { id: string; productId: string; productCode: string; productName: string; quantity: string | number; unit: UnitOfMeasure; notes: string | null }
export interface StockTransferAllocationResponse { id: string; itemId: string; productId: string; productCode: string; productName: string; quantity: string | number; sourceLotId: string; sourceLotNumber: string; destinationLotId: string; destinationLotNumber: string }
export interface StockTransferResponse { id: string; transferNumber: string; transferDate: string; status: StockTransferStatus; sourceBranchId: string; sourceBranchCode: string; sourceBranchName: string; destinationBranchId: string; destinationBranchCode: string; destinationBranchName: string; notes: string | null; createdByUserId: string; createdByUsername: string; createdAt: string; updatedAt: string; items: StockTransferItemResponse[]; allocations: StockTransferAllocationResponse[] }
export interface StockTransferListResponse { id: string; transferNumber: string; transferDate: string; status: StockTransferStatus; sourceBranchCode: string; sourceBranchName: string; destinationBranchCode: string; destinationBranchName: string; itemCount: number; createdAt: string }

export interface PagedResponse<T> {
  content: T[]
  number: number
  size: number
  totalElements: number
  totalPages: number
  first: boolean
  last: boolean
}

export interface InventoryMovementFilters {
  search?: string
  from?: string
  to?: string
  productId?: string
  lotId?: string
  movementType?: InventoryMovementType
  referenceType?: string
  page?: number
  size?: number
}

export interface InventoryOperationSummaryResponse {
  productId: string
  productCode: string
  productName: string
  unit: UnitOfMeasure
  openingStock: string | number
  received: string | number
  goodsReceiptReversed: string | number
  consignmentReceived: string | number
  consignmentReceiptReversed: string | number
  sold: string | number
  saleReturned: string | number
  adjustmentIn: string | number
  adjustmentOut: string | number
  waste: string | number
  adjustmentInReversed: string | number
  adjustmentOutReversed: string | number
  wasteReversed: string | number
  transferIn: string | number
  transferOut: string | number
  transferInReversed: string | number
  transferOutReversed: string | number
  openingInventory: string | number
  openingInventoryReversed: string | number
  periodNetMovement: string | number
  closingStock: string | number
  currentStock: string | number
}

export interface InventoryOperationSummaryFilters {
  branchId: string
  from?: string
  to?: string
  productId?: string
  search?: string
  page?: number
  size?: number
}
