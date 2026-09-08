import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { inventoryApi } from './api'
import { InventoryMovementTable } from './components/InventoryMovementTable'
import { movementTypeLabels, movementTypes } from './components/InventoryMovementTypeBadge'
import type { BranchInventoryResponse, InventoryMovementFilters, InventoryMovementResponse,
  InventoryMovementType, PagedResponse } from './types'

interface FilterValues { from: string; to: string; productId: string; movementType: InventoryMovementType | ''; search: string }
const emptyFilters: FilterValues = { from: '', to: '', productId: '', movementType: '', search: '' }

export function InventoryMovementsPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const [searchParams] = useSearchParams()
  const linkedBranchId = searchParams.get('branchId') ?? ''
  const branchId = currentUser?.accessibleBranches.some(branch => branch.id === linkedBranchId) ? linkedBranchId : selectedBranch?.id ?? ''
  const linkedFilters: FilterValues = { from: searchParams.get('from') ?? '', to: searchParams.get('to') ?? '',
    productId: searchParams.get('productId') ?? '', movementType: '', search: searchParams.get('search') ?? '' }
  const [products, setProducts] = useState<BranchInventoryResponse[]>([])
  const [draft, setDraft] = useState<FilterValues>(linkedFilters)
  const [applied, setApplied] = useState<FilterValues>(linkedFilters)
  const [data, setData] = useState<PagedResponse<InventoryMovementResponse> | null>(null)
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(async () => {
    if (!branchId) return
    setLoading(true); setError(null)
    try {
      const filters: InventoryMovementFilters = { page, size: 25, search: applied.search || undefined,
        from: applied.from ? startOfDay(applied.from) : undefined,
        to: applied.to ? endOfDay(applied.to) : undefined,
        productId: applied.productId || undefined, movementType: applied.movementType || undefined }
      setData(await inventoryApi.getBranchMovements(branchId, filters))
    } catch (caught) { setError(historyError(caught)) } finally { setLoading(false) }
  }, [branchId, applied, page])

  useEffect(() => { void load() }, [load])
  useEffect(() => {
    if (!branchId) return
    setProducts([])
    void inventoryApi.getBranchInventory(branchId).then(setProducts).catch(() => undefined)
  }, [branchId])
  if (!branchId) return <div className="feature-page"><div className="empty-state table-card"><strong>Stok için erişilebilir şube bulunmuyor.</strong></div></div>
  const effectiveBranch = currentUser?.accessibleBranches.find(branch => branch.id === branchId)
  const uniqueProducts = [...new Map(products.map(product => [product.productId, product])).values()]
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Envanter</p><h1>Stok Hareketleri</h1>
    <p>{effectiveBranch?.code} · {effectiveBranch?.name}</p></div><div className="toolbar-actions"><Link className="secondary-link" to="/app/inventory">Stok Listesine Dön</Link>
      <button className="secondary-button" disabled={loading} onClick={() => void load()}>Yenile</button></div></header>
    <form className="audit-filters form-card" onSubmit={event => { event.preventDefault(); setPage(0); setApplied(draft) }}>
      <label className="field">Lot / Stok Düzeltme No<input type="search" maxLength={100} value={draft.search} onChange={event => setDraft(value => ({ ...value, search: event.target.value }))} placeholder="LOT-000001 veya SDZ-000001" /></label>
      <label className="field">Başlangıç tarihi<input type="date" value={draft.from} onChange={event => setDraft(value => ({ ...value, from: event.target.value }))} /></label>
      <label className="field">Bitiş tarihi<input type="date" value={draft.to} onChange={event => setDraft(value => ({ ...value, to: event.target.value }))} /></label>
      <label className="field">Ürün<select value={draft.productId} onChange={event => setDraft(value => ({ ...value, productId: event.target.value }))}><option value="">Tümü</option>
        {uniqueProducts.map(product => <option key={product.productId} value={product.productId}>{product.productCode} · {product.productName}</option>)}</select></label>
      <label className="field">Hareket türü<select value={draft.movementType} onChange={event => setDraft(value => ({ ...value, movementType: event.target.value as InventoryMovementType | '' }))}><option value="">Tümü</option>
        {movementTypes.map(type => <option key={type} value={type}>{movementTypeLabels[type]}</option>)}</select></label>
      <div className="filter-actions"><button className="primary-button compact">Filtrele</button><button type="button" className="secondary-button" onClick={() => { setDraft(emptyFilters); setApplied(emptyFilters); setPage(0) }}>Temizle</button></div>
    </form>
    <div className="info-panel"><p>Stok hareketleri değiştirilemez. Güncel stok miktarı bu hareketlerin sunucu tarafından hesaplanan toplamından oluşur.</p></div>
    {error && <div className="page-error" role="alert">{error}</div>}
    <section className="table-card">{loading && !data ? <div className="loading-state">Stok hareketleri yükleniyor…</div> : <InventoryMovementTable rows={data?.content ?? []} />}</section>
    {data && data.totalPages > 0 && <footer className="pagination"><span>Toplam {data.totalElements} hareket · Sayfa {data.number + 1}/{data.totalPages}</span><div>
      <button className="secondary-button" disabled={data.first || loading} onClick={() => setPage(value => value - 1)}>Önceki</button><button className="secondary-button" disabled={data.last || loading} onClick={() => setPage(value => value + 1)}>Sonraki</button></div></footer>}
  </div>
}

function startOfDay(value: string): string { return new Date(`${value}T00:00:00`).toISOString() }
function endOfDay(value: string): string { return new Date(`${value}T23:59:59.999`).toISOString() }
function historyError(error: unknown): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu stok geçmişini görüntüleme yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Kayıt bulunamadı.'
    return error.details.message === 'İşlem tamamlanamadı.' ? 'Stok hareketleri yüklenemedi. Lütfen tekrar deneyin.' : error.details.message
  }
  return 'Sunucuya ulaşılamıyor. Bağlantınızı kontrol edip tekrar deneyin.'
}
