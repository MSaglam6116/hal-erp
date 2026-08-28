import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../../api/client'
import { useUnsavedChanges } from '../../../shared/UnsavedChangesContext'
import { SaleItemsEditor } from './SaleItemsEditor'
import type { BranchInventoryResponse, CustomerResponse, ProductResponse, SaleFormValues,
  SaleResponse, UnitOfMeasure, UpdateSaleRequest } from '../types'

interface SaleFormProps {
  mode: 'create' | 'edit'
  branchLabel: string
  initialValues: SaleFormValues
  customers: CustomerResponse[]
  products: ProductResponse[]
  inventory: Map<string, BranchInventoryResponse>
  loadingLookups: boolean
  refreshingStock: boolean
  onRefreshStock: () => void
  onSubmit: (payload: UpdateSaleRequest) => Promise<SaleResponse>
  onSaved: (sale: SaleResponse) => void
  onReload?: () => void
}

export function SaleForm({ mode, branchLabel, initialValues, customers, products, inventory, loadingLookups,
  refreshingStock, onRefreshStock, onSubmit, onSaved, onReload }: SaleFormProps): React.JSX.Element {
  const [values, setValues] = useState(initialValues)
  const baseline = useRef(serialize(initialValues))
  const [submitting, setSubmitting] = useState(false)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [requestError, setRequestError] = useState<string | null>(null)
  const [conflict, setConflict] = useState(false)
  const dirty = serialize(values) !== baseline.current
  const { setDirty, guardAction } = useUnsavedChanges(dirty)

  async function submit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault()
    if (submitting) return
    const validationErrors = validate(values)
    setErrors(validationErrors); setRequestError(null); setConflict(false)
    if (Object.keys(validationErrors).length > 0) return
    const payload: UpdateSaleRequest = {
      customerId: values.customerId, saleNumber: values.saleNumber.trim(), saleDate: values.saleDate,
      notes: nullable(values.notes), items: values.items.map(item => ({
        productId: item.productId, quantity: item.quantity, unit: item.unit as UnitOfMeasure,
        unitPrice: item.unitPrice, notes: nullable(item.notes)
      }))
    }
    setSubmitting(true)
    try {
      const saved = await onSubmit(payload)
      baseline.current = serialize(values)
      setDirty(false)
      onSaved(saved)
    } catch (caught) {
      if (caught instanceof ApiClientError && caught.details.status === 409) setConflict(true)
      setRequestError(requestErrorMessage(caught, mode))
    } finally { setSubmitting(false) }
  }

  return <form className="feature-page" onSubmit={event => void submit(event)}>
    <header className="page-header"><div><p className="eyebrow">Satış</p>
      <div className="title-with-status"><h1>{mode === 'edit' ? 'Satış Taslağını Düzenle' : 'Yeni Satış'}</h1>
        {mode === 'edit' && <span className="status-badge status-draft">Taslak</span>}</div><p>{branchLabel}</p></div>
      <div className="toolbar-actions"><Link className="secondary-link" to={mode === 'edit' ? '..' : '/app/sales'}
        relative={mode === 'edit' ? 'path' : undefined}>Vazgeç</Link>
        <button className="primary-button compact" disabled={submitting || loadingLookups}>
          {submitting ? 'Kaydediliyor…' : mode === 'edit' ? 'Değişiklikleri Kaydet' : 'Taslak Olarak Kaydet'}
        </button></div></header>
    {requestError && <div className="page-error" role="alert"><span>{requestError}</span>
      {conflict && mode === 'edit' && <div className="toolbar-actions">
        {onReload && <button type="button" className="secondary-button" onClick={() => guardAction(onReload)}>Kaydı Yenile</button>}
        <Link className="secondary-link" to=".." relative="path">Detaya Dön</Link>
      </div>}</div>}
    <section className="form-card header-form">
      <label className="field">Müşteri<select value={values.customerId} disabled={loadingLookups || submitting}
        onChange={event => setValues(current => ({ ...current, customerId: event.target.value }))}>
        <option value="">Müşteri seçin</option>{customers.map(customer => <option value={customer.id} key={customer.id}
          disabled={!customer.active && customer.id !== values.customerId}>{customer.name}{customer.city ? ` · ${customer.city}` : ''}{!customer.active ? ' · Pasif' : ''}</option>)}</select>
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
    <SaleItemsEditor items={values.items} products={products} inventory={inventory} errors={errors}
      disabled={submitting || loadingLookups} refreshingStock={refreshingStock}
      onChange={items => setValues(current => ({ ...current, items }))} onRefreshStock={onRefreshStock} />
    <p className="organization-notice">FIFO tahsisi ve ticari kurallar satış tamamlandığında sunucu tarafından uygulanır. Görüntülenen stok tamamlamaya kadar değişebilir.</p>
  </form>
}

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
