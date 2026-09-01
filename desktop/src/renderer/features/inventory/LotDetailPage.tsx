import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { formatDateTime, formatQuantity, unitLabel } from '../../shared/format'
import { inventoryApi } from './api'
import { InventoryMovementSection } from './components/InventoryMovementSection'
import type { BranchInventoryResponse, LotInventoryResponse } from './types'

export function LotDetailPage(): React.JSX.Element {
  const { lotId } = useParams()
  const { selectedBranch } = useAuth()
  const navigate = useNavigate()
  const [lot, setLot] = useState<LotInventoryResponse | null>(null)
  const [product, setProduct] = useState<BranchInventoryResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(async () => {
    if (!selectedBranch || !lotId) return
    setLoading(true); setError(null); setLot(null); setProduct(null)
    try {
      const [lotResponse, inventoryRows] = await Promise.all([
        inventoryApi.getLotInventory(lotId), inventoryApi.getBranchInventory(selectedBranch.id)
      ])
      if (lotResponse.branchId !== selectedBranch.id) { navigate('/app/inventory', { replace: true }); return }
      setLot(lotResponse)
      setProduct(inventoryRows.find(row => row.productId === lotResponse.productId && row.unit === lotResponse.unit) ?? null)
    } catch (caught) { setError(errorMessage(caught, 'Lot bilgisi yüklenemedi.')) }
    finally { setLoading(false) }
  }, [selectedBranch, lotId, navigate])

  useEffect(() => { void load() }, [load])
  if (!selectedBranch) return <div className="feature-page"><div className="empty-state table-card"><strong>Stok için erişilebilir şube bulunmuyor.</strong></div></div>
  return <div className="feature-page">
    <header className="page-header"><div><p className="eyebrow">Lot Detayı</p><h1>{lot?.lotNumber ?? 'Lot'}</h1><p>{selectedBranch.code} · {selectedBranch.name}</p></div>
      <div className="toolbar-actions"><Link className="secondary-link" to={product ? `/app/inventory/products/${product.productId}?unit=${product.unit}` : '/app/inventory'}>{product ? 'Ürün Stoğuna Dön' : 'Stok Listesine Dön'}</Link><button className="primary-button compact" disabled={loading} onClick={() => void load()}>{loading ? 'Yenileniyor…' : 'Yenile'}</button></div></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    {loading ? <div className="loading-state page-loading">Lot bakiyesi yükleniyor…</div> : lot && <>
      <section className="form-card lot-detail-grid"><div className="detail-item"><span>Lot Numarası</span><strong>{lot.lotNumber}</strong></div><div className="detail-item"><span>Ürün</span><strong>{product ? `${product.productCode} · ${product.productName}` : 'Ürün'}</strong></div>
        <div className="detail-item"><span>Şube</span><strong>{selectedBranch.code} · {selectedBranch.name}</strong></div><div className="detail-item"><span>Birim</span><strong>{unitLabel(lot.unit)}</strong></div><div className="detail-item"><span>Oluşum Kaynağı</span><strong>{lot.originType === 'STOCK_ADJUSTMENT' ? 'Manuel Stok Düzeltme' : lot.originType === 'STOCK_TRANSFER' ? 'Stok Transferi' : 'Mal Kabul'}</strong>{lot.stockAdjustmentId && <Link className="table-link" to={`/app/inventory/adjustments/${lot.stockAdjustmentId}`}> Kaynağı Aç</Link>}{lot.stockTransferId && <Link className="table-link" to={`/app/inventory/transfers/${lot.stockTransferId}`}> {lot.stockTransferNumber ?? 'Transferi Aç'}</Link>}</div><div className="detail-item"><span>Alış Zamanı</span><strong>{formatDateTime(lot.receivedAt)}</strong></div><div className="detail-item"><span>Lot Durumu</span><strong>{lot.active ? 'Aktif' : 'Pasif'}</strong></div>{lot.originType === 'STOCK_TRANSFER' && <div className="detail-item detail-wide"><span>Transfer Provenance</span><strong>{lot.transferSourceBranchCode} → {lot.transferDestinationBranchCode} · Kaynak lot {lot.sourceLotNumber}</strong></div>}</section>
      <section className="lot-balance-card"><div><span>Toplam Giriş</span><strong>{formatQuantity(lot.totalReceived, lot.unit)}</strong></div><div><span>Toplam Çıkış</span><strong>{formatQuantity(lot.totalOutgoing, lot.unit)}</strong></div><div className="prominent"><span>Kalan Miktar</span><strong>{formatQuantity(lot.remainingQuantity, lot.unit)}</strong></div></section>
      <InventoryMovementSection scope="lot" lotId={lot.lotId} />
      <div className="info-panel"><h2>Salt okunur lot bakiyesi</h2><p>Lot bakiyesi mal kabul, satış ve iade hareketlerine göre hesaplanır. Bu ekrandan miktar, durum veya FIFO sırası değiştirilemez.</p></div>
    </>}
  </div>
}

function errorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu lotu görüntülemek için yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Lot bulunamadı.'
    return error.details.message === 'İşlem tamamlanamadı.' ? fallback : error.details.message
  }
  return fallback
}
