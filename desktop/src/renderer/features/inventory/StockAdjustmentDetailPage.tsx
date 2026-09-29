import { RefreshButton } from '../../shared/RefreshButton'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { formatDateTime, formatQuantity, unitLabel } from '../../shared/format'
import { inventoryApi } from './api'
import type { StockAdjustmentResponse, StockAdjustmentType } from './types'
import { useNotify } from '../../shared/notifications'
import { InfoTip } from '../../shared/InfoTip'
import { RouteIdentityGuard } from '../definitions/routeIdentity'

const labels: Record<StockAdjustmentType, string> = {
  ADJUSTMENT_IN: 'Stok Düzeltme Girişi', ADJUSTMENT_OUT: 'Stok Düzeltme Çıkışı', WASTE: 'Fire / Zayi'
}

export function StockAdjustmentDetailPage(): React.JSX.Element {
  const { adjustmentId } = useParams()
  const { currentUser } = useAuth()
  const [data, setData] = useState<StockAdjustmentResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const notify = useNotify(); const setSuccess = (message: string | null): void => { if (message) notify.success(message) }
  const [confirming, setConfirming] = useState(false)
  const [reversing, setReversing] = useState(false)
  const identity=useRef(new RouteIdentityGuard());identity.current.routeTo(adjustmentId)
  const canReverse = currentUser?.roles.some(role => role === 'ORG_ADMIN' || role === 'MANAGER') ?? false
  const load = useCallback(async () => {
    if (!adjustmentId) return
    const request=identity.current.request(adjustmentId);setData(null);setConfirming(false);setReversing(false);setLoading(true); setError(null)
    try { const value=await inventoryApi.getAdjustment(adjustmentId);if(request.accepts(value.id))setData(value) }
    catch (caught) { if(request.isCurrent())setError(caught instanceof ApiClientError ? caught.details.message : 'Stok düzeltmesi yüklenemedi.') }
    finally { if(request.isCurrent())setLoading(false) }
  }, [adjustmentId])
  useEffect(() => { void load() }, [load])
  const reverse = async (): Promise<void> => {
    if (!adjustmentId || reversing||data?.id!==adjustmentId) return
    const target=data.id,request=identity.current.request(adjustmentId)
    setReversing(true); setError(null); setSuccess(null)
    try {
      const value=await inventoryApi.reverseAdjustment(target);if(!request.accepts(value.id))return;setData(value)
      setSuccess('Stok düzeltmesi tersine alındı. Orijinal kayıt ve hareketler korunmuştur.')
      setConfirming(false)
    } catch (caught) {
      if(request.isCurrent()){setError(reverseError(caught));setConfirming(false)}
    } finally { if(request.isCurrent())setReversing(false) }
  }
  if(data&&data.id!==adjustmentId)return <div className="loading-state page-loading">Stok düzeltmesi yükleniyor…</div>
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Manuel Stok Düzeltme</p><div className="title-row"><h1>{data ? `${data.businessNumber} · ${labels[data.type]}` : 'Stok düzeltmesi'}</h1><RefreshButton onClick={() => void load()} loading={loading} /></div><p>{data ? `${data.branchCode} · ${data.branchName}` : ''}</p></div><div className="toolbar-actions"><Link className="secondary-link" to="/app/inventory/movements">Stok Hareketleri</Link></div></header>
    {error && <div className="page-error" role="alert">{error}</div>}{loading ? <div className="loading-state page-loading">Stok düzeltmesi yükleniyor…</div> : data && <>
      <section className="form-card detail-grid"><div className="detail-item"><span>Durum</span><strong><span className={`status-badge ${data.status === 'ACTIVE' ? 'status-active' : 'status-reversed'}`}>{data.status === 'ACTIVE' ? 'Aktif' : 'Tersine Alındı'}</span></strong></div><div className="detail-item"><span>İşlem</span><strong>{labels[data.type]}</strong></div><div className="detail-item"><span>Ürün</span><strong>{data.productCode} · {data.productName}</strong></div><div className="detail-item"><span>Miktar</span><strong>{data.type === 'ADJUSTMENT_IN' ? '+' : '-'}{formatQuantity(data.quantity, data.unit)}</strong></div><div className="detail-item"><span>Birim</span><strong>{unitLabel(data.unit)}</strong></div><div className="detail-item"><span>Kullanıcı</span><strong>{data.createdByUsername}</strong></div><div className="detail-item"><span>Zaman</span><strong>{formatDateTime(data.createdAt)}</strong></div><div className="detail-item detail-wide"><span>Sebep</span><strong>{data.reason}</strong></div>{data.notes && <div className="detail-item detail-wide"><span>Not</span><strong>{data.notes}</strong></div>}</section>
      <section className="table-card detail-section"><div className="section-heading"><div><h2>Etkilenen lotlar<InfoTip text="FIFO dağıtımı ve stok düzeltmesinin kaynak lot kayıtları." /></h2></div></div><div className="table-scroll"><table className="data-table"><thead><tr><th>Lot</th><th>Miktar</th><th></th></tr></thead><tbody>{data.allocations.map(row => <tr key={row.id}><td>{row.lotNumber}</td><td>{formatQuantity(row.quantity, data.unit)}</td><td><Link className="table-link" to={`/app/inventory/lots/${row.lotId}`}>Lotu Aç</Link></td></tr>)}</tbody></table></div></section>
      <div className="info-panel"><p>{data.status === 'REVERSED' ? 'Tersine alındı. Orijinal adjustment, allocation ve stok hareketleri korunmuş; stok etkisi compensating hareketlerle dengelenmiştir.' : 'Bu kayıt salt okunurdur. Stok etkisi append-only hareketlerle korunur ve finansal bakiye oluşturmaz.'}</p></div>
      {canReverse && data.status === 'ACTIVE' && <div className="form-actions"><button className="danger-button" type="button" onClick={() => setConfirming(true)}>Stok Düzeltmesini Tersine Al</button></div>}
      {confirming && <ConfirmDialog title="Stok Düzeltmesini Tersine Al" confirmLabel="Tersine Al" danger busy={reversing} busyLabel="Tersine alınıyor…" onClose={() => setConfirming(false)} onConfirm={() => void reverse()}><p>{confirmation(data.type)}</p><p>Orijinal kayıt ve hareketler silinmez. İşlem denetim kaydına alınır.</p></ConfirmDialog>}
    </>}
  </div>
}

function confirmation(type: StockAdjustmentType): string {
  if (type === 'ADJUSTMENT_IN') return 'Bu işlem manuel stok girişini tersine alacaktır. Girişle oluşturulan stoktan herhangi bir çıkış yapılmışsa işlem gerçekleştirilemez. Stok etkisi ters hareketle dengelenir.'
  if (type === 'ADJUSTMENT_OUT') return 'Bu işlem stok çıkışını tersine alarak miktarları çıkışın yapıldığı aynı lotlara geri ekler. Orijinal kayıt ve hareketler korunur.'
  return 'Bu işlem fire/zayi kaydını tersine alarak miktarı ilgili lotlara geri ekler. Orijinal kayıt silinmez.'
}

function reverseError(error: unknown): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu stok düzeltmesini tersine alma yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Stok düzeltmesi bulunamadı.'
    return error.details.message
  }
  return 'Stok düzeltmesi tersine alınamadı. Sunucuya ulaşılamıyor.'
}
