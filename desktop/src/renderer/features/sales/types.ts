export type UnitOfMeasure = 'KG' | 'PIECE' | 'CRATE' | 'BOX' | 'BAG' | 'BUNCH'
export type SaleStatus = 'DRAFT' | 'COMPLETED' | 'CANCELLED'
export type CustomerRiskStatus='NORMAL'|'WARNING'|'BLOCKED'
export interface CustomerRiskResponse{configuredStatus:CustomerRiskStatus;effectiveStatus:CustomerRiskStatus;reason:string|null;validFrom:string|null;validTo:string|null;expired:boolean;updatedByUserId:string|null;updatedByUsername:string|null;updatedAt:string|null}
export type CommercialCalculationType = 'PERCENTAGE' | 'FIXED'
export type CommercialEffect = 'ADD' | 'DEDUCT'
export interface ManualCommercialRuleSummary { id:string; code:string; name:string; chargeType:'COMMISSION'|'MARKET_FEE'|'SERVICE_FEE'|'OTHER'; calculationType:CommercialCalculationType; effect:CommercialEffect; baseType:'SALE_SUBTOTAL'|'PURCHASE_SUBTOTAL'; ratePercent:string|number|null; fixedAmount:string|number|null; effectiveFrom:string; effectiveTo:string|null; active:boolean; currentlyValid?:boolean; invalidReason?:string|null }
export interface CommercialRulePreviewItem { ruleId:string; code:string; name:string; calculationType:CommercialCalculationType; effect:CommercialEffect; ratePercent:string|number|null; fixedAmount:string|number|null; autoApply:boolean; baseAmount:string|number; amount:string|number; signedAmount:string|number }
export interface CommercialRulePreviewResponse { baseAmount:string|number; matchingRules:CommercialRulePreviewItem[]; automaticCommercialAdjustment:string|number; manualCommercialAdjustment:string|number; totalCommercialAdjustment:string|number; calculatedTotal:string|number }

export interface CustomerResponse {
  businessNumber: string;
  id: string
  organizationId: string
  customerType: 'INDIVIDUAL' | 'COMPANY'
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
  risk:CustomerRiskResponse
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

export interface BranchInventoryResponse {
  productId: string
  productCode: string
  productName: string
  unit: UnitOfMeasure
  totalQuantity: string | number
}

export interface SaleAllocationResponse {
  id: string
  lotId: string
  lotNumber: string
  quantity: string | number
}

export interface SaleItemResponse {
  id: string
  productId: string
  quantity: string | number
  unit: UnitOfMeasure
  unitPrice: string | number
  lineTotal: string | number
  notes: string | null
  allocations: SaleAllocationResponse[]
}

export interface SaleChargeResponse {
  id: string
  chargeDefinitionId: string | null
  chargeCode: string
  chargeName: string
  chargeType: 'COMMISSION' | 'MARKET_FEE' | 'SERVICE_FEE' | 'OTHER'
  calculationType: CommercialCalculationType
  transactionType: 'SALE'
  effect: CommercialEffect
  baseType: 'SALE_SUBTOTAL'
  ratePercent: string | number | null
  fixedAmount: string | number | null
  baseAmount: string | number
  amount: string | number
  signedAmount: string | number
  createdAt: string
}

export interface SaleResponse {
  id: string
  organizationId: string
  companyId: string
  branchId: string
  customerId: string
  saleNumber: string
  saleDate: string
  status: SaleStatus
  notes: string | null
  subtotal: string | number
  chargeTotal: string | number
  totalAmount: string | number
  createdAt: string
  updatedAt: string
  items: SaleItemResponse[]
  charges: SaleChargeResponse[]
  selectedManualCommercialRules: ManualCommercialRuleSummary[]
}

export interface CreateSaleItemRequest {
  productId: string
  quantity: string
  unit: UnitOfMeasure
  unitPrice: string
  notes: string | null
}

export interface CreateSaleRequest {
  customerId: string
  saleDate: string
  notes: string | null
  items: CreateSaleItemRequest[]
  selectedManualCommercialRuleIds: string[]
}

export type UpdateSaleRequest = CreateSaleRequest

export interface EditableSaleItem {
  key: string
  productId: string
  quantity: string
  unit: UnitOfMeasure | ''
  unitPrice: string
  notes: string
}

export interface SaleFormValues {
  customerId: string
  saleNumber: string
  saleDate: string
  notes: string
  items: EditableSaleItem[]
  selectedManualCommercialRuleIds: string[]
}
export interface PageResponse<T> { content: T[]; number: number; totalElements: number; totalPages: number; first: boolean; last: boolean }

export interface LastPrice { productId: string; unit: string; unitPrice: string | number; saleDate: string; saleNumber: string }
