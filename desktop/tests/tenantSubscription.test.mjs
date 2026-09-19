import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import Module from 'node:module'
import { dirname, resolve } from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'
import { parse as parseTsx } from '@babel/parser'
import { buildSync } from 'esbuild'
import React from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { MemoryRouter } from 'react-router-dom'

const here = dirname(fileURLToPath(import.meta.url))
const desktopRoot = resolve(here, '..')
const rendererRoot = resolve(desktopRoot, 'src/renderer')
const pagePath = resolve(rendererRoot, 'features/subscription/SubscriptionPage.tsx')
const pageSource = readFileSync(pagePath, 'utf8')
const appSource = readFileSync(resolve(rendererRoot, 'App.tsx'), 'utf8')
const authSource = readFileSync(resolve(rendererRoot, 'auth/AuthContext.tsx'), 'utf8')
const platformProductSource = readFileSync(resolve(rendererRoot, 'features/platform/PlatformProductsPanel.tsx'), 'utf8')
const provisioningSource = readFileSync(resolve(rendererRoot, 'features/platform/PlatformOrganizationCreatePage.tsx'), 'utf8')

function loadSubscriptionFixture() {
  const instrumented = pageSource
    .replace("import { useCallback, useEffect, useRef, useState } from 'react'", `
const useCallback = callback => callback
const useEffect = () => undefined
const useRef = initial => ({ current: initial })
const useState = initial => {
  const states = globalThis.__tenantSubscriptionTestStates
  const value = states && states.length ? states.shift() : initial
  return [value, () => undefined]
}`)
    .replace("import { useAuth } from '../../auth/AuthContext'", 'const useAuth = () => globalThis.__tenantSubscriptionTestAuth')
    + `
export { CurrentSubscriptionCard, PackageCard }
export { subscriptionRemainingLabel, subscriptionStatusLabels } from './presentation'
export { navigationItems, roleAllowed, tenantApplicationRedirect, tenantRoles } from '../../navigation'
`
  assert.ok(instrumented.includes('const useState = initial =>'), 'The fixture must replace the React state hooks')
  const output = buildSync({
    stdin: { contents: instrumented, resolveDir: dirname(pagePath), sourcefile: pagePath, loader: 'tsx' },
    bundle: true,
    platform: 'node',
    format: 'cjs',
    packages: 'external',
    jsx: 'automatic',
    write: false
  })
  const instance = new Module(resolve(here, 'tenantSubscription.fixture.cjs'))
  instance.paths = Module._nodeModulePaths(here)
  instance._compile(output.outputFiles[0].text, instance.id)
  return instance.exports
}

const {
  navigationItems,
  roleAllowed,
  subscriptionRemainingLabel,
  subscriptionStatusLabels,
  SubscriptionPage,
  tenantApplicationRedirect,
  tenantRoles
} = loadSubscriptionFixture()

const currentSubscription = {
  id: 'subscription-snapshot',
  organizationId: 'organization-a',
  organizationCode: 'ORG-A',
  organizationName: 'Örnek Organizasyon',
  planCode: 'CURRENT-DYNAMIC-47',
  productId: 'historic-product',
  productSku: 'CURRENT-DYNAMIC-47',
  productName: 'Satış Anındaki Paket Adı',
  durationValue: 45,
  durationUnit: 'DAYS',
  durationMonths: null,
  priceId: 'historic-price',
  agreedNetAmount: 1234.5,
  agreedVatRate: 20,
  agreedGrossAmount: 1481.4,
  currency: 'TRY',
  organizationActive: true,
  remainingDays: 17,
  expirationState: 'ACTIVE',
  configuredStatus: 'ACTIVE',
  status: 'ACTIVE',
  startsAt: '2027-01-01T09:00:00Z',
  endsAt: '2027-02-15T09:00:00Z',
  lastExtendedAt: null,
  suspendedAt: null,
  cancelledAt: null,
  usable: true,
  blockedReason: null,
  createdAt: '2027-01-01T09:00:00Z',
  updatedAt: '2027-01-01T09:00:00Z'
}

const pricedPackage = {
  id: 'published-priced',
  sku: 'SERVER-PRICED-91',
  name: 'Sunucudan Gelen Fiyatlı Paket',
  shortDescription: 'Dinamik fiyatlı paket açıklaması',
  longDescription: null,
  durationValue: 12,
  durationUnit: 'MONTHS',
  currentPrice: {
    id: 'current-price',
    netAmount: 9999,
    vatRate: 20,
    grossAmount: 11998.8,
    currency: 'TRY',
    validFrom: '2027-01-01',
    validUntil: null
  }
}

const noPricePackage = {
  id: 'published-no-price',
  sku: 'SERVER-NO-PRICE-38',
  name: 'Henüz Fiyatı Olmayan Paket',
  shortDescription: null,
  longDescription: null,
  durationValue: 30,
  durationUnit: 'DAYS',
  currentPrice: null
}

