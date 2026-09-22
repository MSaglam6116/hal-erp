import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'

const page=readFileSync(new URL('../src/renderer/features/hks/HksReadOnlyPage.tsx',import.meta.url),'utf8')
const api=readFileSync(new URL('../src/renderer/features/hks/api.ts',import.meta.url),'utf8')
const app=readFileSync(new URL('../src/renderer/App.tsx',import.meta.url),'utf8')
test('HKS query surface remains visibly read-only and has no direct send operation',()=>{
  assert.ok(page.includes('HKS Ayarları ve Salt-Okuma Sorguları'))
  assert.ok(page.includes('SALT-OKUMA'))
  assert.ok(!page.includes('Bildirim Gönder'))
  assert.ok(!api.includes('BildirimKaydet'))
  assert.ok(!api.includes('SOAP'))
  assert.ok(app.includes('definitions/hks'))
})
test('stored credential material is never modeled in desktop responses',()=>{
  const types=readFileSync(new URL('../src/renderer/features/hks/types.ts',import.meta.url),'utf8')
  assert.ok(!types.includes('credentialCiphertext'))
  assert.ok(!types.includes('credentialNonce'))
  assert.ok(!types.includes('servicePassword:'))
})
