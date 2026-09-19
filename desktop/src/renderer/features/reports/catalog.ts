export type ReportRole = 'ORG_ADMIN' | 'MANAGER' | 'SALES' | 'RECEIVING' | 'CASHIER'
export type ReportIcon = 'trend' | 'box' | 'users' | 'receipt' | 'truck' | 'plant' | 'cash' | 'wallet' | 'card' | 'alert'
export type ReportCategory = 'Satış' | 'Alım' | 'Cari'

export interface ReportEntry {
  label: string
  detail: string
  to: string
  category: ReportCategory
  icon: ReportIcon
  roles: ReportRole[]
  featured?: boolean
}

const entry = (category: ReportCategory, icon: ReportIcon, label: string, detail: string, path: string, roles: ReportRole[], featured = false): ReportEntry =>
  ({ category, icon, label, detail, to: `/app/reports/${path}`, roles, featured })

const admin: ReportRole[] = ['ORG_ADMIN', 'MANAGER']

/** Every report the center offers. Operational screens (stock, cash book) are linked separately, not listed here. */
export const reportCatalog: ReportEntry[] = [
  entry('Satış', 'trend', 'Satış Kârlılığı', 'Gelir, FIFO maliyeti, brüt kâr ve marj.', 'profitability/sales', admin, true),
  entry('Satış', 'box', 'Ürün Kârlılığı', 'Ürün ve birim bazında gelir ile maliyet.', 'profitability/products', admin),
  entry('Satış', 'users', 'Müşteri Kârlılığı', 'Müşteri bazında satış geliri ve maliyet.', 'profitability/customers', admin),
  entry('Satış', 'receipt', 'Satışlar', 'Durum, belge toplamı ve detay filtreleri.', 'sales', [...admin, 'SALES']),
  entry('Satış', 'box', 'Ürün Satışları', 'Ürün ve birim bazında miktar ve gelir.', 'product-sales', [...admin, 'SALES']),
  entry('Satış', 'users', 'Müşteri Satışları', 'Tamamlanan satışların müşteri özeti.', 'customer-sales', [...admin, 'SALES']),
  entry('Alım', 'truck', 'Mal Kabuller', 'Belge durumu, alım toplamı ve müstahsil borcu.', 'goods-receipts', [...admin, 'RECEIVING']),
  entry('Alım', 'plant', 'Müstahsil Alımları', 'Tamamlanan alımların müstahsil özeti.', 'producer-purchases', [...admin, 'RECEIVING']),
  entry('Cari', 'cash', 'Müşteri Alacakları', 'Cari hareketlerden müşteri bakiyeleri.', 'customer-receivables', [...admin, 'SALES', 'CASHIER'], true),
  entry('Cari', 'wallet', 'Müstahsil Borçları', 'Cari hareketlerden müstahsil bakiyeleri.', 'producer-payables', [...admin, 'CASHIER'], true),
  entry('Cari', 'cash', 'Tahsilatlar', 'Tahsilat kayıtları ve ödeme yöntemleri.', 'customer-collections', [...admin, 'CASHIER']),
  entry('Cari', 'card', 'Müstahsil Ödemeleri', 'Ödeme kayıtları ve ödeme yöntemleri.', 'producer-payments', [...admin, 'CASHIER']),
  entry('Cari', 'alert', 'Cari Risk / Kara Liste', 'Risk durumu, geçerlilik ve bakiye.', 'customer-risk', [...admin, 'SALES', 'CASHIER'])
]

export function roleCanSee(report: ReportEntry, roles: string[]): boolean {
  return report.roles.some(role => roles.includes(role))
}
