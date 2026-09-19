const assert = require('node:assert/strict')
const { EventEmitter } = require('node:events')
const { mkdtempSync, readFileSync, rmSync } = require('node:fs')
const Module = require('node:module')
const { tmpdir } = require('node:os')
const { basename, dirname, join, resolve } = require('node:path')
const desktopRoot = resolve(__dirname, '..')
const partiesOnly = process.argv.includes('--parties-only')
const remediationOnly = process.argv.includes('--remediation-only')

if (!process.versions.electron) {
  if (!partiesOnly && !remediationOnly) nativeTests()
  const profile = mkdtempSync(join(tmpdir(), 'hal-erp-unsaved-'))
  try {
    const result = require('node:child_process').spawnSync(require('electron'), [__filename, profile, ...(partiesOnly ? ['--parties-only'] : []), ...(remediationOnly ? ['--remediation-only'] : [])], {
      stdio: 'inherit', windowsHide: true, timeout: 90000
    })
    if (result.error) throw result.error
    process.exitCode = result.status ?? 1
  } finally {
    assert.equal(dirname(resolve(profile)), resolve(tmpdir()))
    assert.ok(basename(profile).startsWith('hal-erp-unsaved-'))
    rmSync(profile, { recursive: true, force: true, maxRetries: 3 })
  }
} else {
  const { app, BrowserWindow, protocol } = require('electron')
  app.setPath('userData', process.argv[2])
  app.disableHardwareAcceleration()
  protocol.registerSchemesAsPrivileged([{scheme: 'halerp', privileges: {standard: true, secure: true, supportFetchAPI: true}}])
  browserTests(app, BrowserWindow, protocol).then(() => app.exit(0)).catch(error => { console.error(error); app.exit(1) })
}

function nativeTests() {
  // Compile the real window wiring; replace only Electron APIs, not guard logic.
  // Packaged mode avoids loading development configuration or starting the app.
  const sourcePath = join(desktopRoot, 'src/main/index.ts')
  const output = require('esbuild').buildSync({stdin: {contents: readFileSync(sourcePath, 'utf8') + '\nexport { createWindow }',
    resolveDir: dirname(sourcePath), loader: 'ts'}, bundle: true, platform: 'node', format: 'cjs', packages: 'external', write: false})
  const ipcMain = new EventEmitter(), windows = [], prompts = []
  let response = 0
  const event = () => ({prevented: false, preventDefault() { this.prevented = true }})
  class FakeWindow extends EventEmitter {
    constructor() {
      super(); windows.push(this); this.closed = false; this.reloads = 0
      this.webContents = Object.assign(new EventEmitter(), {setWindowOpenHandler() {}, reload: () => this.reloads++})
    }
    loadURL() {}
    close() { const e = event(); this.emit('close', e); if (!e.prevented) { this.closed = true; this.emit('closed') } }
  }
  const electron = {app: {isPackaged: true, whenReady: () => ({then() {}}), on() {}}, BrowserWindow: FakeWindow,
    dialog: {showMessageBoxSync: (_window, options) => {prompts.push(options); return response}}, ipcMain,
    protocol: {registerSchemesAsPrivileged() {}}}
  const instance = new Module(join(__dirname, 'unsaved-native.fixture.cjs'))
  instance.paths = Module._nodeModulePaths(__dirname)
  const originalRequire = instance.require.bind(instance)
  instance.require = id => id === 'electron' ? electron : originalRequire(id)
  instance._compile(output.outputFiles[0].text, instance.id)
  const create = () => { ipcMain.removeAllListeners(); prompts.length = 0; response = 0; instance.exports.createWindow(); return windows.at(-1) }
  const dirty = (window, value) => ipcMain.emit('unsaved-changes:set', {sender: window.webContents}, value)

  let window = create(); window.close()
  assert.equal(window.closed, true); assert.equal(prompts.length, 0)
  console.log('PASS native: clean application closes without confirmation')

  window = create(); dirty(window, true); window.close()
  assert.equal(window.closed, false)
  assert.equal(prompts[0].title, 'Kaydedilmemiş değişiklikler')
  assert.equal(prompts[0].message, 'Kaydedilmemiş değişiklikleriniz var.')
  assert.equal(prompts[0].detail, 'Kaydetmeden çıkarsanız bu değişiklikler kaybolacak.')
  assert.deepEqual(prompts[0].buttons, ['Uygulamada Kal', 'Kaydetmeden Çık'])
  assert.equal(prompts[0].defaultId, 0); assert.equal(prompts[0].cancelId, 0)
  response = -1; window.close(); assert.equal(window.closed, false)
  response = 1; window.close(); assert.equal(window.closed, true)
  assert.equal(prompts.length, 3, 'confirmed close must not prompt recursively')
  console.log('PASS native: stay/dismiss prevent close; only explicit discard closes, with safe default and cancel')

  window = create()
  ipcMain.emit('unsaved-changes:set', {sender: {}}, true)
  dirty(window, 'true'); window.close()
  assert.equal(prompts.length, 0)
  window = create(); dirty(window, true); dirty(window, false); window.close()
  assert.equal(window.closed, true); assert.equal(prompts.length, 0)
  console.log('PASS native: IPC sender/type validation and successful-save clearing remain intact')

  window = create(); dirty(window, true)
  let input = event()
  window.webContents.emit('before-input-event', input, {type: 'keyDown', control: true, key: 'r'})
  assert.equal(input.prevented, true); assert.equal(window.reloads, 0)
  assert.deepEqual(prompts[0].buttons, ['Sayfada Kal', 'Kaydetmeden Çık'])
  response = 1; input = event()
  window.webContents.emit('before-input-event', input, {type: 'keyDown', meta: true, key: 'R'})
  assert.equal(input.prevented, true); assert.equal(window.reloads, 1)
  window.close(); assert.equal(window.closed, true); assert.equal(prompts.length, 2)
  console.log('PASS native: dirty reload stays protected and explicit discard reloads once without a stale guard')
}

