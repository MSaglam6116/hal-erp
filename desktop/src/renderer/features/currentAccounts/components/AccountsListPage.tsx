import { useCallback, useEffect, useMemo, useState } from 'react'
import { RefreshButton } from '../../../shared/RefreshButton'
import { InfoTip } from '../../../shared/InfoTip'
import { Link } from 'react-router-dom'
import { ApiClientError } from '../../../api/client'
import { useAuth } from '../../../auth/AuthContext'
import { formatMoney } from '../../../shared/format'
import { currentAccountsApi } from '../api'
import { balanceLabel, decimalSign } from '../format'
import type { CustomerResponse, PartyBalanceResponse, PartyType, ProducerResponse } from '../types'
import { useRememberedState } from '../../../shared/rememberedState'
import { KeyFigures } from '../../../shared/KeyFigures'

type Party = CustomerResponse | ProducerResponse
export function AccountsListPage({ type }: { type: PartyType }): React.JSX.Element {
  const { currentUser } = useAuth()
  const [parties, setParties] = useState<Party[]>([])
  const [balances, setBalances] = useState<PartyBalanceResponse[]>([])
  const [search, setSearch] = useRememberedState(`accounts.${type}.search`, '')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const load = useCallback(async () => {
    if (!currentUser) return
    setLoading(true); setError(null)
    try {
      const result = type === 'CUSTOMER' ? await Promise.all([currentAccountsApi.customers(currentUser.organizationId), currentAccountsApi.customerBalances(currentUser.organizationId)])
        : await Promise.all([currentAccountsApi.producers(currentUser.organizationId), currentAccountsApi.producerBalances(currentUser.organizationId)])
      setParties(result[0]); setBalances(result[1])
    } catch (caught) { setError(errorMessage(caught)); setParties([]); setBalances([]) }
    finally { setLoading(false) }
  }, [currentUser, type])
  useEffect(() => { void load() }, [load])
  const balanceMap = useMemo(() => new Map(balances.map(row => [row.partyId, row.balance])), [balances])
  const filtered = useMemo(() => { const term = search.trim().toLocaleLowerCase('tr-TR'); return term ? parties.filter(row => `${row.businessNumber} ${row.name} ${row.city ?? ''} ${row.district ?? ''}`.toLocaleLowerCase('tr-TR').includes(term)) : parties }, [parties, search])
  const customer = type === 'CUSTOMER'
  const open = balances.filter(row => decimalSign(row.balance) > 0)
  const openCount = open.length
  const openTotal = centsToDecimal(open.reduce((sum, row) => sum + toCents(row.balance), 0n))
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Cari</p><div className="title-row"><h1>{customer ? 'Müşteri Carileri' : 'Müstahsil Carileri'}</h1><RefreshButton onClick={() => void load()} loading={loading} /><InfoTip align="start" text="Bakiyeler, tüm şubelerdeki kesinleşmiş cari hareketler dikkate alınarak hesaplanır." /></div></div><div className="toolbar-actions"><Link className="secondary-link" to="/app/current-accounts">Cari Ana Sayfa</Link></div></header>
    <nav className="account-tabs"><Link className={customer ? 'active' : ''} to="/app/current-accounts/customers">Müşteri Carileri</Link>{currentUser?.roles.some(role => ['ORG_ADMIN','MANAGER','CASHIER'].includes(role)) && <Link className={!customer ? 'active' : ''} to="/app/current-accounts/producers">Müstahsil Carileri</Link>}</nav>
    {!loading && !error && parties.length > 0 && <KeyFigures items={[
      { label: customer ? 'Müşteri' : 'Müstahsil', value: `${parties.length} kayıt` },
      { label: 'Açık bakiyeli', value: `${openCount} hesap` },
      { label: customer ? 'Toplam alacak' : 'Toplam borç', value: formatMoney(openTotal), emphasis: true },
      { label: 'Kapalı / alacaklı', value: `${parties.length - openCount} hesap` }
    ]} />}
    <section className="inventory-toolbar"><label className="search-field"><span>{customer ? 'Müşteri' : 'Müstahsil'} ara</span><input type="search" value={search} onChange={event => setSearch(event.target.value)} placeholder="Ad, şehir veya ilçe" /></label></section>
    {error && <div className="page-error" role="alert">{error}</div>}
    <section className="table-card table-scroll">{loading ? <div className="loading-state">Cari hesaplar yükleniyor…</div> : filtered.length === 0 ? <div className="empty-state"><strong>{parties.length ? 'Aramayla eşleşen kayıt bulunamadı.' : `${customer ? 'Müşteri' : 'Müstahsil'} bulunmuyor.`}</strong></div> :
      <table className="data-table"><thead><tr><th>Ad</th><th>Tür</th><th>Konum</th><th className="numeric-cell">Cari Bakiye</th><th>Durum</th><th></th></tr></thead><tbody>{filtered.map(row => { const balance = balanceMap.get(row.id); return <tr key={row.id}><td><strong>{row.name}</strong><small className="cell-secondary">{row.businessNumber}</small></td><td>{partyTypeLabel(row)}</td><td>{[row.city,row.district].filter(Boolean).join(' / ') || '—'}</td><td className={balance != null && decimalSign(balance) < 0 ? 'negative-value' : 'quantity-value'}>{balance == null ? '—' : formatMoney(balance)}</td><td>{balance == null ? 'Bakiye alınamadı' : balanceState(type, balance)}</td><td><Link className="table-link" to={`/app/current-accounts/${customer ? 'customers' : 'producers'}/${row.id}`}>Hesabı Aç</Link></td></tr> })}</tbody></table>}
    </section></div>
}
function partyTypeLabel(row: Party): string { const type = 'customerType' in row ? row.customerType : row.producerType; return type === 'COMPANY' ? 'Tüzel' : 'Gerçek Kişi' }
function balanceState(type: PartyType, balance: string | number): string { return balanceLabel(type, balance) }
function errorMessage(error: unknown): string { if (error instanceof ApiClientError) return error.details.status === 403 ? 'Bu cari alanını görüntülemek için yetkiniz bulunmuyor.' : error.details.message === 'İşlem tamamlanamadı.' ? 'Cari hesaplar yüklenemedi. Lütfen tekrar deneyin.' : error.details.message; return 'Cari hesaplar yüklenemedi. Lütfen tekrar deneyin.' }

function toCents(value: string | number): bigint {
  const [whole = '0', fraction = ''] = String(value).trim().replace(',', '.').replace(/^-/, '').split('.')
  return BigInt(whole || '0') * 100n + BigInt(fraction.padEnd(2, '0').slice(0, 2) || '0')
}
function centsToDecimal(cents: bigint): string { return `${cents / 100n}.${String(cents % 100n).padStart(2, '0')}` }
