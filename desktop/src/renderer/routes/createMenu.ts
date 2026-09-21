import type { UserRole } from '../auth/types'

export interface CreateEntry { label: string; to: string; roles: UserRole[]; shortcut?: string }
export interface CreateGroup { title: string; entries: CreateEntry[] }

const groups: CreateGroup[] = [
  { title: 'İşlemler', entries: [
    { label: 'Yeni Satış', to: '/app/sales/new', roles: ['ORG_ADMIN', 'MANAGER', 'SALES'], shortcut: 'Ctrl+Alt+S' },
    { label: 'Yeni Satın Alma Mal Kabul', to: '/app/receiving/new', roles: ['ORG_ADMIN', 'MANAGER', 'RECEIVING'], shortcut: 'Ctrl+Alt+G' },
    { label: 'Yeni Emanet Mal Kabul', to: '/app/receiving/consignments/new', roles: ['ORG_ADMIN', 'MANAGER', 'RECEIVING'] }
  ] },
  { title: 'Kayıtlar', entries: [
    { label: 'Yeni Müşteri', to: '/app/definitions/customers/new', roles: ['ORG_ADMIN', 'MANAGER'] },
    { label: 'Yeni Müstahsil', to: '/app/definitions/producers/new', roles: ['ORG_ADMIN', 'MANAGER'] },
    { label: 'Yeni Ürün', to: '/app/definitions/products/new', roles: ['ORG_ADMIN', 'MANAGER'] }
  ] },
  { title: 'Yönetim', entries: [
    { label: 'Yeni Kullanıcı', to: '/app/users/new', roles: ['ORG_ADMIN'] }
  ] }
]

/** Groups the create entries a role may use; empty groups disappear. */
export function createMenuGroups(roles: UserRole[]): CreateGroup[] {
  return groups
    .map(group => ({ ...group, entries: group.entries.filter(entry => entry.roles.some(role => roles.includes(role))) }))
    .filter(group => group.entries.length > 0)
}
