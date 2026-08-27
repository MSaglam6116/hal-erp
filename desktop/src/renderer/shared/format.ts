export type DisplayUnit = 'KG' | 'PIECE' | 'CRATE' | 'BOX' | 'BAG'

const moneyFormatter = new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
const quantityFormatter = new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 3, maximumFractionDigits: 3 })
const unitPriceFormatter = new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 4 })
const dateTimeFormatter = new Intl.DateTimeFormat('tr-TR', { dateStyle: 'short', timeStyle: 'short' })

export function formatMoney(value: string | number | null): string {
  return value == null ? '—' : `${moneyFormatter.format(Number(value))} TL`
}

export function formatQuantity(value: string | number | null, unit?: DisplayUnit): string {
  return value == null ? '—' : `${quantityFormatter.format(Number(value))}${unit ? ` ${unitLabel(unit)}` : ''}`
}

export function formatUnitPrice(value: string | number | null): string {
  return value == null ? '—' : `${unitPriceFormatter.format(Number(value))} TL`
}

export function formatDate(value: string): string {
  return new Intl.DateTimeFormat('tr-TR').format(new Date(`${value}T00:00:00`))
}

export function formatDateTime(value: string): string {
  return dateTimeFormatter.format(new Date(value))
}

export function unitLabel(unit: DisplayUnit): string {
  return ({ KG: 'KG', PIECE: 'ADET', CRATE: 'KASA', BOX: 'KUTU', BAG: 'ÇUVAL' } as const)[unit]
}
