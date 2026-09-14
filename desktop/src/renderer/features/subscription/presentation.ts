import type { SubscriptionDurationUnit, SubscriptionResponse, SubscriptionStatus } from './types'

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

export function subscriptionDurationLabel(value: number | null, unit: SubscriptionDurationUnit | null): string {
  if (value == null || unit == null) return 'Süre bilgisi yok'
  return unit === 'DAYS' ? `${value} gün` : `${value} ay`
}

export function subscriptionRemainingLabel(subscription: SubscriptionResponse): string {
  if (subscription.status === 'EXPIRED') return 'Süresi doldu'
  if (subscription.status === 'SUSPENDED') return 'Abonelik askıda'
  if (subscription.status === 'CANCELLED') return 'Abonelik iptal edildi'
  if (subscription.remainingDays == null) return 'Süresiz'
  return subscription.remainingDays <= 0 ? '1 günden az kaldı' : `${subscription.remainingDays} gün kaldı`
}

const money = new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
export function subscriptionMoney(value: number | null): string {
  return value == null ? 'Fiyat bilgisi yok' : `${money.format(value)} TL`
}
