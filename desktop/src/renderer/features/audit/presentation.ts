import type { AuditEvent } from './types'

export function auditEntityLabel(event: AuditEvent): string {
  const metadata = event.metadata
  return [metadata.businessNumber ?? metadata.referenceNumber ?? metadata.saleNumber ?? metadata.receiptNumber ?? metadata.transferNumber,
    metadata.entityLabel].filter(value => typeof value === 'string' && value.trim()).join(' · ')
}
