import type { SaleStatus } from '../types'

const labels: Record<SaleStatus, string> = { DRAFT: 'Taslak', COMPLETED: 'Tamamlandı', CANCELLED: 'İptal Edildi' }

export function SaleStatusBadge({ status }: { status: SaleStatus }): React.JSX.Element {
  return <span className={`status-badge status-${status.toLowerCase()}`}>{labels[status]}</span>
}
