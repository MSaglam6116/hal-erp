import type { UserRole } from './auth/types'

export interface NavigationItem { label: string; path: string; roles?: UserRole[]; shortcut?: string }

export const navigationItems: NavigationItem[] = [
  { label: 'Dashboard', path: '/app', shortcut: 'F8' },
  { label: 'Mal Kabul', path: '/app/receiving', roles: ['ORG_ADMIN', 'MANAGER', 'RECEIVING'], shortcut: 'F4' },
  { label: 'Satış', path: '/app/sales', roles: ['ORG_ADMIN', 'MANAGER', 'SALES'], shortcut: 'F5' },
  { label: 'Stok', path: '/app/inventory', roles: ['ORG_ADMIN', 'MANAGER', 'SALES', 'RECEIVING'], shortcut: 'F6' },
  { label: 'Cari', path: '/app/current-accounts', roles: ['ORG_ADMIN', 'MANAGER', 'SALES', 'CASHIER'] },
  { label: 'Kasa ve Hesaplar', path: '/app/treasury', roles: ['ORG_ADMIN', 'MANAGER', 'CASHIER'], shortcut: 'F7' },
  { label: 'Hatırlatmalar', path: '/app/reminders' },
  { label: 'Bildirimler', path: '/app/notifications' },
  { label: 'Hesap Transferleri', path: '/app/treasury/transfers', roles: ['ORG_ADMIN', 'MANAGER', 'CASHIER'] },
  { label: 'Raporlar', path: '/app/reports', roles: ['ORG_ADMIN', 'MANAGER'], shortcut: 'F9' },
  { label: 'Tanımlar', path: '/app/definitions', roles: ['ORG_ADMIN', 'MANAGER', 'SALES', 'RECEIVING', 'CASHIER'] },
  { label: 'Kullanıcılar', path: '/app/users', roles: ['ORG_ADMIN'] },
  { label: 'Pilot Aktarımı', path: '/app/admin/onboarding', roles: ['ORG_ADMIN'] },
  { label: 'Denetim Kaydı', path: '/app/audit', roles: ['ORG_ADMIN', 'MANAGER'] },
  { label: 'Destek', path: '/app/support' }
]

export function roleAllowed(roles: UserRole[], allowed?: UserRole[]): boolean {
  return !allowed || allowed.some(role => roles.includes(role))
}

export function activeNavigationPath(pathname: string, items: NavigationItem[] = navigationItems): string | null {
  return items
    .filter(item => pathname === item.path || (item.path !== '/app' && pathname.startsWith(`${item.path}/`)))
    .sort((left, right) => right.path.length - left.path.length)[0]?.path ?? null
}
