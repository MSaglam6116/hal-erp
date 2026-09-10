import { apiBlob, apiRequest } from '../../api/client'
import type { SubscriptionResponse } from '../subscription/types'
import type { CreateSubscriptionRequest, PlatformAuditPage, PlatformOrganization, PlatformProvisioningRequest, PlatformProvisioningResponse } from './types'
import type { PlatformProduct, ProductPrice, ProductRequest, PriceRequest, ProductStatus, AssignmentPreview, SubscriptionEvent, PlatformDashboard, OrganizationDetail, AuditFilters, PlatformPaymentSettings, PlatformPaymentSettingsRequest, SubscriptionOrder, SubscriptionOrderPage, SubscriptionOrderStatus } from './types'

export const platformApi = {
  dashboard: () => apiRequest<PlatformDashboard>('/api/platform/dashboard'),
  paymentSettings: () => apiRequest<PlatformPaymentSettings | null>('/api/platform/payment-settings'),
  updatePaymentSettings: (payload: PlatformPaymentSettingsRequest) => apiRequest<PlatformPaymentSettings>('/api/platform/payment-settings', { method: 'PUT', body: JSON.stringify(payload) }),
  subscriptionOrders: (status: SubscriptionOrderStatus | '', page = 0) => {
    const params = new URLSearchParams({ page: String(page), size: '25' })
    if (status) params.set('status', status)
    return apiRequest<SubscriptionOrderPage>(`/api/platform/subscription-orders?${params}`)
  },
  approveSubscriptionOrder: (id: string) => apiRequest<SubscriptionOrder>(`/api/platform/subscription-orders/${id}/approve`, { method: 'POST' }),
  rejectSubscriptionOrder: (id: string, reason: string) => apiRequest<SubscriptionOrder>(`/api/platform/subscription-orders/${id}/reject`, { method: 'POST', body: JSON.stringify({ reason }) }),
  subscriptionOrderReceipt: (id: string) => apiBlob(`/api/platform/subscription-orders/${id}/receipt`),
  detail: (id: string) => apiRequest<OrganizationDetail>(`/api/platform/organizations/${id}/detail`),
  products: (assignableOnly = false) => apiRequest<PlatformProduct[]>(`/api/platform/products?assignableOnly=${assignableOnly}`),
  createProduct: (payload: ProductRequest) => apiRequest<PlatformProduct>('/api/platform/products', { method: 'POST', body: JSON.stringify(payload) }),
  updateProduct: (id: string, payload: ProductRequest) => apiRequest<PlatformProduct>(`/api/platform/products/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  productStatus: (id: string, status: ProductStatus) => apiRequest<PlatformProduct>(`/api/platform/products/${id}/status`, { method: 'PATCH', body: JSON.stringify({ status }) }),
  removeDraft: (id: string) => apiRequest<void>(`/api/platform/products/${id}`, { method: 'DELETE' }),
  prices: (id: string) => apiRequest<ProductPrice[]>(`/api/platform/products/${id}/prices`),
  addPrice: (id: string, payload: PriceRequest) => apiRequest<ProductPrice>(`/api/platform/products/${id}/prices`, { method: 'POST', body: JSON.stringify(payload) }),
  preview: (id: string, startsAt: string) => apiRequest<AssignmentPreview>(`/api/platform/products/${id}/preview?startsAt=${encodeURIComponent(startsAt)}`),
  subscriptionHistory: (id: string) => apiRequest<SubscriptionEvent[]>(`/api/platform/organizations/${id}/subscription/events`),
  changeProduct: (id: string, productId: string) => apiRequest<SubscriptionResponse>(`/api/platform/organizations/${id}/subscription/product`, { method: 'POST', body: JSON.stringify({ productId }) }),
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
  audit: (page = 0, filters: AuditFilters = {}) => {
    const params = new URLSearchParams({ page: String(page), size: '25' })
    Object.entries(filters).forEach(([key, value]) => { if (value) params.set(key, value) })
    return apiRequest<PlatformAuditPage>(`/api/platform/audit-events?${params}`)
  }
}
