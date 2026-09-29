import type { ImportBatch } from './types'

export function canResumeImport(status: ImportBatch['status']): boolean {
  return status === 'READY' || status === 'FAILED' || status === 'IMPORTING'
}

export function isClosedImport(status: ImportBatch['status']): boolean {
  return status === 'COMPLETED' || status === 'CANCELLED'
}
