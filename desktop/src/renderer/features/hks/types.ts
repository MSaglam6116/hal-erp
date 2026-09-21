export type HksAccountMode = 'READ_ONLY' | 'READ_WRITE'
export type HksHealthStatus = 'NOT_CHECKED' | 'HEALTHY' | 'UNHEALTHY'
export interface HksAccount {
  id: string; organizationId: string; label: string; environmentProfile: string | null
  accountMode: HksAccountMode; enabled: boolean; healthStatus: HksHealthStatus
  lastHealthCheckAt: string | null; lastHealthErrorCategory: string | null
  lastHealthErrorCode: string | null; lastHealthLatencyMs: number | null
  configured: boolean; usernameConfigured: boolean; passwordConfigured: boolean
  servicePasswordConfigured: boolean; credentialKeyVersion: number; credentialVersion: number
  credentialsUpdatedAt: string; createdAt: string; updatedAt: string
}
export interface HksHealth { accountId: string; status: HksHealthStatus; lastCheckedAt: string
  safeErrorCategory: string | null; safeRemoteErrorCode: string | null; latencyMs: number | null }
export type HksSyncStatus = 'NEVER_SYNCED' | 'FRESH' | 'STALE' | 'SYNC_FAILED'
export interface HksReferenceEntry { id:string; dataset:string; externalId:string; parentExternalId:string|null
  code:string|null; displayName:string|null; currentlyObserved:boolean; firstSeenAt:string; lastSeenAt:string }
export interface HksReferenceSync { dataset:string; criteriaKey:string; status:HksSyncStatus
  lastAttemptAt:string|null; lastSuccessfulSyncAt:string|null; lastFailureCategory:string|null
  lastRemoteErrorCode:string|null; cachedEntryCount:number; entries:HksReferenceEntry[] }
export type HksQueryType = 'REGISTERED_PERSON'|'REFERENCE_KUNYES'|'OUTGOING_NOTIFICATIONS'|
  'INCOMING_NOTIFICATIONS'|'BULK_KUNYE'|'NOTIFICATION_LABEL'
export interface HksQueryValue { presence:'VALUE'|'NIL'; lexicalValue:string|null; decimalValue:string|number|null }
export interface HksQueryRow { externalIdentity:string|null; values:Record<string,HksQueryValue> }
export interface HksQueryResult { queryType:HksQueryType; readOnly:true; truncated:boolean
  remoteErrorCodes:string[]; rows:HksQueryRow[] }
