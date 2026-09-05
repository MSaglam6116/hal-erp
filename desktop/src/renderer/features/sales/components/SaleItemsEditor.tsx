import { useRef } from 'react'
import { formatMoney, formatQuantity, unitLabel } from '../../../shared/format'
import { lineMoney } from '../../../shared/documentMath'
import { ProductSelector } from '../../products/ProductSelector'
import type { BranchInventoryResponse, EditableSaleItem } from '../types'

interface Props {
  items: EditableSaleItem[]
  inventory: Map<string, BranchInventoryResponse>
  errors: Record<string, string>
  disabled: boolean
  refreshingStock: boolean
  onChange: (items: EditableSaleItem[]) => void
  onRefreshStock: () => void
}

export function SaleItemsEditor({ items, inventory, errors, disabled, refreshingStock, onChange, onRefreshStock }: Props): React.JSX.Element {
  const selectedProducts = new Set(items.map(item => item.productId).filter(Boolean))
  const productInputs = useRef(new Map<string, HTMLInputElement>())
  const quantityInputs = useRef(new Map<string, HTMLInputElement>())
  const priceInputs = useRef(new Map<string, HTMLInputElement>())
  const update = (key: string, patch: Partial<EditableSaleItem>): void =>
    onChange(items.map(item => item.key === key ? { ...item, ...patch } : item))
  const addLine = (): void => { const item=emptySaleItem();onChange([...items,item]);requestAnimationFrame(()=>productInputs.current.get(item.key)?.focus()) }
  const removeLine = (index:number):void => { const target=items[index+1]??items[index-1];onChange(items.filter((_,candidate)=>candidate!==index));if(target)requestAnimationFrame(()=>productInputs.current.get(target.key)?.focus()) }

  return (
    <section className="form-card item-editor">
      <div className="section-heading">
        <div><h2>Satış kalemleri</h2><p>Stok bilgisi anlık rehberdir; kesin kontrol satış tamamlanırken yapılır.</p></div>
        <div className="toolbar-actions">
          <button className="secondary-button" type="button" disabled={disabled || refreshingStock} onClick={onRefreshStock}>
            {refreshingStock ? 'Stok yenileniyor…' : 'Stoku Yenile'}
          </button>
          <button className="secondary-button" type="button" disabled={disabled} onClick={addLine}>+ Satır Ekle</button>
        </div>
      </div>
      <div className="sale-lines">
        {items.map((item, index) => {
          const stock = inventory.get(item.productId)
          const exceedsStock = stock && isGreaterDecimal(item.quantity, String(stock.totalQuantity))
          const lineAmount = lineMoney(item.quantity, item.unitPrice)
          return (
            <div className="sale-line" key={item.key}>
              <span className="line-number">{index + 1}</span>
              <label className="field">Ürün
                <ProductSelector value={item.productId} disabled={disabled} excludeIds={selectedProducts} inputRef={element=>setRef(productInputs.current,item.key,element)} onChange={product=>{update(item.key,{productId:product?.id??'',unit:product?.defaultUnit??''});if(product)requestAnimationFrame(()=>quantityInputs.current.get(item.key)?.focus())}}/>
                {errors[`${item.key}.productId`] && <span className="field-error">{errors[`${item.key}.productId`]}</span>}
                <span className={exceedsStock ? 'stock-info stock-warning' : 'stock-info'}>
                  Mevcut stok: {stock ? formatQuantity(stock.totalQuantity, stock.unit) : '0,000'} {stock ? '' : item.unit ? unitLabel(item.unit) : ''}
                </span>
              </label>
              <label className="field">Miktar
                <input ref={element=>setRef(quantityInputs.current,item.key,element)} inputMode="decimal" value={item.quantity} disabled={disabled}
                  onKeyDown={event=>{if(event.key==='Enter'){event.preventDefault();priceInputs.current.get(item.key)?.focus()}}}
                  onChange={event => update(item.key, { quantity: normalizeDecimalInput(event.target.value) })} placeholder="0,000" />
                {errors[`${item.key}.quantity`] && <span className="field-error">{errors[`${item.key}.quantity`]}</span>}
              </label>
              <label className="field short-field">Birim<input value={item.unit ? unitLabel(item.unit) : ''} disabled placeholder="—" /></label>
              <label className="field">Birim fiyat
                <input ref={element=>setRef(priceInputs.current,item.key,element)} inputMode="decimal" value={item.unitPrice} disabled={disabled}
                  onKeyDown={event=>{if(event.key==='Enter'){event.preventDefault();const next=items[index+1];if(next)productInputs.current.get(next.key)?.focus();else if(item.productId&&item.quantity&&item.unitPrice)addLine()}}}
                  onChange={event => update(item.key, { unitPrice: normalizeDecimalInput(event.target.value) })} placeholder="0,0000" />
                {errors[`${item.key}.unitPrice`] && <span className="field-error">{errors[`${item.key}.unitPrice`]}</span>}
              </label>
              <div className="detail-item line-amount"><span>Satır tutarı</span><strong>{lineAmount ? formatMoney(lineAmount) : '—'}</strong></div>
              <label className="field sale-line-notes">Satır notu
                <input value={item.notes} maxLength={500} disabled={disabled} onChange={event => update(item.key, { notes: event.target.value })} />
              </label>
              <button className="icon-button danger-text" type="button" aria-label={`${index + 1}. satırı kaldır`}
                disabled={disabled || items.length === 1} onClick={() => removeLine(index)}>×</button>
              {exceedsStock && <div className="line-error stock-line-warning">Girilen miktar görüntülenen stoktan yüksek. Kesin stok kontrolü tamamlamada yapılacaktır.</div>}
            </div>
          )
        })}
      </div>
    </section>
  )
}

function setRef(map:Map<string,HTMLInputElement>,key:string,element:HTMLInputElement|null):void{if(element)map.set(key,element);else map.delete(key)}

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
