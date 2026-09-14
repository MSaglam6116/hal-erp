import { formatMoney } from '../../../shared/format'
import { reportSummaryEntries } from '../presentation'
import type { ReportKind,SummaryValueKind } from '../presentation'

const number=new Intl.NumberFormat('tr-TR',{maximumFractionDigits:2})
export function ReportSummaryStrip({kind,summary}:{kind:ReportKind;summary:Record<string,unknown>}):React.JSX.Element|null{
 const entries=reportSummaryEntries(kind,summary);if(!entries.length)return null
 return <section className="report-summary" aria-label="Rapor özeti">{entries.map(entry=><div className={`report-kpi report-kpi-${entry.kind}`} key={entry.key}><span>{entry.label}</span><strong>{display(entry.value,entry.kind)}</strong></div>)}</section>
}
function display(value:unknown,kind:SummaryValueKind):string{if(value==null)return'—';if(kind==='money')return formatMoney(String(value));if(kind==='percent')return`%${number.format(Number(value))}`;return number.format(Number(value))}
