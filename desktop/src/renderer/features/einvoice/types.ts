export type EInvoiceHealthStatus = 'NOT_CHECKED' | 'HEALTHY' | 'UNHEALTHY'
export type EInvoiceSubmissionStatus = 'PENDING' | 'PROCESSING' | 'SUCCESS' | 'FAILED' | 'RETRY_WAIT' | 'CANCELLED'
export type EInvoiceDocumentType = 'EFATURA' | 'EARSIV'

export interface EInvoiceAccount {
  id: string; organizationId: string; label: string; environmentProfile: string | null
  senderVkn: string; senderAlias: string; enabled: boolean; healthStatus: EInvoiceHealthStatus
  lastHealthCheckAt: string | null; lastHealthErrorCategory: string | null; lastHealthErrorCode: string | null
  lastHealthLatencyMs: number | null; credentialKeyVersion: number; credentialVersion: number
  credentialsUpdatedAt: string; createdAt: string; updatedAt: string
}
export interface EInvoiceConnectionTest {
  accountId: string; status: EInvoiceHealthStatus; lastCheckedAt: string
  safeErrorCategory: string | null; safeRemoteErrorCode: string | null; latencyMs: number | null
}
export interface EInvoiceSubmission {
  id: string; organizationId: string; accountId: string; documentType: EInvoiceDocumentType; saleId: string | null
  invoiceNumber: string; invoiceUuid: string; receiverVkn: string; receiverAlias: string | null
  status: EInvoiceSubmissionStatus
  gibStatusCode: string | null; gibStatusDescription: string | null; webKey: string | null
  lastErrorCategory: string | null; lastErrorMessage: string | null; attemptCount: number
  sentAt: string | null; lastCheckedAt: string | null; createdAt: string; updatedAt: string
}
export interface EInvoiceInvoiceRecord {
  id: string; uuid: string; status: string | null; statusDescription: string | null
  gibStatusCode: string | null; gibStatusDescription: string | null; contentBase64: string | null
}
export interface EInvoiceRoutingDecision {
  saleId: string; customerVkn: string; documentType: EInvoiceDocumentType; taxpayerRegistered: boolean
  gibAlias: string | null; gibTitle: string | null
}

export interface InvoicePreviewParty {
  name: string; taxNumber: string | null; taxOffice: string | null
  tradeRegistryNumber: string | null; mersisNumber: string | null
  address: string | null; district: string | null; city: string | null; country: string | null
  phone: string | null; email: string | null; website: string | null
}

export interface InvoicePreviewLine {
  rowNumber: number; productCode: string | null; productName: string
  quantity: string; unit: string; unitPrice: string
  grossAmount: string; vatRate: string; vatAmount: string
  lineTotalInclVat: string; notes: string | null
}

export interface InvoicePreviewTaxBreakdown { vatRate: string; taxableAmount: string; taxAmount: string }

export interface InvoicePreviewTotals {
  lineExtensionAmount: string; commissionTotal: string; marketFeeTotal: string
  serviceFeeTotal: string; otherChargeTotal: string; allowanceTotal: string
  taxExclusiveAmount: string; taxTotal: string; taxInclusiveAmount: string; payableAmount: string
}

export interface InvoicePreviewCharge {
  code: string; name: string; chargeType: string; calculationType: string; effect: string
  rate: string | null; fixedAmount: string | null; baseAmount: string | null
  amount: string; signedAmount: string
}

export interface SaleInvoicePreview {
  saleId: string
  invoiceNumber: string
  ettn: string
  issueDate: string
  issueTime: string
  documentType: EInvoiceDocumentType
  scenario: string
  invoiceTypeCode: string
  currencyCode: string
  seller: InvoicePreviewParty
  buyer: InvoicePreviewParty
  lines: InvoicePreviewLine[]
  taxBreakdown: InvoicePreviewTaxBreakdown[]
  totals: InvoicePreviewTotals
  commissionAndFees: InvoicePreviewCharge[]
  amountInWords: string
  notes: string[]
  mockProvider: boolean
}
