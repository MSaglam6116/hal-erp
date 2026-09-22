import assert from 'node:assert/strict'
import test from 'node:test'
import { createMenuGroups } from '../src/renderer/routes/createMenu.ts'

const labels = (roles: string[]) => createMenuGroups(roles as never).flatMap(group => group.entries.map(entry => entry.label))

test('organization admins can create every kind of record', () => {
  assert.deepEqual(labels(['ORG_ADMIN']), ['Yeni Satış', 'Yeni Satın Alma Mal Kabul', 'Yeni Emanet Mal Kabul', 'Yeni Müşteri', 'Yeni Müstahsil', 'Yeni Ürün', 'Yeni Kullanıcı'])
})

test('a sales user only sees the sale entry and empty groups disappear', () => {
  assert.deepEqual(labels(['SALES']), ['Yeni Satış'])
  assert.deepEqual(createMenuGroups(['SALES']).map(group => group.title), ['İşlemler'])
})

test('a cashier has nothing to create', () => {
  assert.deepEqual(createMenuGroups(['CASHIER']), [])
})

test('managers create records but not users', () => {
  assert.ok(!labels(['MANAGER']).includes('Yeni Kullanıcı'))
  assert.ok(labels(['MANAGER']).includes('Yeni Müşteri'))
})
