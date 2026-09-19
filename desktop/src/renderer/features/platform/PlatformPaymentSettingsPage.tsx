import { useEffect, useState } from 'react'
import { InfoTip } from '../../shared/InfoTip'
import { Navigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { platformApi } from './api'
import { platformError } from './shared'
import type { PlatformPaymentSettingsRequest } from './types'

const empty: PlatformPaymentSettingsRequest = { accountHolderName: '', bankName: '', iban: '', accountDetails: '', instructionText: '', active: true, version: null }
export function PlatformPaymentSettingsPage(): React.JSX.Element {
  const { platformUser } = useAuth()
  const [form, setForm] = useState<PlatformPaymentSettingsRequest>(empty)
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)
  useEffect(() => { if (!platformUser) return; platformApi.paymentSettings().then(value => { if (value) setForm({ accountHolderName: value.accountHolderName, bankName: value.bankName, iban: value.iban, accountDetails: value.accountDetails, instructionText: value.instructionText, active: value.active, version: value.version }) }).catch(caught => setError(platformError(caught, 'Ödeme ayarları yüklenemedi.'))).finally(() => setLoading(false)) }, [platformUser])
  if (!platformUser) return <Navigate to="/app" replace />
  async function save(): Promise<void> {
    setBusy(true); setError(null); setSuccess(null)
    try { const value = await platformApi.updatePaymentSettings(form); setForm({ accountHolderName: value.accountHolderName, bankName: value.bankName, iban: value.iban, accountDetails: value.accountDetails, instructionText: value.instructionText, active: value.active, version: value.version }); setSuccess('Banka havalesi bilgileri güncellendi.') }
    catch (caught) { setError(platformError(caught, 'Ödeme ayarları kaydedilemedi.')) }
    finally { setBusy(false) }
  }
  if (loading) return <div className="loading-state page-loading" role="status">Ödeme ayarları yükleniyor…</div>
  return <div className="feature-page platform-page"><header className="page-header"><div><p className="eyebrow">Platform</p><div className="title-row"><h1>Banka ve Ödeme Ayarları</h1><InfoTip align="start" text="Bu bilgiler abonelik siparişlerinde tenant kullanıcılarına ödeme hedefi olarak gösterilir." /></div></div></header>{error && <div className="page-error" role="alert">{error}</div>}{success && <div className="success-message">{success}</div>}<form className="form-card" onSubmit={event => { event.preventDefault(); void save() }}><div className="form-grid"><label>Hesap Sahibi<input required maxLength={150} value={form.accountHolderName} onChange={event => setForm({ ...form, accountHolderName: event.target.value })} /></label><label>Banka<input required maxLength={150} value={form.bankName} onChange={event => setForm({ ...form, bankName: event.target.value })} /></label><label className="platform-span">IBAN<input required maxLength={60} value={form.iban} onChange={event => setForm({ ...form, iban: event.target.value })} placeholder="TR..." /></label><label className="platform-span">Hesap / Şube Bilgisi<textarea maxLength={300} rows={2} value={form.accountDetails ?? ''} onChange={event => setForm({ ...form, accountDetails: event.target.value })} /></label><label className="platform-span">Ödeme Talimatı<textarea required maxLength={2000} rows={5} value={form.instructionText} onChange={event => setForm({ ...form, instructionText: event.target.value })} /></label></div><label className="platform-check"><input type="checkbox" checked={form.active} onChange={event => setForm({ ...form, active: event.target.checked })} /> Abonelik siparişleri için kullanıma açık</label><div className="form-actions"><button className="primary-button compact" disabled={busy}>{busy ? 'Kaydediliyor…' : 'Ayarları Kaydet'}</button></div></form></div>
}
