import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'

const page=fs.readFileSync(new URL('../src/renderer/features/hks/HksIncomingPage.tsx',import.meta.url),'utf8')
const api=fs.readFileSync(new URL('../src/renderer/features/hks/api.ts',import.meta.url),'utf8')
const app=fs.readFileSync(new URL('../src/renderer/App.tsx',import.meta.url),'utf8')

test('incoming HKS workflow is visibly read-only and creates only local draft receipts',()=>{
  for(const text of ["HKS'den Gelenler",'SALT-OKUMA','Gelenleri Getir','Toplu Künye ile Zenginleştir','Bildirim Etiket ile Zenginleştir','Fiziksel doğrulama','Satın Alma Taslağına Dönüştür','Emanet Mal Kabul Taslağına Dönüştür']) assert.ok(page.includes(text),text)
  assert.ok(page.includes('stok veya finans'))
  assert.ok(!page.includes('BildirimKaydet'))
  assert.ok(!page.includes("HKS'ye Bildirim Gönder"))
})

test('incoming API has bounded local workflow routes and no completion or write route',()=>{
  for(const route of ['incoming/import','incoming/observations','inbound-drafts','physical-verification','enrich/toplu-kunye','enrich/bildirim-etiket','acknowledge-remote-change','convert','cancel']) assert.ok(api.includes(route),route)
  assert.ok(!api.includes('BildirimKaydet'))
  assert.ok(!api.includes('/complete'))
  assert.ok(app.includes('receiving/hks-incoming'))
})

test('quantities stay as decimal strings in browser requests',()=>{
  assert.ok(page.includes('acceptedQuantity:form.accepted'))
  assert.ok(!page.includes('parseFloat'))
  assert.ok(!page.includes('Number(form.accepted)'))
})
