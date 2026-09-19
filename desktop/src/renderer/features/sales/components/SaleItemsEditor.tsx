import { useRef } from 'react'
import { formatMoney, formatQuantity, formatUnitPrice, unitLabel } from '../../../shared/format'
import { lineMoney } from '../../../shared/documentMath'
import { RefreshButton } from '../../../shared/RefreshButton'
import { ProductSelector } from '../../products/ProductSelector'
import type { BranchInventoryResponse, EditableSaleItem, LastPrice } from '../types'

interface Props {
  items: EditableSaleItem[]
  inventory: Map<string, BranchInventoryResponse>
  /** Latest completed price of this customer, keyed by `${productId}:${unit}`. */
  lastPrices: Map<string, LastPrice>
  errors: Record<string, string>
  disabled: boolean
  refreshingStock: boolean
  onChange: (items: EditableSaleItem[]) => void
  onRefreshStock: () => void
}

export const lastPriceKey = (productId: string, unit: string): string => `${productId}:${unit}`

// The grid shares its look with the goods-receipt editor (receipt-* classes).
export function SaleItemsEditor({ items, inventory, lastPrices, errors, disabled, refreshingStock, onChange, onRefreshStock }: Props): React.JSX.Element {
  const selectedProducts = new Set(items.map(item => item.productId).filter(Boolean))
  const productInputs = useRef(new Map<string, HTMLInputElement>())
  const quantityInputs = useRef(new Map<string, HTMLInputElement>())
  const priceInputs = useRef(new Map<string, HTMLInputElement>())
  const update = (key: string, patch: Partial<EditableSaleItem>): void =>
    onChange(items.map(item => item.key === key ? { ...item, ...patch } : item))

  function addLine(): void {
    const item = emptySaleItem()
    onChange([...items, item])
    requestAnimationFrame(() => productInputs.current.get(item.key)?.focus())
  }

  function removeLine(index: number): void {
    const target = items[index + 1] ?? items[index - 1]
    onChange(items.filter((_, candidate) => candidate !== index))
    if (target) requestAnimationFrame(() => productInputs.current.get(target.key)?.focus())
  }

  return (
    <section className="form-card item-editor receipt-items sale-items" aria-labelledby="sale-items-title">
      <div className="receipt-items-heading">
        <h2 id="sale-items-title">Ürünler</h2>
        <span className="items-heading-tools">Stok bilgisi anlık rehberdir
          <RefreshButton inline onClick={onRefreshStock} loading={refreshingStock} label="Stoku yenile" /></span>
      </div>
      {errors.items && <div className="form-error" role="alert">{errors.items}</div>}
      <div className="receipt-grid" role="table" aria-label="Satış kalemleri">
        <div className="receipt-grid-head" role="row">
          <span role="columnheader">Ürün</span>
          <span role="columnheader" className="numeric">Miktar</span>
          <span role="columnheader" className="numeric">Birim fiyat</span>
          <span role="columnheader" className="numeric">Tutar</span>
          <span role="columnheader" className="sr-only">İşlemler</span>
        </div>
        {items.map((item, index) => {
          const stock = inventory.get(item.productId)
          const exceedsStock = stock && isGreaterDecimal(item.quantity, String(stock.totalQuantity))
          const lineAmount = lineMoney(item.quantity, item.unitPrice)
          const last = item.productId && item.unit ? lastPrices.get(lastPriceKey(item.productId, item.unit)) : undefined
          const lastText = last ? String(last.unitPrice) : ''
          return (
            <div className="receipt-row receipt-line sale-line" role="row" key={item.key}>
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
                {item.productId && <span className={`stock-pill${exceedsStock ? ' low' : ''}`}>
                  Stok: {stock ? formatQuantity(stock.totalQuantity, stock.unit) : `0,000 ${item.unit ? unitLabel(item.unit) : ''}`}
                </span>}
                {exceedsStock && <div className="line-error stock-line-warning" role="alert">Miktar görünen stoktan fazla. Kesin kontrol satış tamamlanırken yapılır.</div>}
              </div>
              <div className="receipt-cell" role="cell">
                <span className="input-with-unit">
                  <label className="sr-field"><span className="sr-only">Miktar</span>
                    <input ref={element => setRef(quantityInputs.current, item.key, element)} inputMode="decimal" value={item.quantity}
                      disabled={disabled} placeholder="0,000"
                      onKeyDown={event => { if (event.key === 'Enter') { event.preventDefault(); priceInputs.current.get(item.key)?.focus() } }}
                      onChange={event => update(item.key, { quantity: normalizeDecimalInput(event.target.value) })} />
                  </label>
                  <span className="unit-suffix">{item.unit ? unitLabel(item.unit) : ''}</span>
                </span>
                {errors[`${item.key}.quantity`] && <span className="field-error" role="alert">{errors[`${item.key}.quantity`]}</span>}
              </div>
              <div className="receipt-cell" role="cell">
                <label className="sr-field"><span className="sr-only">Birim fiyat</span>
                  <input ref={element => setRef(priceInputs.current, item.key, element)} inputMode="decimal" value={item.unitPrice}
                    disabled={disabled} placeholder="0,0000"
                    onKeyDown={event => {
                      if (event.key !== 'Enter') return
                      event.preventDefault()
                      const next = items[index + 1]
                      if (next) productInputs.current.get(next.key)?.focus()
                      else if (item.productId && item.quantity && item.unitPrice) addLine()
                    }}
                    onChange={event => update(item.key, { unitPrice: normalizeDecimalInput(event.target.value) })} />
                </label>
                {errors[`${item.key}.unitPrice`] && <span className="field-error" role="alert">{errors[`${item.key}.unitPrice`]}</span>}
                {last && <button type="button" className="last-price" disabled={disabled || item.unitPrice === lastText}
                  title={`${last.saleNumber} · ${formatDate(last.saleDate)} tarihli satışta`}
                  onClick={() => { update(item.key, { unitPrice: lastText }); requestAnimationFrame(() => priceInputs.current.get(item.key)?.focus()) }}>
                  Son satış: {formatUnitPrice(last.unitPrice)}
                </button>}
              </div>
              <div className="receipt-cell line-total line-amount" role="cell"><strong>{lineAmount ? formatMoney(lineAmount) : '—'}</strong></div>
              <div className="receipt-cell row-actions" role="cell">
                <button type="button" className="row-icon danger" aria-label={`${index + 1}. satırı kaldır`} title="Satırı kaldır"
                  disabled={disabled || items.length === 1} onClick={() => removeLine(index)}>×</button>
              </div>
              <details className="receipt-weight-details">
                <summary>Ek detaylar (Opsiyonel)</summary>
                <div className="receipt-details single">
                  <label className="field sale-line-notes">Satır notu
                    <input value={item.notes} maxLength={500} disabled={disabled} onChange={event => update(item.key, { notes: event.target.value })} />
                  </label>
                </div>
              </details>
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

export function emptySaleItem(): EditableSaleItem {
  return { key: crypto.randomUUID(), productId: '', quantity: '', unit: '', unitPrice: '', notes: '' }
}

function formatDate(value: string): string {
  const [year, month, day] = value.split('-')
  return `${day}.${month}.${year}`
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
