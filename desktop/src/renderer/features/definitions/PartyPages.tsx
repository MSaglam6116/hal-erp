import { useCallback, useEffect, useMemo, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, Navigate, useNavigate, useParams } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { formatDateTime } from '../../shared/format'
import { definitionsApi } from './api'
import { clean, errorMessage, Field, OrganizationNotice, StatusBadge, useCanMutate } from './shared'
import type { CreateCustomerRequest, CreateProducerRequest, CustomerResponse, PartyType, ProducerResponse } from './types'

type Party = CustomerResponse | ProducerResponse
type Kind = 'customer' | 'producer'
const config = {
  customer: { singular: 'Müşteri', plural: 'Müşteriler', base: '/app/definitions/customers', typeKey: 'customerType' as const, deactivate: 'Bu müşteri yeni işlemlerde kullanılamaz; geçmiş kayıtlar korunur.' },
  producer: { singular: 'Müstahsil', plural: 'Müstahsiller / Üreticiler', base: '/app/definitions/producers', typeKey: 'producerType' as const, deactivate: 'Bu müstahsil yeni mal kabul/ödeme işlemlerinde kullanılamaz; geçmiş kayıtlar korunur.' }
}

function partyType(row: Party): PartyType { return 'customerType' in row ? row.customerType : row.producerType }
function allowed(kind: Kind, roles: string[]): boolean {
  const read = kind === 'customer' ? ['ORG_ADMIN','MANAGER','SALES','CASHIER'] : ['ORG_ADMIN','MANAGER','RECEIVING','CASHIER']
  return read.some(role => roles.includes(role))
}

export function PartyListPage({ kind }: { kind: Kind }): React.JSX.Element {
  const { currentUser } = useAuth(); const mutable = useCanMutate(); const c = config[kind]
  const [rows, setRows] = useState<Party[]>([]); const [search, setSearch] = useState(''); const [loading, setLoading] = useState(false); const [error, setError] = useState<string | null>(null)
  const load = useCallback(async () => { if (!currentUser) return; setLoading(true); setError(null); try { setRows(kind === 'customer' ? await definitionsApi.listCustomers(currentUser.organizationId) : await definitionsApi.listProducers(currentUser.organizationId)) } catch (e) { setError(errorMessage(e, `${c.plural} yüklenemedi.`)) } finally { setLoading(false) } }, [currentUser, kind, c.plural])
  useEffect(() => { void load() }, [load])
  const filtered = useMemo(() => { const term = search.trim().toLocaleLowerCase('tr-TR'); return term ? rows.filter(row => `${row.name} ${row.city ?? ''} ${row.district ?? ''} ${row.nationalId ?? ''} ${row.taxNumber ?? ''}`.toLocaleLowerCase('tr-TR').includes(term)) : rows }, [rows, search])
  if (!currentUser || !allowed(kind, currentUser.roles)) return <Navigate to="/app/definitions" replace />
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Tanımlar</p><h1>{c.plural}</h1><p>Organizasyon kapsamındaki {c.singular.toLocaleLowerCase('tr-TR')} kartları.</p></div><div className="toolbar-actions"><button className="secondary-button" onClick={() => void load()} disabled={loading}>Yenile</button>{mutable && <Link className="primary-link" to={`${c.base}/new`}>Yeni {c.singular}</Link>}</div></header><OrganizationNotice />
    <section className="inventory-toolbar"><label className="search-field"><span>Ara</span><input type="search" value={search} onChange={e => setSearch(e.target.value)} placeholder="Ad, şehir, ilçe veya kimlik/vergi no" /></label></section>{error && <div className="page-error" role="alert">{error}</div>}
    <section className="table-card table-scroll">{loading ? <div className="loading-state">Kayıtlar yükleniyor…</div> : filtered.length === 0 ? <div className="empty-state"><strong>{rows.length ? 'Aramayla eşleşen kayıt yok.' : 'Henüz kayıt yok.'}</strong><p>{rows.length ? 'Arama ifadesini değiştirin.' : mutable ? `İlk ${c.singular.toLocaleLowerCase('tr-TR')} kaydını oluşturabilirsiniz.` : 'Görüntülenecek kayıt bulunmuyor.'}</p></div> : <table className="data-table"><thead><tr><th>Ad / Unvan</th><th>Tür</th><th>Şehir / İlçe</th><th>Telefon</th><th>Durum</th><th></th></tr></thead><tbody>{filtered.map(row => <tr key={row.id}><td><strong>{row.name}</strong></td><td>{partyType(row) === 'INDIVIDUAL' ? 'Bireysel' : 'Şirket'}</td><td>{[row.city,row.district].filter(Boolean).join(' / ') || '—'}</td><td>{row.phone || '—'}</td><td><StatusBadge active={row.active} /></td><td><Link className="table-link" to={`${c.base}/${row.id}`}>Detay</Link></td></tr>)}</tbody></table>}</section></div>
}

