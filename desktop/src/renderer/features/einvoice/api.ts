import { apiRequest } from '../../api/client'
import type { EInvoiceAccount, EInvoiceConnectionTest, EInvoiceInvoiceRecord, EInvoiceRoutingDecision, EInvoiceSubmission, SaleInvoicePreview } from './types'

interface Credentials { username: string; password: string }

export const einvoiceApi = {
  accounts: () => apiRequest<EInvoiceAccount[]>('/api/einvoice/accounts'),
  createAccount: (label: string, environmentProfile: string | null, senderVkn: string, senderAlias: string,
      credentials: Credentials) => apiRequest<EInvoiceAccount>('/api/einvoice/accounts', {
    method: 'POST', body: JSON.stringify({ label, environmentProfile, senderVkn, senderAlias, credentials })
  }),
  rotateCredentials: (id: string, credentials: Credentials) =>
    apiRequest<EInvoiceAccount>(`/api/einvoice/accounts/${id}/credentials`, { method: 'POST', body: JSON.stringify(credentials) }),
  setEnabled: (id: string, enabled: boolean) => apiRequest<EInvoiceAccount>(`/api/einvoice/accounts/${id}/enabled`, {
    method: 'PATCH', body: JSON.stringify({ enabled })
  }),
  checkConnection: (id: string) => apiRequest<EInvoiceConnectionTest>(`/api/einvoice/accounts/${id}/connection-check`, { method: 'POST' }),
  submissions: () => apiRequest<EInvoiceSubmission[]>('/api/einvoice/submissions'),
  createSubmission: (payload: { accountId: string; invoiceNumber: string; invoiceUuid: string
      receiverVkn: string; receiverAlias: string; contentBase64: string }) =>
    apiRequest<EInvoiceSubmission>('/api/einvoice/submissions', { method: 'POST', body: JSON.stringify(payload) }),
  refreshStatus: (id: string) => apiRequest<EInvoiceSubmission>(`/api/einvoice/submissions/${id}/refresh-status`, { method: 'POST' }),
  fetchInvoice: (id: string) => apiRequest<EInvoiceInvoiceRecord[]>(`/api/einvoice/submissions/${id}/invoice`),
  cancelArchive: (id: string, reason: string) => apiRequest<EInvoiceSubmission>(`/api/einvoice/submissions/${id}/cancel-archive`, {
    method: 'POST', body: JSON.stringify({ reason })
  }),
  routingDecision: (saleId: string) => apiRequest<EInvoiceRoutingDecision>(`/api/einvoice/sales/${saleId}/routing-decision`),
  issueForSale: (saleId: string, contentBase64: string | null) => apiRequest<EInvoiceSubmission>(`/api/einvoice/sales/${saleId}/issue`, {
    method: 'POST', body: JSON.stringify({ contentBase64 })
  }),
  invoicePreview: (saleId: string) => apiRequest<SaleInvoicePreview>(`/api/einvoice/sales/${saleId}/invoice-preview`)
}
