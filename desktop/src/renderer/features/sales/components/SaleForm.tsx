import { useEffect, useMemo, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ApiClientError } from '../../../api/client'
import { useUnsavedChanges } from '../../../shared/UnsavedChangesContext'
import { SaleItemsEditor } from './SaleItemsEditor'
import { salesApi } from '../api'
import { useShortcutActions } from '../../../shortcuts/KeyboardShortcutsContext'
import { PartySelector } from '../../parties/PartySelector'
import type { PartyOption } from '../../parties/PartySelector'
import { DocumentSummary } from '../../../shared/DocumentSummary'
import { lineMoney, moneySum, quantitySummary } from '../../../shared/documentMath'
import { formatMoney } from '../../../shared/format'
import type { BranchInventoryResponse, SaleFormValues,
  SaleResponse, UnitOfMeasure, UpdateSaleRequest, ManualCommercialRuleSummary, CommercialRulePreviewItem, CommercialCalculationType, CommercialRulePreviewResponse } from '../types'

interface SaleFormProps {
  mode: 'create' | 'edit'
  organizationId:string
  branchLabel: string
  initialValues: SaleFormValues
  persistedManualRules:ManualCommercialRuleSummary[]
  inventory: Map<string, BranchInventoryResponse>
  loadingLookups: boolean
  refreshingStock: boolean
  onRefreshStock: () => void
  onSubmit: (payload: UpdateSaleRequest) => Promise<SaleResponse>
  onSaved: (sale: SaleResponse) => void
  onReload?: () => void
}

