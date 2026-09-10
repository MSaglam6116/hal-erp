export type SubscriptionConfiguredStatus = 'ACTIVE' | 'SUSPENDED' | 'CANCELLED'
export type SubscriptionStatus = SubscriptionConfiguredStatus | 'EXPIRED'
export type SubscriptionDurationUnit = 'DAYS' | 'MONTHS'

export interface SubscriptionResponse {
  id: string
  organizationId: string
  organizationCode: string
  organizationName: string
  planCode: string
  productId: string
  productSku: string
  productName: string
  durationValue: number | null
  durationUnit: SubscriptionDurationUnit | null
  durationMonths: number | null
  priceId: string | null
  agreedNetAmount: number | null
  agreedVatRate: number | null
  agreedGrossAmount: number | null
  currency: string | null
  organizationActive: boolean
  remainingDays: number | null
  expirationState: 'ACTIVE' | 'EXPIRING_SOON' | 'CRITICAL' | 'EXPIRED' | 'SUSPENDED' | 'CANCELLED'
  configuredStatus: SubscriptionConfiguredStatus
  status: SubscriptionStatus
  startsAt: string
  endsAt: string | null
  lastExtendedAt: string | null
  suspendedAt: string | null
  cancelledAt: string | null
  usable: boolean
  blockedReason: string | null
  createdAt: string
  updatedAt: string
}

export interface TenantSubscriptionPrice {
  id: string
  netAmount: number
  vatRate: number
  grossAmount: number
  currency: string
  validFrom: string
  validUntil: string | null
}

export interface TenantSubscriptionProduct {
  id: string
  sku: string
  name: string
  shortDescription: string | null
  longDescription: string | null
  durationValue: number
  durationUnit: SubscriptionDurationUnit
  currentPrice: TenantSubscriptionPrice | null
}

export interface TenantSubscriptionOverview {
  currentSubscription: SubscriptionResponse | null
  packages: TenantSubscriptionProduct[]
}

export type SubscriptionOrderStatus = 'AWAITING_PAYMENT' | 'PAYMENT_REPORTED' | 'APPROVED' | 'REJECTED' | 'CANCELLED'
export interface SubscriptionOrder {
  id: string; orderReference: string; status: SubscriptionOrderStatus
  organizationId: string; organizationCode: string; organizationName: string
  productId: string; productSku: string; productName: string
  durationValue: number; durationUnit: SubscriptionDurationUnit
  priceId: string; netAmount: number; vatRate: number; vatAmount: number; grossAmount: number; currency: string
  accountHolderName: string; bankName: string; iban: string; accountDetails: string | null; instructionText: string
  tenantNote: string | null; transferDate: string | null; senderAccountName: string | null; paymentNote: string | null
  receiptAvailable: boolean; receiptOriginalName: string | null
  createdAt: string; submittedAt: string | null; reviewedAt: string | null; rejectionReason: string | null; cancelledAt: string | null
}
