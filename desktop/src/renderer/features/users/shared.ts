import { ApiClientError } from '../../api/client'

export function userError(error: unknown, fallback: string): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Kullanıcı yönetimi yalnız organizasyon yöneticilerine açıktır.'
    if (error.details.status === 404) return 'Kullanıcı bulunamadı.'
    if (error.details.validationErrors) return Object.values(error.details.validationErrors).join(' ')
    return error.details.message
  }
  return fallback
}
