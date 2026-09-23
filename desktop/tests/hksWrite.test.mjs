import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'

const page = fs.readFileSync(new URL('../src/renderer/features/hks/HksNotificationQueuePage.tsx', import.meta.url), 'utf8')
const api = fs.readFileSync(new URL('../src/renderer/features/hks/api.ts', import.meta.url), 'utf8')
const app = fs.readFileSync(new URL('../src/renderer/App.tsx', import.meta.url), 'utf8')

test('HKS command queue is visible but has no direct send or raw SOAP control', () => {
  assert.ok(app.includes('definitions/hks-notifications'))
  for (const label of ['HKS Bildirim Kuyruğu', 'READ_WRITE', 'READ_ONLY', 'UNKNOWN_OUTCOME',
    'Salt-okuma Mutabakatı', 'Güvenli Yeniden Onayla', 'Deneme geçmişi']) assert.ok(page.includes(label), label)
  for (const forbidden of ['send-now', 'raw-soap', 'force-send', 'force-retry', 'BildirimKaydet', 'HKS’ye Gönder']) {
    assert.ok(!page.includes(forbidden), forbidden)
    assert.ok(!api.includes(forbidden), forbidden)
  }
})

test('account WRITE mode and dispatch kill switch are shown separately', () => {
  assert.ok(page.includes('setAccountMode'))
  assert.ok(page.includes('runtime.dispatchEnabled'))
  assert.ok(page.includes('runtime.schedulingEnabled'))
  assert.ok(page.includes('lastAttempt?.deliveryCertainty'))
})

test('switching an account to READ_WRITE requires the operator to re-enter their own password', () => {
  assert.ok(page.includes('modePassword'))
  assert.ok(page.includes('PasswordInput'))
  assert.ok(page.includes("hksApi.setAccountMode(modeTarget.id, 'READ_WRITE', modePassword)"))
  assert.ok(api.includes('currentPassword'))
})

test('notification API only exposes durable command and read-reconciliation actions', () => {
  for (const path of ['/api/hks/notifications', '/attempts', '/approve', '/cancel', '/reconcile',
    '/safe-retry-approval', '/runtime-write-status']) assert.ok(api.includes(path), path)
  assert.ok(!page.includes('ciphertext'))
  assert.ok(!page.includes('nonce'))
  assert.ok(!page.includes('servicePassword'))
})
