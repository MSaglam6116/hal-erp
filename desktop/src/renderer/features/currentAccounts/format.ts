import { formatMoney } from '../../shared/format'
import type { FinancialMovementType, PaymentMethod } from './types'

export const paymentMethodLabels: Record<PaymentMethod, string> = {
  CASH: 'Nakit', BANK_TRANSFER: 'Banka Havalesi', CREDIT_CARD: 'Kredi Kartı', OTHER: 'Diğer'
}
export const movementLabels: Record<FinancialMovementType, string> = {
  CUSTOMER_SALE: 'Satış', CUSTOMER_COLLECTION: 'Tahsilat', CUSTOMER_SALE_REVERSAL: 'Satış İptal Ters Kaydı',
  CUSTOMER_COLLECTION_REVERSAL: 'Tahsilat İptal Ters Kaydı', PRODUCER_PURCHASE: 'Mal Kabul',
  PRODUCER_PAYMENT: 'Müstahsil Ödemesi', PRODUCER_PURCHASE_REVERSAL: 'Mal Kabul Ters Kaydı',
  PRODUCER_PAYMENT_REVERSAL: 'Ödeme İptal Ters Kaydı'
}
export function decimalSign(value: string | number): -1 | 0 | 1 {
  const text = String(value).trim()
  if (/^-/.test(text) && /[1-9]/.test(text)) return -1
  return /[1-9]/.test(text) ? 1 : 0
}
export function formatSignedMoney(value: string | number): string {
  const sign = decimalSign(value)
  return `${sign > 0 ? '+' : ''}${formatMoney(value)}`
}
export function decimalExceeds(left: string, right: string | number): boolean {
  return scaled(left) > scaled(String(right))
}
function scaled(value: string): bigint {
  const normalized = value.trim().replace(',', '.').replace(/^-/, '')
  const [whole = '0', fraction = ''] = normalized.split('.')
  return BigInt(whole || '0') * 100n + BigInt(fraction.padEnd(2, '0').slice(0, 2) || '0')
}
