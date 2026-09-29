import assert from 'node:assert/strict'
import fs from 'node:fs'
import test from 'node:test'
import { RouteIdentityGuard } from '../src/renderer/features/definitions/routeIdentity.ts'

class Deferred<T> {
  readonly promise: Promise<T>
  private resolvePromise!: (value: T) => void
  constructor() { this.promise = new Promise(resolve => { this.resolvePromise = resolve }) }
  resolve(value: T): void { this.resolvePromise(value) }
}

test('route generation rejects late success, error and finally without disturbing B', async () => {
  const guard = new RouteIdentityGuard()
  const response = new Deferred<{ id: string }>()
  let displayed = 'A', error: string | null = null, loading = true
  guard.routeTo('A')
  const request = guard.request('A')
  const work = response.promise.then(row => { if (request.accepts(row.id)) displayed = row.id })
    .catch(() => { if (request.isCurrent()) error = 'A failed' })
    .finally(() => { if (request.isCurrent()) loading = false })
  guard.routeTo('B'); displayed = 'B'; loading = true
  response.resolve({ id: 'A' }); await work
  assert.equal(displayed, 'B'); assert.equal(error, null); assert.equal(loading, true)
})

test('commercial, receiving, inventory and sale actions require verified loaded identity', () => {
  const sources = [
    ['definitions/CommercialRulePages.tsx', 'row.id!==definitionId'],
    ['receiving/ConsignmentReceiptPages.tsx', 'loadedReceiptId!==receiptId'],
    ['inventory/StockTransferFormPage.tsx', 'loadedTransferId!==transferId'],
    ['inventory/StockTransferDetailPage.tsx', 'data?.id!==transferId'],
    ['inventory/StockAdjustmentDetailPage.tsx', 'data?.id!==adjustmentId'],
    ['sales/EditSalePage.tsx', 'loaded.sale.id!==saleId'],
    ['sales/SaleDetailPage.tsx', 'sale?.id!==saleId']
  ] as const
  for (const [path, marker] of sources) {
    const source = fs.readFileSync(new URL(`../src/renderer/features/${path}`, import.meta.url), 'utf8')
    assert.ok(source.includes(marker), `${path} lacks ${marker}`)
    assert.ok(source.includes('RouteIdentityGuard'), `${path} lacks generation guard`)
  }
})

test('consignment unit and save controls follow product and pending contracts', () => {
  const source = fs.readFileSync(new URL('../src/renderer/features/receiving/ConsignmentReceiptPages.tsx', import.meta.url), 'utf8')
  assert.ok(source.includes("unit: product?.defaultUnit ?? ''"))
  assert.ok(source.includes('aria-label="Birim" readOnly'))
  assert.ok(!source.includes('UNITS.map'))
  assert.ok(source.includes('disabled={busy} aria-label="Ürün"'))
  assert.ok(source.includes('disabled={busy} aria-label="Miktar"'))
})

test('transfer save freezes editable controls and submits the loaded target', () => {
  const source = fs.readFileSync(new URL('../src/renderer/features/inventory/StockTransferFormPage.tsx', import.meta.url), 'utf8')
  assert.ok(source.includes('disabled={busy} value={item.productId}'))
  assert.ok(source.includes('inventoryApi.updateTransfer(loadedTransferId, payload)'))
  assert.ok(source.includes('if(mutation.isCurrent())setBusy(false)'))
})

test('embedded e-document UI is sale-bound, retryable and admin-gated', () => {
  const source = fs.readFileSync(new URL('../src/renderer/features/einvoice/SaleEInvoiceSection.tsx', import.meta.url), 'utf8')
  assert.ok(source.includes('saved.saleId!==saleId'))
  assert.ok(source.includes('submission.saleId!==saleId'))
  assert.ok(source.includes("roles.includes('ORG_ADMIN')"))
  assert.ok(source.includes('Tekrar Dene'))
  assert.ok(source.indexOf('if(!canManage)') < source.indexOf('einvoiceApi.submissions()'))
})
