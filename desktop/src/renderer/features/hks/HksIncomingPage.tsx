import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { EmptyState } from '../../shared/EmptyState'
import { InfoTip } from '../../shared/InfoTip'
import { StatusBadge, type StatusTone } from '../../shared/StatusBadge'
import { useNotify } from '../../shared/notifications'
import { receivingApi } from '../receiving/api'
import type { ProducerResponse } from '../receiving/types'
import { identityKey, RouteIdentityGuard, type RouteRequest } from '../definitions/routeIdentity'
import { hksApi } from './api'
import type { HksAccount, HksIncomingObservation, InboundDiscrepancyReason, InboundReceiptType, InboundShipmentDraft, InboundShipmentLine } from './types'

const today = (): string => new Date(Date.now() - new Date().getTimezoneOffset() * 60_000).toISOString().slice(0, 10)
const weekAgo = (): string => { const value = new Date(); value.setDate(value.getDate() - 7); return new Date(value.getTime() - value.getTimezoneOffset() * 60_000).toISOString().slice(0, 10) }
const reasons: InboundDiscrepancyReason[] = ['SHORTAGE', 'EXCESS', 'DAMAGED', 'REJECTED', 'WRONG_PRODUCT', 'QUALITY_REJECTION', 'UNIT_MISMATCH', 'OTHER']
const statusLabel: Record<string, string> = {
  DRAFT: 'Taslak', REQUIRES_REVIEW: 'İnceleme gerekli', READY_FOR_VERIFICATION: 'Fiziksel doğrulama bekliyor',
  VERIFIED: 'Doğrulandı', CONVERTED: 'Taslağa dönüştürüldü', CANCELLED: 'İptal',
  MATCHED: 'Eşleşti', UNMATCHED: 'Eşleşmedi', AMBIGUOUS: 'Belirsiz'
}
const statusTone: Record<string, StatusTone> = {
  DRAFT: 'draft', REQUIRES_REVIEW: 'warning', READY_FOR_VERIFICATION: 'pending', VERIFIED: 'approved',
  CONVERTED: 'completed', CANCELLED: 'cancelled', MATCHED: 'completed', UNMATCHED: 'warning', AMBIGUOUS: 'warning'
}

interface Verification { gross: string; tare: string; net: string; accepted: string; rejected: string; reason: InboundDiscrepancyReason | ''; note: string }

