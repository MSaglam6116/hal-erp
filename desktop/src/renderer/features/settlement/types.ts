import type { UnitOfMeasure } from '../receiving/types'

export type ProducerSettlementStatus = 'DRAFT' | 'CONFIRMED' | 'REVERSED' | 'NEEDS_REVIEW'
export type SettlementDeductionCategory = 'CONTRACTUAL_EXPENSE' | 'OTHER'

export interface EligibleConsignmentSalePortionResponse {
  saleItemLotAllocationId: string
  saleId: string
  saleNumber: string
  saleDate: string
  productId: string
  productName: string
  lotId: string
  lotNumber: string
  producerId: string
  quantity: string | number
  unit: UnitOfMeasure
  unitPrice: string | number
  grossProceedsAmount: string | number
}

export interface ProducerSettlementLineResponse {
  id: string
  saleItemLotAllocationId: string
  saleId: string
  saleNumber: string
  saleItemId: string
  productId: string
  productName: string
  lotId: string
  lotNumber: string
  consignmentReceiptId: string | null
  consignmentReceiptItemId: string | null
  quantity: string | number
  unit: UnitOfMeasure
  unitPrice: string | number
  grossProceedsAmount: string | number
  active: boolean
}

export interface SettlementDeductionResponse {
  id: string
  category: SettlementDeductionCategory
  description: string
  amount: string | number
  createdAt: string
}

export interface ProducerSettlementResponse {
  id: string
  organizationId: string
  companyId: string
  branchId: string
  producerId: string
  settlementNumber: string
  cutoffDate: string
  status: ProducerSettlementStatus
  commissionRatePercent: string | number | null
  commissionFixedAmount: string | number | null
  grossProceedsAmount: string | number
  commissionAmount: string | number
  deductionsTotal: string | number
  netPayableAmount: string | number
  notes: string | null
  reviewReason: string | null
  flaggedForReviewAt: string | null
  createdByUserId: string
  confirmedByUserId: string | null
  confirmedAt: string | null
  reversedByUserId: string | null
  reversedAt: string | null
  reversalReason: string | null
  createdAt: string
  updatedAt: string
  lines: ProducerSettlementLineResponse[]
  deductions: SettlementDeductionResponse[]
}

export interface CreateProducerSettlementRequest {
  producerId: string
  cutoffDate: string
  commissionRatePercent: string | null
  commissionFixedAmount: string | null
  notes: string | null
}

export type UpdateProducerSettlementDraftRequest = Omit<CreateProducerSettlementRequest, 'producerId'>

export interface AddSettlementDeductionRequest {
  category: SettlementDeductionCategory
  description: string
  amount: string
}

export interface ReverseProducerSettlementRequest { reason: string }
