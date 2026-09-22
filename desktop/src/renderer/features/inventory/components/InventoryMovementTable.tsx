import { Link } from 'react-router-dom'
import { formatDateTime, formatQuantity, unitLabel } from '../../../shared/format'
import { InventoryMovementTypeBadge } from './InventoryMovementTypeBadge'
import type { InventoryMovementResponse } from '../types'

export function InventoryMovementTable({ rows, showProduct = true }: { rows: InventoryMovementResponse[], showProduct?: boolean }): React.JSX.Element {
  if (!rows.length) return <div className="empty-state"><strong>Seçili kriterlere uygun stok hareketi bulunmuyor.</strong></div>
  return <div className="table-scroll"><table className="data-table movement-table"><thead><tr><th>Tarih</th>{showProduct && <th>Ürün</th>}<th>Lot</th><th>Hareket</th><th className="numeric-cell">Miktar</th><th>Birim</th><th>Kaynak</th><th></th></tr></thead>
    <tbody>{rows.map(row => <tr key={row.id}><td>{formatDateTime(row.occurredAt)}</td>
      {showProduct && <td><strong>{row.productCode}</strong><small>{row.productName}</small></td>}
      <td>{row.lotId ? <Link className="table-link" to={`/app/inventory/lots/${row.lotId}`}>{row.lotNumber ?? 'Lot'}</Link> : '—'}</td>
      <td><InventoryMovementTypeBadge type={row.movementType} /></td>
      <td className={isPositive(row.quantity) ? 'positive-value' : 'negative-value'}>{signedQuantity(row)}</td>
      <td>{unitLabel(row.unit)}</td><td>{source(row)}</td><td>{sourcePath(row) && <Link className="table-link" to={sourcePath(row)!}>Kaynağı Aç</Link>}</td></tr>)}</tbody></table></div>
}

function isPositive(value: string | number): boolean { return !String(value).trim().startsWith('-') }
function signedQuantity(row: InventoryMovementResponse): string {
  const formatted = formatQuantity(row.quantity)
  return `${isPositive(row.quantity) ? '+' : ''}${formatted}`
}
function source(row: InventoryMovementResponse): string {
  if (row.sourceType === 'GOODS_RECEIPT') return `Mal Kabul · ${row.sourceNumber ?? ''}`
  if (row.sourceType === 'CONSIGNMENT_RECEIPT') return `Emanet Mal Kabul · ${row.sourceNumber ?? ''}`
  if (row.sourceType === 'SALE') return `Satış · ${row.sourceNumber ?? ''}`
  if (row.sourceType === 'STOCK_ADJUSTMENT') return `Manuel Stok Düzeltme · ${row.sourceNumber ?? ''}`
  if (row.sourceType === 'STOCK_TRANSFER') return `Şubeler Arası Stok Transferi · ${row.sourceNumber ?? ''}`
  return referenceLabel(row.referenceType)
}
function sourcePath(row: InventoryMovementResponse): string | null {
  if (!row.sourceId) return null
  if (row.sourceType === 'GOODS_RECEIPT') return `/app/receiving/${row.sourceId}`
  if (row.sourceType === 'CONSIGNMENT_RECEIPT') return `/app/receiving/consignments/${row.sourceId}`
  if (row.sourceType === 'SALE') return `/app/sales/${row.sourceId}`
  if (row.sourceType === 'STOCK_ADJUSTMENT') return `/app/inventory/adjustments/${row.sourceId}`
  if (row.sourceType === 'STOCK_TRANSFER') return `/app/inventory/transfers/${row.sourceId}`
  return null
}
function referenceLabel(value: string): string {
  const labels: Record<string, string> = { GOODS_RECEIPT_ITEM: 'Mal Kabul Kalemi', CONSIGNMENT_RECEIPT_ITEM: 'Emanet Kabul Kalemi', SALE_ITEM_ALLOCATION: 'Satış FIFO Tahsisi',
    INVENTORY_MOVEMENT: 'Stok Hareketi Ters Kaydı', SALE_MOVEMENT_REVERSAL: 'Satış Hareketi Ters Kaydı',
    STOCK_ADJUSTMENT_ALLOCATION: 'Manuel Stok Düzeltme' }
  return labels[value] ?? value.replaceAll('_', ' ')
}
