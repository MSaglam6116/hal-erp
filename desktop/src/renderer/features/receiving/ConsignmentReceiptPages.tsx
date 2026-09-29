import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate, useParams } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { EmptyState } from '../../shared/EmptyState'
import { ExportMenu } from '../../shared/ExportMenu'
import { PrintLetterhead } from '../../shared/PrintLetterhead'
import { PrintSignatures } from '../../shared/PrintSignatures'
import { RefreshButton } from '../../shared/RefreshButton'
import { StatusBadge } from '../../shared/StatusBadge'
import { useCreateSubmission } from '../../shared/useCreateSubmission'
import { useNotify } from '../../shared/notifications'
import { useUnsavedChanges } from '../../shared/UnsavedChangesContext'
import { formatDateTime, formatQuantity, unitLabel } from '../../shared/format'
import { receivingApi } from './api'
import type {
  ConsignmentReceiptRequest, ConsignmentReceiptResponse, PageResponse, ProducerResponse, ProductResponse, UnitOfMeasure
} from './types'
import { identityKey, RouteIdentityGuard } from '../definitions/routeIdentity'

const statusLabels = { DRAFT: 'Taslak', COMPLETED: 'Tamamlandı', REVERSED: 'Tersine Alındı' } as const

interface EditableItem {
  key: string
  productId: string
  quantity: string
  unit: UnitOfMeasure | ''
  unitWeightKg: string
  grossWeightKg: string
  tareWeightKg: string
  netWeightKg: string
  notes: string
}

interface FormState { producerId: string; receiptDate: string; notes: string; items: EditableItem[] }

export function ConsignmentReceiptListPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const [rows, setRows] = useState<ConsignmentReceiptResponse[]>([])
  const [producers, setProducers] = useState<ProducerResponse[]>([])
  const [status, setStatus] = useState('')
  const [search, setSearch] = useState('')
  const [pageNumber, setPageNumber] = useState(0)
  const [pageData, setPageData] = useState<PageResponse<ConsignmentReceiptResponse> | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const identity = useRef(new RouteIdentityGuard())
  const listKey = identityKey(currentUser?.id, selectedBranch?.id, status, search.trim(), String(pageNumber))
  identity.current.routeTo(listKey)

  const load = useCallback(async () => {
    if (!selectedBranch || !currentUser) return
    const request = identity.current.request(listKey)
    setLoading(true); setError(null); setRows([]); setPageData(null)
    const query = new URLSearchParams({ page: String(pageNumber), size: '25' })
    if (status) query.set('status', status)
    if (search.trim()) query.set('receiptNumber', search.trim())
    try {
      const [page, parties] = await Promise.all([
        receivingApi.searchConsignmentReceipts(selectedBranch.id, query.toString()),
        receivingApi.listProducers(currentUser.organizationId)
      ])
      if (request.isCurrent()) { setRows(page.content); setPageData(page); setProducers(parties) }
    } catch (caught) { if (request.isCurrent()) setError(errorMessage(caught, 'Emanet mal kabulleri yüklenemedi.')) }
    finally { if (request.isCurrent()) setLoading(false) }
  }, [currentUser, selectedBranch, status, search, pageNumber, listKey])
  useEffect(() => { void load() }, [load])

  if (!selectedBranch) return <EmptyState title="Şube erişimi bulunmuyor" description="Emanet mal kabul için erişilebilir bir şube gereklidir." />
  const producerNames = new Map(producers.map(row => [row.id, row.name]))
  return <div className="feature-page">
    <header className="page-header"><div><p className="eyebrow">Komisyon / Emanet</p><div className="title-row"><h1>Emanet Mal Kabulleri</h1><RefreshButton onClick={() => void load()} loading={loading} /></div><p>Fiziksel stok oluşturur; teslim alma anında müstahsil alacağı oluşturmaz.</p></div><div className="toolbar-actions"><Link className="secondary-link" to="/app/receiving">Satın Alma Kabulleri</Link><Link className="primary-link" to="/app/receiving/consignments/new">Yeni Emanet Kabul</Link></div></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    <div className="list-filters"><label className="search-field"><span>Fiş no</span><input type="search" maxLength={100} value={search} onChange={event => { setSearch(event.target.value); setPageNumber(0) }} /></label><label className="search-field"><span>Durum</span><select value={status} onChange={event => { setStatus(event.target.value); setPageNumber(0) }}><option value="">Tümü</option><option value="DRAFT">Taslak</option><option value="COMPLETED">Tamamlandı</option><option value="REVERSED">Tersine Alındı</option></select></label></div>
    <section className="table-card table-scroll">{loading && rows.length === 0 ? <div className="loading-state">Emanet kabuller yükleniyor…</div> : rows.length === 0
      ? <EmptyState title="Emanet mal kabul bulunmuyor" description="Komisyon için teslim alınan ilk ürünü yeni emanet kabul ile kaydedin." action={<Link className="primary-link" to="/app/receiving/consignments/new">Yeni Emanet Kabul</Link>} />
      : <table className="data-table"><thead><tr><th>Fiş No</th><th>Tarih</th><th>Müstahsil</th><th className="numeric-cell">Kalem</th><th>Durum</th><th /></tr></thead><tbody>{rows.map(row => <tr key={row.id} tabIndex={0} className="clickable-row" onDoubleClick={() => navigate(`/app/receiving/consignments/${row.id}`)}><td><strong>{row.receiptNumber}</strong></td><td>{formatDate(row.receiptDate)}</td><td>{producerNames.get(row.producerId) ?? 'Müstahsil'}</td><td className="numeric-cell">{row.items.length}</td><td><StatusBadge tone={row.status.toLowerCase() as 'draft' | 'completed' | 'reversed'}>{statusLabels[row.status]}</StatusBadge></td><td><Link className="table-link" to={`/app/receiving/consignments/${row.id}`}>Detay</Link></td></tr>)}</tbody></table>}
    </section>
    {pageData && <div className="pagination-controls"><button disabled={loading || pageData.first} onClick={() => setPageNumber(value => value - 1)}>Önceki</button><span>Sayfa {pageData.number + 1}/{Math.max(1, pageData.totalPages)}</span><button disabled={loading || pageData.last} onClick={() => setPageNumber(value => value + 1)}>Sonraki</button></div>}
  </div>
}

