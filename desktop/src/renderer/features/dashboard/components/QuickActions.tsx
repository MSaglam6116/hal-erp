import { Link } from 'react-router-dom'
import type { UserRole } from '../../../auth/types'

interface QuickAction { label: string; detail: string; to: string; roles: UserRole[]; shortcut?: string }

/** The everyday jobs; shown first as a button row so the busiest actions are one click from the home page. */
const primaryActions: QuickAction[] = [
  { label: 'Yeni Satış', detail: 'Yeni taslak oluştur', to: '/app/sales/new', roles: ['ORG_ADMIN', 'MANAGER', 'SALES'], shortcut: 'Ctrl+Alt+S' },
  { label: 'Yeni Satın Alma', detail: 'Satın alma taslağı oluştur', to: '/app/receiving/new', roles: ['ORG_ADMIN', 'MANAGER', 'RECEIVING'], shortcut: 'Ctrl+Alt+G' },
  { label: 'Müşteri Tahsilatı', detail: 'Müşteri carileri', to: '/app/current-accounts/customers', roles: ['ORG_ADMIN', 'MANAGER', 'CASHIER'] },
  { label: 'Müstahsil Ödemesi', detail: 'Müstahsil carileri', to: '/app/current-accounts/producers', roles: ['ORG_ADMIN', 'MANAGER', 'CASHIER'] }
]

export function PrimaryActions({ roles }: { roles: UserRole[] }): React.JSX.Element | null {
  const visible = primaryActions.filter(action => action.roles.some(role => roles.includes(role)))
  if (visible.length === 0) return null
  return <nav className="dashboard-actionbar" aria-label="Sık kullanılan işlemler">
    {visible.map((action, index) => <Link key={action.to} to={action.to} className={index === 0 ? 'primary-link' : 'secondary-link'}>
      {action.label}{action.shortcut && <kbd>{action.shortcut}</kbd>}
    </Link>)}
  </nav>
}
