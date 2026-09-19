import { RefreshButton } from '../../shared/RefreshButton'
import { useNotify } from '../../shared/notifications'
import { InfoTip } from '../../shared/InfoTip'
import { useCallback, useEffect, useState } from 'react'
import { Link, Navigate, useSearchParams } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { formatDateTime } from '../../shared/format'
import { platformApi } from './api'
import { datetimeLocal, platformError, toIso } from './shared'
import { PlatformDialog } from './PlatformDialog'
import { PlatformProductsPanel } from './PlatformProductsPanel'
import { subscriptionDurationLabel } from '../subscription/presentation'
import { dateLabel, expirationLabels, lifecycleLabels, money, priceLabel } from './presentation'
import type { PlatformOrganization, PlatformProduct, SubscriptionEvent } from './types'
import type { SubscriptionResponse } from '../subscription/types'

type Action = 'detail' | 'create' | 'extend' | 'product' | 'suspend' | 'reactivate' | 'cancel'
const actionLabels: Record<Action, string> = { detail: 'Abonelik Detayı', create: 'Abonelik Oluştur', extend: 'Süre Uzat', product: 'Paket Değiştir', suspend: 'Askıya Al', reactivate: 'Yeniden Aktifleştir', cancel: 'Aboneliği İptal Et' }

export function PlatformSubscriptionsPage(): React.JSX.Element {
  const { platformUser } = useAuth()
  const [params] = useSearchParams()
  if (!platformUser) return <Navigate to="/app" replace />
  const subscriptions = params.get('tab') === 'subscriptions'
  return <div className="feature-page platform-page">
    <header className="page-header"><div><p className="eyebrow">Platform</p><div className="title-row"><h1>Paketler ve Abonelikler</h1><InfoTip align="start" text="Ticari paketlerinizi, fiyatlarınızı ve organizasyon aboneliklerini yönetin." /></div></div></header>
    <nav className="platform-tabs" aria-label="Paket ve abonelik bölümleri">
      <Link to="/app/platform/subscriptions" aria-current={!subscriptions ? 'page' : undefined}>Paketler</Link>
      <Link to="/app/platform/subscriptions?tab=subscriptions" aria-current={subscriptions ? 'page' : undefined}>Abonelikler</Link>
    </nav>
    {subscriptions ? <OrganizationSubscriptionsPanel organizationId={params.get('organizationId')} /> : <PlatformProductsPanel />}
  </div>
}

export function ExpirationBadge({ subscription }: { subscription: SubscriptionResponse }): React.JSX.Element {
  const state = subscription.expirationState
  return <span className={`status-badge expiration-${state.toLowerCase()}`}>{expirationLabels[state]}</span>
}

