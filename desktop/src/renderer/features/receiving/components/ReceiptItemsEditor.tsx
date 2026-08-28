import type { EditableReceiptItem, ProductResponse } from '../types'
import { unitLabel } from '../format'

interface ReceiptItemsEditorProps {
  items: EditableReceiptItem[]
  products: ProductResponse[]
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

export function ReceiptItemsEditor({ items, products, errors, disabled, onChange }: ReceiptItemsEditorProps): React.JSX.Element {
  const selectedProducts = new Set(items.map(item => item.productId).filter(Boolean))

  function update(key: string, values: Partial<EditableReceiptItem>): void {
    onChange(items.map(item => item.key === key ? { ...item, ...values } : item))
  }

  function updateWeights(item: EditableReceiptItem, field: 'grossWeightKg' | 'tareWeightKg', value: string): void {
    const next = { ...item, [field]: value }
    next.netWeightKg = calculateNetWeight(next.grossWeightKg, next.tareWeightKg)
    update(item.key, next)
  }

  return (
    <section className="form-card item-editor">
      <div className="section-heading">
        <div><h2>Ürün satırları</h2><p>Ürün birimi sistemdeki varsayılan birimden alınır.</p></div>
        <button type="button" className="secondary-button" disabled={disabled}
          onClick={() => onChange([...items, emptyReceiptItem()])}>+ Satır ekle</button>
      </div>
      {errors.items && <div className="form-error">{errors.items}</div>}
      <div className="receipt-lines">
        {items.map((item, index) => (
          <div className="receipt-line" key={item.key}>
            <div className="line-number">{index + 1}</div>
            <label className="field product-field">Ürün
              <select value={item.productId} disabled={disabled} onChange={event => {
                const product = products.find(candidate => candidate.id === event.target.value)
                update(item.key, { productId: event.target.value, unit: product?.defaultUnit ?? '' })
              }}>
                <option value="">Ürün seçin</option>
                {products.map(product => (
                  <option key={product.id} value={product.id}
                    disabled={(selectedProducts.has(product.id) && product.id !== item.productId)
                      || (!product.active && product.id !== item.productId)}>
                    {product.code} · {product.name}{!product.active ? ' · Pasif' : ''}
                  </option>
                ))}
              </select>
              {errors[`${item.key}.productId`] && <span className="field-error">{errors[`${item.key}.productId`]}</span>}
            </label>
            <label className="field">Miktar
              <input inputMode="decimal" value={item.quantity} disabled={disabled}
                onChange={event => update(item.key, { quantity: normalizeDecimalInput(event.target.value) })} placeholder="0,000" />
              {errors[`${item.key}.quantity`] && <span className="field-error">{errors[`${item.key}.quantity`]}</span>}
            </label>
            <label className="field short-field">Birim
              <input value={item.unit ? unitLabel(item.unit) : ''} disabled placeholder="—" />
            </label>
            <label className="field">Birim maliyet
              <input inputMode="decimal" value={item.unitCost} disabled={disabled}
                onChange={event => update(item.key, { unitCost: normalizeDecimalInput(event.target.value) })} placeholder="0,0000" />
              {errors[`${item.key}.unitCost`] && <span className="field-error">{errors[`${item.key}.unitCost`]}</span>}
            </label>
            <button className="icon-button danger-text" type="button" aria-label={`${index + 1}. satırı kaldır`}
              disabled={disabled || items.length === 1} onClick={() => onChange(items.filter(candidate => candidate.key !== item.key))}>×</button>
            <div className="line-details">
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
              <label className="field line-notes">Satır notu
                <input value={item.notes} maxLength={500} disabled={disabled}
                  onChange={event => update(item.key, { notes: event.target.value })} />
              </label>
            </div>
            {errors[`${item.key}.weights`] && <div className="line-error">{errors[`${item.key}.weights`]}</div>}
          </div>
        ))}
      </div>
    </section>
  )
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
