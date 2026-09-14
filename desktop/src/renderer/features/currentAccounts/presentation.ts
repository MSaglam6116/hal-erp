import type { PartyType } from './types'

export function decimalSign(value: string | number): -1 | 0 | 1 {
  const text = String(value).trim()
  if (/^-/.test(text) && /[1-9]/.test(text)) return -1
  return /[1-9]/.test(text) ? 1 : 0
}

export function balanceLabel(type: PartyType, value: string | number): string {
  const sign = decimalSign(value)
  if (!sign) return 'Kapalı'
  if (type === 'CUSTOMER') return sign > 0 ? 'Müşteriden Alacak' : 'Müşteri Alacaklı / Avans'
  return sign > 0 ? 'Müstahsile Borç' : 'Avans / Fazla Ödeme'
}
