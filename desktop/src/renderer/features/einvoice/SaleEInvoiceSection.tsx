import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { InfoTip } from '../../shared/InfoTip'
import { StatusBadge, type StatusTone } from '../../shared/StatusBadge'
import { useNotify } from '../../shared/notifications'
import { formatDateTime } from '../../shared/format'
import { einvoiceApi } from './api'
import type { EInvoiceRoutingDecision, EInvoiceSubmission } from './types'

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
  const [submission, setSubmission] = useState<EInvoiceSubmission | null | undefined>(undefined)
  const [decision, setDecision] = useState<EInvoiceRoutingDecision | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [showIssue, setShowIssue] = useState(false)
  const [showCancel, setShowCancel] = useState(false)
  const [cancelReason, setCancelReason] = useState('')

  useEffect(() => {
    void (async () => {
      try {
        const rows = await einvoiceApi.submissions()
        setSubmission(rows.find(row => row.saleId === saleId) ?? null)
      } catch (caught) { setError(message(caught)) }
    })()
  }, [saleId])

  async function checkRouting(): Promise<void> {
    setBusy(true); setError('')
    try { setDecision(await einvoiceApi.routingDecision(saleId)) }
    catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }
  async function issue(): Promise<void> {
    setBusy(true); setError('')
    try {
      // Mock-provider mode: the backend fills in a placeholder content block. When a real
      // integrator adapter is wired up, HAL ERP will have to generate the UBL-TR document from the
      // Sale and pass it here instead.
      const saved = await einvoiceApi.issueForSale(saleId, null)
      setSubmission(saved); setShowIssue(false)
      notify[saved.status === 'FAILED' || saved.status === 'RETRY_WAIT' ? 'error' : 'success'](
        saved.status === 'RETRY_WAIT' ? `Gönderim başarısız: ${saved.lastErrorMessage ?? ''}`
          : `${documentTypeLabel[saved.documentType]} olarak kesildi (${saved.invoiceNumber}).`)
    } catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }
  async function refreshStatus(): Promise<void> {
    if (!submission) return
    setBusy(true); setError('')
    try { setSubmission(await einvoiceApi.refreshStatus(submission.id)); notify.success('Durum güncellendi.') }
    catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }
  async function cancelArchive(): Promise<void> {
    if (!submission) return
    setBusy(true); setError('')
    try {
      setSubmission(await einvoiceApi.cancelArchive(submission.id, cancelReason))
      setShowCancel(false); setCancelReason('')
      notify.success('e-Arşiv fatura iptal edildi.')
    } catch (caught) { setError(message(caught)) }
    finally { setBusy(false) }
  }

  if (submission === undefined) return <></>
  return (
    <section className="form-card detail-section">
      <div className="section-heading"><div><h2>E-Belge<InfoTip text="Müşterinin VKN'si GİB e-Fatura mükellef kaydına göre sorgulanır; kayıtlıysa e-Fatura, değilse e-Arşiv olarak kesilir. Şimdilik entegratör bağlı değil; önizleme gerçek veriden üretilir." /></h2></div></div>
      {error && <p className="field-error">{error}</p>}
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
        <p>Entegratör henüz bağlı değil — mock sağlayıcı başarılı yanıt dönecek ve fatura önizlemesi satış verisinden oluşturulacak. İmzalama ve GİB'e gönderim yapılmayacak.</p>
      </ConfirmDialog>}

      {showCancel && <ConfirmDialog title="e-Arşiv faturayı iptal et" confirmLabel="İptal Et" danger busy={busy}
        onClose={() => setShowCancel(false)} onConfirm={() => void cancelArchive()}>
        <label className="field">İptal nedeni<textarea rows={3} value={cancelReason} onChange={event => setCancelReason(event.target.value)} /></label>
      </ConfirmDialog>}
    </section>
  )
}

function message(error: unknown): string { return error instanceof ApiClientError ? error.details.message : 'İşlem tamamlanamadı.' }
