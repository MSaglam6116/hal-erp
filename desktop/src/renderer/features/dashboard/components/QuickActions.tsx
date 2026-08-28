import { Link } from 'react-router-dom'
import type { UserRole } from '../../../auth/types'

const actions: { label: string; detail: string; to: string; roles: UserRole[] }[] = [
  { label: 'Yeni Mal Kabul', detail: 'Yeni taslak oluştur', to: '/app/receiving/new', roles: ['ORG_ADMIN','MANAGER','RECEIVING'] },
  { label: 'Yeni Satış', detail: 'Yeni taslak oluştur', to: '/app/sales/new', roles: ['ORG_ADMIN','MANAGER','SALES'] },
  { label: 'Müşteri Carileri', detail: 'Tahsilat ve bakiyeler', to: '/app/current-accounts/customers', roles: ['ORG_ADMIN','MANAGER','CASHIER'] },
  { label: 'Müstahsil Carileri', detail: 'Ödeme ve bakiyeler', to: '/app/current-accounts/producers', roles: ['ORG_ADMIN','MANAGER','CASHIER'] },
  { label: 'Yeni Müşteri', detail: 'Müşteri kartı aç', to: '/app/definitions/customers/new', roles: ['ORG_ADMIN','MANAGER'] },
  { label: 'Yeni Müstahsil', detail: 'Üretici kartı aç', to: '/app/definitions/producers/new', roles: ['ORG_ADMIN','MANAGER'] },
  { label: 'Yeni Ürün', detail: 'Ürün kartı aç', to: '/app/definitions/products/new', roles: ['ORG_ADMIN','MANAGER'] },
  { label: 'Yeni Kullanıcı', detail: 'Erişim tanımla', to: '/app/users/new', roles: ['ORG_ADMIN'] }
]
export function QuickActions({ roles }: { roles: UserRole[] }): React.JSX.Element {
  const visible = actions.filter(action => action.roles.some(role => roles.includes(role)))
  return <section className="dashboard-section"><div className="dashboard-section-heading"><div><p className="eyebrow">Kısayollar</p><h2>Hızlı İşlemler</h2></div></div><div className="quick-actions">{visible.map(action => <Link key={action.to} to={action.to}><strong>{action.label}</strong><span>{action.detail}</span></Link>)}</div></section>
}
