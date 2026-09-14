import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'

interface Props {
  label: string
  scope: string
  value: ReactNode
  supporting?: ReactNode
  description?: string
  to?: string
  tone?: 'default' | 'financial' | 'inflow' | 'outflow'
  variant?: 'flow' | 'compact' | 'position'
}
export function MetricCard({ label, scope, value, supporting, description, to, tone = 'default', variant = 'flow' }: Props): React.JSX.Element {
  const content = <><div className="metric-card-top"><span>{label}</span><small>{scope}</small></div><strong className="metric-value">{value}</strong>{supporting&&<span className="metric-supporting">{supporting}</span>}{description&&<p>{description}</p>}{to&&<b>İncele →</b>}</>
  const className=`dashboard-metric ${tone} metric-${variant}`
  return to ? <Link className={className} to={to}>{content}</Link> : <article className={className}>{content}</article>
}
