import type { ApiError } from '../auth/types'
import { unitLabel } from './format'
import type { DisplayUnit } from './unit'

// Quantities arrive as exact BigDecimal strings; formatting must not round them through Number.
function quantity(value: string): string | null {
  if (!/^\d+(\.\d+)?$/.test(value)) return null
  const [integer, decimal = ''] = value.split('.')
  const fraction = decimal.replace(/0+$/, '')
  return integer.replace(/\B(?=(\d{3})+(?!\d))/g, '.') + (fraction ? `,${fraction}` : '')
}

export function stockErrorMessage(error: ApiError): string | null {
  if (error.code !== 'INSUFFICIENT_STOCK') return null
  const detail = error.details
  if (!detail?.productLabel || !detail.unit || detail.requested == null || detail.available == null) {
    return 'Yetersiz stok\nSatışı tamamlamak için yeterli stok bulunmuyor. Güncel stok miktarını kontrol edin.'
  }
  const unit = unitLabel(detail.unit as DisplayUnit) ?? ''
  const requested = quantity(detail.requested), available = quantity(detail.available)
  if (!unit || requested === null || available === null) return 'Yetersiz stok\nGüncel stok miktarını kontrol edin.'
  return `Yetersiz stok\n${detail.productLabel} için yeterli stok bulunmuyor.\nTalep edilen: ${requested} ${unit}\nKullanılabilir: ${available} ${unit}`
}
