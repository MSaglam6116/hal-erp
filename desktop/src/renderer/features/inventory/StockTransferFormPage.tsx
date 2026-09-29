import { useCreateSubmission } from '../../shared/useCreateSubmission'
import { useSubmissionLock } from '../../shared/useSubmissionLock'
import { BusinessNumberField } from '../../shared/BusinessNumberField'
import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, Navigate, useNavigate, useParams } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { useNotify } from '../../shared/notifications'
import { useUnsavedChanges } from '../../shared/UnsavedChangesContext'
import { formatQuantity, unitLabel } from '../../shared/format'
import { ProductSelector } from '../products/ProductSelector'
import { inventoryApi } from './api'
import type { BranchInventoryResponse, StockTransferItemRequest, StockTransferRequest } from './types'
import { DocumentSummary } from '../../shared/DocumentSummary'
import { quantitySummary } from '../../shared/documentMath'
import { InfoTip } from '../../shared/InfoTip'
import { RouteIdentityGuard } from '../definitions/routeIdentity'

interface Item extends StockTransferItemRequest { key: string }
const blank = (): Item => ({ key: crypto.randomUUID(), productId: '', quantity: '', unit: 'KG', notes: null })
export function StockTransferFormPage(): React.JSX.Element {
  const { transferId } = useParams(), edit = !!transferId
  const { currentUser, selectedBranch } = useAuth(); const navigate = useNavigate()
  const notify = useNotify()
  const allowed = currentUser?.roles.some(r => r === 'ORG_ADMIN' || r === 'MANAGER') ?? false
  const [sourceBranchId, setSource] = useState(selectedBranch?.id ?? ''), [destinationBranchId, setDestination] = useState('')
  const [transferNumber, setNumber] = useState(''), [transferDate, setDate] = useState(new Date().toISOString().slice(0, 10)), [notes, setNotes] = useState('')
  const [items, setItems] = useState<Item[]>([blank()]),[stock,setStock]=useState<BranchInventoryResponse[]>([])
  const submission = useCreateSubmission()
  const [ready, setReady] = useState(false), [busy, setBusy] = useSubmissionLock(), [dirty, setDirtyLocal] = useState(false), [immutable, setImmutable] = useState(false), [error, setError] = useState<string | null>(null)
  const [loadedTransferId,setLoadedTransferId]=useState<string|null>(null)
  const identity=useRef(new RouteIdentityGuard()),routeKey=transferId??'new';identity.current.routeTo(routeKey)
  const productInputs=useRef(new Map<string,HTMLInputElement>()),quantityInputs=useRef(new Map<string,HTMLInputElement>())
  const { setDirty, guardAction } = useUnsavedChanges(dirty)
  const touch = (): void => setDirtyLocal(true)
  useEffect(()=>{if(!currentUser||!allowed)return;const routeRequest=identity.current.request(routeKey);setReady(false);setImmutable(false);setError(null);setLoadedTransferId(null);setDirtyLocal(false);setBusy(false);setDestination('');setNumber('');setDate(new Date().toISOString().slice(0,10));setNotes('');setItems([blank()]);const request=edit&&transferId?inventoryApi.getTransfer(transferId):Promise.resolve(null);void request.then(t=>{if(t){if(!routeRequest.accepts(t.id))return;setLoadedTransferId(t.id);if(t.status!=='DRAFT'){setImmutable(true);setError('Tamamlanmış, tersine alınmış veya iptal edilmiş transfer düzenlenemez.');setReady(true);return}setSource(t.sourceBranchId);setDestination(t.destinationBranchId);setNumber(t.transferNumber);setDate(t.transferDate);setNotes(t.notes??'');setItems(t.items.map(i=>({key:i.id,productId:i.productId,quantity:String(i.quantity),unit:i.unit,notes:i.notes})))}else if(routeRequest.isCurrent()){setSource(selectedBranch?.id??'')}if(routeRequest.isCurrent())setReady(true)}).catch(e=>{if(routeRequest.isCurrent()){setError(msg(e));setReady(true)}});return()=>routeRequest.cancel()},[currentUser,allowed,edit,transferId,routeKey,selectedBranch?.id,setBusy])
  useEffect(() => { if (!sourceBranchId) {setStock([]);return};let active=true;void inventoryApi.getBranchInventory(sourceBranchId).then(rows=>{if(active)setStock(rows)}).catch(() => {if(active)setStock([])});return()=>{active=false} }, [sourceBranchId])
  const validation = useMemo(() => { if (!sourceBranchId || !destinationBranchId) return 'Kaynak ve hedef şube seçin.'; if (sourceBranchId === destinationBranchId) return 'Kaynak ve hedef şube aynı olamaz.'; if (!items.length) return 'En az bir kalem ekleyin.'; const seen = new Set<string>(); for (const i of items) { if (!i.productId || Number(i.quantity) <= 0) return 'Her kalemde ürün ve pozitif miktar zorunludur.'; if (seen.has(i.productId)) return 'Aynı ürün birden fazla satırda kullanılamaz.'; seen.add(i.productId) } return null }, [sourceBranchId, destinationBranchId, transferNumber, items])
  if (!allowed) return <Navigate to="/app/inventory" replace />
  const save = async (): Promise<void> => { if(edit&&(!transferId||loadedTransferId!==transferId||!identity.current.matches(routeKey,transferId))){setError('Yüklü transfer geçerli rota ile eşleşmiyor.');return}if (validation) { setError(validation); return } if (!setBusy(true)) return;const mutation=identity.current.request(routeKey); setError(null); const payload: StockTransferRequest = { sourceBranchId, destinationBranchId, transferDate, notes: notes.trim() || null, items: items.map(({ key: _, ...i }) => ({ ...i, notes: i.notes?.trim() || null })) }; try { const saved = edit && loadedTransferId ? await inventoryApi.updateTransfer(loadedTransferId, payload) : await submission.execute(payload, key => inventoryApi.createTransfer(payload, key));if(!mutation.isCurrent())return; setDirty(false); setDirtyLocal(false); notify.success(edit ? 'Transfer taslağı güncellendi.' : 'Transfer taslağı kaydedildi.'); navigate(`/app/inventory/transfers/${saved.id}`, { replace: true }) } catch (e) { if(mutation.isCurrent())setError(msg(e)) } finally { if(mutation.isCurrent())setBusy(false) } }
  const branches = currentUser?.accessibleBranches ?? []
  const sourceBranch = branches.find(branch => branch.id === sourceBranchId)
  const destinationBranch = branches.find(branch => branch.id === destinationBranchId)
  const addItem=():void=>{const item=blank();setItems(values=>[...values,item]);touch();requestAnimationFrame(()=>productInputs.current.get(item.key)?.focus())}
  const removeItem=(index:number):void=>{const target=items[index+1]??items[index-1];setItems(values=>values.filter((_,candidate)=>candidate!==index));touch();if(target)requestAnimationFrame(()=>productInputs.current.get(target.key)?.focus())}
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Stok Transferi</p><div className="title-row"><h1>{edit ? 'Transfer Taslağını Düzenle' : 'Yeni Stok Transferi'}</h1><InfoTip align="start" text="Şubeler arası, finansal etkisiz stok hareketi" /></div></div></header>{error && <div className="page-error">{error}</div>}{immutable && transferId && <div className="empty-state table-card"><strong>Bu transfer salt okunurdur.</strong><p>Yalnız taslak transferler düzenlenebilir.</p><Link className="primary-link" to={`/app/inventory/transfers/${transferId}`}>Detaya Dön</Link></div>}{ready && !immutable && <form className="form-card definition-form" onSubmit={e => { e.preventDefault(); void save() }}>
    <label className="field">Kaynak Şube<select disabled={busy} value={sourceBranchId} onChange={e => { setSource(e.target.value); touch() }}>{branches.map(b => <option key={b.id} value={b.id}>{b.code} · {b.name}</option>)}</select></label><label className="field">Hedef Şube<select disabled={busy} value={destinationBranchId} onChange={e => { setDestination(e.target.value); touch() }}><option value="">Şube seçin</option>{branches.map(b => <option key={b.id} value={b.id} disabled={b.id === sourceBranchId}>{b.code} · {b.name}</option>)}</select></label>
    <BusinessNumberField label="Transfer No" value={transferNumber} /><label className="field">Transfer Tarihi<input disabled={busy} type="date" value={transferDate} onChange={e => { setDate(e.target.value); touch() }} /></label><label className="field field-wide">Not<textarea disabled={busy} value={notes} maxLength={1000} onChange={e => { setNotes(e.target.value); touch() }} /></label>
    <div className="field-wide"><div className="section-heading"><div><h2>Transfer Kalemleri<InfoTip text="Stok yeterliliği tamamlamada sunucu tarafından doğrulanır." /></h2></div><button type="button" className="secondary-button" disabled={busy} onClick={addItem}>Kalem Ekle</button></div>{items.map((item,index)=>{const available=stock.find(s=>s.productId===item.productId),excluded=new Set(items.map(value=>value.productId).filter(Boolean));return <div className="item-editor-row" key={item.key}><label className="field">Ürün<ProductSelector disabled={busy} value={item.productId} excludeIds={excluded} inputRef={element=>setInputRef(productInputs.current,item.key,element)} onChange={product=>{setItems(values=>values.map((value,n)=>n===index?{...value,productId:product?.id??'',unit:product?.defaultUnit??'KG'}:value));touch();if(product)requestAnimationFrame(()=>quantityInputs.current.get(item.key)?.focus())}}/></label><label className="field">Birim<input readOnly value={item.productId?unitLabel(item.unit):''}/></label><label className="field">Miktar<input disabled={busy} ref={element=>setInputRef(quantityInputs.current,item.key,element)} type="number" min="0.001" step="0.001" value={item.quantity} onChange={e=>{setItems(x=>x.map((v,n)=>n===index?{...v,quantity:e.target.value}:v));touch()}}/></label><div className="detail-item"><span>Kaynak stok</span><strong>{item.productId?formatQuantity(available?.totalQuantity??0,item.unit):'—'}</strong></div><label className="field">Satır Notu<input disabled={busy} value={item.notes??''} onChange={e=>{setItems(x=>x.map((v,n)=>n===index?{...v,notes:e.target.value}:v));touch()}}/></label><button type="button" className="danger-button compact" disabled={busy||items.length===1} onClick={()=>removeItem(index)}>Kaldır</button></div>})}</div>
    <div className="field-wide"><DocumentSummary title="Transfer Özeti" note="Finansal etki oluşturmaz; kesin stok yeterliliği tamamlamada doğrulanır." rows={[
      {label:'Kalem',value:String(items.filter(item=>item.productId).length)},
      {label:'Toplam miktar',value:quantitySummary(items)},
      {label:'Kaynak',value:sourceBranch?`${sourceBranch.code} · ${sourceBranch.name}`:'—'},
      {label:'Hedef',value:destinationBranch?`${destinationBranch.code} · ${destinationBranch.name}`:'—',prominent:true}
    ]}/></div>
    <div className="form-actions"><button type="button" className="secondary-button" onClick={() => guardAction(() => navigate('/app/inventory/transfers'))}>Vazgeç</button><button className="primary-button compact" disabled={busy}>{busy ? 'Kaydediliyor…' : edit ? 'Değişiklikleri Kaydet' : 'Taslak Oluştur'}</button></div>
  </form>}</div>
}
function msg(e: unknown): string { return e instanceof ApiClientError ? e.details.message : 'Sunucuya ulaşılamıyor.' }
function setInputRef(map:Map<string,HTMLInputElement>,key:string,element:HTMLInputElement|null):void{if(element)map.set(key,element);else map.delete(key)}
