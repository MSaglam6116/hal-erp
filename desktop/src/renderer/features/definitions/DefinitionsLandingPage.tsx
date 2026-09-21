import { Link } from 'react-router-dom'
import { InfoTip } from '../../shared/InfoTip'
import { useAuth } from '../../auth/AuthContext'
import type { TenantUserRole } from '../../auth/types'
import { OrganizationNotice } from './shared'

const cards: { title: string; text: string; path: string; roles: TenantUserRole[] }[] = [
  { title: 'Müşteriler', text: 'Satışlarda ve müşteri cari işlemlerinde kullanılan taraf kayıtları.', path: '/app/definitions/customers', roles: ['ORG_ADMIN','MANAGER','SALES','CASHIER'] },
  { title: 'Müstahsiller', text: 'Mal kabul ve üretici ödeme süreçlerinde kullanılan üretici kayıtları.', path: '/app/definitions/producers', roles: ['ORG_ADMIN','MANAGER','RECEIVING','CASHIER'] },
  { title: 'Ürünler', text: 'Operasyonlarda ve lot bazlı stokta kullanılan ürün kartları.', path: '/app/definitions/products', roles: ['ORG_ADMIN','MANAGER','SALES','RECEIVING'] },
  { title: 'Ticari Kurallar', text: 'Satış ve mal kabul için organizasyona özgü masraf ve kesinti tanımları.', path: '/app/definitions/commercial-rules', roles: ['ORG_ADMIN','MANAGER'] },
  { title: 'Şirket ve Şube Yönetimi', text: 'Organizasyon hiyerarşisini, şirketleri ve operasyon şubelerini yönetin.', path: '/app/definitions/companies', roles: ['ORG_ADMIN'] },
  { title: 'HKS Salt-Okuma', text: 'HKS hesap sağlığını, referans önbelleğini ve kontrollü sorguları yönetin.', path: '/app/definitions/hks', roles: ['ORG_ADMIN'] }
]
export function DefinitionsLandingPage(): React.JSX.Element {
  const roles = useAuth().currentUser?.roles ?? []
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Yönetim</p><div className="title-row"><h1>Tanımlar</h1><InfoTip align="start" text="Operasyonların kullandığı organizasyon kapsamındaki ana veriler." /></div></div></header><OrganizationNotice />
    <section className="definition-cards">{cards.filter(card => card.roles.some(role => roles.includes(role))).map(card => <Link to={card.path} key={card.path}><strong>{card.title}</strong><span>{card.text}</span><b>Aç →</b></Link>)}</section></div>
}
