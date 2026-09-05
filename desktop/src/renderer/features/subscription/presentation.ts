import type { SubscriptionStatus } from './types'

export const subscriptionStatusLabels: Record<SubscriptionStatus, string> = {
  ACTIVE: 'Aktif',
  SUSPENDED: 'Askıda',
  EXPIRED: 'Süresi Dolmuş',
  CANCELLED: 'İptal Edilmiş'
}

export function subscriptionStatusClass(status: SubscriptionStatus): string {
  if (status === 'ACTIVE') return 'status-active'
  if (status === 'SUSPENDED') return 'status-suspended'
  if (status === 'EXPIRED') return 'status-expired'
  return 'status-cancelled'
}
