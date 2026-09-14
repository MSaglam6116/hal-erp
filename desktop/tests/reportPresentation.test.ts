import assert from 'node:assert/strict'
import test from 'node:test'

import {
  profitabilityChartData,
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
