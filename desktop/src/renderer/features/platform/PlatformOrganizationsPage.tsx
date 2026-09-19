import { RefreshButton } from '../../shared/RefreshButton'
import { useNotify } from '../../shared/notifications'
import { InfoTip } from '../../shared/InfoTip'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { formatDateTime } from '../../shared/format'
import { SubscriptionStatusBadge } from '../subscription/SubscriptionStatusBadge'
import { platformApi } from './api'
import { platformError } from './shared'
import type { PlatformOrganization } from './types'

export function PlatformOrganizationsPage(): React.JSX.Element {
  const notify = useNotify()
  const { platformUser } = useAuth()
  const [rows, setRows] = useState<PlatformOrganization[]>([])
  const [search, setSearch] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [confirm, setConfirm] = useState<PlatformOrganization | null>(null)
  const [busy, setBusy] = useState(false)
  const load = useCallback(async () => { setLoading(true); setError(null); try { setRows(await platformApi.organizations()) } catch (caught) { setError(platformError(caught, 'Organizasyonlar yüklenemedi.')) } finally { setLoading(false) } }, [])
  useEffect(() => { if (platformUser) void load() }, [platformUser, load])
  const filtered = useMemo(() => { const value = search.trim().toLocaleLowerCase('tr-TR'); return rows.filter(row => !value || `${row.code} ${row.name}`.toLocaleLowerCase('tr-TR').includes(value)) }, [rows, search])
  if (!platformUser) return <Navigate to="/app" replace />
  async function toggle(): Promise<void> { if (!confirm) return; setBusy(true); setError(null); try { const updated = await platformApi.setOrganizationActive(confirm.id, !confirm.active); setRows(old => old.map(row => row.id === updated.id ? updated : row)); notify.success(updated.active ? 'Organizasyon aktifleştirildi.' : 'Organizasyon pasife alındı.'); setConfirm(null) } catch (caught) { setError(platformError(caught, 'Organizasyon durumu değiştirilemedi.')) } finally { setBusy(false) } }
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Platform</p><div className="title-row"><h1>Organizasyonlar</h1><RefreshButton onClick={() => void load()} loading={loading} /><InfoTip align="start" text="Organizasyonları, kullanıcı sayılarını ve abonelik durumlarını görüntüleyin." /></div></div><div className="toolbar-actions"><Link className="primary-link" to="/app/platform/organizations/new">Organizasyon Oluştur</Link></div></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    <section className="user-list-toolbar"><label className="search-field"><span>Organizasyon ara</span><input type="search" value={search} onChange={event => setSearch(event.target.value)} placeholder="Kod veya ad" /></label></section>
    <section className="table-card table-scroll">{loading && !rows.length ? <div className="loading-state">Organizasyonlar yükleniyor…</div> : !filtered.length ? <div className="empty-state"><strong>Organizasyon bulunamadı.</strong></div> : <table className="data-table"><thead><tr><th>Kod</th><th>Organizasyon</th><th>Şube</th><th>Kullanıcı</th><th>Abonelik</th><th>Bitiş</th><th>Organizasyon Durumu</th><th></th></tr></thead><tbody>{filtered.map(row => <tr key={row.id}><td><strong>{row.code}</strong></td><td><Link to={`/app/platform/organizations/${row.id}`}>{row.name}</Link></td><td>{row.branchCount}</td><td>{row.userCount}</td><td>{row.subscription ? <SubscriptionStatusBadge status={row.subscription.status} /> : 'Yok'}</td><td>{row.subscription?.endsAt ? formatDateTime(row.subscription.endsAt) : row.subscription ? 'Süresiz' : '—'}</td><td><span className={`status-badge ${row.active ? 'status-active' : 'status-inactive'}`}>{row.active ? 'Aktif' : 'Pasif'}</span></td><td><button className={row.active ? 'danger-button' : 'secondary-button'} onClick={() => setConfirm(row)}>{row.active ? 'Pasife Al' : 'Aktif Et'}</button></td></tr>)}</tbody></table>}</section>
    {confirm && <ConfirmDialog title={confirm.active ? 'Organizasyon pasife alınsın mı?' : 'Organizasyon aktifleştirilsin mi?'} confirmLabel={confirm.active ? 'Pasife Al' : 'Aktif Et'} danger={confirm.active} busy={busy} onClose={() => setConfirm(null)} onConfirm={() => void toggle()}><p><strong>{confirm.code} · {confirm.name}</strong></p><p>Organizasyon pasif olduğunda mevcut kullanıcı oturumları ve yeni girişler reddedilir. Kayıtlar silinmez.</p></ConfirmDialog>}
  </div>
}
