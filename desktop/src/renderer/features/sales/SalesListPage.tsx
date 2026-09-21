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
import { usePopover } from '../../shared/usePopover'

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
  const filterPopover = usePopover()
  function apply(patch: Partial<typeof filters>): void { const next = { ...filters, ...patch }; setFilters(next); setApplied(next); setPage(0) }
  useShortcutActions({ focusSearch: () => pageRef.current?.querySelector<HTMLInputElement>('.list-filters input')?.focus(), refresh: () => { if (!loading) void load() } })

  if (!selectedBranch) return <BlockingState />
  const advancedCount = (filters.from || filters.to ? 1 : 0) + (filters.customerId ? 1 : 0)
  const anyFilter = advancedCount > 0 || filters.saleNumber !== '' || filters.status !== ''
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
      <form className="list-filters" onSubmit={event => { event.preventDefault(); setPage(0); setApplied(filters) }}>
        <label className="receipt-search"><span className="sr-only">Satış no ara</span>
          <input type="search" value={filters.saleNumber} maxLength={100} placeholder="Satış no ara" onChange={event => setFilters({ ...filters, saleNumber: event.target.value })} /></label>
        <label><span className="sr-only">Durum</span>
          <select value={filters.status} onChange={event => apply({ status: event.target.value })}><option value="">Tüm durumlar</option><option value="DRAFT">Taslak</option><option value="COMPLETED">Tamamlandı</option><option value="CANCELLED">İptal Edildi</option></select></label>
        <div className="topbar-menu" ref={filterPopover.ref}>
          <button type="button" className={`filter-button${advancedCount > 0 ? ' active' : ''}`} aria-haspopup="dialog" aria-expanded={filterPopover.open} aria-controls="sale-filter-panel" onClick={() => filterPopover.setOpen(value => !value)}>
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M4 5h16l-6 8v5l-4 2v-7L4 5Z" /></svg>
            Filtre{advancedCount > 0 && <span className="filter-count" aria-label={`${advancedCount} filtre etkin`}>{advancedCount}</span>}
          </button>
          {filterPopover.open && <div className="menu-panel filter-panel" id="sale-filter-panel" role="dialog" aria-label="Filtreler">
            <p className="menu-caption">Tarih</p>
            <div className="filter-date-row">
              <label>Başlangıç<input type="date" value={filters.from} max={filters.to || undefined} onChange={event => apply({ from: event.target.value })} /></label>
              <label>Bitiş<input type="date" value={filters.to} min={filters.from || undefined} onChange={event => apply({ to: event.target.value })} /></label>
            </div>
            <p className="menu-caption">Müşteri</p>
            <select value={filters.customerId} aria-label="Müşteri" onChange={event => apply({ customerId: event.target.value })}>
              <option value="">Tüm müşteriler</option>
              {customers.map(row => <option key={row.id} value={row.id}>{row.name}</option>)}
            </select>
            <div className="filter-panel-footer">
              <button type="button" className="link-button" disabled={advancedCount === 0} onClick={() => apply({ from: '', to: '', customerId: '' })}>Filtreleri temizle</button>
              <button type="button" className="secondary-button" onClick={() => filterPopover.setOpen(false)}>Tamam</button>
            </div>
          </div>}
        </div>
        <button className="primary-button compact" type="submit">Ara</button>
        {anyFilter && <button type="button" className="link-button" onClick={() => apply({ saleNumber: '', status: '', from: '', to: '', customerId: '' })}>Tümünü temizle</button>}
      </form>
      {advancedCount > 0 && <div className="active-filters" aria-label="Etkin filtreler">
        {(filters.from || filters.to) && <span className="active-chip">{filters.from || '…'} – {filters.to || '…'}<button type="button" aria-label="Tarih filtresini kaldır" onClick={() => apply({ from: '', to: '' })}>×</button></span>}
        {filters.customerId && <span className="active-chip">{customerNames.get(filters.customerId) ?? 'Müşteri'}<button type="button" aria-label="Müşteri filtresini kaldır" onClick={() => apply({ customerId: '' })}>×</button></span>}
      </div>}
      <section className="table-card table-scroll">
        {loading ? <div className="loading-state">Satışlar yükleniyor…</div> : sales.length === 0 ? (
          <EmptyState title="Henüz satış bulunmuyor" description="İlk satış taslağınızı oluşturarak satış ve stok hareketlerini burada takip edebilirsiniz."
            action={<Link className="primary-link" to="/app/sales/new">Yeni Satış</Link>} />
        ) : <table className="data-table"><thead><tr><th>Satış No</th><th>Tarih</th><th>Müşteri</th><th>Durum</th><th className="numeric-cell">Ara Toplam</th><th className="numeric-cell">Düzeltmeler</th><th className="numeric-cell">Genel Toplam</th><th>Oluşturma</th><th></th></tr></thead>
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
