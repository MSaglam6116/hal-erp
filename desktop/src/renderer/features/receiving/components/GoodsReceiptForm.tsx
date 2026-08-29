import { useEffect, useMemo, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ApiClientError } from '../../../api/client'
import { useUnsavedChanges } from '../../../shared/UnsavedChangesContext'
import { ReceiptItemsEditor } from './ReceiptItemsEditor'
import { receivingApi } from '../api'
import { useShortcutActions } from '../../../shortcuts/KeyboardShortcutsContext'
import type { GoodsReceiptFormValues, GoodsReceiptResponse, ProducerResponse, ProductResponse,
  UnitOfMeasure, UpdateGoodsReceiptRequest,ManualCommercialRuleSummary,CommercialRulePreviewItem,CommercialCalculationType } from '../types'

interface GoodsReceiptFormProps {
  mode: 'create' | 'edit'
  organizationId:string
  branchLabel: string
  initialValues: GoodsReceiptFormValues
  persistedManualRules:ManualCommercialRuleSummary[]
  producers: ProducerResponse[]
  products: ProductResponse[]
  loadingLookups: boolean
  onSubmit: (payload: UpdateGoodsReceiptRequest) => Promise<GoodsReceiptResponse>
  onSaved: (receipt: GoodsReceiptResponse) => void
  onReload?: () => void
}

