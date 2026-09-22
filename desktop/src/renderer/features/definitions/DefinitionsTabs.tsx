import { NavLink } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import type { TenantUserRole } from '../../auth/types'

const tabs: { label: string; path: string; roles: TenantUserRole[] }[] = [
  { label: 'Müşteriler', path: '/app/definitions/customers', roles: ['ORG_ADMIN', 'MANAGER', 'SALES', 'CASHIER'] },
  { label: 'Müstahsiller', path: '/app/definitions/producers', roles: ['ORG_ADMIN', 'MANAGER', 'RECEIVING', 'CASHIER'] },
  { label: 'Ürünler', path: '/app/definitions/products', roles: ['ORG_ADMIN', 'MANAGER', 'SALES', 'RECEIVING'] },
  { label: 'Ticari Kurallar', path: '/app/definitions/commercial-rules', roles: ['ORG_ADMIN', 'MANAGER'] },
  { label: 'Şirketler', path: '/app/definitions/companies', roles: ['ORG_ADMIN'] },
  { label: 'Şubeler', path: '/app/definitions/branches', roles: ['ORG_ADMIN'] },
  { label: 'HKS Salt-Okuma', path: '/app/definitions/hks', roles: ['ORG_ADMIN'] }
]

/** Moves between definition lists without going back to the landing page; each tab respects the same roles as the landing cards. */
export function DefinitionsTabs(): React.JSX.Element {
  const roles = useAuth().currentUser?.roles ?? []
  return (
    <nav className="account-tabs definitions-tabs" aria-label="Tanım bölümleri">
      {tabs.filter(tab => tab.roles.some(role => roles.includes(role))).map(tab => <NavLink key={tab.path} to={tab.path}>{tab.label}</NavLink>)}
    </nav>
  )
}
