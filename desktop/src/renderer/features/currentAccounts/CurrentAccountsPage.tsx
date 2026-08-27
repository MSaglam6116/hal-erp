import { Link } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'

export function CurrentAccountsPage(): React.JSX.Element {
  const { currentUser } = useAuth()
  const producerAccess = currentUser?.roles.some(role => ['ORG_ADMIN', 'MANAGER', 'CASHIER'].includes(role)) ?? false
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Finans</p><h1>Cari</h1><p>Organizasyon genelindeki müşteri ve müstahsil hesapları</p></div></header>
    <nav className="account-choice" aria-label="Cari türü"><Link to="/app/current-accounts/customers"><strong>Müşteri Carileri</strong><span>Satışlardan doğan alacaklar ve tahsilatlar.</span></Link>
      {producerAccess && <Link to="/app/current-accounts/producers"><strong>Müstahsil Carileri</strong><span>Mal kabullerden doğan borçlar ve üretici ödemeleri.</span></Link>}</nav>
    <div className="info-panel"><h2>Organizasyon genelinde cari</h2><p>Cari bakiyeler seçili şubeyle filtrelenmez. Tahsilat ve ödeme işlemleri ise üst çubukta seçili şube üzerinden kaydedilir.</p></div>
  </div>
}
