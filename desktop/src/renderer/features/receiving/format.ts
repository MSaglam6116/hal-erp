import type { UnitOfMeasure } from './types'

const moneyFormatter = new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
const quantityFormatter = new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 3, maximumFractionDigits: 3 })
const unitCostFormatter = new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 4 })
const dateTimeFormatter = new Intl.DateTimeFormat('tr-TR', { dateStyle: 'short', timeStyle: 'short' })

export function formatMoney(value: string | number | null): string {
  return value == null ? '—' : `${moneyFormatter.format(Number(value))} TL`
}

export function formatQuantity(value: string | number | null, unit?: UnitOfMeasure): string {
  return value == null ? '—' : `${quantityFormatter.format(Number(value))}${unit ? ` ${unit}` : ''}`
}

export function formatUnitCost(value: string | number | null): string {
  return value == null ? '—' : `${unitCostFormatter.format(Number(value))} TL`
}

export function formatDate(value: string): string {
  return new Intl.DateTimeFormat('tr-TR').format(new Date(`${value}T00:00:00`))
}

export function formatDateTime(value: string): string {
  return dateTimeFormatter.format(new Date(value))
}

export function unitLabel(unit: UnitOfMeasure): string {
  return ({ KG: 'KG', PIECE: 'ADET', CRATE: 'KASA', BOX: 'KUTU', BAG: 'ÇUVAL' } as const)[unit]
}
