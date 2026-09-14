export type AuditEntityType = 'GOODS_RECEIPT' | 'SALE' | 'CUSTOMER_COLLECTION' | 'PRODUCER_PAYMENT' |
  'STOCK_ADJUSTMENT' | 'STOCK_TRANSFER' | 'CUSTOMER' | 'PRODUCER' | 'PRODUCT' |
  'COMMERCIAL_RULE' | 'USER' | 'COMPANY' | 'BRANCH' | 'TREASURY_ACCOUNT' | 'TREASURY_TRANSFER' |
  'ORGANIZATION' | 'ORGANIZATION_SUBSCRIPTION' | 'SUBSCRIPTION_ORDER' | 'OPERATIONAL_NOTE' | 'OPERATIONAL_REMINDER'

export type AuditAction = 'CREATE' | 'UPDATE' | 'COMPLETE' | 'CANCEL' | 'REVERSE' |
  'ACTIVATE' | 'DEACTIVATE' | 'ACCESS_UPDATE' | 'PASSWORD_RESET' | 'PASSWORD_CHANGE'|'RISK_UPDATE'

export interface AuditEvent {
  id: string
  organizationId: string
  branchId: string | null
  branchCode: string | null
  branchName: string | null
  actorUserId: string | null
  actorUsername: string | null
  entityType: AuditEntityType
  entityId: string
  action: AuditAction
  occurredAt: string
  metadata: Record<string, string | number | boolean | null>
}

export interface AuditPageResponse {
  content: AuditEvent[]
  number: number
  size: number
  totalElements: number
  totalPages: number
  first: boolean
  last: boolean
}

export interface AuditFilters {
  from?: string
  to?: string
  actorUsername?: string
  branchId?: string
  entityType?: AuditEntityType
  action?: AuditAction
  page: number
  size: number
}
