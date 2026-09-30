export type AuditEntityType = 'GOODS_RECEIPT' | 'CONSIGNMENT_RECEIPT' | 'SALE' | 'CUSTOMER_COLLECTION' |
  'PRODUCER_PAYMENT' | 'STOCK_ADJUSTMENT' | 'STOCK_TRANSFER' | 'CUSTOMER' | 'PRODUCER' | 'PRODUCT' |
  'COMMERCIAL_RULE' | 'USER' | 'COMPANY' | 'BRANCH' | 'TREASURY_ACCOUNT' | 'TREASURY_TRANSFER' |
  'OPERATIONAL_NOTE' | 'OPERATIONAL_REMINDER' | 'ORGANIZATION' | 'IMPORT_BATCH' | 'FINANCIAL_MOVEMENT' |
  'OPENING_INVENTORY' | 'PRODUCT_CATALOG_OPTION' | 'ORGANIZATION_SUBSCRIPTION' | 'PLATFORM_USER' | 'PLATFORM_PRODUCT' |
  'PLATFORM_PRODUCT_PRICE' | 'PLATFORM_PAYMENT_SETTINGS' | 'SUBSCRIPTION_ORDER' | 'HKS_ACCOUNT' |
  'HKS_WORKPLACE_MAPPING' | 'HKS_REFERENCE_SYNC' | 'HKS_PRODUCT_MAPPING' | 'HKS_INCOMING_OBSERVATION' |
  'HKS_INBOUND_SHIPMENT' | 'HKS_NOTIFICATION' | 'HKS_KUNYE' | 'HKS_LOT_ASSOCIATION' |
  'HKS_KUNYE_ALLOCATION' | 'HKS_RUSUM_ASSESSMENT' | 'PRODUCER_CONSIGNMENT_SETTLEMENT' |
  'EINVOICE_ACCOUNT' | 'EINVOICE_SUBMISSION'

export type AuditAction = 'CREATE' | 'UPDATE' | 'COMPLETE' | 'CANCEL' | 'REVERSE' |
  'ACTIVATE' | 'DEACTIVATE' | 'ACCESS_UPDATE' | 'PASSWORD_RESET' | 'PASSWORD_CHANGE' | 'RISK_UPDATE' |
  'VALIDATE' | 'CONFIRM' | 'IMPORT' | 'PROVISION' | 'CREDENTIAL_ROTATE' | 'SYNC' | 'VERIFY' | 'QUERY'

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
