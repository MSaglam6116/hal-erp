const assert = require('node:assert/strict')
const test = require('node:test')
const { readFileSync } = require('node:fs')
const { join } = require('node:path')
const Module = require('node:module')
const { buildSync } = require('esbuild')

function load(path) {
  const filename = join(__dirname, '../src/renderer', path)
  const output = buildSync({ entryPoints: [filename], bundle: true, platform: 'node', format: 'cjs', write: false })
  const module = new Module(filename)
  module.paths = Module._nodeModulePaths(__dirname)
  module._compile(output.outputFiles[0].text, filename)
  return module.exports
}
const { CreateSubmission } = load('shared/createSubmission.ts')
const { stockErrorMessage } = load('shared/stockError.ts')
const { auditEntityLabel } = load('features/audit/presentation.ts')

test('one submission sends once while pending, and two independent forms remain independent', async () => {
  const form = new CreateSubmission(), other = new CreateSubmission()
  let calls = 0, finish
  const keys = []
  const send = key => { calls++; keys.push(key); return new Promise(resolve => { finish = resolve }) }
  const first = form.execute({ name: 'Same name' }, send)
  const second = form.execute({ name: 'Same name' }, send)
  assert.equal(first, second)
  await Promise.resolve(); assert.equal(calls, 1)
  await other.execute({ name: 'Same name' }, async key => { keys.push(key); return 'other' })
  assert.notEqual(keys[0], keys[1])
  finish('saved'); assert.equal(await first, 'saved')
})

test('failure permits retry with the same identity; edits and successful submissions get a new identity', async () => {
  const form = new CreateSubmission(), keys = []
  const fail = key => { keys.push(key); throw new Error('connection lost') }
  await assert.rejects(form.execute({ amount: '10' }, fail))
  await assert.rejects(form.execute({ amount: '10' }, fail))
  assert.equal(keys[0], keys[1])
  await form.execute({ amount: '11' }, async key => { keys.push(key); return 'saved' })
  assert.notEqual(keys[1], keys[2])
  await form.execute({ amount: '11' }, async key => { keys.push(key); return 'next' })
  assert.notEqual(keys[2], keys[3])
})

test('stock error uses the structured contract and business units, with no internal diagnostic parsing', () => {
  const error = { code: 'INSUFFICIENT_STOCK', message: 'internal diagnostic must not be used', details: {
    productLabel: 'DOMATES · CHERRY', requested: '999.000', available: '100.000', unit: 'KG' } }
  const text = stockErrorMessage(error)
  assert.match(text, /^Yetersiz stok\nDOMATES · CHERRY için yeterli stok bulunmuyor\./)
  assert.match(text, /Talep edilen: 999 KG/); assert.match(text, /Kullanılabilir: 100 KG/)
  assert.ok(!text.includes('internal diagnostic'))
  assert.equal(stockErrorMessage({ message: 'another error' }), null)
  assert.match(stockErrorMessage({ ...error, details: { ...error.details, requested: '9999999999999999.999' } }),
    /Talep edilen: 9\.999\.999\.999\.999\.999,999 KG/)
  const partial = stockErrorMessage({code:'INSUFFICIENT_STOCK', message:'Insufficient stock for product 01234567-1234-1234-1234-012345678901'})
  assert.match(partial, /Yetersiz stok/)
  assert.ok(!partial.includes('01234567') && !partial.includes('Insufficient'))
})

test('audit labels use stored titles and business numbers without fetching entities or using UUIDs', () => {
  assert.equal(auditEntityLabel({ metadata: { entityLabel: 'Aranacak müşteri' } }), 'Aranacak müşteri')
  assert.equal(auditEntityLabel({ metadata: { entityLabel: 'Müşteri', businessNumber: 'MUS-000001' } }), 'MUS-000001 · Müşteri')
  assert.equal(auditEntityLabel({ entityId: 'internal-id', metadata: {} }), '')
})

test('changed renderer entry points bundle with their actual imports', () => {
  // Focused syntax/import checks; the Phase 2 project typecheck and production build remain separate.
  for (const path of ['definitions/PartyPages.tsx','sales/NewSalePage.tsx','sales/SaleDetailPage.tsx',
    'receiving/NewGoodsReceiptPage.tsx','receiving/GoodsReceiptDetailPage.tsx',
    'inventory/NewStockAdjustmentPage.tsx','inventory/StockTransferFormPage.tsx','inventory/StockTransferDetailPage.tsx',
    'currentAccounts/components/AccountDetailPage.tsx','treasury/TreasuryTransferPages.tsx',
    'subscription/SubscriptionPage.tsx','audit/AuditPage.tsx']) {
    buildSync({entryPoints:[join(__dirname, '../src/renderer/features', path)], bundle:true,
      platform:'browser', format:'esm', jsx:'automatic', write:false, logLevel:'silent'})
  }
})
