import {useEffect,useState} from 'react'
import {Navigate} from 'react-router-dom'
import {useAuth} from '../../auth/AuthContext'
import {ApiClientError} from '../../api/client'
import {ConfirmDialog} from '../../shared/ConfirmDialog'
import {onboardingApi} from './api'
import type {ImportBatch,ImportDecision,ImportRow,ImportType,Page,Reconciliation} from './types'

const labels:Record<ImportType,string>={CUSTOMER:'Müşteriler',PRODUCER:'Üreticiler',PRODUCT:'Ürünler',CUSTOMER_OPENING_BALANCE:'Müşteri açılış bakiyeleri',PRODUCER_OPENING_BALANCE:'Üretici açılış bakiyeleri',OPENING_INVENTORY:'Açılış stoku'}
const statusLabels:Record<string,string>={UPLOADED:'Yüklendi',VALIDATED:'Doğrulandı',READY:'Aktarıma hazır',IMPORTING:'Aktarılıyor',COMPLETED:'Tamamlandı',FAILED:'Başarısız',CANCELLED:'İptal edildi'}
const resultLabels:Record<string,string>={VALID:'Geçerli',INVALID:'Hatalı',DUPLICATE:'Karar bekliyor',MATCHED_EXISTING:'Mevcut kayıt bulundu',IMPORTED:'Aktarıldı',SKIPPED:'Atlandı',FAILED:'Başarısız'}
const fieldLabels:Record<string,string>={code:'Kod',name:'Ad / unvan',customer_type:'Müşteri türü',producer_type:'Müstahsil türü',national_id:'TCKN',tax_number:'VKN',tax_office:'Vergi dairesi',phone:'Telefon',email:'E-posta',city:'Şehir',district:'İlçe',address:'Adres',category:'Kategori',variety:'Çeşit',grade:'Kalite / sınıf',default_unit:'Varsayılan birim',party_code:'Cari kodu',amount:'Tutar',product_code:'Ürün kodu',branch_code:'Şube kodu',quantity:'Miktar',unit:'Birim',unit_cost:'Birim maliyet',reason:'Açıklama'}
const opening=(type:ImportType)=>type.includes('OPENING')

