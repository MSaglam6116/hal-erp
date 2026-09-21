import { useEffect, useState } from 'react'
import { ApiClientError } from '../../../api/client'
import { InfoTip } from '../../../shared/InfoTip'
import { KeyFigures, type KeyFigure } from '../../../shared/KeyFigures'
import { formatMoney } from '../../../shared/format'
import { dashboardApi } from '../api'
import type { DashboardTrend } from '../types'
import { BarList } from './BarList'
import { TrendChart, type TrendSeries } from './TrendChart'

const RANGES = [{ days: 7, label: '7 gün' }, { days: 30, label: '30 gün' }, { days: 90, label: '90 gün' }] as const

/** The home page beyond today: how sales, receipts, collections and payments moved over the last weeks. */
export function OverviewSection({ branchId, refreshKey }: { branchId: string; refreshKey: unknown }): React.JSX.Element | null {
  const [days, setDays] = useState<number>(30)
  const [trend, setTrend] = useState<DashboardTrend | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    let live = true
    setLoading(true)
    dashboardApi.trend(branchId, days)
      .then(result => { if (live) { setTrend(result); setError(null) } })
      .catch(caught => { if (live) setError(caught instanceof ApiClientError && caught.details.status === 403 ? 'Bu grafikleri görüntüleme yetkiniz yok.' : 'Grafik verileri yüklenemedi.') })
      .finally(() => { if (live) setLoading(false) })
    return () => { live = false }
  }, [branchId, days, refreshKey])

  const points = trend?.points ?? []
  const dates = points.map(point => point.date)
  const line = (key: string, label: string, color: string, pick: (point: DashboardTrend['points'][number]) => number | null): TrendSeries | null =>
    points.length > 0 && points.every(point => pick(point) !== null) ? { key, label, color, values: points.map(point => Number(pick(point))) } : null
  const trade = [line('sales', 'Satış', '--series-1', point => point.saleTotal), line('receipts', 'Mal kabul (üretici alacağı)', '--series-2', point => point.receiptTotal)].filter((item): item is TrendSeries => item !== null)
  const cash = [line('collections', 'Tahsilat', '--series-1', point => point.collections), line('payments', 'Müstahsil ödemesi', '--series-2', point => point.payments)].filter((item): item is TrendSeries => item !== null)
  const sum = (series: TrendSeries | undefined): number => series ? series.values.reduce((total, value) => total + value, 0) : 0
  const figures: KeyFigure[] = [
    ...trade.map(item => ({ label: `${item.label.split(' (')[0]} · ${days} gün`, value: formatMoney(sum(item)), emphasis: item.key === 'sales' })),
    ...cash.map(item => ({ label: `${item.label} · ${days} gün`, value: formatMoney(sum(item)) }))
  ]
  const nothingVisible = trend !== null && trade.length === 0 && cash.length === 0 && !trend.topProducts

  if (nothingVisible) return null
  return (
    <section className="dashboard-section overview-section" aria-labelledby="overview-title">
      <div className="dashboard-section-heading overview-heading">
        <div><h2 id="overview-title">Genel görünüm<InfoTip align="start" text="Seçili şubenin satış ve mal kabulü ile organizasyonun tahsilat ve ödemelerinin günlük toplamları. Yalnız tamamlanan kayıtlar sayılır." /></h2></div>
        <div className="view-switch" role="group" aria-label="Dönem">
          {RANGES.map(range => <button key={range.days} type="button" aria-pressed={days === range.days} className={days === range.days ? 'on' : ''} onClick={() => setDays(range.days)}>{range.label}</button>)}
        </div>
      </div>
      {error && <div className="dashboard-error" role="alert"><div><strong>{error}</strong></div></div>}
      {!trend && !error && <div className="loading-state">Grafikler yükleniyor…</div>}
      {trend && <div className={`overview-body${loading ? ' is-loading' : ''}`}>
        {figures.length > 0 && <KeyFigures items={figures} />}
        <div className="overview-grid">
          {trade.length > 0 && <div className="dashboard-panel"><TrendChart title="Satış ve mal kabul" dates={dates} series={trade} /></div>}
          {trend.topProducts && <div className="dashboard-panel"><BarList title={`En çok satan ürünler · son ${days} gün`} items={trend.topProducts.map(item => ({ id: item.productId, label: item.name, value: Number(item.total) }))} /></div>}
          {cash.length > 0 && <div className="dashboard-panel overview-wide"><TrendChart title="Tahsilat ve ödemeler" dates={dates} series={cash} /></div>}
        </div>
      </div>}
    </section>
  )
}