function renderPage({ overview, roles = ['ORG_ADMIN'], subscription = currentSubscription, loaded = true, loading = false, error = null }) {
  globalThis.__tenantSubscriptionTestAuth = {
    currentUser: { roles },
    subscription,
    refreshSubscription: async () => undefined
  }
  globalThis.__tenantSubscriptionTestStates = [overview, [], null, loaded, loading, null, error]
  try {
    return renderToStaticMarkup(React.createElement(MemoryRouter, null, React.createElement(SubscriptionPage)))
  } finally {
    delete globalThis.__tenantSubscriptionTestAuth
    delete globalThis.__tenantSubscriptionTestStates
  }
}

function visit(node, action) {
  if (!node || typeof node !== 'object') return
  if (node.type) action(node)
  for (const [key, value] of Object.entries(node)) {
    if (['loc', 'comments', 'tokens'].includes(key)) continue
    if (Array.isArray(value)) value.forEach(child => visit(child, action))
    else if (value && typeof value === 'object') visit(value, action)
  }
}

test('Aboneliğim renders its two commercial sections and the immutable current snapshot', () => {
  const html = renderPage({ overview: { currentSubscription, packages: [pricedPackage] } })

  assert.ok((html.match(/<section\b/g) ?? []).length >= 3)
  for (const text of [
    'Aboneliğim', 'Mevcut paket', 'Abonelik Durumu', 'Aboneliği uzat veya paket seç', 'Siparişlerim',
    currentSubscription.productSku, currentSubscription.productName, 'Aktif', '45 gün', '17 gün kaldı',
    'Net Ücret', 'KDV Dahil', '1.234,50', '1.481,40',
    'Abonelik oluşturulurken kaydedilen fiyat koşullarıdır; güncel paket fiyatından yeniden hesaplanmaz.'
  ]) assert.ok(html.includes(text), text)
})

test('subscription status and remaining labels cover active, suspended, expired and cancelled states', () => {
  assert.deepEqual(subscriptionStatusLabels, {
    ACTIVE: 'Aktif',
    SUSPENDED: 'Askıda',
    EXPIRED: 'Süresi Dolmuş',
    CANCELLED: 'İptal Edilmiş'
  })
  const remaining = (status, remainingDays) => subscriptionRemainingLabel({ ...currentSubscription, status, remainingDays })
  assert.equal(remaining('ACTIVE', 8), '8 gün kaldı')
  assert.equal(remaining('ACTIVE', 0), '1 günden az kaldı')
  assert.equal(remaining('ACTIVE', null), 'Süresiz')
  assert.equal(remaining('SUSPENDED', 8), 'Abonelik askıda')
  assert.equal(remaining('EXPIRED', 0), 'Süresi doldu')
  assert.equal(remaining('CANCELLED', 8), 'Abonelik iptal edildi')
})

test('available packages are rendered from overview data and support a missing current price', () => {
  const html = renderPage({ overview: { currentSubscription, packages: [pricedPackage, noPricePackage] } })

  assert.equal((html.match(/subscription-package-card/g) ?? []).length, 2)
  for (const text of [
    pricedPackage.sku, pricedPackage.name, pricedPackage.shortDescription, '12 ay', '9.999,00', '11.998,80',
    noPricePackage.sku, noPricePackage.name, '30 gün', 'HAL ERP abonelik paketi', 'Fiyat bilgisi yok'
  ]) assert.ok(html.includes(text), text)
})

test('an empty current subscription has a deliberate state instead of stale auth data', () => {
  const html = renderPage({ overview: { currentSubscription: null, packages: [noPricePackage] }, subscription: null })

  assert.ok(html.includes('Aktif veya geçmiş abonelik kaydı bulunmuyor.'))
  assert.ok(html.includes('Abonelik tanımlanması için organizasyon yöneticinizin HAL ERP satış ekibiyle iletişime geçmesi gerekir.'))
  assert.ok(!html.includes(currentSubscription.productName))
  assert.ok(html.includes(noPricePackage.name))
})

test('package loading and failure states do not masquerade as an empty catalog', () => {
  const loading = renderPage({ overview: null, loaded: false, loading: true })
  const failed = renderPage({ overview: null, loaded: true, loading: false, error: 'Abonelik ve paket bilgileri yüklenemedi.' })

  assert.ok(loading.includes('Paketler yükleniyor…'))
  assert.ok(!loading.includes('Görüntülenebilir paket bulunmuyor.'))
  assert.ok(failed.includes('Paketler görüntülenemedi.'))
  assert.ok(!failed.includes('Görüntülenebilir paket bulunmuyor.'))
})

