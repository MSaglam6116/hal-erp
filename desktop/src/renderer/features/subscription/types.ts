export type SubscriptionConfiguredStatus = 'ACTIVE' | 'SUSPENDED' | 'CANCELLED'
export type SubscriptionStatus = SubscriptionConfiguredStatus | 'EXPIRED'

export interface SubscriptionResponse {
  id: string
  organizationId: string
  organizationCode: string
  organizationName: string
  planCode: string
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
