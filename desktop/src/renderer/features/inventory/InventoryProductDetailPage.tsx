import { useCallback, useEffect, useRef, useState } from 'react'
import { identityKey, RouteIdentityGuard, type RouteRequest } from '../definitions/routeIdentity'
import { RefreshButton } from '../../shared/RefreshButton'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { formatDateTime, formatQuantity, unitLabel } from '../../shared/format'
import { inventoryApi } from './api'
import { StockLevelBadge } from './components/StockLevelBadge'
import { InventoryMovementSection } from './components/InventoryMovementSection'
import type { BranchInventoryResponse, ProductLotInventoryResponse, UnitOfMeasure } from './types'
import { InfoTip } from '../../shared/InfoTip'

const supportedUnits: UnitOfMeasure[] = ['KG', 'PIECE', 'CRATE', 'BOX', 'BAG', 'BUNCH']

export function InventoryProductDetailPage(): React.JSX.Element {
  const { productId } = useParams()
  const [searchParams] = useSearchParams()
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const requestedUnit = searchParams.get('unit')
  const requestedBranchId = searchParams.get('branchId')
  const linkedBranch = requestedBranchId ? currentUser?.accessibleBranches.find(item => item.id === requestedBranchId) ?? null : null
  const branch = requestedBranchId ? linkedBranch : selectedBranch
  const unit = supportedUnits.includes(requestedUnit as UnitOfMeasure) ? requestedUnit as UnitOfMeasure : undefined
  const routeKey = identityKey(productId, branch?.id, unit, currentUser?.organizationId)
  const identity = useRef(new RouteIdentityGuard()).current; identity.routeTo(routeKey)
  const [owner, setOwner] = useState<RouteRequest | null>(null)
  const [product, setProduct] = useState<BranchInventoryResponse | null>(null)
  const [lots, setLots] = useState<ProductLotInventoryResponse[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(async () => {
    if (!branch || !productId) return
    const request = identity.request(routeKey); setOwner(null)
    setLoading(true); setError(null); setProduct(null); setLots([])
    try {
      const [inventoryRows, lotRows] = await Promise.all([
        inventoryApi.getBranchInventory(branch.id), inventoryApi.getProductLots(branch.id, productId, unit)
      ])
      if (!request.isCurrent()) return
      const productRow = inventoryRows.find(row => row.productId === productId && (!unit || row.unit === unit))
      if (!productRow) { setError('Bu ürün için seçili şubede stok hareketi bulunamadı.'); return }
      if (lotRows.some(lot => lot.branchId !== branch.id || lot.productId !== productId)) {
        navigate('/app/inventory', { replace: true }); return
      }
      setProduct(productRow); setLots(lotRows)
      setOwner(request)
    } catch (caught) { if (request.isCurrent()) setError(errorMessage(caught, 'Ürün stok detayı yüklenemedi.')) }
    finally { if (request.isCurrent()) setLoading(false) }
  }, [branch, productId, unit, navigate, identity, routeKey])

  useEffect(() => { identity.routeTo(routeKey); void load(); return () => identity.routeTo(undefined) }, [load, identity, routeKey])
  if (!branch) return <BlockingState inaccessible={Boolean(requestedBranchId)} />
  if (product && !owner?.isCurrent()) return <div className="loading-state page-loading">Ürün stoğu yükleniyor…</div>
  return <div className="feature-page">
    <header className="page-header"><div><p className="eyebrow">Stok Detayı</p><div className="title-row"><h1>{product?.productName ?? 'Ürün stoğu'}</h1><RefreshButton onClick={() => void load()} loading={loading} /></div><p>{branch.code} · {branch.name}</p></div></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    {loading ? <div className="loading-state page-loading">Ürün stoğu yükleniyor…</div> : product && <>
      <section className="form-card detail-grid"><div className="detail-item"><span>Ürün Kodu</span><strong>{product.productCode}</strong></div><div className="detail-item"><span>Ürün</span><strong>{product.productName}</strong></div>
        <div className="detail-item"><span>Birim</span><strong>{unitLabel(product.unit)}</strong></div><div className="detail-item"><span>Mevcut Stok</span><strong>{formatQuantity(product.totalQuantity, product.unit)}</strong></div></section>
      <section className="table-card detail-section"><div className="section-heading"><div><h2>Kalan FIFO lotları<InfoTip text="Lotlar sistem tarafından oluşturulur ve alış zamanı sırasıyla gösterilir." /></h2></div><StockLevelBadge quantity={product.totalQuantity} /></div>
        <div className="table-scroll">{lots.length === 0 ? <div className="empty-state"><strong>Pozitif bakiyeli lot bulunmuyor.</strong><p>Aggregate stok, ters kayıtlar veya sıfır bakiye nedeniyle lot içermeyebilir.</p></div> :
          <table className="data-table"><thead><tr><th>FIFO Sırası</th><th>Lot Numarası</th><th>Alış Zamanı</th><th>Birim</th><th>Toplam Giriş</th><th>Toplam Çıkış</th><th className="numeric-cell">Kalan</th><th></th></tr></thead><tbody>{lots.map((lot, index) =>
            <tr key={lot.lotId}><td><span className="fifo-position">{index + 1}</span></td><td><strong>{lot.lotNumber}</strong></td><td>{formatDateTime(lot.receivedAt)}</td><td>{unitLabel(lot.unit)}</td><td>{formatQuantity(lot.totalReceived, lot.unit)}</td><td>{formatQuantity(lot.totalOutgoing, lot.unit)}</td><td className="quantity-value">{formatQuantity(lot.remainingQuantity, lot.unit)}</td>
              <td><Link className="table-link" to={`/app/inventory/lots/${lot.lotId}?branchId=${branch.id}`}>Lotu Aç</Link></td></tr>)}</tbody></table>}</div></section>
      <InventoryMovementSection scope="product" branchId={branch.id} productId={productId} />
      <div className="info-panel"><h2>Kesinleşmiş stok</h2><p>Bu miktarlar stok hareketlerinin toplamından hesaplanır. Lot sırası ve kalan miktarlar kullanıcı tarafından değiştirilemez.</p></div>
    </>}
  </div>
}

function BlockingState({ inaccessible = false }: { inaccessible?: boolean }): React.JSX.Element {
  return <div className="feature-page"><div className="empty-state table-card"><strong>{inaccessible ? 'Bağlantıdaki şubeye erişim yetkiniz bulunmuyor.' : 'Stok için erişilebilir şube bulunmuyor.'}</strong></div></div>
}

function errorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu stok detayını görüntülemek için yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Ürün bulunamadı.'
    return error.details.message === 'İşlem tamamlanamadı.' ? `${fallback} Lütfen tekrar deneyin.` : error.details.message
  }
  return `${fallback} Lütfen tekrar deneyin.`
}
