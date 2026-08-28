export type PartyType = 'INDIVIDUAL' | 'COMPANY'
export type UnitOfMeasure = 'KG' | 'PIECE' | 'CRATE' | 'BOX' | 'BAG'

export interface CustomerResponse {
  id: string; organizationId: string; customerType: PartyType; name: string
  nationalId: string | null; taxNumber: string | null; taxOffice: string | null
  phone: string | null; email: string | null; city: string | null; district: string | null
  address: string | null; active: boolean; createdAt: string; updatedAt: string
}
export interface CreateCustomerRequest extends Omit<CustomerResponse, 'id' | 'organizationId' | 'active' | 'createdAt' | 'updatedAt'> {}
export type UpdateCustomerRequest = Pick<CustomerResponse, 'name' | 'taxOffice' | 'phone' | 'email' | 'city' | 'district' | 'address'>

export interface ProducerResponse {
  id: string; organizationId: string; producerType: PartyType; name: string
  nationalId: string | null; taxNumber: string | null; taxOffice: string | null
  phone: string | null; email: string | null; city: string | null; district: string | null
  address: string | null; active: boolean; createdAt: string; updatedAt: string
}
export interface CreateProducerRequest extends Omit<ProducerResponse, 'id' | 'organizationId' | 'active' | 'createdAt' | 'updatedAt'> {}
export type UpdateProducerRequest = Pick<ProducerResponse, 'name' | 'taxOffice' | 'phone' | 'email' | 'city' | 'district' | 'address'>

export interface ProductResponse { id: string; organizationId: string; code: string; name: string; category: string | null; defaultUnit: UnitOfMeasure; active: boolean; createdAt: string; updatedAt: string }
export interface CreateProductRequest { code: string; name: string; category: string | null; defaultUnit: UnitOfMeasure }
export type UpdateProductRequest = Pick<ProductResponse, 'name' | 'category' | 'defaultUnit'>

export type ChargeType = 'COMMISSION' | 'MARKET_FEE' | 'SERVICE_FEE' | 'OTHER'
export type CalculationType = 'PERCENTAGE' | 'FIXED'
export type TransactionType = 'SALE' | 'GOODS_RECEIPT'
export type Effect = 'ADD' | 'DEDUCT'
export type BaseType = 'SALE_SUBTOTAL' | 'PURCHASE_SUBTOTAL'
export interface CommercialRuleResponse {
  id: string; organizationId: string; code: string; name: string; chargeType: ChargeType
  calculationType: CalculationType; ratePercent: string | null; fixedAmount: string | null
  transactionType: TransactionType | null; effect: Effect | null; baseType: BaseType | null
  autoApply: boolean | null; effectiveFrom: string | null; effectiveTo: string | null
  active: boolean; createdAt: string; updatedAt: string
}
export interface CreateCommercialRuleRequest {
  code: string; name: string; chargeType: ChargeType; calculationType: CalculationType
  ratePercent: string | null; fixedAmount: string | null; transactionType: TransactionType
  effect: Effect; baseType: BaseType; autoApply: boolean; effectiveFrom: string; effectiveTo: string | null
}
export interface CompanyResponse { id:string; organizationId:string; name:string; legalName:string|null; taxNumber:string|null; taxOffice:string|null; phone:string|null; email:string|null; active:boolean; createdAt:string; updatedAt:string }
export type CreateCompanyRequest = Pick<CompanyResponse,'name'|'legalName'|'taxNumber'|'taxOffice'|'phone'|'email'>
export interface BranchResponse { id:string; companyId:string; name:string; code:string; city:string; district:string|null; address:string|null; phone:string|null; active:boolean; createdAt:string; updatedAt:string }
export type CreateBranchRequest = Pick<BranchResponse,'name'|'code'|'city'|'district'|'address'|'phone'>
