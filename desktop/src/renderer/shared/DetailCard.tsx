export type DetailRow = [label: string, value: React.ReactNode]

/** Titled group of label/value pairs; blank values show a dash so the layout never collapses. */
export function DetailCard({ title, rows, wide = false }: { title: string; rows: DetailRow[]; wide?: boolean }): React.JSX.Element {
  return (
    <section className={`detail-card${wide ? ' wide' : ''}`}>
      <h2>{title}</h2>
      <dl>{rows.map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value === null || value === undefined || value === '' ? '—' : value}</dd></div>)}</dl>
    </section>
  )
}