export function ConsignmentReceiptFormPage(): React.JSX.Element {
  const { receiptId } = useParams()
  const editing = Boolean(receiptId)
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const notify = useNotify()
  const submission = useCreateSubmission()
  const [producers, setProducers] = useState<ProducerResponse[]>([])
  const [products, setProducts] = useState<ProductResponse[]>([])
  const [receipt, setReceipt] = useState<ConsignmentReceiptResponse | null>(null)
  const [loadedReceiptId,setLoadedReceiptId]=useState<string|null>(null)
  const [loadedContext,setLoadedContext]=useState('')
  const [form, setForm] = useState<FormState>(() => ({ producerId: '', receiptDate: today(), notes: '', items: [emptyItem()] }))
  const [baseline, setBaseline] = useState('')
  const [loading, setLoading] = useState(editing)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const dirty = baseline !== '' && JSON.stringify(form) !== baseline
  const { setDirty } = useUnsavedChanges(dirty)
  const identity=useRef(new RouteIdentityGuard()),routeKey=identityKey(receiptId??'new',selectedBranch?.id);identity.current.routeTo(routeKey)

  useEffect(() => {
    if (!currentUser) return
    void Promise.all([receivingApi.listProducers(currentUser.organizationId), receivingApi.listProducts(currentUser.organizationId)])
      .then(([partyRows, productRows]) => { setProducers(partyRows.filter(row => row.active)); setProducts(productRows.filter(row => row.active)) })
      .catch(caught => setError(errorMessage(caught, 'Müstahsil ve ürün tanımları yüklenemedi.')))
  }, [currentUser])

  useEffect(() => {
    const request=identity.current.request(routeKey);setReceipt(null);setLoadedReceiptId(null);setLoadedContext('');setError(null);setBusy(false)
    if (!receiptId) { const initial = { producerId: '', receiptDate: today(), notes: '', items: [emptyItem()] }; setForm(initial); setBaseline(JSON.stringify(initial));setLoadedContext(routeKey);setLoading(false);return()=>request.cancel() }
    setLoading(true)
    void receivingApi.getConsignmentReceipt(receiptId).then(row => {
      if(!request.isCurrent()||row.id!==receiptId)return
      if (selectedBranch && row.branchId !== selectedBranch.id) { navigate('/app/receiving/consignments', { replace: true }); return }
      setReceipt(row);setLoadedReceiptId(row.id);setLoadedContext(routeKey)
      const initial: FormState = { producerId: row.producerId, receiptDate: row.receiptDate, notes: row.notes ?? '',
        items: row.items.map(item => ({ key: item.id, productId: item.productId, quantity: String(item.quantity), unit: item.unit,
          unitWeightKg: value(item.unitWeightKg), grossWeightKg: value(item.grossWeightKg), tareWeightKg: value(item.tareWeightKg),
          netWeightKg: value(item.netWeightKg), notes: item.notes ?? '' })) }
      setForm(initial); setBaseline(JSON.stringify(initial))
    }).catch(caught => {if(request.isCurrent())setError(errorMessage(caught, 'Emanet mal kabul taslağı yüklenemedi.'))}).finally(() => {if(request.isCurrent())setLoading(false)})
    return()=>request.cancel()
  }, [receiptId, selectedBranch, navigate,routeKey])

  const productMap = useMemo(() => new Map(products.map(row => [row.id, row])), [products])
  if (!selectedBranch) return <Navigate to="/app/receiving/consignments" replace />
  if (editing && receipt && receipt.status !== 'DRAFT') return <Navigate to={`/app/receiving/consignments/${receipt.id}`} replace />

  function updateItem(key: string, patch: Partial<EditableItem>): void {
    setForm(current => ({ ...current, items: current.items.map(item => item.key === key ? { ...item, ...patch } : item) }))
  }
  function selectProduct(item: EditableItem, productId: string): void {
    const product = productMap.get(productId)
    updateItem(item.key, { productId, unit: product?.defaultUnit ?? '' })
  }
  async function submit(event: FormEvent): Promise<void> {
    event.preventDefault(); setError(null)
    if (!selectedBranch) return
    if(loadedContext!==routeKey||(editing&&(!receiptId||loadedReceiptId!==receiptId))){setError('Yüklü emanet kabul geçerli rota ile eşleşmiyor.');return}
    const branchId = selectedBranch.id
    const validation = validate(form)
    if (validation) { setError(validation); return }
    const payload = toRequest(form)
    setBusy(true);const request=identity.current.request(routeKey)
    try {
      const saved = loadedReceiptId
        ? await receivingApi.updateConsignmentReceipt(loadedReceiptId, payload)
        : await submission.execute({ branchId, payload }, key => receivingApi.createConsignmentReceipt(branchId, payload, key))
      if(!request.isCurrent())return
      setDirty(false); notify.success(editing ? 'Emanet mal kabul taslağı güncellendi.' : 'Emanet mal kabul taslağı kaydedildi.')
      navigate(`/app/receiving/consignments/${saved.id}`, { replace: true })
    } catch (caught) { if(request.isCurrent())setError(errorMessage(caught, 'Emanet mal kabul taslağı kaydedilemedi.')) }
    finally { if(request.isCurrent())setBusy(false) }
  }

  if (loading||loadedContext!==routeKey) return <div className="loading-state page-loading">Emanet mal kabul yükleniyor…</div>
  return <form className="feature-page transaction-document-form receipt-v2" onSubmit={event => void submit(event)}>
    <header className="page-header"><div><p className="eyebrow">Komisyon / Emanet</p><h1>{editing ? 'Emanet Mal Kabul Taslağını Düzenle' : 'Yeni Emanet Mal Kabul'}</h1><p>Satın alma maliyeti veya müstahsil alacağı bu aşamada oluşmaz.</p></div></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    <section className="form-card"><div className="form-grid"><label className="field">Müstahsil *<select disabled={busy} value={form.producerId} onChange={event => setForm(current => ({ ...current, producerId: event.target.value }))}><option value="">Seçin</option>{producers.map(row => <option key={row.id} value={row.id}>{row.name}</option>)}</select></label><label className="field">Fiş tarihi *<input disabled={busy} type="date" value={form.receiptDate} onChange={event => setForm(current => ({ ...current, receiptDate: event.target.value }))} /></label><label className="field detail-wide">Not<textarea disabled={busy} maxLength={1000} rows={2} value={form.notes} onChange={event => setForm(current => ({ ...current, notes: event.target.value }))} /></label></div></section>
    <section className="form-card"><div className="section-heading"><div><h2>Ürünler</h2><p>Miktarlar fiziksel doğrulamaya göre kaydedilir.</p></div></div>
      <div className="table-scroll"><table className="data-table"><thead><tr><th>Ürün</th><th>Miktar</th><th>Birim</th><th>Brüt KG</th><th>Dara KG</th><th>Net KG</th><th>Not</th><th /></tr></thead><tbody>{form.items.map(item => <tr key={item.key}><td><select disabled={busy} aria-label="Ürün" value={item.productId} onChange={event => selectProduct(item, event.target.value)}><option value="">Seçin</option>{products.map(product => <option key={product.id} value={product.id}>{product.code} · {product.name}</option>)}</select></td><td><input disabled={busy} aria-label="Miktar" inputMode="decimal" value={item.quantity} onChange={event => updateItem(item.key, { quantity: decimal(event.target.value) })} /></td><td><input aria-label="Birim" readOnly value={item.unit?unitLabel(item.unit):''}/></td><td><input disabled={busy} aria-label="Brüt KG" inputMode="decimal" value={item.grossWeightKg} onChange={event => updateWeights(item, 'grossWeightKg', decimal(event.target.value), updateItem)} /></td><td><input disabled={busy} aria-label="Dara KG" inputMode="decimal" value={item.tareWeightKg} onChange={event => updateWeights(item, 'tareWeightKg', decimal(event.target.value), updateItem)} /></td><td><input aria-label="Net KG" value={item.netWeightKg} readOnly /></td><td><input disabled={busy} aria-label="Satır notu" maxLength={500} value={item.notes} onChange={event => updateItem(item.key, { notes: event.target.value })} /></td><td><button type="button" className="row-icon danger" aria-label="Satırı kaldır" disabled={busy||form.items.length === 1} onClick={() => setForm(current => ({ ...current, items: current.items.filter(row => row.key !== item.key) }))}>×</button></td></tr>)}</tbody></table></div>
      <button type="button" className="add-line-button" disabled={busy} onClick={() => setForm(current => ({ ...current, items: [...current.items, emptyItem()] }))}>+ Satır Ekle</button>
    </section>
    <div className="document-actionbar"><span className="document-actionbar-state">{dirty ? 'Kaydedilmemiş değişiklikler var' : ''}</span><div className="document-actionbar-buttons"><Link className="secondary-link" to={editing && receiptId ? `/app/receiving/consignments/${receiptId}` : '/app/receiving/consignments'}>Vazgeç</Link><button className="primary-button compact" disabled={busy||loadedContext!==routeKey}>{busy ? 'Kaydediliyor…' : 'Taslağı Kaydet'}</button></div></div>
  </form>
}

