import { RefreshButton } from '../../shared/RefreshButton'
import { InfoTip } from '../../shared/InfoTip'
import { useCallback, useEffect, useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { platformApi } from './api'
import { platformError } from './shared'
import { auditActionLabels, dateLabel } from './presentation'
import { ExpirationBadge } from './PlatformSubscriptionsPage'
import type { PlatformDashboard } from './types'

export function PlatformDashboardPage(): React.JSX.Element {
  const { platformUser } = useAuth()
  const [data, setData] = useState<PlatformDashboard | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)
  const load = useCallback(async () => { setLoading(true); setError(null); try { setData(await platformApi.dashboard()) } catch (caught) { setError(platformError(caught, 'Platform özeti yüklenemedi.')) } finally { setLoading(false) } }, [])
  useEffect(() => { if (platformUser) void load() }, [platformUser, load])
  if (!platformUser) return <Navigate to="/app" replace />
  return <div className="feature-page platform-page">
    <header className="page-header"><div><p className="eyebrow">HAL ERP Platform</p><div className="title-row"><h1>Ana Sayfa</h1><RefreshButton onClick={() => void load()} loading={loading} /><InfoTip align="start" text="Organizasyonların ve aboneliklerin güncel durumu." /></div></div><div className="toolbar-actions"><Link className="primary-link" to="/app/platform/organizations/new">+ Organizasyon Oluştur</Link></div></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    {!data ? <div className="loading-state">{loading ? 'Platform özeti yükleniyor…' : 'Özet şu anda gösterilemiyor.'}</div> : <>
      <div className="platform-metrics">{[
        ['Aktif Organizasyonlar', data.activeOrganizations, '/app/platform/organizations', ''],
        ['Aktif Abonelikler', data.activeSubscriptions, '/app/platform/subscriptions?tab=subscriptions', ''],
        ['Yakında Bitecek', data.expiringSoon, '/app/platform/subscriptions?tab=subscriptions', data.expiringSoon > 0 ? 'warn' : ''],
        ['Askıya Alınmış', data.suspended, '/app/platform/subscriptions?tab=subscriptions', data.suspended > 0 ? 'warn' : ''],
        ['Ödeme Onayı Bekleyen', data.pendingSubscriptionOrders, '/app/platform/subscription-orders', data.pendingSubscriptionOrders > 0 ? 'alert' : '']
      ].map(([label, value, to, tone]) => <Link className={`metric-link ${tone}`} to={String(to)} key={String(label)}><span>{label}</span><strong>{value}</strong><small>Görüntüle →</small></Link>)}</div>
      {data.pendingSubscriptionOrders > 0 && <div className="success-message"><strong>{data.pendingSubscriptionOrders} ödeme bildirimi incelenmeyi bekliyor.</strong> <Link to="/app/platform/subscription-orders">Ödeme taleplerine git</Link></div>}
      <div className="platform-dashboard-grid">
        <section className="table-card"><div className="section-heading"><h2>Yakında Bitecek Abonelikler</h2><Link to="/app/platform/subscriptions?tab=subscriptions">Tümü</Link></div>
          {!data.upcomingExpirations.length ? <div className="empty-state"><strong>Önümüzdeki 30 günde bitecek abonelik yok.</strong></div> : <div className="table-scroll"><table className="data-table"><thead><tr><th>Organizasyon</th><th>Bitiş</th><th>Durum</th></tr></thead><tbody>{data.upcomingExpirations.map(s => <tr key={s.id}><td><Link to={`/app/platform/organizations/${s.organizationId}`}>{s.organizationName}</Link><small className="table-subtitle">{s.productName}</small></td><td>{dateLabel(s.endsAt)}</td><td><ExpirationBadge subscription={s} /></td></tr>)}</tbody></table></div>}
        </section>
        <section className="table-card"><div className="section-heading"><h2>Son Organizasyonlar</h2><Link to="/app/platform/organizations">Tümü</Link></div>
          {!data.recentOrganizations.length ? <div className="empty-state"><strong>Henüz organizasyon oluşturulmadı.</strong><p>Önce abonelik paketinizi tanımlayın, ardından ilk organizasyonu oluşturun.</p><Link to="/app/platform/subscriptions">Paketleri Yönet</Link></div> : <ul className="platform-recent-list">{data.recentOrganizations.map(o => <li key={o.id}><Link to={`/app/platform/organizations/${o.id}`}>{o.name}<small>{o.code}</small></Link><span>{dateLabel(o.createdAt)}</span></li>)}</ul>}
        </section>
      </div>
      <section className="table-card"><div className="section-heading"><h2>Son Platform İşlemleri</h2><Link to="/app/platform/audit">Tümü</Link></div>
        {!data.recentActions.length ? <div className="empty-state"><strong>Henüz yönetim işlemi kaydı yok.</strong></div> : <div className="table-scroll"><table className="data-table"><thead><tr><th>Tarih</th><th>Kullanıcı</th><th>İşlem</th><th>Kayıt</th></tr></thead><tbody>{data.recentActions.map(a => <tr key={a.id}><td>{dateLabel(a.occurredAt)}</td><td>{a.actorUsername ?? 'Sistem'}</td><td>{auditActionLabels[a.action] ?? a.action}</td><td>{String(a.metadata.code ?? a.metadata.planCode ?? a.metadata.username ?? '—')}</td></tr>)}</tbody></table></div>}
      </section>
    </>}
  </div>
}
