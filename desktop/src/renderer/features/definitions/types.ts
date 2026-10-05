import type { ProductOrigin } from '../products/catalog'
export type PartyType = 'INDIVIDUAL' | 'COMPANY'
export type UnitOfMeasure = 'KG' | 'PIECE' | 'CRATE' | 'BOX' | 'BAG' | 'BUNCH'
export type CustomerRiskStatus='NORMAL'|'WARNING'|'BLOCKED'
export interface CustomerRiskResponse{configuredStatus:CustomerRiskStatus;effectiveStatus:CustomerRiskStatus;reason:string|null;validFrom:string|null;validTo:string|null;expired:boolean;updatedByUserId:string|null;updatedByUsername:string|null;updatedAt:string|null}
export interface UpdateCustomerRiskRequest{status:CustomerRiskStatus;reason:string|null;validFrom:string|null;validTo:string|null}

export interface CustomerResponse {
  businessNumber: string;
  id: string; organizationId: string; customerType: PartyType; name: string
  nationalId: string | null; taxNumber: string | null; taxOffice: string | null
  phone: string | null; email: string | null; city: string | null; district: string | null
  address: string | null; active: boolean; createdAt: string; updatedAt: string;risk:CustomerRiskResponse
}
export interface CreateCustomerRequest extends Omit<CustomerResponse, 'id' | 'businessNumber' | 'organizationId' | 'active' | 'createdAt' | 'updatedAt'|'risk'> {}
export type UpdateCustomerRequest = Pick<CustomerResponse, 'name' | 'taxOffice' | 'phone' | 'email' | 'city' | 'district' | 'address'>

export interface ProducerResponse {
  businessNumber: string;
  id: string; organizationId: string; producerType: PartyType; name: string
  nationalId: string | null; taxNumber: string | null; taxOffice: string | null
  phone: string | null; email: string | null; city: string | null; district: string | null
  address: string | null; active: boolean; createdAt: string; updatedAt: string
}
export interface CreateProducerRequest extends Omit<ProducerResponse, 'id' | 'businessNumber' | 'organizationId' | 'active' | 'createdAt' | 'updatedAt'> {}
export type UpdateProducerRequest = Pick<ProducerResponse, 'name' | 'taxOffice' | 'phone' | 'email' | 'city' | 'district' | 'address'>

export interface ProductResponse extends ProductOrigin { id:string;organizationId:string;code:string;name:string;displayName:string;categoryId:string|null;category:string|null;varietyId:string|null;variety:string|null;gradeId:string|null;grade:string|null;defaultUnit:UnitOfMeasure;defaultVatRate:string;active:boolean;imageUrl:string|null;imageUpdatedAt:string|null;createdAt:string;updatedAt:string }
export interface CreateProductRequest { code:string;name:string;category:string|null;variety:string|null;grade:string|null;defaultUnit:UnitOfMeasure;defaultVatRate:string }
export type UpdateProductRequest = Pick<ProductResponse,'name'|'category'|'variety'|'grade'|'defaultUnit'|'defaultVatRate'>
export interface PageResponse<T>{content:T[];number:number;size:number;totalElements:number;totalPages:number;first:boolean;last:boolean}
export interface ProductCatalogOption{id:string;organizationId:string;type:'CATEGORY'|'VARIETY'|'GRADE';name:string;active:boolean;createdAt:string;updatedAt:string}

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
export interface CloneCommercialRuleRequest { code:string; name:string; effectiveFrom:string; effectiveTo:string|null; active:boolean }
export interface CommercialRuleOverlapResponse { id:string; code:string; name:string; transactionType:TransactionType; chargeType:ChargeType; effect:Effect; baseType:BaseType; autoApply:boolean; effectiveFrom:string; effectiveTo:string|null; active:boolean }
export interface CommercialRulePreviewRequest { transactionType:TransactionType; transactionDate:string; baseAmount:string }
export interface CommercialRulePreviewItemResponse { ruleId:string; code:string; name:string; chargeType:ChargeType; calculationType:CalculationType; effect:Effect; baseType:BaseType; ratePercent:string|null; fixedAmount:string|null; autoApply:boolean; baseAmount:string; amount:string; signedAmount:string }
export interface CommercialRulePreviewResponse { transactionType:TransactionType; transactionDate:string; baseAmount:string; matchingRules:CommercialRulePreviewItemResponse[]; totalCommercialAdjustment:string }
export interface CompanyResponse { id:string; organizationId:string; name:string; legalName:string|null; taxNumber:string|null; taxOffice:string|null; phone:string|null; email:string|null; active:boolean; createdAt:string; updatedAt:string }
export type CreateCompanyRequest = Pick<CompanyResponse,'name'|'legalName'|'taxNumber'|'taxOffice'|'phone'|'email'>
export type OperatingModePolicy = 'TRADER_ONLY' | 'COMMISSION_AGENT_ONLY' | 'MIXED'
export type BusinessMode = 'TRADER' | 'COMMISSION_AGENT'
export interface BranchResponse { id:string; companyId:string; name:string; code:string; city:string; district:string|null; address:string|null; phone:string|null; active:boolean; operatingModePolicy:OperatingModePolicy; defaultBusinessMode:BusinessMode; createdAt:string; updatedAt:string }
export type CreateBranchRequest = Pick<BranchResponse,'name'|'code'|'city'|'district'|'address'|'phone'>
