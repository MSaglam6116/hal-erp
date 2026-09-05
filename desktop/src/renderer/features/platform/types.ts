import type { SubscriptionResponse } from '../subscription/types'

export interface PlatformOrganization {
  id: string
  code: string
  name: string
  active: boolean
  branchCount: number
  userCount: number
  subscription: SubscriptionResponse | null
  createdAt: string
  updatedAt: string
}

export interface PlatformProvisioningRequest {
  organizationCode: string
  organizationName: string
  companyName: string
  companyLegalName: string | null
  companyTaxNumber: string | null
  companyTaxOffice: string | null
  companyPhone: string | null
  companyEmail: string | null
  branchCode: string
  branchName: string
  branchCity: string
  branchDistrict: string | null
  branchAddress: string | null
  branchPhone: string | null
  adminUsername: string
  adminEmail: string | null
  adminPassword: string
  adminFirstName: string
  adminLastName: string
  subscriptionPlanCode: string
  subscriptionStartsAt: string
  subscriptionEndsAt: string
}

export interface PlatformProvisioningResponse {
  organizationId: string
  companyId: string
  branchId: string
  adminUserId: string
  subscription: SubscriptionResponse
}

export interface CreateSubscriptionRequest { planCode: string; startsAt: string; endsAt: string }

export interface PlatformAuditEvent {
  id: string
  organizationId: string
  actorUsername: string | null
  entityType: string
  entityId: string
  action: string
  occurredAt: string
  metadata: Record<string, unknown>
}

export interface PlatformAuditPage {
  content: PlatformAuditEvent[]
  number: number
  totalElements: number
  totalPages: number
  first: boolean
  last: boolean
}
