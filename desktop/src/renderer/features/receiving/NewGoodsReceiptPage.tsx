import { useEffect, useMemo, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { receivingApi } from './api'
import { emptyReceiptItem, ReceiptItemsEditor } from './components/ReceiptItemsEditor'
import type { CreateGoodsReceiptRequest, EditableReceiptItem, ProducerResponse, ProductResponse, UnitOfMeasure } from './types'

export function NewGoodsReceiptPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const [producers, setProducers] = useState<ProducerResponse[]>([])
  const [products, setProducts] = useState<ProductResponse[]>([])
  const [producerId, setProducerId] = useState('')
  const [receiptNumber, setReceiptNumber] = useState('')
  const [receiptDate, setReceiptDate] = useState(todayLocal())
  const [notes, setNotes] = useState('')
  const [items, setItems] = useState<EditableReceiptItem[]>([emptyReceiptItem()])
  const [loadingLookups, setLoadingLookups] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [requestError, setRequestError] = useState<string | null>(null)

  useEffect(() => {
    if (!currentUser) return
    let current = true
    setLoadingLookups(true)
    Promise.all([
      receivingApi.listProducers(currentUser.organizationId),
      receivingApi.listProducts(currentUser.organizationId)
    ]).then(([producerData, productData]) => {
      if (!current) return
      setProducers(producerData.filter(producer => producer.active))
      setProducts(productData.filter(product => product.active))
    }).catch(error => {
      if (current) setRequestError(error instanceof ApiClientError ? error.details.message : 'Tanım bilgileri yüklenemedi.')
    }).finally(() => { if (current) setLoadingLookups(false) })
    return () => { current = false }
  }, [currentUser])

  const selectedProductIds = useMemo(() => items.map(item => item.productId).filter(Boolean), [items])

  const branch = selectedBranch
  if (!branch) return <Navigate to="/app/receiving" replace />
  const branchId = branch.id

  async function submit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault()
    if (submitting) return
    const validationErrors = validateForm(producerId, receiptNumber, receiptDate, items, selectedProductIds)
    setErrors(validationErrors)
    setRequestError(null)
    if (Object.keys(validationErrors).length > 0) return

    const payload: CreateGoodsReceiptRequest = {
      producerId,
      receiptNumber: receiptNumber.trim(),
      receiptDate,
      notes: nullable(notes),
      items: items.map(item => ({
        productId: item.productId,
        quantity: item.quantity,
        unit: item.unit as UnitOfMeasure,
        unitCost: item.unitCost,
        unitWeightKg: nullable(item.unitWeightKg),
        grossWeightKg: nullable(item.grossWeightKg),
        tareWeightKg: nullable(item.tareWeightKg),
        netWeightKg: nullable(item.netWeightKg),
        notes: nullable(item.notes)
      }))
    }
    setSubmitting(true)
    try {
      const created = await receivingApi.createReceipt(branchId, payload)
      navigate(`/app/receiving/${created.id}`, { replace: true })
    } catch (caught) {
      setRequestError(requestErrorMessage(caught))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <form className="feature-page" onSubmit={submit}>
      <header className="page-header">
        <div><p className="eyebrow">Mal Kabul</p><h1>Yeni Mal Kabul</h1><p>{branch.code} · {branch.name}</p></div>
        <div className="toolbar-actions"><Link className="secondary-link" to="/app/receiving">Vazgeç</Link><button className="primary-button compact" disabled={submitting || loadingLookups}>{submitting ? 'Kaydediliyor…' : 'Taslağı Kaydet'}</button></div>
      </header>
      {requestError && <div className="page-error" role="alert">{requestError}</div>}
      <section className="form-card header-form">
        <label className="field">Üretici
          <select value={producerId} disabled={loadingLookups || submitting} onChange={event => setProducerId(event.target.value)}>
            <option value="">Üretici seçin</option>
            {producers.map(producer => <option key={producer.id} value={producer.id}>{producer.name}{producer.city ? ` · ${producer.city}` : ''}</option>)}
          </select>
          {errors.producerId && <span className="field-error">{errors.producerId}</span>}
        </label>
        <label className="field">Fiş numarası<input value={receiptNumber} maxLength={100} disabled={submitting} onChange={event => setReceiptNumber(event.target.value)} />{errors.receiptNumber && <span className="field-error">{errors.receiptNumber}</span>}</label>
        <label className="field">Fiş tarihi<input type="date" value={receiptDate} disabled={submitting} onChange={event => setReceiptDate(event.target.value)} />{errors.receiptDate && <span className="field-error">{errors.receiptDate}</span>}</label>
        <label className="field notes-field">Not<textarea value={notes} maxLength={1000} disabled={submitting} onChange={event => setNotes(event.target.value)} rows={2} /></label>
      </section>
      <ReceiptItemsEditor items={items} products={products} errors={errors} disabled={submitting || loadingLookups} onChange={setItems} />
    </form>
  )
}

