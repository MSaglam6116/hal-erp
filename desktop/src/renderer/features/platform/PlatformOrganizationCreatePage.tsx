import { useMemo, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { useUnsavedChanges } from '../../shared/UnsavedChangesContext'
import { platformApi } from './api'
import { datetimeLocal, platformError, toIso } from './shared'
import type { PlatformProvisioningResponse } from './types'

function createEmptyForm() {
  const now = new Date()
  const nextYear = new Date(now); nextYear.setUTCFullYear(nextYear.getUTCFullYear() + 1)
  return {
    organizationCode: '', organizationName: '', companyName: '', companyLegalName: '', companyTaxNumber: '', companyTaxOffice: '', companyPhone: '', companyEmail: '',
    branchCode: '', branchName: '', branchCity: '', branchDistrict: '', branchAddress: '', branchPhone: '',
    adminUsername: '', adminEmail: '', adminPassword: '', adminFirstName: '', adminLastName: '',
    subscriptionPlanCode: 'STANDARD', subscriptionStartsAt: datetimeLocal(now), subscriptionEndsAt: datetimeLocal(nextYear)
  }
}

export function PlatformOrganizationCreatePage(): React.JSX.Element {
  const { platformUser } = useAuth()
  const [initial] = useState(createEmptyForm)
  const [form, setForm] = useState(initial)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [result, setResult] = useState<PlatformProvisioningResponse | null>(null)
  const dirty = useMemo(() => JSON.stringify(form) !== JSON.stringify(initial), [form, initial])
  const { setDirty } = useUnsavedChanges(dirty && !result)
  if (!platformUser) return <Navigate to="/app" replace />
  const field = (name: keyof typeof form) => ({ value: form[name], onChange: (event: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement>) => setForm(old => ({ ...old, [name]: event.target.value })) })
  async function submit(event: FormEvent): Promise<void> {
    event.preventDefault(); setError(null)
    const startsAt = Date.parse(form.subscriptionStartsAt), endsAt = Date.parse(form.subscriptionEndsAt)
    if (!Number.isFinite(startsAt) || !Number.isFinite(endsAt) || startsAt > Date.now() || endsAt <= Date.now() || endsAt <= startsAt) { setError('Abonelik başlangıcı şu andan sonra; bitişi başlangıçtan veya şu andan önce olamaz.'); return }
    setBusy(true)
    try {
      const created = await platformApi.provision({
        organizationCode: form.organizationCode.trim(), organizationName: form.organizationName.trim(), companyName: form.companyName.trim(),
        companyLegalName: text(form.companyLegalName), companyTaxNumber: text(form.companyTaxNumber), companyTaxOffice: text(form.companyTaxOffice), companyPhone: text(form.companyPhone), companyEmail: text(form.companyEmail),
        branchCode: form.branchCode.trim(), branchName: form.branchName.trim(), branchCity: form.branchCity.trim(), branchDistrict: text(form.branchDistrict), branchAddress: text(form.branchAddress), branchPhone: text(form.branchPhone),
        adminUsername: form.adminUsername.trim(), adminEmail: text(form.adminEmail), adminPassword: form.adminPassword, adminFirstName: form.adminFirstName.trim(), adminLastName: form.adminLastName.trim(),
        subscriptionPlanCode: form.subscriptionPlanCode.trim(), subscriptionStartsAt: toIso(form.subscriptionStartsAt), subscriptionEndsAt: toIso(form.subscriptionEndsAt)
      })
      setForm(old => ({ ...old, adminPassword: '' })); setResult(created); setDirty(false)
    } catch (caught) { setForm(old => ({ ...old, adminPassword: '' })); setError(platformError(caught, 'Organizasyon oluşturulamadı.')) } finally { setBusy(false) }
  }
  if (result) return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Platform</p><h1>Organizasyon Oluşturuldu</h1><p>Organizasyon, şirket, ilk şube, ilk ORG_ADMIN ve abonelik tek transaction içinde oluşturuldu.</p></div><Link className="primary-link" to="/app/platform/organizations">Organizasyonlara Dön</Link></header><div className="success-message">Provisioning başarıyla tamamlandı.</div><section className="form-card detail-grid"><div className="detail-item"><span>Organizasyon ID</span><strong>{result.organizationId}</strong></div><div className="detail-item"><span>Şirket ID</span><strong>{result.companyId}</strong></div><div className="detail-item"><span>Şube ID</span><strong>{result.branchId}</strong></div><div className="detail-item"><span>İlk Yönetici ID</span><strong>{result.adminUserId}</strong></div></section></div>
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Platform Provisioning</p><h1>Organizasyon Oluştur</h1><p>İlk işletme yapısı, ilk ORG_ADMIN ve abonelik atomik olarak oluşturulur.</p></div><Link className="secondary-link" to="/app/platform/organizations">Listeye Dön</Link></header>{error && <div className="page-error" role="alert">{error}</div>}<form className="user-create-form" onSubmit={event => void submit(event)}>
    <section className="form-card"><div className="section-heading"><div><h2>Organizasyon ve Şirket</h2></div></div><div className="form-grid"><label>Organizasyon Kodu<input maxLength={50} {...field('organizationCode')} required /></label><label>Organizasyon Adı<input maxLength={150} {...field('organizationName')} required /></label><label>Şirket Adı<input maxLength={150} {...field('companyName')} required /></label><label>Ticari Unvan<input maxLength={200} {...field('companyLegalName')} /></label><label>Vergi Numarası<input maxLength={20} {...field('companyTaxNumber')} /></label><label>Vergi Dairesi<input maxLength={100} {...field('companyTaxOffice')} /></label><label>Telefon<input maxLength={30} {...field('companyPhone')} /></label><label>E-posta<input type="email" maxLength={150} {...field('companyEmail')} /></label></div></section>
    <section className="form-card"><div className="section-heading"><div><h2>İlk Şube</h2></div></div><div className="form-grid"><label>Şube Kodu<input maxLength={50} {...field('branchCode')} required /></label><label>Şube Adı<input maxLength={150} {...field('branchName')} required /></label><label>Şehir<input maxLength={100} {...field('branchCity')} required /></label><label>İlçe<input maxLength={100} {...field('branchDistrict')} /></label><label>Telefon<input maxLength={30} {...field('branchPhone')} /></label><label>Adres<textarea rows={3} maxLength={500} {...field('branchAddress')} /></label></div></section>
    <section className="form-card"><div className="section-heading"><div><h2>İlk ORG_ADMIN</h2></div></div><div className="form-grid"><label>Kullanıcı Adı<input maxLength={100} {...field('adminUsername')} required /></label><label>E-posta<input type="email" maxLength={150} {...field('adminEmail')} /></label><label>Ad<input maxLength={100} {...field('adminFirstName')} required /></label><label>Soyad<input maxLength={100} {...field('adminLastName')} required /></label><label>Geçici Parola<input type="password" minLength={8} maxLength={64} autoComplete="new-password" {...field('adminPassword')} required /></label></div></section>
    <section className="form-card"><div className="section-heading"><div><h2>Abonelik</h2></div></div><div className="form-grid"><label>Plan<select {...field('subscriptionPlanCode')}><option>STANDARD</option><option>PRO</option><option>ENTERPRISE</option></select></label><label>Başlangıç<input type="datetime-local" {...field('subscriptionStartsAt')} required /></label><label>Bitiş<input type="datetime-local" {...field('subscriptionEndsAt')} required /></label></div></section>
    <div className="form-actions"><Link className="secondary-link" to="/app/platform/organizations">Vazgeç</Link><button className="primary-button compact" disabled={busy}>{busy ? 'Oluşturuluyor…' : 'Organizasyonu Oluştur'}</button></div>
  </form></div>
}

function text(value: string): string | null { return value.trim() || null }
