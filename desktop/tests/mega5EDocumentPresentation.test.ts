import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'

const page = readFileSync(new URL('../src/renderer/features/einvoice/EInvoiceTestPage.tsx', import.meta.url), 'utf8')

test('mixed e-document history displays document type and every shared status truthfully', () => {
  assert.match(page, /EFATURA: 'e-Fatura'/)
  assert.match(page, /EARSIV: 'e-Arşiv'/)
  assert.match(page, /CANCELLED: 'cancelled'/)
  assert.match(page, /CANCELLED: 'İptal edildi'/)
  assert.match(page, /documentLabel\[row\.documentType\]/)
  assert.match(page, /e-Arşiv gönderimi başarılı/)
})

test('provider invoice query is rendered only for EFATURA while status refresh remains available', () => {
  assert.match(page, /row\.documentType === 'EFATURA'/)
  assert.match(page, /Faturayı Sorgula/)
  assert.match(page, /refreshStatus\(row\.id\)/)
  assert.doesNotMatch(page, />Sorgula<\/button>/)
})
