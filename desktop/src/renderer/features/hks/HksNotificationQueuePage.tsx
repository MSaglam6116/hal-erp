import { useEffect, useMemo, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { EmptyState } from '../../shared/EmptyState'
import { InfoTip } from '../../shared/InfoTip'
import { KeyFigures } from '../../shared/KeyFigures'
import { PasswordInput } from '../../shared/PasswordInput'
import { StatusBadge, type StatusTone } from '../../shared/StatusBadge'
import { useNotify } from '../../shared/notifications'
import { formatDateTime } from '../../shared/format'
import { RouteIdentityGuard } from '../definitions/routeIdentity'
import { hksApi } from './api'
import type { HksAccount, HksNotification, HksNotificationStatus, HksSubmissionAttempt, HksWriteRuntimeStatus } from './types'

const statusLabel: Record<HksNotificationStatus, string> = {
  DRAFT: 'Taslak', READY: 'Gönderime hazır', SENDING: 'Gönderiliyor', RETRY_WAIT: 'Yeniden deneme bekliyor',
  CONFIRMED: 'Onaylandı', FAILED_FINAL: 'Kalıcı olarak başarısız', UNKNOWN_OUTCOME: 'Sonuç belirsiz',
  REQUIRES_REVIEW: 'İnceleme gerekli', CANCELLED_BEFORE_SEND: 'Gönderilmeden iptal edildi'
}
const statusTone: Record<HksNotificationStatus, StatusTone> = {
  DRAFT: 'draft', READY: 'approved', SENDING: 'pending', RETRY_WAIT: 'pending', CONFIRMED: 'completed',
  FAILED_FINAL: 'danger', UNKNOWN_OUTCOME: 'warning', REQUIRES_REVIEW: 'warning', CANCELLED_BEFORE_SEND: 'cancelled'
}

/** Command metadata only. No payload editor and no direct SOAP dispatch control. */
export function HksNotificationQueuePage(): React.JSX.Element {
  const notify = useNotify()
  const [accounts, setAccounts] = useState<HksAccount[]>([])
  const [commands, setCommands] = useState<HksNotification[]>([])
  const [runtime, setRuntime] = useState<HksWriteRuntimeStatus | null>(null)
  const [accountFilter, setAccountFilter] = useState('')
  const [statusFilter, setStatusFilter] = useState('')
  const [selectedId, setSelectedId] = useState('')
  const [attempts, setAttempts] = useState<HksSubmissionAttempt[]>([])
  const [attemptsOwnerId, setAttemptsOwnerId] = useState('')
  const [attemptsLoading, setAttemptsLoading] = useState(false)
  const [reason, setReason] = useState('')
  const [loading, setLoading] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [modeTarget, setModeTarget] = useState<HksAccount | null>(null)
  const [modePassword, setModePassword] = useState('')
  const attemptIdentity = useRef(new RouteIdentityGuard())
  attemptIdentity.current.routeTo(selectedId)
  const selected = useMemo(() => commands.find(command => command.id === selectedId) ?? null, [commands, selectedId])
  const selectedAccount = useMemo(() => accounts.find(account => account.id === selected?.accountId) ?? null, [accounts, selected])
  const lastAttempt = attemptsOwnerId === selectedId ? attempts.at(-1) : undefined
  const visible = useMemo(() => commands.filter(command =>
    (!accountFilter || command.accountId === accountFilter) && (!statusFilter || command.status === statusFilter)), [commands, accountFilter, statusFilter])

  async function load(): Promise<void> {
    setLoading(true)
    try {
      const [accountRows, commandRows, status] = await Promise.all([hksApi.accounts(), hksApi.notifications(), hksApi.writeRuntimeStatus()])
      setAccounts(accountRows); setCommands(commandRows); setRuntime(status)
      setSelectedId(value => commandRows.some(row => row.id === value) ? value : (commandRows[0]?.id ?? ''))
    } catch (caught) { setError(message(caught)) }
    finally { setLoading(false) }
  }
  useEffect(() => { void load() }, [])
  useEffect(() => {
    setAttempts([]); setAttemptsOwnerId(''); setReason('')
    if (!selectedId) { setAttemptsLoading(false); return }
    const request = attemptIdentity.current.request(selectedId)
    setAttemptsLoading(true)
    void hksApi.notificationAttempts(selectedId).then(rows => {
      if (request.isCurrent()) { setAttempts(rows); setAttemptsOwnerId(selectedId) }
    }).catch(caught => { if (request.isCurrent()) setError(message(caught)) })
      .finally(() => { if (request.isCurrent()) setAttemptsLoading(false) })
    return () => request.cancel()
  }, [selectedId])

  async function action(work: () => Promise<unknown>, success: string): Promise<void> {
    const targetId = selectedId
    setBusy(true); setError('')
    try {
      await work(); await load()
      if (targetId && attemptIdentity.current.matches(targetId, targetId)) {
        const rows = await hksApi.notificationAttempts(targetId)
        if (attemptIdentity.current.matches(targetId, targetId)) { setAttempts(rows); setAttemptsOwnerId(targetId) }
      }
      setReason(''); notify.success(success)
    } catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }
  async function confirmModeChange(): Promise<void> {
    if (!modeTarget) return
    setBusy(true); setError('')
    try {
      await hksApi.setAccountMode(modeTarget.id, 'READ_WRITE', modePassword)
      setModeTarget(null); setModePassword(''); await load()
      notify.success(`${modeTarget.label} READ_WRITE olarak yapılandırıldı.`)
    } catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }

  return <div className="feature-page hks-page">
    <header className="page-header">
      <div><p className="eyebrow">Tanımlar · HKS</p><div className="title-row"><h1>HKS Bildirim Kuyruğu</h1><InfoTip align="start" text="Bu ekran HKS komutlarının yerel durumunu gösterir; işlemler doğrudan SOAP çağrısı yapmaz. Gerçek gönderim yalnız etkin hesap, READ_WRITE modu, dağıtım anahtarı ve çalışan zamanlayıcı birlikte açıkken arka planda gerçekleşir." /></div></div>
      <Link className="secondary-link" to="/app/definitions/hks">HKS Ayarları ve Sorgular</Link>
    </header>
    {error && <div className="page-error" role="alert">{error}</div>}

    {runtime && <KeyFigures items={[
      { label: 'Dağıtım anahtarı', value: runtime.dispatchEnabled ? 'Açık' : 'Kapalı', emphasis: runtime.dispatchEnabled },
      { label: 'Zamanlayıcı', value: runtime.schedulingEnabled ? 'Açık' : 'Kapalı', emphasis: runtime.schedulingEnabled },
      { label: 'Toplam komut', value: String(commands.length) },
      { label: 'İnceleme bekleyen', value: String(commands.filter(command => ['REQUIRES_REVIEW', 'UNKNOWN_OUTCOME'].includes(command.status)).length) }
    ]} />}

    <section className="form-card">
      <div className="section-heading"><div><h2>Hesap yazma yetkisi<InfoTip align="start" text="Bir hesabı READ_WRITE yapmak, o hesabı gönderime yerel olarak uygun hale getirir. Gerçek bildirim gönderimi için yukarıdaki Dağıtım anahtarı ve Zamanlayıcı'nın da ayrıca açık olması gerekir." /></h2></div></div>
      {accounts.length === 0 ? <EmptyState compact title="Henüz HKS hesabı yok" /> : accounts.map(account => <div key={account.id} className="hks-account-row">
        <strong>{account.label}</strong><span className="muted">{account.enabled ? 'Etkin' : 'Devre dışı'}</span>
        <StatusBadge tone={account.accountMode === 'READ_WRITE' ? 'warning' : 'inactive'}>{account.accountMode === 'READ_WRITE' ? 'READ_WRITE' : 'READ_ONLY'}</StatusBadge>
        {account.accountMode === 'READ_ONLY'
          ? <button className="secondary-button" disabled={busy} onClick={() => { setModeTarget(account); setModePassword('') }}>READ_WRITE yap</button>
          : <button className="secondary-button" disabled={busy} onClick={() => void action(() => hksApi.setAccountMode(account.id, 'READ_ONLY'), `${account.label} salt-okuma moduna alındı.`)}>READ_ONLY yap</button>}
      </div>)}
    </section>

    <section className="table-card table-scroll">
      <div className="section-heading"><div><h2>Yerel bildirim komutları</h2></div>
        <div className="toolbar-actions">
          <label className="compact-filter">Hesap<select value={accountFilter} onChange={event => setAccountFilter(event.target.value)}><option value="">Tümü</option>{accounts.map(account => <option key={account.id} value={account.id}>{account.label}</option>)}</select></label>
          <label className="compact-filter">Durum<select value={statusFilter} onChange={event => setStatusFilter(event.target.value)}><option value="">Tümü</option>{Object.entries(statusLabel).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
        </div>
      </div>
      {loading ? <div className="loading-state">Kuyruk yükleniyor…</div> : visible.length === 0 ? <EmptyState title="Komut bulunamadı" description={commands.length ? 'Filtrelerle eşleşen komut yok.' : 'Henüz HKS bildirim komutu yok.'} /> :
        <table className="data-table"><thead><tr><th>Oluşturulma</th><th>Kaynak</th><th>Hesap</th><th>Durum</th><th className="numeric-cell">Deneme</th><th>Künye</th></tr></thead>
          <tbody>{visible.map(command => <tr key={command.id} tabIndex={0} className={`clickable-row${command.id === selectedId ? ' selected-row' : ''}`} onClick={() => setSelectedId(command.id)} aria-selected={command.id === selectedId}>
            <td>{formatDateTime(command.createdAt)}</td><td>{command.sourceType} · {command.sourceId.slice(0, 8)}</td>
            <td>{accounts.find(account => account.id === command.accountId)?.label ?? '—'}</td>
            <td><StatusBadge tone={statusTone[command.status]}>{statusLabel[command.status]}</StatusBadge></td>
            <td className="numeric-cell">{command.attemptCount}</td><td>{command.returnedKunyeNo ?? '—'}</td>
          </tr>)}</tbody></table>}
    </section>

    {selected && <section className="form-card">
      <div className="section-heading"><div><h2>Komut inceleme</h2><p>Hesap: {selectedAccount?.label ?? '—'} · Son hata: {selected.lastErrorCategory ?? '—'}</p></div><StatusBadge tone={statusTone[selected.status]}>{statusLabel[selected.status]}</StatusBadge></div>
      {['UNKNOWN_OUTCOME', 'REQUIRES_REVIEW'].includes(selected.status) && <div className="page-error" role="alert">Uzak sonuç belirsiz veya inceleme gerektiriyor. Kör yeniden gönderim yasaktır.</div>}
      <div className="toolbar-actions">
        {selected.status === 'DRAFT' && <button className="primary-button compact" disabled={busy || selectedAccount?.accountMode !== 'READ_WRITE' || !selectedAccount.enabled} onClick={() => void action(() => hksApi.approveNotification(selected.id), 'Komut gönderime hazır duruma alındı.')}>Onayla</button>}
        {['DRAFT', 'READY'].includes(selected.status) && selected.attemptCount === 0 && <button className="danger-button" disabled={busy || !reason.trim()} onClick={() => void action(() => hksApi.cancelNotification(selected.id, reason), 'Gönderilmemiş komut iptal edildi.')}>Gönderim Öncesi İptal</button>}
        {selected.status === 'UNKNOWN_OUTCOME' && <button className="secondary-button" disabled={busy} onClick={() => void action(() => hksApi.reconcileNotification(selected.id), 'Salt-okuma mutabakatı tamamlandı.')}>Salt-okuma Mutabakatı</button>}
        {['FAILED_FINAL', 'REQUIRES_REVIEW'].includes(selected.status) && attemptsOwnerId === selected.id && lastAttempt?.deliveryCertainty === 'NOT_SENT' && <button className="secondary-button" disabled={busy || attemptsLoading || !reason.trim()} onClick={() => void action(() => hksApi.approveSafeRetry(selected.id, reason), 'Kanıtlı gönderilmemiş komut yeniden onaylandı.')}>Güvenli Yeniden Onayla</button>}
      </div>
      <label className="field">İptal / inceleme gerekçesi<input value={reason} onChange={event => setReason(event.target.value)} autoComplete="off" /></label>
      <h3>Deneme geçmişi</h3>
      {attemptsLoading ? <p className="muted">Deneme geçmişi yükleniyor…</p> : attemptsOwnerId !== selected.id || attempts.length === 0 ? <p className="muted">Henüz gönderim denemesi yok.</p> :
        <div className="table-scroll"><table className="data-table"><thead><tr><th className="numeric-cell">#</th><th>Talep</th><th>Dağıtım</th><th>Kesinlik</th><th>Sonuç</th><th>Karar</th></tr></thead>
          <tbody>{attempts.map(attempt => <tr key={attempt.id}><td className="numeric-cell">{attempt.attemptNumber}</td><td>{formatDateTime(attempt.claimedAt)}</td>
            <td>{attempt.dispatchStartedAt ? formatDateTime(attempt.dispatchStartedAt) : '—'}</td><td>{attempt.deliveryCertainty}</td><td>{attempt.outcome ?? '—'}</td><td>{attempt.retryDecision ?? '—'}</td></tr>)}</tbody>
        </table></div>}
    </section>}

    {modeTarget && <ConfirmDialog title={`${modeTarget.label} · READ_WRITE olarak yapılandır`} confirmLabel="Onayla ve Yapılandır" busy={busy} onClose={() => { setModeTarget(null); setModePassword('') }} onConfirm={() => void confirmModeChange()}>
      <p>READ_WRITE, bu hesabın gerçek HKS gönderimine yerel olarak uygun hale gelmesini sağlar; dağıtım ayrıca yönetimsel olarak açılmalıdır.</p>
      <div className="hks-confirm-fields"><label className="field">Kendi parolanızla onaylayın<PasswordInput autoFocus required autoComplete="current-password" value={modePassword} onChange={event => setModePassword(event.target.value)} /></label></div>
    </ConfirmDialog>}
  </div>
}

function message(error: unknown): string { return error instanceof ApiClientError ? error.details.message : 'İşlem tamamlanamadı.' }
