import { ApiClientError } from '../../api/client'

export function platformError(error: unknown, fallback: string): string {
  if (!(error instanceof ApiClientError)) return fallback
  const validation = error.details.validationErrors
  if (validation && Object.keys(validation).length) return Object.values(validation).join(' · ')
  return error.details.message || fallback
}

export function toIso(value: string): string {
  return new Date(value).toISOString()
}

export function datetimeLocal(date: Date): string {
  const offset = date.getTimezoneOffset() * 60_000
  return new Date(date.getTime() - offset).toISOString().slice(0, 16)
}
