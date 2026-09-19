import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import type { UserRole } from '../../../auth/types'
import { formatDate, formatMoney } from '../../../shared/format'
import { ReceiptStatusBadge } from '../../receiving/components/ReceiptStatusBadge'
import { receivingApi } from '../../receiving/api'
import type { GoodsReceiptResponse } from '../../receiving/types'
import { SaleStatusBadge } from '../../sales/components/SaleStatusBadge'
import { salesApi } from '../../sales/api'
import type { SaleResponse } from '../../sales/types'

const PAGE_SIZE = 5
const canSeeSales = (roles: UserRole[]): boolean => roles.some(role => role === 'ORG_ADMIN' || role === 'MANAGER' || role === 'SALES')
const canSeeReceipts = (roles: UserRole[]): boolean => roles.some(role => role === 'ORG_ADMIN' || role === 'MANAGER' || role === 'RECEIVING')

interface Props { branchId: string; roles: UserRole[]; refreshKey: unknown }

/** The latest sales and goods receipts of the selected branch, each linking to its record. */
export function RecentActivity({ branchId, roles, refreshKey }: Props): React.JSX.Element | null {
  const showSales = canSeeSales(roles)
  const showReceipts = canSeeReceipts(roles)
  const [sales, setSales] = useState<SaleResponse[] | null>(null)
  const [receipts, setReceipts] = useState<GoodsReceiptResponse[] | null>(null)

  useEffect(() => {
    let live = true
    const query = `page=0&size=${PAGE_SIZE}`
    if (showSales) salesApi.searchSales(branchId, query).then(page => { if (live) setSales(page.content) }).catch(() => { if (live) setSales([]) })
    if (showReceipts) receivingApi.searchReceipts(branchId, query).then(page => { if (live) setReceipts(page.content) }).catch(() => { if (live) setReceipts([]) })
    return () => { live = false }
  }, [branchId, showSales, showReceipts, refreshKey])

  if (!showSales && !showReceipts) return null
  return (
    <div className="dashboard-recent-grid">
      {showSales && <RecentPanel title="Son satışlar" allLink="/app/sales" empty="Bu şubede henüz satış yok." rows={sales?.map(sale => ({
        key: sale.id, to: `/app/sales/${sale.id}`, number: sale.saleNumber, date: sale.saleDate,
        badge: <SaleStatusBadge status={sale.status} />, amount: formatMoney(sale.totalAmount as number)
      })) ?? null} />}
      {showReceipts && <RecentPanel title="Son mal kabuller" allLink="/app/receiving" empty="Bu şubede henüz mal kabul yok." rows={receipts?.map(receipt => ({
        key: receipt.id, to: `/app/receiving/${receipt.id}`, number: receipt.receiptNumber, date: receipt.receiptDate,
        badge: <ReceiptStatusBadge status={receipt.status} />, amount: receipt.producerPayableAmount === null ? '—' : formatMoney(receipt.producerPayableAmount as number)
      })) ?? null} />}
    </div>
  )
}

interface Row { key: string; to: string; number: string; date: string; badge: React.ReactNode; amount: string }

function RecentPanel({ title, allLink, empty, rows }: { title: string; allLink: string; empty: string; rows: Row[] | null }): React.JSX.Element {
  return (
    <section className="dashboard-panel" aria-label={title}>
      <div className="dashboard-section-heading"><div><h2>{title}</h2></div><Link className="table-link" to={allLink}>Tümünü gör →</Link></div>
      {rows === null ? <p className="recent-empty" role="status">Yükleniyor…</p>
        : rows.length === 0 ? <p className="recent-empty">{empty}</p>
        : <ul className="recent-list">{rows.map(row => <li key={row.key}>
          <Link to={row.to}>
            <span className="recent-main"><strong>{row.number}</strong><small>{formatDate(row.date)}</small></span>
            {row.badge}
            <span className="recent-amount">{row.amount}</span>
          </Link>
        </li>)}</ul>}
    </section>
  )
}
