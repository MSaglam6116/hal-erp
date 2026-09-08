import { BusinessNumberField } from '../../../shared/BusinessNumberField'
import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../../../auth/AuthContext'
import { formatMoney } from '../../../shared/format'
import type { AccessibleBranch } from '../../../auth/types'
import { decimalExceeds, paymentMethodLabels } from '../format'
import type { PaymentMethod, TreasuryAccountResponse, TreasuryAccountType } from '../types'
import { DocumentSummary } from '../../../shared/DocumentSummary'
import { subtractMoney } from '../../../shared/documentMath'

interface TransactionValues { amount: string; date: string; paymentMethod: PaymentMethod; treasuryAccountId: string; referenceNumber: string; notes: string }
interface Props {
  kind: 'collection' | 'payment'; branch: AccessibleBranch; balance: string | number; busy: boolean
  error: string | null; treasuryAccounts: TreasuryAccountResponse[]; accountsLoading: boolean; onClose: () => void; onSubmit: (values: TransactionValues) => void
}
const paymentMethods = Object.keys(paymentMethodLabels) as PaymentMethod[]

export function TransactionDialog({ kind, branch, balance, busy, error, treasuryAccounts, accountsLoading, onClose, onSubmit }: Props): React.JSX.Element {
  const roles = useAuth().currentUser?.roles ?? []
  const canCreateAccount = roles.includes('ORG_ADMIN') || roles.includes('MANAGER')
  const [amount, setAmount] = useState('')
  const [date, setDate] = useState(localToday())
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>('CASH')
  const [treasuryAccountId, setTreasuryAccountId] = useState('')
  const [referenceNumber, setReferenceNumber] = useState('')
  const [notes, setNotes] = useState('')
  const [validation, setValidation] = useState<string | null>(null)
  const amountRef = useRef<HTMLInputElement>(null)
  const title = kind === 'collection' ? 'Tahsilat Al' : 'Müstahsile Ödeme Yap'

  useEffect(() => { amountRef.current?.focus() }, [])
  useEffect(() => {
    const handler = (event: KeyboardEvent): void => { if (event.key === 'Escape' && !busy) onClose() }
    window.addEventListener('keydown', handler); return () => window.removeEventListener('keydown', handler)
  }, [busy, onClose])

  function submit(event: React.FormEvent): void {
    event.preventDefault(); setValidation(null)
    if (!/^\d+(\.\d{1,2})?$/.test(amount) || !/[1-9]/.test(amount)) { setValidation('Tutar sıfırdan büyük ve en fazla 2 ondalık olmalıdır.'); return }
    if (!date) { setValidation('İşlem tarihi zorunludur.'); return }
    if (!treasuryAccountId) { setValidation('Kasa / Hesap seçimi zorunludur.'); return }
    onSubmit({ amount, date, paymentMethod, treasuryAccountId, referenceNumber, notes })
  }
  const compatibleAccounts = treasuryAccounts.filter(account => account.accountType === compatibleType(paymentMethod))
  const overpayment = amount && /^[0-9]+(\.[0-9]{1,2})?$/.test(amount) && !String(balance).startsWith('-') && decimalExceeds(amount, balance)
  const projectedBalance = subtractMoney(balance, amount)
  return <div className="modal-backdrop" role="presentation" onMouseDown={event => { if (event.target === event.currentTarget && !busy) onClose() }}>
    <form className="transaction-dialog" role="dialog" aria-modal="true" aria-labelledby="transaction-title" onSubmit={submit}>
      <div><p className="eyebrow">Cari İşlem</p><h2 id="transaction-title">{title}</h2><p className="branch-posting">İşlem şubesi: <strong>{branch.code} · {branch.name}</strong></p></div>
      {(error || validation) && <div className="page-error" role="alert">{error || validation}</div>}
      <div className="transaction-form"><BusinessNumberField label={kind === 'collection' ? 'Tahsilat No' : 'Ödeme No'} />
        <label className="field">Tutar<input ref={amountRef} inputMode="decimal" value={amount} disabled={busy} onChange={event => setAmount(normalizeMoney(event.target.value))} placeholder="0,00" /></label>
        <label className="field">Tarih<input type="date" value={date} disabled={busy} onChange={event => setDate(event.target.value)} /></label>
        <label className="field">Ödeme yöntemi<select value={paymentMethod} disabled={busy} onChange={event => { setPaymentMethod(event.target.value as PaymentMethod); setTreasuryAccountId('') }}>{paymentMethods.map(method => <option key={method} value={method}>{paymentMethodLabels[method]}</option>)}</select></label>
        <label className="field">Kasa / Hesap<select value={treasuryAccountId} disabled={busy || accountsLoading} onChange={event => setTreasuryAccountId(event.target.value)}><option value="">{accountsLoading ? 'Hesaplar yükleniyor…' : 'Seçiniz'}</option>{compatibleAccounts.map(account => <option key={account.id} value={account.id}>{account.code} · {treasuryTypeLabels[account.accountType]} · {account.branchId ? `${account.branchCode} Şube` : 'Organizasyon Geneli'} · {formatMoney(account.currentBalance)}</option>)}</select></label>
        <label className="field">Dış belge / banka referansı (isteğe bağlı)<input value={referenceNumber} maxLength={100} disabled={busy} onChange={event => setReferenceNumber(event.target.value)} /></label>
        <label className="field notes-field">Notlar<textarea rows={2} value={notes} maxLength={500} disabled={busy} onChange={event => setNotes(event.target.value)} /></label>
      </div>
      <DocumentSummary title="Cari Bakiye Özeti" note="İşlem sonrası kesin bakiye, kayıt tamamlandıktan sonra cari hareket defterinden yeniden hesaplanır." rows={[
        {label:kind==='collection'?'Mevcut müşteri alacağı':'Mevcut müstahsil borcu',value:formatMoney(balance)},
        {label:kind==='collection'?'Tahsilat tutarı':'Ödeme tutarı',value:amount?formatMoney(amount):'—'},
        {label:'Beklenen işlem sonrası bakiye',value:projectedBalance?formatMoney(projectedBalance):'—',prominent:true}
      ]}/>
      {!accountsLoading && compatibleAccounts.length === 0 && <div className="readonly-note">Bu ödeme yöntemi için kullanılabilir aktif Kasa/Hesap bulunmuyor. {canCreateAccount ? <Link to="/app/treasury/new">Kasa / Hesap Oluştur</Link> : 'Bir yönetici tarafından hesap tanımlanması gerekiyor.'}</div>}
      {overpayment && <div className="overpayment-warning">{kind === 'collection' ? 'Tahsilat mevcut bakiyeyi aşıyor ve müşteri lehine avans bakiyesi oluşturacak.' : 'Bu ödeme mevcut borcu aşacak ve müstahsil için avans/fazla ödeme bakiyesi oluşturacak.'}</div>}
      <div className="dialog-actions"><button className="secondary-button" type="button" disabled={busy} onClick={onClose}>Vazgeç</button><button className="primary-button compact" type="submit" disabled={busy || accountsLoading || compatibleAccounts.length === 0}>{busy ? 'Kaydediliyor…' : title}</button></div>
    </form>
  </div>
}
function normalizeMoney(value: string): string { return value.replace(',', '.').replace(/[^\d.]/g, '').replace(/(\..*)\./g, '$1') }
function localToday(): string { const now = new Date(); const offset = now.getTimezoneOffset() * 60_000; return new Date(now.getTime() - offset).toISOString().slice(0, 10) }
function compatibleType(method: PaymentMethod): TreasuryAccountType { return method === 'CASH' ? 'CASH' : method === 'BANK_TRANSFER' ? 'BANK' : method === 'CREDIT_CARD' ? 'POS' : 'OTHER' }
const treasuryTypeLabels: Record<TreasuryAccountType,string> = { CASH:'Kasa', BANK:'Banka', POS:'POS', OTHER:'Diğer' }