export function ConsignmentReceiptDetailPage(): React.JSX.Element {
  const { receiptId } = useParams()
  const { currentUser, selectedBranch } = useAuth()
  const notify = useNotify()
  const [row, setRow] = useState<ConsignmentReceiptResponse | null>(null)
  const [producers, setProducers] = useState<ProducerResponse[]>([])
  const [products, setProducts] = useState<ProductResponse[]>([])
  const [action, setAction] = useState<'complete' | 'reverse' | null>(null)
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const load = useCallback(async () => {
    if (!receiptId || !currentUser) return
    setError(null)
    try {
      const [receipt, partyRows, productRows] = await Promise.all([receivingApi.getConsignmentReceipt(receiptId), receivingApi.listProducers(currentUser.organizationId), receivingApi.listProducts(currentUser.organizationId)])
      if (selectedBranch && receipt.branchId !== selectedBranch.id) { setError('Bu kayıt seçili şubeye ait değil.'); return }
      setRow(receipt); setProducers(partyRows); setProducts(productRows)
    } catch (caught) { setError(errorMessage(caught, 'Emanet mal kabul yüklenemedi.')) }
  }, [receiptId, currentUser, selectedBranch])
  useEffect(() => { void load() }, [load])
  async function execute(): Promise<void> {
    if (!row || !action || action === 'reverse' && reason.trim().length < 3) { setError('Tersine alma nedeni en az 3 karakter olmalıdır.'); return }
    setBusy(true); setError(null)
    try {
      const saved = action === 'complete' ? await receivingApi.completeConsignmentReceipt(row.id) : await receivingApi.reverseConsignmentReceipt(row.id, reason.trim())
      setRow(saved); setAction(null); setReason('')
      notify.success(action === 'complete' ? 'Emanet kabul tamamlandı; fiziksel stok oluşturuldu.' : 'Emanet kabul tersine alındı.')
    } catch (caught) { setError(errorMessage(caught, action === 'complete' ? 'Emanet kabul tamamlanamadı.' : 'Emanet kabul tersine alınamadı.')) }
    finally { setBusy(false) }
  }
  if (!receiptId || !selectedBranch) return <Navigate to="/app/receiving/consignments" replace />
  if (!row) return <div className="feature-page">{error ? <div className="page-error">{error}</div> : <div className="loading-state page-loading">Emanet mal kabul yükleniyor…</div>}<Link className="secondary-link" to="/app/receiving/consignments">Listeye dön</Link></div>
  const producer = producers.find(item => item.id === row.producerId)
  const productNames = new Map(products.map(item => [item.id, `${item.code} · ${item.name}`]))
  return <div className="feature-page">
    <PrintLetterhead title={`Emanet Mal Kabul ${row.receiptNumber}`} subtitle={`${producer?.name ?? 'Müstahsil'} · ${formatDate(row.receiptDate)}`} />
    <header className="page-header"><div><p className="eyebrow">Komisyon / Emanet</p><div className="title-with-status"><h1>{row.receiptNumber}</h1><StatusBadge tone={row.status.toLowerCase() as 'draft' | 'completed' | 'reversed'}>{statusLabels[row.status]}</StatusBadge><RefreshButton onClick={() => void load()} /></div><p>{formatDate(row.receiptDate)} · {producer?.name ?? 'Müstahsil'}</p></div>
      <div className="toolbar-actions">
        <ExportMenu fileName={`emanet-mal-kabul-${row.receiptNumber}`} csvHint="Ürün satırları" csvRows={() => [
          ['Emanet mal kabul no', row.receiptNumber], ['Müstahsil', producer?.name ?? ''], ['Tarih', formatDate(row.receiptDate)], ['Durum', statusLabels[row.status]], [],
          ['Ürün', 'Miktar', 'Birim', 'Brüt KG', 'Dara KG', 'Net KG', 'Not'],
          ...row.items.map(item => [productNames.get(item.productId) ?? '', item.quantity, item.unit, item.grossWeightKg ?? '', item.tareWeightKg ?? '', item.netWeightKg ?? '', item.notes ?? ''])
        ]} />
        <Link className="secondary-link" to="/app/receiving/consignments">Listeye Dön</Link>
        {row.status === 'DRAFT' && <><Link className="secondary-link" to={`/app/receiving/consignments/${row.id}/edit`}>Düzenle</Link><button className="primary-button compact" onClick={() => setAction('complete')}>Tamamla</button></>}
        {row.status === 'COMPLETED' && <button className="danger-button" onClick={() => setAction('reverse')}>Tersine Al</button>}
      </div>
    </header>
    {error && <div className="page-error" role="alert">{error}</div>}
    <div className="readonly-note">Bu kayıt emanet fiziksel stoktur. Tamamlama, PRODUCER_PURCHASE hareketi veya müstahsil borcu oluşturmaz; hesaplaşma/icmal sonraki fazdadır.</div>
    <section className="form-card"><div className="detail-cards"><div><span>Müstahsil</span><strong>{producer?.name ?? row.producerId}</strong></div><div><span>Fiş tarihi</span><strong>{formatDate(row.receiptDate)}</strong></div><div><span>Tamamlanma</span><strong>{row.completedAt ? formatDateTime(row.completedAt) : '—'}</strong></div><div><span>Tersine alma</span><strong>{row.reversedAt ? formatDateTime(row.reversedAt) : '—'}</strong></div></div>{row.notes && <p>{row.notes}</p>}{row.reversalReason && <p><strong>Tersine alma nedeni:</strong> {row.reversalReason}</p>}</section>
    <section className="table-card table-scroll"><table className="data-table"><thead><tr><th>Ürün</th><th>Miktar</th><th>Brüt KG</th><th>Dara KG</th><th>Net KG</th><th>Not</th></tr></thead><tbody>{row.items.map(item => <tr key={item.id}><td>{productNames.get(item.productId) ?? 'Ürün'}</td><td>{formatQuantity(item.quantity, item.unit)}</td><td>{item.grossWeightKg == null ? '—' : formatQuantity(item.grossWeightKg, 'KG')}</td><td>{item.tareWeightKg == null ? '—' : formatQuantity(item.tareWeightKg, 'KG')}</td><td>{item.netWeightKg == null ? '—' : formatQuantity(item.netWeightKg, 'KG')}</td><td>{item.notes ?? '—'}</td></tr>)}</tbody></table></section>
    <PrintSignatures preparedByCurrentUser parties={[{ title: 'Teslim alan', note: 'Hal personeli / HAL ERP kullanıcısı' }, { title: 'Teslim eden', note: producer?.name ?? 'Müstahsil' }]} />
    {action === 'complete' && <ConfirmDialog title="Emanet kabul tamamlansın mı?" confirmLabel="Fiziksel Stoğu Oluştur" busy={busy} onClose={() => setAction(null)} onConfirm={() => void execute()}><p>Her ürün için CONSIGNMENT provenanslı lot ve stok hareketi oluşturulacak.</p><p>Müstahsil alacağı oluşturulmayacak.</p></ConfirmDialog>}
    {action === 'reverse' && <ConfirmDialog title="Emanet kabul tersine alınsın mı?" confirmLabel="Tersine Al" danger busy={busy} onClose={() => { setAction(null); setReason('') }} onConfirm={() => void execute()}><p>Yalnız hiç tüketilmemiş lotlar güvenle tersine alınabilir. Geçmiş silinmez; ters kayıt eklenir.</p><label className="field">Neden *<textarea rows={3} minLength={3} maxLength={500} value={reason} onChange={event => setReason(event.target.value)} /></label></ConfirmDialog>}
  </div>
}

