export type ReportKind='sales'|'product-sales'|'customer-sales'|'goods-receipts'|'producer-purchases'|'customer-collections'|'producer-payments'|'customer-receivables'|'producer-payables'|'customer-risk'|'profitability/sales'|'profitability/products'|'profitability/customers'
export type SummaryValueKind='money'|'count'|'percent'|'number'
export interface ReportSummaryEntry { key:string; label:string; value:unknown; kind:SummaryValueKind }
export interface ProfitabilityBar { key:'revenue'|'knownCost'|'grossProfit';label:string;value:number;tone:'brand'|'neutral'|'positive'|'negative' }

export const reportStatusLabels = { DRAFT: 'Taslak', COMPLETED: 'Tamamlandı', CANCELLED: 'İptal', REVERSED: 'Tersine Alındı' }
export const reportPaymentLabels = { CASH: 'Nakit', BANK_TRANSFER: 'Banka Havalesi', CREDIT_CARD: 'Kredi Kartı', OTHER: 'Diğer' }
export const reportRiskLabels = { NORMAL: 'Normal', WARNING: 'Uyarı', BLOCKED: 'Satış Bloklu' }
const enumColumns: Record<string, Record<string, string>> = {
 status: reportStatusLabels, paymentMethod: reportPaymentLabels,
 configuredStatus: reportRiskLabels, effectiveStatus: reportRiskLabels
}

/** Presentation only: filters, sorting and response rows retain their canonical values. */
export function reportEnumLabel(key: string, value: unknown): string | null {
 const mapping = enumColumns[key]
 if (!mapping || value == null) return null
 return Object.hasOwn(mapping, String(value)) ? mapping[String(value)] : 'Bilinmeyen değer'
}

const labels:Record<string,string>={saleCount:'Satış Sayısı',completedSaleCount:'Tamamlanan Satış',completeCostSaleCount:'Maliyeti Tam Satış',incompleteCostSaleCount:'Maliyeti Eksik Satış',completeCostGroupCount:'Maliyeti Tam Grup',incompleteCostGroupCount:'Maliyeti Eksik Grup',productUnitCount:'Ürün/Birim Sayısı',knownCost:'Bilinen Maliyet',grossProfit:'Brüt Kâr',marginPercent:'Marj',receiptCount:'Mal Kabul Sayısı',customerCount:'Müşteri Sayısı',producerCount:'Müstahsil Sayısı',partyCount:'Cari Sayısı',transactionCount:'İşlem Sayısı',subtotal:'Ara Toplam',purchaseSubtotal:'Alım Toplamı',chargeTotal:'Ticari Düzeltme',totalAmount:'Toplam Tutar',producerPayableAmount:'Müstahsil Borcu',totalBalance:'Toplam Bakiye',rowCount:'Satır Sayısı',lineRevenue:'Satır Geliri',revenue:'Gelir',amount:'Tutar',warningCount:'Uyarı',blockedCount:'Bloke',receivableTotal:'Toplam Alacak'}
const order:Record<ReportKind,string[]>={
 sales:['saleCount','subtotal','chargeTotal','totalAmount'],
 'product-sales':['productUnitCount','lineRevenue'],
 'customer-sales':['customerCount','completedSaleCount','subtotal','chargeTotal','totalAmount'],
 'goods-receipts':['receiptCount','purchaseSubtotal','chargeTotal','producerPayableAmount'],
 'producer-purchases':['producerCount','receiptCount','purchaseSubtotal','chargeTotal','producerPayableAmount'],
 'customer-collections':['transactionCount','amount'],
 'producer-payments':['transactionCount','amount'],
 'customer-receivables':['partyCount','totalBalance'],
 'producer-payables':['partyCount','totalBalance'],
 'customer-risk':['customerCount','warningCount','blockedCount','receivableTotal'],
 'profitability/sales':['completedSaleCount','revenue','knownCost','completeCostSaleCount','incompleteCostSaleCount','grossProfit','marginPercent'],
 'profitability/products':['productUnitCount','lineRevenue','knownCost','completeCostGroupCount','incompleteCostGroupCount','grossProfit','marginPercent'],
 'profitability/customers':['customerCount','completedSaleCount','revenue','knownCost','completeCostSaleCount','incompleteCostSaleCount','grossProfit','marginPercent']
}

export function reportSummaryEntries(kind:ReportKind,summary:Record<string,unknown>):ReportSummaryEntry[]{
 return order[kind].filter(key=>Object.hasOwn(summary,key)).map(key=>({key,label:labels[key]??key,value:summary[key],kind:valueKind(key)}))
}
export function valueKind(key:string):SummaryValueKind{
 if(key==='marginPercent')return'percent'
 if(/count/i.test(key))return'count'
 if(/amount|total|subtotal|balance|revenue|payable|cost|profit/i.test(key))return'money'
 return'number'
}
export function profitabilityChartData(summary:Record<string,unknown>):ProfitabilityBar[]{
 const revenue=finite(summary.revenue),knownCost=finite(summary.knownCost),grossProfit=finite(summary.grossProfit)
 if(revenue===null||knownCost===null||grossProfit===null)return[]
 return [{key:'revenue',label:'Gelir',value:revenue,tone:'brand'},{key:'knownCost',label:'Doğrulanmış FIFO maliyeti',value:knownCost,tone:'neutral'},{key:'grossProfit',label:grossProfit<0?'Brüt zarar':'Brüt kâr',value:grossProfit,tone:grossProfit<0?'negative':'positive'}]
}
function finite(value:unknown):number|null{
 if(value===null||value===undefined||value==='')return null
 const parsed=typeof value==='number'?value:Number(value)
 return Number.isFinite(parsed)?parsed:null
}
