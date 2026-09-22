import { useCallback, useEffect, useRef, useState } from 'react'
import type { KeyboardEvent, MouseEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { moneySum } from '../../shared/documentMath'
import { EmptyState } from '../../shared/EmptyState'
import { RefreshButton } from '../../shared/RefreshButton'
import { useRememberedState } from '../../shared/rememberedState'
import { usePopover } from '../../shared/usePopover'
import { useShortcutActions } from '../../shortcuts/KeyboardShortcutsContext'
import { ReceiptStatusBadge } from './components/ReceiptStatusBadge'
import { receivingApi } from './api'
import { formatDate, formatMoney } from './format'
import type { GoodsReceiptResponse, ProducerResponse } from './types'

interface Filters { search: string; status: string; from: string; to: string; producerId: string }
const NO_FILTERS: Filters = { search: '', status: '', from: '', to: '', producerId: '' }
const PAGE_SIZE = 25
const SEARCH_DELAY_MS = 350

const tabs: { status: string; label: string }[] = [
  { status: '', label: 'Tümü' }, { status: 'DRAFT', label: 'Taslak' }, { status: 'COMPLETED', label: 'Tamamlandı' },
  { status: 'CANCELLED', label: 'İptal' }, { status: 'REVERSED', label: 'Tersine Alındı' }
]

const isoDate = (date: Date): string => {
  const offset = date.getTimezoneOffset() * 60_000
  return new Date(date.getTime() - offset).toISOString().slice(0, 10)
}

type RangeKey = 'today' | 'week' | 'month'
function rangeFor(key: RangeKey, now = new Date()): { from: string; to: string } {
  const to = isoDate(now)
  if (key === 'today') return { from: to, to }
  if (key === 'month') return { from: isoDate(new Date(now.getFullYear(), now.getMonth(), 1)), to }
  const monday = new Date(now); monday.setDate(now.getDate() - ((now.getDay() + 6) % 7))
  return { from: isoDate(monday), to }
}
const ranges: { key: RangeKey; label: string }[] = [{ key: 'today', label: 'Bugün' }, { key: 'week', label: 'Bu hafta' }, { key: 'month', label: 'Bu ay' }]

function dateRangeLabel(filters: { from: string; to: string }): string {
  const label = (value: string): string => value.split('-').reverse().join('.')
  if (filters.from && filters.to) return filters.from === filters.to ? label(filters.from) : `${label(filters.from)} – ${label(filters.to)}`
  return filters.from ? `${label(filters.from)} sonrası` : `${label(filters.to)} öncesi`
}

function queryFor(filters: Filters, page: number, size: number, withStatus = true): string {
  const params = new URLSearchParams({ page: String(page), size: String(size) })
  if (filters.search.trim()) params.set('receiptNumber', filters.search.trim())
  if (withStatus && filters.status) params.set('status', filters.status)
  if (filters.from) params.set('from', filters.from)
  if (filters.to) params.set('to', filters.to)
  if (filters.producerId) params.set('producerId', filters.producerId)
  return params.toString()
}

export function ReceivingListPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const [receipts, setReceipts] = useState<GoodsReceiptResponse[]>([])
  const [producers, setProducers] = useState<ProducerResponse[]>([])
  const [counts, setCounts] = useState<Record<string, number>>({})
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [filters, setFilters] = useRememberedState<Filters>('receiving.filters.v2', NO_FILTERS)
  const [page, setPage] = useRememberedState('receiving.page.v2', 0)
  const [searchText, setSearchText] = useState(filters.search)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)
  const pageRef = useRef<HTMLDivElement>(null)
  const filterPopover = usePopover()
  const branchId = selectedBranch?.id
  const organizationId = currentUser?.organizationId

  const load = useCallback(async () => {
    if (!organizationId || !branchId) return
    setLoading(true); setError(null)
    try {
      const [receiptPage, producerData] = await Promise.all([
        receivingApi.searchReceipts(branchId, queryFor(filters, page, PAGE_SIZE)),
        receivingApi.listProducers(organizationId)
      ])
      setReceipts(receiptPage.content); setTotalPages(receiptPage.totalPages); setTotalElements(receiptPage.totalElements)
      setProducers(producerData)
    } catch (caught) { setError(errorMessage(caught)) } finally { setLoading(false) }
  }, [organizationId, branchId, filters, page])

  // Tab numbers follow every filter except the status itself.
  const countKey = `${filters.search}|${filters.from}|${filters.to}|${filters.producerId}`
  const loadCounts = useCallback(async () => {
    if (!branchId) return
    const base = { ...filters, status: '' }
    const entries = await Promise.all(tabs.map(async tab => {
      try {
        const result = await receivingApi.searchReceipts(branchId, queryFor({ ...base, status: tab.status }, 0, 1))
        return [tab.status, result.totalElements] as const
      } catch { return [tab.status, NaN] as const }
    }))
    setCounts(Object.fromEntries(entries))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [branchId, countKey])

  useEffect(() => { void load() }, [load])
  useEffect(() => { void loadCounts() }, [loadCounts])

  // Typing waits a moment before it becomes a request.
  useEffect(() => {
    if (searchText === filters.search) return
    const timer = window.setTimeout(() => { setFilters(current => ({ ...current, search: searchText })); setPage(0) }, SEARCH_DELAY_MS)
    return () => window.clearTimeout(timer)
  }, [searchText, filters.search, setFilters, setPage])

  const refresh = (): void => { void load(); void loadCounts() }
  useShortcutActions({ focusSearch: () => pageRef.current?.querySelector<HTMLInputElement>('.receipt-search input')?.focus(), refresh: () => { if (!loading) refresh() } })

  function change(patch: Partial<Filters>): void { setFilters(current => ({ ...current, ...patch })); setPage(0) }
  function clearFilters(): void { setSearchText(''); setFilters(NO_FILTERS); setPage(0) }
  const filtered = filters.search !== '' || filters.status !== '' || filters.from !== '' || filters.to !== '' || filters.producerId !== ''

  if (!selectedBranch) return <EmptyState title="Şube erişimi bulunmuyor" description="Mal kabul işlemleri için erişilebilir bir şube gereklidir." />

  const producerNames = new Map(producers.map(producer => [producer.id, producer.name]))
  const advancedCount = (filters.from || filters.to ? 1 : 0) + (filters.producerId ? 1 : 0)
  const completed = receipts.filter(receipt => receipt.status === 'COMPLETED')
  const totals = {
    purchase: moneySum(completed.map(receipt => receipt.purchaseSubtotal)),
    charges: moneySum(completed.map(receipt => receipt.chargeTotal)),
    payable: moneySum(completed.map(receipt => receipt.producerPayableAmount))
  }

  function openRow(event: MouseEvent<HTMLTableRowElement>, id: string): void {
    if ((event.target as HTMLElement).closest('a,button')) return
    navigate(`/app/receiving/${id}`)
  }
  function rowKey(event: KeyboardEvent<HTMLTableRowElement>, id: string): void {
    const row = event.currentTarget
    if (event.key === 'Enter') { event.preventDefault(); navigate(`/app/receiving/${id}`) }
    else if (event.key === 'ArrowDown') { event.preventDefault(); (row.nextElementSibling as HTMLElement | null)?.focus() }
    else if (event.key === 'ArrowUp') { event.preventDefault(); (row.previousElementSibling as HTMLElement | null)?.focus() }
  }

  return (
    <div ref={pageRef} className="feature-page receiving-list">
      <header className="page-header">
        <div><p className="eyebrow">Satın Alma / Tüccar</p><div className="title-row"><h1>Satın Alma Mal Kabulleri</h1><RefreshButton onClick={refresh} loading={loading} /></div></div>
        <div className="toolbar-actions">
          <Link className="secondary-link" to="/app/receiving/hks-incoming">HKS'den Gelenler</Link>
          <Link className="secondary-link" to="/app/receiving/consignments">Emanet Kabuller</Link>
          <Link className="primary-link" to="/app/receiving/new">+ Yeni Satın Alma <kbd className="link-kbd">Ctrl+Alt+G</kbd></Link>
        </div>
      </header>
      {error && <div className="page-error" role="alert">{error}</div>}

      <div className="status-tabs" role="tablist" aria-label="Durum">
        {tabs.map(tab => <button key={tab.status || 'all'} type="button" role="tab" aria-selected={filters.status === tab.status}
          className={filters.status === tab.status ? 'on' : ''} onClick={() => change({ status: tab.status })}>
          {tab.label}{counts[tab.status] !== undefined && !Number.isNaN(counts[tab.status]) && <span className="tab-count">{counts[tab.status]}</span>}
        </button>)}
      </div>

      <div className="list-filters">
        <label className="receipt-search"><span className="sr-only">Fiş no ara</span>
          <input type="search" value={searchText} maxLength={100} placeholder="Fiş no ara" onChange={event => setSearchText(event.target.value)} /></label>
        <div className="topbar-menu" ref={filterPopover.ref}>
          <button type="button" className={`filter-button${advancedCount > 0 ? ' active' : ''}`} aria-haspopup="dialog" aria-expanded={filterPopover.open}
            aria-controls="receipt-filter-panel" onClick={() => filterPopover.setOpen(value => !value)}>
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M4 5h16l-6 8v5l-4 2v-7L4 5Z" /></svg>
            Filtre{advancedCount > 0 && <span className="filter-count" aria-label={`${advancedCount} filtre etkin`}>{advancedCount}</span>}
          </button>
          {filterPopover.open && <div className="menu-panel filter-panel" id="receipt-filter-panel" role="dialog" aria-label="Filtreler">
            <p className="menu-caption">Tarih</p>
            <div className="filter-chip-row">
              {ranges.map(range => {
                const value = rangeFor(range.key)
                const active = filters.from === value.from && filters.to === value.to
                return <button key={range.key} type="button" className={`filter-chip${active ? ' on' : ''}`} aria-pressed={active}
                  onClick={() => change(active ? { from: '', to: '' } : value)}>{range.label}</button>
              })}
            </div>
            <div className="filter-date-row">
              <label>Başlangıç<input type="date" value={filters.from} max={filters.to || undefined} onChange={event => change({ from: event.target.value })} /></label>
              <label>Bitiş<input type="date" value={filters.to} min={filters.from || undefined} onChange={event => change({ to: event.target.value })} /></label>
            </div>
            <p className="menu-caption">Üretici</p>
            <select value={filters.producerId} aria-label="Üretici" onChange={event => change({ producerId: event.target.value })}>
              <option value="">Tüm üreticiler</option>
              {producers.map(producer => <option key={producer.id} value={producer.id}>{producer.name}</option>)}
            </select>
            <div className="filter-panel-footer">
              <button type="button" className="link-button" disabled={advancedCount === 0} onClick={() => change({ from: '', to: '', producerId: '' })}>Filtreleri temizle</button>
              <button type="button" className="secondary-button" onClick={() => filterPopover.setOpen(false)}>Tamam</button>
            </div>
          </div>}
        </div>
        {filtered && <button type="button" className="link-button" onClick={clearFilters}>Tümünü temizle</button>}
      </div>
      {advancedCount > 0 && <div className="active-filters" aria-label="Etkin filtreler">
        {(filters.from || filters.to) && <span className="active-chip">{dateRangeLabel(filters)}<button type="button" aria-label="Tarih filtresini kaldır" onClick={() => change({ from: '', to: '' })}>×</button></span>}
        {filters.producerId && <span className="active-chip">{producerNames.get(filters.producerId) ?? 'Üretici'}<button type="button" aria-label="Üretici filtresini kaldır" onClick={() => change({ producerId: '' })}>×</button></span>}
      </div>}

      <section className="table-card">
        {loading && receipts.length === 0 ? <div className="loading-state">Mal kabuller yükleniyor…</div> : receipts.length === 0 ? (
          filtered
            ? <EmptyState title="Bu filtrelere uyan mal kabul yok" description="Filtreleri değiştirin ya da temizleyin." action={<button type="button" className="secondary-button" onClick={clearFilters}>Filtreleri temizle</button>} />
            : <EmptyState title="Henüz mal kabul bulunmuyor" description="İlk mal kabul taslağınızı oluşturarak alım ve stok hareketlerini burada takip edebilirsiniz."
                action={<Link className="primary-link" to="/app/receiving/new">Yeni Mal Kabul</Link>} />
        ) : (
          <div className="table-scroll"><table className="data-table receipt-table">
            <thead><tr><th>Fiş</th><th>Üretici</th><th>Durum</th><th className="numeric-cell">Alım</th><th className="numeric-cell">Masraf</th><th className="numeric-cell">Üretici alacağı</th><th><span className="sr-only">İşlem</span></th></tr></thead>
            <tbody>{receipts.map(receipt => (
              <tr key={receipt.id} className="clickable-row" tabIndex={0} onClick={event => openRow(event, receipt.id)} onKeyDown={event => rowKey(event, receipt.id)}>
                <td className="receipt-no"><strong>{receipt.receiptNumber}</strong><small>{formatDate(receipt.receiptDate)}</small></td>
                <td>{producerNames.get(receipt.producerId) ?? 'Üretici kaydı'}</td>
                <td><ReceiptStatusBadge status={receipt.status} /></td>
                <td className="numeric-cell">{formatMoney(receipt.purchaseSubtotal)}</td>
                <td className="numeric-cell">{formatMoney(receipt.chargeTotal)}</td>
                <td className="numeric-cell">{formatMoney(receipt.producerPayableAmount)}</td>
                <td className="row-link-cell"><Link className="table-link" to={`/app/receiving/${receipt.id}`}>{receipt.status === 'DRAFT' ? 'Devam et →' : 'Aç →'}</Link></td>
              </tr>
            ))}</tbody>
            {completed.length > 0 && <tfoot><tr>
              <td colSpan={3}>Bu sayfadaki tamamlananların toplamı</td>
              <td className="numeric-cell">{formatMoney(totals.purchase)}</td><td className="numeric-cell">{formatMoney(totals.charges)}</td><td className="numeric-cell">{formatMoney(totals.payable)}</td><td />
            </tr></tfoot>}
          </table></div>
        )}
        <div className="list-footer">
          <span>{totalElements} kayıt</span>
          <div className="list-pager">
            <button type="button" className="secondary-button" disabled={page === 0 || loading} onClick={() => setPage(value => value - 1)}>Önceki</button>
            <span>Sayfa {page + 1} / {Math.max(totalPages, 1)}</span>
            <button type="button" className="secondary-button" disabled={page + 1 >= totalPages || loading} onClick={() => setPage(value => value + 1)}>Sonraki</button>
          </div>
        </div>
      </section>
      <p className="keyboard-hints"><kbd>↑</kbd><kbd>↓</kbd> satır seç · <kbd>Enter</kbd> aç · <kbd>Ctrl+K</kbd> ara · <kbd>Ctrl+Alt+G</kbd> yeni mal kabul</p>
    </div>
  )
}

function errorMessage(error: unknown): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu şubenin mal kabul kayıtlarını görüntüleme yetkiniz bulunmuyor.'
    return error.details.message === 'İşlem tamamlanamadı.'
      ? 'Mal kabul kayıtları yüklenemedi. Lütfen tekrar deneyin.' : error.details.message
  }
  return 'Mal kabul kayıtları yüklenemedi. Lütfen tekrar deneyin.'
}
