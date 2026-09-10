/* Run through P51DesktopSmokeTests, which owns the disposable real backend schema. */
const { app, BrowserWindow, ipcMain, protocol, net } = require('electron')
const fs = require('node:fs/promises')
const path = require('node:path')
const { pathToFileURL } = require('node:url')
const assert = require('node:assert/strict')
const desktopRoot = path.resolve(__dirname, '..')
const rendererRoot = path.join(desktopRoot, 'out', 'renderer')
const artifactRoot = path.resolve(desktopRoot, '..', 'docs', 'p5.1', 'screenshots')
const profileRoot = path.join(desktopRoot, '.tmp-p51-profile')
app.setPath('userData', profileRoot)
app.commandLine.appendSwitch('force-device-scale-factor', '1')
app.disableHardwareAcceleration()
protocol.registerSchemesAsPrivileged([{ scheme: 'halerp', privileges: { standard: true, secure: true, supportFetchAPI: true, corsEnabled: true } }])
let win
let config
const serverErrors = []
const rendererErrors = []
let pendingRendererRequests = 0
const wait = ms => new Promise(resolve => setTimeout(resolve, ms))
const log = message => process.stdout.write(`P51 smoke: ${message}\n`)
async function input() {
  const arg = process.argv.find(value => value.startsWith('--smoke-port='))
  const port = Number(arg?.split('=')[1]); assert.ok(port > 0 && port < 65536)
  const socket = require('node:net').connect(port, '127.0.0.1')
  let data = ''; for await (const chunk of socket) data += chunk
  return JSON.parse(data)
}
async function evaluate(fn, ...args) { return win.webContents.executeJavaScript(`(${fn.toString()})(...${JSON.stringify(args)})`, true) }
async function until(name, predicate) {
  const deadline = Date.now() + 30000
  while (Date.now() < deadline) { if (await predicate()) return; await wait(100) }
  throw new Error(`Timed out: ${name}`)
}
async function visible(text) { return evaluate(value => document.body.innerText.includes(value), text) }
async function click(text, scope = '') {
  await until(`action ready: ${text}`, () => evaluate((value, selector) => {
    const root = selector ? document.querySelector(selector) : document.querySelector('dialog[open]') || document
    return !!root && [...root.querySelectorAll('button,a')].some(e => e.textContent.trim() === value && !e.matches(':disabled') && e.getClientRects().length)
  }, text, scope))
  await evaluate((value, selector) => {
    const root = selector ? document.querySelector(selector) : document.querySelector('dialog[open]') || document
    const element = [...root.querySelectorAll('button,a')].find(e => e.textContent.trim() === value && !e.matches(':disabled'))
    if (!element) throw new Error('Requested action is unavailable')
    element.focus(); element.click()
  }, text, scope)
}
async function field(label, value) {
  await until(`field ready: ${label}`, () => evaluate(label => {
    const root = document.querySelector('dialog[open]') || document
    const element = [...root.querySelectorAll('label')].find(e => e.textContent.trim().startsWith(label))?.querySelector('input,select,textarea')
    return !!element && !element.matches(':disabled') && !!element.getClientRects().length
  }, label))
  await evaluate((label, value) => {
    const root = document.querySelector('dialog[open]') || document
    const element = [...root.querySelectorAll('label')].find(e => e.textContent.trim().startsWith(label))?.querySelector('input,select,textarea')
    if (!element) throw new Error('Requested field is unavailable')
    const proto = element instanceof HTMLSelectElement ? HTMLSelectElement.prototype : element instanceof HTMLTextAreaElement ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype
    Object.getOwnPropertyDescriptor(proto, 'value').set.call(element, value)
    element.dispatchEvent(new Event('input', { bubbles: true })); element.dispatchEvent(new Event('change', { bubbles: true }))
  }, label, value)
}
async function screenshot(name) {
  win.webContents.invalidate()
  await wait(200)
  await fs.mkdir(artifactRoot, { recursive: true })
  await fs.writeFile(path.join(artifactRoot, `${name}.png`), (await win.webContents.capturePage(undefined, { stayHidden: true, stayAwake: true })).toPNG())
}
async function layout(name, dialog = false) {
  const dimensions = await evaluate(() => {
    const button = document.querySelector('dialog[open] footer button:last-child') || document.querySelector('.platform-wizard-actions button:last-child')
    return { width: innerWidth, height: innerHeight, scrollWidth: document.documentElement.scrollWidth,
      rows: [...document.querySelectorAll('.sidebar .nav-item')].map(e => e.getBoundingClientRect().height),
      dialog: document.querySelector('dialog[open]')?.getBoundingClientRect().toJSON(),
      action: button?.getBoundingClientRect().toJSON() }
  })
  assert.equal(dimensions.width, 1366, `${name}: viewport width`); assert.equal(dimensions.height, 768, `${name}: viewport height`)
  assert.ok(dimensions.scrollWidth <= dimensions.width, `${name}: horizontal page overflow`)
  assert.ok(dimensions.rows.every(height => height >= 36 && height <= 44), `${name}: sidebar rows`)
  if (dialog) { assert.ok(dimensions.dialog); assert.ok(dimensions.dialog.x >= 0 && dimensions.dialog.right <= 1366 && dimensions.dialog.y >= 0 && dimensions.dialog.bottom <= 768) }
  if (dimensions.action) assert.ok(dimensions.action.bottom <= 768, `${name}: primary action must be reachable`)
  log(`${name}: 1366x768 layout and compact sidebar verified`)
}
async function api(route, method = 'GET', body, token) {
  const headers = { 'Content-Type': 'application/json' }; if (token) headers.Authorization = `Bearer ${token}`
  const response = await net.fetch(config.apiUrl + route, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  if (response.status >= 500) serverErrors.push(`${method} ${route}: ${response.status}`)
  const data = response.status === 204 ? null : await response.json()
  return { status: response.status, data }
}
function day(offset = 0) { const date = new Date(); date.setUTCDate(date.getUTCDate() + offset); return new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Istanbul', year: 'numeric', month: '2-digit', day: '2-digit' }).format(date) }

async function run() {
  config = await input()
  assert.match(config.apiUrl, /^http:\/\/localhost:\d+$/)
  await app.whenReady()
  // The same secure app origin serves the built renderer and forwards API calls
  // to the real Spring server's random loopback port. No API responses are mocked.
  protocol.handle('halerp', async request => {
    const url = new URL(request.url)
    if (url.hostname !== 'app') return new Response('Not found', { status: 404 })
    if (url.pathname.startsWith('/api/')) {
      pendingRendererRequests++
      try {
      const response = await net.fetch(config.apiUrl + url.pathname + url.search, {
        method: request.method, headers: request.headers,
        body: request.method === 'GET' || request.method === 'HEAD' ? undefined : Buffer.from(await request.arrayBuffer())
      })
      if (response.status >= 500) serverErrors.push(`${request.method} ${url.pathname}: ${response.status}`)
      if (response.status >= 400) log(`Renderer request ${request.method} ${url.pathname}: ${response.status}`)
      return response
      } finally { pendingRendererRequests-- }
    }
    const file = path.resolve(rendererRoot, '.' + url.pathname)
    if (!file.startsWith(rendererRoot + path.sep)) return new Response('Invalid path', { status: 400 })
    return net.fetch(pathToFileURL(file).toString())
  })
  ipcMain.handle('app:runtime-config', () => ({ apiBaseUrl: 'halerp://app', source: 'smoke', configPath: '', error: null }))
  ipcMain.handle('app:version', () => 'P5.1 smoke')
  ipcMain.on('unsaved-changes:set', () => {})
  win = new BrowserWindow({ width: 1366, height: 768, useContentSize: true, show: false, frame: false,
    webPreferences: { preload: path.join(desktopRoot, 'out/preload/index.js'), contextIsolation: true, nodeIntegration: false, sandbox: true, webSecurity: true, backgroundThrottling: false, offscreen: true } })
  win.webContents.on('render-process-gone', () => rendererErrors.push('Renderer process stopped'))
  await win.loadURL('halerp://app/index.html')
  await until('unified login', () => visible('Oturum açın'))
  await evaluate(() => {
    window.__p51Errors = []
    window.addEventListener('error', () => window.__p51Errors.push('Renderer error'))
    window.addEventListener('unhandledrejection', () => window.__p51Errors.push('Unhandled renderer rejection'))
  })
  assert.equal(await evaluate(() => document.querySelector('.login-mode') !== null), false)
  await layout('Login'); await screenshot('01-login')
  await field('Kullanıcı adı', config.username); await field('Parola', config.password); await click('Oturum aç')
  await until('platform dashboard', () => visible('Aktif Organizasyonlar'))
  await layout('Dashboard'); await screenshot('02-dashboard-empty')
  const login = await api('/api/auth/login', 'POST', { username: config.username, password: config.password })
  assert.equal(login.status, 200); assert.equal(login.data.accountType, 'PLATFORM'); const token = login.data.accessToken
  await click('Paketler ve Abonelikler'); await until('packages', () => visible('+ Yeni Paket'))
  await click('+ Yeni Paket'); await until('product editor', () => evaluate(() => !!document.querySelector('dialog[open]')))
  assert.equal(await evaluate(() => document.querySelector('dialog[open]').contains(document.activeElement)), true)
  await evaluate(() => window.dispatchEvent(new KeyboardEvent('keydown', { key: 'F1', bubbles: true })))
  assert.equal(await evaluate(() => document.querySelector('.shortcut-help') === null), true)
  win.webContents.sendInputEvent({ type: 'keyDown', keyCode: 'Escape' })
  win.webContents.sendInputEvent({ type: 'keyUp', keyCode: 'Escape' })
  await until('Escape closes modal', () => evaluate(() => !document.querySelector('dialog[open]')))
  assert.equal(await evaluate(() => document.activeElement?.textContent.trim()), '+ Yeni Paket')
  await click('+ Yeni Paket'); await until('editor reopened', () => evaluate(() => !!document.querySelector('dialog[open]')))
  win.setContentSize(900, 700)
  await until('narrow viewport', () => evaluate(() => innerWidth === 900 && innerHeight === 700))
  assert.equal(await evaluate(() => { const d = document.querySelector('dialog[open]').getBoundingClientRect(); return d.x >= 0 && d.right <= innerWidth && d.y >= 0 && d.bottom <= innerHeight && document.documentElement.scrollWidth <= innerWidth }), true)
  win.setContentSize(1366, 768)
  await until('desktop viewport restored', () => evaluate(() => innerWidth === 1366 && innerHeight === 768))
  log('Modal focus, Escape, shortcut isolation and 900x700 dialog bounds verified')
  await field('SKU', 'HAL-YILLIK'); await field('Paket Adı', 'Yıllık HAL ERP Üyeliği'); await field('Süre (ay)', '12'); await field('Sıra', '1'); await field('Kısa Açıklama', 'İşletmeniz için yıllık ERP aboneliği')
  await layout('Product editor', true); await screenshot('03-package-editor'); await click('Kaydet', 'dialog[open]')
  await until('price dialog', () => visible('Yeni Fiyatı Kaydet'))
  await field('Net Fiyat', '21600'); await field('KDV (%)', '20'); await click('Yeni Fiyatı Kaydet', 'dialog[open]')
  await until('first price saved', async () => (await api('/api/platform/products', 'GET', undefined, token)).data.some(p => p.sku === 'HAL-YILLIK' && p.currentPrice))
  await until('price field reset', () => evaluate(() => document.querySelector('dialog[open] input[type=number]')?.value === ''))
  await field('Net Fiyat', '24000'); await field('Geçerlilik Başlangıcı', day(30)); await click('Yeni Fiyatı Kaydet', 'dialog[open]')
  let product = (await api('/api/platform/products', 'GET', undefined, token)).data.find(p => p.sku === 'HAL-YILLIK')
  await until('future price saved', async () => (await api(`/api/platform/products/${product.id}/prices`, 'GET', undefined, token)).data.length === 2)
  await layout('Price history', true); await screenshot('04-price-history'); await click('Kapat', 'dialog[open]')
  await until('prices closed', () => evaluate(() => !document.querySelector('dialog[open]')))
  await click('Düzenle'); await field('Paket Adı', 'Yıllık HAL ERP'); await click('Kaydet', 'dialog[open]')
  await until('metadata saved', () => evaluate(() => !document.querySelector('dialog[open]')))
  await click('Aktifleştir'); await click('Onayla', 'dialog[open]')
  await until('active product', async () => (await api('/api/platform/products', 'GET', undefined, token)).data.some(p => p.id === product.id && p.status === 'ACTIVE'))
  await until('status dialog closed', () => evaluate(() => !document.querySelector('dialog[open]')))
  await until('active product rendered', () => visible('Pasife Al'))
  await layout('Package list'); await screenshot('05-packages')
  await click('Organizasyonlar'); await click('Organizasyon Oluştur'); await until('wizard', () => visible('1 / 5'))
  await field('Organizasyon Kodu', 'P51-SMOKE'); await field('Organizasyon Adı', 'Örnek Tarım'); await field('Şirket Adı', 'Örnek Tarım İşletmesi'); await layout('Wizard organization'); await click('Devam')
  await field('Şube Kodu', 'MRK'); await field('Şube Adı', 'Merkez'); await field('Şehir', 'İstanbul'); await layout('Wizard branch'); await click('Devam')
  await field('Kullanıcı Adı', 'ADMIN'); await field('Ad', 'İlk'); await field('Soyad', 'Yönetici'); await field('İlk Giriş Parolası', config.password); await layout('Wizard administrator'); await click('Devam')
  await field('Abonelik Paketi', product.id); await until('server quote', () => visible('KDV dahil:'))
  await layout('Wizard subscription'); await click('Özeti Gör'); await until('summary rendered', () => visible('5 / 5')); await screenshot('06-provisioning-summary'); await layout('Wizard summary'); await click('Organizasyonu Oluştur')
  await until('organization created', () => visible('Organizasyon Oluşturuldu'))
  const organizations = await api('/api/platform/organizations', 'GET', undefined, token)
  const organization = organizations.data.find(o => o.code === 'P51-SMOKE'); assert.ok(organization)
  const subscription = organization.subscription
  assert.equal(subscription.productId, product.id); assert.equal(subscription.productName, 'Yıllık HAL ERP'); assert.equal(subscription.agreedNetAmount, 21600); assert.equal(subscription.agreedVatRate, 20)
  const start = new Date(subscription.startsAt), end = new Date(subscription.endsAt); assert.equal(end.getUTCFullYear(), start.getUTCFullYear() + 1); assert.equal(end.getUTCMonth(), start.getUTCMonth()); assert.equal(end.getUTCDate(), start.getUTCDate())
  product = (await api('/api/platform/products', 'GET', undefined, token)).data.find(p => p.id === product.id); assert.ok(product.firstSoldAt)
  const firstSoldAt = product.firstSoldAt
  assert.equal((await api(`/api/platform/products/${product.id}/prices`, 'GET', undefined, token)).data.length, 2)
  await click('Organizasyonu Görüntüle'); await until('organization detail', () => visible('Şirketler ve Şubeler')); await layout('Organization detail'); await screenshot('07-organization-detail')
  const detail = (await api(`/api/platform/organizations/${organization.id}/detail`, 'GET', undefined, token)).data
  assert.equal(detail.activeAdministrators, 1); assert.equal(detail.organization.userCount, 1)
  await click('Aboneliği Yönet'); await until('subscription row', () => visible('Askıya Al'))
  await layout('Subscription list'); await screenshot('08-subscriptions')
  await click('Askıya Al'); await click('Askıya Al', 'dialog[open]')
  await until('suspended', async () => (await api(`/api/platform/organizations/${organization.id}/subscription`, 'GET', undefined, token)).data.configuredStatus === 'SUSPENDED')
  await until('reactivation action', () => visible('Yeniden Aktifleştir')); await click('Yeniden Aktifleştir'); await click('Yeniden Aktifleştir', 'dialog[open]')
  await until('reactivated', async () => (await api(`/api/platform/organizations/${organization.id}/subscription`, 'GET', undefined, token)).data.configuredStatus === 'ACTIVE')
  const history = (await api(`/api/platform/organizations/${organization.id}/subscription/events`, 'GET', undefined, token)).data
  assert.deepEqual(new Set(history.map(e => e.eventType)), new Set(['CREATED', 'SUSPENDED', 'REACTIVATED']))
  await until('action closed', () => evaluate(() => !document.querySelector('dialog[open]')))
  await click('Detay'); await until('history visible', () => visible('Yeniden aktifleştirildi')); await layout('Subscription history', true); await screenshot('09-subscription-history'); await click('Kapat', 'dialog[open]')
  await click('Platform Denetimi'); await until('audit records', () => visible('Paket Fiyatı')); await until('audit organization labels', () => evaluate(() => [...document.querySelectorAll('table td')].some(e => e.textContent.includes('P51-SMOKE · Örnek Tarım')))); await layout('Platform audit'); await screenshot('10-audit')
  assert.equal((await api(`/api/platform/products/${product.id}`, 'PUT', { sku: product.sku, name: 'Sonraki Satışlar İçin Yeni Ad', shortDescription: product.shortDescription, longDescription: product.longDescription, durationValue: 12, durationUnit: 'MONTHS', sortOrder: product.sortOrder, visible: product.visible, version: product.version }, token)).status, 200)
  const preserved = (await api(`/api/platform/organizations/${organization.id}/subscription`, 'GET', undefined, token)).data
  assert.equal(preserved.productName, 'Yıllık HAL ERP'); assert.equal(preserved.agreedNetAmount, 21600)
  assert.equal((await api('/api/platform/products', 'GET', undefined, token)).data.find(p => p.id === product.id).firstSoldAt, firstSoldAt)
  // Invalid provisioning is a real independent HTTP transaction: every attempted row must roll back.
  await api(`/api/platform/products/${product.id}/status`, 'PATCH', { status: 'INACTIVE' }, token)
  const before = (await api('/api/platform/organizations', 'GET', undefined, token)).data.length
  const rejected = await api('/api/platform/organizations', 'POST', { organizationCode: 'P51-REJECTED', organizationName: 'Rejected', companyName: 'Rejected', branchCode: 'MAIN', branchName: 'Main', branchCity: 'Test', adminUsername: 'ADMIN', adminPassword: config.password, adminFirstName: 'First', adminLastName: 'Last', subscriptionProductId: product.id, subscriptionStartsAt: new Date(Date.now() - 1000).toISOString() }, token)
  assert.equal(rejected.status, 409); assert.equal((await api('/api/platform/organizations', 'GET', undefined, token)).data.length, before)
  await click('Ana Sayfa'); await until('populated dashboard', () => visible('Örnek Tarım')); await screenshot('11-dashboard'); await layout('Populated dashboard')
  await click('Çıkış'); await until('tenant unified login', () => visible('Oturum açın'))
  await field('Organizasyon kodu', 'P51-SMOKE'); await field('Kullanıcı adı', 'ADMIN'); await field('Parola', config.password); await click('Oturum aç')
  await until('tenant home', () => evaluate(() => !!document.querySelector('.sidebar') && !document.body.innerText.includes('Paketler ve Abonelikler')))
  const tenant = await api('/api/auth/login', 'POST', { organizationCode: 'P51-SMOKE', username: 'ADMIN', password: config.password })
  assert.equal(tenant.data.accountType, 'ORGANIZATION')
  assert.equal((await api('/api/platform/products', 'GET', undefined, tenant.data.accessToken)).status, 403)
  assert.equal((await api('/api/auth/login', 'POST', { organizationCode: 'P51-SMOKE', username: config.username, password: config.password })).status, 401)
  await until('tenant dashboard settled', async () => pendingRendererRequests === 0 && !await visible('Operasyon özeti yükleniyor') && !await visible('Yenileniyor'))
  assert.equal(await evaluate(() => document.querySelector('.page-error') === null), true)
  await layout('Tenant login'); await screenshot('12-tenant-home')
  rendererErrors.push(...await evaluate(() => window.__p51Errors))
  assert.deepEqual(serverErrors, []); assert.deepEqual(rendererErrors, [])
  log('Catalog, future pricing, atomic provisioning, snapshots, dates, first sale, subscription history, unified realms and access boundaries verified')
  process.stdout.write('P51_UI_SMOKE_PASS\n')
}
run().then(() => { win?.destroy(); app.exit(0) }).catch(async error => {
  process.stderr.write(`P51 UI smoke failed: ${error.message}\n`)
  if (win && !win.isDestroyed()) { await screenshot('failure').catch(() => {}); win.destroy() }
  app.exit(1)
})
