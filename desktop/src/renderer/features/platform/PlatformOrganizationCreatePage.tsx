import { useEffect, useMemo, useRef, useState } from 'react'
import { PasswordInput } from '../../shared/PasswordInput'
import { InfoTip } from '../../shared/InfoTip'
import { Link, Navigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { useUnsavedChanges } from '../../shared/UnsavedChangesContext'
import { platformApi } from './api'
import { datetimeLocal, platformError, toIso } from './shared'
import { subscriptionDurationLabel } from '../subscription/presentation'
import { dateLabel, money, priceLabel } from './presentation'
import type { AssignmentPreview, PlatformProduct, PlatformProvisioningResponse } from './types'
import { passwordViolation, rules, validateFields } from '../../shared/validation'

function createEmptyForm() {
  return {
    organizationCode: '', organizationName: '', companyName: '', companyLegalName: '', companyTaxNumber: '', companyTaxOffice: '', companyPhone: '', companyEmail: '',
    branchCode: '', branchName: '', branchCity: '', branchDistrict: '', branchAddress: '', branchPhone: '',
    adminUsername: '', adminEmail: '', adminPassword: '', adminFirstName: '', adminLastName: '',
    subscriptionProductId: '', subscriptionStartsAt: datetimeLocal(new Date())
  }
}
const steps = ['Organizasyon', 'İlk Şube', 'İlk Yönetici', 'Abonelik', 'Özet']

export function PlatformOrganizationCreatePage(): React.JSX.Element {
  const { platformUser } = useAuth()
  const [initial] = useState(createEmptyForm)
  const [form, setForm] = useState(initial)
  const [step, setStep] = useState(0)
  const [products, setProducts] = useState<PlatformProduct[]>([])
  const [catalogLoading, setCatalogLoading] = useState(true)
  const [preview, setPreview] = useState<AssignmentPreview | null>(null)
  const [previewLoading, setPreviewLoading] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [result, setResult] = useState<PlatformProvisioningResponse | null>(null)
  const stepTitle = useRef<HTMLHeadingElement>(null)
  const dirty = useMemo(() => JSON.stringify(form) !== JSON.stringify(initial), [form, initial])
  const { setDirty } = useUnsavedChanges(dirty && !result)
  useEffect(() => {
    if (!platformUser) return
    let live = true
    platformApi.products(true).then(data => { if (live) setProducts(data) }).catch(caught => { if (live) setError(platformError(caught, 'Paketler yüklenemedi.')) }).finally(() => { if (live) setCatalogLoading(false) })
    return () => { live = false }
  }, [platformUser])
  useEffect(() => { stepTitle.current?.focus() }, [step])
  useEffect(() => {
    setPreview(null)
    if (!form.subscriptionProductId || !Number.isFinite(Date.parse(form.subscriptionStartsAt))) return
    let live = true
    setPreviewLoading(true)
    platformApi.preview(form.subscriptionProductId, toIso(form.subscriptionStartsAt)).then(data => { if (live) { setPreview(data); setError(null) } })
      .catch(caught => { if (live) setError(platformError(caught, 'Paket koşulları yüklenemedi.')) }).finally(() => { if (live) setPreviewLoading(false) })
    return () => { live = false }
  }, [form.subscriptionProductId, form.subscriptionStartsAt])
  if (!platformUser) return <Navigate to="/app" replace />
  const assignableProducts = products.filter(product => product.currentPrice !== null)
  const field = (name: keyof typeof form) => ({ value: form[name], onChange: (event: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement>) => setForm(old => ({ ...old, [name]: event.target.value })) })
  function formProblems(): string | null {
    const labels: Record<string, string> = {
      organizationName: 'Organizasyon adı', companyName: 'Şirket adı', companyLegalName: 'Şirket unvanı', companyTaxNumber: 'Şirket vergi no',
      companyPhone: 'Şirket telefonu', companyEmail: 'Şirket e-postası', branchName: 'Şube adı', branchCity: 'Şube şehri',
      branchDistrict: 'Şube ilçesi', branchAddress: 'Şube adresi', branchPhone: 'Şube telefonu', adminEmail: 'Yönetici e-postası',
      adminFirstName: 'Yönetici adı', adminLastName: 'Yönetici soyadı', adminPassword: 'İlk giriş parolası'
    }
    const problems = validateFields(form as unknown as Record<string, string>, {
      organizationName: [rules.text], companyName: [rules.text], companyLegalName: [rules.text], companyTaxNumber: [rules.taxNumber],
      companyPhone: [rules.phone], companyEmail: [rules.email], branchName: [rules.text], branchCity: [rules.text],
      branchDistrict: [rules.text], branchAddress: [rules.text], branchPhone: [rules.phone], adminEmail: [rules.email],
      adminFirstName: [rules.text], adminLastName: [rules.text]
    })
    const weak = form.adminPassword ? passwordViolation(form.adminPassword, form.adminUsername.trim()) : null
    if (weak) problems.adminPassword = weak
    const entries = Object.entries(problems)
    return entries.length ? entries.map(([key, message]) => `${labels[key] ?? key}: ${message}`).join(' ') : null
  }
  async function submit(): Promise<void> {
    const problems = formProblems()
    if (problems) { setError(problems); return }
    if (step < 4) {
      if (step === 3 && (!preview || previewLoading)) return
      setStep(old => old + 1); setError(null); return
    }
    if (!preview || busy) return
    setBusy(true); setError(null)
    try {
      const created = await platformApi.provision({
        ...form, subscriptionStartsAt: toIso(form.subscriptionStartsAt),
        companyLegalName: text(form.companyLegalName), companyTaxNumber: text(form.companyTaxNumber), companyTaxOffice: text(form.companyTaxOffice), companyPhone: text(form.companyPhone), companyEmail: text(form.companyEmail),
        branchDistrict: text(form.branchDistrict), branchAddress: text(form.branchAddress), branchPhone: text(form.branchPhone), adminEmail: text(form.adminEmail)
      })
      setForm(old => ({ ...old, adminPassword: '' })); setResult(created); setDirty(false)
    } catch (caught) { setForm(old => ({ ...old, adminPassword: '' })); setStep(2); setError(platformError(caught, 'Organizasyon oluşturulamadı. Parolayı yeniden girip bilgileri kontrol edin.')) }
    finally { setBusy(false) }
  }
  if (result) return <div className="feature-page platform-page">
    <header className="page-header"><div><p className="eyebrow">Platform</p><h1>Organizasyon Oluşturuldu</h1><p>{form.organizationName} kullanıma hazır.</p></div><Link className="primary-link" to={`/app/platform/organizations/${result.organizationId}`}>Organizasyonu Görüntüle</Link></header>
    <section className="form-card platform-summary"><h2>İlk Giriş Bilgileri</h2><dl className="platform-details"><div><dt>Organizasyon Kodu</dt><dd>{form.organizationCode.toUpperCase()}</dd></div><div><dt>Yönetici</dt><dd>{form.adminUsername}</dd></div><div><dt>Paket</dt><dd>{result.subscription.productName}</dd></div><div><dt>Abonelik Dönemi</dt><dd>{dateLabel(result.subscription.startsAt)} → {dateLabel(result.subscription.endsAt)}</dd></div></dl><p>Yönetici, belirlediğiniz parola ve organizasyon koduyla HAL ERP giriş ekranını kullanabilir.</p></section>
  </div>
  return <div className="feature-page platform-page">
    <header className="page-header"><div><p className="eyebrow">Platform</p><div className="title-row"><h1>Organizasyon Oluştur</h1><InfoTip align="start" text="İşletme, ilk şube, yönetici ve abonelik bilgilerini tamamlayın." /></div></div><Link className="secondary-link" to="/app/platform/organizations">Listeye Dön</Link></header>
    <ol className="platform-stepper" aria-label="Organizasyon oluşturma adımları">{steps.map((label, index) => <li key={label} aria-current={step === index ? 'step' : undefined}><span>{index + 1}</span>{label}</li>)}</ol>
    {error && <div className="page-error" role="alert">{error}</div>}
    <form className="platform-wizard" onSubmit={event => { event.preventDefault(); void submit() }}>
      <section className="form-card"><div className="section-heading"><h2 ref={stepTitle} tabIndex={-1}>{steps[step]}</h2></div>
        {step === 0 && <div className="form-grid">
          <label>Organizasyon Kodu<input maxLength={50} {...field('organizationCode')} required /></label><label>Organizasyon Adı<input maxLength={150} {...field('organizationName')} required /></label>
          <label>Şirket Adı<input maxLength={150} {...field('companyName')} required /></label><label>Ticari Unvan<input maxLength={200} {...field('companyLegalName')} /></label>
          <label>Vergi Numarası<input maxLength={20} {...field('companyTaxNumber')} /></label><label>Vergi Dairesi<input maxLength={100} {...field('companyTaxOffice')} /></label>
          <label>Telefon<input maxLength={30} {...field('companyPhone')} /></label><label>E-posta<input type="email" maxLength={150} {...field('companyEmail')} /></label>
        </div>}
        {step === 1 && <div className="form-grid">
          <label>Şube Kodu<input maxLength={50} {...field('branchCode')} required /></label><label>Şube Adı<input maxLength={150} {...field('branchName')} required /></label>
          <label>Şehir<input maxLength={100} {...field('branchCity')} required /></label><label>İlçe<input maxLength={100} {...field('branchDistrict')} /></label>
          <label>Telefon<input maxLength={30} {...field('branchPhone')} /></label><label>Adres<textarea rows={2} maxLength={500} {...field('branchAddress')} /></label>
        </div>}
        {step === 2 && <div className="form-grid">
          <label>Kullanıcı Adı<input maxLength={100} {...field('adminUsername')} required /></label><label>E-posta<input type="email" maxLength={150} {...field('adminEmail')} /></label>
          <label>Ad<input maxLength={100} {...field('adminFirstName')} required /></label><label>Soyad<input maxLength={100} {...field('adminLastName')} required /></label>
          <label>İlk Giriş Parolası<PasswordInput minLength={10} maxLength={64} autoComplete="new-password" {...field('adminPassword')} required /></label>
        </div>}
        {step === 3 && <div className="platform-summary">
          {catalogLoading ? <p role="status">Paketler yükleniyor…</p> : !assignableProducts.length ? <div className="empty-state"><strong>Atanabilecek aktif paket bulunamadı.</strong><p>Önce Paketler ekranından bir paket ve geçerli fiyat oluşturup aktifleştirin.</p><Link className="secondary-link" to="/app/platform/subscriptions">Paketlere Git</Link></div> : <>
            <div className="form-grid"><label className="platform-span">Abonelik Paketi<select required {...field('subscriptionProductId')}><option value="">Paket seçin</option>{assignableProducts.map(p => <option key={p.id} value={p.id}>{p.name} — {priceLabel(p.currentPrice)}</option>)}</select></label>
              <label>Başlangıç<input type="datetime-local" required max={datetimeLocal(new Date())} {...field('subscriptionStartsAt')} /></label></div>
            {previewLoading ? <p>Paket koşulları hesaplanıyor…</p> : preview && <CommercialSummary preview={preview} />}
          </>}
        </div>}
        {step === 4 && preview && <div className="platform-summary"><dl className="platform-details">
          <div><dt>Organizasyon</dt><dd>{form.organizationName} · {form.organizationCode}</dd></div><div><dt>Şirket</dt><dd>{form.companyName}</dd></div>
          <div><dt>İlk Şube</dt><dd>{form.branchCode} · {form.branchName} · {form.branchCity}</dd></div><div><dt>İlk Yönetici</dt><dd>{form.adminFirstName} {form.adminLastName} · {form.adminUsername}</dd></div>
        </dl><CommercialSummary preview={preview} /><p className="muted">Oluşturduğunuzda tüm bilgiler birlikte kaydedilir. Paket ve fiyat koşulları kayıt sırasında yeniden doğrulanır.</p></div>}
      </section>
      <footer className="platform-wizard-actions"><button type="button" className="secondary-button" disabled={busy || step === 0} onClick={() => setStep(old => old - 1)}>Geri</button><span>{step + 1} / {steps.length}</span>
        <button className="primary-button compact" type="submit" disabled={busy || (step >= 3 && (!preview || previewLoading))}>{busy ? 'Oluşturuluyor…' : step === 4 ? 'Organizasyonu Oluştur' : step === 3 ? 'Özeti Gör' : 'Devam'}</button>
      </footer>
    </form>
  </div>
}

function CommercialSummary({ preview }: { preview: AssignmentPreview }): React.JSX.Element {
  return <div className="platform-commercial-summary"><strong>{preview.product.name} · {subscriptionDurationLabel(preview.product.durationValue, preview.product.durationUnit)}</strong><p>{priceLabel(preview.product.currentPrice)}</p>
    {preview.product.currentPrice && <small>KDV dahil: {money(preview.product.currentPrice.grossAmount)}</small>}
    <p>{dateLabel(preview.startsAt)} → {dateLabel(preview.endsAt)}</p></div>
}
function text(value: string): string | null { return value.trim() || null }
