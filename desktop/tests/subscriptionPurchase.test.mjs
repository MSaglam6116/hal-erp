import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const here = dirname(fileURLToPath(import.meta.url))
const rendererRoot = resolve(here, '../src/renderer')
const source = relativePath => readFileSync(resolve(rendererRoot, relativePath), 'utf8')

const appSource = source('App.tsx')
const navigationSource = source('navigation.ts')
const authTypesSource = source('auth/types.ts')
const subscriptionPageSource = source('features/subscription/SubscriptionPage.tsx')
const subscriptionApiSource = source('features/subscription/api.ts')
const subscriptionTypesSource = source('features/subscription/types.ts')
const platformApiSource = source('features/platform/api.ts')
const platformOrdersSource = source('features/platform/PlatformSubscriptionOrdersPage.tsx')
const paymentSettingsSource = source('features/platform/PlatformPaymentSettingsPage.tsx')
const platformProductsSource = source('features/platform/PlatformProductsPanel.tsx')
const organizationCreateSource = source('features/platform/PlatformOrganizationCreatePage.tsx')
const platformSubscriptionsSource = source('features/platform/PlatformSubscriptionsPage.tsx')
const officialCatalogGroupsSource = source('features/products/OfficialCatalogGroups.tsx')
const officialCatalogPageSource = source('features/products/OfficialCatalogPage.tsx')
const productSelectorSource = source('features/products/ProductSelector.tsx')

function includesEvery(subject, fragments) {
  for (const fragment of fragments) assert.ok(subject.includes(fragment), `missing source contract: ${fragment}`)
}

test('package purchase action posts the selected server package without activating it locally', () => {
  includesEvery(subscriptionApiSource, [
    "createOrder: (productId: string, tenantNote: string | null)",
    "apiRequest<SubscriptionOrder>('/api/subscription/orders'",
    "method: 'POST'",
    'JSON.stringify({ productId, tenantNote })'
  ])
  includesEvery(subscriptionPageSource, [
    'onSelect={() => void createOrder(product)}',
    'await subscriptionApi.createOrder(product.id, null)',
    'setSelectedOrder(order)',
    "'Satın Alma Talebi Oluştur'",
    'product.currentPrice === null',
    'Talep oluşturmak aboneliği aktifleştirmez.'
  ])
})

test('tenant order detail uses the immutable order reference, bank instructions and amount snapshot', () => {
  includesEvery(subscriptionPageSource, [
    '<h4>Sipariş ve Şirket Bilgileri</h4>',
    '<span>Referans</span><strong>{order.orderReference}</strong>',
    '{order.organizationCode} · {order.organizationName}',
    '{order.productSku} · {order.productName}',
    '<h4>Tutar Özeti</h4>',
    'subscriptionMoney(order.netAmount)',
    'subscriptionMoney(order.vatAmount)',
    'subscriptionMoney(order.grossAmount)',
    '<h4>Ödeme Talimatları</h4>',
    '{order.accountHolderName}',
    '{order.bankName}',
    '{order.iban}',
    '{order.accountDetails}',
    '<strong>Ödeme Açıklaması:</strong> {order.orderReference}',
    '{order.instructionText}'
  ])
  includesEvery(subscriptionTypesSource, [
    'orderReference: string',
    'netAmount: number; vatRate: number; vatAmount: number; grossAmount: number; currency: string',
    'accountHolderName: string; bankName: string; iban: string; accountDetails: string | null; instructionText: string'
  ])
})

test('payment report requires acknowledgment, restricts receipt types and exposes the pending state', () => {
  includesEvery(subscriptionPageSource, [
    "order.status === 'AWAITING_PAYMENT'",
    '<h4>Ödeme Bildirimi</h4>',
    '<input type="date" required max={businessDate()} value={transferDate}',
    '<input type="file" accept="application/pdf,image/jpeg,image/png"',
    'checked={acknowledged}',
    'Banka havalesini gönderdiğimi onaylıyorum.',
    'disabled={!acknowledged || busy}',
    "order.status === 'PAYMENT_REPORTED'",
    '<strong>Ödeme onayı bekleniyor.</strong>'
  ])
  includesEvery(subscriptionApiSource, [
    'const body = new FormData()',
    "body.set('transferDate', values.transferDate)",
    "body.set('senderAccountName', values.senderAccountName)",
    "body.set('paymentNote', values.paymentNote)",
    "body.set('acknowledged', String(values.acknowledged))",
    "if (values.receipt) body.set('receipt', values.receipt)",
    '`/api/subscription/orders/${id}/payment-report`',
    "{ method: 'POST', body }"
  ])
})

test('purchase, payment and review mutations retain duplicate-submit busy guards', () => {
  includesEvery(subscriptionPageSource, [
    'if (orderingRef.current) return',
    'orderingRef.current = true',
    'setOrdering(product.id)',
    'finally { orderingRef.current = false; setOrdering(null) }',
    'disabled={ordering !== null || product.currentPrice === null}',
    'if (!acknowledged || busy) return',
    'if (busy) return',
    'setBusy(true); onError(null)',
    'finally { setBusy(false) }'
  ])
  includesEvery(platformOrdersSource, [
    'if (!selected || busy) return',
    'if (!selected || !reason.trim() || busy) return',
    'disabled={busy}',
    'disabled={busy || !reason.trim()}'
  ])
})

