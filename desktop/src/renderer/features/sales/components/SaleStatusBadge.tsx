import type { SaleStatus } from '../types'
import { StatusBadge } from '../../../shared/StatusBadge'

const labels: Record<SaleStatus, string> = { DRAFT: 'Taslak', COMPLETED: 'Tamamlandı', CANCELLED: 'İptal Edildi' }

export function SaleStatusBadge({ status }: { status: SaleStatus }): React.JSX.Element {
  return <StatusBadge tone={status.toLowerCase() as Lowercase<SaleStatus>}>{labels[status]}</StatusBadge>
}
