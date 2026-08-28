import type { GoodsReceiptStatus } from '../types'

const labels: Record<GoodsReceiptStatus, string> = {
  DRAFT: 'Taslak', COMPLETED: 'Tamamlandı', CANCELLED: 'İptal', REVERSED: 'Tersine Alındı'
}

export function ReceiptStatusBadge({ status }: { status: GoodsReceiptStatus }): React.JSX.Element {
  return <span className={`status-badge status-${status.toLowerCase()}`}>{labels[status]}</span>
}
