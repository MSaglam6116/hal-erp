import { useSubmissionLock } from '../../shared/useSubmissionLock'
import { PrintSignatures } from '../../shared/PrintSignatures'
import { ExportMenu } from '../../shared/ExportMenu'
import { PrintLetterhead } from '../../shared/PrintLetterhead'
import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { stockErrorMessage } from '../../shared/stockError'
import { useAuth } from '../../auth/AuthContext'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { formatDate, formatDateTime, formatMoney, formatQuantity, formatUnitPrice } from '../../shared/format'
import { salesApi } from './api'
import { SaleStatusBadge } from './components/SaleStatusBadge'
import type { CustomerResponse, ProductResponse, SaleResponse } from './types'
import { NotesSection } from '../operational/NotesSection'
import { useNotify } from '../../shared/notifications'
import { InfoTip } from '../../shared/InfoTip'
import { KeyFigures } from '../../shared/KeyFigures'
import { MoreMenu } from '../../shared/MoreMenu'
import { SaleEInvoiceSection } from '../einvoice/SaleEInvoiceSection'
import { identityKey, RouteIdentityGuard } from '../definitions/routeIdentity'

type PendingAction = 'complete' | 'cancel' | null

export function SaleDetailPage(): React.JSX.Element {
  const { saleId } = useParams()
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const [sale, setSale] = useState<SaleResponse | null>(null)
  const [loadedContext, setLoadedContext] = useState('')
  const [customers, setCustomers] = useState<CustomerResponse[]>([])
  const [products, setProducts] = useState<ProductResponse[]>([])
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useSubmissionLock()
  const [error, setError] = useState<string | null>(null)
  const [pendingAction, setPendingAction] = useState<PendingAction>(null)
  const identity=useRef(new RouteIdentityGuard()),routeKey=identityKey(saleId,selectedBranch?.id);identity.current.routeTo(routeKey)

  const load = useCallback(async () => {
    if (!saleId || !currentUser || !selectedBranch) return
    const request=identity.current.request(routeKey);setSale(null);setLoadedContext('');setCustomers([]);setProducts([]);setPendingAction(null);setBusy(false);setLoading(true); setError(null)
    try {
      const [saleResponse, customerRows, productRows] = await Promise.all([
        salesApi.getSale(saleId), salesApi.listCustomers(currentUser.organizationId), salesApi.listProducts(currentUser.organizationId)
      ])
      if(!request.isCurrent()||saleResponse.id!==saleId)return
      if (saleResponse.branchId !== selectedBranch.id) { navigate('/app/sales', { replace: true }); return }
      setSale(saleResponse); setLoadedContext(routeKey); setCustomers(customerRows); setProducts(productRows)
    } catch (caught) { if(request.isCurrent())setError(errorMessage(caught, 'Satış yüklenemedi.')) }
    finally { if(request.isCurrent())setLoading(false) }
  }, [saleId, currentUser, selectedBranch, navigate,routeKey,setBusy])

  useEffect(() => { void load() }, [load])
  const customerNames = useMemo(() => new Map(customers.map(row => [row.id, row.name])), [customers])
  const saleCustomer=customers.find(row=>row.id===sale?.customerId)
  const productNames = useMemo(() => new Map(products.map(row => [row.id, `${row.code} · ${row.name}`])), [products])

  const notify = useNotify()
  async function runAction(): Promise<void> {
    if (!saleId || !pendingAction||sale?.id!==saleId||loadedContext!==routeKey) return
    const target=sale.id,action=pendingAction,request=identity.current.request(routeKey)
    if (!setBusy(true)) return; setError(null)
    try {
      if (action === 'complete') await salesApi.completeSale(target)
      else await salesApi.cancelSale(target)
      if(!request.isCurrent())return
      notify.success(action === 'complete' ? 'Satış tamamlandı. Stok ve cari hareketleri işlendi.' : 'Satış iptal edildi. Stok ve cari etkileri ters kayıtlarla geri alındı.')
      setPendingAction(null)
      await load()
    } catch (caught) { if(!request.isCurrent())return;setPendingAction(null); setError(errorMessage(caught, action === 'complete'
      ? 'Satış tamamlanamadı. Bilgileri kontrol edip tekrar deneyin.'
      : 'Satış iptal edilemedi. Lütfen tekrar deneyin.')) }
    finally { if(request.isCurrent())setBusy(false) }
  }

  if (!selectedBranch) return <div className="feature-page"><div className="empty-state table-card"><strong>Satış için erişilebilir şube bulunmuyor.</strong></div></div>
  if (loading && (sale?.id!==saleId||loadedContext!==routeKey)) return <div className="feature-page"><div className="loading-state page-loading">Satış yükleniyor…</div></div>
  if (!sale||sale.id!==saleId||loadedContext!==routeKey) return <div className="feature-page"><header className="page-header"><div><h1>Satış</h1></div></header>{error && <div className="page-error">{error}</div>}</div>

  return (
    <div className="feature-page">
      <PrintLetterhead title={`Satış ${sale.saleNumber}`} subtitle={`${customerNames.get(sale.customerId) ?? ''} · ${formatDate(sale.saleDate)}`} />
      <header className="page-header">
        <div><p className="eyebrow">Satış Detayı</p><div className="title-with-status"><h1>{sale.saleNumber}</h1><SaleStatusBadge status={sale.status} /></div></div>
        <div className="toolbar-actions"><MoreMenu><Link to={`/app/reminders/new?entityType=SALE&entityId=${sale.id}`}>Hatırlatma oluştur</Link></MoreMenu><ExportMenu fileName={`satis-${sale.saleNumber}`} csvHint="Satış kalemleri ve toplamlar" csvRows={() => [
          ['Satış no', sale.saleNumber], ['Müşteri', customerNames.get(sale.customerId) ?? ''], ['Tarih', formatDate(sale.saleDate)], ['Durum', sale.status], [],
          ['Ürün', 'Miktar', 'Birim', 'Birim fiyat', 'Satır toplamı', 'Not'],
          ...sale.items.map(item => [productNames.get(item.productId) ?? '', item.quantity, item.unit, item.unitPrice, item.lineTotal, item.notes ?? '']),
          [], ['Ara toplam', sale.subtotal], ['Ticari düzeltmeler', sale.chargeTotal], ['Genel toplam', sale.totalAmount]
        ]} />
          {sale.status === 'DRAFT' && <Link className="secondary-link" to={`/app/sales/${sale.id}/edit`}>Taslağı Düzenle</Link>}
          {sale.status === 'DRAFT' && <button className="danger-button" type="button" onClick={() => setPendingAction('cancel')}>Taslağı İptal Et</button>}
          {sale.status === 'COMPLETED' && <button className="danger-button" type="button" onClick={() => setPendingAction('cancel')}>Satışı İptal Et</button>}
          {sale.status === 'DRAFT' && <button className="primary-button compact" type="button" disabled={saleCustomer?.risk.effectiveStatus==='BLOCKED'} onClick={() => setPendingAction('complete')}>Satışı Tamamla</button>}
        </div>
      </header>
      {error && <div className="page-error" role="alert" style={{ whiteSpace: 'pre-line' }}>{error}</div>}
      {sale.status==='DRAFT'&&saleCustomer?.risk.effectiveStatus==='BLOCKED'&&<div className="customer-risk-banner blocked" role="alert"><strong>⛔ Satış tamamlanamaz: müşteri satış bloklu.</strong>{saleCustomer.risk.reason&&<p>{saleCustomer.risk.reason}</p>}</div>}
      <KeyFigures items={[
        { label: 'Müşteri', value: customerNames.get(sale.customerId) ?? 'Bilinmeyen müşteri' },
        { label: 'Satış tarihi', value: formatDate(sale.saleDate) },
        { label: 'Kalem', value: `${sale.items.length} kalem` },
        { label: sale.status === 'DRAFT' ? 'Ara toplam' : 'Genel toplam', value: formatMoney(sale.status === 'DRAFT' ? sale.subtotal : sale.totalAmount), emphasis: true }
      ]} />
      <section className="form-card detail-grid detail-meta">
        <div className="detail-item"><span>Şube</span><strong>{selectedBranch.code} · {selectedBranch.name}</strong></div>
        <div className="detail-item"><span>Oluşturma</span><strong>{formatDateTime(sale.createdAt)}</strong></div>
        <div className="detail-item"><span>Son güncelleme</span><strong>{formatDateTime(sale.updatedAt)}</strong></div>
        <div className="detail-item"><span>Notlar</span><strong>{sale.notes || '—'}</strong></div>
      </section>
      <section className="table-card detail-section"><div className="section-heading"><div><h2>Satış kalemleri<InfoTip text="Kalem toplamları kaydedilen miktar ve fiyatlara göre hesaplanmıştır." /></h2></div></div>
        <div className="table-scroll"><table className="data-table"><thead><tr><th>Ürün</th><th>Miktar</th><th>Birim Fiyat</th><th>Satır Toplamı</th><th>Not</th></tr></thead>
          <tbody>{sale.items.map(item => <ItemWithAllocations key={item.id} item={item} productName={productNames.get(item.productId) ?? 'Bilinmeyen ürün'} completed={sale.status !== 'DRAFT'} />)}</tbody></table></div>
      </section>
      {sale.status === 'DRAFT' ? <div className="info-panel"><h2>Taslak satış</h2><p>FIFO tahsisi ve ticari kurallar satış tamamlandığında uygulanır. Taslak kalemler stok ayırmaz.</p></div>
        : <CommercialSummary sale={sale} />}
      {sale.status === 'COMPLETED' && <SaleEInvoiceSection key={sale.id} saleId={sale.id} />}
      <NotesSection entityType="SALE" entityId={sale.id}/>
      <PrintSignatures preparedByCurrentUser parties={[{ title: 'Teslim eden', note: 'Satıcı / HAL ERP kullanıcısı' }, { title: 'Teslim alan', note: customerNames.get(sale.customerId) ?? 'Müşteri' }]} />
      {sale.status === 'COMPLETED' && <div className="receivable-note">Bu satış müşteri carisine <strong>{formatMoney(sale.totalAmount)}</strong> borç olarak işlendi.</div>}
      {sale.status === 'CANCELLED' && <div className="readonly-note">Bu satış iptal edilmiştir. Kayıt ve kesinleşmiş ticari hesaplama korunur; tamamlanmış satışlarda stok ve müşteri cari hareketleri ters kayıtlarla düzeltilir.</div>}
      {pendingAction === 'complete' && <ConfirmDialog title="Satış tamamlansın mı?" confirmLabel="Satışı Tamamla" busyLabel="Tamamlanıyor…" busy={busy} onClose={() => setPendingAction(null)} onConfirm={() => void runAction()}>
        <p>Mevcut stok tüketilecek, FIFO lotları dağıtılacak; otomatik ve seçili manuel ticari kurallar yeniden doğrulanıp hesaplanacaktır.</p><p>Kesin stok ve tutarlar kaydedilecek, tamamlanan ticari hesaplama değiştirilemeyecektir.</p>
      </ConfirmDialog>}
      {pendingAction === 'cancel' && <ConfirmDialog title={sale.status === 'DRAFT' ? 'Taslak iptal edilsin mi?' : 'Satış iptal edilsin mi?'} confirmLabel={sale.status === 'DRAFT' ? 'Taslağı İptal Et' : 'Satışı İptal Et'} busyLabel="İptal ediliyor…" danger busy={busy} onClose={() => setPendingAction(null)} onConfirm={() => void runAction()}>
        {sale.status === 'DRAFT' ? <p>Taslak satış iptal durumuna alınacaktır.</p> : <><p>Satış silinmez; orijinal kayıt ve ticari hesaplama korunur.</p><p>Stok iade hareketiyle geri alınır ve müşteri cari bakiyesi ters kayıtla düzeltilir.</p></>}
      </ConfirmDialog>}
    </div>
  )
}

