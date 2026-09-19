export interface KeyFigure { label: string; value: React.ReactNode; emphasis?: boolean }

/** Strip of the four or five facts a user looks for first on a document: party, date, size, amount. */
export function KeyFigures({ items }: { items: KeyFigure[] }): React.JSX.Element {
  return (
    <dl className="key-figures">
      {items.map(item => <div key={item.label} className={item.emphasis ? 'emphasis' : undefined}><dt>{item.label}</dt><dd>{item.value}</dd></div>)}
    </dl>
  )
}
