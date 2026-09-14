import assert from 'node:assert/strict'
import test from 'node:test'

import { auditActionPresentation } from '../src/renderer/features/audit/presentation.ts'
import { balanceLabel } from '../src/renderer/features/currentAccounts/presentation.ts'

test('customer and producer balances retain explicit party-specific terminology', () => {
  assert.equal(balanceLabel('CUSTOMER', '1250.50'), 'Müşteriden Alacak')
  assert.equal(balanceLabel('PRODUCER', '1250.50'), 'Müstahsile Borç')
  assert.equal(balanceLabel('CUSTOMER', '-50'), 'Müşteri Alacaklı / Avans')
  assert.equal(balanceLabel('PRODUCER', '-50'), 'Avans / Fazla Ödeme')
  assert.equal(balanceLabel('CUSTOMER', '0.00'), 'Kapalı')
})

test('audit actions retain explicit labels and semantic cancellation/reversal distinction', () => {
  assert.deepEqual(auditActionPresentation('CREATE'), { label: 'Oluşturma', tone: 'info' })
  assert.deepEqual(auditActionPresentation('COMPLETE'), { label: 'Tamamlama', tone: 'completed' })
  assert.deepEqual(auditActionPresentation('CANCEL'), { label: 'İptal', tone: 'cancelled' })
  assert.deepEqual(auditActionPresentation('REVERSE'), { label: 'Ters Kayıt', tone: 'reversed' })
  assert.deepEqual(auditActionPresentation('ACCESS_UPDATE'), { label: 'Erişim Güncelleme', tone: 'warning' })
})
