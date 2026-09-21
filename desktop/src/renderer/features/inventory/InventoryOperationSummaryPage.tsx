import { useCallback, useEffect, useRef, useState } from 'react'
import { InventoryTabs } from './InventoryTabs'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { formatQuantity, unitLabel } from '../../shared/format'
import { inventoryApi } from './api'
import type { InventoryOperationSummaryResponse, PagedResponse } from './types'
import { useShortcutActions } from '../../shortcuts/KeyboardShortcutsContext'

interface Filters { branchId: string; from: string; to: string; search: string }

export function InventoryOperationSummaryPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const today = localDate(new Date())
  const initial: Filters = { branchId: selectedBranch?.id ?? '', from: today, to: today, search: '' }
  const [draft, setDraft] = useState<Filters>(initial)
  const [applied, setApplied] = useState<Filters>(initial)
  const [data, setData] = useState<PagedResponse<InventoryOperationSummaryResponse> | null>(null)
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const searchRef = useRef<HTMLInputElement>(null)
  const allowed = currentUser?.roles.some(role => ['ORG_ADMIN', 'MANAGER', 'SALES', 'RECEIVING'].includes(role)) ?? false

  useEffect(() => {
    if (!selectedBranch || applied.branchId) return
    const next = { ...applied, branchId: selectedBranch.id }
    setDraft(next); setApplied(next)
  }, [selectedBranch, applied])

  const load = useCallback(async () => {
    if (!applied.branchId || !allowed) return
    setLoading(true); setError(null)
    try {
      setData(await inventoryApi.getOperationSummary({ branchId: applied.branchId,
        from: applied.from || undefined, to: applied.to || undefined,
        search: applied.search.trim() || undefined, page, size: 25 }))
    } catch (caught) { setError(summaryError(caught)) } finally { setLoading(false) }
  }, [applied, page, allowed])
  useEffect(() => { void load() }, [load])
  useShortcutActions({ focusSearch: () => searchRef.current?.focus(), refresh: () => { if (!loading) void load() } })

  if (!allowed) return <div className="feature-page"><div className="empty-state table-card"><strong>Bu stok özetini görüntüleme yetkiniz bulunmuyor.</strong></div></div>
  if (!currentUser?.accessibleBranches.length) return <div className="feature-page"><div className="empty-state table-card"><strong>Stok özeti için erişilebilir şube bulunmuyor.</strong></div></div>
  const branch = currentUser.accessibleBranches.find(item => item.id === applied.branchId)
  return <div className="feature-page">
    <header className="page-header"><div><p className="eyebrow">Envanter · Operasyonel Görünüm</p><h1>Satış / Stok Özeti</h1>
      <p>{branch ? `${branch.code} · ${branch.name}` : 'Şube seçin'} · Değerler kesinleşmiş stok hareketlerine göre hesaplanır.</p></div>
      <div className="toolbar-actions">
        <button className="secondary-button" type="button" disabled={loading} onClick={() => void load()}>{loading ? 'Yenileniyor…' : 'Yenile'}</button></div></header><InventoryTabs />
    <form className="audit-filters form-card" onSubmit={event => { event.preventDefault(); setPage(0); setApplied(draft) }}>
      <label className="field">Şube<select value={draft.branchId} onChange={event => setDraft(value => ({ ...value, branchId: event.target.value }))}>
        {currentUser.accessibleBranches.map(item => <option key={item.id} value={item.id}>{item.code} · {item.name}</option>)}</select></label>
      <label className="field">Başlangıç<input type="date" value={draft.from} onChange={event => setDraft(value => ({ ...value, from: event.target.value }))} /></label>
      <label className="field">Bitiş<input type="date" value={draft.to} onChange={event => setDraft(value => ({ ...value, to: event.target.value }))} /></label>
      <label className="field">Ürün ara<input ref={searchRef} type="search" value={draft.search} placeholder="Kod veya ürün adı" onChange={event => setDraft(value => ({ ...value, search: event.target.value }))} /></label>
      <div className="filter-actions"><button className="primary-button compact">Filtrele</button>
        <button type="button" className="secondary-button" onClick={() => { const next = { ...draft, from: today, to: today, search: '' }; setDraft(next); setApplied(next); setPage(0) }}>Bugün</button></div>
    </form>
    <div className="info-panel"><p>Devir, seçilen başlangıçtan önceki hareketlerin toplamıdır. Kapanış seçilen dönemin sonunu, güncel stok ise tüm hareket geçmişini gösterir. Ters kayıtlar ayrıca gösterilir.</p></div>
    {error && <div className="page-error" role="alert">{error} <button className="secondary-button" type="button" onClick={() => void load()}>Tekrar Dene</button></div>}
    <section className="table-card table-scroll operation-summary-table">{loading && !data ? <div className="loading-state">Stok özeti yükleniyor…</div> : !data?.content.length ?
      <div className="empty-state"><strong>Seçilen koşullarda stok satırı bulunmuyor.</strong><p>Dönem hareketi veya stok bakiyesi olan ürün/birim satırları burada görünür.</p></div> :
      <table className="data-table"><thead><tr><th>Ürün</th><th>Birim</th><th>Devir</th><th>Açılış / Ters</th><th>Satın Alma</th><th>Satın Alma Ters</th><th>Emanet</th><th>Emanet Ters</th><th>Satılan</th><th>Satış İade</th><th>Fire</th><th>Fire Ters</th><th>Düzeltme + / -</th><th>Düzeltme Ters + / -</th><th>Transfer + / -</th><th>Transfer Ters + / -</th><th>Dönem Net</th><th>Kapanış</th><th>Güncel Stok</th><th></th></tr></thead>
        <tbody>{data.content.map(row => <tr key={`${row.productId}:${row.unit}`}><td><Link className="table-link" to={`/app/inventory/products/${row.productId}?unit=${row.unit}`}><strong>{row.productCode}</strong><br />{row.productName}</Link></td>
          <td>{unitLabel(row.unit)}</td><Quantity value={row.openingStock} unit={row.unit} /><td className="quantity-value">+{formatQuantity(row.openingInventory,row.unit)} / -{formatQuantity(row.openingInventoryReversed,row.unit)}</td><Quantity value={row.received} unit={row.unit} /><Quantity value={row.goodsReceiptReversed} unit={row.unit} /><Quantity value={row.consignmentReceived} unit={row.unit} /><Quantity value={row.consignmentReceiptReversed} unit={row.unit} />
          <Quantity value={row.sold} unit={row.unit} /><Quantity value={row.saleReturned} unit={row.unit} /><Quantity value={row.waste} unit={row.unit} /><Quantity value={row.wasteReversed} unit={row.unit} />
          <td className="quantity-value">+{formatQuantity(row.adjustmentIn, row.unit)} / -{formatQuantity(row.adjustmentOut, row.unit)}</td>
          <td className="quantity-value">+{formatQuantity(row.adjustmentOutReversed, row.unit)} / -{formatQuantity(row.adjustmentInReversed, row.unit)}</td>
          <td className="quantity-value">+{formatQuantity(row.transferIn, row.unit)} / -{formatQuantity(row.transferOut, row.unit)}</td>
          <td className="quantity-value">+{formatQuantity(row.transferOutReversed, row.unit)} / -{formatQuantity(row.transferInReversed, row.unit)}</td>
          <Quantity value={row.periodNetMovement} unit={row.unit} signed /><Quantity value={row.closingStock} unit={row.unit} warn /><Quantity value={row.currentStock} unit={row.unit} warn />
          <td><Link className="table-link" to={`/app/inventory/movements?branchId=${applied.branchId}&productId=${row.productId}&from=${applied.from}&to=${applied.to}`}>Hareketleri Gör</Link></td></tr>)}</tbody></table>}
    </section>
    {data && data.totalPages > 0 && <footer className="pagination"><span>Toplam {data.totalElements} ürün/birim satırı · Sayfa {data.number + 1}/{data.totalPages}</span><div>
      <button className="secondary-button" disabled={data.first || loading} onClick={() => setPage(value => value - 1)}>Önceki</button><button className="secondary-button" disabled={data.last || loading} onClick={() => setPage(value => value + 1)}>Sonraki</button></div></footer>}
  </div>
}

function Quantity({ value, unit, warn = false, signed = false }: { value: string | number; unit: InventoryOperationSummaryResponse['unit']; warn?: boolean; signed?: boolean }): React.JSX.Element {
  const number = Number(value)
  return <td className={`quantity-value${warn && number < 0 ? ' negative-stock' : ''}`}>{signed && number > 0 ? '+' : ''}{formatQuantity(value, unit)}</td>
}
function localDate(value: Date): string { const offset = value.getTimezoneOffset(); return new Date(value.getTime() - offset * 60_000).toISOString().slice(0, 10) }
function summaryError(error: unknown): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu şubenin stok özetini görüntüleme yetkiniz bulunmuyor.'
    return error.details.message === 'İşlem tamamlanamadı.' ? 'Stok özeti yüklenemedi. Lütfen tekrar deneyin.' : error.details.message
  }
  return 'Sunucuya ulaşılamıyor. Bağlantınızı kontrol edip tekrar deneyin.'
}