export function SaleForm({ mode, organizationId, branchLabel, initialValues, persistedManualRules, inventory, loadingLookups,
  refreshingStock, onRefreshStock, onSubmit, onSaved, onReload }: SaleFormProps): React.JSX.Element {
  const [values, setValues] = useState(initialValues)
  const navigate = useNavigate()
  const formRef = useRef<HTMLFormElement>(null)
  const baseline = useRef(serialize(initialValues))
  const [submitting, setSubmitting] = useState(false)
  const submittingRef = useRef(false)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [requestError, setRequestError] = useState<string | null>(null)
  const [conflict, setConflict] = useState(false)
  const [manualRules,setManualRules]=useState<ManualCommercialRuleSummary[]>([])
  const [rulePreview,setRulePreview]=useState<CommercialRulePreviewResponse|null>(null)
  const [previewLoading,setPreviewLoading]=useState(false)
  const [rulesError,setRulesError]=useState<string|null>(null)
  const [previewError,setPreviewError]=useState<string|null>(null)
  const [selectedCustomer,setSelectedCustomer]=useState<PartyOption|null>(null)
  const dirty = serialize(values) !== baseline.current
  const { setDirty, guardAction } = useUnsavedChanges(dirty)
  useShortcutActions({
    save: () => { if (!submittingRef.current && !loadingLookups) formRef.current?.requestSubmit() },
    cancel: () => guardAction(() => navigate(mode === 'edit' ? '..' : '/app/sales', { relative: mode === 'edit' ? 'path' : undefined })),
    refresh: () => { if (!submitting) onRefreshStock() }
  })
  const lineAmounts=useMemo(()=>values.items.map(item=>lineMoney(item.quantity,item.unitPrice)),[values.items])
  const subtotal=useMemo(()=>moneySum(lineAmounts),[lineAmounts])
  const enteredItemCount=values.items.filter(item=>item.productId).length
  const hasIncompleteLine=values.items.some((item,index)=>Boolean(item.productId||item.quantity||item.unitPrice)&&lineAmounts[index]===null)
  useEffect(()=>{let active=true;setRulesError(null);void salesApi.selectableManualRules(organizationId,values.saleDate).then(manual=>{if(active)setManualRules(manual)}).catch(()=>{if(active)setRulesError('Ticari kurallar yüklenemedi.')});return()=>{active=false}},[organizationId,values.saleDate])
  useEffect(()=>{let active=true;setPreviewLoading(true);setPreviewError(null);const timer=window.setTimeout(()=>{void salesApi.previewRules(organizationId,values.saleDate,subtotal,values.selectedManualCommercialRuleIds).then(preview=>{if(active)setRulePreview(preview)}).catch(()=>{if(active){setRulePreview(null);setPreviewError('Ticari kural önizlemesi hesaplanamadı.')}}).finally(()=>{if(active)setPreviewLoading(false)})},220);return()=>{active=false;window.clearTimeout(timer)}},[organizationId,values.saleDate,subtotal,values.selectedManualCommercialRuleIds])
  const visibleManualRules=useMemo(()=>{const byId=new Map(manualRules.map(rule=>[rule.id,rule]));for(const rule of persistedManualRules)if(!byId.has(rule.id))byId.set(rule.id,rule);return [...byId.values()]},[manualRules,persistedManualRules])
  const automaticRules=rulePreview?.matchingRules.filter(rule=>rule.autoApply)??[]

  async function submit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault()
    if (submittingRef.current) return
    const validationErrors = validate(values)
    setErrors(validationErrors); setRequestError(null); setConflict(false)
    if (Object.keys(validationErrors).length > 0) return
    const payload: UpdateSaleRequest = {
      customerId: values.customerId, saleNumber: values.saleNumber.trim(), saleDate: values.saleDate,
      notes: nullable(values.notes), selectedManualCommercialRuleIds:values.selectedManualCommercialRuleIds, items: values.items.map(item => ({
        productId: item.productId, quantity: item.quantity, unit: item.unit as UnitOfMeasure,
        unitPrice: item.unitPrice, notes: nullable(item.notes)
      }))
    }
    submittingRef.current = true
    setSubmitting(true)
    try {
      const saved = await onSubmit(payload)
      baseline.current = serialize(values)
      setDirty(false)
      onSaved(saved)
    } catch (caught) {
      if (caught instanceof ApiClientError && caught.details.status === 409) setConflict(true)
      setRequestError(requestErrorMessage(caught, mode))
    } finally { submittingRef.current = false; setSubmitting(false) }
  }

  return <form ref={formRef} className="feature-page" onSubmit={event => void submit(event)}>
    <header className="page-header"><div><p className="eyebrow">Satış</p>
      <div className="title-with-status"><h1>{mode === 'edit' ? 'Satış Taslağını Düzenle' : 'Yeni Satış'}</h1>
        {mode === 'edit' && <span className="status-badge status-draft">Taslak</span>}</div><p>{branchLabel}</p></div>
      <div className="toolbar-actions"><Link className="secondary-link" to={mode === 'edit' ? '..' : '/app/sales'}
        relative={mode === 'edit' ? 'path' : undefined}>Vazgeç</Link>
        <button className="primary-button compact" disabled={submitting || loadingLookups || selectedCustomer?.risk?.effectiveStatus==='BLOCKED'}>
          {submitting ? 'Kaydediliyor…' : mode === 'edit' ? 'Değişiklikleri Kaydet' : 'Taslak Olarak Kaydet'}
        </button></div></header>
    {requestError && <div className="page-error" role="alert"><span>{requestError}</span>
      {conflict && mode === 'edit' && <div className="toolbar-actions">
        {onReload && <button type="button" className="secondary-button" onClick={() => guardAction(onReload)}>Kaydı Yenile</button>}
        <Link className="secondary-link" to=".." relative="path">Detaya Dön</Link>
      </div>}</div>}
    <section className="form-card header-form">
      <label className="field">Müşteri<PartySelector kind="customer" value={values.customerId} autoFocus disabled={submitting}
        onResolved={setSelectedCustomer} onChange={customer => { setSelectedCustomer(customer); setValues(current => ({ ...current, customerId: customer?.id ?? '' })) }}/>
        {errors.customerId && <span className="field-error">{errors.customerId}</span>}</label>
      <label className="field">Satış numarası<input value={values.saleNumber} maxLength={100} disabled={submitting}
        onChange={event => setValues(current => ({ ...current, saleNumber: event.target.value }))} />
        {errors.saleNumber && <span className="field-error">{errors.saleNumber}</span>}</label>
      <label className="field">Satış tarihi<input type="date" value={values.saleDate} disabled={submitting}
        onChange={event => setValues(current => ({ ...current, saleDate: event.target.value }))} />
        {errors.saleDate && <span className="field-error">{errors.saleDate}</span>}</label>
      <label className="field notes-field">Notlar<textarea rows={2} value={values.notes} maxLength={1000} disabled={submitting}
        onChange={event => setValues(current => ({ ...current, notes: event.target.value }))} /></label>
    </section>
    {selectedCustomer?.risk&&selectedCustomer.risk.effectiveStatus!=='NORMAL'&&<section className={`customer-risk-banner ${selectedCustomer.risk.effectiveStatus==='BLOCKED'?'blocked':'warning'}`} role="alert"><strong>{selectedCustomer.risk.effectiveStatus==='BLOCKED'?'⛔ Bu müşteriye satış işlemi yapılamaz.':'⚠ Bu müşteri risk uyarısında.'}</strong>{selectedCustomer.risk.reason&&<p>{selectedCustomer.risk.reason}</p>}<small>{selectedCustomer.risk.validTo?`${selectedCustomer.risk.validTo} tarihine kadar`:'Süresiz'}</small></section>}
    <SaleItemsEditor items={values.items} inventory={inventory} errors={errors}
      disabled={submitting || loadingLookups} refreshingStock={refreshingStock}
      onChange={items => setValues(current => ({ ...current, items }))} onRefreshStock={onRefreshStock} />
    <DocumentSummary note={hasIncompleteLine?'Eksik veya geçersiz satırlar tutar önizlemesine dahil değildir.':previewError??(previewLoading?'Ticari düzeltmeler sunucuda hesaplanıyor…':'Ticari düzeltmeler mevcut kurallarla sunucuda hesaplanan önizlemedir.')} rows={[
      {label:'Kalem',value:String(enteredItemCount)},
      {label:'Toplam miktar',value:quantitySummary(values.items)},
      {label:'Ara toplam',value:formatMoney(subtotal)},
      {label:'Otomatik düzeltmeler',value:rulePreview?formatMoney(rulePreview.automaticCommercialAdjustment):'—'},
      {label:'Seçili manuel düzeltmeler',value:rulePreview?formatMoney(rulePreview.manualCommercialAdjustment):'—'},
      {label:'Tahmini genel toplam',value:rulePreview?formatMoney(rulePreview.calculatedTotal):'—',prominent:true}
    ]}/>
    <CommercialRulesSection automaticRules={automaticRules} manualRules={visibleManualRules} selectedIds={values.selectedManualCommercialRuleIds} currentDate={values.saleDate} error={rulesError??previewError} disabled={submitting} onToggle={id=>setValues(current=>({...current,selectedManualCommercialRuleIds:current.selectedManualCommercialRuleIds.includes(id)?current.selectedManualCommercialRuleIds.filter(value=>value!==id):[...current.selectedManualCommercialRuleIds,id]}))}/>
    <p className="organization-notice">FIFO tahsisi ve ticari kurallar satış tamamlandığında uygulanır. Görüntülenen stok tamamlamaya kadar değişebilir.</p>
  </form>
}

