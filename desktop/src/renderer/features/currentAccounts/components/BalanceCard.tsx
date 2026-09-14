import { formatMoney } from '../../../shared/format'
import { balanceLabel, decimalSign } from '../format'
import type { PartyType } from '../types'

export function BalanceCard({ type, balance }: { type: PartyType; balance: string | number }): React.JSX.Element {
  const sign = decimalSign(balance)
  const label = balanceLabel(type, balance)
  return <section className={`balance-card balance-${sign > 0 ? 'open' : sign < 0 ? 'credit' : 'closed'}`}>
    <span>Organizasyon Geneli Cari Bakiye</span><strong>{formatMoney(balance)}</strong><p>{label}</p>
  </section>
}
