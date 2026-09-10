import type { SubscriptionDurationUnit, SubscriptionOrder, SubscriptionOrderStatus, SubscriptionResponse } from '../subscription/types'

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
  subscriptionProductId: string
  subscriptionStartsAt: string
}

export interface PlatformProvisioningResponse {
  organizationId: string
  companyId: string
  branchId: string
  adminUserId: string
  subscription: SubscriptionResponse
}

export interface CreateSubscriptionRequest { productId: string; startsAt: string }

export interface PlatformAuditEvent {
  id: string
  organizationId: string | null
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

export type ProductStatus = 'DRAFT' | 'ACTIVE' | 'INACTIVE' | 'ARCHIVED'
export interface ProductPrice {
  id: string; productId: string; netAmount: number; vatRate: number; grossAmount: number
  currency: string; validFrom: string; validUntil: string | null; createdAt: string
}
export interface PlatformProduct {
  id: string; sku: string; productFamily: 'HAL_ERP_SUBSCRIPTION'; name: string
  shortDescription: string | null; longDescription: string | null; status: ProductStatus
  visible: boolean; sortOrder: number; durationValue: number | null; durationUnit: SubscriptionDurationUnit | null
  durationMonths: number | null; firstSoldAt: string | null
  createdAt: string; updatedAt: string; version: number; deletable: boolean; currentPrice: ProductPrice | null
}
export interface ProductRequest {
  sku: string; name: string; shortDescription: string | null; longDescription: string | null
  durationValue: number; durationUnit: SubscriptionDurationUnit; sortOrder: number; visible: boolean; version?: number
}
export interface PriceRequest { netAmount: string; vatRate: string; currency: string; validFrom: string; validUntil: string | null }
export interface AssignmentPreview { product: PlatformProduct; startsAt: string; endsAt: string }
export interface SubscriptionEvent {
  id: string; eventType: string; occurredAt: string; actorPlatformUserId: string | null
  previousState: Record<string, unknown> | null; currentState: Record<string, unknown>
}
export interface PlatformDashboard {
  activeOrganizations: number; activeSubscriptions: number; expiringSoon: number; suspended: number; pendingSubscriptionOrders: number
  upcomingExpirations: SubscriptionResponse[]
  recentOrganizations: { id: string; code: string; name: string; active: boolean; createdAt: string }[]
  recentActions: PlatformAuditEvent[]; asOf: string
}
export interface OrganizationDetail {
  organization: PlatformOrganization
  companies: { id: string; name: string; legalName: string | null; active: boolean }[]
  branches: { id: string; companyId: string; code: string; name: string; city: string; active: boolean }[]
  activeAdministrators: number
}
export interface AuditFilters { organizationId?: string; from?: string; to?: string; action?: string; username?: string }
export interface PlatformPaymentSettings {
  id: string; accountHolderName: string; bankName: string; iban: string; accountDetails: string | null
  instructionText: string; active: boolean; createdAt: string; updatedAt: string; version: number
}
export interface PlatformPaymentSettingsRequest {
  accountHolderName: string; bankName: string; iban: string; accountDetails: string | null
  instructionText: string; active: boolean; version: number | null
}
export interface SubscriptionOrderPage {
  content: SubscriptionOrder[]; number: number; totalElements: number; totalPages: number; first: boolean; last: boolean
}
export type { SubscriptionOrder, SubscriptionOrderStatus }
