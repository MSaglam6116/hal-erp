import { useEffect, useMemo, useState } from 'react'
import { ApiClientError } from '../../api/client'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { EmptyState } from '../../shared/EmptyState'
import { KeyFigures } from '../../shared/KeyFigures'
import { PasswordInput } from '../../shared/PasswordInput'
import { StatusBadge, type StatusTone } from '../../shared/StatusBadge'
import { useNotify } from '../../shared/notifications'
import { formatDateTime } from '../../shared/format'
import { einvoiceApi } from './api'
import { toBase64 } from './encoding'
import type { EInvoiceAccount, EInvoiceDocumentType, EInvoiceInvoiceRecord, EInvoiceSubmission, EInvoiceSubmissionStatus } from './types'

// Izibiz's published test environment identities (dev.izibiz.com.tr Test Hesaplar). Not customer data.
const TEST_SENDER_VKN = '4840847211'
const TEST_SENDER_ALIAS = 'urn:mail:defaultgb@izibiz.com.tr'
const TEST_RECEIVER_VKN = '4840847211'
const TEST_RECEIVER_ALIAS = 'urn:mail:defaultpk@izibiz.com.tr'

const healthLabel: Record<string, string> = { NOT_CHECKED: 'Kontrol edilmedi', HEALTHY: 'Sağlıklı', UNHEALTHY: 'Sorunlu' }
const healthTone: Record<string, StatusTone> = { NOT_CHECKED: 'pending', HEALTHY: 'active', UNHEALTHY: 'danger' }
const documentLabel: Record<EInvoiceDocumentType, string> = { EFATURA: 'e-Fatura', EARSIV: 'e-Arşiv' }
const statusTone: Record<EInvoiceSubmissionStatus, StatusTone> = {
  PENDING: 'pending', PROCESSING: 'pending', SUCCESS: 'completed', FAILED: 'danger', RETRY_WAIT: 'warning', CANCELLED: 'cancelled'
}

export function submissionStatusLabel(documentType: EInvoiceDocumentType, status: EInvoiceSubmissionStatus): string {
  if (status === 'PROCESSING') return documentType === 'EFATURA' ? 'GİB onayı bekleniyor' : 'Sağlayıcı işlemi sürüyor'
  if (status === 'SUCCESS') return documentType === 'EFATURA' ? 'GİB onayladı' : 'e-Arşiv gönderimi başarılı'
  return { PENDING: 'Beklemede', FAILED: 'Reddedildi', RETRY_WAIT: 'Tekrar denenmeli', CANCELLED: 'İptal edildi' }[status] ?? status
}

function randomInvoiceNumber(): string {
  const year = new Date().getFullYear()
  const sequence = Math.floor(Math.random() * 999_999_999).toString().padStart(9, '0')
  return `HAL${year}${sequence}`
}
function randomUuid(): string {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, char => {
    const random = (Math.random() * 16) | 0
    return (char === 'x' ? random : (random & 0x3) | 0x8).toString(16)
  })
}
function fromBase64(base64: string): string {
  return new TextDecoder().decode(Uint8Array.from(atob(base64), char => char.charCodeAt(0)))
}
const sampleInvoiceXml =
  '<?xml version="1.0" encoding="UTF-8"?>\n<TestInvoicePayload>\n  <Note>HAL ERP izibiz test akışı</Note>\n</TestInvoicePayload>'

