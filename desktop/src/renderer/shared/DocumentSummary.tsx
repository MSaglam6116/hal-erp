import { InfoTip } from './InfoTip'
export interface DocumentSummaryRow {
  label: string
  value: string
  prominent?: boolean
}

export function DocumentSummary({ title = 'Belge Özeti', note, info, rows }: {
  title?: string
  note?: string
  info?: string
  rows: DocumentSummaryRow[]
}): React.JSX.Element {
  return <section className="document-summary" aria-live="polite">
    <div className="document-summary-heading"><h2>{title}{info && <InfoTip text={info} align="start" />}</h2>{note && <small>{note}</small>}</div>
    <div className="document-summary-rows">{rows.map(row => <div className={row.prominent ? 'document-summary-row prominent' : 'document-summary-row'} key={row.label}>
      <span>{row.label}</span><strong>{row.value}</strong>
    </div>)}</div>
  </section>
}