test('SUPER_ADMIN order review is routed to approve and reasoned reject endpoints', () => {
  assert.ok(authTypesSource.includes("roles: ['SUPER_ADMIN']"))
  includesEvery(navigationSource, [
    "{ label: 'Ödeme Talepleri', path: '/app/platform/subscription-orders', roles: ['SUPER_ADMIN'], subscriptionRequired: false }",
    "{ label: 'Banka Ayarları', path: '/app/platform/payment-settings', roles: ['SUPER_ADMIN'], subscriptionRequired: false }"
  ])
  includesEvery(appSource, [
    "import { PlatformSubscriptionOrdersPage } from './features/platform/PlatformSubscriptionOrdersPage'",
    '<Route path="platform/subscription-orders" element={<PlatformSubscriptionOrdersPage />} />'
  ])
  includesEvery(platformApiSource, [
    "if (status) params.set('status', status)",
    '`/api/platform/subscription-orders?${params}`',
    '`/api/platform/subscription-orders/${id}/approve`',
    '`/api/platform/subscription-orders/${id}/reject`',
    'JSON.stringify({ reason })',
    '`/api/platform/subscription-orders/${id}/receipt`'
  ])
  includesEvery(platformOrdersSource, [
    "useState<SubscriptionOrderStatus | ''>('PAYMENT_REPORTED')",
    'if (!platformUser) return <Navigate to="/app" replace />',
    'platformApi.approveSubscriptionOrder(selected.id)',
    'platformApi.rejectSubscriptionOrder(selected.id, reason.trim())',
    "selected.status === 'PAYMENT_REPORTED'",
    'onClick={() => void approve()}',
    'onClick={() => void reject()}'
  ])
})

test('SUPER_ADMIN bank settings are loaded and saved through their dedicated route', () => {
  includesEvery(appSource, [
    "import { PlatformPaymentSettingsPage } from './features/platform/PlatformPaymentSettingsPage'",
    '<Route path="platform/payment-settings" element={<PlatformPaymentSettingsPage />} />'
  ])
  includesEvery(platformApiSource, [
    "paymentSettings: () => apiRequest<PlatformPaymentSettings | null>('/api/platform/payment-settings')",
    "updatePaymentSettings: (payload: PlatformPaymentSettingsRequest) => apiRequest<PlatformPaymentSettings>('/api/platform/payment-settings', { method: 'PUT', body: JSON.stringify(payload) })"
  ])
  includesEvery(paymentSettingsSource, [
    'if (!platformUser) return <Navigate to="/app" replace />',
    'platformApi.paymentSettings()',
    'await platformApi.updatePaymentSettings(form)',
    'value.accountHolderName',
    'value.bankName',
    'value.iban',
    'value.accountDetails',
    'value.instructionText',
    'value.active',
    '<h1>Banka ve Ödeme Ayarları</h1>',
    'Abonelik siparişleri için kullanıma açık',
    'disabled={busy}'
  ])
})

test('package duration editing and displays preserve the DAYS/MONTHS contract', () => {
  assert.ok(subscriptionTypesSource.includes("export type SubscriptionDurationUnit = 'DAYS' | 'MONTHS'"))
  includesEvery(platformProductsSource, [
    'durationValue: 12',
    "durationUnit: 'MONTHS'",
    "max={editor.form.durationUnit === 'DAYS' ? 3650 : 120}",
    '<option value="DAYS">Gün</option>',
    '<option value="MONTHS">Ay</option>',
    'subscriptionDurationLabel(p.durationValue, p.durationUnit)'
  ])
  assert.ok(subscriptionPageSource.includes('subscriptionDurationLabel(product.durationValue, product.durationUnit)'))
})

test('platform subscription selectors request only assignable products and omit unpriced entries', () => {
  includesEvery(platformApiSource, [
    'products: (assignableOnly = false)',
    '`/api/platform/products?assignableOnly=${assignableOnly}`'
  ])
  includesEvery(organizationCreateSource, [
    'platformApi.products(true)',
    'const assignableProducts = products.filter(product => product.currentPrice !== null)',
    'assignableProducts.map(p => <option'
  ])
  includesEvery(platformSubscriptionsSource, [
    'platformApi.products(true)',
    'const assignableProducts = products.filter(product => product.currentPrice !== null',
    'assignableProducts.map(p => <option'
  ])
})

test('official catalog deactivation and operational product selectors share the active-state contract', () => {
  includesEvery(officialCatalogGroupsSource, [
    "variant.active ? 'Aktif' : 'Pasif'",
    "variant.active ? 'Pasife al' : 'Aktifleştir'",
    "variant.active ? 'Pasife Al' : 'Aktifleştir'"
  ])
  includesEvery(officialCatalogPageSource, [
    'if (!currentUser || busy) return',
    'productCatalogApi.configureOfficial(currentUser.organizationId, variant.id, !variant.active)',
    'Aktif ürünler Mal Kabul ve Satış ürün seçiminde kullanılabilir.'
  ])
  includesEvery(productSelectorSource, [
    "new URLSearchParams({query,active:'true',page:'0',size:'20'})",
    'productCatalogApi.search(currentUser.organizationId,params)',
    'Eşleşen aktif ürün yok.'
  ])
  for (const consumer of [
    'features/receiving/components/ReceiptItemsEditor.tsx',
    'features/sales/components/SaleItemsEditor.tsx',
    'features/inventory/NewStockAdjustmentPage.tsx',
    'features/inventory/StockTransferFormPage.tsx'
  ]) assert.ok(source(consumer).includes('<ProductSelector'), `${consumer} must use the active operational selector`)
})
