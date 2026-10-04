import { useEffect, useMemo, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { EmptyState } from '../../shared/EmptyState'
import { ExportMenu } from '../../shared/ExportMenu'
import { InfoTip } from '../../shared/InfoTip'
import { KeyFigures } from '../../shared/KeyFigures'
import { PasswordInput } from '../../shared/PasswordInput'
import { useNotify } from '../../shared/notifications'
import { formatDateTime } from '../../shared/format'
import { identityKey, RouteIdentityGuard } from '../definitions/routeIdentity'
import { hksApi } from './api'
import type { HksAccount, HksQueryResult, HksQueryType, HksReferenceSync } from './types'

const referenceDatasets = ['BILDIRIM_TURLERI', 'SIFATLAR', 'BELGE_TIPLERI', 'ULKELER', 'ILLER', 'ILCELER',
  'BELDELER', 'ISLETME_TURLERI', 'MALIN_NITELIKLERI', 'URETIM_SEKILLERI', 'URUN_BIRIMLERI', 'URUNLER',
  'URUN_CINSLERI', 'URUN_MIKTAR_BIRIMLERI'] as const
const queryTypes: { value: HksQueryType; label: string }[] = [
  { value: 'REGISTERED_PERSON', label: 'Kayıtlı kişi sorgusu' },
  { value: 'REFERENCE_KUNYES', label: 'Referans künye' },
  { value: 'INCOMING_NOTIFICATIONS', label: 'Gelen bildirimler' },
  { value: 'OUTGOING_NOTIFICATIONS', label: 'Yapılan bildirimler' },
  { value: 'BULK_KUNYE', label: 'Toplu künye' },
  { value: 'NOTIFICATION_LABEL', label: 'Bildirim etiketi' }
]
const modeLabel = { READ_ONLY: 'Salt-okuma', READ_WRITE: 'Okuma/yazma yapılandırılmış' } as const
const healthLabel = { NOT_CHECKED: 'Kontrol edilmedi', HEALTHY: 'Sağlıklı', UNHEALTHY: 'Sorunlu' } as const
interface VerifiedQueryResult { key: string; accountId: string; queryType: HksQueryType; result: HksQueryResult }
interface VerifiedSyncResult { key: string; accountId: string; dataset: string; parentId: string; result: HksReferenceSync }

export function HksReadOnlyPage(): React.JSX.Element {
  const notify = useNotify()
  const [accounts, setAccounts] = useState<HksAccount[]>([])
  const [selectedId, setSelectedId] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [showCreate, setShowCreate] = useState(false)
  const [showRotate, setShowRotate] = useState(false)
  const [showForceReadOnly, setShowForceReadOnly] = useState(false)
  const [label, setLabel] = useState(''), [profile, setProfile] = useState('')
  const [username, setUsername] = useState(''), [password, setPassword] = useState(''), [servicePassword, setServicePassword] = useState('')
  const [dataset, setDataset] = useState<(typeof referenceDatasets)[number]>('BILDIRIM_TURLERI')
  const [parentId, setParentId] = useState(''), [syncResult, setSyncResult] = useState<VerifiedSyncResult | null>(null)
  const [syncBusy, setSyncBusy] = useState(false)
  const [queryType, setQueryType] = useState<HksQueryType>('REGISTERED_PERSON')
  const [identifier, setIdentifier] = useState(''), [from, setFrom] = useState(''), [to, setTo] = useState('')
  const [plate, setPlate] = useState(''), [documentNo, setDocumentNo] = useState(''), [queryDate, setQueryDate] = useState('')
  const [queryResult, setQueryResult] = useState<VerifiedQueryResult | null>(null)
  const [queryBusy, setQueryBusy] = useState(false)
  const selected = useMemo(() => accounts.find(row => row.id === selectedId) ?? null, [accounts, selectedId])
  const queryIdentity = useRef(new RouteIdentityGuard())
  const syncIdentity = useRef(new RouteIdentityGuard())
  const syncKey = identityKey(selectedId, dataset, parentId)
  const queryKey = identityKey(selectedId, queryType, identifier, from, to, plate, documentNo, queryDate)
  syncIdentity.current.routeTo(syncKey)
  queryIdentity.current.routeTo(queryKey)
  const verifiedSync = syncResult?.key === syncKey && syncResult.accountId === selectedId ? syncResult : null
  const verifiedQuery = queryResult?.key === queryKey && queryResult.accountId === selectedId ? queryResult : null

  useEffect(() => { setSyncResult(null); setSyncBusy(false) }, [syncKey])
  useEffect(() => { setQueryResult(null); setQueryBusy(false) }, [queryKey])

  async function load(): Promise<void> {
    try {
      const rows = await hksApi.accounts()
      setAccounts(rows); setSelectedId(value => rows.some(row => row.id === value) ? value : (rows[0]?.id ?? ''))
    } catch (caught) { setError(message(caught)) }
  }
  useEffect(() => { void load() }, [])

  async function action(work: () => Promise<HksAccount>, success: string): Promise<void> {
    setBusy(true); setError('')
    try { const saved = await work(); setAccounts(rows => rows.map(row => row.id === saved.id ? saved : row)); notify.success(success) }
    catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }
  function clearSecrets(): void { setUsername(''); setPassword(''); setServicePassword('') }
  async function create(): Promise<void> {
    setBusy(true); setError('')
    try {
      const saved = await hksApi.createAccount(label.trim(), profile.trim() || null, { username, password, servicePassword })
      clearSecrets(); setLabel(''); setProfile(''); setShowCreate(false); await load(); setSelectedId(saved.id)
      notify.success('HKS hesabı salt-okuma ve devre dışı olarak oluşturuldu.')
    } catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }
  async function rotate(): Promise<void> {
    if (!selected) return
    await action(() => hksApi.rotateCredentials(selected.id, { username, password, servicePassword }), 'Kimlik bilgileri güvenli biçimde güncellendi.')
    clearSecrets(); setShowRotate(false)
  }
  async function forceReadOnly(): Promise<void> {
    if (!selected) return
    await action(() => hksApi.forceReadOnly(selected.id), 'Hesap salt-okuma moduna alındı.')
    setShowForceReadOnly(false)
  }
  async function sync(): Promise<void> {
    if (!selected) return
    const accountId = selected.id, capturedDataset = dataset, capturedParentId = parentId, capturedKey = syncKey
    const request = syncIdentity.current.request(capturedKey)
    setSyncBusy(true); setError(''); setSyncResult(null)
    try {
      const criteria: Record<string, string> = {}
      if (capturedDataset === 'ILCELER') criteria.IlId = capturedParentId
      if (capturedDataset === 'BELDELER') criteria.IlceId = capturedParentId
      if (capturedDataset === 'URUN_CINSLERI') criteria.UrunId = capturedParentId
      const result = await hksApi.sync(accountId, capturedDataset, criteria)
      if (request.isCurrent()) {
        setSyncResult({ key: capturedKey, accountId, dataset: capturedDataset, parentId: capturedParentId, result })
        notify.success('Referans yenileme tamamlandı.')
      }
    } catch (caught) { if (request.isCurrent()) setError(message(caught)) }
    finally { if (request.isCurrent()) setSyncBusy(false) }
  }
  async function query(): Promise<void> {
    if (!selected) return
    const accountId = selected.id, capturedType = queryType, capturedKey = queryKey
    const criteria = queryCriteria(capturedType, { identifier, from, to, plate, documentNo, queryDate })
    const request = queryIdentity.current.request(capturedKey)
    setQueryBusy(true); setError(''); setQueryResult(null)
    try {
      const result = await hksApi.query(accountId, capturedType, criteria)
      if (request.isCurrent()) setQueryResult({ key: capturedKey, accountId, queryType: capturedType, result })
    } catch (caught) { if (request.isCurrent()) setError(message(caught)) }
    finally { if (request.isCurrent()) setQueryBusy(false) }
  }

  return <div className="feature-page hks-page">
    <header className="page-header">
      <div><p className="eyebrow">Tanımlar · HKS</p><div className="title-row"><h1>HKS Ayarları ve Salt-Okuma Sorguları</h1><span className="hks-mode-flag" title="Bu ekran HKS'de hiçbir değişiklik yapmaz">SALT-OKUMA</span><InfoTip align="start" text="Bu ekrandaki referans ve sorgu işlemleri HKS'de değişiklik yapmaz; stok veya finans kaydı oluşturmaz. Gerçek gönderim ayrı bir bildirim kuyruğundan, çoklu güvenlik kapısıyla yapılır." /></div></div>
      <div className="toolbar-actions"><Link className="secondary-link" to="/app/definitions/hks-notifications">Bildirim Kuyruğu</Link><button className="primary-button compact" onClick={() => setShowCreate(true)}>Yeni HKS Hesabı</button></div>
    </header>
    {error && <div className="page-error" role="alert">{error}</div>}

    {accounts.length === 0 ? <EmptyState title="Henüz HKS hesabı yok" description="Müşteriden HKS kullanıcı bilgileri geldiğinde ilk hesabı burada oluşturun." action={<button className="primary-button compact" onClick={() => setShowCreate(true)}>Yeni HKS Hesabı</button>} /> : <>
      <section className="form-card hks-account-panel">
        <label className="field hks-account-select">HKS hesabı<select value={selectedId} onChange={event => { setSelectedId(event.target.value); setSyncResult(null); setQueryResult(null) }}>{accounts.map(row => <option key={row.id} value={row.id}>{row.label}</option>)}</select></label>
        {selected && <>
          <KeyFigures items={[
            { label: 'Mod', value: modeLabel[selected.accountMode] },
            { label: 'Durum', value: selected.enabled ? 'Etkin' : 'Devre dışı', emphasis: selected.enabled },
            { label: 'Bağlantı', value: healthLabel[selected.healthStatus] },
            { label: 'Kimlik sürümü', value: String(selected.credentialVersion) }
          ]} />
          <div className="toolbar-actions hks-account-actions">
            {selected.accountMode !== 'READ_ONLY' && <button className="secondary-button" disabled={busy} onClick={() => setShowForceReadOnly(true)}>Salt-okumaya al</button>}
            <button className="secondary-button" disabled={busy} onClick={() => void action(() => hksApi.setEnabled(selected.id, !selected.enabled), selected.enabled ? 'Hesap devre dışı bırakıldı.' : 'Hesap etkinleştirildi.')}>{selected.enabled ? 'Devre Dışı Bırak' : 'Etkinleştir'}</button>
            <button className="secondary-button" disabled={busy || !selected.enabled} onClick={() => void action(async () => { await hksApi.health(selected.id); return (await hksApi.accounts()).find(row => row.id === selected.id) ?? selected }, 'Bağlantı kontrolü tamamlandı.')}>Bağlantıyı Kontrol Et</button>
            <button className="secondary-button" onClick={() => setShowRotate(true)}>Kimlik Bilgilerini Güncelle</button>
          </div>
        </>}
      </section>

      {selected && <>
        <details className="sub-collapse hks-collapse">
          <summary><span>Referans önbelleği</span><small>{verifiedSync ? `Durum: ${verifiedSync.result.status} · ${verifiedSync.result.entries.length} kayıt` : 'Henüz yenilenmedi'}</small></summary>
          <div className="sub-collapse-body">
            <div className="form-grid">
              <label className="field">Veri kümesi<select value={dataset} onChange={event => setDataset(event.target.value as typeof dataset)}>{referenceDatasets.map(value => <option key={value}>{value}</option>)}</select></label>
              {(['ILCELER', 'BELDELER', 'URUN_CINSLERI'] as string[]).includes(dataset) && <label className="field">Üst HKS kimliği<input value={parentId} onChange={event => setParentId(event.target.value)} /></label>}
            </div>
            <button className="primary-button compact" disabled={busy || syncBusy || !selected.enabled} onClick={() => void sync()}>Seçili Referansı Yenile</button>
            {verifiedSync && <p className="muted">Son başarılı: {verifiedSync.result.lastSuccessfulSyncAt ? formatDateTime(verifiedSync.result.lastSuccessfulSyncAt) : 'Henüz yok'}</p>}
          </div>
        </details>

        <details className="sub-collapse hks-collapse" open>
          <summary><span>Salt-okuma sorgusu</span><small>{verifiedQuery ? `${verifiedQuery.result.rows.length} sonuç` : ''}</small></summary>
          <div className="sub-collapse-body">
            <div className="form-grid">
              <label className="field">Sorgu<select value={queryType} onChange={event => setQueryType(event.target.value as HksQueryType)}>{queryTypes.map(row => <option key={row.value} value={row.value}>{row.label}</option>)}</select></label>
              <label className="field">Künye / kişi kimliği<input value={identifier} onChange={event => setIdentifier(event.target.value)} autoComplete="off" /></label>
              <label className="field">Başlangıç<input type="datetime-local" value={from} onChange={event => setFrom(event.target.value)} /></label>
              <label className="field">Bitiş<input type="datetime-local" value={to} onChange={event => setTo(event.target.value)} /></label>
              <label className="field">Bildirim tarihi<input type="datetime-local" value={queryDate} onChange={event => setQueryDate(event.target.value)} /></label>
              <label className="field">Araç plakası<input value={plate} onChange={event => setPlate(event.target.value)} /></label>
              <label className="field">Belge no<input value={documentNo} onChange={event => setDocumentNo(event.target.value)} /></label>
            </div>
            <div className="toolbar-actions">
              <button className="primary-button compact" disabled={busy || queryBusy || !selected.enabled} onClick={() => void query()}>Salt-Okuma Sorgusunu Çalıştır</button>
              {verifiedQuery && verifiedQuery.result.rows.length > 0 && <ExportMenu csvOnly fileName={`hks-sorgu-${verifiedQuery.queryType.toLowerCase()}`} csvHint="Görüntülenen sonuçlar" csvRows={() => queryResultRows(verifiedQuery.result)} />}
            </div>
            {verifiedQuery && <QueryTable result={verifiedQuery.result} />}
          </div>
        </details>
      </>}
    </>}

    {showCreate && <ConfirmDialog title="Yeni HKS hesabı" confirmLabel="Güvenli Kaydet" busy={busy} onClose={() => { clearSecrets(); setLabel(''); setProfile(''); setShowCreate(false) }} onConfirm={() => void create()}>
      {error && <div className="page-error" role="alert">{error}</div>}
      <SecretFields label={label} setLabel={setLabel} profile={profile} setProfile={setProfile} username={username} setUsername={setUsername} password={password} setPassword={setPassword} servicePassword={servicePassword} setServicePassword={setServicePassword} />
    </ConfirmDialog>}
    {showRotate && selected && <ConfirmDialog title={`${selected.label} · kimlik bilgilerini güncelle`} confirmLabel="Güvenli Kaydet" busy={busy} onClose={() => { clearSecrets(); setShowRotate(false) }} onConfirm={() => void rotate()}>
      {error && <div className="page-error" role="alert">{error}</div>}
      <SecretFields username={username} setUsername={setUsername} password={password} setPassword={setPassword} servicePassword={servicePassword} setServicePassword={setServicePassword} />
    </ConfirmDialog>}
    {showForceReadOnly && selected && <ConfirmDialog title="Hesap salt-okumaya alınsın mı?" confirmLabel="Salt-Okumaya Al" busy={busy} onClose={() => setShowForceReadOnly(false)} onConfirm={() => void forceReadOnly()}>
      <p><strong>{selected.label}</strong> artık HKS'ye yazamayacak; bekleyen bildirim gönderimleri devam etmez.</p>
    </ConfirmDialog>}
  </div>
}

function SecretFields(props: { label?: string; setLabel?: (v: string) => void; profile?: string; setProfile?: (v: string) => void
  username: string; setUsername: (v: string) => void; password: string; setPassword: (v: string) => void
  servicePassword: string; setServicePassword: (v: string) => void }): React.JSX.Element {
  return <div className="form-grid">
    {props.setLabel && <label className="field">Etiket<input required value={props.label} onChange={event => props.setLabel?.(event.target.value)} /></label>}
    {props.setProfile && <label className="field">Ortam notu<input value={props.profile} onChange={event => props.setProfile?.(event.target.value)} /></label>}
    <label className="field">Kullanıcı adı<input required autoComplete="off" value={props.username} onChange={event => props.setUsername(event.target.value)} /></label>
    <label className="field">Parola<PasswordInput required autoComplete="new-password" value={props.password} onChange={event => props.setPassword(event.target.value)} /></label>
    <label className="field">Servis parolası<PasswordInput required autoComplete="new-password" value={props.servicePassword} onChange={event => props.setServicePassword(event.target.value)} /></label>
    <p className="field-hint hks-secret-hint">Kaydedilen kullanıcı adı ve parolalar bu ekrana geri gönderilmez; sunucuda şifrelenmiş saklanır.</p>
  </div>
}
function QueryTable({ result }: { result: HksQueryResult }): React.JSX.Element {
  const columns = Array.from(new Set(result.rows.flatMap(row => Object.keys(row.values))))
  return <div className="table-card table-scroll hks-query-result">
    {result.truncated && <p className="page-warning">Sonuç sayısı güvenlik sınırında kesildi; daha dar bir aralık deneyin.</p>}
    {result.rows.length === 0 ? <EmptyState compact title="Sonuç bulunamadı" /> : <table className="data-table"><thead><tr>{columns.map(column => <th key={column}>{column}</th>)}</tr></thead>
      <tbody>{result.rows.map((row, index) => <tr key={`${row.externalIdentity ?? 'row'}-${index}`}>{columns.map(column => <td key={column}>{row.values[column]?.presence === 'NIL' ? '—' : row.values[column]?.lexicalValue ?? '—'}</td>)}</tr>)}</tbody>
    </table>}
  </div>
}
function queryResultRows(result: HksQueryResult): Array<Array<string | number | null>> {
  const columns = Array.from(new Set(result.rows.flatMap(row => Object.keys(row.values))))
  return [columns, ...result.rows.map(row => columns.map(column => row.values[column]?.presence === 'NIL' ? '—' : row.values[column]?.lexicalValue ?? '—'))]
}
function queryCriteria(type: HksQueryType, values: { identifier: string; from: string; to: string; plate: string; documentNo: string; queryDate: string }): Record<string, string> {
  const criteria: Record<string, string> = {}
  if (type === 'REGISTERED_PERSON') criteria.TcKimlikVergiNolar = values.identifier
  if (type === 'REFERENCE_KUNYES' && values.identifier) criteria.KunyeNo = values.identifier
  if (['REFERENCE_KUNYES', 'INCOMING_NOTIFICATIONS', 'OUTGOING_NOTIFICATIONS'].includes(type)) {
    if (values.from) criteria.BaslangicTarihi = values.from
    if (values.to) criteria.BitisTarihi = values.to
  }
  if (['BULK_KUNYE', 'NOTIFICATION_LABEL'].includes(type)) {
    if (values.queryDate) criteria.BildirimTarihi = values.queryDate
    if (values.plate) criteria.AracPlakaNo = values.plate
    if (values.documentNo) criteria.BelgeNo = values.documentNo
  }
  return criteria
}
function message(error: unknown): string { return error instanceof ApiClientError ? error.details.message : 'İşlem tamamlanamadı.' }
