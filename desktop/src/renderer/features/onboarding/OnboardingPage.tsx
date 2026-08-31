import {useEffect,useState} from 'react'
import {Navigate} from 'react-router-dom'
import {useAuth} from '../../auth/AuthContext'
import {ApiClientError} from '../../api/client'
import {onboardingApi} from './api'
import type {ImportBatch,ImportDecision,ImportRow,ImportType,Page,Reconciliation} from './types'

const labels:Record<ImportType,string>={CUSTOMER:'Müşteriler',PRODUCER:'Üreticiler',PRODUCT:'Ürünler',CUSTOMER_OPENING_BALANCE:'Müşteri açılış bakiyeleri',PRODUCER_OPENING_BALANCE:'Üretici açılış bakiyeleri',OPENING_INVENTORY:'Açılış stoku'}
const opening=(type:ImportType)=>type.includes('OPENING')

export function OnboardingPage():React.JSX.Element{
 const{currentUser}=useAuth()
 const[type,setType]=useState<ImportType>('CUSTOMER'),[date,setDate]=useState(''),[file,setFile]=useState<File|null>(null)
 const[batch,setBatch]=useState<ImportBatch|null>(null),[rows,setRows]=useState<Page<ImportRow>|null>(null),[page,setPage]=useState(0)
 const[reconciliation,setReconciliation]=useState<Reconciliation|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState('')
 useEffect(()=>{if(currentUser?.roles.includes('ORG_ADMIN'))void loadReconciliation()},[currentUser?.id])
 useEffect(()=>{if(batch)void loadRows(batch.id,page)},[batch?.id,page])
 async function loadRows(id:string,p:number){try{setRows(await onboardingApi.rows(id,p))}catch(e){failure(e)}}
 async function loadReconciliation(){try{setReconciliation(await onboardingApi.reconciliation())}catch{/* Login/authorization lifecycle may not be ready on first paint. */}}
 function failure(e:unknown){setError(e instanceof ApiClientError?e.message:'İşlem tamamlanamadı.')}
 async function upload(){if(!file)return;setBusy(true);setError('');try{const value=await onboardingApi.upload(type,date,file);setBatch(value);setPage(0)}catch(e){failure(e)}finally{setBusy(false)}}
 async function decide(row:ImportRow,decision:ImportDecision){if(!batch)return;setBusy(true);setError('');try{setBatch(await onboardingApi.decide(batch.id,row.id,decision));await loadRows(batch.id,page)}catch(e){failure(e)}finally{setBusy(false)}}
 async function confirm(){if(!batch)return;setBusy(true);setError('');try{const value=await onboardingApi.confirm(batch.id);setBatch(value);await loadRows(batch.id,page);await loadReconciliation()}catch(e){failure(e);setBatch(await onboardingApi.batch(batch.id))}finally{setBusy(false)}}
 async function template(){try{const blob=await onboardingApi.template(type),url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download=`hal-erp-${type.toLowerCase()}.csv`;a.click();URL.revokeObjectURL(url)}catch(e){failure(e)}}
 if(!currentUser?.roles.includes('ORG_ADMIN'))return <Navigate to="/app" replace/>
 return <div className="feature-page"><div className="page-heading"><div><p className="eyebrow">Pilot kurulumu</p><h1>Onboarding ve Veri Aktarımı</h1><p>Dosya önce doğrulanır. Onay vermeden hiçbir iş kaydı oluşmaz.</p></div></div>
  <section className="panel"><div className="form-grid"><label>Aktarım türü<select value={type} disabled={busy} onChange={e=>{setType(e.target.value as ImportType);setBatch(null);setRows(null)}}>{Object.entries(labels).map(([k,v])=><option key={k} value={k}>{v}</option>)}</select></label>
  {opening(type)&&<label>Geçiş tarihi<input type="date" required value={date} onChange={e=>setDate(e.target.value)}/></label>}
  <label>UTF-8 CSV<input type="file" accept=".csv,text/csv" onChange={e=>setFile(e.target.files?.[0]??null)}/></label></div>
  <div className="toolbar-actions"><button className="secondary-button" type="button" onClick={()=>void template()}>Şablonu indir</button><button className="primary-button" disabled={busy||!file||(opening(type)&&!date)} type="button" onClick={()=>void upload()}>Yükle ve önizle</button></div></section>
  {error&&<p className="error-banner" role="alert">{error}</p>}
  {batch&&<section className="panel"><h2>Doğrulama özeti</h2><p><strong>{batch.originalFilename}</strong> · {labels[batch.importType]} · Durum: {batch.status}</p><div className="metric-grid"><Metric label="Toplam" value={batch.totalRowCount}/><Metric label="Geçerli / çözüldü" value={batch.validRowCount}/><Metric label="Hatalı / karar bekliyor" value={batch.invalidRowCount}/><Metric label="Aktarıldı" value={batch.importedRowCount}/></div>
   {batch.failureMessage&&<p className="error-banner">{batch.failureMessage}</p>}
   {rows&&<><div className="table-wrap"><table><thead><tr><th>Satır</th><th>Sonuç</th><th>Normalize değerler</th><th>Açıklama / karar</th></tr></thead><tbody>{rows.content.map(row=><tr key={row.id}><td>{row.rowNumber}</td><td>{row.result}</td><td>{Object.entries(row.normalizedData).map(([k,v])=><div key={k}><small>{k}</small>: {v||'—'}</div>)}</td><td>{row.message&&<div>{row.message}</div>}{(row.result==='DUPLICATE'||(row.result==='MATCHED_EXISTING'&&!row.decision))&&<div className="toolbar-actions">{row.matchedEntityId&&<button type="button" onClick={()=>void decide(row,'MATCH_EXISTING')}>Mevcutla eşleştir</button>}<button type="button" onClick={()=>void decide(row,'SKIP')}>Atla</button>{canCreate(batch.importType,row)&&<button type="button" onClick={()=>void decide(row,'CREATE_NEW')}>Yeni oluştur</button>}</div>}</td></tr>)}</tbody></table></div>
   <div className="toolbar-actions"><button disabled={rows.first} onClick={()=>setPage(p=>p-1)}>Önceki</button><span>Sayfa {rows.page+1} / {Math.max(rows.totalPages,1)}</span><button disabled={rows.last} onClick={()=>setPage(p=>p+1)}>Sonraki</button></div></>}
   <div className="toolbar-actions"><button className="primary-button" disabled={busy||batch.status!=='READY'} onClick={()=>void confirm()}>Onayla ve aktar</button>{!['IMPORTING','COMPLETED','CANCELLED'].includes(batch.status)&&<button className="secondary-button" disabled={busy} onClick={async()=>setBatch(await onboardingApi.cancel(batch.id))}>İptal et</button>}</div></section>}
  {reconciliation&&<section className="panel"><h2>Mutabakat</h2><p>Müşteri açılış toplamı: <strong>{reconciliation.customerOpeningBalanceTotal}</strong> · Üretici açılış toplamı: <strong>{reconciliation.producerOpeningBalanceTotal}</strong></p>{reconciliation.openingInventory.map(x=><p key={x.unit}>{x.unit}: toplam {x.totalQuantity}, maliyeti bilinen {x.knownCostQuantity}, bilinmeyen {x.unknownCostQuantity}</p>)}<p>{reconciliation.treasuryNote}</p></section>}
 </div>
}
function Metric({label,value}:{label:string;value:number}){return <div className="metric-card"><span>{label}</span><strong>{value}</strong></div>}
function canCreate(type:ImportType,row:ImportRow):boolean{return (type==='CUSTOMER'||type==='PRODUCER')&&!row.normalizedData.national_id&&!row.normalizedData.tax_number}
