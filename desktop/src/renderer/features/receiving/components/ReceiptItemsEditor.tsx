import { useRef } from 'react'
import type { EditableReceiptItem } from '../types'
import { unitLabel } from '../format'
import { ProductSelector } from '../../products/ProductSelector'
import { formatMoney } from '../../../shared/format'
import { lineMoney } from '../../../shared/documentMath'

interface ReceiptItemsEditorProps {
  items: EditableReceiptItem[]
  errors: Record<string, string>
  disabled: boolean
  onChange: (items: EditableReceiptItem[]) => void
}

export function emptyReceiptItem(): EditableReceiptItem {
  return {
    key: crypto.randomUUID(), productId: '', quantity: '', unit: '', unitCost: '',
    unitWeightKg: '', grossWeightKg: '', tareWeightKg: '', netWeightKg: '', notes: ''
  }
}

export function ReceiptItemsEditor({ items, errors, disabled, onChange }: ReceiptItemsEditorProps): React.JSX.Element {
  const selectedProducts = new Set(items.map(item => item.productId).filter(Boolean))
  const productInputs = useRef(new Map<string, HTMLInputElement>())
  const quantityInputs = useRef(new Map<string, HTMLInputElement>())
  const costInputs = useRef(new Map<string, HTMLInputElement>())
  function update(key: string, values: Partial<EditableReceiptItem>): void {
    onChange(items.map(item => item.key === key ? { ...item, ...values } : item))
  }

  function updateWeights(item: EditableReceiptItem, field: 'grossWeightKg' | 'tareWeightKg', value: string): void {
    const next = { ...item, [field]: value }
    next.netWeightKg = calculateNetWeight(next.grossWeightKg, next.tareWeightKg)
    update(item.key, next)
  }

  function addLine(): void {
    const item = emptyReceiptItem()
    onChange([...items, item])
    requestAnimationFrame(() => productInputs.current.get(item.key)?.focus())
  }

  function removeLine(index: number): void {
    const target = items[index + 1] ?? items[index - 1]
    onChange(items.filter((_, candidate) => candidate !== index))
    if (target) requestAnimationFrame(() => productInputs.current.get(target.key)?.focus())
  }

  return (
    <section className="form-card item-editor receipt-items" aria-labelledby="receipt-items-title">
      <div className="receipt-items-heading">
        <h2 id="receipt-items-title">Ürünler</h2>
        <span>Enter ile alanlar ve satırlar arasında ilerleyin</span>
      </div>
      {errors.items && <div className="form-error" role="alert">{errors.items}</div>}
      <div className="receipt-grid" role="table" aria-label="Ürün satırları">
        <div className="receipt-grid-head" role="row">
          <span role="columnheader">Ürün</span>
          <span role="columnheader" className="numeric">Miktar</span>
          <span role="columnheader" className="numeric">Birim maliyet</span>
          <span role="columnheader" className="numeric">Tutar</span>
          <span role="columnheader" className="sr-only">İşlemler</span>
        </div>
        {items.map((item, index) => {
          const lineCost = lineMoney(item.quantity, item.unitCost)
          return (
            <div className="receipt-row receipt-line" role="row" key={item.key}>
              <div className="receipt-cell product-cell" role="cell">
                <label className="sr-field"><span className="sr-only">Ürün</span>
                  <ProductSelector value={item.productId} disabled={disabled} excludeIds={selectedProducts}
                    inputRef={element => setRef(productInputs.current, item.key, element)}
                    onChange={product => {
                      update(item.key, { productId: product?.id ?? '', unit: product?.defaultUnit ?? '' })
                      if (product) requestAnimationFrame(() => quantityInputs.current.get(item.key)?.focus())
                    }} />
                </label>
                {errors[`${item.key}.productId`] && <span className="field-error" role="alert">{errors[`${item.key}.productId`]}</span>}
              </div>
              <div className="receipt-cell" role="cell">
                <span className="input-with-unit">
                  <label className="sr-field"><span className="sr-only">Miktar</span>
                    <input ref={element => setRef(quantityInputs.current, item.key, element)} inputMode="decimal" value={item.quantity}
                      disabled={disabled} placeholder="0,000"
                      onKeyDown={event => { if (event.key === 'Enter') { event.preventDefault(); costInputs.current.get(item.key)?.focus() } }}
                      onChange={event => update(item.key, { quantity: normalizeDecimalInput(event.target.value) })} />
                  </label>
                  <span className="unit-suffix">{item.unit ? unitLabel(item.unit) : ''}</span>
                </span>
                {errors[`${item.key}.quantity`] && <span className="field-error" role="alert">{errors[`${item.key}.quantity`]}</span>}
              </div>
              <div className="receipt-cell" role="cell">
                <label className="sr-field"><span className="sr-only">Birim maliyet</span>
                  <input ref={element => setRef(costInputs.current, item.key, element)} inputMode="decimal" value={item.unitCost}
                    disabled={disabled} placeholder="0,0000"
                    onKeyDown={event => {
                      if (event.key !== 'Enter') return
                      event.preventDefault()
                      const next = items[index + 1]
                      if (next) productInputs.current.get(next.key)?.focus()
                      else if (item.productId && item.quantity && item.unitCost !== '') addLine()
                    }}
                    onChange={event => update(item.key, { unitCost: normalizeDecimalInput(event.target.value) })} />
                </label>
                {errors[`${item.key}.unitCost`] && <span className="field-error" role="alert">{errors[`${item.key}.unitCost`]}</span>}
              </div>
              <div className="receipt-cell line-total line-amount" role="cell"><strong>{lineCost ? formatMoney(lineCost) : '—'}</strong></div>
              <div className="receipt-cell row-actions" role="cell">
                <button type="button" className="row-icon danger" aria-label={`${index + 1}. satırı kaldır`} title="Satırı kaldır"
                  disabled={disabled || items.length === 1} onClick={() => removeLine(index)}>×</button>
              </div>
              <details className="receipt-weight-details">
                <summary>Ek detaylar (Opsiyonel)</summary>
                <div className="receipt-details">
                <label className="field">Birim ağırlık (KG)
                  <input inputMode="decimal" value={item.unitWeightKg} disabled={disabled}
                    onChange={event => update(item.key, { unitWeightKg: normalizeDecimalInput(event.target.value) })} />
                </label>
                <label className="field">Brüt (KG)
                  <input inputMode="decimal" value={item.grossWeightKg} disabled={disabled}
                    onChange={event => updateWeights(item, 'grossWeightKg', normalizeDecimalInput(event.target.value))} />
                </label>
                <label className="field">Dara (KG)
                  <input inputMode="decimal" value={item.tareWeightKg} disabled={disabled}
                    onChange={event => updateWeights(item, 'tareWeightKg', normalizeDecimalInput(event.target.value))} />
                </label>
                <label className="field">Net (KG)
                  <input value={item.netWeightKg} disabled placeholder="Otomatik" />
                </label>
                <label className="field receipt-line-notes">Satır notu
                  <input value={item.notes} maxLength={500} disabled={disabled}
                    onChange={event => update(item.key, { notes: event.target.value })} />
                </label>
                </div>
              </details>
              {errors[`${item.key}.weights`] && <div className="line-error" role="alert">{errors[`${item.key}.weights`]}</div>}
            </div>
          )
        })}
      </div>
      <button type="button" className="add-line-button" disabled={disabled} onClick={addLine}>+ Satır Ekle</button>
    </section>
  )
}

function setRef(map: Map<string, HTMLInputElement>, key: string, element: HTMLInputElement | null): void {
  if (element) map.set(key, element); else map.delete(key)
}

function normalizeDecimalInput(value: string): string {
  return value.replace(',', '.').replace(/[^\d.]/g, '').replace(/(\..*)\./g, '$1')
}

function calculateNetWeight(gross: string, tare: string): string {
  if (!gross || !tare || !isDecimal(gross) || !isDecimal(tare)) return ''
  const grossScaled = toScaledInteger(gross)
  const tareScaled = toScaledInteger(tare)
  if (grossScaled < tareScaled) return ''
  const result = grossScaled - tareScaled
  return `${result / 1000n}.${(result % 1000n).toString().padStart(3, '0')}`
}

function toScaledInteger(value: string): bigint {
  const [whole, fraction = ''] = value.split('.')
  return BigInt(whole || '0') * 1000n + BigInt(fraction.padEnd(3, '0').slice(0, 3))
}

function isDecimal(value: string): boolean {
  return /^\d+(\.\d{0,3})?$/.test(value)
}
