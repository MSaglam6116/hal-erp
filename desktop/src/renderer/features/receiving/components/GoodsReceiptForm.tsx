import { InfoTip } from '../../../shared/InfoTip'
import { useEffect, useMemo, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ApiClientError } from '../../../api/client'
import { useUnsavedChanges } from '../../../shared/UnsavedChangesContext'
import { ReceiptItemsEditor } from './ReceiptItemsEditor'
import { receivingApi } from '../api'
import { useShortcutActions } from '../../../shortcuts/KeyboardShortcutsContext'
import { PartySelector } from '../../parties/PartySelector'
import { DocumentSummary } from '../../../shared/DocumentSummary'
import { lineMoney, moneySum } from '../../../shared/documentMath'
import { formatMoney } from '../../../shared/format'
import type { GoodsReceiptFormValues, GoodsReceiptResponse,
  UnitOfMeasure, UpdateGoodsReceiptRequest,ManualCommercialRuleSummary,CommercialRulePreviewItem,CommercialCalculationType,CommercialRulePreviewResponse } from '../types'

interface GoodsReceiptFormProps {
  mode: 'create' | 'edit'
  organizationId:string
  branchLabel: string
  initialValues: GoodsReceiptFormValues
  persistedManualRules:ManualCommercialRuleSummary[]
  loadingLookups: boolean
  onSubmit: (payload: UpdateGoodsReceiptRequest) => Promise<GoodsReceiptResponse>
  onSaved: (receipt: GoodsReceiptResponse) => void
  onReload?: () => void
  isCurrent?: () => boolean
}