function validateForm(producerId: string, receiptNumber: string, receiptDate: string,
                      items: EditableReceiptItem[], selectedProductIds: string[]): Record<string, string> {
  const errors: Record<string, string> = {}
  if (!producerId) errors.producerId = 'Üretici seçin.'
  if (!receiptNumber.trim()) errors.receiptNumber = 'Fiş numarası girin.'
  if (!receiptDate) errors.receiptDate = 'Fiş tarihi seçin.'
  if (items.length === 0) errors.items = 'En az bir ürün satırı gereklidir.'
  if (new Set(selectedProductIds).size !== selectedProductIds.length) errors.items = 'Aynı ürün birden fazla eklenemez.'
  for (const item of items) {
    if (!item.productId || !item.unit) errors[`${item.key}.productId`] = 'Ürün seçin.'
    if (!validPositive(item.quantity, 3)) errors[`${item.key}.quantity`] = 'Pozitif ve en fazla 3 ondalıklı miktar girin.'
    if (!validNonNegative(item.unitCost, 4)) errors[`${item.key}.unitCost`] = 'Sıfır veya pozitif, en fazla 4 ondalıklı maliyet girin.'
    const weights = [item.unitWeightKg, item.grossWeightKg, item.tareWeightKg, item.netWeightKg]
    if (weights.some(value => value && !validNonNegative(value, 3))) errors[`${item.key}.weights`] = 'Ağırlıklar negatif olamaz ve en fazla 3 ondalık içerebilir.'
    if (item.grossWeightKg && item.tareWeightKg && compareDecimal(item.tareWeightKg, item.grossWeightKg) > 0) errors[`${item.key}.weights`] = 'Dara ağırlığı brüt ağırlığı aşamaz.'
  }
  return errors
}

function validPositive(value: string, fraction: number): boolean {
  return decimalPattern(fraction).test(value) && compareDecimal(value, '0') > 0
}
function validNonNegative(value: string, fraction: number): boolean { return decimalPattern(fraction).test(value) }
function decimalPattern(fraction: number): RegExp { return new RegExp(`^\\d{1,16}(\\.\\d{1,${fraction}})?$`) }
function compareDecimal(left: string, right: string): number {
  const normalize = (value: string): bigint => {
    const [whole, fraction = ''] = value.split('.')
    return BigInt(whole) * 10000n + BigInt(fraction.padEnd(4, '0'))
  }
  return normalize(left) > normalize(right) ? 1 : normalize(left) < normalize(right) ? -1 : 0
}
function nullable(value: string): string | null { return value.trim() ? value.trim() : null }
function todayLocal(): string {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
}
function requestErrorMessage(error: unknown): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu şubede mal kabul oluşturma yetkiniz bulunmuyor.'
    if (error.details.status === 400) return error.details.message || 'Bilgileri kontrol edin.'
    return error.details.message
  }
  return 'Mal kabul taslağı kaydedilemedi.'
}
