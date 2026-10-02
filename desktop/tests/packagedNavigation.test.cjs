const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const root = path.resolve(__dirname, '..')

if (process.argv.includes('--packaged-child')) {
  const electron = require('electron'), { app } = electron
  const runtime = process.argv[process.argv.indexOf('--packaged-child') + 1]
  fs.mkdirSync(path.join(runtime, 'profile'), { recursive: true }); app.setPath('userData', path.join(runtime, 'profile'))
  app.disableHardwareAcceleration()
  // Force the missing-configuration flow with an isolated profile; no ambient backend can be contacted.
  process.env.HALERP_API_BASE_URL = ''
  const Module = require('node:module')
  const packageRoot = path.join(root, 'release', 'win-unpacked', 'resources', 'app.asar')
  const main = path.join(packageRoot, 'out', 'main', 'index.js')
  const originalMain = fs.readFileSync(main, 'utf8')
  assert.equal(originalMain, fs.readFileSync(path.join(root, 'out', 'main', 'index.js'), 'utf8'))
  assert.equal(fs.readFileSync(path.join(packageRoot, 'out', 'preload', 'index.js'), 'utf8'), fs.readFileSync(path.join(root, 'out', 'preload', 'index.js'), 'utf8'))
  const rendererHtml = fs.readFileSync(path.join(packageRoot, 'out', 'renderer', 'index.html'), 'utf8')
  assert.equal(rendererHtml, fs.readFileSync(path.join(root, 'out', 'renderer', 'index.html'), 'utf8'))
  const assets = [...rendererHtml.matchAll(/(?:src|href)="(\.\/assets\/[^"\s]+)"/g)]
  assert.ok(assets.length > 0)
  for (const [, asset] of assets) {
    assert.deepEqual(fs.readFileSync(path.join(packageRoot, 'out', 'renderer', asset)), fs.readFileSync(path.join(root, 'out', 'renderer', asset)))
  }
  let window
  class HiddenWindow extends electron.BrowserWindow {
    constructor(options) {
      super({ ...options, show: false }); window = this
      this.webContents.session.webRequest.onBeforeRequest((details, done) => done({ cancel: /^https?:/.test(details.url) }))
    }
    show() {}
  }
  // Only packaging metadata and visibility differ; real protocol, IPC, preload and renderer execute from ASAR.
  const appFacade = new Proxy(app, { get(target, key) {
    if (key === 'isPackaged') return true
    const value = Reflect.get(target, key); return typeof value === 'function' ? value.bind(target) : value
  } })
  let discardPrompts = 0
  const facade = { ...electron, app: appFacade, BrowserWindow: HiddenWindow,
    dialog: { ...electron.dialog, showMessageBoxSync() { discardPrompts++; return 0 } } }
  const instance = new Module(main); instance.filename = main; instance.paths = Module._nodeModulePaths(path.dirname(main))
  const originalRequire = instance.require.bind(instance)
  instance.require = id => id === 'electron' ? facade : originalRequire(id)
  const loaded = new Promise((resolve, reject) => {
    app.once('browser-window-created', (_event, created) => {
      created.webContents.once('did-fail-load', (_event, code, message) => reject(Error(code + ': ' + message)))
      created.webContents.once('did-finish-load', resolve)
    })
  })
  instance._compile(originalMain, main)
  loaded.then(async () => {
    assert.equal(window.webContents.getURL(), 'halerp://app/index.html')
    const preferences = window.webContents.getLastWebPreferences()
    assert.equal(preferences.contextIsolation, true); assert.equal(preferences.nodeIntegration, false)
    assert.equal(preferences.sandbox, true); assert.equal(preferences.webSecurity, true)
    const renderer = await window.webContents.executeJavaScript(`new Promise(resolve=>{const root=document.querySelector('#root');const value=()=>({nodes:root.childElementCount,bridge:typeof window.desktop.runtimeConfig,node:typeof window.require});if(root.childElementCount)resolve(value());else {const observer=new MutationObserver(()=>{if(root.childElementCount){observer.disconnect();resolve(value())}});observer.observe(root,{childList:true})}})`)
    assert.ok(renderer.nodes > 0); assert.equal(renderer.bridge, 'function'); assert.equal(renderer.node, 'undefined')
    for (const url of ['file:///synthetic.html', 'data:text/html,synthetic', 'javascript:void(0)', 'https://unrelated.invalid', 'halerp://other/index.html', 'not a URL']) {
      let blocked = false
      window.webContents.emit('will-navigate', { preventDefault() { blocked = true } }, url)
      assert.equal(blocked, true, url)
    }
    let blocked = false
    window.webContents.emit('will-navigate', { preventDefault() { blocked = true } }, 'halerp://app/index.html#/app')
    assert.equal(blocked, false)
    const configuration = await window.webContents.executeJavaScript('window.desktop.runtimeConfig()')
    assert.equal(configuration.apiBaseUrl, null)
    assert.equal(await window.webContents.executeJavaScript('window.open("halerp://app/index.html") === null'), true)
    // Exercise the actual production sender check without opening a native discard dialog.
    let preventedClose = false
    const closeEvent = { preventDefault() { preventedClose = true } }
    electron.ipcMain.emit('unsaved-changes:set', { sender: {} }, true)
    window.emit('close', closeEvent)
    assert.equal(preventedClose, false); assert.equal(discardPrompts, 0)
    electron.ipcMain.emit('unsaved-changes:set', { sender: window.webContents }, true)
    window.emit('close', closeEvent)
    assert.equal(preventedClose, true); assert.equal(discardPrompts, 1)
    electron.ipcMain.emit('unsaved-changes:set', { sender: window.webContents }, false)
    process.stdout.write('PACKAGED_NAVIGATION_PASS\n'); window.destroy(); app.exit(0)
  }).catch(error => { process.stderr.write(String(error.stack) + '\n'); app.exit(1) })
} else {
  const test = require('node:test')
  test('production ASAR protocol, preload and navigation policy run in a secure hidden window', async () => {
    fs.mkdirSync(path.join(root, 'out'), { recursive: true })
    const runtime = fs.mkdtempSync(path.join(root, 'out', 'wave2-package-'))
    try {
      await new Promise((resolve, reject) => {
        const child = require('node:child_process').spawn(require('electron'), [__filename, '--packaged-child', runtime], { cwd: root, windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] })
        let stdout = '', stderr = ''; child.stdout.on('data', value => { stdout += value }); child.stderr.on('data', value => { stderr += value })
        const timeout = setTimeout(() => { child.kill(); reject(Error('packaged navigation test timeout')) }, 90000)
        child.on('error', error => { clearTimeout(timeout); reject(error) })
        child.on('exit', code => { clearTimeout(timeout); if (code !== 0 || !stdout.includes('PACKAGED_NAVIGATION_PASS')) reject(Error(stderr)); else resolve() })
      })
    } finally {
      assert.ok(path.resolve(runtime).startsWith(path.join(root, 'out') + path.sep))
      fs.rmSync(runtime, { recursive: true, force: true, maxRetries: 3 })
    }
  })
}
