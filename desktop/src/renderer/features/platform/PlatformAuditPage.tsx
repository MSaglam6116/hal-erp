import { useCallback, useEffect, useState } from 'react'
import { Navigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { formatDateTime } from '../../shared/format'
import { platformApi } from './api'
import { platformError } from './shared'
import type { PlatformAuditPage as AuditData, PlatformOrganization } from './types'

export function PlatformAuditPage(): React.JSX.Element {
  const { platformUser } = useAuth()
  const [data, setData] = useState<AuditData | null>(null)
  const [organizations, setOrganizations] = useState<PlatformOrganization[]>([])
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const load = useCallback(async () => { setLoading(true); setError(null); try { const [events, rows] = await Promise.all([platformApi.audit(page), platformApi.organizations()]); setData(events); setOrganizations(rows) } catch (caught) { setError(platformError(caught, 'Platform denetim kaydı yüklenemedi.')) } finally { setLoading(false) } }, [page])
  useEffect(() => { if (platformUser) void load() }, [platformUser, load])
  if (!platformUser) return <Navigate to="/app" replace />
  const organizationName = (id: string): string => { const row = organizations.find(value => value.id === id); return row ? `${row.code} · ${row.name}` : id }
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Platform</p><h1>Platform Denetimi</h1><p>Provisioning ve abonelik işlemlerinin append-only işlem geçmişi.</p></div><button className="secondary-button" disabled={loading} onClick={() => void load()}>Yenile</button></header>{error && <div className="page-error" role="alert">{error}</div>}<section className="table-card table-scroll">{loading && !data ? <div className="loading-state">Denetim kaydı yükleniyor…</div> : !data?.content.length ? <div className="empty-state"><strong>Kayıt bulunamadı.</strong></div> : <table className="data-table"><thead><tr><th>Tarih</th><th>Platform Kullanıcısı</th><th>Organizasyon</th><th>Eylem</th><th>Varlık</th><th>Özet</th></tr></thead><tbody>{data.content.map(event => <tr key={event.id}><td>{formatDateTime(event.occurredAt)}</td><td>{event.actorUsername ?? 'Sistem'}</td><td>{organizationName(event.organizationId)}</td><td>{event.action}</td><td>{event.entityType}</td><td>{summary(event.metadata)}</td></tr>)}</tbody></table>}</section>{data && data.totalPages > 0 && <footer className="pagination"><span>Toplam {data.totalElements} kayıt · Sayfa {data.number + 1}/{data.totalPages}</span><div><button className="secondary-button" disabled={data.first || loading} onClick={() => setPage(value => value - 1)}>Önceki</button><button className="secondary-button" disabled={data.last || loading} onClick={() => setPage(value => value + 1)}>Sonraki</button></div></footer>}</div>
}

function summary(metadata: Record<string, unknown>): string {
  return ['code', 'username', 'planCode', 'fromStatus', 'toStatus', 'fromExpiresAt', 'toExpiresAt']
    .filter(key => metadata[key] != null).map(key => `${key}: ${String(metadata[key])}`).join(' · ') || '—'
}
