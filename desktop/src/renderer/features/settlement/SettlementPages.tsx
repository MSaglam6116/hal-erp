import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, Navigate, useNavigate, useParams } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { EmptyState } from '../../shared/EmptyState'
import { KeyFigures } from '../../shared/KeyFigures'
import { RefreshButton } from '../../shared/RefreshButton'
import { useNotify } from '../../shared/notifications'
import { useSubmissionLock } from '../../shared/useSubmissionLock'
import { formatDateTime, formatMoney, formatQuantity, formatUnitPrice } from '../../shared/format'
import { settlementApi } from './api'
import type {
  EligibleConsignmentSalePortionResponse, ProducerSettlementResponse, SettlementDeductionCategory
} from './types'
import { identityKey, RouteIdentityGuard } from '../definitions/routeIdentity'

const statusLabels: Record<string, string> = {
  DRAFT: 'Taslak', CONFIRMED: 'Onaylandı', REVERSED: 'Tersine Alındı', NEEDS_REVIEW: 'İnceleme Gerekiyor'
}
const deductionLabels: Record<SettlementDeductionCategory, string> = {
  CONTRACTUAL_EXPENSE: 'Sözleşmeye Dayalı Masraf', OTHER: 'Diğer'
}

/** A producer's icmal (consignment settlement) history, plus a minimal new-draft form. */
export function ProducerSettlementListPage(): React.JSX.Element {
  const { producerId } = useParams()
  const { currentUser, selectedBranch } = useAuth()
  const notify = useNotify()
  const navigate = useNavigate()
  const [rows, setRows] = useState<ProducerSettlementResponse[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [showForm, setShowForm] = useState(false)
  const [cutoffDate, setCutoffDate] = useState(today())
  const [commissionRatePercent, setCommissionRatePercent] = useState('')
  const [commissionFixedAmount, setCommissionFixedAmount] = useState('')
  const [preview, setPreview] = useState<EligibleConsignmentSalePortionResponse[] | null>(null)
  const [previewContext,setPreviewContext]=useState<string|null>(null)
  const [previewLoading, setPreviewLoading] = useState(false)
  const [busy, setBusy] = useSubmissionLock()
  const [formError, setFormError] = useState<string | null>(null)
  const admin = currentUser?.roles.includes('ORG_ADMIN') ?? false
  const listIdentity=useRef(new RouteIdentityGuard());listIdentity.current.routeTo(producerId)
  const previewIdentity=useRef(new RouteIdentityGuard()),previewKey=identityKey(producerId,selectedBranch?.id,cutoffDate);previewIdentity.current.routeTo(previewKey)

  const load = useCallback(async () => {
    if (!producerId || !admin) return
    const request=listIdentity.current.request(producerId);setRows([]);setLoading(true); setError(null)
    try { const values=await settlementApi.listByProducer(producerId);if(request.isCurrent())setRows(values) }
    catch (caught) { if(request.isCurrent())setError(errorMessage(caught, 'Icmal geçmişi yüklenemedi.')) }
    finally { if(request.isCurrent())setLoading(false) }
  }, [producerId, admin])
  useEffect(() => { void load() }, [load])
  useEffect(()=>{setPreview(null);setPreviewContext(null);setPreviewLoading(false);setFormError(null)},[previewKey])

  async function loadPreview(): Promise<void> {
    if (!producerId || !selectedBranch || !cutoffDate) return
    const request=previewIdentity.current.request(previewKey),branch=selectedBranch.id,targetProducer=producerId,targetCutoff=cutoffDate;setPreview(null);setPreviewContext(null);setPreviewLoading(true); setFormError(null)
    try { const values=await settlementApi.eligibleSales(branch,targetProducer,targetCutoff);if(request.isCurrent()){setPreview(values);setPreviewContext(previewKey)} }
    catch (caught) { if(request.isCurrent())setFormError(errorMessage(caught, 'Hesaplaşmamış satışlar yüklenemedi.')) }
    finally { if(request.isCurrent())setPreviewLoading(false) }
  }

  async function createDraft(): Promise<void> {
    if (!producerId || !selectedBranch||previewContext!==previewKey||!preview) {setFormError('Önizleme mevcut üretici, şube ve kesim tarihiyle eşleşmelidir.');return}
    if (!commissionRatePercent && !commissionFixedAmount) { setFormError('Komisyon oranı veya sabit tutarından biri girilmelidir.'); return }
    if (commissionRatePercent && commissionFixedAmount) { setFormError('Komisyon oranı ve sabit tutar birlikte girilemez.'); return }
    if (!setBusy(true)) return
    const request=previewIdentity.current.request(previewKey),branch=selectedBranch.id,targetProducer=producerId,targetCutoff=cutoffDate
    setFormError(null)
    try {
      const saved = await settlementApi.createDraft(branch, {
        producerId:targetProducer, cutoffDate:targetCutoff, commissionRatePercent: commissionRatePercent || null,
        commissionFixedAmount: commissionFixedAmount || null, notes: null
      })
      if(!request.isCurrent())return;notify.success(`${saved.settlementNumber} numaralı icmal taslağı oluşturuldu.`)
      navigate(`/app/current-accounts/producers/${targetProducer}/settlements/${saved.id}`)
    } catch (caught) { if(request.isCurrent())setFormError(errorMessage(caught, 'İcmal taslağı oluşturulamadı.')) }
    finally { if(request.isCurrent())setBusy(false) }
  }

  if (!admin) return <Navigate to="/app/current-accounts/producers" replace />
  if (!producerId) return <Navigate to="/app/current-accounts/producers" replace />
  return <div className="feature-page">
    <header className="page-header"><div><p className="eyebrow">Komisyon / İcmal</p><div className="title-row"><h1>Müstahsil İcmal Geçmişi</h1><RefreshButton onClick={() => void load()} loading={loading} /></div><p>Emanet satışların hesaplaşması: brüt hasılat, komisyon, kesintiler ve net ödenecek tutar.</p></div>
      <div className="toolbar-actions"><Link className="secondary-link" to={`/app/current-accounts/producers/${producerId}`}>Cariye Dön</Link><button className="primary-button compact" onClick={() => setShowForm(value => !value)}>{showForm ? 'Vazgeç' : 'Yeni İcmal Oluştur'}</button></div>
    </header>
    {error && <div className="page-error" role="alert">{error}</div>}
    {showForm && <section className="form-card">
      <div className="form-grid">
        <label className="field">Kesim tarihi *<input type="date" value={cutoffDate} onChange={event => { setCutoffDate(event.target.value); setPreview(null) }} /></label>
        <label className="field">Komisyon oranı (%)<input inputMode="decimal" value={commissionRatePercent} onChange={event => setCommissionRatePercent(event.target.value)} disabled={Boolean(commissionFixedAmount)} /></label>
        <label className="field">Sabit komisyon tutarı<input inputMode="decimal" value={commissionFixedAmount} onChange={event => setCommissionFixedAmount(event.target.value)} disabled={Boolean(commissionRatePercent)} /></label>
      </div>
      {formError && <div className="page-error" role="alert">{formError}</div>}
      <div className="toolbar-actions"><button type="button" className="secondary-button" disabled={!selectedBranch || previewLoading} onClick={() => void loadPreview()}>{previewLoading ? 'Yükleniyor…' : 'Hesaplaşmamış Satışları Göster'}</button></div>
      {preview && (preview.length === 0
        ? <EmptyState compact title="Hesaplaşmamış emanet satışı bulunmuyor" description="Seçilen kesim tarihine kadar bu müstahsile ait, henüz icmale dahil edilmemiş fiziksel satış bulunmuyor." />
        : <div className="table-scroll"><table className="data-table"><thead><tr><th>Satış No</th><th>Ürün</th><th>Miktar</th><th>Birim Fiyat</th><th>Brüt Hasılat</th></tr></thead><tbody>{preview.map(row => <tr key={row.saleItemLotAllocationId}><td>{row.saleNumber}</td><td>{row.productName}</td><td>{formatQuantity(row.quantity, row.unit)}</td><td>{formatUnitPrice(row.unitPrice)}</td><td>{formatMoney(row.grossProceedsAmount)}</td></tr>)}</tbody></table></div>)}
      <div className="document-actionbar-buttons"><button className="primary-button compact" disabled={busy || !preview || preview.length === 0} onClick={() => void createDraft()}>{busy ? 'Oluşturuluyor…' : 'Taslak İcmali Oluştur'}</button></div>
    </section>}
    <section className="table-card table-scroll">{loading && rows.length === 0 ? <div className="loading-state">İcmaller yükleniyor…</div> : rows.length === 0
      ? <EmptyState title="İcmal bulunmuyor" description="Bu müstahsil için henüz bir hesaplaşma kaydı oluşturulmadı." />
      : <table className="data-table"><thead><tr><th>İcmal No</th><th>Kesim Tarihi</th><th>Brüt</th><th>Komisyon</th><th>Net Ödenecek</th><th>Durum</th><th /></tr></thead><tbody>{rows.map(row => <tr key={row.id} tabIndex={0} onDoubleClick={() => navigate(`/app/current-accounts/producers/${producerId}/settlements/${row.id}`)}><td><strong>{row.settlementNumber}</strong></td><td>{formatDate(row.cutoffDate)}</td><td>{formatMoney(row.grossProceedsAmount)}</td><td>{formatMoney(row.commissionAmount)}</td><td>{formatMoney(row.netPayableAmount)}</td><td><span className={`status-badge status-${row.status.toLowerCase()}`}>{statusLabels[row.status]}</span></td><td><Link className="table-link" to={`/app/current-accounts/producers/${producerId}/settlements/${row.id}`}>Detay</Link></td></tr>)}</tbody></table>}
    </section>
  </div>
}

/** One icmal: itemized physical sale lines, deductions, and the frozen gross/commission/net snapshot. */
export function ProducerSettlementDetailPage(): React.JSX.Element {
  const { producerId, settlementId } = useParams()
  const { currentUser } = useAuth()
  const notify = useNotify()
  const [row, setRow] = useState<ProducerSettlementResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [action, setAction] = useState<'confirm' | 'reverse' | null>(null)
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [deductionCategory, setDeductionCategory] = useState<SettlementDeductionCategory>('OTHER')
  const [deductionDescription, setDeductionDescription] = useState('')
  const [deductionAmount, setDeductionAmount] = useState('')
  const canConfirmOrReverse = currentUser?.roles.includes('ORG_ADMIN') ?? false
  const identity=useRef(new RouteIdentityGuard()),detailKey=identityKey(producerId,settlementId);identity.current.routeTo(detailKey)

  const load = useCallback(async () => {
    if (!settlementId || !canConfirmOrReverse) return
    const request=identity.current.request(detailKey);setRow(null);setAction(null);setReason('');setBusy(false);setLoading(true);setError(null)
    try { const value=await settlementApi.get(settlementId);if(request.isCurrent()&&value.id===settlementId&&(!producerId||value.producerId===producerId))setRow(value) }
    catch (caught) { if(request.isCurrent())setError(errorMessage(caught, 'İcmal yüklenemedi.')) }
    finally { if(request.isCurrent())setLoading(false) }
  }, [settlementId,producerId,detailKey,canConfirmOrReverse])
  useEffect(() => { void load() }, [load])

  async function addDeduction(): Promise<void> {
    if (!row ||row.id!==settlementId|| !deductionDescription.trim() || !deductionAmount) return
    const target=row.id,request=identity.current.request(detailKey)
    setBusy(true); setError(null)
    try {
      const saved = await settlementApi.addDeduction(target, { category: deductionCategory, description: deductionDescription.trim(), amount: deductionAmount });if(!request.isCurrent()||saved.id!==target)return
      setRow(saved); setDeductionDescription(''); setDeductionAmount('')
      notify.success('Kesinti eklendi.')
    } catch (caught) { if(request.isCurrent())setError(errorMessage(caught, 'Kesinti eklenemedi.')) }
    finally { if(request.isCurrent())setBusy(false) }
  }

  async function removeDeduction(deductionId: string): Promise<void> {
    if (!row||row.id!==settlementId) return
    const target=row.id,request=identity.current.request(detailKey)
    setBusy(true); setError(null)
    try { const saved=await settlementApi.removeDeduction(target,deductionId);if(!request.isCurrent()||saved.id!==target)return;setRow(saved);notify.success('Kesinti kaldırıldı.') }
    catch (caught) { if(request.isCurrent())setError(errorMessage(caught, 'Kesinti kaldırılamadı.')) }
    finally { if(request.isCurrent())setBusy(false) }
  }

  async function recalculate(): Promise<void> {
    if (!row||row.id!==settlementId) return
    const target=row.id,request=identity.current.request(detailKey)
    setBusy(true); setError(null)
    try { const saved=await settlementApi.recalculate(target);if(!request.isCurrent()||saved.id!==target)return;setRow(saved);notify.success('İcmal yeniden hesaplandı.') }
    catch (caught) { if(request.isCurrent())setError(errorMessage(caught, 'İcmal yeniden hesaplanamadı.')) }
    finally { if(request.isCurrent())setBusy(false) }
  }

  async function execute(): Promise<void> {
    if (!row ||row.id!==settlementId|| !action || (action === 'reverse' && reason.trim().length < 3)) { setError('Tersine alma nedeni en az 3 karakter olmalıdır.'); return }
    const target=row.id,pending=action,request=identity.current.request(detailKey)
    setBusy(true); setError(null)
    try {
      const saved = pending === 'confirm' ? await settlementApi.confirm(target) : await settlementApi.reverse(target, { reason: reason.trim() });if(!request.isCurrent()||saved.id!==target)return
      setRow(saved); setAction(null); setReason('')
      notify.success(pending === 'confirm' ? 'İcmal onaylandı; müstahsil alacağı kaydedildi.' : 'İcmal tersine alındı.')
    } catch (caught) { if(request.isCurrent())setError(errorMessage(caught, pending === 'confirm' ? 'İcmal onaylanamadı.' : 'İcmal tersine alınamadı.')) }
    finally { if(request.isCurrent())setBusy(false) }
  }

  if (!canConfirmOrReverse) return <Navigate to="/app/current-accounts/producers" replace />
  if (!settlementId) return <Navigate to="/app/current-accounts/producers" replace />
  if (loading||Boolean(row&&row.id!==settlementId)) return <div className="feature-page"><div className="loading-state page-loading">İcmal yükleniyor…</div></div>
  if (!row||row.id!==settlementId) return <div className="feature-page">{error && <div className="page-error">{error}</div>}<Link className="secondary-link" to={`/app/current-accounts/producers/${producerId ?? ''}`}>Cariye Dön</Link></div>
  return <div className="feature-page">
    <header className="page-header"><div><p className="eyebrow">Komisyon / İcmal</p><div className="title-with-status"><h1>{row.settlementNumber}</h1><span className={`status-badge status-${row.status.toLowerCase()}`}>{statusLabels[row.status]}</span></div><p>Kesim tarihi: {formatDate(row.cutoffDate)}</p></div>
      <div className="toolbar-actions"><Link className="secondary-link" to={`/app/current-accounts/producers/${row.producerId}/settlements`}>Listeye Dön</Link>
        {row.status === 'DRAFT' && <button className="secondary-button" disabled={busy} onClick={() => void recalculate()}>Yeniden Hesapla</button>}
        {row.status === 'DRAFT' && canConfirmOrReverse && <button className="primary-button compact" disabled={busy} onClick={() => setAction('confirm')}>Onayla</button>}
        {(row.status === 'CONFIRMED' || row.status === 'NEEDS_REVIEW') && canConfirmOrReverse && <button className="danger-button" onClick={() => setAction('reverse')}>Tersine Al</button>}
      </div></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    {row.status === 'NEEDS_REVIEW' && <div className="page-error" role="alert">İnceleme gerekiyor: {row.reviewReason ?? 'Neden belirtilmemiş.'} ({row.flaggedForReviewAt ? formatDateTime(row.flaggedForReviewAt) : ''})</div>}
    <div className="readonly-note">Net ödenecek tutar yalnız yerel bir hesaplaşma tutarıdır; HKS bildirimi/rüsum ödemesini veya müstahsile fiilen ödeme yapıldığını temsil etmez.</div>
    <KeyFigures items={[
      { label: 'Brüt hasılat', value: formatMoney(row.grossProceedsAmount) },
      { label: 'Komisyon', value: formatMoney(row.commissionAmount) },
      { label: 'Kesintiler', value: formatMoney(row.deductionsTotal) },
      { label: 'Net ödenecek', value: formatMoney(row.netPayableAmount), emphasis: true }
    ]} />
    <section className="table-card table-scroll"><div className="section-heading"><h2>Satış Kalemleri</h2></div>
      <table className="data-table"><thead><tr><th>Satış No</th><th>Ürün</th><th>Miktar</th><th>Birim Fiyat</th><th>Brüt Hasılat</th><th>Durum</th></tr></thead><tbody>
        {row.lines.map(line => <tr key={line.id}><td>{line.saleNumber}</td><td>{line.productName}</td><td>{formatQuantity(line.quantity, line.unit)}</td><td>{formatUnitPrice(line.unitPrice)}</td><td>{formatMoney(line.grossProceedsAmount)}</td><td>{line.active ? 'Etkin' : 'Devre Dışı'}</td></tr>)}
        {row.lines.length === 0 && <tr><td colSpan={6}><EmptyState compact title="Kalem bulunmuyor" /></td></tr>}
      </tbody></table>
    </section>
    <section className="table-card table-scroll"><div className="section-heading"><h2>Kesintiler</h2></div>
      <table className="data-table"><thead><tr><th>Kategori</th><th>Açıklama</th><th>Tutar</th>{row.status === 'DRAFT' && <th />}</tr></thead><tbody>
        {row.deductions.map(deduction => <tr key={deduction.id}><td>{deductionLabels[deduction.category]}</td><td>{deduction.description}</td><td>{formatMoney(deduction.amount)}</td>
          {row.status === 'DRAFT' && <td><button type="button" className="row-icon danger" aria-label="Kesintiyi kaldır" disabled={busy} onClick={() => void removeDeduction(deduction.id)}>×</button></td>}</tr>)}
        {row.deductions.length === 0 && <tr><td colSpan={row.status === 'DRAFT' ? 4 : 3}><EmptyState compact title="Kesinti bulunmuyor" /></td></tr>}
      </tbody></table>
      {row.status === 'DRAFT' && <div className="form-grid">
        <label className="field">Kategori<select value={deductionCategory} onChange={event => setDeductionCategory(event.target.value as SettlementDeductionCategory)}><option value="OTHER">Diğer</option><option value="CONTRACTUAL_EXPENSE">Sözleşmeye Dayalı Masraf</option></select></label>
        <label className="field">Açıklama *<input maxLength={500} value={deductionDescription} onChange={event => setDeductionDescription(event.target.value)} /></label>
        <label className="field">Tutar *<input inputMode="decimal" value={deductionAmount} onChange={event => setDeductionAmount(event.target.value)} /></label>
        <button type="button" className="secondary-button" disabled={busy || !deductionDescription.trim() || !deductionAmount} onClick={() => void addDeduction()}>Kesinti Ekle</button>
      </div>}
    </section>
    {action === 'confirm' && <ConfirmDialog title="İcmal onaylansın mı?" confirmLabel="Onayla" busy={busy} onClose={() => setAction(null)} onConfirm={() => void execute()}><p>Onaydan sonra hesaplama anlık görüntüsü değiştirilemez ve müstahsil hesabına net ödenecek tutar kadar alacak kaydı işlenecektir.</p></ConfirmDialog>}
    {action === 'reverse' && <ConfirmDialog title="İcmal tersine alınsın mı?" confirmLabel="Tersine Al" danger busy={busy} onClose={() => { setAction(null); setReason('') }} onConfirm={() => void execute()}><p>Fiziksel satış kalemleri serbest bırakılacak ve muhasebe kaydı ters kayıtla dengelenecektir. Geçmiş silinmez.</p><label className="field">Neden *<textarea rows={3} minLength={3} maxLength={500} value={reason} onChange={event => setReason(event.target.value)} /></label></ConfirmDialog>}
  </div>
}

function today(): string { const now = new Date(); return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}` }
function formatDate(input: string): string { return input.split('-').reverse().join('.') }
function errorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu icmal kaydına erişim yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'İcmal kaydı bulunamadı.'
    return error.details.message || fallback
  }
  return fallback
}
