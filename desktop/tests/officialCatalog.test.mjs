import assert from 'node:assert/strict'
import test from 'node:test'
import { buildSync } from 'esbuild'
import Module from 'node:module'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import React from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router-dom'

const here = dirname(fileURLToPath(import.meta.url))
// Use the build's existing TSX transformer and React itself; no additional test dependency.
function load(source) {
  const output = buildSync({ stdin: { contents: source, resolveDir: resolve(here, '..'), loader: 'tsx' },
    bundle: true, platform: 'node', format: 'cjs', packages: 'external', jsx: 'automatic', write: false })
  const instance = new Module(resolve(here, 'officialCatalog.fixture.cjs'))
  instance.paths = Module._nodeModulePaths(here)
  instance._compile(output.outputFiles[0].text, instance.id)
  return instance.exports
}
const { OfficialCatalogGroups, productCatalogApi, configureApiBaseUrl, unitLabel } = load(`
export { OfficialCatalogGroups } from './src/renderer/features/products/OfficialCatalogGroups'
export { productCatalogApi } from './src/renderer/features/products/catalog'
export { configureApiBaseUrl } from './src/renderer/api/client'
export { unitLabel } from './src/renderer/shared/unit'
`)
const cherry = { id: 'variant-cherry', name: 'CHERRY', notificationUnit: 'Kg', organizationProductId: null, organizationProductName: null, active: false }
const cluster = { id: 'variant-cluster', name: 'SALKIM', notificationUnit: 'Kg', organizationProductId: 'org-product', organizationProductName: 'İşletme domatesi', active: true }
const tomato = { id: 'official-tomato', name: 'DOMATES', source: 'HKS_TEBLIG', variants: [cherry, cluster] }
const props = { groups: [tomato], expand: true, mutable: true, busy: null, onConfigure: () => {} }
const markup = overrides => renderToStaticMarkup(React.createElement(MemoryRouter, null,
  React.createElement(OfficialCatalogGroups, { ...props, ...overrides })))
function elements(node, type) {
  if (!node || typeof node !== 'object') return []
  if (Array.isArray(node)) return node.flatMap(child => elements(child, type))
  return [...(node.type === type ? [node] : []), ...elements(node.props?.children, type)]
}

test('official catalog renders one product group with its variants and Turkish labels', () => {
  const html = markup()
  assert.equal((html.match(/<summary>/g) ?? []).length, 1)
  for (const text of ['DOMATES', 'CHERRY', 'SALKIM', 'Malın cinsi', 'Bildirim birimi', 'Resmi · HKS / Tebliğ', 'İşletme domatesi']) assert.ok(html.includes(text), text)
  assert.match(html, /<details[^>]*open/)
})

test('browse collapses groups and search results can expand their variants', () => {
  assert.doesNotMatch(markup({ expand: false }), /<details[^>]*open/)
  assert.doesNotMatch(markup({ expand: false, groups: [{ ...tomato, variants: [cherry] }] }), /<details[^>]*open/)
  assert.match(markup({ groups: [{ ...tomato, variants: [cluster] }] }), /SALKIM/)
  assert.doesNotMatch(markup({ groups: [{ ...tomato, variants: [cluster] }] }), /CHERRY/)
  assert.match(markup({ groups: [] }), /Eşleşen resmi ürün veya cins yok/)
})

test('active, inactive and unused entries have distinct state and the correct action', () => {
  const inactive = { ...cherry, organizationProductId: 'old-product' }
  const html = markup({ groups: [{ ...tomato, variants: [inactive, cluster, { ...cherry, id: 'unused' }] }] })
  for (const text of ['>Pasif<', '>Aktif<', 'Henüz kullanılmıyor', 'Pasife Al', 'Kullan / Aktifleştir', '/app/definitions/products/old-product']) assert.ok(html.includes(text), text)
  const chosen = []
  const tree = OfficialCatalogGroups({ ...props, onConfigure: variant => chosen.push(variant) })
  const buttons = elements(tree, 'button')
  buttons[0].props.onClick(); buttons[1].props.onClick()
  assert.deepEqual(chosen, [cherry, cluster])
})

test('read-only users cannot configure and pending writes disable every mutation', () => {
  assert.doesNotMatch(markup({ mutable: false }), /<button/)
  const tree = OfficialCatalogGroups({ ...props, busy: cherry.id })
  assert.ok(elements(tree, 'button').every(button => button.props.disabled))
  assert.match(markup({ busy: cherry.id }), /Kaydediliyor/)
})

test('notification units preserve source text and Bağ is distinct from Çuval', () => {
  const html = markup({ groups: [{ ...tomato, name: 'DEREOTU', variants: [{ ...cherry, name: 'DEREOTU', notificationUnit: 'Bağ' }] }] })
  assert.ok(html.includes('Bağ'))
  assert.equal(unitLabel('BUNCH'), 'BAĞ')
  assert.equal(unitLabel('BAG'), 'ÇUVAL')
})

test('search and activation requests keep tenant scope, Turkish query and active filter', async () => {
  configureApiBaseUrl('https://catalog-test.invalid')
  const originalFetch = globalThis.fetch, calls = []
  globalThis.fetch = async (url, init) => { calls.push({ url: new URL(url), init }); return new Response(JSON.stringify({ content: [tomato] }), { headers: { 'Content-Type': 'application/json' } }) }
  try {
    const result = await productCatalogApi.official('tenant-a', new URLSearchParams({ query: 'salkım', active: 'false', page: '0', size: '20' }))
    assert.deepEqual(result.content, [tomato])
    assert.equal(calls[0].url.pathname, '/api/organizations/tenant-a/official-products')
    assert.equal(calls[0].url.searchParams.get('query'), 'salkım')
    assert.equal(calls[0].url.searchParams.get('active'), 'false')
    await productCatalogApi.configureOfficial('tenant-a', cherry.id, true)
    await productCatalogApi.configureOfficial('tenant-a', cherry.id, false)
    assert.equal(calls[1].url.pathname, '/api/organizations/tenant-a/official-products/variants/variant-cherry/configuration')
    assert.equal(calls[1].init.method, 'PUT')
    assert.deepEqual(JSON.parse(calls[1].init.body), { active: true })
    assert.deepEqual(JSON.parse(calls[2].init.body), { active: false })
  } finally { globalThis.fetch = originalFetch }
})