export function GoodsReceiptForm({ mode, organizationId, branchLabel, initialValues, persistedManualRules, producers, products, loadingLookups,
  onSubmit, onSaved, onReload }: GoodsReceiptFormProps): React.JSX.Element {
  const [values, setValues] = useState(initialValues)
  const navigate = useNavigate()
  const formRef = useRef<HTMLFormElement>(null)
  const producerRef = useRef<HTMLSelectElement>(null)
  const baseline = useRef(serialize(initialValues))
  const [submitting, setSubmitting] = useState(false)
  const submittingRef = useRef(false)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [requestError, setRequestError] = useState<string | null>(null)
  const [conflict, setConflict] = useState(false)
  const [manualRules,setManualRules]=useState<ManualCommercialRuleSummary[]>([]),[automaticRules,setAutomaticRules]=useState<CommercialRulePreviewItem[]>([]),[rulesError,setRulesError]=useState<string|null>(null)
  const dirty = serialize(values) !== baseline.current
  const { setDirty, guardAction } = useUnsavedChanges(dirty)
  useShortcutActions({
    save: () => { if (!submittingRef.current && !loadingLookups) formRef.current?.requestSubmit() },
    cancel: () => guardAction(() => navigate(mode === 'edit' ? '..' : '/app/receiving', { relative: mode === 'edit' ? 'path' : undefined }))
  })
  useEffect(() => { if (!loadingLookups) producerRef.current?.focus() }, [loadingLookups])
  const selectedProductIds = useMemo(() => values.items.map(item => item.productId).filter(Boolean), [values.items])
  useEffect(()=>{let active=true;setRulesError(null);void Promise.all([receivingApi.selectableManualRules(organizationId,values.receiptDate),receivingApi.automaticRules(organizationId,values.receiptDate)]).then(([manual,automatic])=>{if(active){setManualRules(manual);setAutomaticRules(automatic.matchingRules)}}).catch(()=>{if(active)setRulesError('Ticari kurallar yüklenemedi.')});return()=>{active=false}},[organizationId,values.receiptDate])
  const visibleManualRules=useMemo(()=>{const byId=new Map(manualRules.map(rule=>[rule.id,rule]));for(const rule of persistedManualRules)if(!byId.has(rule.id))byId.set(rule.id,rule);return [...byId.values()]},[manualRules,persistedManualRules])

  async function submit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault()
    if (submittingRef.current) return
    const validationErrors = validateForm(values, selectedProductIds)
    setErrors(validationErrors); setRequestError(null); setConflict(false)
    if (Object.keys(validationErrors).length > 0) return
    const payload: UpdateGoodsReceiptRequest = {
      producerId: values.producerId, receiptNumber: values.receiptNumber.trim(), receiptDate: values.receiptDate,
      notes: nullable(values.notes), selectedManualCommercialRuleIds:values.selectedManualCommercialRuleIds, items: values.items.map(item => ({
        productId: item.productId, quantity: item.quantity, unit: item.unit as UnitOfMeasure,
        unitCost: item.unitCost, unitWeightKg: nullable(item.unitWeightKg), grossWeightKg: nullable(item.grossWeightKg),
        tareWeightKg: nullable(item.tareWeightKg), netWeightKg: nullable(item.netWeightKg), notes: nullable(item.notes)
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
    <header className="page-header"><div><p className="eyebrow">Mal Kabul</p>
      <div className="title-with-status"><h1>{mode === 'edit' ? 'Mal Kabul Taslağını Düzenle' : 'Yeni Mal Kabul'}</h1>{mode === 'edit' && <span className="status-badge status-draft">Taslak</span>}</div>
      <p>{branchLabel}</p></div><div className="toolbar-actions"><Link className="secondary-link" to={mode === 'edit' ? '..' : '/app/receiving'} relative={mode === 'edit' ? 'path' : undefined}>Vazgeç</Link>
      <button className="primary-button compact" disabled={submitting || loadingLookups}>{submitting ? 'Kaydediliyor…' : mode === 'edit' ? 'Değişiklikleri Kaydet' : 'Taslağı Kaydet'}</button></div></header>
    {requestError && <div className="page-error" role="alert"><span>{requestError}</span>{conflict && onReload && <button type="button" className="secondary-button" onClick={() => guardAction(onReload)}>Kaydı Yenile</button>}</div>}
    <section className="form-card header-form">
      <label className="field">Üretici<select ref={producerRef} value={values.producerId} disabled={loadingLookups || submitting}
        onChange={event => setValues(current => ({ ...current, producerId: event.target.value }))}><option value="">Üretici seçin</option>
        {producers.map(producer => <option key={producer.id} value={producer.id} disabled={!producer.active && producer.id !== values.producerId}>{producer.name}{producer.city ? ` · ${producer.city}` : ''}{!producer.active ? ' · Pasif' : ''}</option>)}</select>{errors.producerId && <span className="field-error">{errors.producerId}</span>}</label>
      <label className="field">Fiş numarası<input value={values.receiptNumber} maxLength={100} disabled={submitting} onChange={event => setValues(current => ({ ...current, receiptNumber: event.target.value }))} />{errors.receiptNumber && <span className="field-error">{errors.receiptNumber}</span>}</label>
      <label className="field">Fiş tarihi<input type="date" value={values.receiptDate} disabled={submitting} onChange={event => setValues(current => ({ ...current, receiptDate: event.target.value }))} />{errors.receiptDate && <span className="field-error">{errors.receiptDate}</span>}</label>
      <label className="field notes-field">Not<textarea value={values.notes} maxLength={1000} disabled={submitting} onChange={event => setValues(current => ({ ...current, notes: event.target.value }))} rows={2} /></label>
    </section>
    <ReceiptItemsEditor items={values.items} products={products} errors={errors} disabled={submitting || loadingLookups}
      onChange={items => setValues(current => ({ ...current, items }))} />
    <CommercialRulesSection automaticRules={automaticRules} manualRules={visibleManualRules} selectedIds={values.selectedManualCommercialRuleIds} currentDate={values.receiptDate} error={rulesError} disabled={submitting} onToggle={id=>setValues(current=>({...current,selectedManualCommercialRuleIds:current.selectedManualCommercialRuleIds.includes(id)?current.selectedManualCommercialRuleIds.filter(value=>value!==id):[...current.selectedManualCommercialRuleIds,id]}))}/>
    <p className="organization-notice">Nihai alım tutarı ve ticari düzeltmeler mal kabul tamamlandığında sunucu tarafından hesaplanır.</p>
  </form>
}

function CommercialRulesSection({automaticRules,manualRules,selectedIds,currentDate,error,disabled,onToggle}:{automaticRules:CommercialRulePreviewItem[];manualRules:ManualCommercialRuleSummary[];selectedIds:string[];currentDate:string;error:string|null;disabled:boolean;onToggle:(id:string)=>void}):React.JSX.Element{return <section className="form-card"><div className="section-heading"><div><h2>Ticari Kurallar</h2><p>Nihai hesap ve geçerlilik tamamlamada sunucu tarafından yeniden doğrulanır.</p></div></div>{error&&<div className="page-error">{error}</div>}<h3>Otomatik Kurallar</h3>{automaticRules.length===0?<p>Bu tarih için otomatik kural yok.</p>:<div className="role-options">{automaticRules.map(rule=><div className="selection-card selected" key={rule.ruleId}><span><strong>{rule.code} · {rule.name}</strong><small>{rule.effect==='ADD'?'Ekleme':'Kesinti'} · {ruleValue(rule)} · Otomatik uygulanır</small></span></div>)}</div>}<h3>Manuel Kurallar</h3>{manualRules.length===0?<p>Bu tarih için seçilebilir manuel kural yok.</p>:<div className="role-options">{manualRules.map(rule=>{const selectable=rule.active&&rule.effectiveFrom<=currentDate&&(!rule.effectiveTo||rule.effectiveTo>=currentDate)&&rule.currentlyValid!==false;return <label className={`selection-card${selectedIds.includes(rule.id)?' selected':''}`} key={rule.id}><input type="checkbox" checked={selectedIds.includes(rule.id)} disabled={disabled} onChange={()=>onToggle(rule.id)}/><span><strong>{rule.code} · {rule.name}</strong><small>{rule.effect==='ADD'?'Ekleme':'Kesinti'} · {ruleValue(rule)} · {rule.effectiveFrom} – {rule.effectiveTo??'Süresiz'}</small>{!selectable&&<small className="field-error">Geçersiz / yeniden seçilmeli · {rule.invalidReason??'İşlem tarihi için seçilemez.'}</small>}</span></label>})}</div>}</section>}
function ruleValue(rule:{calculationType:CommercialCalculationType;ratePercent:string|number|null;fixedAmount:string|number|null}):string{return rule.calculationType==='PERCENTAGE'?`%${rule.ratePercent}`:`${rule.fixedAmount} TL`}

function validateForm(values: GoodsReceiptFormValues, selectedProductIds: string[]): Record<string, string> {
  const errors: Record<string, string> = {}
  if (!values.producerId) errors.producerId = 'Üretici seçin.'
  if (!values.receiptNumber.trim()) errors.receiptNumber = 'Fiş numarası girin.'
  if (!values.receiptDate) errors.receiptDate = 'Fiş tarihi seçin.'
  if (values.items.length === 0) errors.items = 'En az bir ürün satırı gereklidir.'
  if (new Set(selectedProductIds).size !== selectedProductIds.length) errors.items = 'Aynı ürün birden fazla eklenemez.'
  for (const item of values.items) {
    if (!item.productId || !item.unit) errors[`${item.key}.productId`] = 'Ürün seçin.'
    if (!validPositive(item.quantity, 3)) errors[`${item.key}.quantity`] = 'Pozitif ve en fazla 3 ondalıklı miktar girin.'
    if (!validNonNegative(item.unitCost, 4)) errors[`${item.key}.unitCost`] = 'Sıfır veya pozitif, en fazla 4 ondalıklı maliyet girin.'
    const weights = [item.unitWeightKg, item.grossWeightKg, item.tareWeightKg, item.netWeightKg]
    if (weights.some(value => value && !validNonNegative(value, 3))) errors[`${item.key}.weights`] = 'Ağırlıklar negatif olamaz ve en fazla 3 ondalık içerebilir.'
    if (item.grossWeightKg && item.tareWeightKg && compareDecimal(item.tareWeightKg, item.grossWeightKg) > 0) errors[`${item.key}.weights`] = 'Dara ağırlığı brüt ağırlığı aşamaz.'
  }
  return errors
}
function validPositive(value: string, fraction: number): boolean { return decimalPattern(fraction).test(value) && compareDecimal(value, '0') > 0 }
function validNonNegative(value: string, fraction: number): boolean { return decimalPattern(fraction).test(value) }
function decimalPattern(fraction: number): RegExp { return new RegExp(`^\\d{1,16}(\\.\\d{1,${fraction}})?$`) }
function compareDecimal(left: string, right: string): number {
  const normalize = (value: string): bigint => { const [whole, fraction = ''] = value.split('.'); return BigInt(whole) * 10000n + BigInt(fraction.padEnd(4, '0')) }
  return normalize(left) > normalize(right) ? 1 : normalize(left) < normalize(right) ? -1 : 0
}
function nullable(value: string): string | null { return value.trim() ? value.trim() : null }
function serialize(values: GoodsReceiptFormValues): string { return JSON.stringify(values) }
function requestErrorMessage(error: unknown, mode: 'create' | 'edit'): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu şubedeki mal kabul kaydını değiştirme yetkiniz bulunmuyor.'
    if (error.details.status === 400 || error.details.status === 409) return error.details.message || 'Bilgileri kontrol edin.'
    return error.details.message
  }
  return mode === 'edit' ? 'Mal kabul taslağı güncellenemedi.' : 'Mal kabul taslağı kaydedilemedi.'
}
