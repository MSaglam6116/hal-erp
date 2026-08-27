import { formatMoney } from '../../../shared/format'
import { decimalSign } from '../format'
import type { PartyType } from '../types'

export function BalanceCard({ type, balance }: { type: PartyType; balance: string | number }): React.JSX.Element {
  const sign = decimalSign(balance)
  const label = type === 'CUSTOMER'
    ? sign > 0 ? 'Müşteriden Alacak' : sign < 0 ? 'Müşteri Alacaklı / Avans' : 'Kapalı'
    : sign > 0 ? 'Müstahsile Borç' : sign < 0 ? 'Avans / Fazla Ödeme' : 'Kapalı'
  return <section className={`balance-card balance-${sign > 0 ? 'open' : sign < 0 ? 'credit' : 'closed'}`}>
    <span>Organizasyon Geneli Cari Bakiye</span><strong>{formatMoney(balance)}</strong><p>{label}</p>
  </section>
}
