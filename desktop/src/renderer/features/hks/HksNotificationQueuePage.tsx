import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { formatDateTime } from '../../shared/format'
import { hksApi } from './api'
import type { HksAccount, HksNotification, HksSubmissionAttempt, HksWriteRuntimeStatus } from './types'

/** Command metadata only. No payload editor and no direct SOAP dispatch control. */
export function HksNotificationQueuePage(): React.JSX.Element {
  const [accounts, setAccounts] = useState<HksAccount[]>([])
  const [commands, setCommands] = useState<HksNotification[]>([])
  const [runtime, setRuntime] = useState<HksWriteRuntimeStatus | null>(null)
  const [selectedId, setSelectedId] = useState('')
  const [attempts, setAttempts] = useState<HksSubmissionAttempt[]>([])
  const [reason, setReason] = useState('')
  const [modeAcknowledged, setModeAcknowledged] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const selected = useMemo(() => commands.find(command => command.id === selectedId) ?? null, [commands, selectedId])
  const selectedAccount = useMemo(() => accounts.find(account => account.id === selected?.accountId) ?? null,
    [accounts, selected])
  const lastAttempt = attempts.at(-1)

  async function load() {
    const [accountRows, commandRows, status] = await Promise.all([
      hksApi.accounts(), hksApi.notifications(), hksApi.writeRuntimeStatus()
    ])
    setAccounts(accountRows)
    setCommands(commandRows)
    setRuntime(status)
    setSelectedId(value => commandRows.some(row => row.id === value) ? value : (commandRows[0]?.id ?? ''))
  }
  useEffect(() => { void load().catch(failure => setError(message(failure))) }, [])
  useEffect(() => {
    if (!selectedId) { setAttempts([]); return }
    void hksApi.notificationAttempts(selectedId).then(setAttempts).catch(failure => setError(message(failure)))
  }, [selectedId])

  async function action(work: () => Promise<unknown>, success: string) {
    setBusy(true); setError(''); setNotice('')
    try {
      await work(); await load()
      if (selectedId) setAttempts(await hksApi.notificationAttempts(selectedId))
      setReason(''); setModeAcknowledged(false); setNotice(success)
    } catch (failure) { setError(message(failure)) }
    finally { setBusy(false) }
  }

  return <div className="feature-page">
    <header className="page-header"><div><p className="eyebrow">Tanımlar · HKS</p><h1>HKS Bildirim Kuyruğu</h1></div>
      <Link className="secondary-link" to="/app/definitions/hks">HKS Ayarları ve Sorgular</Link></header>
    <div className="info-panel"><strong>Kontrollü yazma</strong><p>Bu ekran HKS komutlarının yerel durumunu gösterir.
      İşlemler doğrudan SOAP çağrısı yapmaz. Gerçek gönderim yalnız etkin hesap, READ_WRITE modu,
      dağıtım anahtarı ve çalışan zamanlayıcı birlikte açıkken arka planda gerçekleşir.</p></div>
    {runtime && <div className="key-figures"><div><span>Dağıtım anahtarı</span><strong>{runtime.dispatchEnabled ? 'AÇIK' : 'KAPALI'}</strong></div>
      <div><span>Zamanlayıcı</span><strong>{runtime.schedulingEnabled ? 'AÇIK' : 'KAPALI'}</strong></div></div>}
    {error && <div className="page-error" role="alert">{error}</div>}
    {notice && <div className="success-message">{notice}</div>}
    <section className="form-card"><h2>Hesap yazma yetkisi</h2>
      {accounts.map(account => <div key={account.id} className="toolbar-actions">
        <span>{account.label} · {account.accountMode} · {account.enabled ? 'Etkin' : 'Devre dışı'}</span>
        {account.accountMode === 'READ_ONLY' && <>
          <label><input type="checkbox" checked={modeAcknowledged} onChange={event => setModeAcknowledged(event.target.checked)} />
            READ_WRITE yalnız yerel uygunluk sağlar; dağıtım ayrıca yönetimsel olarak açılmalıdır.</label>
          <button disabled={busy || !modeAcknowledged} onClick={() => void action(
            () => hksApi.setAccountMode(account.id, 'READ_WRITE'), 'Hesap READ_WRITE olarak yapılandırıldı.')}>READ_WRITE yap</button>
        </>}
        {account.accountMode === 'READ_WRITE' && <button disabled={busy} onClick={() => void action(
          () => hksApi.setAccountMode(account.id, 'READ_ONLY'), 'Hesap salt-okuma moduna alındı.')}>READ_ONLY yap</button>}
      </div>)}
    </section>
    <section className="table-card table-scroll"><h2>Yerel bildirim komutları</h2>
      <button disabled={busy} onClick={() => void action(async () => undefined, 'Kuyruk yenilendi.')}>Yenile</button>
      {commands.length === 0 ? <div className="empty-state">Henüz HKS bildirim komutu yok.</div> :
        <table className="data-table"><thead><tr><th>Oluşturulma</th><th>Kaynak</th><th>Hesap</th><th>Durum</th><th>Deneme</th><th>Künye kanıtı</th></tr></thead>
          <tbody>{commands.map(command => <tr key={command.id} onClick={() => setSelectedId(command.id)}
            aria-selected={command.id === selectedId}><td>{formatDateTime(command.createdAt)}</td>
            <td>{command.sourceType} · {command.sourceId}</td>
            <td>{accounts.find(account => account.id === command.accountId)?.label ?? '—'}</td>
            <td>{command.status}</td><td>{command.attemptCount}</td>
            <td>{command.returnedKunyeNo ?? '—'}</td></tr>)}</tbody></table>}
    </section>
    {selected && <section className="form-card"><h2>Komut inceleme</h2>
      <p>Durum: <strong>{selected.status}</strong> · Hesap: {selectedAccount?.label ?? '—'} · Son hata: {selected.lastErrorCategory ?? '—'}</p>
      {['UNKNOWN_OUTCOME', 'REQUIRES_REVIEW'].includes(selected.status) &&
        <div className="page-error" role="alert">Uzak sonuç belirsiz veya inceleme gerektiriyor. Kör yeniden gönderim yasaktır.</div>}
      <div className="toolbar-actions">
        {selected.status === 'DRAFT' && <button disabled={busy || selectedAccount?.accountMode !== 'READ_WRITE' || !selectedAccount.enabled}
          onClick={() => void action(() => hksApi.approveNotification(selected.id), 'Komut READY durumuna alındı.')}>Onayla</button>}
        {['DRAFT', 'READY'].includes(selected.status) && selected.attemptCount === 0 &&
          <button disabled={busy || !reason.trim()} onClick={() => void action(
            () => hksApi.cancelNotification(selected.id, reason), 'Gönderilmemiş komut iptal edildi.')}>Gönderim Öncesi İptal</button>}
        {selected.status === 'UNKNOWN_OUTCOME' && <button disabled={busy} onClick={() => void action(
          () => hksApi.reconcileNotification(selected.id), 'Salt-okuma mutabakatı tamamlandı.')}>Salt-okuma Mutabakatı</button>}
        {['FAILED_FINAL', 'REQUIRES_REVIEW'].includes(selected.status) && lastAttempt?.deliveryCertainty === 'NOT_SENT' &&
          <button disabled={busy || !reason.trim()} onClick={() => void action(
            () => hksApi.approveSafeRetry(selected.id, reason), 'Kanıtlı gönderilmemiş komut yeniden onaylandı.')}>Güvenli Yeniden Onayla</button>}
      </div>
      <label>İptal / inceleme gerekçesi<input value={reason} onChange={event => setReason(event.target.value)} autoComplete="off" /></label>
      <h3>Deneme geçmişi</h3>{attempts.length === 0 ? <p>Henüz gönderim denemesi yok.</p> :
        <table className="data-table"><thead><tr><th>#</th><th>Talep</th><th>Dağıtım</th><th>Kesinlik</th><th>Sonuç</th><th>Karar</th></tr></thead>
          <tbody>{attempts.map(attempt => <tr key={attempt.id}><td>{attempt.attemptNumber}</td>
            <td>{formatDateTime(attempt.claimedAt)}</td><td>{attempt.dispatchStartedAt ? formatDateTime(attempt.dispatchStartedAt) : '—'}</td>
            <td>{attempt.deliveryCertainty}</td><td>{attempt.outcome ?? '—'}</td><td>{attempt.retryDecision ?? '—'}</td>
          </tr>)}</tbody></table>}
    </section>}
  </div>
}

function message(error: unknown) { return error instanceof ApiClientError ? error.details.message : 'İşlem tamamlanamadı.' }