export function OnboardingPage():React.JSX.Element{
 const{currentUser}=useAuth()
 const[type,setType]=useState<ImportType>('CUSTOMER'),[date,setDate]=useState(''),[file,setFile]=useState<File|null>(null)
 const[batch,setBatch]=useState<ImportBatch|null>(null),[rows,setRows]=useState<Page<ImportRow>|null>(null),[page,setPage]=useState(0)
 const[reconciliation,setReconciliation]=useState<Reconciliation|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState(''),[confirming,setConfirming]=useState(false)
 useEffect(()=>{if(currentUser?.roles.includes('ORG_ADMIN'))void loadReconciliation()},[currentUser?.id])
 useEffect(()=>{if(batch)void loadRows(batch.id,page)},[batch?.id,page])
 async function loadRows(id:string,p:number){try{setRows(await onboardingApi.rows(id,p))}catch(e){failure(e)}}
 async function loadReconciliation(){try{setReconciliation(await onboardingApi.reconciliation())}catch{/* Login/authorization lifecycle may not be ready on first paint. */}}
 function failure(e:unknown){setError(e instanceof ApiClientError&&e.details.message!=='İşlem tamamlanamadı.'?e.details.message:'Veri aktarımı işlemi tamamlanamadı. Bağlantınızı kontrol edip tekrar deneyin.')}
 async function upload(){if(!file)return;setBusy(true);setError('');try{const value=await onboardingApi.upload(type,date,file);setBatch(value);setPage(0)}catch(e){failure(e)}finally{setBusy(false)}}
 async function decide(row:ImportRow,decision:ImportDecision){if(!batch)return;setBusy(true);setError('');try{setBatch(await onboardingApi.decide(batch.id,row.id,decision));await loadRows(batch.id,page)}catch(e){failure(e)}finally{setBusy(false)}}
 async function confirm(){if(!batch)return;setBusy(true);setError('');try{const value=await onboardingApi.confirm(batch.id);setBatch(value);setConfirming(false);await loadRows(batch.id,page);await loadReconciliation()}catch(e){failure(e);setConfirming(false);try{setBatch(await onboardingApi.batch(batch.id))}catch{/* Birincil hata kullanıcıya gösteriliyor. */}}finally{setBusy(false)}}
 async function cancel(){if(!batch)return;setBusy(true);setError('');try{setBatch(await onboardingApi.cancel(batch.id))}catch(e){failure(e)}finally{setBusy(false)}}
 async function template(){try{const blob=await onboardingApi.template(type),url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download=`hal-erp-${type.toLowerCase()}.csv`;a.click();URL.revokeObjectURL(url)}catch(e){failure(e)}}
 if(!currentUser?.roles.includes('ORG_ADMIN'))return <Navigate to="/app" replace/>
 return <div className="feature-page"><div className="page-heading"><div><p className="eyebrow">Pilot Kurulumu</p><h1>Onboarding ve Veri Aktarımı</h1><p>Şablonu indirin, UTF-8 ve noktalı virgülle ayrılmış CSV dosyasını yükleyin. Açık onay vermeden hiçbir iş kaydı oluşmaz.</p></div></div>
  <section className="panel"><div className="form-grid"><label>Aktarım türü<select value={type} disabled={busy} onChange={e=>{setType(e.target.value as ImportType);setBatch(null);setRows(null)}}>{Object.entries(labels).map(([k,v])=><option key={k} value={k}>{v}</option>)}</select></label>
  {opening(type)&&<label>HAL ERP geçiş tarihi<input type="date" required value={date} onChange={e=>setDate(e.target.value)}/></label>}
  <label>CSV dosyası (UTF-8, en fazla 2 MB)<input type="file" accept=".csv,text/csv" onChange={e=>setFile(e.target.files?.[0]??null)}/></label></div>
  <div className="toolbar-actions"><button className="secondary-button" type="button" onClick={()=>void template()}>CSV Şablonunu İndir</button><button className="primary-button" disabled={busy||!file||(opening(type)&&!date)} type="button" onClick={()=>void upload()}>Doğrula ve Önizle</button></div></section>
  {error&&<p className="error-banner" role="alert">{error}</p>}
  {batch&&<section className="panel"><h2>Doğrulama Özeti</h2><p><strong>{batch.originalFilename}</strong> · {labels[batch.importType]} · Durum: <strong>{statusLabels[batch.status]??batch.status}</strong></p><p>Hatalı veya karar bekleyen satırları inceleyin. Aktarım yalnız tüm zorunlu kararlar tamamlandığında onaylanabilir.</p><div className="metric-grid"><Metric label="Toplam satır" value={batch.totalRowCount}/><Metric label="Geçerli / kararı verilmiş" value={batch.validRowCount}/><Metric label="Hatalı / karar bekliyor" value={batch.invalidRowCount}/><Metric label="Aktarıldı" value={batch.importedRowCount}/></div>
   {batch.failureMessage&&<p className="error-banner">{batch.failureMessage}</p>}
   {rows&&<><div className="table-wrap"><table><thead><tr><th>CSV satırı</th><th>Sonuç</th><th>Doğrulanmış değerler</th><th>Açıklama / karar</th></tr></thead><tbody>{rows.content.map(row=><tr key={row.id}><td>{row.rowNumber}</td><td>{resultLabels[row.result]??row.result}</td><td>{Object.entries(row.normalizedData).map(([k,v])=><div key={k}><small>{fieldLabels[k]??k}</small>: {v||'—'}</div>)}</td><td>{row.message&&<div>{row.message}</div>}{(row.result==='DUPLICATE'||(row.result==='MATCHED_EXISTING'&&!row.decision))&&<div className="toolbar-actions">{row.matchedEntityId&&<button disabled={busy} type="button" onClick={()=>void decide(row,'MATCH_EXISTING')}>Bulunan Kayıtla Eşleştir</button>}<button disabled={busy} type="button" onClick={()=>void decide(row,'SKIP')}>Bu Satırı Atla</button>{canCreate(batch.importType,row)&&<button disabled={busy} type="button" onClick={()=>void decide(row,'CREATE_NEW')}>Ayrı Yeni Kayıt Oluştur</button>}</div>}</td></tr>)}</tbody></table></div>
   <div className="pagination-bar"><button disabled={rows.first} onClick={()=>setPage(p=>p-1)}>Önceki</button><span>Sayfa {rows.page+1} / {Math.max(rows.totalPages,1)}</span><button disabled={rows.last} onClick={()=>setPage(p=>p+1)}>Sonraki</button></div></>}
   {batch.status==='COMPLETED'&&<div className="success-message" role="status">Aktarım tamamlandı. {batch.importedRowCount} satır aktarıldı, {batch.skippedRowCount} satır atlandı. Mutabakat özetini kontrol edin.</div>}
   <div className="toolbar-actions"><button className="primary-button" disabled={busy||batch.status!=='READY'} onClick={()=>setConfirming(true)}>Aktarımı Onayla</button>{!['IMPORTING','COMPLETED','CANCELLED'].includes(batch.status)&&<button className="secondary-button" disabled={busy} onClick={()=>void cancel()}>Aktarımı İptal Et</button>}</div></section>}
  {reconciliation&&<section className="panel"><h2>Aktarım Mutabakatı</h2><p>Müşteri açılış bakiyesi toplamı: <strong>{reconciliation.customerOpeningBalanceTotal}</strong> · Müstahsil açılış bakiyesi toplamı: <strong>{reconciliation.producerOpeningBalanceTotal}</strong></p>{reconciliation.openingInventory.map(x=><p key={x.unit}>{x.unit}: toplam {x.totalQuantity}, maliyeti bilinen {x.knownCostQuantity}, maliyeti bilinmeyen {x.unknownCostQuantity}</p>)}<p>{reconciliation.treasuryNote}</p></section>}
  {confirming&&batch&&<ConfirmDialog title="Aktarım başlatılsın mı?" confirmLabel="Onayla ve Aktar" busy={busy} onClose={()=>setConfirming(false)} onConfirm={()=>void confirm()}><p><strong>{labels[batch.importType]}</strong> için {batch.validRowCount} doğrulanmış satır uygulama kayıtlarına aktarılacak.</p><p>Önizleme artık iş verisine dönüşecektir. Hatalı veya karar bekleyen satır bulunmadığını doğrulayın.</p></ConfirmDialog>}
 </div>
}
function Metric({label,value}:{label:string;value:number}){return <div className="metric-card"><span>{label}</span><strong>{value}</strong></div>}
function canCreate(type:ImportType,row:ImportRow):boolean{return (type==='CUSTOMER'||type==='PRODUCER')&&!row.normalizedData.national_id&&!row.normalizedData.tax_number}
