import { formatQuantity, unitLabel } from '../../../shared/format'
import type { BranchInventoryResponse, EditableSaleItem, ProductResponse } from '../types'

interface Props {
  items: EditableSaleItem[]
  products: ProductResponse[]
  inventory: Map<string, BranchInventoryResponse>
  errors: Record<string, string>
  disabled: boolean
  refreshingStock: boolean
  onChange: (items: EditableSaleItem[]) => void
  onRefreshStock: () => void
}

export function SaleItemsEditor({ items, products, inventory, errors, disabled, refreshingStock, onChange, onRefreshStock }: Props): React.JSX.Element {
  const selectedProducts = new Set(items.map(item => item.productId).filter(Boolean))
  const update = (key: string, patch: Partial<EditableSaleItem>): void =>
    onChange(items.map(item => item.key === key ? { ...item, ...patch } : item))

  return (
    <section className="form-card item-editor">
      <div className="section-heading">
        <div><h2>Satış kalemleri</h2><p>Stok bilgisi anlık rehberdir; kesin kontrol tamamlamada backend tarafından yapılır.</p></div>
        <div className="toolbar-actions">
          <button className="secondary-button" type="button" disabled={disabled || refreshingStock} onClick={onRefreshStock}>
            {refreshingStock ? 'Stok yenileniyor…' : 'Stoku Yenile'}
          </button>
          <button className="secondary-button" type="button" disabled={disabled} onClick={() => onChange([...items, emptySaleItem()])}>+ Satır Ekle</button>
        </div>
      </div>
      <div className="sale-lines">
        {items.map((item, index) => {
          const stock = inventory.get(item.productId)
          const exceedsStock = stock && isGreaterDecimal(item.quantity, String(stock.totalQuantity))
          return (
            <div className="sale-line" key={item.key}>
              <span className="line-number">{index + 1}</span>
              <label className="field">Ürün
                <select value={item.productId} disabled={disabled} onChange={event => {
                  const product = products.find(candidate => candidate.id === event.target.value)
                  update(item.key, { productId: event.target.value, unit: product?.defaultUnit ?? '' })
                }}>
                  <option value="">Ürün seçin</option>
                  {products.map(product => <option key={product.id} value={product.id}
                    disabled={(!product.active && product.id !== item.productId)
                      || (selectedProducts.has(product.id) && product.id !== item.productId)}>
                    {product.code} · {product.name}{!product.active ? ' · Pasif' : ''}
                  </option>)}
                </select>
                {errors[`${item.key}.productId`] && <span className="field-error">{errors[`${item.key}.productId`]}</span>}
                <span className={exceedsStock ? 'stock-info stock-warning' : 'stock-info'}>
                  Mevcut stok: {stock ? formatQuantity(stock.totalQuantity, stock.unit) : '0,000'} {stock ? '' : item.unit ? unitLabel(item.unit) : ''}
                </span>
              </label>
              <label className="field">Miktar
                <input inputMode="decimal" value={item.quantity} disabled={disabled}
                  onChange={event => update(item.key, { quantity: normalizeDecimalInput(event.target.value) })} placeholder="0,000" />
                {errors[`${item.key}.quantity`] && <span className="field-error">{errors[`${item.key}.quantity`]}</span>}
              </label>
              <label className="field short-field">Birim<input value={item.unit ? unitLabel(item.unit) : ''} disabled placeholder="—" /></label>
              <label className="field">Birim fiyat
                <input inputMode="decimal" value={item.unitPrice} disabled={disabled}
                  onChange={event => update(item.key, { unitPrice: normalizeDecimalInput(event.target.value) })} placeholder="0,0000" />
                {errors[`${item.key}.unitPrice`] && <span className="field-error">{errors[`${item.key}.unitPrice`]}</span>}
              </label>
              <label className="field sale-line-notes">Satır notu
                <input value={item.notes} maxLength={500} disabled={disabled} onChange={event => update(item.key, { notes: event.target.value })} />
              </label>
              <button className="icon-button danger-text" type="button" aria-label={`${index + 1}. satırı kaldır`}
                disabled={disabled || items.length === 1} onClick={() => onChange(items.filter(candidate => candidate.key !== item.key))}>×</button>
              {exceedsStock && <div className="line-error stock-line-warning">Girilen miktar görüntülenen stoktan yüksek. Kesin stok kontrolü tamamlamada yapılacaktır.</div>}
            </div>
          )
        })}
      </div>
    </section>
  )
}

export function emptySaleItem(): EditableSaleItem {
  return { key: crypto.randomUUID(), productId: '', quantity: '', unit: '', unitPrice: '', notes: '' }
}

function normalizeDecimalInput(value: string): string {
  return value.replace(',', '.').replace(/[^\d.]/g, '').replace(/(\..*)\./g, '$1')
}

function isGreaterDecimal(left: string, right: string): boolean {
  if (!/^\d+(\.\d+)?$/.test(left) || !/^\d+(\.\d+)?$/.test(right)) return false
  return toScaled(left, 3) > toScaled(right, 3)
}

function toScaled(value: string, scale: number): bigint {
  const [whole, fraction = ''] = value.split('.')
  return BigInt(whole) * (10n ** BigInt(scale)) + BigInt(fraction.padEnd(scale, '0').slice(0, scale))
}