function ItemWithAllocations({ item, productName, completed }: { item: SaleResponse['items'][number], productName: string, completed: boolean }): React.JSX.Element {
  return <><tr><td><strong>{productName}</strong></td><td>{formatQuantity(item.quantity, item.unit)}</td><td>{formatUnitPrice(item.unitPrice)}</td><td>{formatMoney(item.lineTotal)}</td><td>{item.notes || '—'}</td></tr>
    {completed && item.allocations.length > 0 && <tr className="allocation-row"><td colSpan={5}><div className="allocation-panel"><strong>Sistem tarafından oluşturulan FIFO dağılımı</strong>
      <div className="allocation-list">{item.allocations.map(allocation => <div key={allocation.id}><span>{allocation.lotNumber}</span><strong>{formatQuantity(allocation.quantity, item.unit)}</strong></div>)}</div></div></td></tr>}</>
}

function CommercialSummary({ sale }: { sale: SaleResponse }): React.JSX.Element {
  return <section className="commercial-card"><div className="summary-grid"><div className="summary-item"><span>Ara toplam</span><strong>{formatMoney(sale.subtotal)}</strong></div>
    <div className="summary-item"><span>Ticari düzeltmeler</span><strong>{formatMoney(sale.chargeTotal)}</strong></div><div className="summary-item prominent"><span>Genel toplam</span><strong>{formatMoney(sale.totalAmount)}</strong></div></div>
    {sale.charges.length === 0 ? <p className="commercial-empty muted">Bu satışa uygulanan ticari düzeltme bulunmuyor.</p> : <div className="table-scroll"><table className="data-table charge-table"><thead><tr><th>Tanım</th><th>Hesaplama</th><th>Etki</th><th>Oran / Sabit</th><th>Matrah</th><th>Tutar</th><th className="numeric-cell">İmzalı Tutar</th></tr></thead><tbody>
      {sale.charges.map(charge => <tr key={charge.id}><td><strong>{charge.chargeName}</strong><small>{charge.chargeCode}</small></td><td>{charge.calculationType === 'PERCENTAGE' ? 'Yüzde' : 'Sabit'}</td><td>{charge.effect === 'ADD' ? 'Ekleme' : 'Kesinti'}</td>
        <td>{charge.calculationType === 'PERCENTAGE' ? `%${charge.ratePercent}` : formatMoney(charge.fixedAmount)}</td><td>{formatMoney(charge.baseAmount)}</td><td>{formatMoney(charge.amount)}</td>
        <td className={charge.effect === 'ADD' ? 'positive-value' : 'negative-value'}>{formatMoney(charge.signedAmount)}</td></tr>)}</tbody></table></div>}
  </section>
}

function errorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiClientError) {
    const stockError = stockErrorMessage(error.details)
    if (stockError) return stockError
    if (error.details.status === 403) return 'Bu işlem için yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Satış kaydı bulunamadı.'
    return error.details.message === 'İşlem tamamlanamadı.' ? fallback : error.details.message
  }
  return fallback
}
