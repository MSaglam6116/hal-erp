import type { StatusTone } from '../../shared/StatusBadge'
import type { AuditAction, AuditEntityType, AuditEvent } from './types'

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
  RISK_UPDATE: { label: 'Risk Durumu Güncellendi', tone: 'warning' },
  VALIDATE: { label: 'Doğrulama', tone: 'info' },
  CONFIRM: { label: 'Onaylama', tone: 'completed' },
  IMPORT: { label: 'İçe Aktarma', tone: 'info' },
  PROVISION: { label: 'Hazırlama', tone: 'info' },
  CREDENTIAL_ROTATE: { label: 'Kimlik Bilgisi Yenileme', tone: 'warning' },
  SYNC: { label: 'Eşitleme', tone: 'info' },
  VERIFY: { label: 'Kontrol', tone: 'info' },
  QUERY: { label: 'Sorgulama', tone: 'info' },
}

const actionVerbs: Record<AuditAction, string> = {
  CREATE: 'oluşturuldu', UPDATE: 'güncellendi', COMPLETE: 'tamamlandı', CANCEL: 'iptal edildi',
  REVERSE: 'ters kayıtla geri alındı', ACTIVATE: 'aktifleştirildi', DEACTIVATE: 'pasifleştirildi',
  ACCESS_UPDATE: 'erişimi güncellendi', PASSWORD_RESET: 'parolası sıfırlandı',
  PASSWORD_CHANGE: 'parolası değiştirildi', RISK_UPDATE: 'risk durumu güncellendi',
  VALIDATE: 'doğrulandı', CONFIRM: 'onaylandı', IMPORT: 'içe aktarıldı', PROVISION: 'hazırlandı',
  CREDENTIAL_ROTATE: 'kimlik bilgisi yenilendi', SYNC: 'eşitlendi', VERIFY: 'kontrol edildi', QUERY: 'sorgulandı',
}

const entityLabels: Record<AuditEntityType, string> = {
  GOODS_RECEIPT: 'Mal Kabul', CONSIGNMENT_RECEIPT: 'Konsinye Kabul', SALE: 'Satış',
  CUSTOMER_COLLECTION: 'Müşteri Tahsilatı', PRODUCER_PAYMENT: 'Müstahsil Ödemesi',
  STOCK_ADJUSTMENT: 'Stok Düzeltmesi', STOCK_TRANSFER: 'Şube Transferi', CUSTOMER: 'Müşteri',
  PRODUCER: 'Müstahsil', PRODUCT: 'Ürün', COMMERCIAL_RULE: 'Ticari Kural', USER: 'Kullanıcı',
  COMPANY: 'Şirket', BRANCH: 'Şube', TREASURY_ACCOUNT: 'Kasa / Hesap',
  TREASURY_TRANSFER: 'Hesap Transferi', OPERATIONAL_NOTE: 'Not', OPERATIONAL_REMINDER: 'Hatırlatma',
  ORGANIZATION: 'Organizasyon', IMPORT_BATCH: 'İçe Aktarım', FINANCIAL_MOVEMENT: 'Finans Hareketi',
  OPENING_INVENTORY: 'Açılış Stoku', PRODUCT_CATALOG_OPTION: 'Ürün Katalog Seçeneği',
  ORGANIZATION_SUBSCRIPTION: 'Organizasyon Aboneliği', PLATFORM_USER: 'Platform Kullanıcısı', PLATFORM_PRODUCT: 'Platform Ürünü',
  PLATFORM_PRODUCT_PRICE: 'Platform Ürün Fiyatı', PLATFORM_PAYMENT_SETTINGS: 'Platform Ödeme Ayarı',
  SUBSCRIPTION_ORDER: 'Abonelik Siparişi', HKS_ACCOUNT: 'HKS Hesabı',
  HKS_WORKPLACE_MAPPING: 'HKS İşyeri Eşlemesi', HKS_REFERENCE_SYNC: 'HKS Referans Eşitlemesi',
  HKS_PRODUCT_MAPPING: 'HKS Ürün Eşlemesi', HKS_INCOMING_OBSERVATION: 'HKS Gelen Gözlem',
  HKS_INBOUND_SHIPMENT: 'HKS Gelen Sevkiyat', HKS_NOTIFICATION: 'HKS Bildirimi', HKS_KUNYE: 'HKS Künyesi',
  HKS_LOT_ASSOCIATION: 'HKS Lot İlişkisi', HKS_KUNYE_ALLOCATION: 'HKS Künye Tahsisi',
  HKS_RUSUM_ASSESSMENT: 'HKS Rüsum Değerlendirmesi',
  PRODUCER_CONSIGNMENT_SETTLEMENT: 'Müstahsil Konsinye Hesaplaşması',
  EINVOICE_ACCOUNT: 'E-Belge Hesabı', EINVOICE_SUBMISSION: 'E-Belge Gönderimi',
}

function readableUnknown(value: string, fallback: string): string {
  const normalized = value.trim().slice(0, 80).replaceAll('_', ' ')
  return normalized || fallback
}

export function auditActionPresentation(action: string): { label: string; tone: StatusTone } {
  return actionPresentation[action as AuditAction] ?? { label: readableUnknown(action, 'Bilinmeyen İşlem'), tone: 'info' }
}

export function auditActionVerb(action: string): string {
  return actionVerbs[action as AuditAction] ?? 'işlendi'
}

export function auditEntityTypeLabel(entityType: string): string {
  return entityLabels[entityType as AuditEntityType] ?? readableUnknown(entityType, 'Kayıt')
}

export function auditEntityLabel(event: AuditEvent): string {
  const metadata = event.metadata
  return [metadata.businessNumber ?? metadata.referenceNumber ?? metadata.saleNumber ?? metadata.receiptNumber ?? metadata.transferNumber,
    metadata.entityLabel].filter(value => typeof value === 'string' && value.trim()).join(' · ')
}
