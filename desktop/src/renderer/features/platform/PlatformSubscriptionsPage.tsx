import { useCallback, useEffect, useState } from 'react'
import { Navigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { formatDateTime } from '../../shared/format'
import { SubscriptionStatusBadge } from '../subscription/SubscriptionStatusBadge'
import { platformApi } from './api'
import { datetimeLocal, platformError, toIso } from './shared'
import type { PlatformOrganization } from './types'

type Action = 'create' | 'extend' | 'suspend' | 'reactivate' | 'cancel'

export function PlatformSubscriptionsPage(): React.JSX.Element {
  const { platformUser } = useAuth()
  const [rows, setRows] = useState<PlatformOrganization[]>([])
  const [loading, setLoading] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [actionError, setActionError] = useState<string | null>(null)
  const [action, setAction] = useState<{ kind: Action; row: PlatformOrganization } | null>(null)
  const [planCode, setPlanCode] = useState('STANDARD')
  const [startsAt, setStartsAt] = useState(() => datetimeLocal(new Date()))
  const [endsAt, setEndsAt] = useState(() => { const value = new Date(); value.setUTCFullYear(value.getUTCFullYear() + 1); return datetimeLocal(value) })
  const load = useCallback(async () => { setLoading(true); setError(null); try { setRows(await platformApi.organizations()) } catch (caught) { setError(platformError(caught, 'Abonelikler yüklenemedi.')) } finally { setLoading(false) } }, [])
  useEffect(() => { if (platformUser) void load() }, [platformUser, load])
  if (!platformUser) return <Navigate to="/app" replace />
  function open(kind: Action, row: PlatformOrganization): void { setAction({ kind, row }); setActionError(null); setPlanCode('STANDARD'); setStartsAt(datetimeLocal(new Date())); const base = Math.max(Date.now(), row.subscription?.endsAt ? Date.parse(row.subscription.endsAt) : 0); const value = new Date(base); value.setUTCFullYear(value.getUTCFullYear() + 1); setEndsAt(datetimeLocal(value)); setError(null) }
  async function apply(): Promise<void> {
    if (!action) return
    setActionError(null)
    if (action.kind === 'create' || action.kind === 'extend') {
      const end = Date.parse(endsAt)
      const start = Date.parse(startsAt)
      const currentEnd = action.row.subscription?.endsAt ? Date.parse(action.row.subscription.endsAt) : null
      if (!Number.isFinite(end) || (action.kind === 'create' && !Number.isFinite(start))) { setActionError('Geçerli başlangıç ve bitiş tarihleri girin.'); return }
      if (end <= Date.now() || (action.kind === 'create' && (start > Date.now() || end <= start)) || (action.kind === 'extend' && currentEnd !== null && end <= currentEnd)) { setActionError('Başlangıç şu andan sonra; yeni bitiş mevcut dönemden veya şu andan önce olamaz.'); return }
    }
    setBusy(true)
    try {
      const id = action.row.id
      if (action.kind === 'create') await platformApi.createSubscription(id, { planCode, startsAt: toIso(startsAt), endsAt: toIso(endsAt) })
      if (action.kind === 'extend') await platformApi.extendSubscription(id, toIso(endsAt))
      if (action.kind === 'suspend') await platformApi.suspendSubscription(id)
      if (action.kind === 'reactivate') await platformApi.reactivateSubscription(id)
      if (action.kind === 'cancel') await platformApi.cancelSubscription(id)
      setAction(null); setActionError(null); await load()
    } catch (caught) { setActionError(platformError(caught, 'Abonelik işlemi tamamlanamadı.')) } finally { setBusy(false) }
  }
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Platform</p><h1>Abonelikler</h1><p>Plan metadatası ve organizasyon erişim yaşam döngüsü.</p></div><button className="secondary-button" disabled={loading} onClick={() => void load()}>Yenile</button></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    <section className="table-card table-scroll">{loading && !rows.length ? <div className="loading-state">Abonelikler yükleniyor…</div> : !rows.length ? <div className="empty-state"><strong>Organizasyon bulunamadı.</strong></div> : <table className="data-table"><thead><tr><th>Organizasyon</th><th>Plan</th><th>Durum</th><th>Başlangıç</th><th>Bitiş</th><th>İşlemler</th></tr></thead><tbody>{rows.map(row => { const subscription = row.subscription; return <tr key={row.id}><td><strong>{row.code}</strong><small className="table-subtitle">{row.name}</small></td><td>{subscription?.planCode ?? '—'}</td><td>{subscription ? <SubscriptionStatusBadge status={subscription.status} /> : <span className="status-badge status-inactive">Yok</span>}</td><td>{subscription ? formatDateTime(subscription.startsAt) : '—'}</td><td>{subscription?.endsAt ? formatDateTime(subscription.endsAt) : subscription ? 'Süresiz' : '—'}</td><td><div className="toolbar-actions">{!subscription && <button className="primary-button compact" onClick={() => open('create', row)}>Abonelik Oluştur</button>}{subscription && subscription.configuredStatus !== 'CANCELLED' && <button className="secondary-button" onClick={() => open('extend', row)}>{subscription.endsAt ? 'Süre Uzat' : 'Bitiş Belirle'}</button>}{subscription?.status === 'ACTIVE' && <button className="secondary-button" onClick={() => open('suspend', row)}>Askıya Al</button>}{subscription?.configuredStatus === 'SUSPENDED' && canReactivate(subscription.endsAt) && <button className="primary-button compact" onClick={() => open('reactivate', row)}>Yeniden Aktifleştir</button>}{subscription && subscription.configuredStatus !== 'CANCELLED' && <button className="danger-button" onClick={() => open('cancel', row)}>İptal Et</button>}</div></td></tr> })}</tbody></table>}</section>
    {action && <ConfirmDialog title={title(action.kind)} confirmLabel={label(action.kind)} danger={action.kind === 'suspend' || action.kind === 'cancel'} busy={busy} onClose={() => { setAction(null); setActionError(null) }} onConfirm={() => void apply()}><p><strong>{action.row.code} · {action.row.name}</strong></p>{actionError && <div className="form-error" role="alert">{actionError}</div>}{action.kind === 'create' && <><label className="field">Plan<select value={planCode} onChange={event => setPlanCode(event.target.value)}><option>STANDARD</option><option>PRO</option><option>ENTERPRISE</option></select></label><label className="field">Başlangıç<input type="datetime-local" value={startsAt} onChange={event => setStartsAt(event.target.value)} /></label><label className="field">Bitiş<input type="datetime-local" value={endsAt} onChange={event => setEndsAt(event.target.value)} /></label></>}{action.kind === 'extend' && <label className="field">Yeni Bitiş<input type="datetime-local" value={endsAt} onChange={event => setEndsAt(event.target.value)} /></label>}{action.kind === 'suspend' && <p>Organizasyonun normal iş API’lerine erişimi hemen engellenir. Bu işlem geri alınabilir.</p>}{action.kind === 'reactivate' && <p>Abonelik süresi geçerliyse normal organizasyon erişimi yeniden açılır.</p>}{action.kind === 'cancel' && <p>İptal terminal durumdur ve normal iş API’lerine erişimi engeller.</p>}</ConfirmDialog>}
  </div>
}

function canReactivate(endsAt: string | null): boolean { return endsAt === null || Date.parse(endsAt) > Date.now() }
function title(action: Action): string { return ({ create: 'Abonelik Oluştur', extend: 'Abonelik Süresini Uzat', suspend: 'Abonelik Askıya Alınsın mı?', reactivate: 'Abonelik Yeniden Aktifleştirilsin mi?', cancel: 'Abonelik İptal Edilsin mi?' })[action] }
function label(action: Action): string { return ({ create: 'Oluştur', extend: 'Süreyi Uzat', suspend: 'Askıya Al', reactivate: 'Yeniden Aktifleştir', cancel: 'İptal Et' })[action] }