export function NewPartyPage({ kind }: { kind: Kind }): React.JSX.Element {
  const { currentUser } = useAuth(); const mutable = useCanMutate(); const navigate = useNavigate(); const c = config[kind]
  const [type, setType] = useState<PartyType>('INDIVIDUAL'); const [fields, setFields] = useState({ name:'', nationalId:'', taxNumber:'', taxOffice:'', phone:'', email:'', city:'', district:'', address:'' }); const [errors,setErrors]=useState<Record<string,string>>({}); const [requestError,setRequestError]=useState<string|null>(null); const [busy,setBusy]=useState(false)
  if (!mutable || !currentUser) return <Navigate to={c.base} replace />
  const set = (key: keyof typeof fields, value: string): void => setFields(old => ({...old,[key]:value}))
  async function submit(event: FormEvent): Promise<void> { event.preventDefault(); const next: Record<string,string> = {}; if (!fields.name.trim()) next.name='Ad / unvan zorunludur.'; if (fields.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(fields.email)) next.email='Geçerli bir e-posta girin.'; setErrors(next); if (Object.keys(next).length) return; setBusy(true); setRequestError(null)
    const common = { name: fields.name.trim(), nationalId: clean(fields.nationalId), taxNumber: clean(fields.taxNumber), taxOffice: clean(fields.taxOffice), phone: clean(fields.phone), email: clean(fields.email), city: clean(fields.city), district: clean(fields.district), address: clean(fields.address) }
    try { const row = kind === 'customer' ? await definitionsApi.createCustomer(currentUser!.organizationId, {...common, customerType:type} as CreateCustomerRequest) : await definitionsApi.createProducer(currentUser!.organizationId, {...common, producerType:type} as CreateProducerRequest); navigate(`${c.base}/${row.id}`) } catch(e) { setRequestError(errorMessage(e, 'Kayıt oluşturulamadı.')) } finally { setBusy(false) }
  }
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Yeni Tanım</p><h1>Yeni {c.singular}</h1><p>Backend doğrulama kuralları esas alınır.</p></div><Link className="secondary-link" to={c.base}>Listeye Dön</Link></header><OrganizationNotice />{requestError && <div className="page-error" role="alert">{requestError}</div>}
    <form className="form-card definition-form" onSubmit={e => void submit(e)}><Field label="Tür"><select value={type} onChange={e => setType(e.target.value as PartyType)}><option value="INDIVIDUAL">Bireysel</option><option value="COMPANY">Şirket</option></select></Field><Field label="Ad / Unvan *" error={errors.name}><input maxLength={200} value={fields.name} onChange={e=>set('name',e.target.value)} /></Field>
      {type === 'INDIVIDUAL' ? <Field label="T.C. Kimlik No"><input maxLength={11} value={fields.nationalId} onChange={e=>set('nationalId',e.target.value)} /></Field> : <><Field label="Vergi No"><input maxLength={20} value={fields.taxNumber} onChange={e=>set('taxNumber',e.target.value)} /></Field><Field label="Vergi Dairesi"><input maxLength={100} value={fields.taxOffice} onChange={e=>set('taxOffice',e.target.value)} /></Field></>}
      <Field label="Telefon"><input maxLength={30} value={fields.phone} onChange={e=>set('phone',e.target.value)} /></Field><Field label="E-posta" error={errors.email}><input type="email" maxLength={150} value={fields.email} onChange={e=>set('email',e.target.value)} /></Field><Field label="Şehir"><input maxLength={100} value={fields.city} onChange={e=>set('city',e.target.value)} /></Field><Field label="İlçe"><input maxLength={100} value={fields.district} onChange={e=>set('district',e.target.value)} /></Field><Field label="Adres" wide><textarea rows={3} maxLength={500} value={fields.address} onChange={e=>set('address',e.target.value)} /></Field><div className="form-actions"><Link className="secondary-link" to={c.base}>Vazgeç</Link><button className="primary-button compact" disabled={busy}>{busy ? 'Kaydediliyor…' : 'Kaydet'}</button></div></form></div>
}

