import type { UserRole } from './auth/types'

export type NavigationGroup = 'PLATFORM' | 'ANA' | 'TİCARET' | 'STOK' | 'CARİ' | 'FİNANS' | 'İŞ TAKİBİ' | 'ANALİZ' | 'YÖNETİM' | 'DESTEK'

export interface NavigationItem { label: string; path: string; roles: UserRole[]; shortcut?: string; subscriptionRequired?: boolean }

export const tenantRoles: UserRole[] = ['ORG_ADMIN', 'MANAGER', 'SALES', 'RECEIVING', 'CASHIER']

export const navigationItems: NavigationItem[] = [
  { label: 'Ana Sayfa', path: '/app/platform', roles: ['SUPER_ADMIN'], subscriptionRequired: false },
  { label: 'Organizasyonlar', path: '/app/platform/organizations', roles: ['SUPER_ADMIN'], subscriptionRequired: false },
  { label: 'Paketler ve Abonelikler', path: '/app/platform/subscriptions', roles: ['SUPER_ADMIN'], subscriptionRequired: false },
  { label: 'Ödeme Talepleri', path: '/app/platform/subscription-orders', roles: ['SUPER_ADMIN'], subscriptionRequired: false },
  { label: 'Banka Ayarları', path: '/app/platform/payment-settings', roles: ['SUPER_ADMIN'], subscriptionRequired: false },
  { label: 'Platform Denetimi', path: '/app/platform/audit', roles: ['SUPER_ADMIN'], subscriptionRequired: false },
  { label: 'Ana Sayfa', path: '/app', roles: tenantRoles, shortcut: 'F8' },
  { label: 'Mal Kabul', path: '/app/receiving', roles: ['ORG_ADMIN', 'MANAGER', 'RECEIVING'], shortcut: 'F4' },
  { label: 'Emanet Mal Kabulleri', path: '/app/receiving/consignments', roles: ['ORG_ADMIN', 'MANAGER', 'RECEIVING'] },
  { label: "HKS'den Gelenler", path: '/app/receiving/hks-incoming', roles: ['ORG_ADMIN', 'MANAGER', 'RECEIVING'] },
  { label: 'Satış', path: '/app/sales', roles: ['ORG_ADMIN', 'MANAGER', 'SALES'], shortcut: 'F5' },
  { label: 'Stok', path: '/app/inventory', roles: ['ORG_ADMIN', 'MANAGER', 'SALES', 'RECEIVING'], shortcut: 'F6' },
  { label: 'Cari', path: '/app/current-accounts', roles: ['ORG_ADMIN', 'MANAGER', 'SALES', 'CASHIER'] },
  { label: 'Kasa ve Hesaplar', path: '/app/treasury', roles: ['ORG_ADMIN', 'MANAGER', 'CASHIER'], shortcut: 'F7' },
  { label: 'Hesap Transferleri', path: '/app/treasury/transfers', roles: ['ORG_ADMIN', 'MANAGER', 'CASHIER'] },
  { label: 'İzibiz E-Fatura Testi', path: '/app/definitions/einvoice', roles: ['ORG_ADMIN'] },
  { label: 'Hatırlatmalar', path: '/app/reminders', roles: tenantRoles },
  { label: 'Bildirimler', path: '/app/notifications', roles: tenantRoles },
  { label: 'Raporlar', path: '/app/reports', roles: ['ORG_ADMIN', 'MANAGER'], shortcut: 'F9' },
  { label: 'Tanımlar', path: '/app/definitions', roles: tenantRoles },
  { label: 'HKS Ayarları', path: '/app/definitions/hks', roles: ['ORG_ADMIN'] },
  { label: 'HKS Bildirim Kuyruğu', path: '/app/definitions/hks-notifications', roles: ['ORG_ADMIN'] },
  { label: 'Kullanıcılar', path: '/app/users', roles: ['ORG_ADMIN'] },
  { label: 'Aboneliğim', path: '/app/subscription', roles: tenantRoles, subscriptionRequired: false },
  { label: 'Veri Aktarımı', path: '/app/admin/onboarding', roles: ['ORG_ADMIN'] },
  { label: 'Denetim Kaydı', path: '/app/audit', roles: ['ORG_ADMIN', 'MANAGER'] },
  { label: 'Destek', path: '/app/support', roles: tenantRoles }
]

