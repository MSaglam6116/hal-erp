import type { InventoryMovementType } from '../types'

export const movementTypeLabels: Record<InventoryMovementType, string> = {
  GOODS_RECEIPT: 'Mal Kabul', GOODS_RECEIPT_REVERSAL: 'Mal Kabul Ters Kaydı',
  CONSIGNMENT_RECEIPT: 'Emanet Mal Kabul', CONSIGNMENT_RECEIPT_REVERSAL: 'Emanet Kabul Ters Kaydı', SALE: 'Satış',
  SALE_RETURN: 'Satış İade / İptal Girişi', ADJUSTMENT_IN: 'Stok Düzeltme Girişi',
  ADJUSTMENT_OUT: 'Stok Düzeltme Çıkışı', WASTE: 'Fire / Zayi',
  ADJUSTMENT_IN_REVERSAL: 'Stok Girişi Ters Kaydı',
  ADJUSTMENT_OUT_REVERSAL: 'Stok Çıkışı Ters Kaydı', WASTE_REVERSAL: 'Fire / Zayi Ters Kaydı',
  TRANSFER_IN: 'Transfer Girişi', TRANSFER_OUT: 'Transfer Çıkışı',
  STOCK_TRANSFER_OUT: 'Şubeler Arası Transfer Çıkışı', STOCK_TRANSFER_IN: 'Şubeler Arası Transfer Girişi',
  STOCK_TRANSFER_OUT_REVERSAL: 'Transfer Çıkışı Ters Kaydı', STOCK_TRANSFER_IN_REVERSAL: 'Transfer Girişi Ters Kaydı',
  OPENING_INVENTORY: 'Açılış Stoku', OPENING_INVENTORY_REVERSAL: 'Açılış Stoku Ters Kaydı'
}

export const movementTypes = Object.keys(movementTypeLabels) as InventoryMovementType[]

export function InventoryMovementTypeBadge({ type }: { type: InventoryMovementType }): React.JSX.Element {
  const incoming = ['GOODS_RECEIPT', 'CONSIGNMENT_RECEIPT', 'SALE_RETURN', 'ADJUSTMENT_IN', 'ADJUSTMENT_OUT_REVERSAL',
    'WASTE_REVERSAL', 'TRANSFER_IN', 'STOCK_TRANSFER_IN', 'STOCK_TRANSFER_OUT_REVERSAL', 'OPENING_INVENTORY'].includes(type)
  return <span className={`movement-badge ${incoming ? 'movement-positive' : 'movement-negative'}`}>{movementTypeLabels[type]}</span>
}
