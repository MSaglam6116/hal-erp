import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import { reportCatalog, roleCanSee } from '../src/renderer/features/reports/catalog.ts'

const app = readFileSync(new URL('../src/renderer/App.tsx', import.meta.url), 'utf8')

test('every catalog entry is unique and has a route in the application', () => {
  const paths = reportCatalog.map(entry => entry.to)
  assert.equal(new Set(paths).size, paths.length, 'duplicate report paths')
  for (const entry of reportCatalog) {
    const kind = entry.to.replace('/app/reports/', '')
    assert.ok(app.includes(kind), `no route mentions ${kind}`)
  }
})

test('the catalog lists reports only; operational screens are not mixed in', () => {
  assert.ok(reportCatalog.every(entry => entry.to.startsWith('/app/reports/')))
})

test('roles see only reports they may open', () => {
  const labels = (roles: string[]) => reportCatalog.filter(entry => roleCanSee(entry, roles)).map(entry => entry.label)
  assert.ok(labels(['ORG_ADMIN']).length === reportCatalog.length)
  assert.deepEqual(labels(['RECEIVING']), ['Mal Kabuller', 'Müstahsil Alımları'])
  assert.ok(!labels(['SALES']).includes('Satış Kârlılığı'))
  assert.ok(labels(['CASHIER']).includes('Müşteri Alacakları'))
})

test('every category has at least one report and a featured shortcut exists', () => {
  for (const category of ['Satış', 'Alım', 'Cari']) assert.ok(reportCatalog.some(entry => entry.category === category), category)
  assert.ok(reportCatalog.some(entry => entry.featured))
})