export function GoodsReceiptForm({ mode, organizationId, initialValues, persistedManualRules, loadingLookups,
  onSubmit, onSaved, onReload, isCurrent = () => true }: GoodsReceiptFormProps): React.JSX.Element {
  const [values, setValues] = useState(initialValues)
  const navigate = useNavigate()
  const formRef = useRef<HTMLFormElement>(null)
  const baseline = useRef(serialize(initialValues))
  const [submitting, setSubmitting] = useState(false)
  const submittingRef = useRef(false)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [requestError, setRequestError] = useState<string | null>(null)
  const [conflict, setConflict] = useState(false)
  const [noteOpen, setNoteOpen] = useState(false)
  const [manualRules,setManualRules]=useState<ManualCommercialRuleSummary[]>([]),[rulePreview,setRulePreview]=useState<CommercialRulePreviewResponse|null>(null),[previewLoading,setPreviewLoading]=useState(false),[rulesError,setRulesError]=useState<string|null>(null),[previewError,setPreviewError]=useState<string|null>(null)
  const dirty = serialize(values) !== baseline.current
  const { setDirty, guardAction } = useUnsavedChanges(dirty)
  useShortcutActions({
    save: () => { if (!submittingRef.current && !loadingLookups) formRef.current?.requestSubmit() },
    cancel: () => guardAction(() => navigate(mode === 'edit' ? '..' : '/app/receiving', { relative: mode === 'edit' ? 'path' : undefined }))
  })
  const selectedProductIds = useMemo(() => values.items.map(item => item.productId).filter(Boolean), [values.items])
  const lineCosts=useMemo(()=>values.items.map(item=>lineMoney(item.quantity,item.unitCost)),[values.items])
  const subtotal=useMemo(()=>moneySum(lineCosts),[lineCosts])
  const enteredItemCount=values.items.filter(item=>item.productId).length
  const hasIncompleteLine=values.items.some((item,index)=>Boolean(item.productId||item.quantity||item.unitCost)&&lineCosts[index]===null)
  useEffect(()=>{let active=true;setRulesError(null);void receivingApi.selectableManualRules(organizationId,values.receiptDate).then(manual=>{if(active)setManualRules(manual)}).catch(()=>{if(active)setRulesError('Ticari kurallar yüklenemedi.')});return()=>{active=false}},[organizationId,values.receiptDate])
  useEffect(()=>{let active=true;setPreviewLoading(true);setPreviewError(null);const timer=window.setTimeout(()=>{void receivingApi.previewRules(organizationId,values.receiptDate,subtotal,values.selectedManualCommercialRuleIds).then(preview=>{if(active)setRulePreview(preview)}).catch(()=>{if(active){setRulePreview(null);setPreviewError('Ticari kural önizlemesi hesaplanamadı.')}}).finally(()=>{if(active)setPreviewLoading(false)})},220);return()=>{active=false;window.clearTimeout(timer)}},[organizationId,values.receiptDate,subtotal,values.selectedManualCommercialRuleIds])
  const visibleManualRules=useMemo(()=>{const byId=new Map(manualRules.map(rule=>[rule.id,rule]));for(const rule of persistedManualRules)if(!byId.has(rule.id))byId.set(rule.id,rule);return [...byId.values()]},[manualRules,persistedManualRules])
  const automaticRules=rulePreview?.matchingRules.filter(rule=>rule.autoApply)??[]

  async function submit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault()
    if (submittingRef.current || !isCurrent()) return
    const validationErrors = validateForm(values, selectedProductIds)
    setErrors(validationErrors); setRequestError(null); setConflict(false)
    if (Object.keys(validationErrors).length > 0) return
    const payload: UpdateGoodsReceiptRequest = {
      producerId: values.producerId, receiptDate: values.receiptDate,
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
      if (!isCurrent()) return
      baseline.current = serialize(values)
      setDirty(false)
      onSaved(saved)
    } catch (caught) {
      if (!isCurrent()) return
      if (caught instanceof ApiClientError && caught.details.status === 409) setConflict(true)
      setRequestError(requestErrorMessage(caught, mode))
    } finally { submittingRef.current = false; setSubmitting(false) }
  }

  const adjustments = rulePreview ? moneySum([rulePreview.automaticCommercialAdjustment, rulePreview.manualCommercialAdjustment]) : null
  const summaryNote = hasIncompleteLine ? 'Eksik veya geçersiz satırlar tutar önizlemesine dahil değildir.' : previewError ?? (previewLoading ? 'Ticari düzeltmeler hesaplanıyor…' : undefined)
  const cancelTarget = mode === 'edit' ? '..' : '/app/receiving'

  return <form ref={formRef} className="feature-page transaction-document-form goods-receipt-form receipt-v2" onSubmit={event => void submit(event)}>
    <header className="page-header">
      <div>
        <div className="title-with-status"><h1>{mode === 'edit' ? 'Mal Kabul Taslağını Düzenle' : 'Yeni Mal Kabul'}</h1>{mode === 'edit' && <span className="status-badge status-draft">Taslak</span>}</div>
        <p className="receipt-number-note">{mode === 'edit' && values.receiptNumber ? `Mal Kabul No: ${values.receiptNumber}` : 'Numara kayıtta otomatik verilir.'}</p>
      </div>
    </header>
    {requestError && <div className="page-error" role="alert"><span>{requestError}</span>{conflict && onReload && <button type="button" className="secondary-button" onClick={() => guardAction(onReload)}>Kaydı Yenile</button>}</div>}
    <div className="receipt-layout">
      <div className="receipt-main">
        <section className="form-card receipt-head" aria-label="Belge bilgileri">
          <div className="receipt-head-grid">
            <label className="field">Müstahsil<PartySelector kind="producer" value={values.producerId} autoFocus disabled={submitting}
              onChange={producer => setValues(current => ({ ...current, producerId: producer?.id ?? '' }))} />{errors.producerId && <span className="field-error" role="alert">{errors.producerId}</span>}</label>
            <label className="field">Fiş tarihi<input type="date" value={values.receiptDate} disabled={submitting} onChange={event => setValues(current => ({ ...current, receiptDate: event.target.value }))} />{errors.receiptDate && <span className="field-error" role="alert">{errors.receiptDate}</span>}</label>
          </div>
          {noteOpen || values.notes
            ? <label className="field notes-field">Not<textarea value={values.notes} maxLength={1000} disabled={submitting} rows={2} autoFocus={noteOpen && !values.notes}
                onChange={event => setValues(current => ({ ...current, notes: event.target.value }))} /></label>
            : <button type="button" className="link-button" onClick={() => setNoteOpen(true)}>+ Not ekle</button>}
        </section>
        <ReceiptItemsEditor items={values.items} errors={errors} disabled={submitting || loadingLookups}
          onChange={items => setValues(current => ({ ...current, items }))} />
      </div>
      <aside className="receipt-side" aria-label="Tutar özeti ve kurallar">
        <DocumentSummary title="Özet" info="Nihai alım tutarı ve ticari düzeltmeler mal kabul tamamlandığında sunucuda yeniden hesaplanır." note={summaryNote} rows={[
          { label: 'Kalem', value: String(enteredItemCount) },
          { label: 'Alım ara toplamı', value: formatMoney(subtotal) },
          { label: 'Düzeltmeler', value: adjustments === null ? '—' : formatMoney(adjustments) },
          { label: 'Müstahsil alacağı', value: rulePreview ? formatMoney(rulePreview.calculatedTotal) : '—', prominent: true }
        ]} />
        <CommercialRulesSection automaticRules={automaticRules} manualRules={visibleManualRules} selectedIds={values.selectedManualCommercialRuleIds} currentDate={values.receiptDate} error={rulesError ?? previewError} disabled={submitting}
          onToggle={id => setValues(current => ({ ...current, selectedManualCommercialRuleIds: current.selectedManualCommercialRuleIds.includes(id) ? current.selectedManualCommercialRuleIds.filter(value => value !== id) : [...current.selectedManualCommercialRuleIds, id] }))} />
      </aside>
    </div>
    <div className="document-actionbar">
      <span className="document-actionbar-state" role="status">{dirty ? 'Kaydedilmemiş değişiklikler var' : ''}</span>
      <div className="document-actionbar-buttons">
        <Link className="secondary-link" to={cancelTarget} relative={mode === 'edit' ? 'path' : undefined}>Vazgeç</Link>
        <button className="primary-button compact" disabled={submitting || loadingLookups}>{submitting ? 'Kaydediliyor…' : mode === 'edit' ? 'Değişiklikleri Kaydet' : 'Taslağı Kaydet'}</button>
      </div>
    </div>
  </form>
}