function CommercialRulesSection({automaticRules,manualRules,selectedIds,currentDate,error,disabled,onToggle}:{automaticRules:CommercialRulePreviewItem[];manualRules:ManualCommercialRuleSummary[];selectedIds:string[];currentDate:string;error:string|null;disabled:boolean;onToggle:(id:string)=>void}):React.JSX.Element{return <section className="form-card"><div className="section-heading"><div><h2>Ticari Kurallar</h2><p>Nihai hesap ve geçerlilik satış tamamlanırken yeniden doğrulanır.</p></div></div>{error&&<div className="page-error">{error}</div>}<h3>Otomatik Kurallar</h3>{automaticRules.length===0?<p>Bu tarih için otomatik kural yok.</p>:<div className="role-options">{automaticRules.map(rule=><div className="selection-card selected" key={rule.ruleId}><span><strong>{rule.code} · {rule.name}</strong><small>{rule.effect==='ADD'?'Ekleme':'Kesinti'} · {ruleValue(rule)} · Otomatik uygulanır</small></span></div>)}</div>}<h3>Manuel Kurallar</h3>{manualRules.length===0?<p>Bu tarih için seçilebilir manuel kural yok.</p>:<div className="role-options">{manualRules.map(rule=>{const selectable=rule.active&&rule.effectiveFrom<=currentDate&&(!rule.effectiveTo||rule.effectiveTo>=currentDate)&&rule.currentlyValid!==false;return <label className={`selection-card${selectedIds.includes(rule.id)?' selected':''}`} key={rule.id}><input type="checkbox" checked={selectedIds.includes(rule.id)} disabled={disabled} onChange={()=>onToggle(rule.id)}/><span><strong>{rule.code} · {rule.name}</strong><small>{rule.effect==='ADD'?'Ekleme':'Kesinti'} · {ruleValue(rule)} · {rule.effectiveFrom} – {rule.effectiveTo??'Süresiz'}</small>{!selectable&&<small className="field-error">Geçersiz / yeniden seçilmeli · {rule.invalidReason??'İşlem tarihi için seçilemez.'}</small>}</span></label>})}</div>}</section>}
function ruleValue(rule:{calculationType:CommercialCalculationType;ratePercent:string|number|null;fixedAmount:string|number|null}):string{return rule.calculationType==='PERCENTAGE'?`%${rule.ratePercent}`:`${rule.fixedAmount} TL`}

