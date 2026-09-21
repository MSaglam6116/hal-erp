import { formatMoney } from '../../../shared/format'

export interface BarItem { id: string; label: string; value: number }

/** Ranked horizontal bars for one measure: label on the left, the exact value on the right, one colour. */
export function BarList({ title, items, color = '--series-1' }: { title: string; items: BarItem[]; color?: string }): React.JSX.Element {
  const max = Math.max(1, ...items.map(item => item.value))
  return (
    <figure className="bar-list">
      <figcaption><strong>{title}</strong></figcaption>
      {items.length === 0
        ? <p className="bar-list-empty">Seçili dönemde satış yok.</p>
        : <ol>{items.map(item => <li key={item.id}>
          <span className="bar-label" title={item.label}>{item.label}</span>
          <span className="bar-track" aria-hidden="true"><span className="bar-fill" style={{ width: `${Math.max((item.value / max) * 100, 2)}%`, background: `var(${color})` }} /></span>
          <b className="bar-value">{formatMoney(item.value)}</b>
        </li>)}</ol>}
    </figure>
  )
}