async function browserTests(app, BrowserWindow, protocol) {
  const mocks = {
    AuthContext: 'export const useAuth = () => window.testAuth',
    ProductSelector: 'export const ProductSelector = ({value, disabled, inputRef}) => <input ref={inputRef} value={value} disabled={disabled} readOnly />',
    PartySelector: 'export const PartySelector = ({value, disabled}) => <input value={value} disabled={disabled} readOnly />'
  }
  const bundle = await require('esbuild').build({entryPoints: [join(__dirname, 'fixtures/unsavedChanges.tsx')],
    bundle: true, platform: 'browser', format: 'iife', jsx: 'automatic', write: false,
    plugins: [{name: 'isolate-lookups', setup(build) {
      build.onResolve({filter: /\/(AuthContext|ProductSelector|PartySelector)$/}, args => ({path: args.path.split('/').at(-1), namespace: 'unsaved-test-mock'}))
      build.onLoad({filter: /.*/, namespace: 'unsaved-test-mock'}, args => ({contents: mocks[args.path], loader: 'tsx', resolveDir: desktopRoot}))
    }}]})
  await app.whenReady()
  protocol.handle('halerp', () => new Response('<!doctype html><html lang="tr"><meta charset="utf-8"><body><div id="root"></div></body></html>', {headers: {'Content-Type': 'text/html'}}))
  const win = new BrowserWindow({show: false, width: 1366, height: 768,
    webPreferences: {nodeIntegration: false, contextIsolation: true, sandbox: true, backgroundThrottling: false}})
  const rendererErrors = []
  win.webContents.on('console-message', event => {if (event.level === 'error') rendererErrors.push(event.message)})
  await win.loadURL('halerp://app/index.html')
  await win.webContents.insertCSS(readFileSync(join(desktopRoot, 'src/renderer/styles/app.css'), 'utf8'))
  await win.webContents.executeJavaScript(bundle.outputFiles[0].text)
  const evaluate = async (fn, ...args) => {
    const result = await win.webContents.executeJavaScript(`(() => { try { return {value: (${fn.toString()})(...${JSON.stringify(args)})} } catch (error) { return {error: error.message} } })()`, true)
    if (result.error) throw new Error(result.error)
    return result.value
  }
  async function until(predicate) {
    const deadline = Date.now() + 3000
    while (Date.now() < deadline) { if (await predicate()) return; await new Promise(resolve => setTimeout(resolve, 20)) }
    throw new Error('Timed out waiting for UI state')
  }
  const state = () => evaluate(() => ({...window.testState, nativeDirty: window.nativeDirty, writes: window.writes}))
  const mount = async path => {await evaluate(path => window.mountUnsavedTest(path), path); await until(async () => (await state()).path === path)}
  const click = (text, scope = '') => evaluate((text, scope) => {
    const root = scope ? document.querySelector(scope) : document
    const element = [...root.querySelectorAll('button,a')].find(e => (e.textContent.trim() === text || e.querySelector('span')?.textContent.trim() === text) && !e.disabled && e.checkVisibility())
    if (!element) throw new Error(`Missing action: ${text}`)
    element.focus(); element.click()
  }, text, scope)
  const field = async (label, value) => {
    // The optional receipt note sits behind a "+ Not ekle" link until it is needed.
    if (label === 'Not' || label === 'Notlar') {
      await evaluate(() => { [...document.querySelectorAll('button')].find(b => b.textContent.trim() === '+ Not ekle')?.click() })
      await new Promise(resolve => setTimeout(resolve, 60))
    }
    return fieldNow(label, value)
  }
  const fieldNow = (label, value) => evaluate((label, value) => {
    const root = document.querySelector('[role="dialog"]') || document
    const input = window.findTestField(label, root)
    if (!input || input.disabled || !input.checkVisibility()) throw new Error(`Missing field: ${label}`)
    input.focus()
    const proto = input instanceof HTMLTextAreaElement ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype
    Object.getOwnPropertyDescriptor(proto, 'value').set.call(input, value)
    input.dispatchEvent(new Event('input', {bubbles: true}))
  }, label, value)
  const fieldValue = label => evaluate(label => window.findTestField(label)?.value, label)
  const noDialog = async () => assert.equal(await evaluate(() => !!document.querySelector('[role="dialog"]')), false)
  const unchanged = async (path, label, value) => {
    await noDialog(); assert.equal((await state()).path, path); assert.equal(await fieldValue(label), value)
    assert.equal((await state()).writes.length, 0)
  }
  async function checkDialog() {
    await until(() => evaluate(() => !!document.querySelector('[role="dialog"]')))
    const dialog = await evaluate(() => {
      const d = document.querySelector('[role="dialog"]')
      return {title: d.querySelector('h2').textContent, body: d.querySelector('.confirm-copy').innerText,
        buttons: [...d.querySelectorAll('button')].map(b => ({text: b.textContent, type: b.type, className: b.className})),
        focus: document.activeElement.textContent}
    })
    assert.equal(dialog.title, 'Kaydedilmemiş değişiklikler')
    assert.equal(dialog.body, 'Kaydedilmemiş değişiklikleriniz var.\nKaydetmeden çıkarsanız bu değişiklikler kaybolacak.')
    assert.deepEqual(dialog.buttons.map(b => b.text), ['Sayfada Kal', 'Kaydetmeden Çık'])
    assert.ok(dialog.buttons[0].className.includes('secondary-button'))
    assert.ok(dialog.buttons[1].className.includes('danger-button'))
    assert.ok(dialog.buttons.every(b => b.type === 'button'))
    assert.equal(dialog.focus, 'Sayfada Kal')
  }
  win.webContents.debugger.attach('1.3')
  await win.webContents.debugger.sendCommand('Emulation.setFocusEmulationEnabled', {enabled: true})
  const key = async (key, code, keyCode, text, modifiers = 0) => {
    await win.webContents.debugger.sendCommand('Input.dispatchKeyEvent', {type: 'keyDown', key, code, windowsVirtualKeyCode: keyCode, text, modifiers})
    await win.webContents.debugger.sendCommand('Input.dispatchKeyEvent', {type: 'keyUp', key, code, windowsVirtualKeyCode: keyCode, modifiers})
  }

  for (const kind of ['customers', 'producers']) {
    for (const [suffix, actions, target] of [
      ['new', ['Vazgeç'], `/app/definitions/${kind}`],
      [`${kind === 'customers' ? 'customer-a' : 'producer-a'}/edit`, ['Vazgeç'], `/app/definitions/${kind}/${kind === 'customers' ? 'customer-a' : 'producer-a'}`]
    ]) {
      for (const action of actions) {
        const path = `/app/definitions/${kind}/${suffix}`
        await mount(path)
        await until(() => evaluate(() => !!window.findTestField('Ad / Unvan *')))
        await field('Ad / Unvan *', 'Korunan form değeri')
        await click(action, '.feature-page'); await checkDialog(); await click('Sayfada Kal')
        await unchanged(path, 'Ad / Unvan *', 'Korunan form değeri')
        await click(action, '.feature-page'); await checkDialog(); await click('Kaydetmeden Çık')
        await until(async () => (await state()).path === target)
        await noDialog(); assert.equal((await state()).writes.length, 0)
      }
    }
    const path = `/app/definitions/${kind}/new`
    await mount(path); await field('Ad / Unvan *', 'Tek gönderim')
    await evaluate(() => {
      window.deferSave = true
      const form = document.querySelector('form.definition-form')
      form.requestSubmit(); form.requestSubmit()
    })
    await until(async () => (await state()).writes.length === 1)
    assert.equal(await evaluate(() => document.querySelector('form.definition-form .primary-button').disabled), true)
    await evaluate(() => document.querySelector('form.definition-form').requestSubmit())
    assert.equal((await state()).writes.length, 1)
    await evaluate(() => window.finishSave())
    await until(async () => (await state()).path === `/app/definitions/${kind}/saved`)
    await noDialog(); assert.equal((await state()).nativeDirty, false)
    await evaluate(target => window.goTo(target), `/app/definitions/${kind}`); await noDialog()

    await mount(path); await field('Ad / Unvan *', 'Yeniden deneme')
    await evaluate(() => { window.failSave = true })
    await click('Kaydet', '.feature-page')
    await until(() => evaluate(() => !!document.querySelector('.page-error')))
    const firstKey = (await state()).writes[0].submissionKey
    assert.ok(firstKey)
    await click('Vazgeç', '.feature-page'); await checkDialog(); await click('Sayfada Kal')
    assert.equal(await fieldValue('Ad / Unvan *'), 'Yeniden deneme')
    await evaluate(() => { window.failSave = false })
    await click('Kaydet', '.feature-page')
    await until(async () => (await state()).path === `/app/definitions/${kind}/saved`)
    assert.equal((await state()).writes.length, 2)
    assert.equal((await state()).writes[1].submissionKey, firstKey)
    await noDialog(); assert.equal((await state()).nativeDirty, false)
    console.log(`PASS renderer: ${kind} create/edit navigation, same-tick submission lock, failed retry and save clearing`)
  }
  if (partiesOnly) {
    assert.deepEqual(rendererErrors, [])
    win.webContents.debugger.detach(); win.destroy(); return
  }

  for (const path of ['/app/receiving/new', '/app/sales/new']) {
    await mount(path)
    await evaluate(() => {
      window.deferSave = true
      const form = document.querySelector('form.feature-page')
      form.requestSubmit(); form.requestSubmit()
    })
    await until(async () => (await state()).writes.length === 1)
    assert.equal(await evaluate(() => document.querySelector('form.feature-page .primary-button').disabled), true)
    await evaluate(() => document.querySelector('form.feature-page').requestSubmit())
    assert.equal((await state()).writes.length, 1)
    await evaluate(() => window.finishSave())
    await until(async () => (await state()).path === path.replace('/new', '/saved'))
    await noDialog()
    console.log(`PASS renderer: ${path} same-tick draft submission remains single`)
  }
  await mount('/app/subscription')
  await until(() => evaluate(() => !!document.querySelector('.subscription-package-card button')))
  await evaluate(() => { document.querySelector('#subscription-packages summary').click() })
  await until(() => evaluate(() => document.querySelector('.subscription-package-card button').checkVisibility()))
  // Choosing a package asks for confirmation first; only the confirmation creates the order.
  await evaluate(() => { document.querySelector('.subscription-package-card button').click() })
  await until(() => evaluate(() => !!document.querySelector('[role="dialog"]')))
  await evaluate(() => {
    window.deferSave = true
    const button = [...document.querySelectorAll('[role="dialog"] button')].find(item => item.textContent.trim() === 'Siparişi oluştur')
    button.click(); button.click()
  })
  await until(async () => (await state()).writes.length === 1)
  assert.equal(await evaluate(() => document.querySelector('.subscription-package-card button').disabled), true)
  await evaluate(() => window.finishSave())
  await until(() => evaluate(() => !!document.querySelector('.subscription-order-card')))
  await mount('/app/subscription')
  await until(() => evaluate(() => !!document.querySelector('.subscription-package-card button')))
  await evaluate(() => { document.querySelector('#subscription-packages summary').click() })
  await until(() => evaluate(() => document.querySelector('.subscription-package-card button').checkVisibility()))
  await evaluate(() => { window.failSave = true })
  await click('Bu paketi seç')
  await until(() => evaluate(() => !!document.querySelector('[role="dialog"]')))
  await click('Siparişi oluştur')
  await until(() => evaluate(() => !!document.querySelector('.page-error')))
  await evaluate(() => { window.failSave = false })
  await click('Bu paketi seç')
  await until(() => evaluate(() => !!document.querySelector('[role="dialog"]')))
  await click('Siparişi oluştur')
  await until(() => evaluate(() => !!document.querySelector('.subscription-order-card')))
  assert.equal((await state()).writes.length, 2)
  console.log('PASS renderer: subscription order same-tick lock and failed retry')
  if (remediationOnly) {
    assert.deepEqual(rendererErrors, [])
    win.webContents.debugger.detach(); win.destroy(); return
  }

  for (const [path, label, cancel, target] of [
    ['/app/receiving/new', 'Not', 'Vazgeç', '/app/receiving'],
    ['/app/receiving/draft/edit', 'Not', 'Vazgeç', '/app/receiving/draft'],
    ['/app/sales/new', 'Notlar', 'Vazgeç', '/app/sales'],
    ['/app/sales/draft/edit', 'Notlar', 'Vazgeç', '/app/sales/draft'],
    ['/app/inventory/adjustments/new', 'Sebep', 'Vazgeç', '/app/inventory'],
    ['/app/platform/organizations/new', 'Organizasyon Adı', 'Listeye Dön', '/app/platform/organizations']
  ]) {
    await mount(path); await field(label, 'Kaydedilmemiş test verisi')
    await until(async () => (await state()).dirty && (await state()).nativeDirty)
    await click(cancel, '.feature-page'); await checkDialog()
    await click('Sayfada Kal'); await unchanged(path, label, 'Kaydedilmemiş test verisi')
    assert.equal((await state()).dirty, true); assert.equal((await state()).nativeDirty, true)
    await click(cancel, '.feature-page'); await checkDialog(); await click('Kaydetmeden Çık')
    await until(async () => (await state()).path === target)
    await noDialog(); assert.equal((await state()).writes.length, 0)
    assert.equal((await state()).dirty, false); assert.equal((await state()).nativeDirty, false)
    await evaluate(() => window.goTo('/app/another-destination')); await noDialog()
    console.log(`PASS renderer: ${path} stays with data or leaves to ${target} without saving or a stale guard`)
  }

  await mount('/app/receiving/new'); await field('Not', 'Korunan değer'); await click('Vazgeç', '.feature-page'); await checkDialog()
  await key('s', 'KeyS', 83, undefined, 2); assert.equal((await state()).writes.length, 0)
  await key('Enter', 'Enter', 13, '\r'); await unchanged('/app/receiving/new', 'Not', 'Korunan değer')
  await click('Vazgeç', '.feature-page'); await checkDialog()
  await key('Escape', 'Escape', 27); await unchanged('/app/receiving/new', 'Not', 'Korunan değer')
  await click('Vazgeç', '.feature-page'); await checkDialog()
  await evaluate(() => document.querySelector('.modal-backdrop').dispatchEvent(new MouseEvent('mousedown', {bubbles: true})))
  await unchanged('/app/receiving/new', 'Not', 'Korunan değer')
  console.log('PASS renderer: safe focus, Enter, Escape and backdrop dismiss preserve data; modal suppresses save shortcuts')

  await click('Satış', '.sidebar'); await checkDialog(); await click('Kaydetmeden Çık')
  await until(async () => (await state()).path === '/app/sales'); assert.equal((await state()).writes.length, 0)
  await mount('/app/receiving/new'); await field('Not', 'Geçmiş testi')
  await evaluate(() => window.goBack()); await checkDialog(); await click('Sayfada Kal')
  await unchanged('/app/receiving/new', 'Not', 'Geçmiş testi')
  await evaluate(() => window.goBack()); await checkDialog(); await click('Kaydetmeden Çık')
  await until(async () => (await state()).path === '/app/return?from=history#row')
  assert.equal((await state()).writes.length, 0)
  console.log('PASS renderer: module links and guarded history back retain the original destination, query and fragment')

  for (const [path, label, saveLabel, target] of [
    ['/app/receiving/new', 'Not', 'Taslağı Kaydet', '/app/receiving/saved'],
    ['/app/sales/new', 'Notlar', 'Taslak Olarak Kaydet', '/app/sales/saved']
  ]) {
    await mount(path); await field(label, 'Kaydedilecek değer'); await click(saveLabel, '.feature-page')
    await until(async () => (await state()).path === target)
    await noDialog(); assert.equal((await state()).writes.length, 1); assert.equal((await state()).nativeDirty, false)
    await click('Satış', '.sidebar'); await noDialog()
    console.log(`PASS renderer: successful ${path} save clears dirty state before navigation`)
  }
  await mount('/app/receiving/new'); await field('Not', 'Başarısız kayıt')
  await evaluate(() => {window.failSave = true}); await click('Taslağı Kaydet', '.feature-page')
  await until(() => evaluate(() => !!document.querySelector('.page-error')))
  await click('Vazgeç', '.feature-page'); await checkDialog(); await click('Sayfada Kal')
  assert.equal(await fieldValue('Not'), 'Başarısız kayıt'); assert.equal((await state()).dirty, true)
  console.log('PASS renderer: failed save keeps the dirty guard and entered data')

  await mount('/app/receiving/new'); await field('Not', 'Anlık kayıt sonrası')
  await evaluate(() => window.clearThenNavigate())
  await until(async () => (await state()).path === '/app/saved-immediately'); await noDialog()
  await mount('/app/receiving/new'); await field('Not', 'Bekleyen kayıt')
  await evaluate(() => {window.deferSave = true}); await click('Taslağı Kaydet', '.feature-page')
  await click('Vazgeç', '.feature-page'); await checkDialog()
  await evaluate(() => window.finishSave())
  await until(async () => (await state()).path === '/app/receiving/saved'); await noDialog()
  console.log('PASS renderer: synchronous dirty clearing and in-flight save completion cannot leave a stale confirmation')

  await mount('/app/notes-test'); await until(() => evaluate(() => document.body.innerText.includes('Kayıtlı başlık')))
  await click('Düzenle', '.notes-list'); await field('Not', 'Düzenlenen not')
  await click('Vazgeç', '[role="dialog"]'); await checkDialog(); await click('Sayfada Kal')
  assert.equal(await fieldValue('Not'), 'Düzenlenen not'); assert.equal((await state()).writes.length, 0)
  await click('Vazgeç', '[role="dialog"]'); await checkDialog(); await key('Escape', 'Escape', 27)
  assert.equal(await fieldValue('Not'), 'Düzenlenen not')
  await click('Vazgeç', '[role="dialog"]'); await checkDialog(); await click('Kaydetmeden Çık')
  await noDialog(); assert.equal((await state()).writes.length, 0); assert.equal((await state()).path, '/app/notes-test')
  await click('Düzenle', '.notes-list'); assert.equal(await fieldValue('Not'), 'Kayıtlı not')
  await click('Vazgeç', '[role="dialog"]'); await noDialog()
  console.log('PASS renderer: note editor shares the confirmation; stay/Escape keep edits, discard closes without save/archive')

  await click('Not Ekle', '.section-heading'); await field('Başlık (isteğe bağlı)', 'Yalnız başlık')
  await click('Vazgeç', '[role="dialog"]'); await checkDialog(); await click('Sayfada Kal')
  assert.equal(await fieldValue('Başlık (isteğe bağlı)'), 'Yalnız başlık')
  await field('Not', 'Yeni not'); await click('Kaydet', '[role="dialog"]')
  await until(() => evaluate(() => !document.querySelector('[role="dialog"]')))
  assert.equal((await state()).writes.length, 1); assert.equal((await state()).writes[0].kind, 'createNote')
  await click('Düzenle', '.notes-list'); await click('Vazgeç', '[role="dialog"]'); await noDialog()
  console.log('PASS renderer: title-only note edits are protected; successful note save and unchanged note close do not prompt')

  assert.deepEqual(rendererErrors, [])
  win.webContents.debugger.detach(); win.destroy()
}
