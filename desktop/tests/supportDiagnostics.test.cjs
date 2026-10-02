const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const { join } = require('node:path')
const test = require('node:test')
const vm = require('node:vm')
const esbuild = require('esbuild')
const React = require('react')
const { renderToStaticMarkup } = require('react-dom/server')
const { MemoryRouter } = require('react-router-dom')

const root = join(__dirname, '..')
function bundle(input) {
  return esbuild.buildSync({ ...input, bundle: true, platform: 'node', format: 'cjs', write: false,
    external: ['react', 'react-dom/server', 'react-router-dom', 'electron'] }).outputFiles[0].text
}
const renderer = { exports: {} }
const code = bundle({ stdin: { resolveDir: root, contents: `
  export * from './src/renderer/features/support/diagnostics';
  export * from './src/renderer/features/support/SupportDiagnosticsPage';
  export * from './src/renderer/features/support/SupportPage';
  export * from './src/renderer/features/support/SupportFaqPage';
  export * from './src/renderer/auth/AuthContext';
  export * from './src/renderer/shared/notifications';
  export * from './src/renderer/api/client';` } })
new Function('require', 'module', 'exports', code)(require, renderer, renderer.exports)
const api = renderer.exports
const backend = {
  reachable: true, backendVersion: '2.7.3', organizationId: 'synthetic-organization',
  branch: 'PILOT · Synthetic branch', databaseStatus: 'UP', schemaVersion: '59',
  environment: 'prod', serverTime: '2026-10-01T12:00:00Z', javaVersion: '21.0.12'
}
const desktop = { version: async () => '4.5.6', platform: 'win32' }
const forbidden = {
  password: 'PASSWORD_SENTINEL', accessToken: 'TOKEN_SENTINEL', jwtSecret: 'JWT_SENTINEL',
  databasePassword: 'DB_SENTINEL', apiKey: 'APIKEY_SENTINEL', providerCredentials: 'PROVIDER_SENTINEL',
  privateKey: 'PRIVATEKEY_SENTINEL', environmentVariables: { secret: 'ENV_SENTINEL' },
  configPath: 'C:\\PRIVATE_PATH_SENTINEL', headers: { Authorization: 'HEADER_SENTINEL' }
}
function configure() {
  api.configureApiBaseUrl('http://127.0.0.1:58199')
  api.setAccessToken('synthetic-memory-only-token')
}
async function healthy(t, extra = {}) {
  configure()
  t.mock.method(globalThis, 'fetch', async () => Response.json({ ...backend, ...extra }))
  return api.loadSupportDiagnostics('synthetic-branch', desktop)
}
function render(snapshot) {
  return renderToStaticMarkup(React.createElement(api.DiagnosticsDetails, { snapshot }))
}

