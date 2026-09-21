import type { UserRole } from '../auth/types'

export type ShortcutCategory = 'Navigasyon' | 'Yeni Kayıt' | 'Form İşlemleri' | 'Liste İşlemleri'
export interface ShortcutDefinition {
  id: string
  key: string
  primary?: boolean
  alt?: boolean
  shift?: boolean
  label: string
  description: string
  category: ShortcutCategory
  path?: string
  roles?: UserRole[]
  action?: 'help' | 'save' | 'cancel' | 'focusSearch' | 'refresh'
}

export const shortcutDefinitions: ShortcutDefinition[] = [
  { id: 'help', key: 'F1', label: 'Klavye Kısayolları', description: 'Kullanılabilir kısayolları gösterir', category: 'Navigasyon', action: 'help' },
  { id: 'customer.accounts', key: 'F2', label: 'Müşteri Cari', description: 'Müşteri cari hesaplarını açar', category: 'Navigasyon', path: '/app/current-accounts/customers', roles: ['ORG_ADMIN','MANAGER','SALES','CASHIER'] },
  { id: 'producer.accounts', key: 'F3', label: 'Müstahsil Cari', description: 'Müstahsil cari hesaplarını açar', category: 'Navigasyon', path: '/app/current-accounts/producers', roles: ['ORG_ADMIN','MANAGER','RECEIVING','CASHIER'] },
  { id: 'receiving.open', key: 'F4', label: 'Mal Kabul', description: 'Mal kabul listesini açar', category: 'Navigasyon', path: '/app/receiving', roles: ['ORG_ADMIN','MANAGER','RECEIVING'] },
  { id: 'sales.open', key: 'F5', label: 'Satış', description: 'Satış listesini açar', category: 'Navigasyon', path: '/app/sales', roles: ['ORG_ADMIN','MANAGER','SALES'] },
  { id: 'inventory.open', key: 'F6', label: 'Stok', description: 'Stok ekranını açar', category: 'Navigasyon', path: '/app/inventory', roles: ['ORG_ADMIN','MANAGER','SALES','RECEIVING'] },
  { id: 'treasury.open', key: 'F7', label: 'Kasa ve Hesaplar', description: 'Kasa ve hesapları açar', category: 'Navigasyon', path: '/app/treasury', roles: ['ORG_ADMIN','MANAGER','CASHIER'] },
  { id: 'dashboard.open', key: 'F8', label: 'Ana Sayfa', description: 'Ana sayfayı açar', category: 'Navigasyon', path: '/app', roles: ['ORG_ADMIN','MANAGER','SALES','RECEIVING','CASHIER'] },
  { id: 'reports.open', key: 'F9', label: 'Raporlar', description: 'Raporları açar', category: 'Navigasyon', path: '/app/reports', roles: ['ORG_ADMIN','MANAGER'] },
  { id: 'sale.new', key: 's', primary: true, alt: true, label: 'Yeni Satış', description: 'Yeni satış formunu açar', category: 'Yeni Kayıt', path: '/app/sales/new', roles: ['ORG_ADMIN','MANAGER','SALES'] },
  { id: 'receipt.new', key: 'g', primary: true, alt: true, label: 'Yeni Satın Alma Mal Kabul', description: 'Yeni satın alma mal kabul formunu açar', category: 'Yeni Kayıt', path: '/app/receiving/new', roles: ['ORG_ADMIN','MANAGER','RECEIVING'] },
  { id: 'customer.new', key: 'c', primary: true, alt: true, label: 'Yeni Müşteri', description: 'Yeni müşteri tanımı açar', category: 'Yeni Kayıt', path: '/app/definitions/customers/new', roles: ['ORG_ADMIN','MANAGER'] },
  { id: 'producer.new', key: 'p', primary: true, alt: true, label: 'Yeni Müstahsil', description: 'Yeni müstahsil tanımı açar', category: 'Yeni Kayıt', path: '/app/definitions/producers/new', roles: ['ORG_ADMIN','MANAGER'] },
  { id: 'product.new', key: 'r', primary: true, alt: true, label: 'Yeni Ürün', description: 'Yeni ürün tanımı açar', category: 'Yeni Kayıt', path: '/app/definitions/products/new', roles: ['ORG_ADMIN','MANAGER'] },
  { id: 'treasury.transfer.new', key: 't', primary: true, alt: true, label: 'Yeni Hesap Transferi', description: 'Hesap transferi formunu açar', category: 'Yeni Kayıt', path: '/app/treasury/transfers/new', roles: ['ORG_ADMIN','MANAGER'] },
  { id: 'form.save', key: 's', primary: true, label: 'Kaydet', description: 'Etkin formun normal kaydetme akışını çalıştırır', category: 'Form İşlemleri', action: 'save' },
  { id: 'context.cancel', key: 'Escape', label: 'Vazgeç / Kapat', description: 'Etkin form veya iletişim kutusunu kapatır', category: 'Form İşlemleri', action: 'cancel' },
  { id: 'list.search', key: 'k', primary: true, label: 'Arama alanına git', description: 'Sayfanın ana arama alanını odaklar', category: 'Liste İşlemleri', action: 'focusSearch' },
  { id: 'list.refresh', key: 'e', primary: true, shift: true, label: 'Verileri Yenile', description: 'Sayfanın verilerini yeniden getirir', category: 'Liste İşlemleri', action: 'refresh' }
]

export function shortcutSignature(value: Pick<ShortcutDefinition,'key'|'primary'|'alt'|'shift'>): string {
  return `${value.primary?'P+':''}${value.alt?'A+':''}${value.shift?'S+':''}${value.key.toLowerCase()}`
}

const signatures = shortcutDefinitions.map(shortcutSignature)
if (new Set(signatures).size !== signatures.length) throw new Error('Duplicate application shortcut definition')

export function shortcutDisplay(definition: ShortcutDefinition, platform: NodeJS.Platform): string {
  const parts: string[] = []
  if (definition.primary) parts.push(platform === 'darwin' ? '⌘' : 'Ctrl')
  if (definition.alt) parts.push(platform === 'darwin' ? '⌥' : 'Alt')
  if (definition.shift) parts.push(platform === 'darwin' ? '⇧' : 'Shift')
  parts.push(definition.key.length === 1 ? definition.key.toUpperCase() : definition.key === 'Escape' ? 'Esc' : definition.key)
  return parts.join('+')
}
