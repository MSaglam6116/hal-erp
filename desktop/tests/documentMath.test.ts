import assert from 'node:assert/strict'
import test from 'node:test'
import { addMoney, lineMoney, moneySum, projectedQuantity, quantitySummary, subtractMoney } from '../src/renderer/shared/documentMath.ts'

test('line and document money follow half-up two-decimal semantics', () => {
  assert.equal(lineMoney('', ''), null)
  assert.equal(lineMoney('0', '12.00'), null)
  assert.equal(lineMoney('1.2345', '12.00'), null)
  assert.equal(lineMoney('1.000', '12.34567'), null)
  assert.equal(lineMoney('1', '12.3456'), '12.35')
  assert.equal(lineMoney('2.500', '4.0000'), '10.00')
  assert.equal(lineMoney('0.333', '3.0000'), '1.00')
  assert.equal(moneySum([]), '0.00')
  assert.equal(moneySum(['12.35']), '12.35')
  assert.equal(moneySum(['12.35', '10.00', null]), '22.35')
  assert.equal(moneySum(['12.35']), '12.35')
})

test('quantity summary groups compatible units and ignores incomplete rows', () => {
  const rows = [
    { productId: 'a', quantity: '10.500', unit: 'KG' },
    { productId: 'b', quantity: '7.500', unit: 'KG' },
    { productId: 'c', quantity: '12', unit: 'PIECE' },
    { productId: '', quantity: '', unit: '' },
    { productId: 'd', quantity: 'invalid', unit: 'KG' }
  ]
  assert.equal(quantitySummary(rows), '18 KG · 12 ADET')
  assert.equal(quantitySummary([rows[0]]), '10,5 KG')
  assert.equal(quantitySummary([]), '—')
})

test('projected balances and quantities retain decimal precision', () => {
  assert.equal(subtractMoney('125.10', '25.05'), '100.05')
  assert.equal(addMoney('25.05', '0.10'), '25.15')
  assert.equal(projectedQuantity('10.250', '0.125', true), '10.375')
  assert.equal(projectedQuantity('10.250', '0.125', false), '10.125')
  assert.equal(projectedQuantity('10.250', 'x', false), null)
  assert.equal(subtractMoney('10.00', '1.234'), null)
})