const navigationGroups: Record<string, NavigationGroup> = {
  '/app/platform': 'PLATFORM', '/app/platform/organizations': 'PLATFORM', '/app/platform/subscriptions': 'PLATFORM',
  '/app/platform/subscription-orders': 'PLATFORM', '/app/platform/payment-settings': 'PLATFORM', '/app/platform/audit': 'PLATFORM',
  '/app': 'ANA', '/app/receiving': 'TİCARET', '/app/receiving/consignments': 'TİCARET', '/app/receiving/hks-incoming': 'TİCARET',
  '/app/sales': 'TİCARET', '/app/inventory': 'STOK',
  '/app/current-accounts': 'CARİ', '/app/treasury': 'FİNANS', '/app/treasury/transfers': 'FİNANS',
  '/app/definitions/einvoice': 'FİNANS',
  '/app/reminders': 'İŞ TAKİBİ', '/app/notifications': 'İŞ TAKİBİ', '/app/reports': 'ANALİZ',
  '/app/definitions': 'YÖNETİM', '/app/definitions/hks': 'YÖNETİM', '/app/definitions/hks-notifications': 'YÖNETİM',
  '/app/users': 'YÖNETİM', '/app/subscription': 'YÖNETİM',
  '/app/admin/onboarding': 'YÖNETİM', '/app/audit': 'YÖNETİM', '/app/support': 'DESTEK'
}

export function navigationGroup(path: string): NavigationGroup {
  return navigationGroups[path] ?? 'YÖNETİM'
}

export function roleAllowed(roles: UserRole[], allowed?: UserRole[]): boolean {
  return !allowed || allowed.some(role => roles.includes(role))
}

export function homePathForRoles(roles: UserRole[]): string {
  return roles.includes('SUPER_ADMIN') ? '/app/platform' : '/app'
}

export function tenantApplicationRedirect(accountType: 'ORGANIZATION' | 'PLATFORM', subscriptionUsable: boolean): string | null {
  if (accountType === 'PLATFORM') return '/app/platform'
  return subscriptionUsable ? null : '/app/subscription'
}

export function activeNavigationPath(pathname: string, items: NavigationItem[] = navigationItems): string | null {
  return items
    .filter(item => pathname === item.path || (item.path !== '/app' && pathname.startsWith(`${item.path}/`)))
    .sort((left, right) => right.path.length - left.path.length)[0]?.path ?? null
}

export const navigationGroupLabels: Record<NavigationGroup, string> = {
  PLATFORM: 'Platform', ANA: 'Ana', 'TİCARET': 'Ticaret', STOK: 'Stok', 'CARİ': 'Cari', 'FİNANS': 'Finans',
  'İŞ TAKİBİ': 'İş Takibi', ANALİZ: 'Analiz', 'YÖNETİM': 'Yönetim', DESTEK: 'Destek'
}

/** Groups that are never collapsible: the home link and the platform-administration list. */
const flatGroups = new Set<NavigationGroup>(['ANA', 'PLATFORM'])

export type NavigationSection =
  | { kind: 'link'; item: NavigationItem }
  | { kind: 'group'; group: NavigationGroup; label: string; items: NavigationItem[] }

/**
 * Turns the visible items into sidebar sections. A group with two or more visible items becomes a collapsible
 * heading; a group with a single visible item is shown as a plain link so no heading hides a lone entry.
 */
export function navigationSections(items: NavigationItem[]): NavigationSection[] {
  const sections: NavigationSection[] = []
  const pending = new Map<NavigationGroup, NavigationItem[]>()
  for (const item of items) {
    const group = navigationGroup(item.path)
    if (flatGroups.has(group)) { sections.push({ kind: 'link', item }); continue }
    const members = pending.get(group)
    if (members) { members.push(item); continue }
    const created = [item]
    pending.set(group, created)
    sections.push({ kind: 'group', group, label: navigationGroupLabels[group], items: created })
  }
  return sections.map(section =>
    section.kind === 'group' && section.items.length === 1 ? { kind: 'link', item: section.items[0] } : section)
}
