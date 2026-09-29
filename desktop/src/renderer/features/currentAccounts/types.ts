export type PartyType = 'CUSTOMER' | 'PRODUCER'
export type PaymentMethod = 'CASH' | 'BANK_TRANSFER' | 'CREDIT_CARD' | 'OTHER'
export type CustomerRiskStatus='NORMAL'|'WARNING'|'BLOCKED'
export interface CustomerRiskResponse{configuredStatus:CustomerRiskStatus;effectiveStatus:CustomerRiskStatus;reason:string|null;validFrom:string|null;validTo:string|null;expired:boolean;updatedByUserId:string|null;updatedByUsername:string|null;updatedAt:string|null}
export type { TreasuryAccount as TreasuryAccountResponse, TreasuryAccountType } from '../treasury/types'
export type FinancialMovementType = 'CUSTOMER_SALE' | 'CUSTOMER_COLLECTION' | 'CUSTOMER_SALE_REVERSAL' |
  'CUSTOMER_COLLECTION_REVERSAL' | 'CUSTOMER_OPENING_BALANCE' | 'CUSTOMER_OPENING_BALANCE_REVERSAL' |
  'PRODUCER_PURCHASE' | 'PRODUCER_PAYMENT' | 'PRODUCER_PURCHASE_REVERSAL' |
  'PRODUCER_PAYMENT_REVERSAL' | 'PRODUCER_OPENING_BALANCE' | 'PRODUCER_OPENING_BALANCE_REVERSAL' |
  'PRODUCER_SETTLEMENT' | 'PRODUCER_SETTLEMENT_REVERSAL'

export interface PartyBalanceResponse { partyId: string; partyType: PartyType; balance: string | number; currency: 'TRY' }
export interface FinancialMovementResponse {
  id: string; movementType: FinancialMovementType; amount: string | number; movementDate: string
  referenceType: string; referenceId: string; businessReference: string | null; description: string | null
  reversalOfMovementId: string | null; cancellable: boolean; createdAt: string
}
export interface PageResponse<T> {
  content: T[]; number: number; size: number; totalElements: number; totalPages: number
  first: boolean; last: boolean; empty: boolean
}
export interface FinancialStatementResponse {
  partyId: string; partyType: PartyType; from: string | null; to: string | null
  movementType: FinancialMovementType | null; openingBalance: string | number
  periodMovementTotal: string | number; closingBalance: string | number; currency: 'TRY'
  movements: PageResponse<FinancialMovementResponse>
}
export interface CustomerResponse {
  businessNumber: string;
  id: string; organizationId: string; customerType: 'INDIVIDUAL' | 'COMPANY'; name: string
  nationalId: string | null; taxNumber: string | null; taxOffice: string | null
  phone: string | null; email: string | null; city: string | null; district: string | null
  address: string | null; active: boolean; createdAt: string; updatedAt: string;risk:CustomerRiskResponse
}
export interface ProducerResponse {
  businessNumber: string;
  id: string; organizationId: string; producerType: 'INDIVIDUAL' | 'COMPANY'; name: string
  nationalId: string | null; taxNumber: string | null; taxOffice: string | null
  phone: string | null; email: string | null; city: string | null; district: string | null
  address: string | null; active: boolean; createdAt: string; updatedAt: string
}
export interface CreateCollectionRequest {
  branchId: string; treasuryAccountId: string; amount: string; collectionDate: string; paymentMethod: PaymentMethod
  referenceNumber: string | null; notes: string | null
}
export interface CreateProducerPaymentRequest {
  branchId: string; treasuryAccountId: string; amount: string; paymentDate: string; paymentMethod: PaymentMethod
  referenceNumber: string | null; notes: string | null
}
export interface FinancialTransactionResponse {
  businessNumber: string;
  id: string; organizationId: string; companyId: string; branchId: string; amount: string | number
  treasuryAccountId: string | null; treasuryAccountCode: string | null; treasuryAccountName: string | null
  paymentMethod: PaymentMethod; referenceNumber: string | null; notes: string | null
  status: 'COMPLETED' | 'CANCELLED'; createdAt: string; updatedAt: string
}
