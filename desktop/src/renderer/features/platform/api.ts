import { apiRequest } from '../../api/client'
import type { SubscriptionResponse } from '../subscription/types'
import type { CreateSubscriptionRequest, PlatformAuditPage, PlatformOrganization, PlatformProvisioningRequest, PlatformProvisioningResponse } from './types'

export const platformApi = {
  organizations: () => apiRequest<PlatformOrganization[]>('/api/platform/organizations'),
  organization: (id: string) => apiRequest<PlatformOrganization>(`/api/platform/organizations/${id}`),
  provision: (payload: PlatformProvisioningRequest) => apiRequest<PlatformProvisioningResponse>('/api/platform/organizations', {
    method: 'POST', body: JSON.stringify(payload)
  }),
  setOrganizationActive: (id: string, active: boolean) => apiRequest<PlatformOrganization>(`/api/platform/organizations/${id}/active`, {
    method: 'PATCH', body: JSON.stringify({ active })
  }),
  subscriptions: () => apiRequest<SubscriptionResponse[]>('/api/platform/subscriptions'),
  createSubscription: (organizationId: string, payload: CreateSubscriptionRequest) => apiRequest<SubscriptionResponse>(`/api/platform/organizations/${organizationId}/subscription`, {
    method: 'POST', body: JSON.stringify(payload)
  }),
  extendSubscription: (organizationId: string, endsAt: string) => apiRequest<SubscriptionResponse>(`/api/platform/organizations/${organizationId}/subscription/extend`, {
    method: 'POST', body: JSON.stringify({ endsAt })
  }),
  suspendSubscription: (organizationId: string) => apiRequest<SubscriptionResponse>(`/api/platform/organizations/${organizationId}/subscription/suspend`, { method: 'POST' }),
  reactivateSubscription: (organizationId: string) => apiRequest<SubscriptionResponse>(`/api/platform/organizations/${organizationId}/subscription/reactivate`, { method: 'POST' }),
  cancelSubscription: (organizationId: string) => apiRequest<SubscriptionResponse>(`/api/platform/organizations/${organizationId}/subscription/cancel`, { method: 'POST' }),
  audit: (page = 0) => apiRequest<PlatformAuditPage>(`/api/platform/audit-events?page=${page}&size=25`)
}