export function HksIncomingPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const notify = useNotify()
  const organizationId = currentUser?.organizationId
  const branchId = selectedBranch?.id
  const [accounts, setAccounts] = useState<HksAccount[]>([]), [accountId, setAccountId] = useState('')
  const [loadedBaseKey, setLoadedBaseKey] = useState('')
  const [observations, setObservations] = useState<HksIncomingObservation[]>([]), [selected, setSelected] = useState<Set<string>>(new Set())
  const [drafts, setDrafts] = useState<InboundShipmentDraft[]>([]), [draft, setDraft] = useState<InboundShipmentDraft | null>(null)
  const [selectedDraftId, setSelectedDraftId] = useState('')
  const [loadedDraftKey, setLoadedDraftKey] = useState('')
  const [producers, setProducers] = useState<ProducerResponse[]>([]), [producerId, setProducerId] = useState('')
  const [from, setFrom] = useState(weekAgo()), [to, setTo] = useState(today())
  const [receiptType, setReceiptType] = useState<InboundReceiptType>('PURCHASE'), [receiptDate, setReceiptDate] = useState(today())
  const [verification, setVerification] = useState<Record<string, Verification>>({})
  const [busy, setBusy] = useState(false), [error, setError] = useState('')
  const [cancelling, setCancelling] = useState(false), [cancelReason, setCancelReason] = useState('')
  const account = accounts.find(row => row.id === accountId)
  const baseKey = identityKey(organizationId, branchId)
  const observationKey = identityKey(baseKey, accountId)
  const draftKey = identityKey(baseKey, accountId, selectedDraftId)
  const baseIdentity = useRef(new RouteIdentityGuard()), observationIdentity = useRef(new RouteIdentityGuard()), draftIdentity = useRef(new RouteIdentityGuard())
  baseIdentity.current.routeTo(baseKey); observationIdentity.current.routeTo(observationKey); draftIdentity.current.routeTo(draftKey)
  const resetDraftContext = (): void => {
    setSelectedDraftId(''); setDraft(null); setLoadedDraftKey(''); setProducerId(''); setVerification({}); setCancelling(false); setCancelReason('')
    setReceiptType('PURCHASE'); setReceiptDate(today())
  }
  const loadObservations = useCallback(async () => {
    if (!accountId || loadedBaseKey !== baseKey || !accounts.some(row => row.id === accountId)) { setObservations([]); return }
    const request = observationIdentity.current.request(observationKey)
    try {
      const rows = await hksApi.incomingObservations(accountId)
      if (request.isCurrent()) setObservations(rows)
    } catch (caught) {
      if (request.isCurrent()) setError(message(caught))
    }
  }, [accountId, observationKey, loadedBaseKey, baseKey, accounts])

  useEffect(() => {
    setAccounts([]); setAccountId(''); setLoadedBaseKey(''); setObservations([]); setSelected(new Set()); setDrafts([]); resetDraftContext(); setProducers([]); setError(''); setBusy(false)
    if (!organizationId || !branchId) return
    const request = baseIdentity.current.request(baseKey)
    void Promise.all([hksApi.incomingAccounts(), receivingApi.listProducers(organizationId), hksApi.inboundDrafts(branchId)])
      .then(([accountRows, producerRows, draftRows]) => {
        if (!request.isCurrent()) return
        setAccounts(accountRows); setLoadedBaseKey(baseKey)
        setAccountId(accountRows.find(row => row.enabled && row.accountMode === 'READ_ONLY')?.id || accountRows[0]?.id || '')
        setProducers(producerRows.filter(row => row.active)); setDrafts(draftRows)
      }).catch(caught => { if (request.isCurrent()) { setLoadedBaseKey(baseKey); setError(message(caught)) } })
    return () => request.cancel()
  }, [organizationId, branchId, baseKey])
  useEffect(() => { setObservations([]); setSelected(new Set()); resetDraftContext(); void loadObservations() }, [loadObservations])

  const available = useMemo(() => observations.filter(row => !drafts.some(item => item.sourceObservationIds.includes(row.id))), [observations, drafts])
  const act = async (request: RouteRequest, work: () => Promise<void>): Promise<void> => {
    if (!request.isCurrent()) return
    setBusy(true); setError('')
    try { await work() } catch (caught) { if (request.isCurrent()) setError(message(caught)) } finally { if (request.isCurrent()) setBusy(false) }
  }
  const update = (value: InboundShipmentDraft, request: RouteRequest): void => {
    if (!request.isCurrent() || loadedDraftKey !== draftKey || value.id !== selectedDraftId) return
    setDraft(value); setDrafts(rows => rows.some(row => row.id === value.id) ? rows.map(row => row.id === value.id ? value : row) : [value, ...rows])
  }
  function selectAccount(nextAccountId: string): void {
    setAccountId(nextAccountId); setObservations([]); setSelected(new Set()); resetDraftContext(); setError('')
  }
  async function importRows(): Promise<void> {
    if (loadedBaseKey !== baseKey || !accounts.some(row => row.id === accountId)) return
    const request = observationIdentity.current.request(observationKey)
    await act(request, async () => {
      const result = await hksApi.importIncoming(accountId, `${from}T00:00:00`, `${to}T23:59:59`)
      await loadObservations()
      if (request.isCurrent()) notify.success(`${result.newObservationCount} yeni, ${result.replayCount} tekrar, ${result.changedObservationCount} değişmiş gözlem işlendi.`)
    })
  }
  async function createDraft(): Promise<void> {
    if (loadedBaseKey !== baseKey || !accounts.some(row => row.id === accountId)) return
    const request = observationIdentity.current.request(observationKey)
    await act(request, async () => {
      const value = await hksApi.createInboundDraft(accountId, branchId!, [...selected])
      if (!request.isCurrent()) return
      const nextDraftKey = identityKey(baseKey, accountId, value.id)
      draftIdentity.current.routeTo(nextDraftKey)
      setSelectedDraftId(value.id); setDraft(value); setLoadedDraftKey(nextDraftKey); setProducerId(''); setVerification({}); setCancelling(false); setCancelReason('')
      setDrafts(rows => rows.some(row => row.id === value.id) ? rows.map(row => row.id === value.id ? value : row) : [value, ...rows]); setSelected(new Set())
      notify.success('Yerel gelen mal taslağı oluşturuldu; stok veya finans oluşmadı.')
    })
  }
  async function refreshDraft(id: string): Promise<void> {
    if (loadedBaseKey !== baseKey) return
    const nextDraftKey = identityKey(baseKey, accountId, id)
    draftIdentity.current.routeTo(nextDraftKey)
    setSelectedDraftId(id); setDraft(null); setLoadedDraftKey(''); setProducerId(''); setVerification({}); setCancelling(false); setCancelReason(''); setError('')
    const request = draftIdentity.current.request(nextDraftKey)
    await act(request, async () => {
      const value = await hksApi.inboundDraft(id)
      if (request.isCurrent() && value.id === id) {
        setDraft(value); setLoadedDraftKey(nextDraftKey); setDrafts(rows => rows.some(row => row.id === value.id) ? rows.map(row => row.id === value.id ? value : row) : [value, ...rows])
      }
    })
  }
  async function mutate(work: () => Promise<InboundShipmentDraft>, noticeText: string): Promise<void> {
    if (!draft || !selectedDraftId || draft.id !== selectedDraftId || loadedDraftKey !== draftKey) return
    const request = draftIdentity.current.request(draftKey)
    await act(request, async () => { const value = await work(); update(value, request); if (request.isCurrent() && value.id === selectedDraftId) notify.success(noticeText) })
  }
  async function confirmCancel(): Promise<void> {
    if (!draft || draft.id !== selectedDraftId || loadedDraftKey !== draftKey || cancelReason.trim().length < 3) return
    const request = draftIdentity.current.request(draftKey), targetId = draft.id
    await act(request, async () => {
      const value = await hksApi.cancelInbound(targetId, cancelReason.trim())
      update(value, request)
      if (request.isCurrent() && value.id === targetId) { notify.success('Gelen mal taslağı iptal edildi.'); setCancelling(false); setCancelReason('') }
    })
  }

  if (!selectedBranch) return <EmptyState title="Şube erişimi bulunmuyor" description="HKS'den gelen mal kabulü için erişilebilir bir şube gereklidir." />
  if (loadedBaseKey !== baseKey) return <div className="feature-page"><div className="loading-state page-loading">HKS gelen mal bağlamı yükleniyor…</div></div>
  return <div className="feature-page hks-page">
    <header className="page-header">
      <div><p className="eyebrow">Mal Kabul · HKS Salt-Okuma</p><div className="title-row"><h1>HKS'den Gelenler</h1><span className="hks-mode-flag" title="Bu ekran HKS'ye yazmaz">SALT-OKUMA</span><InfoTip align="start" text="Canlı HKS doğrulaması henüz yapılmadı. Uzak kayıtlar önce yerel gözlem ve fiziksel doğrulama sürecine alınır. Bu ekran HKS'ye yazmaz, stok veya finans kaydı oluşturmaz; dönüşüm yalnız yerel taslak fiş oluşturur." /></div></div>
      <Link className="secondary-link" to="/app/definitions/hks">HKS Ayarları</Link>
    </header>
    {error && <div className="page-error" role="alert">{error}</div>}

    <section className="form-card">
      <div className="section-heading"><div><h2><span className="step-chip">1</span>Gelen bildirimleri içe aktar</h2></div></div>
      <div className="form-grid">
        <label className="field">HKS hesabı<select value={accountId} onChange={event => selectAccount(event.target.value)}><option value="">Hesap seçin</option>{accounts.map(row => <option key={row.id} value={row.id}>{row.label} · {row.accountMode}</option>)}</select></label>
        <label className="field">Başlangıç<input type="date" value={from} max={to} onChange={event => setFrom(event.target.value)} /></label>
        <label className="field">Bitiş<input type="date" value={to} min={from} onChange={event => setTo(event.target.value)} /></label>
      </div>
      <button className="primary-button compact" disabled={busy || !accountId || !from || !to || account?.accountMode !== 'READ_ONLY'} onClick={() => void importRows()}>Gelenleri Getir</button>
    </section>

    <section className="table-card table-scroll">
      <div className="section-heading"><div><h2>Uzak gözlemler<InfoTip text="Tekrarlar sürüm ve içerik parmak iziyle korunur." /></h2></div><button className="secondary-button" disabled={busy || selected.size === 0} onClick={() => void createDraft()}>Seçilenlerden Taslak Oluştur ({selected.size})</button></div>
      {available.length === 0 ? <EmptyState compact title="Atanmamış gözlem yok" /> : <table className="data-table"><thead><tr><th></th><th>Tarih / belge</th><th>Araç</th><th>Gönderen</th><th>Ürün</th><th className="numeric-cell">Beyan</th></tr></thead>
        <tbody>{available.map(row => <tr key={row.id}>
          <td><input aria-label="Gözlem seç" type="checkbox" checked={selected.has(row.id)} onChange={event => setSelected(values => { const next = new Set(values); event.target.checked ? next.add(row.id) : next.delete(row.id); return next })} /></td>
          <td>{row.notificationDateRaw ?? '—'}<small>{row.documentNumber ?? 'Belge yok'}</small></td>
          <td>{row.vehiclePlate ?? '—'}</td><td>{row.senderName ?? row.producerName ?? row.ownerName ?? '—'}</td>
          <td>{[row.productName, row.varietyName].filter(Boolean).join(' · ') || '—'}</td>
          <td className="numeric-cell">{row.declaredQuantity ?? '—'} {row.quantityUnitName ?? ''}</td>
        </tr>)}</tbody></table>}
    </section>

    <section className="table-card table-scroll">
      <div className="section-heading"><div><h2>Yerel gelen mal taslakları<InfoTip text="Uzak kayıt değildir; stok ve finans dışı yerel inceleme iş akışıdır." /></h2></div></div>
      {drafts.length === 0 ? <EmptyState compact title="Henüz taslak yok" /> : <table className="data-table"><thead><tr><th>Durum</th><th>Araç / belge</th><th>Kaynak</th><th>Eşleşme</th><th></th></tr></thead>
        <tbody>{drafts.map(row => <tr key={row.id} tabIndex={0} className="clickable-row" onDoubleClick={() => void refreshDraft(row.id)}>
          <td><StatusBadge tone={statusTone[row.status] ?? 'info'}>{statusLabel[row.status] ?? row.status}</StatusBadge>{row.remoteChangedAfterVerification && <small className="cell-secondary">Uzak kayıt değişti</small>}</td>
          <td>{row.vehiclePlate ?? '—'}<small className="cell-secondary">{row.documentNumber ?? 'Belge yok'}</small></td>
          <td>{row.sourceObservationIds.length} gözlem · {row.lines.length} satır</td>
          <td>{statusLabel[row.partyResolutionStatus] ?? row.partyResolutionStatus} / {statusLabel[row.workplaceResolutionStatus] ?? row.workplaceResolutionStatus}</td>
          <td><button type="button" className="table-link" onClick={() => void refreshDraft(row.id)}>İncele →</button></td>
        </tr>)}</tbody></table>}
    </section>

    {draft && draft.id === selectedDraftId && loadedDraftKey === draftKey && <DraftDetail draft={draft} producers={producers} producerId={producerId} setProducerId={setProducerId}
      receiptType={receiptType} setReceiptType={setReceiptType} receiptDate={receiptDate} setReceiptDate={setReceiptDate}
      verification={verification} setVerification={setVerification} busy={busy} mutate={mutate}
      onCancel={() => { setCancelling(true); setCancelReason('') }} />}

    {cancelling && draft && draft.id === selectedDraftId && loadedDraftKey === draftKey && <ConfirmDialog title="Taslak iptal edilsin mi?" confirmLabel="Taslağı İptal Et" danger busy={busy} onClose={() => setCancelling(false)} onConfirm={() => void confirmCancel()}>
      <p>Bu gelen mal taslağı iptal edilecek; kaynak gözlemler ve HKS kaydı etkilenmez.</p>
      <label className="field">Neden *<textarea rows={3} minLength={3} maxLength={500} value={cancelReason} onChange={event => setCancelReason(event.target.value)} /></label>
    </ConfirmDialog>}
  </div>
}

