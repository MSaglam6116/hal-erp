export function StockLevelBadge({ quantity }: { quantity: string | number }): React.JSX.Element {
  const hasStock = Number(quantity) > 0
  return <span className={`stock-level-badge ${hasStock ? 'stock-available' : 'stock-empty'}`}>{hasStock ? 'Stokta' : 'Stok Yok'}</span>
}