test('support navigation exposes Diagnostics while contact and FAQ remain usable', () => {
  const wrap = page => React.createElement(MemoryRouter, null,
    React.createElement(api.AuthProvider, null,
      React.createElement(api.NotificationProvider, null, React.createElement(page))))
  const support = renderToStaticMarkup(wrap(api.SupportPage))
  assert.match(support, /href="\/app\/support\/diagnostics"/)
  assert.match(support, /Bağlantı ve Tanılama/)
  assert.match(support, /Telefon/)
  assert.match(support, /E-posta/)
  assert.match(support, /href="\/app\/support\/faq"/)
  assert.match(renderToStaticMarkup(wrap(api.SupportFaqPage)), /Sık sorulan sorular/)
  const routes = readFileSync(join(root, 'src/renderer/App.tsx'), 'utf8')
  assert.match(routes, /path="support\/diagnostics" element={<SupportDiagnosticsPage/)
})

test('diagnostics uses the authenticated API client and authoritative version bridge', async t => {
  configure()
  let versionCalls = 0
  t.mock.method(globalThis, 'fetch', async (url, init) => {
    assert.equal(url, 'http://127.0.0.1:58199/api/diagnostics?branchId=branch%20%26%20probe')
    assert.equal(init.headers.get('Authorization'), 'Bearer synthetic-memory-only-token')
    return Response.json(backend)
  })
  const snapshot = await api.loadSupportDiagnostics('branch & probe', {
    ...desktop, version: async () => { versionCalls++; return '4.5.6' }
  })
  assert.equal(versionCalls, 1)
  assert.equal(snapshot.connection, 'connected')
  const html = render(snapshot)
  for (const value of ['4.5.6', '2.7.3', 'prod', 'UP', '59', '21.0.12', backend.serverTime, backend.branch]) {
    assert.ok(html.includes(value), value)
  }
  assert.match(html, /Backend bağlantısı başarılı/)
  assert.ok(!JSON.stringify(snapshot).includes('synthetic-memory-only-token'))
})

test('unknown response fields never enter display state or the export payload', async t => {
  const snapshot = await healthy(t, forbidden)
  assert.deepEqual(snapshot.diagnostics.backend, backend)
  const json = JSON.stringify(snapshot.diagnostics)
  const html = render(snapshot)
  assert.deepEqual(JSON.parse(json), snapshot.diagnostics)
  for (const value of Object.values(forbidden).filter(value => typeof value === 'string')) {
    assert.ok(!json.includes(value))
    assert.ok(!html.includes(value))
  }
  assert.deepEqual(Object.keys(snapshot.diagnostics).sort(),
    ['authenticated', 'backend', 'backendHost', 'backendTarget', 'desktopVersion', 'platform'].sort())
})

test('unreachable backend retains local version and a safe useful unavailable view', async t => {
  configure()
  t.mock.method(globalThis, 'fetch', async () => { throw new Error('PASSWORD_SENTINEL') })
  const snapshot = await api.loadSupportDiagnostics(null, desktop)
  assert.equal(snapshot.connection, 'unavailable')
  assert.equal(snapshot.diagnostics.desktopVersion, '4.5.6')
  assert.equal(snapshot.diagnostics.backend.reachable, false)
  assert.equal(snapshot.diagnostics.backend.databaseStatus, null)
  assert.match(render(snapshot), /Sunucuya ulaşılamıyor/)
  assert.ok(!JSON.stringify(snapshot).includes('PASSWORD_SENTINEL'))
})

test('diagnostic HTTP failure never displays or exports raw server error content', async t => {
  configure()
  t.mock.method(globalThis, 'fetch', async () => Response.json({ message: 'TOKEN_SENTINEL', ...forbidden }, { status: 503 }))
  const snapshot = await api.loadSupportDiagnostics(null, desktop)
  assert.equal(snapshot.connection, 'failed')
  assert.equal(snapshot.diagnostics.backend.reachable, null)
  assert.match(render(snapshot), /Tanılama bilgileri alınamadı/)
  assert.ok(!JSON.stringify(snapshot).includes('SENTINEL'))
})

test('malformed diagnostics and version bridge failure remain safe', async t => {
  configure()
  t.mock.method(globalThis, 'fetch', async () => Response.json({ password: 'PASSWORD_SENTINEL' }))
  const snapshot = await api.loadSupportDiagnostics(null, {
    ...desktop, version: async () => { throw new Error('VERSION_SECRET_SENTINEL') }
  })
  assert.equal(snapshot.connection, 'failed')
  assert.equal(snapshot.diagnostics.desktopVersion, null)
  assert.match(render(snapshot), /Alınamadı/)
  assert.ok(!JSON.stringify(snapshot).includes('SENTINEL'))
})

test('unsafe backend targets are excluded from support information', async t => {
  t.mock.method(globalThis, 'fetch', async () => Response.json(backend))
  for (const target of ['https://user:PASSWORD_SENTINEL@example.invalid', 'https://example.invalid?token=TOKEN_SENTINEL']) {
    api.configureApiBaseUrl(target)
    const snapshot = await api.loadSupportDiagnostics(null, desktop)
    assert.equal(snapshot.diagnostics.backendTarget, null)
    assert.equal(snapshot.diagnostics.backendHost, null)
    assert.ok(!JSON.stringify(snapshot).includes('SENTINEL'))
  }
})

test('export uses the existing bridge; cancellation and failure retain diagnostics', async t => {
  const { diagnostics } = await healthy(t)
  const original = JSON.stringify(diagnostics)
  let calls = 0
  const bridge = { exportSupportInfo: async value => { calls++; assert.deepEqual(value, diagnostics); return true } }
  assert.equal(await api.exportSupportDiagnostics(diagnostics, bridge), 'saved')
  assert.equal(calls, 1)
  assert.equal(await api.exportSupportDiagnostics(diagnostics, { exportSupportInfo: async () => false }), 'cancelled')
  assert.equal(await api.exportSupportDiagnostics(diagnostics, { exportSupportInfo: async () => { throw new Error('PRIVATE_PATH_SENTINEL') } }), 'failed')
  assert.equal(JSON.stringify(diagnostics), original)
})

async function mainHarness() {
  const handlers = new Map(), writes = [], windows = []
  const fileIo = { readFile: async () => '', writeFile: async (...args) => writes.push(args) }
  let ready
  const electron = {
    app: { isPackaged: true, whenReady: () => ({ then: fn => { ready = fn } }),
      on() {}, getVersion: () => '4.5.6' },
    protocol: { registerSchemesAsPrivileged() {}, handle() {} },
    ipcMain: { handle: (name, fn) => handlers.set(name, fn), on() {} },
    dialog: { showSaveDialog: async () => ({ canceled: false, filePath: 'synthetic-support.json' }) },
    BrowserWindow: class {
      constructor(options) { windows.push(options); this.webContents = { setWindowOpenHandler() {}, on() {} } }
      once() {} on() {} loadURL() { return Promise.resolve() }
    }
  }
  const module = { exports: {} }
  const requireStub = name => name === 'electron' ? electron
    : name === 'node:fs/promises' ? fileIo
      : name === 'node:os' ? { hostname: () => 'synthetic-host', type: () => 'Windows_NT', release: () => 'synthetic' }
        : require(name)
  vm.runInNewContext(bundle({ entryPoints: [join(root, 'src/main/index.ts')] }), {
    require: requireStub, module, exports: module.exports, process: { platform: 'win32', arch: 'x64', env: {} },
    __dirname: 'synthetic-main', URL, Response, console
  })
  await ready()
  return { electron, handlers, writes, windows, fileIo }
}

test('existing main export handler writes valid allow-listed JSON and preserves window security', async () => {
  const { handlers, writes, windows } = await mainHarness()
  assert.equal(await handlers.get('support:export')(null, {
    desktopVersion: '4.5.6', platform: 'win32', ...forbidden, backend: { ...backend, ...forbidden }
  }), true)
  assert.equal(writes.length, 1)
  const output = JSON.parse(writes[0][1])
  assert.equal(output.desktopVersion, '4.5.6')
  assert.deepEqual(output.diagnostics.backend, backend)
  assert.ok(!writes[0][1].includes('SENTINEL'))
  assert.equal(writes[0][2].flag, 'wx')
  assert.equal(windows[0].webPreferences.contextIsolation, true)
  assert.equal(windows[0].webPreferences.nodeIntegration, false)
  assert.equal(windows[0].webPreferences.sandbox, true)
  assert.equal(windows[0].webPreferences.webSecurity, true)
})

test('existing export handler cancellation writes nothing; write failure is safely handled by renderer', async () => {
  const { electron, handlers, writes, fileIo } = await mainHarness()
  const bridge = { exportSupportInfo: payload => handlers.get('support:export')(null, payload) }
  electron.dialog.showSaveDialog = async () => ({ canceled: true })
  assert.equal(await api.exportSupportDiagnostics({ backend }, bridge), 'cancelled')
  assert.equal(writes.length, 0)
  electron.dialog.showSaveDialog = async () => ({ canceled: false, filePath: 'synthetic-support.json' })
  fileIo.writeFile = async () => { throw new Error('PRIVATE_PATH_SENTINEL') }
  assert.equal(await api.exportSupportDiagnostics({ backend }, bridge), 'failed')
  assert.equal(writes.length, 0)
})

test('renderer wiring handles outcomes without Node/filesystem privileges or token persistence', () => {
  const page = readFileSync(join(root, 'src/renderer/features/support/SupportDiagnosticsPage.tsx'), 'utf8')
  const support = readFileSync(join(root, 'src/renderer/features/support/diagnostics.ts'), 'utf8')
  assert.match(page, /loadSupportDiagnostics\(branchId, window\.desktop\)/)
  assert.match(page, /exportSupportDiagnostics\(snapshot\.diagnostics, window\.desktop\)/)
  assert.match(page, /outcome === 'saved'/)
  assert.match(page, /outcome === 'failed'.*notify\.error/)
  assert.doesNotMatch(page + support, /window\.require|node:fs|localStorage|sessionStorage|0\.1\.0/)
  const preload = readFileSync(join(root, 'src/preload/index.ts'), 'utf8')
  assert.match(preload, /exportSupportInfo:.*ipcRenderer\.invoke\('support:export', diagnostics\)/)
})
