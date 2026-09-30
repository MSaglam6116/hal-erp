import { InfoTip } from '../../../shared/InfoTip'
import { useEffect, useMemo, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ApiClientError } from '../../../api/client'
import { useUnsavedChanges } from '../../../shared/UnsavedChangesContext'
import { SaleItemsEditor, lastPriceKey } from './SaleItemsEditor'
import { currentAccountsApi } from '../../currentAccounts/api'
import { balanceLabel } from '../../currentAccounts/presentation'
import { salesApi } from '../api'
import { useShortcutActions } from '../../../shortcuts/KeyboardShortcutsContext'
import { PartySelector } from '../../parties/PartySelector'
import type { PartyOption } from '../../parties/PartySelector'
import { DocumentSummary } from '../../../shared/DocumentSummary'
import { lineMoney, moneySum } from '../../../shared/documentMath'
import { formatMoney } from '../../../shared/format'
import type { BranchInventoryResponse, LastPrice, SaleFormValues,
  SaleResponse, UnitOfMeasure, UpdateSaleRequest, ManualCommercialRuleSummary, CommercialRulePreviewItem, CommercialCalculationType, CommercialRulePreviewResponse } from '../types'

interface SaleFormProps {
  mode: 'create' | 'edit'
  organizationId:string
  branchId?: string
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

export function SaleForm({ mode, organizationId, branchId, initialValues, persistedManualRules, inventory, loadingLookups,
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
  const [noteOpen, setNoteOpen] = useState(false)
  const [balance, setBalance] = useState<{ value: string | number; label: string } | null>(null)
  const [lastPrices, setLastPrices] = useState<Map<string, LastPrice>>(new Map())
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

  // The customer's current balance, shown next to the name. Roles without access simply get no balance line.
  useEffect(() => {
    setBalance(null)
    if (!values.customerId) return
    let active = true
    currentAccountsApi.customerBalance(values.customerId)
      .then(result => { if (active) setBalance({ value: result.balance, label: balanceLabel('CUSTOMER', result.balance) }) })
      .catch(() => { if (active) setBalance(null) })
    return () => { active = false }
  }, [values.customerId])

  // What this customer paid the last time for each chosen product.
  const priceProductKey = useMemo(() => [...new Set(values.items.map(item => item.productId).filter(Boolean))].sort().join(','), [values.items])
  useEffect(() => {
    if (!branchId || !values.customerId || !priceProductKey) { setLastPrices(new Map()); return }
    let active = true
    salesApi.lastPrices(branchId, values.customerId, priceProductKey.split(','))
      .then(rows => { if (active) setLastPrices(new Map(rows.map(row => [lastPriceKey(row.productId, row.unit), row]))) })
      .catch(() => { if (active) setLastPrices(new Map()) })
    return () => { active = false }
  }, [branchId, values.customerId, priceProductKey])

  async function submit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault()
    if (submittingRef.current) return
    const validationErrors = validate(values)
    setErrors(validationErrors); setRequestError(null); setConflict(false)
    if (Object.keys(validationErrors).length > 0) return
    const payload: UpdateSaleRequest = {
      customerId: values.customerId, saleDate: values.saleDate,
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

  const adjustments = rulePreview ? moneySum([rulePreview.automaticCommercialAdjustment, rulePreview.manualCommercialAdjustment]) : null
  const summaryNote = hasIncompleteLine ? 'Eksik veya geçersiz satırlar tutar önizlemesine dahil değildir.' : previewError ?? (previewLoading ? 'Ticari düzeltmeler hesaplanıyor…' : undefined)
  const blocked = selectedCustomer?.risk?.effectiveStatus === 'BLOCKED'
  const cancelTarget = mode === 'edit' ? '..' : '/app/sales'

  return <form ref={formRef} className="feature-page transaction-document-form sale-document-form receipt-v2" onSubmit={event => void submit(event)}>
    <header className="page-header">
      <div>
        <div className="title-with-status"><h1>{mode === 'edit' ? 'Satış Taslağını Düzenle' : 'Yeni Satış'}</h1>{mode === 'edit' && <span className="status-badge status-draft">Taslak</span>}</div>
        <p className="receipt-number-note">{mode === 'edit' && values.saleNumber ? `Satış No: ${values.saleNumber}` : 'Numara kayıtta otomatik verilir.'}</p>
      </div>
    </header>
    {requestError && <div className="page-error" role="alert"><span>{requestError}</span>
      {conflict && mode === 'edit' && <div className="toolbar-actions">
        {onReload && <button type="button" className="secondary-button" onClick={() => guardAction(onReload)}>Kaydı Yenile</button>}
        <Link className="secondary-link" to=".." relative="path">Detaya Dön</Link>
      </div>}</div>}
    <div className="receipt-layout">
      <div className="receipt-main">
        <section className="form-card receipt-head" aria-label="Belge bilgileri">
          <div className="receipt-head-grid">
            <div>
              <label className="field">Müşteri<PartySelector kind="customer" value={values.customerId} autoFocus disabled={submitting}
                onResolved={setSelectedCustomer} onChange={customer => { setSelectedCustomer(customer); setValues(current => ({ ...current, customerId: customer?.id ?? '' })) }} />
                {errors.customerId && <span className="field-error" role="alert">{errors.customerId}</span>}</label>
              {balance && <p className="customer-balance" role="status">Bakiye: <strong>{formatMoney(balance.value)}</strong> · {balance.label}</p>}
            </div>
            <label className="field">Satış tarihi<input type="date" value={values.saleDate} disabled={submitting}
              onChange={event => setValues(current => ({ ...current, saleDate: event.target.value }))} />
              {errors.saleDate && <span className="field-error" role="alert">{errors.saleDate}</span>}</label>
          </div>
          {selectedCustomer?.risk && selectedCustomer.risk.effectiveStatus !== 'NORMAL' && <section className={`customer-risk-banner ${blocked ? 'blocked' : 'warning'}`} role="alert">
            <strong>{blocked ? '⛔ Bu müşteriye satış işlemi yapılamaz.' : '⚠ Bu müşteri risk uyarısında.'}</strong>
            {selectedCustomer.risk.reason && <p>{selectedCustomer.risk.reason}</p>}
            <small>{selectedCustomer.risk.validTo ? `${selectedCustomer.risk.validTo} tarihine kadar` : 'Süresiz'}</small>
          </section>}
          {noteOpen || values.notes
            ? <label className="field notes-field">Notlar<textarea rows={2} value={values.notes} maxLength={1000} disabled={submitting} autoFocus={noteOpen && !values.notes}
                onChange={event => setValues(current => ({ ...current, notes: event.target.value }))} /></label>
            : <button type="button" className="link-button" onClick={() => setNoteOpen(true)}>+ Not ekle</button>}
        </section>
        <SaleItemsEditor items={values.items} inventory={inventory} lastPrices={lastPrices} errors={errors}
          disabled={submitting || loadingLookups} refreshingStock={refreshingStock}
          onChange={items => setValues(current => ({ ...current, items }))} onRefreshStock={onRefreshStock} />
      </div>
      <aside className="receipt-side" aria-label="Tutar özeti ve kurallar">
        <DocumentSummary title="Özet" info="FIFO tahsisi ve ticari kurallar satış tamamlandığında uygulanır. Görüntülenen stok tamamlamaya kadar değişebilir." note={summaryNote} rows={[
          { label: 'Kalem', value: String(enteredItemCount) },
          { label: 'Ara toplam', value: formatMoney(subtotal) },
          { label: 'Düzeltmeler', value: adjustments === null ? '—' : formatMoney(adjustments) },
          { label: 'Genel toplam', value: rulePreview ? formatMoney(rulePreview.calculatedTotal) : '—', prominent: true }
        ]} />
        <CommercialRulesSection automaticRules={automaticRules} manualRules={visibleManualRules} selectedIds={values.selectedManualCommercialRuleIds} currentDate={values.saleDate} error={rulesError ?? previewError} disabled={submitting}
          onToggle={id => setValues(current => ({ ...current, selectedManualCommercialRuleIds: current.selectedManualCommercialRuleIds.includes(id) ? current.selectedManualCommercialRuleIds.filter(value => value !== id) : [...current.selectedManualCommercialRuleIds, id] }))} />
      </aside>
    </div>
    <div className="document-actionbar">
      <span className="document-actionbar-state" role="status">{dirty ? 'Kaydedilmemiş değişiklikler var' : ''}</span>
      <div className="document-actionbar-buttons">
        <Link className="secondary-link" to={cancelTarget} relative={mode === 'edit' ? 'path' : undefined}>Vazgeç</Link>
        <button className="primary-button compact" disabled={submitting || loadingLookups || blocked}>
          {submitting ? 'Kaydediliyor…' : mode === 'edit' ? 'Değişiklikleri Kaydet' : 'Taslak Olarak Kaydet'}
        </button>
      </div>
    </div>
  </form>
}

function CommercialRulesSection({ automaticRules, manualRules, selectedIds, currentDate, error, disabled, onToggle }: { automaticRules: CommercialRulePreviewItem[]; manualRules: ManualCommercialRuleSummary[]; selectedIds: string[]; currentDate: string; error: string | null; disabled: boolean; onToggle: (id: string) => void }): React.JSX.Element {
  return <section className="form-card rules-panel" aria-label="Uygulanan kurallar">
    <h2>Uygulanan kurallar<InfoTip align="start" text="Kuralın geçerliliği satış tamamlanırken yeniden doğrulanır." /></h2>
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

function validate(values: SaleFormValues): Record<string, string> {
  const errors: Record<string, string> = {}
  if (!values.customerId) errors.customerId = 'Müşteri seçin.'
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