function CommercialRulesSection({ automaticRules, manualRules, selectedIds, currentDate, error, disabled, onToggle }: { automaticRules: CommercialRulePreviewItem[]; manualRules: ManualCommercialRuleSummary[]; selectedIds: string[]; currentDate: string; error: string | null; disabled: boolean; onToggle: (id: string) => void }): React.JSX.Element {
  return <section className="form-card rules-panel" aria-label="Uygulanan kurallar">
    <h2>Uygulanan kurallar<InfoTip align="start" text="Kuralın geçerliliği mal kabul tamamlanırken yeniden doğrulanır." /></h2>
    {error && <div className="page-error">{error}</div>}
    <div className="rule-chips" aria-label="Otomatik kurallar">
      {automaticRules.length === 0
        ? <span className="rule-empty">Bu tarih için otomatik kural yok.</span>
        : automaticRules.map(rule => <span className="rule-chip fixed" key={rule.ruleId} title={`${rule.effect === 'ADD' ? 'Ekleme' : 'Kesinti'} · ${ruleValue(rule)} · Otomatik uygulanır`}>{rule.name} {ruleValue(rule)} · otomatik</span>)}
    </div>
    <p className="rules-caption">Manuel düzeltme ekle</p>
    <div className="rule-chips" aria-label="Manuel kurallar">
      {manualRules.length === 0
        ? <span className="rule-empty">Seçilebilir manuel kural yok.</span>
        : manualRules.map(rule => {
          const selectable = rule.active && rule.effectiveFrom <= currentDate && (!rule.effectiveTo || rule.effectiveTo >= currentDate) && rule.currentlyValid !== false
          const selected = selectedIds.includes(rule.id)
          return <button type="button" key={rule.id} className={`rule-chip${selected ? ' on' : ''}${selectable ? '' : ' invalid'}`} aria-pressed={selected} disabled={disabled || (!selectable && !selected)}
            title={`${rule.code} · ${rule.effect === 'ADD' ? 'Ekleme' : 'Kesinti'} · ${ruleValue(rule)} · ${rule.effectiveFrom} – ${rule.effectiveTo ?? 'Süresiz'}${selectable ? '' : ` · Geçersiz: ${rule.invalidReason ?? 'İşlem tarihi için seçilemez.'}`}`}
            onClick={() => onToggle(rule.id)}>{rule.name} {ruleValue(rule)}{selectable ? '' : ' · geçersiz'}</button>
        })}
    </div>
  </section>
}
function ruleValue(rule:{calculationType:CommercialCalculationType;ratePercent:string|number|null;fixedAmount:string|number|null}):string{return rule.calculationType==='PERCENTAGE'?`%${rule.ratePercent}`:`${rule.fixedAmount} TL`}

function validateForm(values: GoodsReceiptFormValues, selectedProductIds: string[]): Record<string, string> {
  const errors: Record<string, string> = {}
  if (!values.producerId) errors.producerId = 'Müstahsil seçin.'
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
