import { RefreshButton } from '../../../shared/RefreshButton'
import { PrintSignatures } from '../../../shared/PrintSignatures'
import { KeyFigures } from '../../../shared/KeyFigures'
import { usePopover } from '../../../shared/usePopover'
import { ExportMenu } from '../../../shared/ExportMenu'
import { PrintLetterhead } from '../../../shared/PrintLetterhead'
import { movementLabel } from '../format'
import { collectAllPages } from '../../../shared/pagination'
import { localDateString } from '../../../shared/dateRanges'
import { useCreateSubmission } from '../../../shared/useCreateSubmission'
import { useSubmissionLock } from '../../../shared/useSubmissionLock'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ApiClientError } from '../../../api/client'
import { useAuth } from '../../../auth/AuthContext'
import { ConfirmDialog } from '../../../shared/ConfirmDialog'
import { currentAccountsApi } from '../api'
import type { CustomerResponse, FinancialMovementResponse, FinancialMovementType, FinancialStatementResponse, PartyBalanceResponse, PartyType, ProducerResponse, TreasuryAccountResponse } from '../types'
import { formatMoney } from '../../../shared/format'
import { BalanceCard } from './BalanceCard'
import { FinancialMovementTable } from './FinancialMovementTable'
import { TransactionDialog } from './TransactionDialog'
import { useNotify } from '../../../shared/notifications'
import { InfoTip } from '../../../shared/InfoTip'
import { identityKey, RouteIdentityGuard } from '../../definitions/routeIdentity'

