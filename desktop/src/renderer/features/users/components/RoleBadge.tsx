import type { UserRole } from '../../../auth/types'

export const roleLabels: Record<UserRole, string> = {
  SUPER_ADMIN: 'Platform Yöneticisi', ORG_ADMIN: 'Organizasyon Yöneticisi', MANAGER: 'Yönetici', SALES: 'Satış',
  RECEIVING: 'Mal Kabul', CASHIER: 'Kasa / Finans'
}
export function RoleBadge({ role }: { role: UserRole }): React.JSX.Element {
  return <span className="access-chip role-chip">{roleLabels[role]}</span>
}
