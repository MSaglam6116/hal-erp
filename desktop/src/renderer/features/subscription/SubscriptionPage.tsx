import { useCallback, useEffect, useRef, useState } from 'react'
import { Navigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { formatDateTime } from '../../shared/format'
import { RefreshButton } from '../../shared/RefreshButton'
import { StatusBadge } from '../../shared/StatusBadge'
import { businessDate } from '../platform/presentation'
import { subscriptionApi } from './api'
import { subscriptionDurationLabel, subscriptionMoney, subscriptionRemainingLabel } from './presentation'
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
  const [pendingProduct, setPendingProduct] = useState<TenantSubscriptionProduct | null>(null)
  const [packagesOpen, setPackagesOpen] = useState(false)
  const [ordersOpen, setOrdersOpen] = useState(false)
  const load = useCallback(async () => {
    if (!commercialAccess) { setLoaded(true); return }
    setLoading(true); setLoaded(false); setOverview(null); setError(null)
    try {
      const [nextOverview, nextOrders] = await Promise.all([subscriptionApi.overview(), subscriptionApi.orders()])
      const open = nextOrders.find(order => order.status === 'AWAITING_PAYMENT' || order.status === 'PAYMENT_REPORTED') ?? null
      setOverview(nextOverview); setOrders(nextOrders)
      setSelectedOrder(current => current ? nextOrders.find(order => order.id === current.id) ?? open : open)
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
      setPendingProduct(null); setPackagesOpen(false); setOrdersOpen(true)
    } catch { setPendingProduct(null); setError('Satın alma talebi oluşturulamadı. Paket fiyatını ve ödeme ayarlarını kontrol edin.') }
    finally { orderingRef.current = false; setOrdering(null) }
  }
  function replaceOrder(order: SubscriptionOrder): void {
    setOrders(old => old.map(value => value.id === order.id ? order : value)); setSelectedOrder(order)
  }
  function scrollToPackages(): void {
    setPackagesOpen(true)
    window.setTimeout(() => document.getElementById('subscription-packages')?.scrollIntoView({ behavior: 'smooth', block: 'start' }), 50)
  }
  const openOrder = orders.find(order => order.status === 'AWAITING_PAYMENT' || order.status === 'PAYMENT_REPORTED')
  return <div className="feature-page subscription-page">
    <header className="page-header"><div className="title-row"><h1>Aboneliğim</h1><RefreshButton onClick={() => void refresh()} loading={loading} /></div></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    <section className="sub-hero-section" aria-busy={loading}><h2 className="sr-only">Abonelik Durumu</h2>
      {current ? <CurrentSubscriptionCard subscription={current} showCommercial={commercialAccess} onExtend={commercialAccess ? scrollToPackages : undefined} /> : loaded ? <div className="empty-state table-card"><strong>Aktif veya geçmiş abonelik kaydı bulunmuyor.</strong><p>Abonelik tanımlanması için organizasyon yöneticinizin HAL ERP satış ekibiyle iletişime geçmesi gerekir.</p></div> : <div className="loading-state table-card" role="status">Abonelik bilgisi yükleniyor…</div>}
    </section>
    {commercialAccess && <><section id="subscription-packages" className="subscription-section" aria-labelledby="available-packages-title" aria-busy={loading}>
      <details className="sub-collapse" open={packagesOpen} onToggle={event => setPackagesOpen(event.currentTarget.open)}>
        <summary id="available-packages-title"><span>Aboneliği uzat veya paket seç</span><small>{overview?.packages.length ? `${overview.packages.length} paket` : ''}</small></summary>
        <div className="sub-collapse-body">
          {loading && !loaded ? <div className="loading-state table-card" role="status">Paketler yükleniyor…</div> : error && !overview ? <div className="empty-state table-card"><strong>Paketler görüntülenemedi.</strong><p>Bağlantıyı kontrol edip yenile simgesini kullanın.</p></div> : overview?.packages.length ? <div className="subscription-package-grid">{overview.packages.map(product => <PackageCard product={product} key={product.id} busy={ordering === product.id} owned={current?.productId === product.id} disabled={ordering !== null || product.currentPrice === null} onSelect={() => setPendingProduct(product)} />)}</div> : <div className="empty-state table-card"><strong>Görüntülenebilir paket bulunmuyor.</strong><p>Platformda aktif ve görünür bir abonelik paketi yayımlandığında burada gösterilir.</p></div>}
        </div>
      </details>
    </section>
    <section className="subscription-section" aria-labelledby="subscription-orders-title">
      <details className="sub-collapse" open={ordersOpen} onToggle={event => setOrdersOpen(event.currentTarget.open)}>
        <summary id="subscription-orders-title"><span>Siparişlerim</span><small>{orders.length ? `${orders.length} sipariş` : ''}{openOrder && <span className="sub-chip warn">1 açık sipariş</span>}</small></summary>
        <div className="sub-collapse-body">
          {selectedOrder && <OrderPanel order={selectedOrder} onChanged={replaceOrder} onError={setError} />}
          {orders.length ? <div className="table-card table-scroll"><table className="data-table sub-order-table"><thead><tr><th>Sipariş</th><th>Paket</th><th className="numeric-cell">Tutar (KDV dahil)</th><th>Tarih</th><th>Durum</th></tr></thead>
            <tbody>{orders.map(order => <tr key={order.id} className={`clickable-row${selectedOrder?.id === order.id ? ' selected-row' : ''}`}>
              <td><button type="button" className="link-button strong" aria-expanded={selectedOrder?.id === order.id} onClick={() => setSelectedOrder(selectedOrder?.id === order.id ? null : order)}>{order.orderReference}</button></td>
              <td>{order.productName}</td><td className="numeric-cell">{subscriptionMoney(order.grossAmount)}</td><td>{formatDateTime(order.createdAt)}</td>
              <td><StatusBadge tone={orderStatusTone(order.status)}>{orderStatusLabels[order.status]}</StatusBadge></td></tr>)}</tbody></table></div>
            : <div className="empty-state table-card"><strong>Henüz sipariş yok.</strong><p>Geçerli fiyatı olan bir paket seçtiğinizde siparişiniz burada görünür.</p></div>}
        </div>
      </details>
    </section></>}
    {pendingProduct && <ConfirmDialog title="Sipariş oluşturulsun mu?" confirmLabel="Siparişi oluştur" busy={ordering !== null} busyLabel="Sipariş oluşturuluyor…" onClose={() => setPendingProduct(null)} onConfirm={() => void createOrder(pendingProduct)}>
      <p><strong>{pendingProduct.name}</strong> paketi için {pendingProduct.currentPrice ? subscriptionMoney(pendingProduct.currentPrice.grossAmount) : ''} tutarında {current?.productId === pendingProduct.id ? 'uzatma ' : ''}sipariş oluşturulacak.</p>
      <p>Talep oluşturmak aboneliği aktifleştirmez. Banka havalesi onaylandıktan sonra aboneliğiniz uzatılır.</p>
    </ConfirmDialog>}
  </div>
}

function progressPercent(subscription: SubscriptionResponse): number | null {
  if (!subscription.endsAt) return null
  const start = Date.parse(subscription.startsAt), end = Date.parse(subscription.endsAt)
  if (!Number.isFinite(start) || !Number.isFinite(end) || end <= start) return null
  return Math.min(100, Math.max(0, Math.round(((Date.now() - start) / (end - start)) * 100)))
}

type HeroTone = 'ok' | 'warn' | 'bad'
function heroTone(subscription: SubscriptionResponse): HeroTone {
  if (subscription.status !== 'ACTIVE') return 'bad'
  if (subscription.expirationState === 'CRITICAL') return 'bad'
  return subscription.expirationState === 'EXPIRING_SOON' ? 'warn' : 'ok'
}

function heroMessage(subscription: SubscriptionResponse, tone: HeroTone): string {
  if (subscription.status === 'EXPIRED') return 'Aboneliğinizin süresi doldu. Devam etmek için paket seçin.'
  if (subscription.status === 'SUSPENDED') return 'Aboneliğiniz askıya alındı. Ayrıntı için destek ekibiyle iletişime geçin.'
  if (subscription.status === 'CANCELLED') return 'Aboneliğiniz iptal edildi. Yeniden başlamak için paket seçin.'
  if (tone !== 'ok') return `Aboneliğiniz ${subscription.remainingDays != null && subscription.remainingDays > 0 ? `${subscription.remainingDays} gün sonra` : 'çok yakında'} sona erecek. Kesinti yaşamamak için şimdi uzatın.`
  return 'Aboneliğiniz sorunsuz devam ediyor. Süre dolmadan önce yenileyebilirsiniz.'
}

const dateOnly = new Intl.DateTimeFormat('tr-TR', { day: 'numeric', month: 'short', year: 'numeric' })

function CurrentSubscriptionCard({ subscription, showCommercial, onExtend }: { subscription: SubscriptionResponse; showCommercial: boolean; onExtend?: () => void }): React.JSX.Element {
  const tone = heroTone(subscription)
  const percent = progressPercent(subscription)
  const statusText = subscription.status === 'ACTIVE' ? (tone === 'ok' ? '● Aktif' : tone === 'warn' ? '▲ Aktif · bitmek üzere' : '▲ Aktif · çok yakında bitiyor')
    : subscription.status === 'EXPIRED' ? '✕ Süresi doldu' : subscription.status === 'SUSPENDED' ? '✕ Askıda' : '✕ İptal edildi'
  const extendLabel = tone === 'ok' ? 'Aboneliği uzat' : subscription.status === 'ACTIVE' ? 'Şimdi uzat' : 'Paket seç'
  return <article className={`sub-hero ${tone} subscription-current-card`}>
    <div className="sub-hero-top"><div><span className="current-plan-label">Mevcut paket</span><h3 title={subscription.productSku}>{subscription.productName}</h3></div><span className={`sub-chip ${tone}`}>{statusText}</span></div>
    <strong className="sub-remaining">{subscriptionRemainingLabel(subscription)}</strong>
    {percent !== null && <div><div className="sub-bar" role="progressbar" aria-valuemin={0} aria-valuemax={100} aria-valuenow={percent} aria-label="Abonelik süresi ilerlemesi"><i className={tone} style={{ width: `${percent}%` }} /></div>
      <div className="sub-dates"><span>{dateOnly.format(new Date(subscription.startsAt))}</span><span>{subscription.endsAt ? dateOnly.format(new Date(subscription.endsAt)) : 'Süresiz'}</span></div></div>}
    <div className="sub-cta"><span>{heroMessage(subscription, tone)}</span>{onExtend && <button type="button" className={tone === 'ok' ? 'secondary-button' : 'primary-button compact'} onClick={onExtend}>{extendLabel}</button>}</div>
    <div className="sub-meta"><span>Süre: <b>{subscriptionDurationLabel(subscription.durationValue, subscription.durationUnit)}</b></span><span>Başlangıç: <b>{formatDateTime(subscription.startsAt)}</b></span>{subscription.endsAt && <span>Bitiş: <b>{formatDateTime(subscription.endsAt)}</b></span>}</div>
    {showCommercial && <div className="subscription-price-snapshot"><div><span>Net Ücret</span><strong>{subscriptionMoney(subscription.agreedNetAmount)}</strong></div><div><span>KDV</span><strong>{subscription.agreedVatRate == null ? 'Fiyat bilgisi yok' : `%${subscription.agreedVatRate}`}</strong></div><div><span>KDV Dahil</span><strong>{subscriptionMoney(subscription.agreedGrossAmount)}</strong></div><small>Abonelik oluşturulurken kaydedilen fiyat koşullarıdır; güncel paket fiyatından yeniden hesaplanmaz.</small></div>}
    {!subscription.usable && <div className="page-error" role="status"><strong>Erişim sınırlı.</strong> {subscription.blockedReason}</div>}
  </article>
}

function PackageCard({ product, busy, owned, disabled, onSelect }: { product: TenantSubscriptionProduct; busy: boolean; owned: boolean; disabled: boolean; onSelect: () => void }): React.JSX.Element {
  return <article className={`subscription-package-card${owned ? ' owned' : ''}`} title={product.sku}>
    {owned && <span className="package-owned-badge">Şu an bu pakete sahipsiniz</span>}
    <h3>{product.name}</h3>
    {product.currentPrice
      ? <div className="subscription-package-price"><strong>{subscriptionMoney(product.currentPrice.grossAmount)}</strong><span>{subscriptionMoney(product.currentPrice.netAmount)} + %{product.currentPrice.vatRate} KDV · {subscriptionDurationLabel(product.durationValue, product.durationUnit)}</span></div>
      : <div className="subscription-no-price"><strong>Fiyat bilgisi yok</strong><span>{subscriptionDurationLabel(product.durationValue, product.durationUnit)}</span></div>}
    <p>{product.shortDescription || 'HAL ERP abonelik paketi'}</p>
    <button className="primary-button compact" disabled={disabled} onClick={onSelect}>{busy ? 'Sipariş oluşturuluyor…' : owned ? 'Süreyi uzat' : 'Bu paketi seç'}</button>
  </article>
}

const orderStatusLabels: Record<SubscriptionOrder['status'], string> = { AWAITING_PAYMENT: 'Ödeme bekleniyor', PAYMENT_REPORTED: 'Ödeme onayı bekleniyor', APPROVED: 'Onaylandı', REJECTED: 'Reddedildi', CANCELLED: 'İptal edildi' }
const steps = ['Paket seçildi', 'Ödemeyi yapın', 'Ödemeyi bildirin', 'Onay']

function stepState(status: SubscriptionOrder['status']): { done: number; current: number | null } | null {
  if (status === 'AWAITING_PAYMENT') return { done: 1, current: 1 }
  if (status === 'PAYMENT_REPORTED') return { done: 3, current: 3 }
  if (status === 'APPROVED') return { done: 4, current: null }
  return null
}

function OrderPanel({ order, onChanged, onError }: { order: SubscriptionOrder; onChanged: (order: SubscriptionOrder) => void; onError: (message: string | null) => void }): React.JSX.Element {
  const [transferDate, setTransferDate] = useState(businessDate())
  const [senderAccountName, setSenderAccountName] = useState('')
  const [paymentNote, setPaymentNote] = useState('')
  const [receipt, setReceipt] = useState<File | null>(null)
  const [acknowledged, setAcknowledged] = useState(false)
  const [busy, setBusy] = useState(false)
  const [copied, setCopied] = useState(false)
  const progress = stepState(order.status)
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
  async function copyIban(): Promise<void> {
    try { await navigator.clipboard.writeText(order.iban.replace(/\s+/g, '')); setCopied(true); window.setTimeout(() => setCopied(false), 2000) }
    catch { onError('IBAN kopyalanamadı. Numarayı seçip kopyalayabilirsiniz.') }
  }
  return <article className="form-card subscription-order-card">
    <div className="sub-order-head"><div><span className="muted">{order.orderReference}</span><h3>{order.productName} · {subscriptionMoney(order.grossAmount)}</h3></div><StatusBadge tone={orderStatusTone(order.status)}>{orderStatusLabels[order.status]}</StatusBadge></div>
    {progress && <ol className="sub-steps" aria-label="Sipariş adımları">{steps.map((label, index) => <li key={label} className={index < progress.done ? 'done' : index === progress.current ? 'current' : undefined} aria-current={index === progress.current ? 'step' : undefined}><i>{index < progress.done ? '✓' : index + 1}</i><span>{label}</span></li>)}</ol>}
    {(order.status === 'AWAITING_PAYMENT' || order.status === 'PAYMENT_REPORTED') && <>
      <section><h4>Ödeme Talimatları</h4>
        <div className="sub-reference">Havale açıklamasına şu kodu yazın: <code>{order.orderReference}</code></div>
        <div className="sub-bank"><div><small>Hesap sahibi</small><strong>{order.accountHolderName}</strong></div><div><small>Banka</small><strong>{order.bankName}</strong></div>
          <div className="iban"><div><small>IBAN</small><strong>{order.iban}</strong></div><button type="button" className="secondary-button" onClick={() => void copyIban()}>{copied ? 'Kopyalandı' : 'IBAN\'ı kopyala'}</button></div>
          {order.accountDetails && <div className="iban"><div><small>Hesap / Şube</small><strong>{order.accountDetails}</strong></div></div>}</div>
        <p className="muted">{order.instructionText}</p></section>
      <section><h4>Tutar Özeti</h4><div className="subscription-price-snapshot"><div><span>Net</span><strong>{subscriptionMoney(order.netAmount)}</strong></div><div><span>KDV (%{order.vatRate})</span><strong>{subscriptionMoney(order.vatAmount)}</strong></div><div><span>Toplam</span><strong>{subscriptionMoney(order.grossAmount)}</strong></div></div></section>
    </>}
    {order.status === 'AWAITING_PAYMENT' && <section><h4>Ödeme Bildirimi</h4><div className="form-grid"><label>Transfer Tarihi<input type="date" required max={businessDate()} value={transferDate} onChange={event => setTransferDate(event.target.value)} /></label><label>Gönderen / Hesap Adı<input maxLength={150} value={senderAccountName} onChange={event => setSenderAccountName(event.target.value)} /></label><label className="platform-span">Not<textarea maxLength={1000} rows={2} value={paymentNote} onChange={event => setPaymentNote(event.target.value)} /></label><label className="platform-span">Dekont (isteğe bağlı · PDF, JPG veya PNG, en fazla 2 MB)<input type="file" accept="application/pdf,image/jpeg,image/png" onChange={event => setReceipt(event.target.files?.[0] ?? null)} /></label></div><label className="platform-check"><input type="checkbox" checked={acknowledged} onChange={event => setAcknowledged(event.target.checked)} /> Banka havalesini gönderdiğimi onaylıyorum.</label><div className="toolbar-actions"><button className="secondary-button" disabled={busy} onClick={() => void cancel()}>Siparişi İptal Et</button><button className="primary-button compact" disabled={!acknowledged || busy} onClick={() => void report()}>{busy ? 'Kaydediliyor…' : 'Ödemeyi Bildir'}</button></div></section>}
    {order.status === 'PAYMENT_REPORTED' && <div className="success-message"><strong>Ödeme onayı bekleniyor.</strong><p>Transfer: {order.transferDate} · Gönderen: {order.senderAccountName || 'Belirtilmedi'}</p>{order.paymentNote && <p>{order.paymentNote}</p>}{order.receiptAvailable && <button className="secondary-button" onClick={() => void downloadReceipt()}>Dekontu İndir</button>}</div>}
    {order.status === 'APPROVED' && <div className="success-message">Sipariş onaylandı ve abonelik dönemi işlendi.</div>}
    {order.status === 'REJECTED' && <div className="page-error"><strong>Talep reddedildi.</strong> {order.rejectionReason}</div>}
    {order.status === 'CANCELLED' && <p className="muted">Bu sipariş iptal edildi.</p>}
    {order.receiptAvailable && order.status !== 'PAYMENT_REPORTED' && <button className="secondary-button" onClick={() => void downloadReceipt()}>Dekontu İndir</button>}
  </article>
}

function orderStatusTone(status: SubscriptionOrder['status']): 'pending'|'approved'|'danger'|'cancelled' {
  if (status === 'APPROVED') return 'approved'
  if (status === 'REJECTED') return 'danger'
  if (status === 'CANCELLED') return 'cancelled'
  return 'pending'
}