type Party = CustomerResponse | ProducerResponse
export function AccountDetailPage({ type }: { type: PartyType }): React.JSX.Element {
  const submission = useCreateSubmission()
  const params = useParams(); const partyId = type === 'CUSTOMER' ? params.customerId : params.producerId
  const { currentUser, selectedBranch } = useAuth()
  const [party, setParty] = useState<Party | null>(null)
  const [loadedContext, setLoadedContext] = useState('')
  const [balance, setBalance] = useState<PartyBalanceResponse | null>(null)
  const [statement, setStatement] = useState<FinancialStatementResponse | null>(null)
  const [filters, setFilters] = useState<{ from: string; to: string; movementType: FinancialMovementType | '' }>({ from: '', to: '', movementType: '' })
  const [appliedFilters, setAppliedFilters] = useState(filters)
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const notify = useNotify(); const setSuccess = (message: string | null): void => { if (message) notify.success(message) }
  const [dialogOpen, setDialogOpen] = useState(false)
  const [dialogError, setDialogError] = useState<string | null>(null)
  const [busy, setBusy] = useSubmissionLock()
  const [treasuryAccounts, setTreasuryAccounts] = useState<TreasuryAccountResponse[]>([])
  const [accountsLoading, setAccountsLoading] = useState(false)
  const [cancelMovement, setCancelMovement] = useState<FinancialMovementResponse | null>(null)
  // While a PDF is prepared the statement shows every movement of the period instead of one page.
  const [printRows, setPrintRows] = useState<FinancialMovementResponse[] | null>(null)
  const canMutate = currentUser?.roles.some(role => ['ORG_ADMIN','MANAGER','CASHIER'].includes(role)) ?? false
  const customer = type === 'CUSTOMER'
  const identity=useRef(new RouteIdentityGuard()),contextKey=identityKey(type,partyId,selectedBranch?.id);identity.current.routeTo(contextKey)

  const load = useCallback(async () => {
    if (!partyId) return
    const request=identity.current.request(contextKey);setParty(null);setLoadedContext('');setBalance(null);setStatement(null);setDialogOpen(false);setDialogError(null);setCancelMovement(null);setPrintRows(null);setBusy(false);setLoading(true); setError(null)
    try {
      const statementFilters = { ...appliedFilters, page, size: 25 }
      const result = customer ? await Promise.all([currentAccountsApi.customer(partyId), currentAccountsApi.customerBalance(partyId), currentAccountsApi.customerStatement(partyId, statementFilters)])
        : await Promise.all([currentAccountsApi.producer(partyId), currentAccountsApi.producerBalance(partyId), currentAccountsApi.producerStatement(partyId, statementFilters)])
      if(request.isCurrent()&&result[0].id===partyId){setParty(result[0]);setLoadedContext(contextKey);setBalance(result[1]);setStatement(result[2])}
    } catch (caught) { if(request.isCurrent()){setError(errorMessage(caught));setParty(null)} }
    finally { if(request.isCurrent())setLoading(false) }
  }, [partyId, customer, appliedFilters, page,contextKey,setBusy])
  useEffect(() => { void load() }, [load])
  useEffect(() => { setDialogOpen(false); setDialogError(null) }, [selectedBranch?.id])

  async function openTransactionDialog(): Promise<void> {
    if (!selectedBranch||party?.id!==partyId||loadedContext!==contextKey) return
    const request=identity.current.request(contextKey)
    setDialogError(null); setTreasuryAccounts([]); setAccountsLoading(true); setDialogOpen(true)
    try { const rows=await currentAccountsApi.treasuryAccounts(selectedBranch.id);if(request.isCurrent())setTreasuryAccounts(rows) }
    catch (caught) { if(request.isCurrent())setDialogError(errorMessage(caught)) }
    finally { if(request.isCurrent())setAccountsLoading(false) }
  }

  async function submit(values: { amount: string; date: string; paymentMethod: import('../types').PaymentMethod; treasuryAccountId: string; referenceNumber: string; notes: string }): Promise<void> {
    if (!partyId || !selectedBranch||party?.id!==partyId||loadedContext!==contextKey) return
    const target=party.id,branch=selectedBranch.id,request=identity.current.request(contextKey)
    if (!setBusy(true)) return; setDialogError(null); setSuccess(null)
    try {
      const saved = await submission.execute({partyId:target, branchId:branch, type, values}, key => customer ? currentAccountsApi.createCollection(target, { branchId:branch, treasuryAccountId: values.treasuryAccountId, amount: values.amount, collectionDate: values.date, paymentMethod: values.paymentMethod, referenceNumber: values.referenceNumber.trim() || null, notes: values.notes.trim() || null }, key)
      : currentAccountsApi.createPayment(target, { branchId:branch, treasuryAccountId: values.treasuryAccountId, amount: values.amount, paymentDate: values.date, paymentMethod: values.paymentMethod, referenceNumber: values.referenceNumber.trim() || null, notes: values.notes.trim() || null }, key))
      if(!request.isCurrent())return
      setDialogOpen(false); setSuccess(`${saved.businessNumber} · ${customer ? 'Tahsilat başarıyla kaydedildi.' : 'Müstahsil ödemesi başarıyla kaydedildi.'}`); await load()
    } catch (caught) { if(request.isCurrent())setDialogError(errorMessage(caught)) }
    finally { if(request.isCurrent())setBusy(false) }
  }

  /** Every movement of the filtered period, page by page (the server caps a page at 100). */
  async function fetchAllMovements(): Promise<FinancialMovementResponse[]> {
    if (!partyId||party?.id!==partyId||loadedContext!==contextKey) return []
    const target=party.id,request=identity.current.request(contextKey)
    return collectAllPages(async pageIndex => {
      const filtersForPage = { ...appliedFilters, page: pageIndex, size: 100 }
      const result = customer ? await currentAccountsApi.customerStatement(target, filtersForPage) : await currentAccountsApi.producerStatement(target, filtersForPage)
      if(!request.isCurrent())throw new Error('Cari bağlamı değişti; dışa aktarım iptal edildi.')
      return result.movements
    })
  }
  const filterPopover = usePopover()
  function applyFilters(patch: Partial<typeof filters>): void { const next = { ...filters, ...patch }; setFilters(next); setAppliedFilters(next); setPage(0) }
  const filterCount = (appliedFilters.from || appliedFilters.to ? 1 : 0) + (appliedFilters.movementType ? 1 : 0)
  const periodLabel = appliedFilters.from || appliedFilters.to ? `${appliedFilters.from || '…'} – ${appliedFilters.to || '…'}` : 'Tüm dönem'

  async function cancel(): Promise<void> {
    if (!cancelMovement||party?.id!==partyId||loadedContext!==contextKey) return
    const movement=cancelMovement,request=identity.current.request(contextKey)
    if (!setBusy(true)) return; setError(null); setSuccess(null)
    try {
      if (customer) await currentAccountsApi.cancelCollection(movement.referenceId)
      else await currentAccountsApi.cancelPayment(movement.referenceId)
      if(!request.isCurrent())return
      setCancelMovement(null); setSuccess(customer ? 'Tahsilat ters kayıtla iptal edildi.' : 'Ödeme ters kayıtla iptal edildi.'); await load()
    } catch (caught) { if(request.isCurrent()){setError(errorMessage(caught));setCancelMovement(null)} }
    finally { if(request.isCurrent())setBusy(false) }
  }

  if (loading && (party?.id!==partyId||loadedContext!==contextKey)) return <div className="feature-page"><div className="loading-state page-loading">Cari hesap yükleniyor…</div></div>
  if (!party || party.id!==partyId || loadedContext!==contextKey || !balance) return <div className="feature-page"><header className="page-header"><h1>Cari Hesap</h1></header>{error && <div className="page-error">{error}</div>}</div>
  return <div className="feature-page account-detail-page"><PrintLetterhead title={`${customer ? 'Müşteri' : 'Müstahsil'} Cari Ekstresi`} subtitle={`${party.businessNumber} · ${party.name} · ${periodLabel}`} /><header className="page-header"><div><p className="eyebrow">{customer ? 'Müşteri Carisi' : 'Müstahsil Carisi'}</p><div className="title-row"><h1>{party.businessNumber} · {party.name}</h1><RefreshButton onClick={() => void load()} loading={loading} /></div><p>{partyType(party)} · {[party.city,party.district].filter(Boolean).join(' / ') || 'Konum belirtilmemiş'}</p></div>
    <div className="toolbar-actions">{!customer && partyId && currentUser?.roles.includes('ORG_ADMIN') && <Link className="secondary-link" to={`/app/current-accounts/producers/${partyId}/settlements`}>İcmaller</Link>}{canMutate && <button className="primary-button compact" disabled={!selectedBranch || !party.active} title={!party.active ? 'Pasif cari taraf için yeni işlem oluşturulamaz.' : !selectedBranch ? 'İşlem için şube gereklidir.' : undefined} onClick={() => void openTransactionDialog()}>{customer ? 'Tahsilat Al' : 'Müstahsile Ödeme Yap'}</button>}</div></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    {customer&&(party as CustomerResponse).risk.effectiveStatus!=='NORMAL'&&<div className={`customer-risk-banner ${(party as CustomerResponse).risk.effectiveStatus==='BLOCKED'?'blocked':'warning'}`} role="alert"><strong>{(party as CustomerResponse).risk.effectiveStatus==='BLOCKED'?'⛔ Müşteri satış bloklu.':'⚠ Müşteri risk uyarısında.'}</strong>{(party as CustomerResponse).risk.reason&&<p>{(party as CustomerResponse).risk.reason}</p>}</div>}
    <BalanceCard type={type} balance={balance.balance} />
    <section className="detail-section"><div className="section-heading"><div><h2>Ekstre<InfoTip text="Devir ve kapanış bakiyeleri bütün dönem hareketlerinden sunucu tarafından hesaplanır. Cari bakiye organizasyon genelindeki hareketlerden hesaplanır; yeni işlemler seçili şube üzerinden kaydedilir." /></h2></div><ExportMenu fileName={`cari-ekstre-${party.businessNumber}`} csvHint="Dönemin tüm hareketleri" preparePdf={async () => { setPrintRows(await fetchAllMovements()); return () => setPrintRows(null) }} csvRows={async () => {
        const rows = await fetchAllMovements()
        return [[customer ? 'Müşteri cari ekstresi' : 'Müstahsil cari ekstresi', `${party.businessNumber} · ${party.name}`], ['Dönem', periodLabel], statement ? ['Devir bakiye', statement.openingBalance, 'Kapanış bakiye', statement.closingBalance] : [], [],
          ['Tarih', 'İşlem', 'Açıklama', 'Kaynak', 'Tutar', 'Oluşturma'],
          ...rows.map(row => [row.movementDate, movementLabel(row.movementType), row.description ?? '', row.businessReference ?? row.referenceType, row.amount, row.createdAt])]
      }} /></div>
      <div className="list-filters statement-filters">
        <div className="topbar-menu" ref={filterPopover.ref}>
          <button type="button" className={`filter-button${filterCount > 0 ? ' active' : ''}`} aria-haspopup="dialog" aria-expanded={filterPopover.open} aria-controls="statement-filter-panel" onClick={() => filterPopover.setOpen(value => !value)}>
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M4 5h16l-6 8v5l-4 2v-7L4 5Z" /></svg>
            Filtre{filterCount > 0 && <span className="filter-count" aria-label={`${filterCount} filtre etkin`}>{filterCount}</span>}
          </button>
          {filterPopover.open && <div className="menu-panel filter-panel" id="statement-filter-panel" role="dialog" aria-label="Ekstre filtreleri">
            <p className="menu-caption">Hızlı seçim</p>
            <div className="filter-chip-row">
              {([['Bugün', 0], ['Son 7 gün', 6], ['Son 30 gün', 29]] as const).map(([label, back]) => {
                const active = appliedFilters.from === localDateString(back) && appliedFilters.to === localDateString(0)
                return <button key={label} type="button" className={`filter-chip${active ? ' on' : ''}`} aria-pressed={active} onClick={() => applyFilters({ from: localDateString(back), to: localDateString(0) })}>{label}</button>
              })}
              <button type="button" className={`filter-chip${!appliedFilters.from && !appliedFilters.to ? ' on' : ''}`} aria-pressed={!appliedFilters.from && !appliedFilters.to} onClick={() => applyFilters({ from: '', to: '' })}>Tüm dönem</button>
            </div>
            <p className="menu-caption">Ya da tarih aralığı</p>
            <div className="filter-date-row">
              <label>Başlangıç<input type="date" value={filters.from} max={filters.to || undefined} onChange={event => applyFilters({ from: event.target.value })} /></label>
              <label>Bitiş<input type="date" value={filters.to} min={filters.from || undefined} onChange={event => applyFilters({ to: event.target.value })} /></label>
            </div>
            <p className="menu-caption">Hareket türü</p>
            <select value={filters.movementType} aria-label="Hareket türü" onChange={event => applyFilters({ movementType: event.target.value as FinancialMovementType | '' })}>
              <option value="">Tümü</option>{movementOptions(type).map(value => <option key={value} value={value}>{movementLabel(value)}</option>)}
            </select>
            <div className="filter-panel-footer">
              <button type="button" className="link-button" disabled={filterCount === 0} onClick={() => applyFilters({ from: '', to: '', movementType: '' })}>Filtreleri temizle</button>
              <button type="button" className="secondary-button" onClick={() => filterPopover.setOpen(false)}>Tamam</button>
            </div>
          </div>}
        </div>
        <div className="active-filters" aria-label="Etkin filtreler">
          <span className="active-chip period-chip">Dönem: {appliedFilters.from || appliedFilters.to ? periodLabel : 'Tüm dönem'}</span>
          {appliedFilters.movementType && <span className="active-chip">{movementLabel(appliedFilters.movementType)}<button type="button" aria-label="Hareket türü filtresini kaldır" onClick={() => applyFilters({ movementType: '' })}>×</button></span>}
        </div>
      </div>
      {statement && <><KeyFigures items={[{ label: 'Devir bakiye', value: formatMoney(statement.openingBalance) }, { label: 'Dönem hareketleri', value: formatMoney(statement.periodMovementTotal) }, { label: 'Kapanış bakiye', value: formatMoney(statement.closingBalance), emphasis: true }, { label: 'Hareket sayısı', value: String(statement.movements.totalElements) }]} />
        <FinancialMovementTable movements={printRows ?? statement.movements.content} type={type} canMutate={canMutate} cancellingId={cancelMovement?.id ?? null} onCancel={setCancelMovement} />
        <div className="pagination-controls"><button className="secondary-button" disabled={statement.movements.first || loading} onClick={() => setPage(value => value - 1)}>Önceki</button><span>Sayfa {statement.movements.number + 1} / {Math.max(statement.movements.totalPages, 1)} · {statement.movements.totalElements} hareket</span><button className="secondary-button" disabled={statement.movements.last || loading} onClick={() => setPage(value => value + 1)}>Sonraki</button></div></>}
    </section>
    <PrintSignatures preparedByCurrentUser parties={[{ title: 'Tarafımızca hazırlayan' }, { title: 'Mutabık olan taraf', note: `${party.name} (kaşe / imza)` }]} />
    {canMutate && !selectedBranch && <div className="readonly-note">Tahsilat veya ödeme kaydetmek için erişilebilir bir şube gereklidir.</div>}
    {canMutate && !party.active && <div className="readonly-note">Bu cari taraf pasiftir; yeni tahsilat veya ödeme kaydedilemez.</div>}
    {dialogOpen && selectedBranch && <TransactionDialog kind={customer ? 'collection' : 'payment'} branch={selectedBranch} balance={balance.balance} busy={busy} error={dialogError} treasuryAccounts={treasuryAccounts} accountsLoading={accountsLoading} onClose={() => setDialogOpen(false)} onSubmit={values => void submit(values)} />}
    {cancelMovement && <ConfirmDialog title={customer ? 'Tahsilat iptal edilsin mi?' : 'Ödeme iptal edilsin mi?'} confirmLabel={customer ? 'Tahsilatı İptal Et' : 'Ödemeyi İptal Et'} busyLabel="İptal ediliyor…" danger busy={busy} onClose={() => setCancelMovement(null)} onConfirm={() => void cancel()}><p>Orijinal işlem korunacak, yeni bir ters kayıt oluşturulacak ve bakiye kesinleşmiş cari hareketlere göre yeniden hesaplanacaktır.</p></ConfirmDialog>}
  </div>
}
function partyType(party: Party): string { const type = 'customerType' in party ? party.customerType : party.producerType; return type === 'COMPANY' ? 'Tüzel Kişi' : 'Gerçek Kişi' }
function movementOptions(type: PartyType): FinancialMovementType[] {
  return type === 'CUSTOMER'
    ? ['CUSTOMER_SALE', 'CUSTOMER_COLLECTION', 'CUSTOMER_SALE_REVERSAL', 'CUSTOMER_COLLECTION_REVERSAL', 'CUSTOMER_OPENING_BALANCE', 'CUSTOMER_OPENING_BALANCE_REVERSAL']
    : ['PRODUCER_PURCHASE', 'PRODUCER_PAYMENT', 'PRODUCER_PURCHASE_REVERSAL', 'PRODUCER_PAYMENT_REVERSAL', 'PRODUCER_OPENING_BALANCE', 'PRODUCER_OPENING_BALANCE_REVERSAL', 'PRODUCER_SETTLEMENT', 'PRODUCER_SETTLEMENT_REVERSAL']
}
function errorMessage(error: unknown): string { if (error instanceof ApiClientError) { if (error.details.status === 403) return 'Bu cari işlem için yetkiniz bulunmuyor.'; if (error.details.status === 404) return 'Cari taraf bulunamadı.'; return error.details.message === 'İşlem tamamlanamadı.' ? 'Cari işlem gerçekleştirilemedi. Lütfen tekrar deneyin.' : error.details.message } return 'Cari işlem gerçekleştirilemedi. Lütfen tekrar deneyin.' }
