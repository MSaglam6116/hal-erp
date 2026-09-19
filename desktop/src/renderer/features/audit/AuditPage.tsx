import { RefreshButton } from '../../shared/RefreshButton'
import { InfoTip } from '../../shared/InfoTip'
import { useCallback, useEffect, useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { EmptyState } from '../../shared/EmptyState'
import { formatDateTime } from '../../shared/format'
import { StatusBadge } from '../../shared/StatusBadge'
import { auditApi } from './api'
import { auditActionPresentation, auditEntityLabel } from './presentation'
import type { AuditAction, AuditEntityType, AuditEvent, AuditPageResponse } from './types'

const actions: AuditAction[] = ['CREATE', 'UPDATE', 'COMPLETE', 'CANCEL', 'REVERSE', 'ACTIVATE',
  'DEACTIVATE', 'ACCESS_UPDATE', 'PASSWORD_RESET', 'PASSWORD_CHANGE','RISK_UPDATE']
const entities: AuditEntityType[] = ['GOODS_RECEIPT', 'SALE', 'CUSTOMER_COLLECTION', 'PRODUCER_PAYMENT',
  'STOCK_ADJUSTMENT', 'STOCK_TRANSFER', 'CUSTOMER', 'PRODUCER', 'PRODUCT', 'COMMERCIAL_RULE',
  'USER', 'COMPANY', 'BRANCH', 'TREASURY_ACCOUNT', 'TREASURY_TRANSFER', 'ORGANIZATION', 'ORGANIZATION_SUBSCRIPTION', 'SUBSCRIPTION_ORDER', 'OPERATIONAL_NOTE', 'OPERATIONAL_REMINDER']

const entityLabels: Record<AuditEntityType, string> = {
  OPERATIONAL_NOTE: 'Not', OPERATIONAL_REMINDER: 'Hatırlatma',
  GOODS_RECEIPT: 'Mal Kabul', SALE: 'Satış', CUSTOMER_COLLECTION: 'Müşteri Tahsilatı',
  PRODUCER_PAYMENT: 'Müstahsil Ödemesi', STOCK_ADJUSTMENT: 'Stok Düzeltmesi',
  STOCK_TRANSFER: 'Şube Transferi', CUSTOMER: 'Müşteri', PRODUCER: 'Müstahsil', PRODUCT: 'Ürün',
  COMMERCIAL_RULE: 'Ticari Kural', USER: 'Kullanıcı', COMPANY: 'Şirket', BRANCH: 'Şube',
  TREASURY_ACCOUNT: 'Kasa / Hesap', TREASURY_TRANSFER: 'Hesap Transferi',
  ORGANIZATION: 'Organizasyon', ORGANIZATION_SUBSCRIPTION: 'Organizasyon Aboneliği', SUBSCRIPTION_ORDER: 'Abonelik Siparişi'
}

function sourcePath(event: AuditEvent, canViewUsers: boolean): string | null {
  const paths: Partial<Record<AuditEntityType, string>> = {
    SALE: `/app/sales/${event.entityId}`, GOODS_RECEIPT: `/app/receiving/${event.entityId}`,
    USER: canViewUsers ? `/app/users/${event.entityId}` : '', CUSTOMER: `/app/definitions/customers/${event.entityId}`,
    PRODUCER: `/app/definitions/producers/${event.entityId}`, PRODUCT: `/app/definitions/products/${event.entityId}`,
    COMMERCIAL_RULE: `/app/definitions/commercial-rules/${event.entityId}`,
    COMPANY: canViewUsers ? `/app/definitions/companies/${event.entityId}` : '',
    BRANCH: canViewUsers ? `/app/definitions/branches/${event.entityId}` : '',
    STOCK_ADJUSTMENT: `/app/inventory/adjustments/${event.entityId}`,
    STOCK_TRANSFER: `/app/inventory/transfers/${event.entityId}`,
    TREASURY_ACCOUNT: `/app/treasury/${event.entityId}`,
    TREASURY_TRANSFER: `/app/treasury/transfers/${event.entityId}`
  }
  return paths[event.entityType] || null
}

function metadataSummary(event: AuditEvent): React.JSX.Element {
  const metadata = event.metadata
  if(event.action==='RISK_UPDATE')return <span>Risk: {statusLabel(metadata.fromRiskStatus)} → {statusLabel(metadata.toRiskStatus)}{metadata.validFrom||metadata.validTo?` · ${metadata.validFrom??'Başlangıçsız'} – ${metadata.validTo??'Süresiz'}`:''}</span>
  if (event.action === 'ACCESS_UPDATE') {
    const oldRoles = Array.isArray(metadata.oldRoles) ? metadata.oldRoles.join(', ') : '—'
    const newRoles = Array.isArray(metadata.newRoles) ? metadata.newRoles.join(', ') : '—'
    const added = Array.isArray(metadata.addedBranchIds) ? metadata.addedBranchIds.length : 0
    const removed = Array.isArray(metadata.removedBranchIds) ? metadata.removedBranchIds.length : 0
    return <span>Roller: {oldRoles} → {newRoles} · Şube erişimi: +{added} / -{removed}</span>
  }
  if (metadata.fromStatus && metadata.toStatus) return <span>{statusLabel(metadata.fromStatus)} → {statusLabel(metadata.toStatus)}</span>
  if (typeof metadata.fromActive === 'boolean' && typeof metadata.toActive === 'boolean') {
    return <span>{metadata.fromActive ? 'Aktif' : 'Pasif'} → {metadata.toActive ? 'Aktif' : 'Pasif'}</span>
  }
  const parts = [metadata.businessNumber, metadata.saleNumber, metadata.receiptNumber, metadata.transferNumber, metadata.referenceNumber, metadata.username, metadata.code]
    .filter(value => value != null).map(String)
  if (metadata.itemCount != null) parts.push(`${metadata.itemCount} kalem`)
  if (metadata.amount != null) parts.push(`${metadata.amount} TL`)
  if (parts.length) return <span>{parts.join(' · ')}</span>
  const entries = Object.entries(metadata)
  return entries.length ? <details className="audit-metadata"><summary>Teknik ayrıntı</summary>{entries.map(([key, value]) =>
    <span key={key}>{key}: {String(value)}</span>)}</details> : <span>—</span>
}

function statusLabel(value: unknown): string {
  const labels: Record<string, string> = { ACTIVE: 'Aktif', REVERSED: 'Tersine Alındı', DRAFT: 'Taslak',
    COMPLETED: 'Tamamlandı', CANCELLED: 'İptal Edildi',NORMAL:'Normal',WARNING:'Uyarı',BLOCKED:'Satış Bloklu' }
  return labels[String(value)] ?? String(value)
}

function auditError(error: unknown): string {
  if (error instanceof ApiClientError) return error.details.message
  return 'Denetim kayıtları yüklenemedi.'
}

export function AuditPage(): React.JSX.Element {
  const { currentUser } = useAuth()
  const allowed = currentUser?.roles.some(role => role === 'ORG_ADMIN' || role === 'MANAGER') ?? false
  const [data, setData] = useState<AuditPageResponse | null>(null)
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [actor, setActor] = useState('')
  const [branchId, setBranchId] = useState('')
  const [entityType, setEntityType] = useState<AuditEntityType | ''>('')
  const [action, setAction] = useState<AuditAction | ''>('')
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(async () => {
    if (!allowed) return
    setLoading(true); setError(null)
    try {
      setData(await auditApi.list({
        page, size: 25, actorUsername: actor.trim() || undefined, branchId: branchId || undefined,
        entityType: entityType || undefined, action: action || undefined,
        from: from ? new Date(`${from}T00:00:00`).toISOString() : undefined,
        to: to ? new Date(`${to}T23:59:59.999`).toISOString() : undefined
      }))
    } catch (caught) { setError(auditError(caught)) } finally { setLoading(false) }
  }, [allowed, page, actor, branchId, entityType, action, from, to])

  useEffect(() => { void load() }, [load])
  if (!allowed) return <Navigate to="/app" replace />

  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Yönetim</p>
    <div className="title-row"><h1>Denetim Kaydı</h1><RefreshButton onClick={() => void load()} loading={loading} /><InfoTip align="start" text="Önemli iş olaylarının organizasyon kapsamlı, değiştirilemez işlem geçmişi." /></div></div>
    </header>
    <div className="quick-ranges" role="group" aria-label="Hızlı tarih aralığı">
      <span>Hızlı aralık</span>
      {([['Bugün', 0], ['Son 7 gün', 6], ['Son 30 gün', 29]] as const).map(([label, back]) => <button key={label} type="button" className={from === localDate(back) && to === localDate(0) ? 'on' : ''} onClick={() => { setFrom(localDate(back)); setTo(localDate(0)); setPage(0) }}>{label}</button>)}
      <button type="button" className={!from && !to ? 'on' : ''} onClick={() => { setFrom(''); setTo(''); setPage(0) }}>Tümü</button>
    </div>
    <section className="audit-filters form-card">
      <label className="field"><span>Başlangıç</span><input type="date" value={from} onChange={event => { setFrom(event.target.value); setPage(0) }} /></label>
      <label className="field"><span>Bitiş</span><input type="date" value={to} onChange={event => { setTo(event.target.value); setPage(0) }} /></label>
      <label className="field"><span>Kullanıcı</span><input value={actor} onChange={event => { setActor(event.target.value); setPage(0) }} placeholder="Kullanıcı adı" /></label>
      <label className="field"><span>Şube</span><select value={branchId} onChange={event => { setBranchId(event.target.value); setPage(0) }}><option value="">Tümü</option>{currentUser?.accessibleBranches.map(branch => <option key={branch.id} value={branch.id}>{branch.code} · {branch.name}</option>)}</select></label>
      <label className="field"><span>Varlık</span><select value={entityType} onChange={event => { setEntityType(event.target.value as AuditEntityType | ''); setPage(0) }}><option value="">Tümü</option>{entities.map(value => <option key={value} value={value}>{entityLabels[value]}</option>)}</select></label>
      <label className="field"><span>Eylem</span><select value={action} onChange={event => { setAction(event.target.value as AuditAction | ''); setPage(0) }}><option value="">Tümü</option>{actions.map(value => <option key={value} value={value}>{auditActionPresentation(value).label}</option>)}</select></label>
    </section>
    {error && <div className="page-error" role="alert">{error}</div>}
    <section className="table-card table-scroll">{loading && !data ? <div className="loading-state">Denetim kayıtları yükleniyor…</div> : !data?.content.length ? <EmptyState title="Kayıt bulunamadı" description="Seçili filtrelerde denetim olayı yok. Tarih veya işlem filtrelerini değiştirerek yeniden deneyebilirsiniz." /> : <table className="data-table audit-table"><thead><tr><th>Tarih / Saat</th><th>Kullanıcı</th><th>Eylem</th><th>Varlık</th><th>Şube</th><th>Özet</th><th></th></tr></thead><tbody>{data.content.map(event => { const path = sourcePath(event, currentUser?.roles.includes('ORG_ADMIN') ?? false), actionView = auditActionPresentation(event.action); return <tr key={event.id}><td className="audit-time">{formatDateTime(event.occurredAt)}</td><td className="audit-actor">{event.actorUsername ?? 'Sistem'}</td><td><StatusBadge tone={actionView.tone}>{actionView.label}</StatusBadge></td><td className="audit-entity"><strong>{entityLabels[event.entityType] ?? 'İşlem'}</strong><small className="cell-secondary">{auditEntityLabel(event) || 'Etiket kaydedilmemiş'}</small><details className="audit-metadata"><summary>Teknik kimlik</summary><span>{event.entityId}</span></details></td><td>{event.branchCode ? `${event.branchCode} · ${event.branchName}` : 'Organizasyon geneli'}</td><td className="audit-summary">{metadataSummary(event)}</td><td>{path && <Link className="table-link" to={path}>Kaynağı aç</Link>}</td></tr> })}</tbody></table>}</section>
    {data && data.totalPages > 0 && <footer className="pagination"><span>Toplam {data.totalElements} kayıt · Sayfa {data.number + 1}/{data.totalPages}</span><div><button className="secondary-button" disabled={data.first || loading} onClick={() => setPage(value => value - 1)}>Önceki</button><button className="secondary-button" disabled={data.last || loading} onClick={() => setPage(value => value + 1)}>Sonraki</button></div></footer>}
  </div>
}

/** Local calendar date `daysBack` days ago as yyyy-MM-dd, matching what a date input holds. */
function localDate(daysBack: number): string {
  const date = new Date(); date.setDate(date.getDate() - daysBack)
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}