function OrganizationSubscriptionsPanel({ organizationId }: { organizationId: string | null }): React.JSX.Element {
  const [rows, setRows] = useState<PlatformOrganization[]>([])
  const [products, setProducts] = useState<PlatformProduct[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [search, setSearch] = useState('')
  const [expiration, setExpiration] = useState('')
  const [action, setAction] = useState<{ kind: Action; row: PlatformOrganization } | null>(null)
  const load = useCallback(async () => {
    setLoading(true); setError(null)
    try { const [organizations, catalog] = await Promise.all([platformApi.organizations(), platformApi.products(true)]); setRows(organizations); setProducts(catalog) }
    catch (caught) { setError(platformError(caught, 'Abonelikler yüklenemedi.')) } finally { setLoading(false) }
  }, [])
  useEffect(() => { void load() }, [load])
  const filtered = rows.filter(row => (!organizationId || row.id === organizationId)
    && `${row.name} ${row.code}`.toLocaleLowerCase('tr-TR').includes(search.toLocaleLowerCase('tr-TR'))
    && (!expiration || row.subscription?.expirationState === expiration))
  return <>
    <div className="platform-toolbar">
      <div className="platform-filters"><label>Organizasyon ara<input type="search" value={search} onChange={e => setSearch(e.target.value)} placeholder="Kod veya ad" /></label>
        <label>Abonelik Durumu<select value={expiration} onChange={e => setExpiration(e.target.value)}><option value="">Tümü</option>{Object.entries(expirationLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
        {organizationId && <Link className="secondary-link" to="/app/platform/subscriptions?tab=subscriptions">Tüm Organizasyonlar</Link>}
      </div><RefreshButton onClick={() => void load()} loading={loading} />
    </div>
    {error && <div className="page-error" role="alert">{error}</div>}
    <section className="table-card table-scroll">
      {loading && !rows.length ? <div className="loading-state">Abonelikler yükleniyor…</div> : !filtered.length ? <div className="empty-state"><strong>Bu filtrelerle abonelik bulunamadı.</strong><p>Filtreleri temizleyin veya yeni bir organizasyon oluşturun.</p></div> :
        <table className="data-table"><thead><tr><th>Organizasyon</th><th>Paket</th><th>Başlangıç</th><th>Bitiş</th><th>Kalan Süre</th><th>Abonelik Durumu</th><th>İşlemler</th></tr></thead><tbody>
          {filtered.map(row => { const s = row.subscription; return <tr key={row.id}>
            <td><Link to={`/app/platform/organizations/${row.id}`}>{row.name}</Link><small className="table-subtitle">{row.code} · Organizasyon {row.active ? 'aktif' : 'pasif'}</small></td>
            <td>{s?.productName ?? 'Atanmadı'}<small className="table-subtitle">{s?.productSku}</small></td><td>{dateLabel(s?.startsAt ?? null)}</td>
            <td>{s && !s.endsAt ? 'Süresiz' : dateLabel(s?.endsAt ?? null)}</td><td>{s ? s.remainingDays === null ? 'Süresiz' : `${s.remainingDays} gün` : '—'}</td>
            <td>{s ? <ExpirationBadge subscription={s} /> : 'Abonelik yok'}</td>
            <td><div className="platform-row-actions">
              {s && <button className="secondary-button" onClick={() => setAction({ kind: 'detail', row })}>Detay</button>}
              {!s && <button className="primary-button compact" onClick={() => setAction({ kind: 'create', row })}>Abonelik Oluştur</button>}
              {s && s.configuredStatus !== 'CANCELLED' && <><button className="secondary-button" onClick={() => setAction({ kind: 'extend', row })}>Süre Uzat</button><button className="secondary-button" onClick={() => setAction({ kind: 'product', row })}>Paket Değiştir</button></>}
              {s?.status === 'ACTIVE' && <button className="secondary-button" onClick={() => setAction({ kind: 'suspend', row })}>Askıya Al</button>}
              {s?.configuredStatus === 'SUSPENDED' && (s.endsAt === null || Date.parse(s.endsAt) > Date.now()) && <button className="secondary-button" onClick={() => setAction({ kind: 'reactivate', row })}>Yeniden Aktifleştir</button>}
              {s && s.configuredStatus !== 'CANCELLED' && <button className="danger-button" onClick={() => setAction({ kind: 'cancel', row })}>İptal</button>}
            </div></td>
          </tr> })}
        </tbody></table>}
    </section>
    {action && <SubscriptionDialog action={action.kind} row={action.row} products={products} onClose={() => setAction(null)} onSaved={() => { setAction(null); void load() }} />}
  </>
}

function SubscriptionDialog({ action, row, products, onClose, onSaved }: {
  action: Action; row: PlatformOrganization; products: PlatformProduct[]; onClose: () => void; onSaved: () => void
}): React.JSX.Element {
  const [productId, setProductId] = useState('')
  const [startsAt, setStartsAt] = useState(() => datetimeLocal(new Date()))
  const [endsAt, setEndsAt] = useState(() => { const date = new Date(Math.max(Date.now(), row.subscription?.endsAt ? Date.parse(row.subscription.endsAt) : 0)); date.setMonth(date.getMonth() + 12); return datetimeLocal(date) })
  const [events, setEvents] = useState<SubscriptionEvent[]>([])
  const [busy, setBusy] = useState(false)
  const [loadingHistory, setLoadingHistory] = useState(action === 'detail')
  const [error, setError] = useState<string | null>(null)
  const subscription = row.subscription
  const assignableProducts = products.filter(product => product.currentPrice !== null
    && (action !== 'product' || product.id !== subscription?.productId))
  useEffect(() => {
    if (action !== 'detail') return
    let live = true
    platformApi.subscriptionHistory(row.id).then(data => { if (live) setEvents(data) }).catch(caught => { if (live) setError(platformError(caught, 'Abonelik geçmişi yüklenemedi.')) }).finally(() => { if (live) setLoadingHistory(false) })
    return () => { live = false }
  }, [action, row.id])
  const notify = useNotify()
  async function save(): Promise<void> {
    setBusy(true); setError(null)
    try {
      if (action === 'create') await platformApi.createSubscription(row.id, { productId, startsAt: toIso(startsAt) })
      if (action === 'product') await platformApi.changeProduct(row.id, productId)
      if (action === 'extend') await platformApi.extendSubscription(row.id, toIso(endsAt))
      if (action === 'suspend') await platformApi.suspendSubscription(row.id)
      if (action === 'reactivate') await platformApi.reactivateSubscription(row.id)
      if (action === 'cancel') await platformApi.cancelSubscription(row.id)
      notify.success('Abonelik işlemi tamamlandı.')
      onSaved()
    } catch (caught) { setError(platformError(caught, 'Abonelik işlemi tamamlanamadı.')) } finally { setBusy(false) }
  }
  const productAction = action === 'create' || action === 'product'
  const canSubmit = action !== 'detail' && (!productAction || assignableProducts.length > 0)
  return <PlatformDialog title={actionLabels[action]} busy={busy} onClose={onClose} onSubmit={canSubmit ? () => void save() : undefined} submitLabel={actionLabels[action]}>
    <p><strong>{row.name}</strong> · {row.code}</p>
    {error && <div className="form-error" role="alert">{error}</div>}
    {productAction && (assignableProducts.length ? <div className="form-grid">
      <label className="platform-span">Abonelik Paketi<select required value={productId} onChange={e => setProductId(e.target.value)}><option value="">Paket seçin</option>{assignableProducts.map(p => <option key={p.id} value={p.id}>{p.name} · {subscriptionDurationLabel(p.durationValue, p.durationUnit)} — {priceLabel(p.currentPrice)}</option>)}</select></label>
      {action === 'create' && <label>Başlangıç<input type="datetime-local" required max={datetimeLocal(new Date())} value={startsAt} onChange={e => setStartsAt(e.target.value)} /></label>}
      <p className="muted platform-span">{action === 'product' ? 'Yeni paketin bugünkü ticari koşulları kaydedilir. Mevcut bitiş tarihi korunur; süreyi ayrıca uzatabilirsiniz.' : 'Bitiş tarihi, seçilen paketin süresinden hesaplanır.'}</p>
    </div> : <div className="empty-state"><strong>Atanabilecek fiyatlı paket bulunamadı.</strong><p>Önce Paketler ekranında aktif bir paket için geçerli fiyat tanımlayın.</p></div>)}
    {action === 'extend' && <div className="form-grid"><label>Yeni Bitiş<input type="datetime-local" required value={endsAt} onChange={e => setEndsAt(e.target.value)} /></label><p className="muted">Yönetici süre düzenlemesi: mevcut ticari tutar korunur. Askıdaki abonelik süre uzatılınca ayrıca aktifleştirilmelidir.</p></div>}
    {action === 'suspend' && <p>Organizasyonun çalışma ekranlarına erişimi askıya alınır. Abonelik daha sonra yeniden aktifleştirilebilir.</p>}
    {action === 'reactivate' && <p>Geçerli aboneliğin çalışma ekranlarına erişimi yeniden açılır. Organizasyonun ayrıca aktif olması gerekir.</p>}
    {action === 'cancel' && <p>Abonelik sonlandırılır ve çalışma ekranlarına erişim kapanır. Bu işlem geri alınamaz; kayıt geçmişi korunur.</p>}
    {action === 'detail' && subscription && <>
      <dl className="platform-details"><div><dt>Paket</dt><dd>{subscription.productName} · {subscription.productSku}</dd></div>
        <div><dt>Kararlaştırılan Tutar</dt><dd>{subscription.agreedNetAmount === null ? 'Geçmiş tutar bilinmiyor' : `${money(subscription.agreedNetAmount)} + %${subscription.agreedVatRate} KDV`}</dd></div>
        <div><dt>Dönem</dt><dd>{dateLabel(subscription.startsAt)} → {subscription.endsAt ? dateLabel(subscription.endsAt) : 'Süresiz'}</dd></div>
        <div><dt>Durum</dt><dd><ExpirationBadge subscription={subscription} /></dd></div></dl>
      <h3>Abonelik Geçmişi</h3>
      {loadingHistory ? <p>Geçmiş yükleniyor…</p> : !events.length ? <p className="muted">Henüz kayıt yok.</p> : <ol className="platform-history">{events.map(event => <li key={event.id}><strong>{lifecycleLabels[event.eventType] ?? event.eventType}</strong><small>{formatDateTime(event.occurredAt)}</small><p>{String(event.currentState.productName ?? '—')} · {event.currentState.endsAt ? dateLabel(String(event.currentState.endsAt)) : 'Süresiz'}</p>{event.previousState && <small>Önceki paket: {String(event.previousState.productName ?? '—')} · Bitiş: {event.previousState.endsAt ? dateLabel(String(event.previousState.endsAt)) : 'Süresiz'}</small>}</li>)}</ol>}
    </>}
  </PlatformDialog>
}
