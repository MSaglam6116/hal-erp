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

export type InboundShipmentStatus = 'DRAFT'|'REQUIRES_REVIEW'|'READY_FOR_VERIFICATION'|'VERIFIED'|'CONVERTED'|'CANCELLED'
export type InboundResolutionStatus = 'MATCHED'|'UNMATCHED'|'AMBIGUOUS'|'REQUIRES_REVIEW'
export type InboundVerificationStatus = 'PENDING'|'VERIFIED'
export type InboundReceiptType = 'PURCHASE'|'CONSIGNMENT'
export type InboundDiscrepancyReason = 'SHORTAGE'|'EXCESS'|'DAMAGED'|'REJECTED'|'WRONG_PRODUCT'|'QUALITY_REJECTION'|'UNIT_MISMATCH'|'OTHER'
export interface HksIncomingObservation { id:string; accountId:string; sourceOperation:string; observationSequence:number
  supersedesObservationId:string|null; remoteUniqueId:string|null; externalKunyeNo:string|null; notificationDateRaw:string|null
  vehiclePlate:string|null; documentNumber:string|null; senderName:string|null; producerName:string|null; ownerName:string|null
  productExternalId:string|null; varietyExternalId:string|null; productName:string|null; varietyName:string|null
  quantityUnitExternalId:string|null; quantityUnitName:string|null; declaredQuantity:string|number|null
  remainingQuantity:string|number|null; remotePurchasePrice:string|number|null; observedAt:string }
export interface InboundShipmentLine { id:string; sourceObservationId:string; externalKunyeNo:string|null
  remoteProductId:string|null; remoteVarietyId:string|null; remoteQuantityUnitId:string|null; productId:string|null
  productResolutionStatus:InboundResolutionStatus; declaredQuantity:string|number|null; declaredUnit:string|null
  measuredGrossWeight:string|number|null; measuredTareWeight:string|number|null; measuredNetWeight:string|number|null
  acceptedQuantity:string|number|null; rejectedQuantity:string|number|null; missingQuantity:string|number|null
  excessQuantity:string|number|null; discrepancyQuantity:string|number|null; discrepancyReason:InboundDiscrepancyReason|null
  verificationNote:string|null; verificationStatus:InboundVerificationStatus; verifiedAt:string|null }
export interface InboundShipmentDraft { id:string; accountId:string; branchId:string; workplaceMappingId:string|null
  producerId:string|null; status:InboundShipmentStatus; vehiclePlate:string|null; documentNumber:string|null
  notificationDateRaw:string|null; senderSummary:string|null; partyResolutionStatus:InboundResolutionStatus
  workplaceResolutionStatus:InboundResolutionStatus; ambiguousGrouping:boolean; remoteChangedAfterVerification:boolean
  convertedReceiptType:InboundReceiptType|null; convertedReceiptId:string|null; convertedAt:string|null
  verifiedAt:string|null; createdAt:string; sourceObservationIds:string[]; lines:InboundShipmentLine[] }
export interface HksIncomingImportResult { receivedCount:number; newObservationCount:number; replayCount:number
  changedObservationCount:number; truncated:boolean; observationIds:string[] }
export interface HksWorkplaceMapping { id:string; accountId:string; branchId:string; externalWorkplaceType:string
  externalId:string; displayNameSnapshot:string|null; verificationStatus:string; active:boolean }
export type HksNotificationStatus = 'DRAFT'|'READY'|'SENDING'|'RETRY_WAIT'|'CONFIRMED'|'FAILED_FINAL'|
  'UNKNOWN_OUTCOME'|'REQUIRES_REVIEW'|'CANCELLED_BEFORE_SEND'
export interface HksNotification { id:string; accountId:string; branchId:string; sourceType:string; sourceId:string
  commandVersion:number; status:HksNotificationStatus; attemptCount:number; nextAttemptAt:string|null
  lastErrorCategory:string|null; lastErrorCode:string|null; confirmedAt:string|null
  returnedUniqueId:string|null; returnedKunyeNo:string|null; returnedRusumMiktari:string|null
  createdAt:string; updatedAt:string }
export interface HksSubmissionAttempt { id:string; attemptNumber:number; claimedAt:string; dispatchStartedAt:string|null
  completedAt:string|null; deliveryCertainty:string; outcome:string|null; httpStatus:number|null
  returnedKunyeNo:string|null; returnedRusumMiktari:string|null; retryDecision:string|null
  failureCategory:string|null; failureCode:string|null }
export interface HksWriteRuntimeStatus { dispatchEnabled:boolean; schedulingEnabled:boolean }
