import { formatMoney } from '../../../shared/format'
import { profitabilityChartData } from '../presentation'

export function ProfitabilityChart({summary}:{summary:Record<string,unknown>}):React.JSX.Element|null{
 const rows=profitabilityChartData(summary);if(!rows.length)return null
 const max=Math.max(...rows.map(row=>Math.abs(row.value)),1)
 return <section className="report-chart"><header><div><p className="eyebrow">Finansal Kompozisyon</p><h2>Gelir, maliyet ve brüt sonuç</h2></div><span>Filtrelenen raporun genel özeti</span></header><div className="report-chart-content"><svg viewBox="0 0 720 174" role="img" aria-labelledby="profitability-chart-title profitability-chart-desc"><title id="profitability-chart-title">Satış kârlılığı bileşenleri</title><desc id="profitability-chart-desc">{rows.map(row=>`${row.label}: ${formatMoney(row.value)}`).join('. ')}</desc>{rows.map((row,index)=>{const y=12+index*54,width=Math.max(Math.abs(row.value)/max*410,2);return <g key={row.key}><text x="0" y={y+17} className="chart-label">{row.label}</text><rect x="196" y={y} width="410" height="25" rx="4" className="chart-track"/><rect x="196" y={y} width={width} height="25" rx="4" className={`chart-bar chart-${row.tone}`}/><text x="620" y={y+17} className="chart-value">{formatMoney(row.value)}</text></g>})}</svg><p>Brüt sonuç yalnız maliyeti doğrulanmış satışlar için gösterilir. Grafik ayrıntı tablosunun yerine geçmez.</p></div></section>
}
