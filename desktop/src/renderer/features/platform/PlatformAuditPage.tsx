import { RefreshButton } from '../../shared/RefreshButton'
import { InfoTip } from '../../shared/InfoTip'
import { useCallback, useEffect, useState } from 'react'
import { Navigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { formatDateTime } from '../../shared/format'
import { platformApi } from './api'
import { platformError } from './shared'
import { auditActionLabels, expirationLabels, money, productStatusLabels } from './presentation'
import type { AuditFilters, PlatformAuditPage as AuditData, PlatformOrganization } from './types'

const entityLabels: Record<string, string> = { ORGANIZATION: 'Organizasyon', ORGANIZATION_SUBSCRIPTION: 'Abonelik', PLATFORM_PRODUCT: 'Paket', PLATFORM_PRODUCT_PRICE: 'Paket Fiyatı', PLATFORM_PAYMENT_SETTINGS: 'Banka Ayarları', SUBSCRIPTION_ORDER: 'Abonelik Siparişi', USER: 'Kullanıcı' }
const empty = { organizationId: '', from: '', to: '', action: '', username: '' }

export function PlatformAuditPage(): React.JSX.Element {
  const { platformUser } = useAuth()
  const [data, setData] = useState<AuditData | null>(null)
  const [organizations, setOrganizations] = useState<PlatformOrganization[]>([])
  const [form, setForm] = useState(empty)
  const [filters, setFilters] = useState<AuditFilters>({})
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  useEffect(() => { if (!platformUser) return; let live = true; platformApi.organizations().then(rows => { if (live) setOrganizations(rows) }).catch(caught => { if (live) setError(platformError(caught, 'Organizasyon filtresi yüklenemedi.')) }); return () => { live = false } }, [platformUser])
  const load = useCallback(async () => {
    setLoading(true); setError(null)
    try { setData(await platformApi.audit(page, filters)) } catch (caught) { setError(platformError(caught, 'Platform kayıtları yüklenemedi.')) } finally { setLoading(false) }
  }, [page, filters])
  useEffect(() => { if (platformUser) void load() }, [platformUser, load])
  if (!platformUser) return <Navigate to="/app" replace />
  const organizationName = (id: string | null): string => { if (!id) return 'Platform'; const row = organizations.find(value => value.id === id); return row ? `${row.code} · ${row.name}` : id }
  return <div className="feature-page platform-page">
    <header className="page-header"><div><p className="eyebrow">Platform</p><div className="title-row"><h1>Platform Denetimi</h1><RefreshButton onClick={() => void load()} loading={loading} /><InfoTip align="start" text="Organizasyon ve abonelik yönetim işlemlerinin kayıt geçmişi." /></div></div></header>
    <form className="platform-filters" onSubmit={event => { event.preventDefault(); setPage(0); setFilters({ ...form, from: form.from ? new Date(form.from + 'T00:00:00+03:00').toISOString() : '', to: form.to ? new Date(form.to + 'T23:59:59.999+03:00').toISOString() : '' }) }}>
      <label>Başlangıç<input type="date" value={form.from} onChange={e => setForm({ ...form, from: e.target.value })} /></label>
      <label>Bitiş<input type="date" min={form.from} value={form.to} onChange={e => setForm({ ...form, to: e.target.value })} /></label>
      <label>Organizasyon<select value={form.organizationId} onChange={e => setForm({ ...form, organizationId: e.target.value })}><option value="">Tümü</option>{organizations.map(o => <option key={o.id} value={o.id}>{o.code} · {o.name}</option>)}</select></label>
      <label>İşlem Türü<select value={form.action} onChange={e => setForm({ ...form, action: e.target.value })}><option value="">Tümü</option>{Object.entries(auditActionLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
      <label>Platform Kullanıcısı<input maxLength={100} value={form.username} onChange={e => setForm({ ...form, username: e.target.value })} placeholder="Kullanıcı adı" /></label>
      <button className="primary-button compact" disabled={loading}>Filtrele</button><button type="button" className="secondary-button" onClick={() => { setForm(empty); setFilters({}); setPage(0) }}>Temizle</button>
    </form>
    {error && <div className="page-error" role="alert">{error}</div>}
    <section className="table-card table-scroll">
      {loading && !data ? <div className="loading-state">Kayıtlar yükleniyor…</div> : !data?.content.length ? <div className="empty-state"><strong>Seçilen filtrelerle kayıt bulunamadı.</strong><p>Tarih aralığını genişletin veya filtreleri temizleyin. Yönetim işlemleri yapıldıkça kayıtlar burada görünür.</p></div> :
        <table className="data-table platform-audit-table"><thead><tr><th>Tarih</th><th>Platform Kullanıcısı</th><th>Organizasyon</th><th>İşlem</th><th>Kayıt Türü</th><th>Özet</th></tr></thead><tbody>{data.content.map(event => <tr key={event.id}><td>{formatDateTime(event.occurredAt)}</td><td>{event.actorUsername ?? 'Sistem'}</td><td>{organizationName(event.organizationId)}</td><td>{auditActionLabels[event.action] ?? event.action}</td><td>{entityLabels[event.entityType] ?? event.entityType}</td><td>{summary(event.metadata)}</td></tr>)}</tbody></table>}
    </section>
    {data && data.totalPages > 0 && <footer className="pagination"><span>Toplam {data.totalElements} kayıt · Sayfa {data.number + 1}/{data.totalPages}</span><div><button className="secondary-button" disabled={data.first || loading} onClick={() => setPage(value => value - 1)}>Önceki</button><button className="secondary-button" disabled={data.last || loading} onClick={() => setPage(value => value + 1)}>Sonraki</button></div></footer>}
  </div>
}
function summary(metadata: Record<string, unknown>): string {
  const labels: Record<string, string> = { code: 'Kod', username: 'Kullanıcı', planCode: 'Paket', fromStatus: 'Önceki durum', toStatus: 'Yeni durum', fromExpiresAt: 'Önceki bitiş', toExpiresAt: 'Yeni bitiş', amount: 'Net tutar' }
  return Object.entries(labels).filter(([key]) => metadata[key] != null).map(([key, label]) => `${label}: ${summaryValue(key, metadata[key])}`).join(' · ') || '—'
}
function summaryValue(key: string, value: unknown): string {
  const text = String(value)
  if (key.endsWith('Status')) return ({ ...productStatusLabels, ...expirationLabels } as Record<string, string>)[text] ?? text
  if (key.endsWith('ExpiresAt')) return formatDateTime(text)
  if (key === 'amount' && typeof value === 'number') return money(value)
  return text
}
