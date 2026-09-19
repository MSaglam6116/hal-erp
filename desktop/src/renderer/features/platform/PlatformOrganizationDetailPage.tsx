import { useEffect, useState } from 'react'
import { KeyFigures } from '../../shared/KeyFigures'
import { Link, Navigate, useParams } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { platformApi } from './api'
import { platformError } from './shared'
import { dateLabel } from './presentation'
import { ExpirationBadge } from './PlatformSubscriptionsPage'
import type { OrganizationDetail } from './types'

export function PlatformOrganizationDetailPage(): React.JSX.Element {
  const { platformUser } = useAuth()
  const { id } = useParams<{ id: string }>()
  const [data, setData] = useState<OrganizationDetail | null>(null)
  const [error, setError] = useState<string | null>(null)
  useEffect(() => { if (!platformUser || !id) return; let live = true; platformApi.detail(id).then(result => { if (live) setData(result) }).catch(caught => { if (live) setError(platformError(caught, 'Organizasyon bilgileri yüklenemedi.')) }); return () => { live = false } }, [platformUser, id])
  if (!platformUser) return <Navigate to="/app" replace />
  const o = data?.organization, s = o?.subscription
  return <div className="feature-page platform-page"><header className="page-header"><div><p className="eyebrow">Organizasyon</p><h1>{o?.name ?? 'Organizasyon Detayı'}</h1><p>{o?.code}</p></div></header>
    {error && <div className="page-error" role="alert">{error}</div>}
    {!data || !o ? !error && <div className="loading-state">Organizasyon yükleniyor…</div> : <>
      <KeyFigures items={[{label:'Organizasyon durumu',value:<span className={`status-badge ${o.active ? 'status-active' : 'status-inactive'}`}>{o.active ? 'Aktif' : 'Pasif'}</span>},{label:'Kullanıcılar',value:`${o.userCount} kullanıcı · ${data.activeAdministrators} yönetici`},{label:'Aktif şubeler',value:String(o.branchCount)},{label:'Oluşturulma',value:dateLabel(o.createdAt)}]}/>
      <section className="form-card"><div className="section-heading"><h2>Abonelik</h2><Link className="secondary-link" to={`/app/platform/subscriptions?tab=subscriptions&organizationId=${id}`}>Aboneliği Yönet</Link></div>
        <div className="platform-summary">{s ? <KeyFigures items={[{label:'Paket',value:`${s.productName} · ${s.productSku}`},{label:'Abonelik durumu',value:<ExpirationBadge subscription={s} />},{label:'Dönem',value:`${dateLabel(s.startsAt)} → ${s.endsAt ? dateLabel(s.endsAt) : 'Süresiz'}`},{label:'Kalan süre',value:s.remainingDays === null ? 'Süresiz' : `${s.remainingDays} gün`,emphasis:true}]}/> : <p>Abonelik atanmamış.</p>}</div>
      </section>
      <section className="table-card"><div className="section-heading"><h2>Şirketler ve Şubeler</h2></div><div className="table-scroll"><table className="data-table"><thead><tr><th>Şirket</th><th>Şube</th><th>Şehir</th><th>Şube Durumu</th></tr></thead><tbody>{data.companies.flatMap(company => { const branches = data.branches.filter(b => b.companyId === company.id); return branches.length ? branches.map(branch => <tr key={branch.id}><td>{company.name}<small className="table-subtitle">{company.legalName}{!company.active && ' · Şirket pasif'}</small></td><td>{branch.code} · {branch.name}</td><td>{branch.city}</td><td>{branch.active ? 'Aktif' : 'Pasif'}</td></tr>) : [<tr key={company.id}><td>{company.name}</td><td colSpan={3}>Şube bulunmuyor.</td></tr>] })}</tbody></table></div></section>
    </>}
  </div>
}
