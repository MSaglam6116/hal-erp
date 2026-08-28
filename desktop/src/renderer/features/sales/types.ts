export type UnitOfMeasure = 'KG' | 'PIECE' | 'CRATE' | 'BOX' | 'BAG'
export type SaleStatus = 'DRAFT' | 'COMPLETED' | 'CANCELLED'
export type CommercialCalculationType = 'PERCENTAGE' | 'FIXED'
export type CommercialEffect = 'ADD' | 'DEDUCT'

export interface CustomerResponse {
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
  saleNumber: string
  saleDate: string
  notes: string | null
  items: CreateSaleItemRequest[]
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
}
