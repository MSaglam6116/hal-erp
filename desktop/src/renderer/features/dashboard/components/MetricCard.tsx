import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'

interface Props { label: string; scope: string; value: ReactNode; description: string; to?: string; tone?: 'default' | 'financial' }
export function MetricCard({ label, scope, value, description, to, tone = 'default' }: Props): React.JSX.Element {
  const content = <><div className="metric-card-top"><span>{label}</span><small>{scope}</small></div><strong className="metric-value">{value}</strong><p>{description}</p>{to && <b>Modüle git →</b>}</>
  return to ? <Link className={`dashboard-metric ${tone}`} to={to}>{content}</Link> : <article className={`dashboard-metric ${tone}`}>{content}</article>
}
