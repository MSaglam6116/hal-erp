import type { PropsWithChildren } from 'react'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'

export function StatusBadge({ active }: { active: boolean }): React.JSX.Element {
  return <span className={`status-badge ${active ? 'status-active' : 'status-inactive'}`}>{active ? 'Aktif' : 'Pasif'}</span>
}
export function OrganizationNotice(): React.JSX.Element { return <div className="organization-notice">Tanımlar organizasyon genelinde kullanılır; şube seçimi bu listeyi değiştirmez.</div> }
export function Field({ label, error, wide, children }: PropsWithChildren<{ label: string; error?: string; wide?: boolean }>): React.JSX.Element {
  return <label className={`field${wide ? ' field-wide' : ''}`}><span>{label}</span>{children}{error && <span className="field-error" role="alert">{error}</span>}</label>
}
export function canMutate(roles: string[]): boolean { return roles.includes('ORG_ADMIN') || roles.includes('MANAGER') }
export function useCanMutate(): boolean { return canMutate(useAuth().currentUser?.roles ?? []) }
export function errorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu işlem için yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Kayıt bulunamadı.'
    if (error.details.validationErrors) return Object.values(error.details.validationErrors).join(' ')
    return error.details.message
  }
  return fallback
}
export function clean(value: string): string | null { const result = value.trim(); return result || null }
