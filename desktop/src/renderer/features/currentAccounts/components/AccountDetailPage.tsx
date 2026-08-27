import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ApiClientError } from '../../../api/client'
import { useAuth } from '../../../auth/AuthContext'
import { ConfirmDialog } from '../../../shared/ConfirmDialog'
import { currentAccountsApi } from '../api'
import type { CustomerResponse, FinancialMovementResponse, PartyBalanceResponse, PartyType, ProducerResponse } from '../types'
import { BalanceCard } from './BalanceCard'
import { FinancialMovementTable } from './FinancialMovementTable'
import { TransactionDialog } from './TransactionDialog'

type Party = CustomerResponse | ProducerResponse
export function AccountDetailPage({ type }: { type: PartyType }): React.JSX.Element {
  const params = useParams(); const partyId = type === 'CUSTOMER' ? params.customerId : params.producerId
  const { currentUser, selectedBranch } = useAuth()
  const [party, setParty] = useState<Party | null>(null)
  const [balance, setBalance] = useState<PartyBalanceResponse | null>(null)
  const [movements, setMovements] = useState<FinancialMovementResponse[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)
  const [dialogOpen, setDialogOpen] = useState(false)
  const [dialogError, setDialogError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [cancelMovement, setCancelMovement] = useState<FinancialMovementResponse | null>(null)
  const canMutate = currentUser?.roles.some(role => ['ORG_ADMIN','MANAGER','CASHIER'].includes(role)) ?? false
  const customer = type === 'CUSTOMER'

  const load = useCallback(async () => {
    if (!partyId) return
    setLoading(true); setError(null)
    try {
      const result = customer ? await Promise.all([currentAccountsApi.customer(partyId), currentAccountsApi.customerBalance(partyId), currentAccountsApi.customerMovements(partyId)])
        : await Promise.all([currentAccountsApi.producer(partyId), currentAccountsApi.producerBalance(partyId), currentAccountsApi.producerMovements(partyId)])
      setParty(result[0]); setBalance(result[1]); setMovements(result[2])
    } catch (caught) { setError(errorMessage(caught)); setParty(null) }
    finally { setLoading(false) }
  }, [partyId, customer])
  useEffect(() => { void load() }, [load])
  useEffect(() => { setDialogOpen(false); setDialogError(null) }, [selectedBranch?.id])

  async function submit(values: { amount: string; date: string; paymentMethod: import('../types').PaymentMethod; referenceNumber: string; notes: string }): Promise<void> {
    if (!partyId || !selectedBranch) return
    setBusy(true); setDialogError(null); setSuccess(null)
    try {
      if (customer) await currentAccountsApi.createCollection(partyId, { branchId: selectedBranch.id, amount: values.amount, collectionDate: values.date, paymentMethod: values.paymentMethod, referenceNumber: values.referenceNumber.trim() || null, notes: values.notes.trim() || null })
      else await currentAccountsApi.createPayment(partyId, { branchId: selectedBranch.id, amount: values.amount, paymentDate: values.date, paymentMethod: values.paymentMethod, referenceNumber: values.referenceNumber.trim() || null, notes: values.notes.trim() || null })
      setDialogOpen(false); setSuccess(customer ? 'Tahsilat başarıyla kaydedildi.' : 'Müstahsil ödemesi başarıyla kaydedildi.'); await load()
    } catch (caught) { setDialogError(errorMessage(caught)) }
    finally { setBusy(false) }
  }

  async function cancel(): Promise<void> {
    if (!cancelMovement) return
    setBusy(true); setError(null); setSuccess(null)
    try {
      if (customer) await currentAccountsApi.cancelCollection(cancelMovement.referenceId)
      else await currentAccountsApi.cancelPayment(cancelMovement.referenceId)
      setCancelMovement(null); setSuccess(customer ? 'Tahsilat ters kayıtla iptal edildi.' : 'Ödeme ters kayıtla iptal edildi.'); await load()
    } catch (caught) { setError(errorMessage(caught)); setCancelMovement(null) }
    finally { setBusy(false) }
  }

  const listPath = `/app/current-accounts/${customer ? 'customers' : 'producers'}`
  if (loading && !party) return <div className="feature-page"><div className="loading-state page-loading">Cari hesap yükleniyor…</div></div>
  if (!party || !balance) return <div className="feature-page"><header className="page-header"><h1>Cari Hesap</h1><Link className="secondary-link" to={listPath}>Listeye Dön</Link></header>{error && <div className="page-error">{error}</div>}</div>
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">{customer ? 'Müşteri Carisi' : 'Müstahsil Carisi'}</p><h1>{party.name}</h1><p>{partyType(party)} · {[party.city,party.district].filter(Boolean).join(' / ') || 'Konum belirtilmemiş'}</p></div>
    <div className="toolbar-actions"><Link className="secondary-link" to={listPath}>Listeye Dön</Link><button className="secondary-button" disabled={loading} onClick={() => void load()}>Yenile</button>{canMutate && <button className="primary-button compact" disabled={!selectedBranch || !party.active} title={!party.active ? 'Pasif cari taraf için yeni işlem oluşturulamaz.' : !selectedBranch ? 'İşlem için şube gereklidir.' : undefined} onClick={() => { setDialogError(null); setDialogOpen(true) }}>{customer ? 'Tahsilat Al' : 'Müstahsile Ödeme Yap'}</button>}</div></header>
    {error && <div className="page-error" role="alert">{error}</div>}{success && <div className="success-message" role="status">{success}</div>}
    <BalanceCard type={type} balance={balance.balance} />
    <div className="organization-notice">Cari bakiye organizasyon genelindeki hareketlerden hesaplanır. Yeni işlemler seçili şube üzerinden kaydedilir.</div>
    <section className="detail-section"><div className="section-heading"><div><h2>Finansal hareketler</h2><p>Satış, mal kabul, tahsilat, ödeme ve ters kayıt geçmişi.</p></div></div>
      <FinancialMovementTable movements={movements} type={type} canMutate={canMutate} cancellingId={cancelMovement?.id ?? null} onCancel={setCancelMovement} /></section>
    {canMutate && !selectedBranch && <div className="readonly-note">Tahsilat veya ödeme kaydetmek için erişilebilir bir şube gereklidir.</div>}
    {canMutate && !party.active && <div className="readonly-note">Bu cari taraf pasiftir; yeni tahsilat veya ödeme kaydedilemez.</div>}
    {dialogOpen && selectedBranch && <TransactionDialog kind={customer ? 'collection' : 'payment'} branch={selectedBranch} balance={balance.balance} busy={busy} error={dialogError} onClose={() => setDialogOpen(false)} onSubmit={values => void submit(values)} />}
    {cancelMovement && <ConfirmDialog title={customer ? 'Tahsilat iptal edilsin mi?' : 'Ödeme iptal edilsin mi?'} confirmLabel={customer ? 'Tahsilatı İptal Et' : 'Ödemeyi İptal Et'} busyLabel="İptal ediliyor…" danger busy={busy} onClose={() => setCancelMovement(null)} onConfirm={() => void cancel()}><p>Orijinal işlem korunacak, yeni bir ters kayıt oluşturulacak ve bakiye ledger hareketlerinden yeniden hesaplanacaktır.</p></ConfirmDialog>}
  </div>
}
function partyType(party: Party): string { const type = 'customerType' in party ? party.customerType : party.producerType; return type === 'COMPANY' ? 'Tüzel Kişi' : 'Gerçek Kişi' }
function errorMessage(error: unknown): string { if (error instanceof ApiClientError) { if (error.details.status === 403) return 'Bu cari işlem için yetkiniz bulunmuyor.'; if (error.details.status === 404) return 'Cari taraf bulunamadı.'; return error.details.message } return 'Cari işlem tamamlanamadı.' }
