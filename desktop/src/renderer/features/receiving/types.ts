export type ProducerType = 'INDIVIDUAL' | 'COMPANY'
export type UnitOfMeasure = 'KG' | 'PIECE' | 'CRATE' | 'BOX' | 'BAG' | 'BUNCH'
export type GoodsReceiptStatus = 'DRAFT' | 'COMPLETED' | 'CANCELLED' | 'REVERSED'
export type ConsignmentReceiptStatus = 'DRAFT' | 'COMPLETED' | 'REVERSED'
export type CommercialCalculationType = 'PERCENTAGE' | 'FIXED'
export type CommercialEffect = 'ADD' | 'DEDUCT'
export interface ManualCommercialRuleSummary { id:string; code:string; name:string; chargeType:'COMMISSION'|'MARKET_FEE'|'SERVICE_FEE'|'OTHER'; calculationType:CommercialCalculationType; effect:CommercialEffect; baseType:'SALE_SUBTOTAL'|'PURCHASE_SUBTOTAL'; ratePercent:string|number|null; fixedAmount:string|number|null; effectiveFrom:string; effectiveTo:string|null; active:boolean; currentlyValid?:boolean; invalidReason?:string|null }
export interface CommercialRulePreviewItem { ruleId:string; code:string; name:string; calculationType:CommercialCalculationType; effect:CommercialEffect; ratePercent:string|number|null; fixedAmount:string|number|null; autoApply:boolean; baseAmount:string|number; amount:string|number; signedAmount:string|number }
export interface CommercialRulePreviewResponse { baseAmount:string|number; matchingRules:CommercialRulePreviewItem[]; automaticCommercialAdjustment:string|number; manualCommercialAdjustment:string|number; totalCommercialAdjustment:string|number; calculatedTotal:string|number }

export interface ProducerResponse {
  businessNumber: string;
  id: string
  organizationId: string
  producerType: ProducerType
  name: string
  nationalId: string | null
  taxNumber: string | null
  taxOffice: string | null
  phone: string | null
  email: string | null
  city: string | null
  district: string | null
  address: string | null
  active: boolean
  createdAt: string
  updatedAt: string
}

export interface ProductResponse {
  id: string
  organizationId: string
  code: string
  name: string
  category: string | null
  defaultUnit: UnitOfMeasure
  active: boolean
  createdAt: string
  updatedAt: string
}

export interface GoodsReceiptItemResponse {
  id: string
  productId: string
  quantity: string | number
  unit: UnitOfMeasure
  unitWeightKg: string | number | null
  grossWeightKg: string | number | null
  tareWeightKg: string | number | null
  netWeightKg: string | number | null
  unitCost: string | number | null
  notes: string | null
}

export interface GoodsReceiptChargeResponse {
  id: string
  chargeDefinitionId: string | null
  chargeCode: string
  chargeName: string
  chargeType: 'COMMISSION' | 'MARKET_FEE' | 'SERVICE_FEE' | 'OTHER'
  calculationType: CommercialCalculationType
  transactionType: 'GOODS_RECEIPT'
  effect: CommercialEffect
  baseType: 'PURCHASE_SUBTOTAL'
  ratePercent: string | number | null
  fixedAmount: string | number | null
  baseAmount: string | number
  amount: string | number
  signedAmount: string | number
  createdAt: string
}

export interface GoodsReceiptResponse {
  id: string
  organizationId: string
  companyId: string
  branchId: string
  producerId: string
  receiptNumber: string
  receiptDate: string
  status: GoodsReceiptStatus
  notes: string | null
  purchaseSubtotal: string | number | null
  chargeTotal: string | number
  producerPayableAmount: string | number | null
  createdAt: string
  updatedAt: string
  items: GoodsReceiptItemResponse[]
  charges: GoodsReceiptChargeResponse[]
  selectedManualCommercialRules: ManualCommercialRuleSummary[]
}

export interface CreateGoodsReceiptItemRequest {
  productId: string
  quantity: string
  unit: UnitOfMeasure
  unitWeightKg: string | null
  grossWeightKg: string | null
  tareWeightKg: string | null
  netWeightKg: string | null
  unitCost: string
  notes: string | null
}

export interface CreateGoodsReceiptRequest {
  producerId: string
  receiptDate: string
  notes: string | null
  items: CreateGoodsReceiptItemRequest[]
  selectedManualCommercialRuleIds: string[]
}

export type UpdateGoodsReceiptRequest = CreateGoodsReceiptRequest

export interface ConsignmentReceiptItemResponse {
  id: string
  productId: string
  quantity: string | number
  unit: UnitOfMeasure
  unitWeightKg: string | number | null
  grossWeightKg: string | number | null
  tareWeightKg: string | number | null
  netWeightKg: string | number | null
  notes: string | null
}

export interface ConsignmentReceiptResponse {
  id: string
  organizationId: string
  companyId: string
  branchId: string
  producerId: string
  receiptNumber: string
  receiptDate: string
  status: ConsignmentReceiptStatus
  notes: string | null
  createdByUserId: string
  completedByUserId: string | null
  completedAt: string | null
  reversedByUserId: string | null
  reversedAt: string | null
  reversalReason: string | null
  createdAt: string
  updatedAt: string
  items: ConsignmentReceiptItemResponse[]
}

export interface ConsignmentReceiptItemRequest {
  productId: string
  quantity: string
  unit: UnitOfMeasure
  unitWeightKg: string | null
  grossWeightKg: string | null
  tareWeightKg: string | null
  netWeightKg: string | null
  notes: string | null
}

export interface ConsignmentReceiptRequest {
  producerId: string
  receiptDate: string
  notes: string | null
  items: ConsignmentReceiptItemRequest[]
}

export interface GoodsReceiptFormValues {
  producerId: string
  receiptNumber: string
  receiptDate: string
  notes: string
  items: EditableReceiptItem[]
  selectedManualCommercialRuleIds: string[]
}

export interface EditableReceiptItem {
  key: string
  productId: string
  quantity: string
  unit: UnitOfMeasure | ''
  unitCost: string
  unitWeightKg: string
  grossWeightKg: string
  tareWeightKg: string
  netWeightKg: string
  notes: string
}
export interface PageResponse<T> { content: T[]; number: number; totalElements: number; totalPages: number; first: boolean; last: boolean }