test('only active-visible packages supplied by the overview are rendered', () => {
  const hiddenPackage = { ...pricedPackage, id: 'hidden', sku: 'HIDDEN-OMITTED-12', name: 'Gizli Paket Gösterilmemeli' }
  const inactivePackage = { ...pricedPackage, id: 'inactive', sku: 'INACTIVE-OMITTED-13', name: 'Pasif Paket Gösterilmemeli' }
  const html = renderPage({ overview: { currentSubscription, packages: [noPricePackage] } })

  assert.ok(html.includes(noPricePackage.name))
  for (const omitted of [hiddenPackage.sku, hiddenPackage.name, inactivePackage.sku, inactivePackage.name]) {
    assert.ok(!html.includes(omitted), omitted)
  }
})

test('package cards are data-driven and the renderer contains no hardcoded package SKU', () => {
  const tree = parseTsx(pageSource, { sourceType: 'module', plugins: ['typescript', 'jsx'] })
  const domainEnums = new Set(['ORG_ADMIN', 'MANAGER', 'AWAITING_PAYMENT', 'PAYMENT_REPORTED', 'APPROVED', 'REJECTED', 'CANCELLED', 'ACTIVE', 'EXPIRED', 'SUSPENDED', 'CRITICAL', 'EXPIRING_SOON'])
  const possibleSkuLiterals = []
  visit(tree, node => {
    if (node.type === 'StringLiteral' && /^[A-Z0-9][A-Z0-9_-]{2,}$/.test(node.value) && !domainEnums.has(node.value)) {
      possibleSkuLiterals.push(node.value)
    }
  })

  assert.deepEqual(possibleSkuLiterals, [])
  assert.match(pageSource, /overview\?\.packages\.length/)
  assert.match(pageSource, /overview\.packages\.map\(product => <PackageCard product=\{product\}/)
  assert.match(pageSource, /\{product\.sku\}/)
})

test('tenant navigation authorizes Aboneliğim as the blocked-subscription recovery destination', () => {
  const item = navigationItems.find(candidate => candidate.path === '/app/subscription')
  assert.ok(item)
  assert.equal(item.label, 'Aboneliğim')
  assert.deepEqual(item.roles, tenantRoles)
  assert.equal(item.subscriptionRequired, false)
  for (const role of tenantRoles) assert.equal(roleAllowed([role], item.roles), true, role)
  assert.equal(roleAllowed(['SUPER_ADMIN'], item.roles), false)

  assert.equal(tenantApplicationRedirect('ORGANIZATION', false), '/app/subscription')
  assert.equal(tenantApplicationRedirect('ORGANIZATION', true), null)
  assert.equal(tenantApplicationRedirect('PLATFORM', false), '/app/platform')

  const guardStart = appSource.indexOf('<Route element={<TenantApplicationRoute />}>')
  const guardEnd = appSource.indexOf('</Route>', guardStart)
  const subscriptionRoute = appSource.indexOf('<Route path="subscription"')
  assert.ok(guardStart >= 0 && guardEnd > guardStart)
  assert.ok(subscriptionRoute > guardEnd, 'subscription route must stay outside the subscription-required guard')
})

test('platform package editor and provisioning use the DAYS/MONTHS duration contract', () => {
  assert.match(platformProductSource, /durationValue/)
  assert.match(platformProductSource, /durationUnit/)
  assert.match(platformProductSource, /<option value="DAYS">Gün<\/option>/)
  assert.match(platformProductSource, /<option value="MONTHS">Ay<\/option>/)
  assert.match(provisioningSource, /subscriptionDurationLabel\(preview\.product\.durationValue, preview\.product\.durationUnit\)/)
})

test('tenant login treats a missing subscription as an intentional null recovery state', () => {
  assert.match(authSource, /subscriptionStatusOrNull/)
  assert.match(authSource, /error\.details\.status === 404\) return null/)
})

test('non-commercial tenant roles retain recovery status but cannot see package commerce', () => {
  const html = renderPage({ overview: { currentSubscription, packages: [pricedPackage] }, roles: ['SALES'] })

  assert.equal((html.match(/<section\b/g) ?? []).length, 1)
  assert.ok(html.includes('Abonelik Durumu'))
  assert.ok(!html.includes('Aboneliği uzat veya paket seç'))
  assert.ok(!html.includes('subscription-price-snapshot'))
  assert.ok(!html.includes(pricedPackage.name))
})

test('the package the organization already owns is marked and offers an extension', () => {
  const owned = { ...pricedPackage, id: 'historic-product' }
  const html = renderPage({ overview: { currentSubscription, packages: [owned, noPricePackage] } })

  assert.equal((html.match(/Şu an bu pakete sahipsiniz/g) ?? []).length, 1)
  assert.ok(html.includes('Süreyi uzat'))
  assert.equal((html.match(/Bu paketi seç/g) ?? []).length, 1)
})

test('without a matching package nothing is marked as owned', () => {
  const html = renderPage({ overview: { currentSubscription, packages: [pricedPackage] } })

  assert.ok(!html.includes('Şu an bu pakete sahipsiniz'))
  assert.ok(!html.includes('Süreyi uzat'))
})
