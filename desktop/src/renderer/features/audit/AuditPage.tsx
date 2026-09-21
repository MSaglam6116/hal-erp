import { RefreshButton } from '../../shared/RefreshButton'
import { InfoTip } from '../../shared/InfoTip'
import { Fragment, useCallback, useEffect, useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { EmptyState } from '../../shared/EmptyState'
import { formatDateTime } from '../../shared/format'
import { StatusBadge } from '../../shared/StatusBadge'
import { KeyFigures } from '../../shared/KeyFigures'
import { usePopover } from '../../shared/usePopover'
import { ExportMenu } from '../../shared/ExportMenu'
import { PrintLetterhead } from '../../shared/PrintLetterhead'
import { localDateString } from '../../shared/dateRanges'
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

function metadataSummary(event: AuditEvent): React.JSX.Element | null {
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
  return null
}

const CSV_MAX_PAGES = 20
const RANGES = [{ label: 'Bugün', back: 0 }, { label: 'Son 7 gün', back: 6 }, { label: 'Son 30 gün', back: 29 }] as const

const verbs: Record<AuditAction, string> = {
  CREATE: 'oluşturuldu', UPDATE: 'güncellendi', COMPLETE: 'tamamlandı', CANCEL: 'iptal edildi', REVERSE: 'ters kayıtla geri alındı',
  ACTIVATE: 'aktifleştirildi', DEACTIVATE: 'pasifleştirildi', ACCESS_UPDATE: 'erişimi güncellendi', PASSWORD_RESET: 'parolası sıfırlandı',
  PASSWORD_CHANGE: 'parolası değiştirildi', RISK_UPDATE: 'risk durumu güncellendi'
}

/** "Bugün 23:11", "Dün 22:31", otherwise the full date: the log is read newest-first, so recency matters most. */
function whenLabel(iso: string): string {
  const date = new Date(iso)
  const time = date.toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' })
  const key = (value: Date): string => `${value.getFullYear()}-${value.getMonth()}-${value.getDate()}`
  const today = new Date(); const yesterday = new Date(); yesterday.setDate(today.getDate() - 1)
  if (key(date) === key(today)) return `Bugün ${time}`
  if (key(date) === key(yesterday)) return `Dün ${time}`
  return formatDateTime(iso)
}

function statusLabel(value: unknown): string {
  const labels: Record<string, string> = { ACTIVE: 'Aktif', REVERSED: 'Tersine Alındı', DRAFT: 'Taslak',
    COMPLETED: 'Tamamlandı', CANCELLED: 'İptal Edildi', OPEN: 'Açık', AWAITING_PAYMENT: 'Ödeme bekliyor', PAYMENT_REPORTED: 'Ödeme bildirildi', APPROVED: 'Onaylandı', REJECTED: 'Reddedildi',NORMAL:'Normal',WARNING:'Uyarı',BLOCKED:'Satış Bloklu' }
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
  const [actorText, setActorText] = useState('')
  const [expanded, setExpanded] = useState<string | null>(null)
  const filterPopover = usePopover()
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
  useEffect(() => {
    if (actorText === actor) return
    const timer = window.setTimeout(() => { setActor(actorText); setPage(0) }, 350)
    return () => window.clearTimeout(timer)
  }, [actorText, actor])
  if (!allowed) return <Navigate to="/app" replace />
  /** Records matching the current filters, newest first; capped so a CSV stays a reasonable size. */
  async function recordsForCsv(): Promise<AuditEvent[]> {
    const rows: AuditEvent[] = []
    for (let pageIndex = 0; pageIndex < CSV_MAX_PAGES; pageIndex++) {
      const result = await auditApi.list({
        page: pageIndex, size: 100, actorUsername: actor.trim() || undefined, branchId: branchId || undefined,
        entityType: entityType || undefined, action: action || undefined,
        from: from ? new Date(`${from}T00:00:00`).toISOString() : undefined,
        to: to ? new Date(`${to}T23:59:59.999`).toISOString() : undefined
      })
      rows.push(...result.content)
      if (result.last) break
    }
    return rows
  }
  const periodLabel = from || to ? `${from || '…'} – ${to || '…'}` : 'Tüm dönem'
  const activeRange = RANGES.find(range => from === localDateString(range.back) && to === localDateString(0))?.label
  const customRange = Boolean(from || to) && !activeRange
  const advancedCount = (customRange ? 1 : 0) + (branchId ? 1 : 0) + (entityType ? 1 : 0) + (action ? 1 : 0)
  const anyFilter = advancedCount > 0 || actor !== '' || Boolean(activeRange)
  function clearAll(): void { setFrom(''); setTo(''); setActor(''); setActorText(''); setBranchId(''); setEntityType(''); setAction(''); setPage(0) }
  const branchName = (id: string): string => { const branch = currentUser?.accessibleBranches.find(item => item.id === id); return branch ? `${branch.code} · ${branch.name}` : 'Şube' }

  return <div className="feature-page audit-page">
    <PrintLetterhead title="Denetim Kaydı" subtitle={`${periodLabel}${actor ? ` · ${actor}` : ''}`} />
    <header className="page-header"><div><p className="eyebrow">Yönetim</p>
      <div className="title-row"><h1>Denetim Kaydı</h1><RefreshButton onClick={() => void load()} loading={loading} /><InfoTip align="start" text="Sistemde kimin, ne zaman, neyi oluşturduğunu, değiştirdiğini veya iptal ettiğini gösteren, silinemeyen işlem geçmişi. Bir kaydın nasıl değiştiğini veya bir işlemi kimin yaptığını öğrenmek için kullanılır." /></div>
      <p>Kim, ne zaman, neyi değiştirdi. Kayıtlar silinemez.</p></div>
      <div className="toolbar-actions"><ExportMenu fileName="denetim-kaydi" landscape csvHint="Filtreye uyan en yeni 2000 kayıt" csvRows={async () => {
        const rows = await recordsForCsv()
        return [['Denetim kaydı', periodLabel], [], ['Zaman', 'Kullanıcı', 'Eylem', 'Varlık', 'Kayıt', 'Şube', 'Kayıt kimliği', 'Ayrıntı'],
          ...rows.map(event => [formatDateTime(event.occurredAt), event.actorUsername ?? 'Sistem', auditActionPresentation(event.action).label, entityLabels[event.entityType] ?? event.entityType, auditEntityLabel(event), event.branchCode ? `${event.branchCode} · ${event.branchName}` : 'Organizasyon geneli', event.entityId, JSON.stringify(event.metadata)])]
      }} /></div></header>

    {data && <KeyFigures items={[
      { label: 'Toplam kayıt', value: String(data.totalElements), emphasis: true },
      { label: 'Son işlem', value: data.content[0] ? whenLabel(data.content[0].occurredAt) : '—' },
      { label: 'Son işlemi yapan', value: data.content[0] ? (data.content[0].actorUsername ?? 'Sistem') : '—' }
    ]} />}

    <div className="list-filters">
      <label className="receipt-search"><span className="sr-only">Kullanıcı ara</span>
        <input type="search" value={actorText} maxLength={100} placeholder="Kullanıcı adı ara" onChange={event => setActorText(event.target.value)} /></label>
      <div className="topbar-menu" ref={filterPopover.ref}>
        <button type="button" className={`filter-button${advancedCount > 0 ? ' active' : ''}`} aria-haspopup="dialog" aria-expanded={filterPopover.open} aria-controls="audit-filter-panel" onClick={() => filterPopover.setOpen(value => !value)}>
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M4 5h16l-6 8v5l-4 2v-7L4 5Z" /></svg>
          Filtre{advancedCount > 0 && <span className="filter-count" aria-label={`${advancedCount} filtre etkin`}>{advancedCount}</span>}
        </button>
        {filterPopover.open && <div className="menu-panel filter-panel" id="audit-filter-panel" role="dialog" aria-label="Filtreler">
          <p className="menu-caption">Hızlı seçim</p>
          <div className="filter-chip-row">
            {RANGES.map(range => <button key={range.label} type="button" className={`filter-chip${activeRange === range.label ? ' on' : ''}`} aria-pressed={activeRange === range.label} onClick={() => { setFrom(localDateString(range.back)); setTo(localDateString(0)); setPage(0) }}>{range.label}</button>)}
            <button type="button" className={`filter-chip${!from && !to ? ' on' : ''}`} aria-pressed={!from && !to} onClick={() => { setFrom(''); setTo(''); setPage(0) }}>Tüm dönem</button>
          </div>
          <p className="menu-caption">Ya da tarih aralığı</p>
          <div className="filter-date-row">
            <label>Başlangıç<input type="date" value={from} max={to || undefined} onChange={event => { setFrom(event.target.value); setPage(0) }} /></label>
            <label>Bitiş<input type="date" value={to} min={from || undefined} onChange={event => { setTo(event.target.value); setPage(0) }} /></label>
          </div>
          <p className="menu-caption">Şube</p>
          <select value={branchId} aria-label="Şube" onChange={event => { setBranchId(event.target.value); setPage(0) }}><option value="">Tüm şubeler</option>{currentUser?.accessibleBranches.map(branch => <option key={branch.id} value={branch.id}>{branch.code} · {branch.name}</option>)}</select>
          <p className="menu-caption">Neyi (varlık türü)</p>
          <select value={entityType} aria-label="Varlık türü" onChange={event => { setEntityType(event.target.value as AuditEntityType | ''); setPage(0) }}><option value="">Tümü</option>{entities.map(value => <option key={value} value={value}>{entityLabels[value]}</option>)}</select>
          <p className="menu-caption">Ne yapıldı (eylem)</p>
          <select value={action} aria-label="Eylem" onChange={event => { setAction(event.target.value as AuditAction | ''); setPage(0) }}><option value="">Tümü</option>{actions.map(value => <option key={value} value={value}>{auditActionPresentation(value).label}</option>)}</select>
          <div className="filter-panel-footer">
            <button type="button" className="link-button" disabled={advancedCount === 0} onClick={() => { setFrom(''); setTo(''); setBranchId(''); setEntityType(''); setAction(''); setPage(0) }}>Filtreleri temizle</button>
            <button type="button" className="secondary-button" onClick={() => filterPopover.setOpen(false)}>Tamam</button>
          </div>
        </div>}
      </div>
      {anyFilter && <button type="button" className="link-button" onClick={clearAll}>Tümünü temizle</button>}
    </div>
    <div className="active-filters" aria-label="Etkin filtreler">
      <span className="active-chip period-chip">Dönem: {activeRange ?? (from || to ? `${from || '…'} – ${to || '…'}` : 'Tüm dönem')}</span>
      {customRange && <span className="active-chip">{from || '…'} – {to || '…'}<button type="button" aria-label="Tarih filtresini kaldır" onClick={() => { setFrom(''); setTo(''); setPage(0) }}>×</button></span>}
      {branchId && <span className="active-chip">{branchName(branchId)}<button type="button" aria-label="Şube filtresini kaldır" onClick={() => { setBranchId(''); setPage(0) }}>×</button></span>}
      {entityType && <span className="active-chip">{entityLabels[entityType]}<button type="button" aria-label="Varlık filtresini kaldır" onClick={() => { setEntityType(''); setPage(0) }}>×</button></span>}
      {action && <span className="active-chip">{auditActionPresentation(action).label}<button type="button" aria-label="Eylem filtresini kaldır" onClick={() => { setAction(''); setPage(0) }}>×</button></span>}
    </div>

    {error && <div className="page-error" role="alert">{error}</div>}
    <section className="table-card table-scroll">{loading && !data ? <div className="loading-state">Denetim kayıtları yükleniyor…</div> : !data?.content.length ? <EmptyState title="Kayıt bulunamadı" description="Seçili filtrelerde denetim olayı yok. Tarih veya işlem filtrelerini değiştirerek yeniden deneyebilirsiniz." /> : <table className="data-table audit-table"><thead><tr><th>Zaman</th><th>Kullanıcı</th><th>Ne yapıldı</th><th aria-label="Ayrıntı"></th></tr></thead><tbody>{data.content.map(event => {
      const path = sourcePath(event, currentUser?.roles.includes('ORG_ADMIN') ?? false)
      const view = auditActionPresentation(event.action)
      const label = auditEntityLabel(event)
      const subject = `${entityLabels[event.entityType] ?? 'Kayıt'}${label ? ` ${label}` : ''}`
      const line = metadataSummary(event)
      const open = expanded === event.id
      const details = Object.entries(event.metadata).filter(([, value]) => value !== null && value !== '')
      return <Fragment key={event.id}>
        <tr className={open ? 'audit-open' : undefined}>
          <td className="audit-time" title={formatDateTime(event.occurredAt)}>{whenLabel(event.occurredAt)}</td>
          <td className="audit-actor">{event.actorUsername ?? 'Sistem'}</td>
          <td className="audit-what">
            <div className="audit-sentence">{path ? <Link className="table-link" to={path}>{subject}</Link> : <strong>{subject}</strong>} {verbs[event.action]}<StatusBadge tone={view.tone}>{view.label}</StatusBadge></div>
            {(line || event.branchCode) && <div className="audit-detail-line">{line}{event.branchCode && <span className="audit-branch-tag">{event.branchCode} · {event.branchName}</span>}</div>}
          </td>
          <td className="audit-toggle"><button type="button" className="row-icon" aria-expanded={open} aria-label={open ? 'Teknik ayrıntıyı gizle' : 'Teknik ayrıntıyı göster'} onClick={() => setExpanded(open ? null : event.id)}>{open ? '⌄' : '›'}</button></td>
        </tr>
        {open && <tr className="audit-expanded"><td colSpan={4}><dl className="audit-tech">
          <div><dt>Kayıt kimliği</dt><dd>{event.entityId}</dd></div>
          <div><dt>Şube</dt><dd>{event.branchCode ? `${event.branchCode} · ${event.branchName}` : 'Organizasyon geneli'}</dd></div>
          <div><dt>Tam zaman</dt><dd>{formatDateTime(event.occurredAt)}</dd></div>
          {details.map(([key, value]) => <div key={key}><dt>{key}</dt><dd>{Array.isArray(value) ? value.join(', ') : String(value)}</dd></div>)}
        </dl></td></tr>}
      </Fragment>
    })}</tbody></table>}</section>
    {data && data.totalPages > 0 && <footer className="pagination"><span>Toplam {data.totalElements} kayıt · Sayfa {data.number + 1}/{data.totalPages}</span><div><button className="secondary-button" disabled={data.first || loading} onClick={() => setPage(value => value - 1)}>Önceki</button><button className="secondary-button" disabled={data.last || loading} onClick={() => setPage(value => value + 1)}>Sonraki</button></div></footer>}
  </div>
}
