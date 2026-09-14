import { Link } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'

type Role='ORG_ADMIN'|'MANAGER'|'SALES'|'RECEIVING'|'CASHIER'
interface Item { label:string; detail:string; to:string; roles:Role[]; code:string }
const item=(code:string,label:string,detail:string,to:string,...roles:Role[]):Item=>({code,label,detail,to,roles})

const groups:Record<string,Item[]> = {
  'Satış ve Kârlılık': [
    item('SK','Satış Kârlılığı','Gelir, doğrulanabilir FIFO maliyeti, brüt kâr ve marj.','/app/reports/profitability/sales','ORG_ADMIN','MANAGER'),
    item('ÜK','Ürün Kârlılığı','Ürün ve birim bazında satır geliri ile maliyet.','/app/reports/profitability/products','ORG_ADMIN','MANAGER'),
    item('MK','Müşteri Kârlılığı','Müşteri bazında satış geliri ve stok maliyeti.','/app/reports/profitability/customers','ORG_ADMIN','MANAGER'),
    item('ST','Satışlar','Satış durumu, belge toplamları ve detay filtreleri.','/app/reports/sales','ORG_ADMIN','MANAGER','SALES'),
    item('ÜS','Ürün Satışları','Ürün/birim bazında miktar ve satır geliri.','/app/reports/product-sales','ORG_ADMIN','MANAGER','SALES'),
    item('MS','Müşteri Satışları','Tamamlanan satışların müşteri özeti.','/app/reports/customer-sales','ORG_ADMIN','MANAGER','SALES')],
  'Mal Kabul': [
    item('MK','Mal Kabuller','Belge durumu, alım toplamı ve müstahsil borcu.','/app/reports/goods-receipts','ORG_ADMIN','MANAGER','RECEIVING'),
    item('MA','Müstahsil Alımları','Tamamlanan alımların müstahsil özeti.','/app/reports/producer-purchases','ORG_ADMIN','MANAGER','RECEIVING')],
  'Stok': [
    item('GS','Güncel Stok','Kesinleşmiş hareketlere göre birim duyarlı miktarlar.','/app/inventory','ORG_ADMIN','MANAGER','SALES','RECEIVING'),
    item('SH','Stok Hareketleri','Sayfalı stok hareketi geçmişi.','/app/inventory/movements','ORG_ADMIN','MANAGER','SALES','RECEIVING'),
    item('FD','Fire / Düzeltme','Operasyon özetindeki ayrı hareket kategorileri.','/app/inventory/summary','ORG_ADMIN','MANAGER','RECEIVING'),
    item('ŞT','Şube Transferleri','Transfer, durum ve ters kayıt geçmişi.','/app/inventory/transfers','ORG_ADMIN','MANAGER','RECEIVING')],
  'Cari ve Finans': [
    item('MA','Müşteri Alacakları','Kesinleşmiş cari hareketlerden müşteri bakiyeleri.','/app/reports/customer-receivables','ORG_ADMIN','MANAGER','SALES','CASHIER'),
    item('MB','Müstahsil Borçları','Kesinleşmiş cari hareketlerden müstahsil bakiyeleri.','/app/reports/producer-payables','ORG_ADMIN','MANAGER','CASHIER'),
    item('TH','Tahsilatlar','Müşteri tahsilat kayıtları ve ödeme yöntemleri.','/app/reports/customer-collections','ORG_ADMIN','MANAGER','CASHIER'),
    item('ÖD','Müstahsil Ödemeleri','Müstahsil ödeme kayıtları ve ödeme yöntemleri.','/app/reports/producer-payments','ORG_ADMIN','MANAGER','CASHIER'),
    item('RK','Cari Risk / Kara Liste','Tanımlı/etkin risk, geçerlilik ve cari bakiye.','/app/reports/customer-risk','ORG_ADMIN','MANAGER','SALES','CASHIER'),
    item('KB','Kasa / Hesap Bakiyeleri','Kasa ve hesapların güncel bakiyeleri.','/app/treasury','ORG_ADMIN','MANAGER','CASHIER'),
    item('KD','Kasa Defteri','Kasa ve hesap hareketleri ekstresi.','/app/treasury','ORG_ADMIN','MANAGER','CASHIER'),
    item('HT','Hesap Transferleri','Transfer ve ters kayıt listesi.','/app/treasury/transfers','ORG_ADMIN','MANAGER','CASHIER')]
}
const featuredPaths=['/app/reports/profitability/sales','/app/inventory','/app/reports/customer-receivables','/app/reports/producer-payables']

export function ReportsPage():React.JSX.Element {
  const { currentUser }=useAuth()
  const visible=Object.values(groups).flat().filter(entry=>entry.roles.some(role=>currentUser?.roles.includes(role)))
  const featured=featuredPaths.map(path=>visible.find(entry=>entry.to===path)).filter((entry):entry is Item=>Boolean(entry))
  return <div className="feature-page report-home"><header className="page-header"><div><p className="eyebrow">Analiz</p><h1>Rapor Merkezi</h1><p>Kesinleşmiş ticari kayıtlara ve erişim kapsamınıza göre hazırlanan operasyon raporları.</p></div></header>
    {featured.length>0&&<section className="report-featured"><div className="section-heading"><div><p className="eyebrow">Öne Çıkanlar</p><h2>Sık kullanılan iş görünümleri</h2></div></div><div className="report-featured-grid">{featured.map(entry=><ReportLink entry={entry} featured key={entry.to}/>)}</div></section>}
    <div className="report-domain-grid">{Object.entries(groups).map(([title,source])=>{const rows=source.filter(entry=>entry.roles.some(role=>currentUser?.roles.includes(role)));return rows.length?<section className="report-domain" key={title}><header><h2>{title}</h2><span>{rows.length} rapor</span></header><div>{rows.map(entry=><ReportLink entry={entry} key={`${title}-${entry.label}`}/>)}</div></section>:null})}</div>
  </div>
}

function ReportLink({entry,featured=false}:{entry:Item;featured?:boolean}):React.JSX.Element {
  return <Link className={featured?'report-featured-link':'report-link-row'} to={entry.to}><span className="report-code" aria-hidden="true">{entry.code}</span><span><strong>{entry.label}</strong><small>{entry.detail}</small></span><b aria-hidden="true">→</b></Link>
}
