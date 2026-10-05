import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { InfoTip } from '../../shared/InfoTip'
import { StatusBadge, type StatusTone } from '../../shared/StatusBadge'
import { useNotify } from '../../shared/notifications'
import { formatDateTime } from '../../shared/format'
import { einvoiceApi } from './api'
import type { EInvoiceRoutingDecision, EInvoiceSubmission } from './types'
import { useAuth } from '../../auth/AuthContext'
import { RouteIdentityGuard } from '../definitions/routeIdentity'
import { toBase64 } from './encoding'

const statusLabel: Record<string, string> = {
  PENDING: 'Beklemede', PROCESSING: 'GİB onayı bekleniyor', SUCCESS: 'Kesildi',
  FAILED: 'Reddedildi', RETRY_WAIT: 'Tekrar denenmeli', CANCELLED: 'İptal edildi'
}
const statusTone: Record<string, StatusTone> = {
  PENDING: 'pending', PROCESSING: 'pending', SUCCESS: 'completed', FAILED: 'danger',
  RETRY_WAIT: 'warning', CANCELLED: 'cancelled'
}
const documentTypeLabel: Record<string, string> = { EFATURA: 'e-Fatura', EARSIV: 'e-Arşiv' }

/** Embedded in SaleDetailPage for a COMPLETED sale: detects e-Fatura vs e-Arşiv and issues it. */
export function SaleEInvoiceSection({ saleId }: { saleId: string }): React.JSX.Element {
  const notify = useNotify()
  const {currentUser}=useAuth(),canManage=currentUser?.roles.includes('ORG_ADMIN')??false
  const identity=useRef(new RouteIdentityGuard());identity.current.routeTo(saleId)
  const [submission, setSubmission] = useState<EInvoiceSubmission | null | undefined>(undefined)
  const [decision, setDecision] = useState<EInvoiceRoutingDecision | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [showIssue, setShowIssue] = useState(false)
  const [showCancel, setShowCancel] = useState(false)
  const [contentXml, setContentXml] = useState('')
  const [cancelReason, setCancelReason] = useState('')

  const load=useCallback(async()=>{
      const request=identity.current.request(saleId);setSubmission(undefined);setDecision(null);setShowIssue(false);setShowCancel(false);setContentXml('');setCancelReason('');setError('');setBusy(false)
      if(!canManage){setSubmission(null);return}
      try {
        const rows = await einvoiceApi.submissions()
        if(request.isCurrent())setSubmission(rows.find(row => row.saleId === saleId) ?? null)
      } catch (caught) { if(request.isCurrent()){setSubmission(null);setError(message(caught))} }
  },[saleId,canManage])
  useEffect(() => {void load()}, [load])

  async function checkRouting(): Promise<void> {
    if(!canManage)return;const request=identity.current.request(saleId);setBusy(true); setError('')
    try { const value=await einvoiceApi.routingDecision(saleId);if(request.isCurrent())setDecision(value) }
    catch (caught) { if(request.isCurrent())setError(message(caught)) }
    finally { if(request.isCurrent())setBusy(false) }
  }
  async function issue(): Promise<void> {
    if(!canManage)return;const request=identity.current.request(saleId);setBusy(true); setError('')
    try {
      const saved = await einvoiceApi.issueForSale(saleId, contentXml.trim() ? toBase64(contentXml) : null)
      if(!request.isCurrent()||saved.saleId!==saleId)return
      setSubmission(saved); setShowIssue(false); setContentXml('')
      notify[saved.status === 'FAILED' || saved.status === 'RETRY_WAIT' ? 'error' : 'success'](
        saved.status === 'RETRY_WAIT' ? `Gönderim başarısız: ${saved.lastErrorMessage ?? ''}`
          : `${documentTypeLabel[saved.documentType]} olarak kesildi (${saved.invoiceNumber}).`)
    } catch (caught) { if(request.isCurrent())setError(message(caught)) }
    finally { if(request.isCurrent())setBusy(false) }
  }
  async function refreshStatus(): Promise<void> {
    if (!submission||submission.saleId!==saleId||!canManage) return
    const target=submission.id,request=identity.current.request(saleId);setBusy(true); setError('')
    try { const value=await einvoiceApi.refreshStatus(target);if(request.isCurrent()&&value.saleId===saleId){setSubmission(value);notify.success('Durum güncellendi.')} }
    catch (caught) { if(request.isCurrent())setError(message(caught)) }
    finally { if(request.isCurrent())setBusy(false) }
  }
  async function cancelArchive(): Promise<void> {
    if (!submission||submission.saleId!==saleId||!canManage) return
    const target=submission.id,request=identity.current.request(saleId);setBusy(true); setError('')
    try {
      const value=await einvoiceApi.cancelArchive(target, cancelReason);if(!request.isCurrent()||value.saleId!==saleId)return;setSubmission(value)
      setShowCancel(false); setCancelReason('')
      notify.success('e-Arşiv fatura iptal edildi.')
    } catch (caught) { if(request.isCurrent())setError(message(caught)) }
    finally { if(request.isCurrent())setBusy(false) }
  }

  if(!canManage)return <div className="readonly-note">E-Belge işlemleri yalnız organizasyon yöneticileri tarafından yürütülür.</div>
  if (submission === undefined) return <></>
  return (
    <section className="form-card detail-section">
      <div className="section-heading"><div><h2>E-Belge<InfoTip text="Müşterinin VKN'si GİB e-Fatura mükellef kaydına göre sorgulanır; kayıtlıysa e-Fatura, değilse e-Arşiv olarak kesilir." /></h2></div></div>
      {error && <div className="page-error"><span>{error}</span><button type="button" onClick={()=>void load()}>Tekrar Dene</button></div>}
      {!submission && <>
        {decision && <p>Bu satış müşterisi ({decision.customerVkn}) → <strong>{documentTypeLabel[decision.documentType]}</strong> olarak kesilecek
          {decision.documentType === 'EFATURA' && decision.gibAlias && <> · GİB etiketi: {decision.gibAlias}</>}.</p>}
        <div className="form-actions" style={{ justifyContent: 'flex-start' }}>
          <button className="secondary-button" type="button" disabled={busy} onClick={() => void checkRouting()}>Fatura tipini kontrol et</button>
          <button className="primary-button compact" type="button" disabled={busy} onClick={() => setShowIssue(true)}>Fatura Kes</button>
        </div>
      </>}
      {submission && <>
        <p><strong>{documentTypeLabel[submission.documentType]}</strong> · {submission.invoiceNumber}
          {' '}<StatusBadge tone={statusTone[submission.status]}>{statusLabel[submission.status]}</StatusBadge></p>
        {submission.gibStatusDescription && <p>{submission.gibStatusCode ? `${submission.gibStatusCode} · ` : ''}{submission.gibStatusDescription}</p>}
        {submission.sentAt && <p>Gönderildi: {formatDateTime(submission.sentAt)}</p>}
        <div className="form-actions" style={{ justifyContent: 'flex-start' }}>
          <Link className="secondary-button" to={`/app/sales/${saleId}/invoice-preview`}>Faturayı Görüntüle / PDF</Link>
          <button className="secondary-button" type="button" disabled={busy} onClick={() => void refreshStatus()}>Durumu Doğrula</button>
          {submission.documentType === 'EARSIV' && submission.status === 'SUCCESS' &&
            <button className="danger-button" type="button" disabled={busy} onClick={() => setShowCancel(true)}>Faturayı İptal Et</button>}
        </div>
      </>}

      {showIssue && <ConfirmDialog title="Fatura Kes" confirmLabel="Kes" busy={busy}
        onClose={() => setShowIssue(false)} onConfirm={() => void issue()}>
        <p>Fatura tipi (e-Fatura/e-Arşiv) müşterinin GİB kaydına göre otomatik seçilir.</p>
        <label className="field">Fatura içeriği (UBL-TR XML)<textarea rows={8} value={contentXml} onChange={event => setContentXml(event.target.value)} /></label>
        <p>Mock sağlayıcı seçiliyse içerik boş bırakılabilir; yalnız demo kaydı oluşturulur, imzalama ve GİB'e gönderim yapılmaz. Gerçek sağlayıcı için geçerli UBL-TR XML içeriği gereklidir.</p>
      </ConfirmDialog>}

      {showCancel && <ConfirmDialog title="e-Arşiv faturayı iptal et" confirmLabel="İptal Et" danger busy={busy}
        onClose={() => setShowCancel(false)} onConfirm={() => void cancelArchive()}>
        <label className="field">İptal nedeni<textarea rows={3} value={cancelReason} onChange={event => setCancelReason(event.target.value)} /></label>
      </ConfirmDialog>}
    </section>
  )
}

function message(error: unknown): string { return error instanceof ApiClientError ? error.details.message : 'İşlem tamamlanamadı.' }
