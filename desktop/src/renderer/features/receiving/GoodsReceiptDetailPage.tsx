import { useSubmissionLock } from '../../shared/useSubmissionLock'
import { PrintSignatures } from '../../shared/PrintSignatures'
import { ExportMenu } from '../../shared/ExportMenu'
import { PrintLetterhead } from '../../shared/PrintLetterhead'
import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { identityKey, RouteIdentityGuard, type RouteRequest } from '../definitions/routeIdentity'
import { Link, Navigate, useNavigate, useParams } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { receivingApi } from './api'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { ReceiptStatusBadge } from './components/ReceiptStatusBadge'
import { formatDate, formatDateTime, formatMoney, formatQuantity, formatUnitCost } from './format'
import type { GoodsReceiptResponse, ProducerResponse, ProductResponse } from './types'
import { NotesSection } from '../operational/NotesSection'
import { lineMoney } from '../../shared/documentMath'
import { useNotify } from '../../shared/notifications'
import { KeyFigures } from '../../shared/KeyFigures'
import { MoreMenu } from '../../shared/MoreMenu'

type PendingAction = 'complete' | 'cancel' | 'reverse' | null

export function GoodsReceiptDetailPage(): React.JSX.Element {
  const { receiptId } = useParams()
  const { currentUser, selectedBranch } = useAuth()
  const routeKey = identityKey(receiptId, currentUser?.organizationId, selectedBranch?.id)
  const identity = useRef(new RouteIdentityGuard()).current; identity.routeTo(routeKey)
  const [owner, setOwner] = useState<RouteRequest | null>(null)
  const navigate = useNavigate()
  const [receipt, setReceipt] = useState<GoodsReceiptResponse | null>(null)
  const [producers, setProducers] = useState<ProducerResponse[]>([])
  const [products, setProducts] = useState<ProductResponse[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [pendingAction, setPendingAction] = useState<PendingAction>(null)
  const [acting, setActing] = useSubmissionLock()
  const notify = useNotify(); const setSuccess = (message: string | null): void => { if (message) notify.success(message) }

  const load = useCallback(async () => {
    if (!receiptId || !currentUser) return
    const request = identity.request(routeKey)
    setReceipt(null); setOwner(null); setProducers([]); setProducts([]); setPendingAction(null); setActing(false)
    setLoading(true)
    setError(null)
    try {
      const [receiptData, producerData, productData] = await Promise.all([
        receivingApi.getReceipt(receiptId),
        receivingApi.listProducers(currentUser.organizationId),
        receivingApi.listProducts(currentUser.organizationId)
      ])
      if (!request.isCurrent() || receiptData.id !== receiptId) return
      setReceipt(receiptData)
      setOwner(request)
      setProducers(producerData)
      setProducts(productData)
    } catch (caught) {
      if (request.isCurrent()) setError(detailError(caught))
    } finally {
      if (request.isCurrent()) setLoading(false)
    }
  }, [receiptId, currentUser, identity, routeKey, setActing])

  useEffect(() => { identity.routeTo(routeKey); void load(); return () => identity.routeTo(undefined) }, [load, identity, routeKey])
  useEffect(() => {
    if (owner?.isCurrent() && receipt && receipt.id === receiptId && selectedBranch && receipt.branchId !== selectedBranch.id) navigate('/app/receiving', { replace: true })
  }, [receipt, receiptId, owner, selectedBranch, navigate])

  const producerName = useMemo(() => producers.find(producer => producer.id === receipt?.producerId)?.name, [producers, receipt])
  const productMap = useMemo(() => new Map(products.map(product => [product.id, product])), [products])

  if (!selectedBranch) return <Navigate to="/app/receiving" replace />
  if (!receiptId) return <Navigate to="/app/receiving" replace />

  async function executeAction(): Promise<void> {
    if (!receiptId || receipt?.id !== receiptId || !owner?.isCurrent() || receipt.branchId !== selectedBranch?.id || !pendingAction || acting) return
    const request = owner
    if (!setActing(true)) return
    setError(null)
    setSuccess(null)
    try {
      if (pendingAction === 'complete') await receivingApi.completeReceipt(receipt.id)
      else if (pendingAction === 'cancel') await receivingApi.cancelReceipt(receipt.id)
      else await receivingApi.reverseReceipt(receipt.id)
      if (!request.isCurrent()) return
      if (pendingAction === 'complete') notify.success('Mal kabul tamamlandı. Lotlar ve stok hareketleri oluşturuldu.')
      else if (pendingAction === 'cancel') notify.success('Mal kabul iptal edildi.')
      if (pendingAction === 'reverse') {
        setSuccess('Tersine alındı. Orijinal işlem geçmişi korunmuştur; stok ve cari etkileri ters kayıtlarla dengelenmiştir.')
      }
      setPendingAction(null)
      await load()
    } catch (caught) {
      if (request.isCurrent()) { setError(actionError(caught, pendingAction)); setPendingAction(null) }
    } finally {
      if (request.isCurrent()) setActing(false)
    }
  }

  if ((loading && !receipt) || (receipt && (receipt.id !== receiptId || !owner?.isCurrent() || receipt.branchId !== selectedBranch.id))) return <div className="loading-state page-loading">Mal kabul yükleniyor…</div>

  return (
    <div className="feature-page">
      {receipt && <PrintLetterhead title={`Mal Kabul ${receipt.receiptNumber}`} subtitle={`${producerName ?? ''} · ${formatDate(receipt.receiptDate)}`} />}
      <header className="page-header">
        <div><p className="eyebrow">Mal Kabul Detayı</p><div className="title-with-status"><h1>{receipt?.receiptNumber ?? 'Mal Kabul'}</h1>{receipt && <ReceiptStatusBadge status={receipt.status} />}</div><p>{receipt ? formatDate(receipt.receiptDate) : 'Kayıt bilgisi yüklenemedi'}</p></div>
        <div className="toolbar-actions"><MoreMenu>{receipt&&<Link to={`/app/reminders/new?entityType=GOODS_RECEIPT&entityId=${receipt.id}`}>Hatırlatma oluştur</Link>}</MoreMenu>{receipt&&<ExportMenu fileName={`mal-kabul-${receipt.receiptNumber}`} csvHint="Ürün satırları ve tutarlar" csvRows={() => [
          ['Mal kabul no', receipt.receiptNumber], ['Üretici', producerName ?? ''], ['Tarih', formatDate(receipt.receiptDate)], ['Durum', receipt.status], [],
          ['Ürün', 'Miktar', 'Birim', 'Birim maliyet', 'Satır maliyeti', 'Brüt', 'Dara', 'Net', 'Not'],
          ...receipt.items.map(item => { const product = productMap.get(item.productId); return [product ? `${product.code} · ${product.name}` : '', item.quantity, item.unit, item.unitCost ?? '', item.unitCost == null ? '' : lineMoney(String(item.quantity), String(item.unitCost)), item.grossWeightKg ?? '', item.tareWeightKg ?? '', item.netWeightKg ?? '', item.notes ?? ''] }),
          [], ['Alım tutarı', receipt.purchaseSubtotal ?? ''], ['Ticari düzeltmeler', receipt.chargeTotal ?? ''], ['Üretici alacağı', receipt.producerPayableAmount ?? '']
        ]} />}
          {receipt?.status === 'DRAFT' && <>
            <Link className="secondary-link" to={`/app/receiving/${receipt.id}/edit`}>Taslağı Düzenle</Link>
            <button type="button" className="danger-button" onClick={() => setPendingAction('cancel')}>Taslağı İptal Et</button>
            <button type="button" className="primary-button compact" onClick={() => setPendingAction('complete')}>Mal Kabulü Tamamla</button>
          </>}
          {receipt?.status === 'COMPLETED' && <button type="button" className="danger-button"
            onClick={() => setPendingAction('reverse')}>Mal Kabulü Tersine Al</button>}
        </div>
      </header>
      {error && <div className="page-error" role="alert">{error}</div>}
      
      {receipt && <>
        <KeyFigures items={[
          { label: 'Üretici', value: producerName ?? 'Üretici kaydı' },
          { label: 'Fiş tarihi', value: formatDate(receipt.receiptDate) },
          { label: 'Satır', value: `${receipt.items.length} satır` },
          receipt.status === 'DRAFT' ? { label: 'Tutar', value: 'Tamamlanınca hesaplanır', emphasis: false } : { label: 'Üretici alacağı', value: formatMoney(receipt.producerPayableAmount), emphasis: true }
        ]} />
        <section className="detail-grid form-card detail-meta">
          <Detail label="Şube" value={`${selectedBranch.code} · ${selectedBranch.name}`} />
          <Detail label="Oluşturma" value={formatDateTime(receipt.createdAt)} />
          <Detail label="Not" value={receipt.notes || '—'} wide />
        </section>
        <section className="table-card detail-section">
          <div className="section-heading"><div><h2>Ürün satırları</h2><p>{receipt.items.length} satır</p></div></div>
          <div className="table-scroll"><table className="data-table"><thead><tr><th>Ürün</th><th>Miktar</th><th>Birim maliyet</th><th>Satır maliyeti</th><th>Birim ağırlık</th><th>Brüt</th><th>Dara</th><th>Net</th><th>Not</th></tr></thead>
            <tbody>{receipt.items.map(item => {
              const product = productMap.get(item.productId)
              const lineCost = item.unitCost == null ? null : lineMoney(String(item.quantity),String(item.unitCost))
              return <tr key={item.id}><td><strong>{product ? `${product.code} · ${product.name}` : 'Ürün kaydı'}</strong></td><td>{formatQuantity(item.quantity, item.unit)}</td><td>{formatUnitCost(item.unitCost)}</td><td>{formatMoney(lineCost)}</td><td>{formatQuantity(item.unitWeightKg, 'KG')}</td><td>{formatQuantity(item.grossWeightKg, 'KG')}</td><td>{formatQuantity(item.tareWeightKg, 'KG')}</td><td>{formatQuantity(item.netWeightKg, 'KG')}</td><td>{item.notes || '—'}</td></tr>
            })}</tbody></table></div>
        </section>
        <CommercialSection receipt={receipt} />
        <NotesSection entityType="GOODS_RECEIPT" entityId={receipt.id}/>
        <PrintSignatures preparedByCurrentUser parties={[{ title: 'Teslim alan', note: 'Hal personeli / HAL ERP kullanıcısı' }, { title: 'Teslim eden', note: producerName ?? 'Üretici' }]} />
      </>}
      {pendingAction === 'complete' && <ConfirmDialog title="Mal kabul tamamlansın mı?" confirmLabel="Tamamla" busy={acting} onClose={() => setPendingAction(null)} onConfirm={() => void executeAction()}>
        <p>Bu işlem stok lotlarını oluşturur, stoğu artırır; otomatik ve seçili manuel ticari kuralları yeniden doğrulayıp üretici alacağını kaydeder.</p><p>Tamamlanan ticari hesaplama daha sonra değiştirilemez.</p>
        <p><strong>Tamamlanan mal kabul yalnızca oluşturduğu stoklar hiç tüketilmediyse ters kayıtlarla geri alınabilir.</strong></p>
      </ConfirmDialog>}
      {pendingAction === 'cancel' && <ConfirmDialog title="Taslak iptal edilsin mi?" confirmLabel="Taslağı İptal Et" danger busy={acting} onClose={() => setPendingAction(null)} onConfirm={() => void executeAction()}>
        <p>Bu taslak iptal durumuna alınacak ve artık tamamlanamayacaktır.</p>
      </ConfirmDialog>}
      {pendingAction === 'reverse' && <ConfirmDialog title="Mal kabul tersine alınsın mı?"
        confirmLabel="Mal Kabulü Tersine Al" danger busy={acting} onClose={() => setPendingAction(null)}
        onConfirm={() => void executeAction()}>
        <p>Bu işlem tamamlanmış mal kabulü silmez. Orijinal kayıt ve ticari değerler korunur. Mal kabulün oluşturduğu stok ve müstahsil cari hareketleri ters kayıtlarla geri alınır.</p>
        <p><strong>Bu mal kabule ait stoklardan satış veya başka bir çıkış yapıldıysa işlem gerçekleştirilemez.</strong></p>
      </ConfirmDialog>}
    </div>
  )
}

function CommercialSection({ receipt }: { receipt: GoodsReceiptResponse }): React.JSX.Element {
  if (receipt.status === 'DRAFT') return <section className="info-panel"><h2>Ticari hesaplama bekleniyor</h2><p>Alım tutarı, ticari masraflar ve üretici alacağı mal kabul tamamlandığında kesinleştirilir.</p></section>
  return <section className="commercial-card">
    <div className="summary-grid"><Summary label="Alım tutarı" value={formatMoney(receipt.purchaseSubtotal)} /><Summary label="Ticari düzeltmeler" value={formatMoney(receipt.chargeTotal)} /><Summary label="Üretici alacağı" value={formatMoney(receipt.producerPayableAmount)} prominent /></div>
    {receipt.charges.length > 0 && <div className="table-scroll"><table className="data-table charge-table"><thead><tr><th>Tanım</th><th>Hesaplama</th><th>Etki</th><th>Oran / Sabit</th><th>Matrah</th><th>Tutar</th><th className="numeric-cell">Net etki</th></tr></thead>
      <tbody>{receipt.charges.map(charge => <tr key={charge.id}><td><strong>{charge.chargeName}</strong><small>{charge.chargeCode}</small></td><td>{charge.calculationType === 'PERCENTAGE' ? 'Yüzde' : 'Sabit'}</td><td>{charge.effect === 'ADD' ? 'Ekleme' : 'Kesinti'}</td><td>{charge.calculationType === 'PERCENTAGE' ? `% ${charge.ratePercent}` : formatMoney(charge.fixedAmount)}</td><td>{formatMoney(charge.baseAmount)}</td><td>{formatMoney(charge.amount)}</td><td className={charge.effect === 'DEDUCT' ? 'negative-value' : 'positive-value'}>{formatMoney(charge.signedAmount)}</td></tr>)}</tbody></table></div>}
    {receipt.charges.length === 0 && <p className="muted commercial-empty">Bu işleme uygulanan ticari masraf bulunmuyor.</p>}
    {receipt.status === 'COMPLETED' && <p className="readonly-note">Bu kayıt yalnızca stokları hiç tüketilmediyse ters kayıtlarla geri alınabilir.</p>}
    {receipt.status === 'REVERSED' && <p className="readonly-note">Tersine alındı. Orijinal ticari değerler ve işlem geçmişi korunmuş, stok ve cari etkileri ters kayıtlarla dengelenmiştir.</p>}
  </section>
}

function Detail({ label, value, wide }: { label: string, value: string, wide?: boolean }): React.JSX.Element { return <div className={wide ? 'detail-item detail-wide' : 'detail-item'}><span>{label}</span><strong>{value}</strong></div> }
function Summary({ label, value, prominent }: { label: string, value: string, prominent?: boolean }): React.JSX.Element { return <div className={prominent ? 'summary-item prominent' : 'summary-item'}><span>{label}</span><strong>{value}</strong></div> }
function detailError(error: unknown): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu mal kabul kaydını görüntüleme yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Mal kabul kaydı bulunamadı.'
    return error.details.message
  }
  return 'Mal kabul bilgileri yüklenemedi.'
}
function actionError(error: unknown, action: PendingAction): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu işlem için yetkiniz bulunmuyor.'
    if (error.details.status === 409 && action === 'reverse') return 'Bu mal kabule ait stoklardan çıkış yapıldığı veya kayıt daha önce tersine alındığı için işlem gerçekleştirilemez. Önce bu kayda bağlı sonraki işlemleri düzeltin.'
    if (error.details.status === 409) return error.details.message
    if (error.details.status === 400) return error.details.message
    return error.details.message === 'İşlem tamamlanamadı.'
      ? actionFallback(action) : error.details.message
  }
  return actionFallback(action)
}
function actionFallback(action: PendingAction): string {
  if (action === 'complete') return 'Mal kabul tamamlanamadı. Bilgileri kontrol edip tekrar deneyin.'
  if (action === 'reverse') return 'Mal kabul tersine alınamadı. Lütfen tekrar deneyin.'
  return 'Mal kabul iptal edilemedi. Lütfen tekrar deneyin.'
}
