import { RefreshButton } from '../../shared/RefreshButton'
import { useCallback,useEffect,useMemo,useRef,useState } from 'react'
import { Link } from 'react-router-dom'
import { InfoTip } from '../../shared/InfoTip'
import { useRememberedState } from '../../shared/rememberedState'
import { usePopover } from '../../shared/usePopover'
import { apiBlob,apiRequest,ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { definitionsApi } from '../definitions/api'
import { treasuryApi } from '../treasury/api'
import { formatMoney } from '../../shared/format'
import { EmptyState } from '../../shared/EmptyState'
import { useShortcutActions } from '../../shortcuts/KeyboardShortcutsContext'
import { ProfitabilityChart } from './components/ProfitabilityChart'
import { ReportSummaryStrip } from './components/ReportSummaryStrip'
import type { ReportKind } from './presentation'

type Role='ORG_ADMIN'|'MANAGER'|'SALES'|'RECEIVING'|'CASHIER'
type OptionSource='branch'|'customer'|'producer'|'product'|'treasury'
type Filter={key:string;label:string;type:'date'|'text'|'select'|'checkbox';source?:OptionSource;options?:[string,string][];defaultValue?:string;placeholder?:string}
interface Page{content:Record<string,unknown>[];number:number;size:number;totalElements:number;totalPages:number;first:boolean;last:boolean;summary:Record<string,unknown>}
interface Config{title:string;note:string;columns:[string,string][];roles:Role[];filters:Filter[]}
const dateFilters:Filter[]=[{key:'from',label:'Başlangıç',type:'date'},{key:'to',label:'Bitiş',type:'date'},{key:'branchId',label:'Şube',type:'select',source:'branch'}]
const search=(label:string):Filter=>({key:'search',label,type:'text',placeholder:`${label} ara`})
const entity=(key:string,label:string,source:OptionSource):Filter=>({key,label,type:'select',source})
const statuses:[string,string][]=[['DRAFT','Taslak'],['COMPLETED','Tamamlandı'],['CANCELLED','İptal']]
const receiptStatuses:[string,string][]=[...statuses,['REVERSED','Ters Kayıt']]
const transactionStatuses:[string,string][]=[['COMPLETED','Tamamlandı'],['CANCELLED','İptal']]
const paymentMethods:[string,string][]=[['CASH','Nakit'],['BANK_TRANSFER','Havale / EFT'],['CREDIT_CARD','Kredi Kartı'],['OTHER','Diğer']]
const riskStatuses:[string,string][]=[['NORMAL','Normal'],['WARNING','Uyarı'],['BLOCKED','Bloke']]
const completeness:[string,string][]=[['true','Maliyet Tam'],['false','Maliyet Eksik']]
const configs:Record<ReportKind,Config>={
 sales:cfg('Satış Detay Raporu','Taslak, tamamlanan ve iptal satışlar durumlarıyla gösterilir.','ORG_ADMIN,MANAGER,SALES',[...dateFilters,{key:'status',label:'Durum',type:'select',options:statuses},entity('customerId','Müşteri','customer'),{key:'saleNumber',label:'Satış No',type:'text'},entity('productId','Ürün','product')],'saleNumber:Satış No,saleDate:Tarih,branchCode:Şube,customerName:Müşteri,status:Durum,itemCount:Kalem,subtotal:Ara Toplam,chargeTotal:Düzeltme,totalAmount:Toplam'),
 'product-sales':cfg('Ürün Satışları','Satış seviyesindeki ticari ek/kesintiler ürünlere dağıtılmaz.','ORG_ADMIN,MANAGER,SALES',[...dateFilters,entity('productId','Ürün','product'),search('Ürün'),entity('customerId','Müşteri','customer')],'productCode:Kod,productName:Ürün,unit:Birim,grossQuantitySold:Satılan,returnedQuantity:İade,netQuantitySold:Net,lineRevenue:Satır Geliri'),
 'customer-sales':cfg('Müşteri Satışları','Tamamlanan satışların müşteri özeti.','ORG_ADMIN,MANAGER,SALES',[...dateFilters,entity('customerId','Müşteri','customer'),search('Müşteri')],'customerName:Müşteri,completedSaleCount:Satış,subtotal:Ara Toplam,chargeTotal:Düzeltme,totalAmount:Toplam'),
 'goods-receipts':cfg('Mal Kabul Detay Raporu','Mal kabul durumu ve kesinleşmiş tutarları.','ORG_ADMIN,MANAGER,RECEIVING',[...dateFilters,{key:'status',label:'Durum',type:'select',options:receiptStatuses},entity('producerId','Müstahsil','producer'),{key:'receiptNumber',label:'Mal Kabul No',type:'text'},entity('productId','Ürün','product')],'receiptNumber:No,receiptDate:Tarih,branchCode:Şube,producerName:Müstahsil,status:Durum,itemCount:Kalem,purchaseSubtotal:Alım,chargeTotal:Düzeltme,producerPayableAmount:Borç'),
 'producer-purchases':cfg('Müstahsil Alımları','Tamamlanan alımların müstahsil özeti.','ORG_ADMIN,MANAGER,RECEIVING',[...dateFilters,entity('producerId','Müstahsil','producer'),search('Müstahsil')],'producerName:Müstahsil,completedReceiptCount:Mal Kabul,purchaseSubtotal:Alım,chargeTotal:Düzeltme,producerPayableAmount:Borç'),
 'customer-collections':cfg('Müşteri Tahsilatları','Tahsilat kaydı esastır; kasa hareketi aynı tahsilatın bakiyeye yansımasıdır.','ORG_ADMIN,MANAGER,CASHIER',[...dateFilters,entity('customerId','Müşteri','customer'),search('Müşteri / tahsilat no / dış referans'),{key:'paymentMethod',label:'Ödeme Yöntemi',type:'select',options:paymentMethods},entity('treasuryAccountId','Kasa / Hesap','treasury'),{key:'status',label:'Durum',type:'select',options:transactionStatuses}],'businessNumber:Tahsilat No,transactionDate:Tarih,customerName:Müşteri,branchCode:Şube,amount:Tutar,paymentMethod:Yöntem,treasuryAccountCode:Kasa / Hesap,status:Durum,referenceNumber:Dış Belge / Banka Referansı'),
 'producer-payments':cfg('Müstahsil Ödemeleri','Ödeme kaydı esastır; kasa hareketi aynı ödemenin bakiyeye yansımasıdır.','ORG_ADMIN,MANAGER,CASHIER',[...dateFilters,entity('producerId','Müstahsil','producer'),search('Müstahsil / ödeme no / dış referans'),{key:'paymentMethod',label:'Ödeme Yöntemi',type:'select',options:paymentMethods},entity('treasuryAccountId','Kasa / Hesap','treasury'),{key:'status',label:'Durum',type:'select',options:transactionStatuses}],'businessNumber:Ödeme No,transactionDate:Tarih,producerName:Müstahsil,branchCode:Şube,amount:Tutar,paymentMethod:Yöntem,treasuryAccountCode:Kasa / Hesap,status:Durum,referenceNumber:Dış Belge / Banka Referansı'),
 'customer-receivables':cfg('Müşteri Alacakları','Bakiye finansal hareket defterinden hesaplanır.','ORG_ADMIN,MANAGER,SALES,CASHIER',[search('Müşteri'),{key:'positiveOnly',label:'Yalnız Pozitif Bakiye',type:'checkbox',defaultValue:'true'}],'customerName:Müşteri,active:Aktif,balance:Cari Bakiye'),
 'producer-payables':cfg('Müstahsil Borçları','Bakiye finansal hareket defterinden hesaplanır.','ORG_ADMIN,MANAGER,CASHIER',[search('Müstahsil'),{key:'positiveOnly',label:'Yalnız Pozitif Bakiye',type:'checkbox',defaultValue:'true'}],'producerName:Müstahsil,active:Aktif,balance:Cari Bakiye'),
 'customer-risk':cfg('Cari Risk / Kara Liste','Risk durumu cari bakiyeyi değiştirmez.','ORG_ADMIN,MANAGER,SALES,CASHIER',[search('Müşteri'),{key:'configuredStatus',label:'Tanımlı Risk',type:'select',options:riskStatuses},{key:'effectiveStatus',label:'Etkin Risk',type:'select',options:riskStatuses}],'customerName:Müşteri,configuredStatus:Tanımlı Risk,effectiveStatus:Etkin Risk,validFrom:Başlangıç,validTo:Bitiş,expired:Süresi Doldu,receivableBalance:Cari Bakiye,reason:Sebep'),
 'profitability/sales':cfg('Satış Kârlılığı','Gelir tamamlanmış satış toplamıdır. Doğrulanamayan stok maliyeti varsa kâr ve marj gösterilmez.','ORG_ADMIN,MANAGER',[...dateFilters,entity('customerId','Müşteri','customer'),{key:'saleNumber',label:'Satış No',type:'text'},entity('productId','Ürün','product'),{key:'costComplete',label:'Maliyet Durumu',type:'select',options:completeness}],'saleNumber:Satış No,saleDate:Tarih,branchCode:Şube,customerName:Müşteri,revenue:Gelir,knownCost:Bilinen Maliyet,costComplete:Maliyet Durumu,incompleteCostQuantity:Eksik Maliyet Miktarı,grossProfit:Brüt Kâr,marginPercent:Marj %'),
 'profitability/products':cfg('Ürün Kârlılığı','Satış seviyesindeki ticari ek/kesintiler ürünlere dağıtılmadığı için ürün kârlılığı satır geliri üzerinden hesaplanır.','ORG_ADMIN,MANAGER',[...dateFilters,entity('productId','Ürün','product'),search('Ürün'),entity('customerId','Müşteri','customer')],'productCode:Kod,productName:Ürün,unit:Birim,quantitySold:Satılan Miktar,lineRevenue:Satır Geliri,knownCost:Bilinen Maliyet,costComplete:Maliyet Durumu,incompleteCostQuantity:Eksik Maliyet Miktarı,grossProfit:Brüt Kâr,marginPercent:Marj %'),
 'profitability/customers':cfg('Müşteri Kârlılığı','Müşteri geliri tamamlanmış satış toplamlarını; maliyet ise doğrulanabilir FIFO lot maliyetini kullanır.','ORG_ADMIN,MANAGER',[...dateFilters,entity('customerId','Müşteri','customer'),search('Müşteri')],'customerName:Müşteri,completedSaleCount:Satış,revenue:Gelir,knownCost:Bilinen Maliyet,completeCostSaleCount:Maliyeti Tam Satış,incompleteCostSaleCount:Maliyeti Eksik Satış,costComplete:Maliyet Durumu,incompleteCostQuantity:Eksik Maliyet Miktarı,grossProfit:Brüt Kâr,marginPercent:Marj %')}
function cfg(title:string,note:string,roles:string,filters:Filter[],columns:string):Config{return{title,note,roles:roles.split(',') as Role[],filters,columns:columns.split(',').map(value=>value.split(':') as[string,string])}}
const isoDate=(date:Date):string=>{const offset=date.getTimezoneOffset()*60_000;return new Date(date.getTime()-offset).toISOString().slice(0,10)}
type Preset='today'|'week'|'month'|'lastMonth'
const presets:{key:Preset;label:string}[]=[{key:'today',label:'Bugün'},{key:'week',label:'Bu hafta'},{key:'month',label:'Bu ay'},{key:'lastMonth',label:'Geçen ay'}]
function presetRange(key:Preset,now=new Date()):{from:string;to:string}{
 const today=isoDate(now)
 if(key==='today')return{from:today,to:today}
 if(key==='month')return{from:isoDate(new Date(now.getFullYear(),now.getMonth(),1)),to:today}
 if(key==='lastMonth')return{from:isoDate(new Date(now.getFullYear(),now.getMonth()-1,1)),to:isoDate(new Date(now.getFullYear(),now.getMonth(),0))}
 const monday=new Date(now);monday.setDate(now.getDate()-((now.getDay()+6)%7));return{from:isoDate(monday),to:today}
}
/** Reports with a date range open on the current month instead of loading every record ever entered. */
function initial(config:Config,branchId?:string){
 const values:Record<string,string>=Object.fromEntries(config.filters.map(filter=>[filter.key,filter.defaultValue??(filter.key==='branchId'?branchId??'':'')]))
 if(config.filters.some(filter=>filter.key==='from')){const range=presetRange('month');values.from=range.from;values.to=range.to}
 return values
}

export function ReportTablePage({kind}:{kind:ReportKind}):React.JSX.Element{
 const config=configs[kind],{currentUser,selectedBranch}=useAuth(),searchRef=useRef<HTMLInputElement>(null),filterPopover=usePopover()
 const defaults=useMemo(()=>initial(config,selectedBranch?.id),[config,selectedBranch?.id])
 const[filters,setFilters]=useRememberedState<Record<string,string>>(`report.${kind}.filters`,defaults)
 const[page,setPage]=useState(0),[data,setData]=useState<Page|null>(null),[loading,setLoading]=useState(false),[error,setError]=useState<string|null>(null),[options,setOptions]=useState<Partial<Record<OptionSource,[string,string][]>>>({})
 const[searchText,setSearchText]=useState(filters.search??'')
 const allowed=config.roles.some(role=>currentUser?.roles.includes(role))
 const hasDates=config.filters.some(filter=>filter.key==='from')
 const hasSearch=config.filters.some(filter=>filter.key==='search')
 const panelFilters=config.filters.filter(filter=>filter.key!=='search'&&filter.key!=='from'&&filter.key!=='to')
 useEffect(()=>{if(!currentUser||!allowed)return;const sources=new Set(config.filters.map(filter=>filter.source).filter(Boolean));const tasks:Promise<void>[]=[]
  setOptions(previous=>({...previous,branch:currentUser.accessibleBranches.map(branch=>[branch.id,`${branch.code} — ${branch.name}`])}))
  if(sources.has('customer'))tasks.push(definitionsApi.listCustomers(currentUser.organizationId).then(rows=>setOptions(previous=>({...previous,customer:rows.map(row=>[row.id,row.name])}))))
  if(sources.has('producer'))tasks.push(definitionsApi.listProducers(currentUser.organizationId).then(rows=>setOptions(previous=>({...previous,producer:rows.map(row=>[row.id,row.name])}))))
  if(sources.has('product'))tasks.push(definitionsApi.listProducts(currentUser.organizationId).then(rows=>setOptions(previous=>({...previous,product:rows.map(row=>[row.id,`${row.code} — ${row.name}`])}))))
  if(sources.has('treasury'))tasks.push(treasuryApi.list({branchId:filters.branchId??selectedBranch?.id??'',accountType:'',active:'true'}).then(rows=>setOptions(previous=>({...previous,treasury:rows.map(row=>[row.id,`${row.code} — ${row.name}`])}))))
  void Promise.all(tasks).catch(()=>setError('Filtre seçenekleri yüklenemedi.'))
 },[allowed,config.filters,currentUser,selectedBranch?.id,filters.branchId])
 const query=useCallback((number=page)=>{const parameters=new URLSearchParams({page:String(number),size:'25'});Object.entries(filters).forEach(([key,value])=>{if(value!=='')parameters.set(key,value)});return parameters},[page,filters])
 const load=useCallback(async()=>{if(!allowed)return;setLoading(true);setError(null);try{setData(await apiRequest<Page>(`/api/reports/${kind}?${query()}`))}catch(e){setError(e instanceof ApiClientError&&e.details.message!=='İşlem tamamlanamadı.'?e.details.message:'Rapor yüklenemedi. Lütfen tekrar deneyin.')}finally{setLoading(false)}},[allowed,kind,query])
 useEffect(()=>{void load()},[load]);useShortcutActions({refresh:()=>void load(),focusSearch:()=>searchRef.current?.focus()})
 // Typing waits a moment before it becomes a request; every other filter applies at once.
 useEffect(()=>{if(searchText===(filters.search??''))return;const timer=window.setTimeout(()=>{setFilters(previous=>({...previous,search:searchText}));setPage(0)},350);return()=>window.clearTimeout(timer)},[searchText,filters.search,setFilters])
 function change(patch:Record<string,string>){setPage(0);setFilters(previous=>({...previous,...patch}))}
 function reset(){setPage(0);setSearchText('');setFilters(defaults)}
 async function exportCsv(){try{const parameters=query(0);parameters.delete('page');parameters.delete('size');const blob=await apiBlob(`/api/reports/${kind}/export?${parameters}`),url=URL.createObjectURL(blob),link=document.createElement('a');link.href=url;link.download=`${kind.replace('/','-')}-raporu.csv`;link.click();URL.revokeObjectURL(url)}catch(e){setError(e instanceof ApiClientError?e.details.message:'Rapor dışa aktarılamadı.')}}
 if(!allowed)return <div className="page-error">Bu rapora erişim yetkiniz bulunmuyor.</div>

 const activePreset=hasDates?presets.find(preset=>{const range=presetRange(preset.key);return filters.from===range.from&&filters.to===range.to})?.key:undefined
 const customRange=hasDates&&!activePreset&&(filters.from||filters.to)
 const changed=(filter:Filter)=>(filters[filter.key]??'')!==(defaults[filter.key]??'')
 const activeFilters=panelFilters.filter(changed)
 const panelCount=activeFilters.length+(customRange?1:0)
 const anyChange=panelCount>0||(hasSearch&&(filters.search??'')!=='')||(hasDates&&!!activePreset&&activePreset!=='month')
 function labelFor(filter:Filter){const value=filters[filter.key]??'';if(filter.type==='checkbox')return value==='true'?filter.label:`${filter.label}: hayır`;const list=filter.source?options[filter.source]:filter.options;return `${filter.label}: ${list?.find(([id])=>id===value)?.[1]??value}`}
 function dateLabel(){const format=(value:string)=>value?value.split('-').reverse().join('.'):'…';return `${format(filters.from??'')} – ${format(filters.to??'')}`}

 return <div className="feature-page report-page">
 <nav className="report-crumb" aria-label="Konum"><Link to="/app/reports">Rapor Merkezi</Link><span aria-hidden="true"> › </span><span>{config.title}</span></nav>
 <header className="page-header"><div className="title-row"><h1>{config.title}<InfoTip align="start" text={config.note}/></h1><RefreshButton onClick={()=>void load()} loading={loading} /></div><div className="toolbar-actions"><button type="button" className="refresh-button" aria-label="Yazdır" title="Yazdır" onClick={()=>window.print()}><svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M7 9V3h10v6"/><rect x="3" y="9" width="18" height="8" rx="2"/><path d="M7 14h10v7H7z"/></svg></button><button type="button" className="secondary-button export-button" onClick={()=>void exportCsv()}>Dışa aktar (CSV)</button></div></header>

 <div className="list-filters report-filters">
  {hasSearch&&<label className="receipt-search"><span className="sr-only">Ara</span><input ref={searchRef} type="search" value={searchText} maxLength={100} placeholder={config.filters.find(filter=>filter.key==='search')?.placeholder??'Ara'} onChange={event=>setSearchText(event.target.value)}/></label>}
  {hasDates&&presets.map(preset=><button key={preset.key} type="button" className={`filter-chip${activePreset===preset.key?' on':''}`} aria-pressed={activePreset===preset.key} onClick={()=>change(presetRange(preset.key))}>{preset.label}</button>)}
  {(hasDates||panelFilters.length>0)&&<div className="topbar-menu" ref={filterPopover.ref}>
   <button type="button" className={`filter-button${panelCount>0?' active':''}`} aria-haspopup="dialog" aria-expanded={filterPopover.open} aria-controls="report-filter-panel" onClick={()=>filterPopover.setOpen(value=>!value)}>
    <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M4 5h16l-6 8v5l-4 2v-7L4 5Z"/></svg>Filtre{panelCount>0&&<span className="filter-count" aria-label={`${panelCount} filtre etkin`}>{panelCount}</span>}
   </button>
   {filterPopover.open&&<div className="menu-panel filter-panel report-filter-panel-v2" id="report-filter-panel" role="dialog" aria-label="Filtreler">
    {hasDates&&<><p className="menu-caption">Tarih aralığı</p><div className="filter-date-row"><label>Başlangıç<input type="date" value={filters.from??''} max={filters.to||undefined} onChange={event=>change({from:event.target.value})}/></label><label>Bitiş<input type="date" value={filters.to??''} min={filters.from||undefined} onChange={event=>change({to:event.target.value})}/></label></div></>}
    {panelFilters.map(filter=><FilterControl key={filter.key} filter={filter} value={filters[filter.key]??''} options={filter.source?options[filter.source]:filter.options} onChange={value=>change({[filter.key]:value})}/>)}
    <div className="filter-panel-footer"><button type="button" className="link-button" disabled={!anyChange} onClick={reset}>Filtreleri temizle</button><button type="button" className="secondary-button" onClick={()=>filterPopover.setOpen(false)}>Tamam</button></div>
   </div>}
  </div>}
  {anyChange&&<button type="button" className="link-button" onClick={reset}>Tümünü temizle</button>}
 </div>
 {(customRange||activeFilters.length>0)&&<div className="active-filters" aria-label="Etkin filtreler">
  {customRange&&<span className="active-chip">{dateLabel()}<button type="button" aria-label="Tarih filtresini kaldır" onClick={()=>change({from:defaults.from??'',to:defaults.to??''})}>×</button></span>}
  {activeFilters.map(filter=><span className="active-chip" key={filter.key}>{labelFor(filter)}<button type="button" aria-label={`${filter.label} filtresini kaldır`} onClick={()=>change({[filter.key]:defaults[filter.key]??''})}>×</button></span>)}
 </div>}

 {error&&<div className="page-error"><span>{error}</span> <button className="secondary-button" onClick={()=>void load()}>Tekrar Dene</button></div>}{kind.startsWith('profitability/')&&data?.content.some(row=>row.costComplete===false)&&<div className="page-warning">Bazı satışların doğrulanabilir alış maliyeti bulunmadığı için ilgili toplam kâr ve marj gösterilemez. Bilinen maliyet ve eksik maliyet miktarı ayrıntıda korunur.</div>}{data&&<ReportSummaryStrip kind={kind} summary={data.summary}/>}
 {kind==='profitability/sales'&&data&&<ProfitabilityChart summary={data.summary}/>}
 <section className="table-card table-scroll report-table-container">{loading&&!data?<div className="loading-state">Rapor yükleniyor…</div>:!data?.content.length?<EmptyState title="Filtrelerle eşleşen kayıt bulunamadı" description="Tarih aralığını veya diğer filtreleri değiştirebilirsiniz." action={anyChange?<button type="button" className="secondary-button" onClick={reset}>Filtreleri temizle</button>:undefined}/>:<table className="data-table"><thead><tr>{config.columns.map(([key,label])=><th className={numeric(key)?'numeric-cell':undefined} key={label}>{label}</th>)}</tr></thead><tbody>{data.content.map((row,index)=><tr key={String(row.saleId??row.receiptId??row.collectionId??row.paymentId??row.customerId??row.producerId??row.productId??index)}>{config.columns.map(([key])=><td className={numeric(key)?'numeric-cell':undefined} key={key}>{cell(row,key)}</td>)}</tr>)}</tbody></table>}
 {data&&<div className="list-footer"><span>{data.totalElements} kayıt</span><div className="list-pager"><button type="button" className="secondary-button" disabled={data.first||loading} onClick={()=>setPage(value=>value-1)}>Önceki</button><span>Sayfa {data.number+1} / {Math.max(data.totalPages,1)}</span><button type="button" className="secondary-button" disabled={data.last||loading} onClick={()=>setPage(value=>value+1)}>Sonraki</button></div></div>}</section></div>}

function FilterControl({filter,value,options,onChange}:{filter:Filter;value:string;options?:[string,string][];onChange:(value:string)=>void}){
 if(filter.type==='checkbox')return <label className="filter-check"><input type="checkbox" checked={value==='true'} onChange={event=>onChange(String(event.target.checked))}/><span>{filter.label}</span></label>
 if(filter.type==='select')return <label className="filter-select"><span className="menu-caption">{filter.label}</span><select value={value} onChange={event=>onChange(event.target.value)}><option value="">Tümü</option>{options?.map(([id,label])=><option value={id} key={id}>{label}</option>)}</select></label>
 return <label className="filter-select"><span className="menu-caption">{filter.label}</span><input type={filter.type} placeholder={filter.placeholder} value={value} onChange={event=>onChange(event.target.value)}/></label>
}
function source(row:Record<string,unknown>,key:string):string|null{if(key==='saleNumber'&&row.saleId)return`/app/sales/${row.saleId}`;if(key==='receiptNumber'&&row.receiptId)return`/app/receiving/${row.receiptId}`;if(key==='customerName'&&row.customerId)return`/app/current-accounts/customers/${row.customerId}`;if(key==='producerName'&&row.producerId)return`/app/current-accounts/producers/${row.producerId}`;if(key==='productName'&&row.productId)return`/app/definitions/products/${row.productId}`;if(key==='treasuryAccountCode'&&row.treasuryAccountId)return`/app/treasury/${row.treasuryAccountId}`;return null}
function cell(row:Record<string,unknown>,key:string){const value=display(row[key],key),to=source(row,key);return to?<Link to={to}>{value}</Link>:value}
function money(key:string){return/amount|total|subtotal|balance|revenue|payable|cost|profit/i.test(key)&&!key.toLowerCase().includes('quantity')&&!key.toLowerCase().includes('count')}
function numeric(key:string){return money(key)||/quantity|count|percent|margin/i.test(key)}
function display(value:unknown,key:string){if(value==null)return'—';if(key==='costComplete')return value?'Maliyet Tam':'Maliyet Eksik';if(typeof value==='boolean')return value?'Evet':'Hayır';return money(key)?formatMoney(String(value)):String(value)}
