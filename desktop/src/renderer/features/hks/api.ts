import { apiRequest } from '../../api/client'
import type { HksAccount, HksHealth, HksIncomingImportResult, HksIncomingObservation, HksNotification, HksSubmissionAttempt, HksWriteRuntimeStatus, HksQueryResult, HksQueryType, HksReferenceSync, InboundDiscrepancyReason, InboundReceiptType, InboundShipmentDraft } from './types'

interface Credentials { username:string; password:string; servicePassword:string }
export const hksApi = {
  accounts: () => apiRequest<HksAccount[]>('/api/hks/accounts'),
  createAccount: (label:string,environmentProfile:string|null,credentials:Credentials) =>
    apiRequest<HksAccount>('/api/hks/accounts',{method:'POST',body:JSON.stringify({label,environmentProfile,credentials})}),
  rotateCredentials: (id:string, credentials:Credentials) =>
    apiRequest<HksAccount>(`/api/hks/accounts/${id}/credentials`,{method:'POST',body:JSON.stringify(credentials)}),
  setEnabled: (id:string,enabled:boolean) => apiRequest<HksAccount>(`/api/hks/accounts/${id}/enabled`,{
    method:'PATCH',body:JSON.stringify({enabled})}),
  forceReadOnly: (id:string) => apiRequest<HksAccount>(`/api/hks/accounts/${id}/mode`,{
    method:'PATCH',body:JSON.stringify({mode:'READ_ONLY',currentPassword:null})}),
  setAccountMode: (id:string,mode:'READ_ONLY'|'READ_WRITE',currentPassword:string|null=null) => apiRequest<HksAccount>(`/api/hks/accounts/${id}/mode`,{
    method:'PATCH',body:JSON.stringify({mode,currentPassword})}),
  notifications: () => apiRequest<HksNotification[]>('/api/hks/notifications'),
  notificationAttempts: (id:string) => apiRequest<HksSubmissionAttempt[]>(`/api/hks/notifications/${id}/attempts`),
  writeRuntimeStatus: () => apiRequest<HksWriteRuntimeStatus>('/api/hks/notifications/runtime-write-status'),
  approveNotification: (id:string) => apiRequest<HksNotification>(`/api/hks/notifications/${id}/approve`,{method:'POST'}),
  cancelNotification: (id:string,reason:string) => apiRequest<HksNotification>(`/api/hks/notifications/${id}/cancel`,{
    method:'POST',body:JSON.stringify({reason})}),
  reconcileNotification: (id:string) => apiRequest<HksNotification>(`/api/hks/notifications/${id}/reconcile`,{method:'POST'}),
  approveSafeRetry: (id:string,reason:string) => apiRequest<HksNotification>(`/api/hks/notifications/${id}/safe-retry-approval`,{
    method:'POST',body:JSON.stringify({reason})}),
  health: (id:string) => apiRequest<HksHealth>(`/api/hks/accounts/${id}/connection-check`,{method:'POST'}),
  sync: (id:string,dataset:string,criteria:Record<string,string>) => apiRequest<HksReferenceSync>(
    `/api/hks/accounts/${id}/references/${dataset}/sync`,{method:'POST',body:JSON.stringify({criteria})}),
  query: (id:string,type:HksQueryType,criteria:Record<string,string>) => apiRequest<HksQueryResult>(
    `/api/hks/accounts/${id}/queries/${type}`,{method:'POST',body:JSON.stringify({criteria})}),
  incomingAccounts: () => apiRequest<HksAccount[]>('/api/hks/incoming/accounts'),
  importIncoming: (accountId:string,from:string,to:string) => apiRequest<HksIncomingImportResult>(
    `/api/hks/accounts/${accountId}/incoming/import`,{method:'POST',body:JSON.stringify({from,to})}),
  incomingObservations: (accountId:string,limit=200) => apiRequest<HksIncomingObservation[]>(
    `/api/hks/accounts/${accountId}/incoming/observations?limit=${limit}`),
  createInboundDraft: (accountId:string,branchId:string,observationIds:string[]) => apiRequest<InboundShipmentDraft>(
    `/api/hks/accounts/${accountId}/inbound-drafts`,{method:'POST',body:JSON.stringify({branchId,observationIds})}),
  inboundDrafts: (branchId:string,status='') => apiRequest<InboundShipmentDraft[]>(
    `/api/hks/inbound-drafts?branchId=${branchId}${status?`&status=${status}`:''}`),
  inboundDraft: (id:string) => apiRequest<InboundShipmentDraft>(`/api/hks/inbound-drafts/${id}`),
  resolveInbound: (id:string,producerId:string|null) => apiRequest<InboundShipmentDraft>(
    `/api/hks/inbound-drafts/${id}/resolution`,{method:'PUT',body:JSON.stringify({producerId,workplaceMappingId:null})}),
  verifyInboundLine: (draftId:string,lineId:string,payload:{measuredGrossWeight:string|null;measuredTareWeight:string|null
    measuredNetWeight:string|null;acceptedQuantity:string;rejectedQuantity:string|null
    discrepancyReason:InboundDiscrepancyReason|null;note:string|null}) => apiRequest<InboundShipmentDraft>(
      `/api/hks/inbound-drafts/${draftId}/lines/${lineId}/physical-verification`,{method:'PUT',body:JSON.stringify(payload)}),
  enrichBulkKunye: (id:string) => apiRequest<InboundShipmentDraft>(`/api/hks/inbound-drafts/${id}/enrich/toplu-kunye`,{method:'POST'}),
  enrichNotificationLabel: (id:string) => apiRequest<InboundShipmentDraft>(`/api/hks/inbound-drafts/${id}/enrich/bildirim-etiket`,{method:'POST'}),
  acknowledgeRemoteChange: (id:string) => apiRequest<InboundShipmentDraft>(`/api/hks/inbound-drafts/${id}/acknowledge-remote-change`,{method:'POST'}),
  convertInbound: (id:string,receiptType:InboundReceiptType,receiptDate:string) => apiRequest<InboundShipmentDraft>(
    `/api/hks/inbound-drafts/${id}/convert`,{method:'POST',body:JSON.stringify({receiptType,receiptDate})}),
  cancelInbound: (id:string,reason:string) => apiRequest<InboundShipmentDraft>(
    `/api/hks/inbound-drafts/${id}/cancel`,{method:'POST',body:JSON.stringify({reason})})
}
