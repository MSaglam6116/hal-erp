import { Link } from 'react-router-dom'
import { formatDate, formatDateTime } from '../../../shared/format'
import { formatSignedMoney, movementLabels } from '../format'
import type { FinancialMovementResponse, PartyType } from '../types'

interface Props { movements: FinancialMovementResponse[]; type: PartyType; canMutate: boolean; cancellingId: string | null; onCancel: (movement: FinancialMovementResponse) => void }
export function FinancialMovementTable({ movements, type, canMutate, cancellingId, onCancel }: Props): React.JSX.Element {
  const reversed = new Set(movements.map(row => row.reversalOfMovementId).filter((id): id is string => id !== null))
  const cancellableType = type === 'CUSTOMER' ? 'CUSTOMER_COLLECTION' : 'PRODUCER_PAYMENT'
  return <section className="table-card table-scroll">{movements.length === 0 ? <div className="empty-state"><strong>Cari hareket bulunmuyor.</strong><p>İlk finansal hareketten sonra geçmiş burada görünür.</p></div> :
    <table className="data-table"><thead><tr><th>Tarih</th><th>İşlem</th><th>Açıklama</th><th>Kaynak</th><th className="numeric-cell">Tutar</th><th>Oluşturma</th><th></th></tr></thead><tbody>{movements.map(row => {
      const cancellable = canMutate && row.movementType === cancellableType && !reversed.has(row.id)
      return <tr key={row.id}><td>{formatDate(row.movementDate)}</td><td><span className={`movement-badge movement-${row.amount.toString().startsWith('-') ? 'negative' : 'positive'}`}>{movementLabels[row.movementType]}</span></td>
        <td>{row.description || '—'}</td><td>{sourcePath(row) ? <Link className="reference-summary" to={sourcePath(row)!}>{row.businessReference || referenceLabel(row.referenceType)}</Link> : <span className="reference-summary">{row.businessReference || referenceLabel(row.referenceType)}</span>}</td>
        <td className={row.amount.toString().startsWith('-') ? 'negative-value' : 'positive-value'}>{formatSignedMoney(row.amount)}</td><td>{formatDateTime(row.createdAt)}</td>
        <td>{cancellable && <button className="table-action danger-text" type="button" disabled={cancellingId === row.id} onClick={() => onCancel(row)}>{type === 'CUSTOMER' ? 'Tahsilatı İptal Et' : 'Ödemeyi İptal Et'}</button>}</td></tr>
    })}</tbody></table>}
  </section>
}
function sourcePath(row: FinancialMovementResponse): string | null {
  if (row.referenceType === 'SALE') return `/app/sales/${row.referenceId}`
  if (row.referenceType === 'GOODS_RECEIPT') return `/app/receiving/${row.referenceId}`
  return null
}
function referenceLabel(value: string): string {
  return ({ SALE: 'Satış', GOODS_RECEIPT: 'Mal Kabul', CUSTOMER_COLLECTION: 'Tahsilat', PRODUCER_PAYMENT: 'Müstahsil Ödemesi' } as Record<string, string>)[value] ?? value
}
