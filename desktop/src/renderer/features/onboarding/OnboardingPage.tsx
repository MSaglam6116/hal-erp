import { useEffect, useMemo, useState } from 'react'
import { Navigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { ApiClientError } from '../../api/client'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { formatMoney } from '../../shared/format'
import { InfoTip } from '../../shared/InfoTip'
import { useNotify } from '../../shared/notifications'
import { StatusBadge, type StatusTone } from '../../shared/StatusBadge'
import { onboardingApi } from './api'
import type { ImportBatch, ImportDecision, ImportRow, ImportType, Page, Reconciliation } from './types'
import { canResumeImport, isClosedImport } from './importResume'

const labels: Record<ImportType, string> = { CUSTOMER: 'Müşteriler', PRODUCER: 'Üreticiler', PRODUCT: 'Ürünler', CUSTOMER_OPENING_BALANCE: 'Müşteri açılış bakiyeleri', PRODUCER_OPENING_BALANCE: 'Üretici açılış bakiyeleri', OPENING_INVENTORY: 'Açılış stoku' }
/** Suggested order: balances and stock refer to parties and products, so those come first. */
const typeOrder: { type: ImportType; hint: string }[] = [
  { type: 'CUSTOMER', hint: 'Cari kartları' },
  { type: 'PRODUCER', hint: 'Cari kartları' },
  { type: 'PRODUCT', hint: 'Ürün kartları' },
  { type: 'CUSTOMER_OPENING_BALANCE', hint: 'Müşteri kartlarından sonra' },
  { type: 'PRODUCER_OPENING_BALANCE', hint: 'Üretici kartlarından sonra' },
  { type: 'OPENING_INVENTORY', hint: 'Ürün kartlarından sonra' }
]
const statusLabels: Record<string, string> = { UPLOADED: 'Yüklendi', VALIDATED: 'Doğrulandı', READY: 'Aktarıma hazır', IMPORTING: 'Aktarılıyor', COMPLETED: 'Tamamlandı', FAILED: 'Başarısız', CANCELLED: 'İptal edildi' }
const statusTones: Record<string, StatusTone> = { UPLOADED: 'pending', VALIDATED: 'info', READY: 'approved', IMPORTING: 'pending', COMPLETED: 'completed', FAILED: 'danger', CANCELLED: 'cancelled' }
const resultLabels: Record<string, string> = { VALID: 'Geçerli', INVALID: 'Hatalı', DUPLICATE: 'Karar bekliyor', MATCHED_EXISTING: 'Mevcut kayıt bulundu', IMPORTED: 'Aktarıldı', SKIPPED: 'Atlandı', FAILED: 'Başarısız' }
const resultTones: Record<string, StatusTone> = { VALID: 'completed', INVALID: 'danger', DUPLICATE: 'warning', MATCHED_EXISTING: 'warning', IMPORTED: 'completed', SKIPPED: 'inactive', FAILED: 'danger' }
const fieldLabels: Record<string, string> = { code: 'Kod', name: 'Ad / unvan', customer_type: 'Müşteri türü', producer_type: 'Müstahsil türü', national_id: 'TCKN', tax_number: 'VKN', tax_office: 'Vergi dairesi', phone: 'Telefon', email: 'E-posta', city: 'Şehir', district: 'İlçe', address: 'Adres', category: 'Kategori', variety: 'Çeşit', grade: 'Kalite / sınıf', default_unit: 'Varsayılan birim', party_code: 'Cari kodu', amount: 'Tutar', product_code: 'Ürün kodu', branch_code: 'Şube kodu', quantity: 'Miktar', unit: 'Birim', unit_cost: 'Birim maliyet', reason: 'Açıklama' }
const steps = ['Tür', 'Dosya', 'Kontrol', 'Onay', 'Sonuç']
const MAX_FILE_BYTES = 2 * 1024 * 1024
const opening = (type: ImportType): boolean => type.includes('OPENING')
const needsDecision = (row: ImportRow): boolean => row.result === 'DUPLICATE' || (row.result === 'MATCHED_EXISTING' && !row.decision)
const isProblem = (row: ImportRow): boolean => ['INVALID', 'DUPLICATE', 'FAILED'].includes(row.result) || needsDecision(row)

export function OnboardingPage(): React.JSX.Element {
  const { currentUser } = useAuth()
  const notify = useNotify()
  const [type, setType] = useState<ImportType>('CUSTOMER')
  const [date, setDate] = useState('')
  const [file, setFile] = useState<File | null>(null)
  const [fileProblem, setFileProblem] = useState('')
  const [dragging, setDragging] = useState(false)
  const [batch, setBatch] = useState<ImportBatch | null>(null)
  const [rows, setRows] = useState<Page<ImportRow> | null>(null)
  const [page, setPage] = useState(0)
  const [showAll, setShowAll] = useState(false)
  const [reconciliation, setReconciliation] = useState<Reconciliation | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [confirming, setConfirming] = useState(false)
  const [recent, setRecent] = useState<ImportBatch[]>([])

  useEffect(() => { if (currentUser?.roles.includes('ORG_ADMIN')) { void loadReconciliation(); void loadRecent() } }, [currentUser?.id])
  useEffect(() => { if (batch) void loadRows(batch.id, page) }, [batch?.id, page])

  async function loadRows(id: string, pageIndex: number): Promise<void> { try { setRows(await onboardingApi.rows(id, pageIndex)) } catch (caught) { failure(caught) } }
  async function loadReconciliation(): Promise<void> { try { setReconciliation(await onboardingApi.reconciliation()) } catch { /* Login/authorization lifecycle may not be ready on first paint. */ } }
  async function loadRecent(): Promise<void> { try { setRecent((await onboardingApi.list()).content) } catch { /* Primary workflow remains available. */ } }
  async function reopen(id: string): Promise<void> { setBusy(true); setError(''); try { const value = await onboardingApi.batch(id); setBatch(value); setPage(0) } catch (caught) { failure(caught) } finally { setBusy(false) } }
  function failure(caught: unknown): void {
    setError(caught instanceof ApiClientError && caught.details.message !== 'İşlem tamamlanamadı.' ? caught.details.message : 'Veri aktarımı işlemi tamamlanamadı. Bağlantınızı kontrol edip tekrar deneyin.')
  }
  function chooseFile(candidate: File | null): void {
    setFileProblem('')
    if (!candidate) { setFile(null); return }
    if (!/\.csv$/i.test(candidate.name)) { setFile(null); setFileProblem('Yalnızca .csv uzantılı dosyalar yüklenebilir.'); return }
    if (candidate.size > MAX_FILE_BYTES) { setFile(null); setFileProblem('Dosya 2 MB sınırını aşıyor.'); return }
    setFile(candidate)
  }
  function chooseType(next: ImportType): void { setType(next); setBatch(null); setRows(null); setFile(null); setFileProblem(''); setError('') }
  function startOver(): void { setBatch(null); setRows(null); setFile(null); setFileProblem(''); setError(''); setPage(0); setShowAll(false) }

  async function upload(): Promise<void> {
    if (!file) return
    setBusy(true); setError('')
    try { const value = await onboardingApi.upload(type, date, file); setBatch(value); setPage(0); await loadRecent(); notify.success('Dosya yüklendi ve doğrulandı. Sonuçları kontrol edin.') }
    catch (caught) { failure(caught) } finally { setBusy(false) }
  }
  async function decide(row: ImportRow, decision: ImportDecision): Promise<void> {
    if (!batch) return
    setBusy(true); setError('')
    try { setBatch(await onboardingApi.decide(batch.id, row.id, decision)); await loadRows(batch.id, page) } catch (caught) { failure(caught) } finally { setBusy(false) }
  }
  async function confirm(): Promise<void> {
    if (!batch) return
    setBusy(true); setError('')
    try {
      const value = await onboardingApi.confirm(batch.id)
      setBatch(value); setConfirming(false); await loadRows(batch.id, page); await loadReconciliation()
      await loadRecent(); notify.success('Aktarım tamamlandı.')
    } catch (caught) {
      failure(caught); setConfirming(false)
      try { setBatch(await onboardingApi.batch(batch.id)); await loadRows(batch.id, page); await loadRecent() } catch { /* Birincil hata kullanıcıya gösteriliyor. */ }
    } finally { setBusy(false) }
  }
  async function cancel(): Promise<void> {
    if (!batch) return
    setBusy(true); setError('')
    try { setBatch(await onboardingApi.cancel(batch.id)); notify.info('Aktarım iptal edildi. Hiçbir kayıt oluşturulmadı.') } catch (caught) { failure(caught) } finally { setBusy(false) }
  }
  async function template(): Promise<void> {
    try {
      const blob = await onboardingApi.template(type), url = URL.createObjectURL(blob), anchor = document.createElement('a')
      anchor.href = url; anchor.download = `hal-erp-${type.toLowerCase()}.csv`; anchor.click(); URL.revokeObjectURL(url)
    } catch (caught) { failure(caught) }
  }

  const visibleRows = useMemo(() => (rows ? (showAll ? rows.content : rows.content.filter(isProblem)) : []), [rows, showAll])
  if (!currentUser?.roles.includes('ORG_ADMIN')) return <Navigate to="/app" replace />

  const finished = batch?.status === 'COMPLETED'
  // Derived from what the server already tracks: type → file → check → confirm → result.
  const step = finished ? 6 : !batch ? (file ? 2 : 1) : batch.status === 'READY' || batch.status === 'IMPORTING' ? 4 : 3
  const closed = batch ? isClosedImport(batch.status) : false
  const resumable = batch ? canResumeImport(batch.status) : false
  const pending = batch ? batch.invalidRowCount : 0
  const unprocessed = batch ? Math.max(0, batch.totalRowCount - batch.importedRowCount - batch.skippedRowCount) : 0
  const nextSuggestion = finished ? typeOrder.find(item => item.type !== batch!.importType && !(reconciliation?.imports?.[item.type]?.imported)) : undefined
  const confirmBlocker = !batch ? '' : !resumable ? (pending > 0 ? `${pending} satır hatalı veya karar bekliyor. Hepsi çözülünce onaylanabilir.` : 'Aktarım henüz onaya hazır değil.') : ''

  return <div className="feature-page onboarding-page">
    <header className="page-header"><div>
      <p className="eyebrow">Pilot Kurulumu</p>
      <div className="title-row"><h1>Onboarding ve Veri Aktarımı</h1><InfoTip align="start" text="Şablonu indirin, UTF-8 ve noktalı virgülle ayrılmış CSV dosyasını yükleyin; doğrulama sonuçlarını kontrol edip aktarımı onaylayın." /></div>
      <p className="onboarding-guarantee">Açık onay vermeden hiçbir iş kaydı oluşmaz.</p>
    </div></header>

    <ol className="stepper" aria-label="Aktarım adımları">
      {steps.map((label, index) => {
        const number = index + 1
        const state = number < step ? 'done' : number === step ? 'current' : 'todo'
        return <li key={label} className={state} aria-current={state === 'current' ? 'step' : undefined}><span>{state === 'done' ? '✓' : number}</span>{label}</li>
      })}
    </ol>

    {error && <p className="error-banner" role="alert">{error}</p>}

    {!batch && <>
      {recent.some(value => canResumeImport(value.status)) && <section className="onboarding-section">
        <h2>Yarım kalan aktarımlar</h2>
        <div className="table-card"><table className="data-table"><thead><tr><th>Dosya</th><th>Durum</th><th>İlerleme</th><th></th></tr></thead><tbody>
          {recent.filter(value => canResumeImport(value.status)).map(value => <tr key={value.id}><td>{value.originalFilename}</td><td>{statusLabels[value.status] ?? value.status}</td><td>{value.importedRowCount + value.skippedRowCount} / {value.totalRowCount}</td><td><button type="button" className="secondary-button" disabled={busy} onClick={() => void reopen(value.id)}>Aç ve devam et</button></td></tr>)}
        </tbody></table></div>
      </section>}
      <section className="onboarding-section">
        <h2>1. Ne aktaracaksınız?<InfoTip align="start" text="Bakiye ve stok aktarımları cari ve ürün kartlarına bağlıdır; bu yüzden önce kartları aktarmanız önerilir." /></h2>
        <div className="import-type-grid" role="radiogroup" aria-label="Aktarım türü">
          {typeOrder.map(({ type: candidate, hint }, index) => {
            const done = (reconciliation?.imports?.[candidate]?.imported ?? 0) > 0
            return <button key={candidate} type="button" role="radio" aria-checked={type === candidate} disabled={busy} className={`import-type${type === candidate ? ' selected' : ''}`} onClick={() => chooseType(candidate)}>
              <span className="import-type-order">{index + 1}</span>
              <strong>{labels[candidate]}</strong>
              <small>{hint}</small>
              {done && <StatusBadge tone="completed">Aktarıldı</StatusBadge>}
            </button>
          })}
        </div>
      </section>

      <section className="onboarding-section">
        <h2>2. Dosyayı yükleyin</h2>
        {opening(type) && <label className="onboarding-date">HAL ERP geçiş tarihi<input type="date" required value={date} onChange={event => setDate(event.target.value)} /></label>}
        <label className={`dropzone${dragging ? ' dragging' : ''}${file ? ' has-file' : ''}`}
          onDragOver={event => { event.preventDefault(); setDragging(true) }} onDragLeave={() => setDragging(false)}
          onDrop={event => { event.preventDefault(); setDragging(false); chooseFile(event.dataTransfer.files?.[0] ?? null) }}>
          <input type="file" accept=".csv,text/csv" onChange={event => chooseFile(event.target.files?.[0] ?? null)} />
          {file ? <><strong>{file.name}</strong><span>{(file.size / 1024).toFixed(1)} KB · değiştirmek için tıklayın</span></>
            : <><strong>CSV dosyasını buraya bırakın veya seçin</strong><span>UTF-8, noktalı virgülle ayrılmış, en fazla 2 MB</span></>}
        </label>
        {fileProblem && <p className="error-banner" role="alert">{fileProblem}</p>}
        <div className="toolbar-actions onboarding-actions">
          <button className="secondary-button" type="button" onClick={() => void template()}>CSV şablonunu indir</button>
          <button className="primary-button" disabled={busy || !file || (opening(type) && !date)} type="button" onClick={() => void upload()}>{busy ? 'Doğrulanıyor…' : 'Doğrula ve önizle'}</button>
        </div>
      </section>
    </>}

    {batch && <section className="onboarding-section">
      <div className="onboarding-batch-head">
        <div><h2>{labels[batch.importType]}</h2><p className="muted">{batch.originalFilename}</p></div>
        <StatusBadge tone={statusTones[batch.status] ?? 'info'}>{statusLabels[batch.status] ?? batch.status}</StatusBadge>
      </div>
      <div className="metric-grid onboarding-metrics">
        <Metric label="Toplam satır" value={batch.totalRowCount} />
        <Metric label="Geçerli / kararı verilmiş" value={batch.validRowCount} tone="ok" />
        <Metric label="Hatalı / karar bekliyor" value={batch.invalidRowCount} tone={batch.invalidRowCount > 0 ? 'bad' : undefined} />
        <Metric label="Aktarıldı" value={batch.importedRowCount} />
        <Metric label="Atlandı / eşleşti" value={batch.skippedRowCount} />
        <Metric label="Henüz işlenmedi" value={unprocessed} />
      </div>
      {batch.failureMessage && <p className="error-banner">{batch.failureMessage}</p>}

      {!finished && pending > 0 && <div className="readonly-note onboarding-pending" role="status">{pending} satır sizden karar veya düzeltme bekliyor. Hatalı satırlar için CSV dosyasını düzeltip yeniden yükleyin; yinelenen kayıtlar için aşağıdan karar verin.</div>}

      {rows && <>
        <div className="onboarding-table-head">
          <strong>{showAll ? 'Bu sayfadaki tüm satırlar' : 'Bu sayfadaki sorunlu satırlar'}</strong>
          <label className="switch-row"><input type="checkbox" checked={showAll} onChange={event => setShowAll(event.target.checked)} /> Tüm satırları göster</label>
        </div>
        <div className="table-card table-scroll">
          {visibleRows.length === 0 ? <div className="empty-state compact-empty"><strong>{showAll ? 'Bu sayfada satır yok.' : 'Bu sayfada sorunlu satır yok.'}</strong>{!showAll && rows.totalPages > 1 && <p>Diğer sayfaları kontrol edin veya tüm satırları gösterin.</p>}</div>
            : <table className="data-table"><thead><tr><th>CSV satırı</th><th>Sonuç</th><th>Doğrulanmış değerler</th><th>Açıklama / karar</th></tr></thead><tbody>
              {visibleRows.map(row => <tr key={row.id}>
                <td>{row.rowNumber}</td>
                <td><StatusBadge tone={resultTones[row.result] ?? 'info'}>{resultLabels[row.result] ?? row.result}</StatusBadge></td>
                <td><dl className="row-values">{Object.entries(row.normalizedData).map(([key, value]) => <div key={key}><dt>{fieldLabels[key] ?? key}</dt><dd>{value || '—'}</dd></div>)}</dl></td>
                <td>{row.message && <div>{row.message}</div>}
                  {needsDecision(row) && <div className="toolbar-actions">
                    {row.matchedEntityId && <button className="secondary-button" disabled={busy} type="button" onClick={() => void decide(row, 'MATCH_EXISTING')}>Bulunan kayıtla eşleştir</button>}
                    <button className="secondary-button" disabled={busy} type="button" onClick={() => void decide(row, 'SKIP')}>Bu satırı atla</button>
                    {canCreate(batch.importType, row) && <button className="secondary-button" disabled={busy} type="button" onClick={() => void decide(row, 'CREATE_NEW')}>Ayrı yeni kayıt oluştur</button>}
                  </div>}</td>
              </tr>)}</tbody></table>}
        </div>
        <div className="pagination-controls"><button className="secondary-button" disabled={rows.first} onClick={() => setPage(value => value - 1)}>Önceki</button><span>Sayfa {rows.page + 1} / {Math.max(rows.totalPages, 1)}</span><button className="secondary-button" disabled={rows.last} onClick={() => setPage(value => value + 1)}>Sonraki</button></div>
      </>}

      {finished && <div className="success-message onboarding-result" role="status">
        <strong>Aktarım tamamlandı.</strong> {batch.importedRowCount} satır aktarıldı, {batch.skippedRowCount} satır atlandı. Aşağıdaki mutabakat özetini kontrol edin.
        {nextSuggestion && <div className="onboarding-next">Sıradaki önerilen adım: <button type="button" className="link-button" onClick={() => chooseType(nextSuggestion.type)}>{labels[nextSuggestion.type]}</button></div>}
      </div>}

      <div className="onboarding-confirm-bar">
        {!closed && <button className="secondary-button" disabled={busy || batch.status === 'IMPORTING'} onClick={() => void cancel()}>Aktarımı iptal et</button>}
        {closed && <button className="secondary-button" type="button" onClick={startOver}>Yeni aktarım başlat</button>}
        {!closed && <>
          {confirmBlocker && <span className="confirm-blocker">{confirmBlocker}</span>}
          <button className="primary-button" disabled={busy || !resumable} onClick={() => setConfirming(true)}>{batch.status === 'READY' ? 'Aktarımı onayla' : 'Aktarıma devam et'}</button>
        </>}
      </div>
    </section>}

    {reconciliation && <section className="onboarding-section">
      <h2>Aktarım mutabakatı<InfoTip align="start" text={reconciliation.treasuryNote} /></h2>
      <div className="reconciliation-cards">
        <div><span>Müşteri açılış bakiyesi</span><strong>{formatMoney(reconciliation.customerOpeningBalanceTotal)}</strong></div>
        <div><span>Müstahsil açılış bakiyesi</span><strong>{formatMoney(reconciliation.producerOpeningBalanceTotal)}</strong></div>
        {reconciliation.openingInventory.length === 0 && <div><span>Açılış stoku</span><strong>—</strong></div>}
        {reconciliation.openingInventory.map(item => <div key={item.unit} className={item.unknownCostQuantity > 0 ? 'warn' : undefined}>
          <span>Açılış stoku · {item.unit}</span><strong>{item.totalQuantity}</strong>
          <small>Maliyeti bilinen {item.knownCostQuantity} · bilinmeyen {item.unknownCostQuantity}</small></div>)}
      </div>
    </section>}

    {confirming && batch && <ConfirmDialog title="Aktarım başlatılsın mı?" confirmLabel="Onayla ve Aktar" busy={busy} onClose={() => setConfirming(false)} onConfirm={() => void confirm()}>
      <p><strong>{labels[batch.importType]}</strong> için {batch.validRowCount} doğrulanmış satır uygulama kayıtlarına aktarılacak.</p>
      <p>Önizleme artık iş verisine dönüşecektir. Hatalı veya karar bekleyen satır bulunmadığını doğrulayın.</p>
    </ConfirmDialog>}
  </div>
}

function Metric({ label, value, tone }: { label: string; value: number; tone?: 'ok' | 'bad' }): React.JSX.Element {
  return <div className={`metric-card${tone ? ` metric-${tone}` : ''}`}><span>{label}</span><strong>{value}</strong></div>
}
function canCreate(type: ImportType, row: ImportRow): boolean { return (type === 'CUSTOMER' || type === 'PRODUCER') && !row.normalizedData.national_id && !row.normalizedData.tax_number }
