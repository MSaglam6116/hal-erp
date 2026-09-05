import { subscriptionStatusClass, subscriptionStatusLabels } from './presentation'
import type { SubscriptionStatus } from './types'

export function SubscriptionStatusBadge({ status }: { status: SubscriptionStatus }): React.JSX.Element {
  return <span className={`status-badge ${subscriptionStatusClass(status)}`}>{subscriptionStatusLabels[status]}</span>
}
