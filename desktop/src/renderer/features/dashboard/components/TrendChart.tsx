import { useEffect, useMemo, useRef, useState } from 'react'
import { formatMoney } from '../../../shared/format'

export interface TrendSeries {
  key: string
  label: string
  /** CSS custom property that holds the series colour (--series-1 ...). */
  color: string
  values: number[]
}

interface TrendChartProps {
  title: string
  /** yyyy-MM-dd, one per point. */
  dates: string[]
  series: TrendSeries[]
  height?: number
}

const MARGIN = { top: 12, right: 16, bottom: 26, left: 52 }

/** Short money labels for the axis: 12,5 bin, 1,2 Mn. Full values stay in the tooltip and the table. */
export function compactMoney(value: number): string {
  const abs = Math.abs(value)
  const format = (number: number): string => number.toLocaleString('tr-TR', { maximumFractionDigits: 1 })
  if (abs >= 1_000_000) return `${format(value / 1_000_000)} Mn`
  if (abs >= 1_000) return `${format(value / 1_000)} bin`
  return format(value)
}

/** Round the top of the axis up to 1, 2, 2.5, 5 x 10^n so ticks land on friendly numbers. */
export function niceMax(value: number): number {
  if (value <= 0) return 1
  const magnitude = 10 ** Math.floor(Math.log10(value))
  for (const step of [1, 2, 2.5, 5, 10]) if (value <= step * magnitude) return step * magnitude
  return 10 * magnitude
}

function dayLabel(date: string): string { return `${date.slice(8, 10)}.${date.slice(5, 7)}` }
function longDay(date: string): string { return `${date.slice(8, 10)}.${date.slice(5, 7)}.${date.slice(0, 4)}` }

/** Line chart: thin lines, recessive grid, crosshair with a tooltip, legend, and a table for the same numbers. */
export function TrendChart({ title, dates, series, height = 230 }: TrendChartProps): React.JSX.Element {
  const frame = useRef<HTMLDivElement>(null)
  const [width, setWidth] = useState(640)
  const [hover, setHover] = useState<number | null>(null)

  useEffect(() => {
    const element = frame.current
    if (!element) return
    const observer = new ResizeObserver(entries => { const next = Math.floor(entries[0].contentRect.width); if (next > 0) setWidth(next) })
    observer.observe(element)
    return () => observer.disconnect()
  }, [])

  const innerWidth = Math.max(width - MARGIN.left - MARGIN.right, 40)
  const innerHeight = height - MARGIN.top - MARGIN.bottom
  const max = useMemo(() => niceMax(Math.max(0, ...series.flatMap(item => item.values))), [series])
  const count = dates.length
  const x = (index: number): number => MARGIN.left + (count <= 1 ? innerWidth / 2 : (index / (count - 1)) * innerWidth)
  const y = (value: number): number => MARGIN.top + innerHeight - (value / max) * innerHeight
  const ticks = [0, 1, 2, 3, 4].map(step => (max / 4) * step)
  const labelEvery = Math.max(1, Math.ceil(count / Math.max(2, Math.floor(innerWidth / 70))))
  const total = (item: TrendSeries): number => item.values.reduce((sum, value) => sum + value, 0)
  const summary = series.map(item => `${item.label} toplam ${formatMoney(total(item))}`).join(', ')

  function move(event: React.MouseEvent<SVGRectElement>): void {
    const box = event.currentTarget.getBoundingClientRect()
    const ratio = (event.clientX - box.left) / box.width
    setHover(Math.min(count - 1, Math.max(0, Math.round(ratio * (count - 1)))))
  }

  const tooltipLeft = hover === null ? 0 : Math.min(Math.max(x(hover) - 90, 4), Math.max(width - 190, 4))

  return (
    <figure className="trend-chart">
      <figcaption>
        <strong>{title}</strong>
        <ul className="trend-legend" aria-label="Seriler">
          {series.map(item => <li key={item.key}><span className="swatch" style={{ background: `var(${item.color})` }} aria-hidden="true" />{item.label}</li>)}
        </ul>
      </figcaption>
      <div className="trend-frame" ref={frame} style={{ height }}>
        <svg width={width} height={height} role="img" aria-label={`${title}. ${summary}`}>
          {ticks.map(tick => <g key={tick}>
            <line x1={MARGIN.left} x2={width - MARGIN.right} y1={y(tick)} y2={y(tick)} className={tick === 0 ? 'trend-axis' : 'trend-grid'} />
            <text x={MARGIN.left - 8} y={y(tick) + 4} textAnchor="end" className="trend-tick">{compactMoney(tick)}</text>
          </g>)}
          {dates.map((date, index) => index % labelEvery === 0 || index === count - 1
            ? <text key={date} x={x(index)} y={height - 8} textAnchor={index === 0 ? 'start' : index === count - 1 ? 'end' : 'middle'} className="trend-tick">{dayLabel(date)}</text> : null)}
          {series.map(item => <polyline key={item.key} fill="none" stroke={`var(${item.color})`} strokeWidth={2} strokeLinejoin="round" strokeLinecap="round"
            points={item.values.map((value, index) => `${x(index)},${y(value)}`).join(' ')} />)}
          {hover !== null && <g pointerEvents="none">
            <line x1={x(hover)} x2={x(hover)} y1={MARGIN.top} y2={MARGIN.top + innerHeight} className="trend-cursor" />
            {series.map(item => <circle key={item.key} cx={x(hover)} cy={y(item.values[hover])} r={4} fill={`var(${item.color})`} className="trend-dot" />)}
          </g>}
          <rect x={MARGIN.left} y={MARGIN.top} width={innerWidth} height={innerHeight} fill="transparent" onMouseMove={move} onMouseLeave={() => setHover(null)} />
        </svg>
        {hover !== null && <div className="trend-tooltip" style={{ left: tooltipLeft, top: MARGIN.top }} role="status">
          <strong>{longDay(dates[hover])}</strong>
          {series.map(item => <div key={item.key}><span className="swatch" style={{ background: `var(${item.color})` }} aria-hidden="true" /><span>{item.label}</span><b>{formatMoney(item.values[hover])}</b></div>)}
        </div>}
      </div>
      <details className="trend-table">
        <summary>Tablo olarak göster</summary>
        <div className="table-scroll"><table className="data-table"><thead><tr><th>Tarih</th>{series.map(item => <th key={item.key} className="numeric-cell">{item.label}</th>)}</tr></thead>
          <tbody>{dates.map((date, index) => <tr key={date}><td>{longDay(date)}</td>{series.map(item => <td key={item.key} className="numeric-cell">{formatMoney(item.values[index])}</td>)}</tr>)}</tbody>
          <tfoot><tr><th>Toplam</th>{series.map(item => <th key={item.key} className="numeric-cell">{formatMoney(total(item))}</th>)}</tr></tfoot></table></div>
      </details>
    </figure>
  )
}
