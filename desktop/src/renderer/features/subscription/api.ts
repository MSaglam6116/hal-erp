import { apiBlob, apiRequest } from '../../api/client'
import type { SubscriptionOrder, SubscriptionResponse, TenantSubscriptionOverview } from './types'

export const subscriptionApi = {
  status: () => apiRequest<SubscriptionResponse>('/api/subscription/status'),
  overview: () => apiRequest<TenantSubscriptionOverview>('/api/subscription/overview'),
  orders: () => apiRequest<SubscriptionOrder[]>('/api/subscription/orders'),
  createOrder: (productId: string, tenantNote: string | null) => apiRequest<SubscriptionOrder>('/api/subscription/orders', {
    method: 'POST', body: JSON.stringify({ productId, tenantNote })
  }),
  reportPayment: (id: string, values: { transferDate: string; senderAccountName: string; paymentNote: string; acknowledged: boolean; receipt: File | null }) => {
    const body = new FormData()
    body.set('transferDate', values.transferDate)
    body.set('senderAccountName', values.senderAccountName)
    body.set('paymentNote', values.paymentNote)
    body.set('acknowledged', String(values.acknowledged))
    if (values.receipt) body.set('receipt', values.receipt)
    return apiRequest<SubscriptionOrder>(`/api/subscription/orders/${id}/payment-report`, { method: 'POST', body })
  },
  cancelOrder: (id: string) => apiRequest<SubscriptionOrder>(`/api/subscription/orders/${id}/cancel`, { method: 'POST' }),
  receipt: (id: string) => apiBlob(`/api/subscription/orders/${id}/receipt`)
}
