import { RefreshButton } from '../../shared/RefreshButton'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { formatDate, formatDateTime, formatMoney } from '../../shared/format'
import { salesApi } from './api'
import { SaleStatusBadge } from './components/SaleStatusBadge'
import type { CustomerResponse, SaleResponse } from './types'
import { useShortcutActions } from '../../shortcuts/KeyboardShortcutsContext'
import { EmptyState } from '../../shared/EmptyState'
import { useRememberedState } from '../../shared/rememberedState'

export function SalesListPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const [sales, setSales] = useState<SaleResponse[]>([])
  const [customers, setCustomers] = useState<CustomerResponse[]>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [filters, setFilters] = useRememberedState('sales.filters', { saleNumber: '', status: '', from: '', to: '', customerId: '' })
  const [applied, setApplied] = useRememberedState('sales.applied', filters)
  const [page, setPage] = useRememberedState('sales.page', 0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)
  const pageRef = useRef<HTMLDivElement>(null)

  const load = useCallback(async () => {
    if (!currentUser || !selectedBranch) return
    setLoading(true); setError(null)
    try {
      const params = new URLSearchParams({ page: String(page), size: '25' }); Object.entries(applied).forEach(([key, value]) => { if (value) params.set(key, value) })
      const [salePage, customerRows] = await Promise.all([
        salesApi.searchSales(selectedBranch.id, params.toString()), salesApi.listCustomers(currentUser.organizationId)
      ])
      setSales(salePage.content); setTotalPages(salePage.totalPages); setTotalElements(salePage.totalElements); setCustomers(customerRows)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally { setLoading(false) }
  }, [currentUser, selectedBranch, applied, page])

  useEffect(() => { void load() }, [load])
  useShortcutActions({ focusSearch: () => pageRef.current?.querySelector<HTMLInputElement>('.filter-bar input')?.focus(), refresh: () => { if (!loading) void load() } })

  if (!selectedBranch) return <BlockingState />
  const customerNames = new Map(customers.map(customer => [customer.id, customer.name]))
  return (
    <div ref={pageRef} className="feature-page">
      <header className="page-header">
        <div><p className="eyebrow">Satış</p><div className="title-row"><h1>Satışlar</h1><RefreshButton onClick={() => void load()} loading={loading} /></div><p>{selectedBranch.code} · {selectedBranch.name}</p></div>
<div className="toolbar-actions">
          <Link className="primary-link" to="/app/sales/new">Yeni Satış</Link>
        </div>
      </header>
      {error && <div className="page-error" role="alert">{error}</div>}
      <div className="filter-bar"><label className="field"><span>Satış No</span><input value={filters.saleNumber} onChange={event => setFilters({...filters, saleNumber:event.target.value})}/></label><label className="field"><span>Durum</span><select value={filters.status} onChange={event => setFilters({...filters,status:event.target.value})}><option value="">Tümü</option><option value="DRAFT">Taslak</option><option value="COMPLETED">Tamamlandı</option><option value="CANCELLED">İptal Edildi</option></select></label><label className="field"><span>Başlangıç</span><input type="date" value={filters.from} onChange={event => setFilters({...filters,from:event.target.value})}/></label><label className="field"><span>Bitiş</span><input type="date" value={filters.to} onChange={event => setFilters({...filters,to:event.target.value})}/></label><label className="field"><span>Müşteri</span><select value={filters.customerId} onChange={event => setFilters({...filters,customerId:event.target.value})}><option value="">Tümü</option>{customers.map(row=><option key={row.id} value={row.id}>{row.name}</option>)}</select></label><button className="primary-button compact" onClick={()=>{setPage(0);setApplied(filters)}}>Ara</button></div>
      <section className="table-card table-scroll">
        {loading ? <div className="loading-state">Satışlar yükleniyor…</div> : sales.length === 0 ? (
          <EmptyState title="Henüz satış bulunmuyor" description="İlk satış taslağınızı oluşturarak satış ve stok hareketlerini burada takip edebilirsiniz."
            action={<Link className="primary-link" to="/app/sales/new">Yeni Satış</Link>} />
        ) : <table className="data-table"><thead><tr><th>Satış No</th><th>Tarih</th><th>Müşteri</th><th>Durum</th><th>Ara Toplam</th><th>Düzeltmeler</th><th>Genel Toplam</th><th>Oluşturma</th><th></th></tr></thead>
          <tbody>{sales.map(sale => <tr key={sale.id}>
            <td><strong>{sale.saleNumber}</strong></td><td>{formatDate(sale.saleDate)}</td>
            <td>{customerNames.get(sale.customerId) ?? 'Bilinmeyen müşteri'}</td><td><SaleStatusBadge status={sale.status} /></td>
            <td className="numeric-cell">{formatMoney(sale.subtotal)}</td><td className="numeric-cell">{formatMoney(sale.chargeTotal)}</td><td className="numeric-cell">{formatMoney(sale.totalAmount)}</td>
            <td>{formatDateTime(sale.createdAt)}</td><td><Link className="table-link" to={`/app/sales/${sale.id}`}>Aç</Link></td>
          </tr>)}</tbody></table>}
      </section>
      <div className="pagination-controls"><button className="secondary-button" disabled={page===0||loading} onClick={()=>setPage(value=>value-1)}>Önceki</button><span>Sayfa {page+1} / {Math.max(totalPages,1)} · {totalElements} kayıt</span><button className="secondary-button" disabled={page+1>=totalPages||loading} onClick={()=>setPage(value=>value+1)}>Sonraki</button></div>
    </div>
  )
}

function BlockingState(): React.JSX.Element {
  return <div className="feature-page"><div className="empty-state table-card"><strong>Satış için erişilebilir şube bulunmuyor.</strong><p>Şube erişiminiz olmadan satış işlemi yapılamaz.</p></div></div>
}

function errorMessage(error: unknown): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu satış alanını görüntülemek için yetkiniz bulunmuyor.'
    return error.details.message === 'İşlem tamamlanamadı.'
      ? 'Satış kayıtları yüklenemedi. Lütfen tekrar deneyin.' : error.details.message
  }
  return 'Satış kayıtları yüklenemedi. Lütfen tekrar deneyin.'
}