function DraftDetail({ draft, producers, producerId, setProducerId, receiptType, setReceiptType, receiptDate, setReceiptDate, verification, setVerification, busy, mutate, onCancel }: {
  draft: InboundShipmentDraft; producers: ProducerResponse[]; producerId: string; setProducerId: (v: string) => void
  receiptType: InboundReceiptType; setReceiptType: (v: InboundReceiptType) => void; receiptDate: string; setReceiptDate: (v: string) => void
  verification: Record<string, Verification>; setVerification: React.Dispatch<React.SetStateAction<Record<string, Verification>>>
  busy: boolean; mutate: (work: () => Promise<InboundShipmentDraft>, notice: string) => Promise<void>; onCancel: () => void
}): React.JSX.Element {
  const terminal = draft.status === 'CONVERTED' || draft.status === 'CANCELLED'
  const editable = !terminal
  const edit = (line: InboundShipmentLine, patch: Partial<Verification>): void => setVerification(rows => {
    const current = rows[line.id] ?? { gross: '', tare: '', net: '', accepted: String(line.acceptedQuantity ?? line.declaredQuantity ?? ''), rejected: '0', reason: '', note: '' }
    return { ...rows, [line.id]: { ...current, ...patch } }
  })
  return <section className="form-card">
    <div className="section-heading"><div><h2><span className="step-chip">2</span>İnceleme ve fiziksel doğrulama</h2><p>{draft.vehiclePlate ?? 'Araç yok'} · {draft.documentNumber ?? 'Belge yok'}</p></div><StatusBadge tone={statusTone[draft.status] ?? 'info'}>{statusLabel[draft.status] ?? draft.status}</StatusBadge></div>
    {(draft.ambiguousGrouping || draft.remoteChangedAfterVerification) && <div className="page-warning"><strong>İnceleme gerekli.</strong> {draft.remoteChangedAfterVerification ? 'Doğrulamadan sonra uzak kayıt değişti; eski kanıt ve yerel ölçüm korundu.' : 'Gruplama bağlamı belirsiz; kaynak gözlemleri doğrulayın.'}
      {draft.remoteChangedAfterVerification && <button className="secondary-button" disabled={busy} onClick={() => void mutate(() => hksApi.acknowledgeRemoteChange(draft.id), 'Uzak değişiklik operatör tarafından incelendi.')}>İnceledim</button>}</div>}
    <div className="form-grid">
      <label className="field">Yerel üretici<select value={producerId || draft.producerId || ''} disabled={!editable} onChange={event => setProducerId(event.target.value)}><option value="">Üretici seçin</option>{producers.map(row => <option key={row.id} value={row.id}>{row.name}</option>)}</select></label>
      <div className="detail-item"><span>Ürün eşleştirme</span><strong>{draft.lines.every(line => line.productResolutionStatus === 'MATCHED') ? 'Tam' : 'İnceleme gerekli'}</strong></div>
      <div className="detail-item"><span>İşyeri eşleştirme</span><strong>{statusLabel[draft.workplaceResolutionStatus] ?? draft.workplaceResolutionStatus}</strong></div>
    </div>
    {editable && <div className="toolbar-actions">
      <button className="secondary-button" disabled={busy} onClick={() => void mutate(() => hksApi.resolveInbound(draft.id, producerId || draft.producerId), 'Eşleştirmeler yeniden değerlendirildi.')}>Eşleştirmeleri Kontrol Et</button>
      <button className="secondary-button" disabled={busy || (!draft.vehiclePlate && !draft.documentNumber)} onClick={() => void mutate(() => hksApi.enrichBulkKunye(draft.id), 'Toplu Künye gözlemleri eklendi.')}>Toplu Künye ile Zenginleştir</button>
      <button className="secondary-button" disabled={busy} onClick={() => void mutate(() => hksApi.enrichNotificationLabel(draft.id), 'Bildirim Etiket gözlemleri eklendi.')}>Bildirim Etiket ile Zenginleştir</button>
    </div>}
    <div className="table-scroll"><table className="data-table"><thead><tr><th>Künye / ürün</th><th>Beyan</th><th>Fiziksel kabul</th><th>Fark</th><th></th></tr></thead>
      <tbody>{draft.lines.map(line => {
        const form = verification[line.id] ?? { gross: '', tare: '', net: '', accepted: String(line.acceptedQuantity ?? line.declaredQuantity ?? ''), rejected: String(line.rejectedQuantity ?? 0), reason: line.discrepancyReason ?? '', note: line.verificationNote ?? '' }
        return <tr key={line.id}>
          <td>{line.externalKunyeNo ?? 'Künye yok'}<small className="cell-secondary">{line.productResolutionStatus === 'MATCHED' ? 'Ürün eşleşti' : 'Ürün eşleşmedi'}</small></td>
          <td>{line.declaredQuantity ?? '—'} {line.declaredUnit ?? ''}</td>
          <td><div className="hks-line-inputs">
            <input aria-label="Kabul miktarı" disabled={!editable} inputMode="decimal" value={form.accepted} onChange={event => edit(line, { accepted: event.target.value })} />
            <input aria-label="Reddedilen miktar" disabled={!editable} inputMode="decimal" value={form.rejected} onChange={event => edit(line, { rejected: event.target.value })} />
            <select aria-label="Fark nedeni" disabled={!editable} value={form.reason} onChange={event => edit(line, { reason: event.target.value as InboundDiscrepancyReason | '' })}><option value="">Fark yok</option>{reasons.map(reason => <option key={reason}>{reason}</option>)}</select>
          </div></td>
          <td>{line.verificationStatus === 'VERIFIED' ? `${line.discrepancyQuantity ?? 0} · ${line.discrepancyReason ?? 'Fark yok'}` : 'Bekliyor'}</td>
          <td>{editable && <button type="button" className="secondary-button" disabled={busy || !form.accepted} onClick={() => void mutate(() => hksApi.verifyInboundLine(draft.id, line.id, {
            measuredGrossWeight: form.gross || null, measuredTareWeight: form.tare || null, measuredNetWeight: form.net || null,
            acceptedQuantity:form.accepted, rejectedQuantity: form.rejected || null, discrepancyReason: form.reason || null, note: form.note || null
          }), 'Fiziksel doğrulama kaydedildi; stok oluşmadı.')}>Doğrula</button>}</td>
        </tr>
      })}</tbody></table></div>
    {editable && <>
      <h3><span className="step-chip">3</span>Yerel taslak fişe dönüştür</h3>
      <div className="form-grid">
        <label className="field">İşlem türü<select value={receiptType} onChange={event => setReceiptType(event.target.value as InboundReceiptType)}><option value="PURCHASE">Satın Alma</option><option value="CONSIGNMENT">Komisyon / Emanet</option></select></label>
        <label className="field">Fiş tarihi<input type="date" value={receiptDate} onChange={event => setReceiptDate(event.target.value)} /></label>
      </div>
      <div className="toolbar-actions">
        <button className="primary-button compact" disabled={busy || draft.status !== 'VERIFIED' || draft.remoteChangedAfterVerification} onClick={() => void mutate(() => hksApi.convertInbound(draft.id, receiptType, receiptDate), receiptType === 'PURCHASE' ? 'Satın alma TASLAĞI oluşturuldu; maliyet girilmeden tamamlanamaz.' : 'Emanet mal kabul TASLAĞI oluşturuldu; üretici borcu oluşmadı.')}>{receiptType === 'PURCHASE' ? 'Satın Alma Taslağına Dönüştür' : 'Emanet Mal Kabul Taslağına Dönüştür'}</button>
        <button className="danger-button" disabled={busy} onClick={onCancel}>Taslağı İptal Et</button>
      </div>
    </>}
    {draft.status === 'CONVERTED' && <div className="info-panel"><strong>{draft.convertedReceiptType === 'PURCHASE' ? 'Satın alma' : 'Emanet mal kabul'} taslağı hazır</strong><p>Fiş henüz tamamlanmadı; stok ve finans etkisi yoktur.</p></div>}
  </section>
}

function message(error: unknown): string { return error instanceof ApiClientError ? error.details.message : error instanceof Error ? error.message : 'İşlem tamamlanamadı.' }
