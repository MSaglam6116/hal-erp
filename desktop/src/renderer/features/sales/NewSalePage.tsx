import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { salesApi } from './api'
import { emptySaleItem, SaleItemsEditor } from './components/SaleItemsEditor'
import type { BranchInventoryResponse, CreateSaleRequest, CustomerResponse, EditableSaleItem, ProductResponse, UnitOfMeasure } from './types'

export function NewSalePage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const [customers, setCustomers] = useState<CustomerResponse[]>([])
  const [products, setProducts] = useState<ProductResponse[]>([])
  const [inventory, setInventory] = useState(new Map<string, BranchInventoryResponse>())
  const [customerId, setCustomerId] = useState('')
  const [saleNumber, setSaleNumber] = useState('')
  const [saleDate, setSaleDate] = useState(localToday())
  const [notes, setNotes] = useState('')
  const [items, setItems] = useState<EditableSaleItem[]>([emptySaleItem()])
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [pageError, setPageError] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [refreshingStock, setRefreshingStock] = useState(false)

  const loadInventory = useCallback(async () => {
    if (!selectedBranch) return
    setRefreshingStock(true)
    try {
      const rows = await salesApi.getInventory(selectedBranch.id)
      setInventory(new Map(rows.map(row => [row.productId, row])))
    } catch (caught) { setPageError(errorMessage(caught, 'Stok bilgisi yüklenemedi.')) }
    finally { setRefreshingStock(false) }
  }, [selectedBranch])

  useEffect(() => {
    if (!currentUser || !selectedBranch) { setLoading(false); return }
    let active = true
    setLoading(true); setPageError(null)
    void Promise.all([
      salesApi.listCustomers(currentUser.organizationId),
      salesApi.listProducts(currentUser.organizationId), salesApi.getInventory(selectedBranch.id)
    ]).then(([customerRows, productRows, stockRows]) => {
      if (!active) return
      setCustomers(customerRows.filter(row => row.active)); setProducts(productRows.filter(row => row.active))
      setInventory(new Map(stockRows.map(row => [row.productId, row])))
    }).catch(caught => { if (active) setPageError(errorMessage(caught, 'Satış formu verileri yüklenemedi.')) })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [currentUser, selectedBranch])

  if (!selectedBranch || !currentUser) return <div className="feature-page"><div className="empty-state table-card"><strong>Satış için erişilebilir şube bulunmuyor.</strong></div></div>
  const branchId = selectedBranch.id

  async function submit(event: React.FormEvent): Promise<void> {
    event.preventDefault()
    const nextErrors = validate(customerId, saleNumber, saleDate, items)
    setErrors(nextErrors); setPageError(null)
    if (Object.keys(nextErrors).length > 0) return
    const payload: CreateSaleRequest = {
      customerId, saleNumber: saleNumber.trim(), saleDate, notes: notes.trim() || null,
      items: items.map(item => ({ productId: item.productId, quantity: item.quantity, unit: item.unit as UnitOfMeasure,
        unitPrice: item.unitPrice, notes: item.notes.trim() || null }))
    }
    setSubmitting(true)
    try {
      const created = await salesApi.createSale(branchId, payload)
      navigate(`/app/sales/${created.id}`)
    } catch (caught) { setPageError(errorMessage(caught, 'Satış taslağı oluşturulamadı.')) }
    finally { setSubmitting(false) }
  }

  return (
    <form className="feature-page" onSubmit={event => void submit(event)}>
      <header className="page-header"><div><p className="eyebrow">Satış</p><h1>Yeni Satış</h1><p>{selectedBranch.code} · {selectedBranch.name}</p></div>
        <div className="toolbar-actions"><Link className="secondary-link" to="/app/sales">Vazgeç</Link>
          <button className="primary-button compact" type="submit" disabled={loading || submitting}>{submitting ? 'Kaydediliyor…' : 'Taslak Olarak Kaydet'}</button></div></header>
      {pageError && <div className="page-error" role="alert">{pageError}</div>}
      <section className="form-card header-form">
        <label className="field">Müşteri<select value={customerId} disabled={loading || submitting} onChange={event => setCustomerId(event.target.value)}>
          <option value="">Müşteri seçin</option>{customers.map(customer => <option value={customer.id} key={customer.id}>{customer.name}{customer.city ? ` · ${customer.city}` : ''}</option>)}</select>
          {errors.customerId && <span className="field-error">{errors.customerId}</span>}</label>
        <label className="field">Satış numarası<input value={saleNumber} maxLength={100} disabled={submitting} onChange={event => setSaleNumber(event.target.value)} />
          {errors.saleNumber && <span className="field-error">{errors.saleNumber}</span>}</label>
        <label className="field">Satış tarihi<input type="date" value={saleDate} disabled={submitting} onChange={event => setSaleDate(event.target.value)} />
          {errors.saleDate && <span className="field-error">{errors.saleDate}</span>}</label>
        <label className="field notes-field">Notlar<textarea rows={2} value={notes} maxLength={1000} disabled={submitting} onChange={event => setNotes(event.target.value)} /></label>
      </section>
      <SaleItemsEditor items={items} products={products} inventory={inventory} errors={errors} disabled={submitting}
        refreshingStock={refreshingStock} onChange={setItems} onRefreshStock={() => void loadInventory()} />
    </form>
  )
}

function validate(customerId: string, saleNumber: string, saleDate: string, items: EditableSaleItem[]): Record<string, string> {
  const errors: Record<string, string> = {}
  if (!customerId) errors.customerId = 'Müşteri seçin.'
  if (!saleNumber.trim()) errors.saleNumber = 'Satış numarası zorunludur.'
  if (!saleDate) errors.saleDate = 'Satış tarihi zorunludur.'
  if (items.length === 0) errors.items = 'En az bir satış kalemi gereklidir.'
  const seen = new Set<string>()
  items.forEach(item => {
    if (!item.productId) errors[`${item.key}.productId`] = 'Ürün seçin.'
    const key = `${item.productId}:${item.unit}`
    if (item.productId && seen.has(key)) errors[`${item.key}.productId`] = 'Aynı ürün ve birim tekrar eklenemez.'
    seen.add(key)
    if (!validDecimal(item.quantity, 3, false)) errors[`${item.key}.quantity`] = 'Miktar sıfırdan büyük ve en fazla 3 ondalık olmalıdır.'
    if (!validDecimal(item.unitPrice, 4, true)) errors[`${item.key}.unitPrice`] = 'Birim fiyat sıfır veya pozitif ve en fazla 4 ondalık olmalıdır.'
  })
  return errors
}

function validDecimal(value: string, scale: number, allowZero: boolean): boolean {
  if (!new RegExp(`^\\d+(\\.\\d{1,${scale}})?$`).test(value)) return false
  const positive = /[1-9]/.test(value)
  return allowZero || positive
}

function localToday(): string {
  const now = new Date(); const offset = now.getTimezoneOffset() * 60_000
  return new Date(now.getTime() - offset).toISOString().slice(0, 10)
}

function errorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu işlem için yetkiniz bulunmuyor.'
    if (error.details.status === 400) return error.details.message || 'Bilgileri kontrol edin.'
    return error.details.message
  }
  return fallback
}
