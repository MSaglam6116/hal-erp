import assert from 'node:assert/strict'
import test from 'node:test'

import {
  profitabilityChartData,
  reportEnumLabel,
  reportSummaryEntries
} from '../src/renderer/features/reports/presentation.ts'

test('sales summary keeps the supported business order and value semantics', () => {
  const entries = reportSummaryEntries('sales', {
    totalAmount: 1250,
    ignoredBackendValue: 99,
    saleCount: 3,
    chargeTotal: 50,
    subtotal: 1200
  })

  assert.deepEqual(entries.map(({ key }) => key), [
    'saleCount',
    'subtotal',
    'chargeTotal',
    'totalAmount'
  ])
  assert.equal(entries[0].kind, 'count')
  assert.ok(entries.slice(1).every(({ kind }) => kind === 'money'))
})

test('report enums use Turkish business labels without changing canonical row values', () => {
  const row = { status: 'COMPLETED', paymentMethod: 'CASH', configuredStatus: 'NORMAL', effectiveStatus: 'BLOCKED' }
  assert.deepEqual(Object.entries(row).map(([key, value]) => reportEnumLabel(key, value)), ['Tamamlandı', 'Nakit', 'Normal', 'Satış Bloklu'])
  assert.equal(row.status, 'COMPLETED')
  assert.equal(row.paymentMethod, 'CASH')
})

test('alternate report enums and future unknown values have deterministic labels', () => {
  for (const [key, value, expected] of [
    ['status', 'DRAFT', 'Taslak'], ['status', 'CANCELLED', 'İptal'], ['status', 'REVERSED', 'Tersine Alındı'],
    ['paymentMethod', 'BANK_TRANSFER', 'Banka Havalesi'], ['paymentMethod', 'CREDIT_CARD', 'Kredi Kartı'],
    ['paymentMethod', 'OTHER', 'Diğer'], ['effectiveStatus', 'WARNING', 'Uyarı'],
    ['status', 'FUTURE_STATUS', 'Bilinmeyen değer'], ['status', 'toString', 'Bilinmeyen değer']
  ]) assert.equal(reportEnumLabel(key!, value), expected)
  assert.equal(reportEnumLabel('status', null), null)
  assert.equal(reportEnumLabel('customerName', 'CASH'), null)
  assert.equal(reportEnumLabel('saleDate', '2026-10-04'), null)
  assert.equal(reportEnumLabel('createdAt', '2026-10-03T21:30:00Z'), null)
})

test('product profitability never presents a mixed-unit quantity aggregate', () => {
  const entries = reportSummaryEntries('profitability/products', {
    productUnitCount: 2,
    quantitySold: 101,
    lineRevenue: 5000,
    knownCost: 4000,
    grossProfit: 1000,
    marginPercent: 20
  })

  assert.equal(entries.some(({ key }) => key === 'quantitySold'), false)
  assert.equal(entries.some(({ key }) => key === 'productUnitCount'), true)
})

test('profitability chart is omitted when verified cost composition is incomplete', () => {
  assert.deepEqual(profitabilityChartData({ revenue: 5000, knownCost: 4000 }), [])
  assert.deepEqual(
    profitabilityChartData({ revenue: 5000, knownCost: 4000, grossProfit: null }),
    []
  )
})

test('profitability chart labels and tones a loss explicitly', () => {
  const bars = profitabilityChartData({
    revenue: 4000,
    knownCost: 4600,
    grossProfit: -600
  })

  assert.equal(bars.length, 3)
  assert.deepEqual(bars[2], {
    key: 'grossProfit',
    label: 'Brüt zarar',
    value: -600,
    tone: 'negative'
  })
})