export function PartyDetailPage({ kind }: { kind: Kind }): React.JSX.Element {
  const params = useParams(); const id = kind === 'customer' ? params.customerId : params.producerId; const c=config[kind]; const mutable=useCanMutate(); const [row,setRow]=useState<Party|null>(null); const [loading,setLoading]=useState(true); const [busy,setBusy]=useState(false); const [confirm,setConfirm]=useState(false); const [error,setError]=useState<string|null>(null)
  const load=useCallback(async()=>{if(!id)return;setLoading(true);setError(null);try{setRow(kind==='customer'?await definitionsApi.getCustomer(id):await definitionsApi.getProducer(id))}catch(e){setError(errorMessage(e,'Kayıt yüklenemedi.'))}finally{setLoading(false)}},[id,kind]); useEffect(()=>{void load()},[load])
  async function toggle():Promise<void>{if(!id||!row)return;setBusy(true);setError(null);try{setRow(kind==='customer'?await definitionsApi.setCustomerActive(id,!row.active):await definitionsApi.setProducerActive(id,!row.active));setConfirm(false)}catch(e){setError(errorMessage(e,'Durum değiştirilemedi.'))}finally{setBusy(false)}}
  if(loading&&!row)return <div className="loading-state page-loading">Kayıt yükleniyor…</div>
  if(!row)return <div className="feature-page"><header className="page-header"><h1>{c.singular}</h1><Link className="secondary-link" to={c.base}>Listeye Dön</Link></header>{error&&<div className="page-error">{error}</div>}</div>
  const values=[['Tür',partyType(row)==='INDIVIDUAL'?'Bireysel':'Şirket'],['T.C. Kimlik No',row.nationalId],['Vergi No',row.taxNumber],['Vergi Dairesi',row.taxOffice],['Telefon',row.phone],['E-posta',row.email],['Şehir',row.city],['İlçe',row.district],['Adres',row.address],['Oluşturma',formatDateTime(row.createdAt)],['Son Güncelleme',formatDateTime(row.updatedAt)]]
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">{c.singular} Detayı</p><div className="title-with-status"><h1>{row.name}</h1><StatusBadge active={row.active}/></div></div><div className="toolbar-actions"><Link className="secondary-link" to={c.base}>Listeye Dön</Link>{mutable&&(row.active?<button className="danger-button" onClick={()=>setConfirm(true)}>Pasife Al</button>:<button className="primary-button compact" onClick={()=>void toggle()} disabled={busy}>Aktif Et</button>)}</div></header><OrganizationNotice/>{error&&<div className="page-error">{error}</div>}<section className="form-card detail-grid">{values.map(([label,value],i)=><div className={`detail-item${label==='Adres'?' detail-wide':''}`} key={i}><span>{label}</span><strong>{value||'—'}</strong></div>)}</section><div className="info-panel"><h2>Geçmiş kayıtlar korunur</h2><p>{c.deactivate}</p></div>{confirm&&<ConfirmDialog title={`${c.singular} pasife alınsın mı?`} confirmLabel="Pasife Al" busyLabel="İşleniyor…" danger busy={busy} onClose={()=>setConfirm(false)} onConfirm={()=>void toggle()}><p>{c.deactivate}</p><p>Kayıt fiziksel olarak silinmez.</p></ConfirmDialog>}</div>
}
