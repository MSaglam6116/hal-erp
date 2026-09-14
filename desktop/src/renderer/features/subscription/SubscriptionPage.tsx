import { useCallback, useEffect, useRef, useState } from 'react'
import { Navigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { formatDateTime } from '../../shared/format'
import { StatusBadge } from '../../shared/StatusBadge'
import { businessDate } from '../platform/presentation'
import { subscriptionApi } from './api'
import { subscriptionDurationLabel, subscriptionMoney, subscriptionRemainingLabel } from './presentation'
import { SubscriptionStatusBadge } from './SubscriptionStatusBadge'
import type { SubscriptionOrder, SubscriptionResponse, TenantSubscriptionOverview, TenantSubscriptionProduct } from './types'

export function SubscriptionPage(): React.JSX.Element {
  const { currentUser, subscription, refreshSubscription } = useAuth()
  const commercialAccess = currentUser?.roles.some(role => role === 'ORG_ADMIN' || role === 'MANAGER') ?? false
  const [overview, setOverview] = useState<TenantSubscriptionOverview | null>(null)
  const [orders, setOrders] = useState<SubscriptionOrder[]>([])
  const [selectedOrder, setSelectedOrder] = useState<SubscriptionOrder | null>(null)
  const [loaded, setLoaded] = useState(false)
  const [loading, setLoading] = useState(commercialAccess)
  const [ordering, setOrdering] = useState<string | null>(null)
  const orderingRef = useRef(false)
  const [error, setError] = useState<string | null>(null)
  const load = useCallback(async () => {
    if (!commercialAccess) { setLoaded(true); return }
    setLoading(true); setLoaded(false); setOverview(null); setError(null)
    try {
      const [nextOverview, nextOrders] = await Promise.all([subscriptionApi.overview(), subscriptionApi.orders()])
      setOverview(nextOverview); setOrders(nextOrders)
      setSelectedOrder(current => current ? nextOrders.find(order => order.id === current.id) ?? nextOrders[0] ?? null
        : nextOrders.find(order => order.status === 'AWAITING_PAYMENT' || order.status === 'PAYMENT_REPORTED') ?? nextOrders[0] ?? null)
    } catch { setError('Abonelik, paket ve sipariş bilgileri yüklenemedi.') }
    finally { setLoading(false); setLoaded(true) }
  }, [commercialAccess])
  useEffect(() => { void load() }, [load])
  if (!currentUser) return <Navigate to="/app" replace />
  const current = subscription
  async function refresh(): Promise<void> {
    setLoading(true); setError(null)
    try { await refreshSubscription(); await load() }
    catch { setError('Abonelik bilgileri yenilenemedi.') }
    finally { setLoading(false) }
  }
  async function createOrder(product: TenantSubscriptionProduct): Promise<void> {
    if (orderingRef.current) return
    orderingRef.current = true
    setOrdering(product.id); setError(null)
    try {
      const order = await subscriptionApi.createOrder(product.id, null)
      setOrders(old => [order, ...old.filter(value => value.id !== order.id)]); setSelectedOrder(order)
    } catch { setError('Satın alma talebi oluşturulamadı. Paket fiyatını ve ödeme ayarlarını kontrol edin.') }
    finally { orderingRef.current = false; setOrdering(null) }
  }
  function replaceOrder(order: SubscriptionOrder): void {
    setOrders(old => old.map(value => value.id === order.id ? order : value)); setSelectedOrder(order)
  }
  return <div className="feature-page subscription-page"><header className="page-header"><div><p className="eyebrow">Organizasyon</p><h1>Aboneliğim</h1><p>Mevcut abonelik döneminizi, kullanıma açık paketleri ve ödeme taleplerinizi görüntüleyin.</p></div><button className="secondary-button" disabled={loading} onClick={() => void refresh()}>{loading ? 'Yenileniyor…' : 'Yenile'}</button></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    <section className="subscription-section" aria-labelledby="current-subscription-title" aria-busy={loading}><div className="section-heading"><div><p className="eyebrow">Mevcut Aboneliğim</p><h2 id="current-subscription-title">Abonelik Durumu</h2></div></div>
      {current ? <CurrentSubscriptionCard subscription={current} showCommercial={commercialAccess} /> : loaded ? <div className="empty-state table-card"><strong>Aktif veya geçmiş abonelik kaydı bulunmuyor.</strong><p>Abonelik tanımlanması için organizasyon yöneticinizin HAL ERP satış ekibiyle iletişime geçmesi gerekir.</p></div> : <div className="loading-state table-card" role="status">Abonelik bilgisi yükleniyor…</div>}
    </section>
    {commercialAccess && <><section className="subscription-section" aria-labelledby="available-packages-title" aria-busy={loading}><div className="section-heading"><div><p className="eyebrow">Paketler</p><h2 id="available-packages-title">Kullanıma Açık Paketler</h2><p>Yalnız platform tarafından aktif ve görünür olarak yayımlanan paketler listelenir.</p></div></div>
      {loading && !loaded ? <div className="loading-state table-card" role="status">Paketler yükleniyor…</div> : error && !overview ? <div className="empty-state table-card"><strong>Paketler görüntülenemedi.</strong><p>Bağlantıyı kontrol edip Yenile düğmesini kullanın.</p></div> : overview?.packages.length ? <div className="subscription-package-grid">{overview.packages.map(product => <PackageCard product={product} busy={ordering === product.id} disabled={ordering !== null || product.currentPrice === null} onSelect={() => void createOrder(product)} key={product.id} />)}</div> : <div className="empty-state table-card"><strong>Görüntülenebilir paket bulunmuyor.</strong><p>Platformda aktif ve görünür bir abonelik paketi yayımlandığında burada gösterilir.</p></div>}
    </section>
    <section className="subscription-section" aria-labelledby="subscription-orders-title"><div className="section-heading"><div><p className="eyebrow">Siparişler</p><h2 id="subscription-orders-title">Satın Alma Taleplerim</h2></div></div>
      {orders.length ? <><div className="subscription-order-tabs">{orders.map(order => <button className={selectedOrder?.id === order.id ? 'primary-button compact' : 'secondary-button'} key={order.id} onClick={() => setSelectedOrder(order)}>{order.orderReference} · {orderStatusLabels[order.status]}</button>)}</div>{selectedOrder && <OrderPanel order={selectedOrder} onChanged={replaceOrder} onError={setError} />}</> : <div className="empty-state table-card"><strong>Henüz satın alma talebi yok.</strong><p>Geçerli fiyatı olan bir paketi seçerek banka havalesi talebi oluşturabilirsiniz.</p></div>}
    </section></>}
  </div>
}

function CurrentSubscriptionCard({ subscription, showCommercial }: { subscription: SubscriptionResponse; showCommercial: boolean }): React.JSX.Element {
  return <article className="form-card subscription-current-card"><div className="subscription-current-heading"><div><span className="current-plan-label">Mevcut Paket</span><span className="muted">{subscription.productSku}</span><h3>{subscription.productName}</h3></div><SubscriptionStatusBadge status={subscription.status} /></div>
    <div className="subscription-detail-grid"><div><span>Başlangıç</span><strong>{formatDateTime(subscription.startsAt)}</strong></div><div><span>Bitiş</span><strong>{subscription.endsAt ? formatDateTime(subscription.endsAt) : 'Süresiz'}</strong></div><div><span>Süre</span><strong>{subscriptionDurationLabel(subscription.durationValue, subscription.durationUnit)}</strong></div><div><span>Kalan</span><strong>{subscriptionRemainingLabel(subscription)}</strong></div></div>
    {showCommercial && <div className="subscription-price-snapshot"><div><span>Net Ücret</span><strong>{subscriptionMoney(subscription.agreedNetAmount)}</strong></div><div><span>KDV</span><strong>{subscription.agreedVatRate == null ? 'Fiyat bilgisi yok' : `%${subscription.agreedVatRate}`}</strong></div><div><span>KDV Dahil</span><strong>{subscriptionMoney(subscription.agreedGrossAmount)}</strong></div><small>Abonelik oluşturulurken kaydedilen fiyat koşullarıdır; güncel paket fiyatından yeniden hesaplanmaz.</small></div>}
    {!subscription.usable && <div className="page-error" role="status"><strong>Erişim sınırlı.</strong> {subscription.blockedReason}</div>}
  </article>
}

function PackageCard({ product, busy, disabled, onSelect }: { product: TenantSubscriptionProduct; busy: boolean; disabled: boolean; onSelect: () => void }): React.JSX.Element {
  return <article className="form-card subscription-package-card"><div><span className="muted">{product.sku}</span><h3>{product.name}</h3><p>{product.shortDescription || 'HAL ERP abonelik paketi'}</p></div><strong className="subscription-duration">{subscriptionDurationLabel(product.durationValue, product.durationUnit)}</strong>{product.currentPrice ? <div className="subscription-package-price"><strong>{subscriptionMoney(product.currentPrice.grossAmount)}</strong><span>{subscriptionMoney(product.currentPrice.netAmount)} + %{product.currentPrice.vatRate} KDV</span></div> : <div className="subscription-no-price">Fiyat bilgisi yok</div>}<button className="primary-button compact" disabled={disabled} onClick={onSelect}>{busy ? 'Talep oluşturuluyor…' : 'Satın Alma Talebi Oluştur'}</button><p className="muted">Talep oluşturmak aboneliği aktifleştirmez. Banka havalesi SUPER_ADMIN onayından sonra işlenir.</p></article>
}

const orderStatusLabels: Record<SubscriptionOrder['status'], string> = { AWAITING_PAYMENT: 'Ödeme bekleniyor', PAYMENT_REPORTED: 'Ödeme onayı bekleniyor', APPROVED: 'Onaylandı', REJECTED: 'Reddedildi', CANCELLED: 'İptal edildi' }
function OrderPanel({ order, onChanged, onError }: { order: SubscriptionOrder; onChanged: (order: SubscriptionOrder) => void; onError: (message: string | null) => void }): React.JSX.Element {
  const [transferDate, setTransferDate] = useState(businessDate())
  const [senderAccountName, setSenderAccountName] = useState('')
  const [paymentNote, setPaymentNote] = useState('')
  const [receipt, setReceipt] = useState<File | null>(null)
  const [acknowledged, setAcknowledged] = useState(false)
  const [busy, setBusy] = useState(false)
  async function report(): Promise<void> {
    if (!acknowledged || busy) return
    setBusy(true); onError(null)
    try { onChanged(await subscriptionApi.reportPayment(order.id, { transferDate, senderAccountName, paymentNote, acknowledged, receipt })) }
    catch { onError('Ödeme bildirimi kaydedilemedi. Bilgileri ve dekont dosyasını kontrol edin.') }
    finally { setBusy(false) }
  }
  async function cancel(): Promise<void> {
    if (busy) return
    setBusy(true); onError(null)
    try { onChanged(await subscriptionApi.cancelOrder(order.id)) }
    catch { onError('Sipariş iptal edilemedi.') }
    finally { setBusy(false) }
  }
  async function downloadReceipt(): Promise<void> {
    try { const blob = await subscriptionApi.receipt(order.id); const url = URL.createObjectURL(blob); const anchor = document.createElement('a'); anchor.href = url; anchor.download = order.receiptOriginalName || `${order.orderReference}-dekont`; anchor.click(); URL.revokeObjectURL(url) }
    catch { onError('Dekont indirilemedi.') }
  }
  return <article className="form-card subscription-order-card"><div className="subscription-current-heading"><div><span className="muted">{order.orderReference}</span><h3>{order.productName}</h3></div><StatusBadge tone={orderStatusTone(order.status)}>{orderStatusLabels[order.status]}</StatusBadge></div>
    <section><h4>Sipariş ve Şirket Bilgileri</h4><div className="subscription-detail-grid"><div><span>Referans</span><strong>{order.orderReference}</strong></div><div><span>Organizasyon</span><strong>{order.organizationCode} · {order.organizationName}</strong></div><div><span>Paket</span><strong>{order.productSku} · {order.productName}</strong></div><div><span>Oluşturma</span><strong>{formatDateTime(order.createdAt)}</strong></div></div></section>
    <section><h4>Tutar Özeti</h4><div className="subscription-price-snapshot"><div><span>Net</span><strong>{subscriptionMoney(order.netAmount)}</strong></div><div><span>KDV (%{order.vatRate})</span><strong>{subscriptionMoney(order.vatAmount)}</strong></div><div><span>Toplam</span><strong>{subscriptionMoney(order.grossAmount)}</strong></div></div></section>
    <section><h4>Ödeme Talimatları</h4><div className="subscription-bank-details"><p><strong>Hesap Sahibi:</strong> {order.accountHolderName}</p><p><strong>Banka:</strong> {order.bankName}</p><p><strong>IBAN:</strong> {order.iban}</p>{order.accountDetails && <p><strong>Hesap / Şube:</strong> {order.accountDetails}</p>}<p><strong>Ödeme Açıklaması:</strong> {order.orderReference}</p><p>{order.instructionText}</p></div></section>
    {order.status === 'AWAITING_PAYMENT' && <section><h4>Ödeme Bildirimi</h4><div className="form-grid"><label>Transfer Tarihi<input type="date" required max={businessDate()} value={transferDate} onChange={event => setTransferDate(event.target.value)} /></label><label>Gönderen / Hesap Adı<input maxLength={150} value={senderAccountName} onChange={event => setSenderAccountName(event.target.value)} /></label><label className="platform-span">Not<textarea maxLength={1000} rows={2} value={paymentNote} onChange={event => setPaymentNote(event.target.value)} /></label><label className="platform-span">Dekont (isteğe bağlı)<input type="file" accept="application/pdf,image/jpeg,image/png" onChange={event => setReceipt(event.target.files?.[0] ?? null)} /></label></div><label className="platform-check"><input type="checkbox" checked={acknowledged} onChange={event => setAcknowledged(event.target.checked)} /> Banka havalesini gönderdiğimi onaylıyorum.</label><div className="toolbar-actions"><button className="secondary-button" disabled={busy} onClick={() => void cancel()}>Talebi İptal Et</button><button className="primary-button compact" disabled={!acknowledged || busy} onClick={() => void report()}>{busy ? 'Kaydediliyor…' : 'Ödemeyi Bildir'}</button></div></section>}
    {order.status === 'PAYMENT_REPORTED' && <div className="success-message"><strong>Ödeme onayı bekleniyor.</strong><p>Transfer: {order.transferDate} · Gönderen: {order.senderAccountName || 'Belirtilmedi'}</p>{order.paymentNote && <p>{order.paymentNote}</p>}{order.receiptAvailable && <button className="secondary-button" onClick={() => void downloadReceipt()}>Dekontu İndir</button>}</div>}
    {order.status === 'APPROVED' && <div className="success-message">Sipariş onaylandı ve abonelik dönemi işlendi.</div>}
    {order.status === 'REJECTED' && <div className="page-error"><strong>Talep reddedildi.</strong> {order.rejectionReason}</div>}
    {order.receiptAvailable && order.status !== 'PAYMENT_REPORTED' && <button className="secondary-button" onClick={() => void downloadReceipt()}>Dekontu İndir</button>}
  </article>
}

function orderStatusTone(status: SubscriptionOrder['status']): 'pending'|'approved'|'danger'|'cancelled' {
  if (status === 'APPROVED') return 'approved'
  if (status === 'REJECTED') return 'danger'
  if (status === 'CANCELLED') return 'cancelled'
  return 'pending'
}
