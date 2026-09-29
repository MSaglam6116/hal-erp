import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'

import { useAuth } from '../../auth/AuthContext'
import { BusinessNumberField } from '../../shared/BusinessNumberField'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { DocumentSummary } from '../../shared/DocumentSummary'
import { addMoney, subtractMoney } from '../../shared/documentMath'
import { formatMoney } from '../../shared/format'
import { InfoTip } from '../../shared/InfoTip'
import { useNotify } from '../../shared/notifications'
import { useCreateSubmission } from '../../shared/useCreateSubmission'
import { useSubmissionLock } from '../../shared/useSubmissionLock'
import { useUnsavedChanges } from '../../shared/UnsavedChangesContext'
import { RouteIdentityGuard } from '../definitions/routeIdentity'
import { treasuryApi } from './api'
import { canAdminTreasury, localToday, TreasuryAccess, treasuryError } from './shared'
import type { TreasuryAccount } from './types'

type SelectorState = 'loading' | 'ready' | 'error'

export function NewTreasuryTransferPage(): React.JSX.Element {
  const notify = useNotify()
  const submission = useCreateSubmission()
  const { currentUser } = useAuth()
  const admin = canAdminTreasury(currentUser?.roles ?? [])
  const navigate = useNavigate()
  const [accounts, setAccounts] = useState<TreasuryAccount[]>([])
  const [selectorState, setSelectorState] = useState<SelectorState>('loading')
  const [loadRevision, setLoadRevision] = useState(0)
  const [form, setForm] = useState({ sourceAccountId: '', destinationAccountId: '', amount: '', transferDate: localToday(), notes: '' })
  const [confirm, setConfirm] = useState(false)
  const [busy, setBusy] = useSubmissionLock()
  const [error, setError] = useState<string | null>(null)
  const loadIdentity = useRef(new RouteIdentityGuard())
  const loadKey = String(loadRevision)
  loadIdentity.current.routeTo(loadKey)

  const loadAccounts = useCallback(async () => {
    const request = loadIdentity.current.request(loadKey)
    setSelectorState('loading'); setAccounts([]); setConfirm(false); setError(null)
    setForm(current => ({ ...current, sourceAccountId: '', destinationAccountId: '' }))
    try {
      const rows = await treasuryApi.list({ branchId: '', accountType: '', active: 'true' })
      if (request.isCurrent()) { setAccounts(rows); setSelectorState('ready') }
    } catch (caught) {
      if (request.isCurrent()) {
        setSelectorState('error')
        setError(treasuryError(caught, 'Hesap seçenekleri yüklenemedi.'))
      }
    }
  }, [loadKey])

  useEffect(() => { void loadAccounts() }, [loadAccounts])

  const dirty = Object.entries(form).some(([key, value]) => key === 'transferDate' ? value !== localToday() : Boolean(value))
  const { setDirty } = useUnsavedChanges(dirty)
  if (!admin) return <Navigate to="/app/treasury/transfers" replace />

  async function save(): Promise<void> {
    const source = accounts.find(account => account.id === form.sourceAccountId)
    const destination = accounts.find(account => account.id === form.destinationAccountId)
    if (selectorState !== 'ready' || !source || !destination || !setBusy(true)) return
    try {
      const payload = { ...form, notes: form.notes.trim() || null }
      const transfer = await submission.execute(payload, key => treasuryApi.createTransfer(payload, key))
      setDirty(false); notify.success('Transfer kaydedildi.')
      navigate(`/app/treasury/transfers/${transfer.id}`, { replace: true })
    } catch (caught) {
      setError(treasuryError(caught, 'Transfer oluşturulamadı.')); setConfirm(false)
    } finally { setBusy(false) }
  }

  function submit(event: FormEvent): void {
    event.preventDefault()
    if (selectorState !== 'ready') return setError('Hesap seçenekleri başarıyla yüklenmeden transfer oluşturulamaz.')
    const source = accounts.find(account => account.id === form.sourceAccountId)
    const destination = accounts.find(account => account.id === form.destinationAccountId)
    if (!source || !destination || source.id === destination.id || Number(form.amount) <= 0) {
      return setError('Farklı kaynak/hedef hesaplar ve pozitif tutar zorunludur.')
    }
    setConfirm(true)
  }

  const source = accounts.find(account => account.id === form.sourceAccountId)
  const destination = accounts.find(account => account.id === form.destinationAccountId)
  const projectedSource = source ? subtractMoney(source.currentBalance, form.amount) : null
  const projectedDestination = destination ? addMoney(destination.currentBalance, form.amount) : null

  return <TreasuryAccess><div className="feature-page treasury-transfer-page">
    <header className="page-header"><div><p className="eyebrow">Finans Operasyonları</p><div className="title-row"><h1>Yeni Hesap Transferi</h1><InfoTip align="start" text="Kaynak ve hedef hesap arasında kontrollü bakiye aktarımı" /></div></div></header>
    {error && <div className="page-error" role="alert"><span>{error}</span>{selectorState === 'error' && <button type="button" onClick={() => setLoadRevision(value => value + 1)}>Tekrar Dene</button>}</div>}
    <form className="form-card definition-form treasury-transfer-form" onSubmit={submit}>
      <div className="form-section-heading"><span>01</span><div><strong>Transfer Kimliği</strong><small>Sistem referansı ve işlem tarihi</small></div></div>
      <BusinessNumberField label="Transfer No" />
      <label className="field">Tarih *<input type="date" value={form.transferDate} onChange={event => setForm({ ...form, transferDate: event.target.value })} /></label>
      <div className="form-section-heading"><span>02</span><div><strong>Hesap Akışı</strong><small>Nereden, nereye ve ne kadar?</small></div></div>
      {selectorState === 'loading' && <p className="loading-state" role="status">Hesap seçenekleri yükleniyor…</p>}
      {selectorState === 'ready' && accounts.length === 0 && <p className="empty-state">Transfer için kullanılabilir etkin hesap bulunmuyor.</p>}
      <label className="field transfer-source">Kaynak Hesap *<select disabled={selectorState !== 'ready'} value={form.sourceAccountId} onChange={event => setForm({ ...form, sourceAccountId: event.target.value })}><option value="">Seçiniz</option>{accounts.map(account => <option key={account.id} value={account.id}>{account.code} · {formatMoney(account.currentBalance)}</option>)}</select></label>
      <label className="field transfer-destination">Hedef Hesap *<select disabled={selectorState !== 'ready'} value={form.destinationAccountId} onChange={event => setForm({ ...form, destinationAccountId: event.target.value })}><option value="">Seçiniz</option>{accounts.filter(account => account.id !== form.sourceAccountId).map(account => <option key={account.id} value={account.id}>{account.code} · {formatMoney(account.currentBalance)}</option>)}</select></label>
      <label className="field transfer-amount">Tutar *<input inputMode="decimal" value={form.amount} onChange={event => setForm({ ...form, amount: event.target.value.replace(',', '.') })} /></label>
      <label className="field field-wide">Not<textarea maxLength={500} value={form.notes} onChange={event => setForm({ ...form, notes: event.target.value })} /></label>
      <div className="form-actions"><Link className="secondary-link" to="/app/treasury/transfers">Vazgeç</Link><button className="primary-button compact" disabled={busy || selectorState !== 'ready' || accounts.length === 0}>Transferi Kontrol Et</button></div>
    </form>
    {confirm && source && destination && <ConfirmDialog title="Transfer onayı" confirmLabel="Transferi Gerçekleştir" busy={busy} onClose={() => setConfirm(false)} onConfirm={() => void save()}><p><strong>{source.code}</strong> hesabından <strong>{destination.code}</strong> hesabına {formatMoney(form.amount)} aktarılacak.</p><DocumentSummary title="Bakiye Özeti" note="Kesin bakiyeler transfer sırasında kilitlenen hesap hareketlerinden sunucuda doğrulanır." rows={[{ label: `${source.code} mevcut`, value: formatMoney(source.currentBalance) }, { label: `${source.code} beklenen`, value: projectedSource ? formatMoney(projectedSource) : '—' }, { label: `${destination.code} mevcut`, value: formatMoney(destination.currentBalance) }, { label: `${destination.code} beklenen`, value: projectedDestination ? formatMoney(projectedDestination) : '—', prominent: true }]} /><p>Bu işlem kaynak ve hedef hesapta değiştirilemez karşılıklı hareketler oluşturur.</p></ConfirmDialog>}
  </div></TreasuryAccess>
}
