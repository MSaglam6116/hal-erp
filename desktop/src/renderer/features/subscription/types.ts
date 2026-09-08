export type SubscriptionConfiguredStatus = 'ACTIVE' | 'SUSPENDED' | 'CANCELLED'
export type SubscriptionStatus = SubscriptionConfiguredStatus | 'EXPIRED'

export interface SubscriptionResponse {
  id: string
  organizationId: string
  organizationCode: string
  organizationName: string
  planCode: string
  productId: string
  productSku: string
  productName: string
  durationMonths: number | null
  priceId: string | null
  agreedNetAmount: number | null
  agreedVatRate: number | null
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