function validate(values: SaleFormValues): Record<string, string> {
  const errors: Record<string, string> = {}
  if (!values.customerId) errors.customerId = 'Müşteri seçin.'
  if (!values.saleNumber.trim()) errors.saleNumber = 'Satış numarası zorunludur.'
  if (!values.saleDate) errors.saleDate = 'Satış tarihi zorunludur.'
  if (values.items.length === 0) errors.items = 'En az bir satış kalemi gereklidir.'
  const seen = new Set<string>()
  values.items.forEach(item => {
    if (!item.productId || !item.unit) errors[`${item.key}.productId`] = 'Ürün seçin.'
    const key = `${item.productId}:${item.unit}`
    if (item.productId && seen.has(key)) errors[`${item.key}.productId`] = 'Aynı ürün ve birim tekrar eklenemez.'
    seen.add(key)
    if (!validDecimal(item.quantity, 3, false)) errors[`${item.key}.quantity`] = 'Miktar sıfırdan büyük ve en fazla 3 ondalık olmalıdır.'
    if (!validDecimal(item.unitPrice, 4, true)) errors[`${item.key}.unitPrice`] = 'Birim fiyat sıfır veya pozitif ve en fazla 4 ondalık olmalıdır.'
  })
  return errors
}
function validDecimal(value: string, scale: number, allowZero: boolean): boolean {
  if (!new RegExp(`^\\d{1,16}(\\.\\d{1,${scale}})?$`).test(value)) return false
  return allowZero || /[1-9]/.test(value)
}
function nullable(value: string): string | null { return value.trim() ? value.trim() : null }
function serialize(values: SaleFormValues): string { return JSON.stringify(values) }
function requestErrorMessage(error: unknown, mode: 'create' | 'edit'): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu şubedeki satış kaydını değiştirme yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Satış, müşteri veya ürün kaydı bulunamadı.'
    if (error.details.status === 400 || error.details.status === 409) return error.details.message || 'Bilgileri kontrol edin.'
    return error.details.message
  }
  return mode === 'edit' ? 'Satış taslağı güncellenemedi.' : 'Satış taslağı oluşturulamadı.'
}
