import { Link } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'

type Role='ORG_ADMIN'|'MANAGER'|'SALES'|'RECEIVING'|'CASHIER'
interface Item { label:string; detail:string; to:string; roles:Role[] }
const groups:Record<string,Item[]> = {
  'Kârlılık': [
    item('Satış Kârlılığı','Satış geliri ve doğrulanabilir FIFO stok maliyeti.','/app/reports/profitability/sales','ORG_ADMIN','MANAGER'),
    item('Ürün Kârlılığı','Satır geliri ve ürün/birim bazında maliyet.','/app/reports/profitability/products','ORG_ADMIN','MANAGER'),
    item('Müşteri Kârlılığı','Müşteri bazında satış geliri ve stok maliyeti.','/app/reports/profitability/customers','ORG_ADMIN','MANAGER')],
  'Satış': [
    item('Satışlar','Tam filtreli detay ve özet.','/app/reports/sales','ORG_ADMIN','MANAGER','SALES'),
    item('Ürün Satışları','Ürün/birim bazında miktar ve satır geliri.','/app/reports/product-sales','ORG_ADMIN','MANAGER','SALES'),
    item('Müşteri Satışları','Tamamlanan satışların müşteri özeti.','/app/reports/customer-sales','ORG_ADMIN','MANAGER','SALES')],
  'Mal Kabul': [
    item('Mal Kabuller','Tam filtreli detay ve özet.','/app/reports/goods-receipts','ORG_ADMIN','MANAGER','RECEIVING'),
    item('Müstahsil Alımları','Tamamlanan alımların müstahsil özeti.','/app/reports/producer-purchases','ORG_ADMIN','MANAGER','RECEIVING')],
  'Stok': [
    item('Güncel Stok','Kesinleşmiş stok hareketlerine göre güncel miktarlar.','/app/inventory','ORG_ADMIN','MANAGER','SALES','RECEIVING'),
    item('Stok Hareketleri','Sayfalı stok hareketi geçmişi.','/app/inventory/movements','ORG_ADMIN','MANAGER','SALES','RECEIVING'),
    item('Fire / Düzeltme','Operasyon özetindeki ayrı hareket kategorileri.','/app/inventory/summary','ORG_ADMIN','MANAGER','RECEIVING'),
    item('Şube Transferleri','Mevcut transfer listesi ve detayları.','/app/inventory/transfers','ORG_ADMIN','MANAGER','RECEIVING')],
  'Cari': [
    item('Müşteri Alacakları','Tüm şubelerdeki kesinleşmiş işlemlere göre müşteri bakiyeleri.','/app/reports/customer-receivables','ORG_ADMIN','MANAGER','SALES','CASHIER'),
    item('Müstahsil Borçları','Tüm şubelerdeki kesinleşmiş işlemlere göre müstahsil bakiyeleri.','/app/reports/producer-payables','ORG_ADMIN','MANAGER','CASHIER'),
    item('Tahsilatlar','Müşteriler genelinde tahsilat raporu.','/app/reports/customer-collections','ORG_ADMIN','MANAGER','CASHIER'),
    item('Müstahsil Ödemeleri','Müstahsiller genelinde ödeme raporu.','/app/reports/producer-payments','ORG_ADMIN','MANAGER','CASHIER'),
    item('Cari Risk / Kara Liste','Risk, geçerlilik ve cari bakiye.','/app/reports/customer-risk','ORG_ADMIN','MANAGER','SALES','CASHIER')],
  'Kasa': [
    item('Kasa / Hesap Bakiyeleri','Kasa ve hesapların güncel bakiyeleri.','/app/treasury','ORG_ADMIN','MANAGER','CASHIER'),
    item('Kasa Defteri','Kasa ve hesap hareketleri ekstresi.','/app/treasury','ORG_ADMIN','MANAGER','CASHIER'),
    item('Hesap Transferleri','Mevcut transfer/ters kayıt listesi.','/app/treasury/transfers','ORG_ADMIN','MANAGER','CASHIER')]
}
function item(label:string,detail:string,to:string,...roles:Role[]):Item{return{label,detail,to,roles}}
export function ReportsPage():React.JSX.Element {
  const { currentUser }=useAuth()
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Raporlar</p><h1>Rapor Merkezi</h1><p>Yetkinize uygun raporlar, sistemdeki kesinleşmiş kayıtlara göre hazırlanır.</p></div></header><div className="report-center">{Object.entries(groups).map(([title,source])=>{const rows=source.filter(entry=>entry.roles.some(role=>currentUser?.roles.includes(role)));return rows.length?<section className="form-card" key={title}><h2>{title}</h2><div className="definition-grid">{rows.map(entry=><Link className="definition-card" to={entry.to} key={entry.label}><strong>{entry.label}</strong><span>{entry.detail}</span></Link>)}</div></section>:null})}</div></div>
}
