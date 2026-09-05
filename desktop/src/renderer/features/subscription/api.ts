import { apiRequest } from '../../api/client'
import type { SubscriptionResponse } from './types'

export const subscriptionApi = {
  status: () => apiRequest<SubscriptionResponse>('/api/subscription/status')
}
