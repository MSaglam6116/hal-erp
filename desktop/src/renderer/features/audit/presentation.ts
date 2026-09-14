import type { StatusTone } from '../../shared/StatusBadge'
import type { AuditAction, AuditEvent } from './types'

const actionPresentation: Record<AuditAction, { label: string; tone: StatusTone }> = {
  CREATE: { label: 'Oluşturma', tone: 'info' },
  UPDATE: { label: 'Güncelleme', tone: 'info' },
  COMPLETE: { label: 'Tamamlama', tone: 'completed' },
  CANCEL: { label: 'İptal', tone: 'cancelled' },
  REVERSE: { label: 'Ters Kayıt', tone: 'reversed' },
  ACTIVATE: { label: 'Aktifleştirme', tone: 'active' },
  DEACTIVATE: { label: 'Pasifleştirme', tone: 'inactive' },
  ACCESS_UPDATE: { label: 'Erişim Güncelleme', tone: 'warning' },
  PASSWORD_RESET: { label: 'Parola Sıfırlama', tone: 'warning' },
  PASSWORD_CHANGE: { label: 'Parola Değiştirme', tone: 'warning' },
  RISK_UPDATE: { label: 'Risk Durumu Güncellendi', tone: 'warning' }
}

export function auditActionPresentation(action: AuditAction): { label: string; tone: StatusTone } {
  return actionPresentation[action]
}

export function auditEntityLabel(event: AuditEvent): string {
  const metadata = event.metadata
  return [metadata.businessNumber ?? metadata.referenceNumber ?? metadata.saleNumber ?? metadata.receiptNumber ?? metadata.transferNumber,
    metadata.entityLabel].filter(value => typeof value === 'string' && value.trim()).join(' · ')
}
