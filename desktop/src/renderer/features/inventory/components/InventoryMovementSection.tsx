import { RefreshButton } from '../../../shared/RefreshButton'
import { useCallback, useEffect, useState } from 'react'
import { ApiClientError } from '../../../api/client'
import { inventoryApi } from '../api'
import { InventoryMovementTable } from './InventoryMovementTable'
import { movementTypeLabels, movementTypes } from './InventoryMovementTypeBadge'
import type { InventoryMovementType, PagedResponse, InventoryMovementResponse } from '../types'

interface Props { scope: 'product' | 'lot'; branchId?: string; productId?: string; lotId?: string }

export function InventoryMovementSection({ scope, branchId, productId, lotId }: Props): React.JSX.Element {
  const [data, setData] = useState<PagedResponse<InventoryMovementResponse> | null>(null)
  const [movementType, setMovementType] = useState<InventoryMovementType | ''>('')
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const load = useCallback(async () => {
    if ((scope === 'product' && (!branchId || !productId)) || (scope === 'lot' && !lotId)) return
    setLoading(true); setError(null)
    try {
      const filters = { movementType: movementType || undefined, page, size: 25 }
      setData(scope === 'product'
        ? await inventoryApi.getProductMovements(productId!, branchId!, filters)
        : await inventoryApi.getLotMovements(lotId!, filters))
    } catch (caught) { setError(historyError(caught)) } finally { setLoading(false) }
  }, [scope, branchId, productId, lotId, movementType, page])
  useEffect(() => { void load() }, [load])

  return <section className="table-card detail-section"><div className="section-heading"><div><h2>Hareket Geçmişi</h2>
    <p>Kesinleşmiş stok hareketleri değiştirilemez ve izlenebilir biçimde saklanır.</p></div><div className="toolbar-actions">
      <label className="compact-filter">Hareket<select value={movementType} onChange={event => { setMovementType(event.target.value as InventoryMovementType | ''); setPage(0) }}>
        <option value="">Tümü</option>{movementTypes.map(type => <option key={type} value={type}>{movementTypeLabels[type]}</option>)}</select></label>
      <RefreshButton inline onClick={() => void load()} loading={loading} /></div></div>
    {error && <div className="page-error" role="alert">{error}</div>}
    {loading && !data ? <div className="loading-state">Stok hareketleri yükleniyor…</div> : <InventoryMovementTable rows={data?.content ?? []} showProduct={scope === 'lot'} />}
    {data && data.totalPages > 0 && <footer className="pagination"><span>Toplam {data.totalElements} hareket · Sayfa {data.number + 1}/{data.totalPages}</span><div>
      <button className="secondary-button" disabled={data.first || loading} onClick={() => setPage(value => value - 1)}>Önceki</button>
      <button className="secondary-button" disabled={data.last || loading} onClick={() => setPage(value => value + 1)}>Sonraki</button></div></footer>}
  </section>
}

function historyError(error: unknown): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu stok geçmişini görüntüleme yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Kayıt bulunamadı.'
    return error.details.message === 'İşlem tamamlanamadı.' ? 'Stok hareketleri yüklenemedi. Lütfen tekrar deneyin.' : error.details.message
  }
  return 'Sunucuya ulaşılamıyor. Bağlantınızı kontrol edip tekrar deneyin.'
}