export function EInvoiceTestPage(): React.JSX.Element {
  const notify = useNotify()
  const [accounts, setAccounts] = useState<EInvoiceAccount[]>([])
  const [submissions, setSubmissions] = useState<EInvoiceSubmission[]>([])
  const [selectedAccountId, setSelectedAccountId] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [showCreateAccount, setShowCreateAccount] = useState(false)
  const [showRotate, setShowRotate] = useState(false)
  const [label, setLabel] = useState(''), [profile, setProfile] = useState('')
  const [senderVkn, setSenderVkn] = useState(TEST_SENDER_VKN), [senderAlias, setSenderAlias] = useState(TEST_SENDER_ALIAS)
  const [username, setUsername] = useState(''), [password, setPassword] = useState('')
  const [invoiceNumber, setInvoiceNumber] = useState(randomInvoiceNumber())
  const [invoiceUuid, setInvoiceUuid] = useState(randomUuid())
  const [receiverVkn, setReceiverVkn] = useState(TEST_RECEIVER_VKN), [receiverAlias, setReceiverAlias] = useState(TEST_RECEIVER_ALIAS)
  const [contentXml, setContentXml] = useState(sampleInvoiceXml)
  const [inspecting, setInspecting] = useState<{ id: string; records: EInvoiceInvoiceRecord[] } | null>(null)
  const selectedAccount = useMemo(() => accounts.find(row => row.id === selectedAccountId) ?? null, [accounts, selectedAccountId])

  async function load(): Promise<void> {
    try {
      const [accountRows, submissionRows] = await Promise.all([einvoiceApi.accounts(), einvoiceApi.submissions()])
      setAccounts(accountRows)
      setSelectedAccountId(value => accountRows.some(row => row.id === value) ? value : (accountRows[0]?.id ?? ''))
      setSubmissions(submissionRows)
    } catch (caught) { setError(message(caught)) }
  }
  useEffect(() => { void load() }, [])

  function clearSecrets(): void { setUsername(''); setPassword('') }
  async function createAccount(): Promise<void> {
    setBusy(true); setError('')
    try {
      const saved = await einvoiceApi.createAccount(label.trim(), profile.trim() || null, senderVkn.trim(),
        senderAlias.trim(), { username, password })
      clearSecrets(); setLabel(''); setProfile(''); setShowCreateAccount(false)
      await load(); setSelectedAccountId(saved.id)
      notify.success('E-Fatura hesabı devre dışı olarak oluşturuldu. Göndermeden önce etkinleştirin.')
    } catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }
  async function rotate(): Promise<void> {
    if (!selectedAccount) return
    setBusy(true); setError('')
    try {
      const saved = await einvoiceApi.rotateCredentials(selectedAccount.id, { username, password })
      setAccounts(rows => rows.map(row => row.id === saved.id ? saved : row))
      clearSecrets(); setShowRotate(false)
      notify.success('Kimlik bilgileri güvenli biçimde güncellendi.')
    } catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }
  async function toggleEnabled(): Promise<void> {
    if (!selectedAccount) return
    setBusy(true); setError('')
    try {
      const saved = await einvoiceApi.setEnabled(selectedAccount.id, !selectedAccount.enabled)
      setAccounts(rows => rows.map(row => row.id === saved.id ? saved : row))
      notify.success(saved.enabled ? 'Hesap etkinleştirildi.' : 'Hesap devre dışı bırakıldı.')
    } catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }
  async function testConnection(): Promise<void> {
    if (!selectedAccount) return
    setBusy(true); setError('')
    try {
      const result = await einvoiceApi.checkConnection(selectedAccount.id)
      setAccounts(rows => rows.map(row => row.id === result.accountId
        ? { ...row, healthStatus: result.status, lastHealthCheckAt: result.lastCheckedAt,
            lastHealthErrorCategory: result.safeErrorCategory, lastHealthErrorCode: result.safeRemoteErrorCode,
            lastHealthLatencyMs: result.latencyMs }
        : row))
      notify[result.status === 'HEALTHY' ? 'success' : 'error'](
        result.status === 'HEALTHY' ? 'İzibiz test ortamına giriş başarılı.' : 'İzibiz bağlantı testi başarısız oldu.')
    } catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }
  async function send(): Promise<void> {
    if (!selectedAccount) return
    setBusy(true); setError('')
    try {
      const saved = await einvoiceApi.createSubmission({
        accountId: selectedAccount.id, invoiceNumber: invoiceNumber.trim(), invoiceUuid: invoiceUuid.trim(),
        receiverVkn: receiverVkn.trim(), receiverAlias: receiverAlias.trim(), contentBase64: toBase64(contentXml)
      })
      setSubmissions(rows => [saved, ...rows])
      setInvoiceNumber(randomInvoiceNumber()); setInvoiceUuid(randomUuid())
      notify[saved.status === 'PROCESSING' ? 'success' : 'error'](
        saved.status === 'PROCESSING' ? 'Fatura İzibiz\'e gönderildi, GİB onayı bekleniyor.'
          : `Gönderim başarısız: ${saved.lastErrorMessage ?? 'bilinmeyen hata'}`)
    } catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }
  async function refreshStatus(id: string): Promise<void> {
    setBusy(true); setError('')
    try {
      const saved = await einvoiceApi.refreshStatus(id)
      setSubmissions(rows => rows.map(row => row.id === saved.id ? saved : row))
      notify.success('GİB durumu güncellendi.')
    } catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }
  async function inspect(id: string): Promise<void> {
    setBusy(true); setError('')
    try { setInspecting({ id, records: await einvoiceApi.fetchInvoice(id) }) }
    catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }

  return (
    <div className="feature-page">
      <header className="page-header">
        <div><p className="eyebrow">Hal360 · İzibiz Test</p><h1>İzibiz E-Belge Testi</h1>
          <p>e-Fatura ve e-Arşiv gönderim geçmişini belge türüne uygun durumlarla izle.</p>
        </div>
      </header>
      {error && <div className="page-error" role="alert">{error}</div>}

      <section className="form-card">
        <div className="section-heading"><div><h2>İzibiz test hesabı</h2></div>
          <button className="secondary-button" type="button" onClick={() => setShowCreateAccount(true)}>Yeni hesap</button>
        </div>
        {accounts.length === 0
          ? <EmptyState compact title="Henüz bir İzibiz hesabı yok" description="Test kılavuzundaki kullanıcı adı/şifre ile bir hesap oluşturun." />
          : <div className="form-grid">
            <label className="field">Hesap
              <select value={selectedAccountId} onChange={event => setSelectedAccountId(event.target.value)}>
                {accounts.map(row => <option key={row.id} value={row.id}>{row.label}</option>)}
              </select>
            </label>
          </div>}
        {selectedAccount && <>
          <KeyFigures items={[
            { label: 'Gönderici VKN', value: selectedAccount.senderVkn },
            { label: 'Gönderici etiket', value: selectedAccount.senderAlias },
            { label: 'Durum', value: <StatusBadge tone={selectedAccount.enabled ? 'active' : 'inactive'}>{selectedAccount.enabled ? 'Etkin' : 'Devre dışı'}</StatusBadge> },
            { label: 'Bağlantı', value: <StatusBadge tone={healthTone[selectedAccount.healthStatus]}>{healthLabel[selectedAccount.healthStatus]}</StatusBadge> }
          ]} />
          <div className="form-actions">
            <button className="secondary-button" type="button" disabled={busy} onClick={() => void testConnection()}>Bağlantıyı test et (Login)</button>
            <button className="secondary-button" type="button" disabled={busy} onClick={() => setShowRotate(true)}>Kimlik bilgilerini güncelle</button>
            <button className="secondary-button" type="button" disabled={busy} onClick={() => void toggleEnabled()}>
              {selectedAccount.enabled ? 'Devre dışı bırak' : 'Etkinleştir'}
            </button>
          </div>
        </>}
      </section>

      {selectedAccount?.enabled && <section className="form-card">
        <div className="section-heading"><div><h2><span className="step-chip">1</span>e-Fatura oluştur ve gönder</h2></div></div>
        <div className="form-grid">
          <label className="field">Fatura numarası (16 hane)<input value={invoiceNumber} onChange={event => setInvoiceNumber(event.target.value.toUpperCase())} maxLength={16} /></label>
          <label className="field">ETTN (UUID)<input value={invoiceUuid} onChange={event => setInvoiceUuid(event.target.value)} /></label>
          <label className="field">Alıcı VKN<input value={receiverVkn} onChange={event => setReceiverVkn(event.target.value)} /></label>
          <label className="field">Alıcı etiket<input value={receiverAlias} onChange={event => setReceiverAlias(event.target.value)} /></label>
          <label className="field field-wide">Fatura içeriği (test XML)
            <textarea rows={6} value={contentXml} onChange={event => setContentXml(event.target.value)} />
          </label>
        </div>
        <div className="form-actions">
          <button className="primary-button compact" type="button" disabled={busy} onClick={() => void send()}>Gönder</button>
        </div>
      </section>}

      <section className="table-card table-scroll">
        <div className="section-heading"><div><h2><span className="step-chip">2</span>Gönderim geçmişi ve sağlayıcı durumu</h2></div></div>
        {submissions.length === 0
          ? <EmptyState compact title="Henüz gönderim yok" />
          : <table className="data-table">
              <thead><tr><th>Fatura No</th><th>Belge Türü</th><th>Alıcı</th><th>Durum</th><th>Sağlayıcı kodu</th><th>Gönderildi</th><th></th></tr></thead>
              <tbody>
                {submissions.map(row => (
                  <tr key={row.id}>
                    <td>{row.invoiceNumber}</td>
                    <td>{documentLabel[row.documentType]}</td>
                    <td>{row.receiverVkn}</td>
                    <td><StatusBadge tone={statusTone[row.status]}>{submissionStatusLabel(row.documentType, row.status)}</StatusBadge></td>
                    <td>{row.gibStatusCode ?? '—'} {row.gibStatusDescription ? `· ${row.gibStatusDescription}` : ''}</td>
                    <td>{row.sentAt ? formatDateTime(row.sentAt) : '—'}</td>
                    <td>
                      <button type="button" className="link-button" disabled={busy} onClick={() => void refreshStatus(row.id)}>Doğrula</button>
                      {row.documentType === 'EFATURA' && <>{' · '}<button type="button" className="link-button" disabled={busy} onClick={() => void inspect(row.id)}>Faturayı Sorgula</button></>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>}
      </section>

      {showCreateAccount && <ConfirmDialog title="Yeni İzibiz test hesabı" confirmLabel="Oluştur" busy={busy}
        onClose={() => setShowCreateAccount(false)} onConfirm={() => void createAccount()}>
        {error && <div className="page-error" role="alert">{error}</div>}
        <div className="form-grid">
          <label className="field">Etiket<input autoFocus value={label} onChange={event => setLabel(event.target.value)} /></label>
          <label className="field">Ortam notu<input value={profile} onChange={event => setProfile(event.target.value)} placeholder="TEST" /></label>
          <label className="field">Gönderici VKN<input value={senderVkn} onChange={event => setSenderVkn(event.target.value)} /></label>
          <label className="field field-wide">Gönderici etiket<input value={senderAlias} onChange={event => setSenderAlias(event.target.value)} /></label>
        </div>
        <label className="field">İzibiz kullanıcı adı<input value={username} onChange={event => setUsername(event.target.value)} /></label>
        <label className="field">İzibiz şifresi<PasswordInput value={password} onChange={event => setPassword(event.target.value)} /></label>
        <p>Kullanıcı adı/şifre için entegrasyon@izibiz.com.tr adresinden test hesabı talep edin.</p>
      </ConfirmDialog>}

      {showRotate && selectedAccount && <ConfirmDialog title={`${selectedAccount.label} · kimlik bilgilerini güncelle`}
        confirmLabel="Güncelle" busy={busy} onClose={() => setShowRotate(false)} onConfirm={() => void rotate()}>
        {error && <div className="page-error" role="alert">{error}</div>}
        <label className="field">İzibiz kullanıcı adı<input autoFocus value={username} onChange={event => setUsername(event.target.value)} /></label>
        <label className="field">İzibiz şifresi<PasswordInput value={password} onChange={event => setPassword(event.target.value)} /></label>
      </ConfirmDialog>}

      {inspecting && <ConfirmDialog title="Fatura sorgu sonucu" confirmLabel="Kapat" busy={false}
        onClose={() => setInspecting(null)} onConfirm={() => setInspecting(null)}>
        {inspecting.records.length === 0
          ? <p>İzibiz bu fatura için henüz bir kayıt döndürmedi.</p>
          : inspecting.records.map(record => (
            <div key={record.id + record.uuid}>
              <p><strong>{record.id}</strong> · {record.status ?? '—'} · GİB {record.gibStatusCode ?? '—'}</p>
              {record.contentBase64 && <p className="note-content">{safeDecode(record.contentBase64)}</p>}
            </div>
          ))}
      </ConfirmDialog>}
    </div>
  )
}

function safeDecode(base64: string): string {
  try { return fromBase64(base64) } catch { return '(içerik çözümlenemedi)' }
}
function message(error: unknown): string { return error instanceof ApiClientError ? error.details.message : 'İşlem tamamlanamadı.' }