function toRequest(form: FormState): ConsignmentReceiptRequest {
  return { producerId: form.producerId, receiptDate: form.receiptDate, notes: nullable(form.notes), items: form.items.map(item => ({
    productId: item.productId, quantity: item.quantity, unit: item.unit as UnitOfMeasure, unitWeightKg: nullable(item.unitWeightKg),
    grossWeightKg: nullable(item.grossWeightKg), tareWeightKg: nullable(item.tareWeightKg), netWeightKg: nullable(item.netWeightKg), notes: nullable(item.notes)
  })) }
}
function validate(form: FormState): string | null {
  if (!form.producerId || !form.receiptDate) return 'Müstahsil ve fiş tarihi zorunludur.'
  if (form.items.length === 0) return 'En az bir ürün satırı gereklidir.'
  const ids = form.items.map(item => item.productId)
  if (ids.some(id => !id) || new Set(ids).size !== ids.length) return 'Her satırda farklı bir ürün seçilmelidir.'
  for (const item of form.items) {
    if (!item.unit || !positive(item.quantity)) return 'Her satır için pozitif, en fazla üç ondalıklı miktar ve birim zorunludur.'
    for (const weight of [item.unitWeightKg, item.grossWeightKg, item.tareWeightKg, item.netWeightKg]) if (weight && !nonNegative(weight)) return 'Ağırlıklar negatif olamaz ve en fazla üç ondalıklı olmalıdır.'
    if (item.grossWeightKg && item.tareWeightKg && scaledQuantity(item.tareWeightKg) > scaledQuantity(item.grossWeightKg)) return 'Dara ağırlığı brüt ağırlığı aşamaz.'
  }
  return null
}
function updateWeights(item: EditableItem, field: 'grossWeightKg' | 'tareWeightKg', input: string, update: (key: string, patch: Partial<EditableItem>) => void): void {
  const next = { ...item, [field]: input }
  const gross = next.grossWeightKg ? scaledQuantity(next.grossWeightKg) : null
  const tare = next.tareWeightKg ? scaledQuantity(next.tareWeightKg) : null
  const net = gross != null && tare != null && gross >= tare ? formatScaledQuantity(gross - tare) : ''
  update(item.key, { [field]: input, netWeightKg: net })
}
function emptyItem(): EditableItem { return { key: crypto.randomUUID(), productId: '', quantity: '', unit: 'KG', unitWeightKg: '', grossWeightKg: '', tareWeightKg: '', netWeightKg: '', notes: '' } }
function decimal(input: string): string { return input.replace(',', '.').replace(/[^\d.]/g, '').replace(/(\..*)\./g, '$1') }
function positive(input: string): boolean { return /^\d{1,16}(\.\d{1,3})?$/.test(input) && scaledQuantity(input) > 0n }
function nonNegative(input: string): boolean { return /^\d{1,16}(\.\d{1,3})?$/.test(input) }
function scaledQuantity(input: string): bigint {
  const [whole, fraction = ''] = input.split('.')
  return BigInt(whole || '0') * 1000n + BigInt(fraction.padEnd(3, '0'))
}
function formatScaledQuantity(input: bigint): string {
  const whole = input / 1000n
  const fraction = String(input % 1000n).padStart(3, '0').replace(/0+$/, '')
  return fraction ? `${whole}.${fraction}` : String(whole)
}
function nullable(input: string): string | null { return input.trim() || null }
function value(input: string | number | null): string { return input == null ? '' : String(input) }
function today(): string { const now = new Date(); return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}` }
function formatDate(input: string): string { return input.split('-').reverse().join('.') }
function errorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu şubedeki emanet mal kabul kayıtlarına erişim yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Emanet mal kabul kaydı bulunamadı.'
    return error.details.message || fallback
  }
  return fallback
}
