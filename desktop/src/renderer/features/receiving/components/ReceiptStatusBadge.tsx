import type { GoodsReceiptStatus } from '../types'
import { StatusBadge } from '../../../shared/StatusBadge'

const labels: Record<GoodsReceiptStatus, string> = {
  DRAFT: 'Taslak', COMPLETED: 'Tamamlandı', CANCELLED: 'İptal', REVERSED: 'Tersine Alındı'
}

export function ReceiptStatusBadge({ status }: { status: GoodsReceiptStatus }): React.JSX.Element {
  return <StatusBadge tone={status.toLowerCase() as Lowercase<GoodsReceiptStatus>}>{labels[status]}</StatusBadge>
}
