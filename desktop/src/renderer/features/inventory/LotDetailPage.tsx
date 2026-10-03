import { useCallback, useEffect, useRef, useState } from 'react'
import { identityKey, RouteIdentityGuard, type RouteRequest } from '../definitions/routeIdentity'
import { RefreshButton } from '../../shared/RefreshButton'
import { InfoTip } from '../../shared/InfoTip'
import { KeyFigures } from '../../shared/KeyFigures'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { formatDateTime, formatQuantity, unitLabel } from '../../shared/format'
import { inventoryApi } from './api'
import { InventoryMovementSection } from './components/InventoryMovementSection'
import type { BranchInventoryResponse, LotInventoryResponse } from './types'

export function LotDetailPage(): React.JSX.Element {
  const { lotId } = useParams()
  const [searchParams] = useSearchParams()
  const { currentUser, selectedBranch } = useAuth()
  const requestedBranchId = searchParams.get('branchId')
  const linkedBranch = requestedBranchId ? currentUser?.accessibleBranches.find(item => item.id === requestedBranchId) ?? null : null
  const branch = requestedBranchId ? linkedBranch : selectedBranch
  const routeKey = identityKey(lotId, branch?.id, currentUser?.organizationId)
  const identity = useRef(new RouteIdentityGuard()).current; identity.routeTo(routeKey)
  const [owner, setOwner] = useState<RouteRequest | null>(null)
  const navigate = useNavigate()
  const [lot, setLot] = useState<LotInventoryResponse | null>(null)
  const [product, setProduct] = useState<BranchInventoryResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(async () => {
    if (!branch || !lotId) return
    const request = identity.request(routeKey); setOwner(null)
    setLoading(true); setError(null); setLot(null); setProduct(null)
    try {
      const [lotResponse, inventoryRows] = await Promise.all([
        inventoryApi.getLotInventory(lotId), inventoryApi.getBranchInventory(branch.id)
      ])
      if (!request.isCurrent() || lotResponse.lotId !== lotId) return
      if (lotResponse.branchId !== branch.id) { navigate('/app/inventory', { replace: true }); return }
      setLot(lotResponse)
      setOwner(request)
      setProduct(inventoryRows.find(row => row.productId === lotResponse.productId && row.unit === lotResponse.unit) ?? null)
    } catch (caught) { if (request.isCurrent()) setError(errorMessage(caught, 'Lot bilgisi yüklenemedi.')) }
    finally { if (request.isCurrent()) setLoading(false) }
  }, [branch, lotId, navigate, identity, routeKey])

  useEffect(() => { identity.routeTo(routeKey); void load(); return () => identity.routeTo(undefined) }, [load, identity, routeKey])
  if (!branch) return <div className="feature-page"><div className="empty-state table-card"><strong>{requestedBranchId ? 'Bağlantıdaki şubeye erişim yetkiniz bulunmuyor.' : 'Stok için erişilebilir şube bulunmuyor.'}</strong></div></div>
  if (lot && !owner?.isCurrent()) return <div className="loading-state page-loading">Lot bakiyesi yükleniyor…</div>
  return <div className="feature-page">
    <header className="page-header"><div><p className="eyebrow">Lot Detayı</p><div className="title-row"><h1>{lot?.lotNumber ?? 'Lot'}</h1><RefreshButton onClick={() => void load()} loading={loading} /><InfoTip align="start" text="Lot bakiyesi mal kabul, satış ve iade hareketlerine göre hesaplanır. Bu ekrandan miktar, durum veya FIFO sırası değiştirilemez." /></div><p>{branch.code} · {branch.name}</p></div>
      <div className="toolbar-actions"><Link className="secondary-link" to={product ? `/app/inventory/products/${product.productId}?unit=${product.unit}&branchId=${branch.id}` : '/app/inventory'}>{product ? 'Ürün Stoğuna Dön' : 'Stok Listesine Dön'}</Link></div></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    {loading ? <div className="loading-state page-loading">Lot bakiyesi yükleniyor…</div> : lot && <>
      <section className="form-card lot-detail-grid"><div className="detail-item"><span>Lot Numarası</span><strong>{lot.lotNumber}</strong></div><div className="detail-item"><span>Ürün</span><strong>{product ? `${product.productCode} · ${product.productName}` : 'Ürün'}</strong></div>
        <div className="detail-item"><span>Şube</span><strong>{branch.code} · {branch.name}</strong></div><div className="detail-item"><span>Birim</span><strong>{unitLabel(lot.unit)}</strong></div><div className="detail-item"><span>Oluşum Kaynağı</span><strong>{lot.originType === 'CONSIGNMENT_RECEIPT' ? 'Emanet Mal Kabul' : lot.originType === 'STOCK_ADJUSTMENT' ? 'Manuel Stok Düzeltme' : lot.originType === 'STOCK_TRANSFER' ? 'Stok Transferi' : lot.originType === 'OPENING_INVENTORY' ? 'Açılış Stoku' : 'Satın Alma Mal Kabul'}</strong>{lot.goodsReceiptId && <Link className="table-link" to={`/app/receiving/${lot.goodsReceiptId}`}> Kaynağı Aç</Link>}{lot.consignmentReceiptId && <Link className="table-link" to={`/app/receiving/consignments/${lot.consignmentReceiptId}`}> Kaynağı Aç</Link>}{lot.stockAdjustmentId && <Link className="table-link" to={`/app/inventory/adjustments/${lot.stockAdjustmentId}`}> Kaynağı Aç</Link>}{lot.stockTransferId && <Link className="table-link" to={`/app/inventory/transfers/${lot.stockTransferId}`}> {lot.stockTransferNumber ?? 'Transferi Aç'}</Link>}</div><div className="detail-item"><span>Edinim Niteliği</span><strong>{lot.acquisitionType === 'CONSIGNMENT' ? 'Emanet / Komisyon' : 'Satın Alma'}</strong></div><div className="detail-item"><span>Alış Zamanı</span><strong>{formatDateTime(lot.receivedAt)}</strong></div><div className="detail-item"><span>Lot Durumu</span><strong>{lot.active ? 'Aktif' : 'Pasif'}</strong></div>{lot.originType === 'STOCK_TRANSFER' && <div className="detail-item detail-wide"><span>Transfer Provenansı</span><strong>{lot.transferSourceBranchCode} → {lot.transferDestinationBranchCode} · Kaynak lot {lot.sourceLotNumber}</strong></div>}</section>
      <KeyFigures items={[{label:'Toplam giriş',value:formatQuantity(lot.totalReceived, lot.unit)},{label:'Toplam çıkış',value:formatQuantity(lot.totalOutgoing, lot.unit)},{label:'Kalan miktar',value:formatQuantity(lot.remainingQuantity, lot.unit),emphasis:true},{label:'Birim',value:unitLabel(lot.unit)}]}/>
      <InventoryMovementSection scope="lot" lotId={lot.lotId} />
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
