import type { ProductPrice, ProductStatus } from './types'
import type { SubscriptionResponse } from '../subscription/types'

export const productStatusLabels: Record<ProductStatus, string> = { DRAFT: 'Taslak', ACTIVE: 'Aktif', INACTIVE: 'Pasif', ARCHIVED: 'Arşiv' }
export const expirationLabels: Record<SubscriptionResponse['expirationState'], string> = { ACTIVE: 'Aktif', EXPIRING_SOON: 'Yakında bitiyor', CRITICAL: 'Son 7 gün', EXPIRED: 'Süresi dolmuş', SUSPENDED: 'Askıda', CANCELLED: 'İptal edilmiş' }
export const lifecycleLabels: Record<string, string> = { MIGRATED: 'Geçmiş kayıt aktarıldı', CREATED: 'Abonelik oluşturuldu', ACTIVATED: 'Aktifleştirildi', EXTENDED: 'Süre uzatıldı', PRODUCT_CHANGED: 'Paket değiştirildi', SUSPENDED: 'Askıya alındı', REACTIVATED: 'Yeniden aktifleştirildi', CANCELLED: 'İptal edildi', ORDER_APPROVED: 'Sipariş onaylandı' }
export const auditActionLabels: Record<string, string> = { CREATE: 'Oluşturma', UPDATE: 'Güncelleme', ACTIVATE: 'Aktifleştirme', DEACTIVATE: 'Pasife alma', CANCEL: 'İptal', PROVISION: 'Organizasyon kurulumu' }
export function money(value: number): string { return new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(value) + ' TL' }
export function priceLabel(price: ProductPrice | null): string { return price ? `${money(price.netAmount)} + %${price.vatRate} KDV` : 'Geçerli fiyat tanımlanmamış' }
export function businessDate(value = new Date()): string { return new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Istanbul', year: 'numeric', month: '2-digit', day: '2-digit' }).format(value) }
export function dateLabel(value: string | null): string { return value ? new Intl.DateTimeFormat('tr-TR', { timeZone: 'Europe/Istanbul' }).format(new Date(value.length === 10 ? value + 'T12:00:00+03:00' : value)) : '—' }
