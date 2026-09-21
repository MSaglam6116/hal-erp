import { app, BrowserWindow, dialog, ipcMain, net, protocol, shell } from 'electron'
import { readFile, writeFile } from 'node:fs/promises'
import { hostname, release, type } from 'node:os'
import { isAbsolute, join, relative, resolve } from 'node:path'
import { pathToFileURL } from 'node:url'
import { buildMailtoUrl } from '../shared/mailto'
import { MAX_CSV_CHARS, pdfOptions, safeFileName } from '../shared/documentExport'
import { unsavedChangesCopy } from '../shared/unsavedChanges'

const isDevelopment = !app.isPackaged

protocol.registerSchemesAsPrivileged([{
  scheme: 'halerp',
  privileges: { standard: true, secure: true, supportFetchAPI: true, corsEnabled: true, codeCache: true }
}])

async function registerApplicationProtocol(): Promise<void> {
  const rendererRoot = resolve(__dirname, '../renderer')
  await protocol.handle('halerp', async request => {
    const url = new URL(request.url)
    if (url.host !== 'app') return new Response('Not found', { status: 404 })
    let requestedPath: string
    try { requestedPath = decodeURIComponent(url.pathname === '/' ? '/index.html' : url.pathname) }
    catch { return new Response('Bad request', { status: 400 }) }
    const filePath = resolve(rendererRoot, `.${requestedPath}`)
    const relativePath = relative(rendererRoot, filePath)
    if (!relativePath || relativePath.startsWith('..') || isAbsolute(relativePath)) {
      return new Response('Bad request', { status: 400 })
    }
    if (relativePath === 'index.html') return serveIndexWithScopedCsp(filePath)
    return net.fetch(pathToFileURL(filePath).toString())
  })
}

/**
 * The renderer may only talk to its own origin and the configured backend. The static meta tag keeps a permissive
 * connect-src for the development server; the packaged app narrows it to the exact API origin here.
 */
async function serveIndexWithScopedCsp(filePath: string): Promise<Response> {
  const html = await readFile(filePath, 'utf8')
  let apiOrigin = ''
  try {
    const configuration = await runtimeConfiguration()
    if (configuration.apiBaseUrl) apiOrigin = new URL(configuration.apiBaseUrl).origin
  } catch { /* An invalid configuration is reported by the startup page; connect stays restricted to 'self'. */ }
  const connect = `connect-src 'self'${apiOrigin ? ` ${apiOrigin}` : ''};`
  return new Response(html.replace(/connect-src [^;]*;/, connect), { headers: { 'content-type': 'text/html; charset=utf-8' } })
}

interface RuntimeConfiguration {
  apiBaseUrl: string | null
  source: 'environment' | 'file' | 'development-default' | 'missing'
  configPath: string
  error: string | null
}

function safeSupportDiagnostics(input: unknown): Record<string, unknown> {
  if (!input || typeof input !== 'object' || Array.isArray(input)) return {}
  const source = input as Record<string, unknown>
  const result: Record<string, unknown> = {}
  for (const key of ['desktopVersion', 'backendTarget', 'backendHost', 'authenticated', 'platform']) {
    if (typeof source[key] === 'string' || typeof source[key] === 'boolean') result[key] = source[key]
  }
  if (source.backend && typeof source.backend === 'object' && !Array.isArray(source.backend)) {
    const backend = source.backend as Record<string, unknown>
    const safeBackend: Record<string, unknown> = {}
    for (const key of ['reachable', 'backendVersion', 'organizationId', 'branch', 'databaseStatus', 'schemaVersion', 'environment', 'serverTime', 'javaVersion']) {
      if (typeof backend[key] === 'string' || typeof backend[key] === 'boolean' || backend[key] === null) safeBackend[key] = backend[key]
    }
    result.backend = safeBackend
  }
  return result
}

async function runtimeConfiguration(): Promise<RuntimeConfiguration> {
  const configPath = join(app.getPath('userData'), 'config.json')
  let candidate = process.env.HALERP_API_BASE_URL?.trim() ?? ''
  let source: RuntimeConfiguration['source'] = candidate ? 'environment' : 'missing'

  if (!candidate) {
    try {
      const parsed = JSON.parse(await readFile(configPath, 'utf8')) as { apiBaseUrl?: unknown }
      if (typeof parsed.apiBaseUrl === 'string') candidate = parsed.apiBaseUrl.trim()
      if (candidate) source = 'file'
    } catch (error) {
      const code = (error as NodeJS.ErrnoException).code
      if (code !== 'ENOENT') {
        return { apiBaseUrl: null, source: 'missing', configPath, error: 'HAL ERP bağlantı yapılandırması okunamadı.' }
      }
    }
  }

  if (!candidate && isDevelopment) {
    candidate = 'http://localhost:8080'
    source = 'development-default'
  }
  if (!candidate) {
    return { apiBaseUrl: null, source: 'missing', configPath, error: 'Backend adresi yapılandırılmamış.' }
  }

  try {
    const url = new URL(candidate)
    const isLoopback = url.hostname === 'localhost' || url.hostname === '127.0.0.1' || url.hostname === '[::1]'
    if ((url.protocol !== 'https:' && !(url.protocol === 'http:' && isLoopback))
        || url.username || url.password || url.search || url.hash) throw new Error('unsafe URL')
    return { apiBaseUrl: url.toString().replace(/\/$/, ''), source, configPath, error: null }
  } catch {
    return { apiBaseUrl: null, source, configPath, error: 'Backend adresi geçersiz veya güvenli değil. Uzak sunucular HTTPS kullanmalıdır.' }
  }
}

function createWindow(): void {
  let hasUnsavedChanges = false
  let allowClose = false
  const window = new BrowserWindow({
    width: 1280,
    height: 800,
    minWidth: 1024,
    minHeight: 680,
    show: false,
    title: 'HAL ERP',
    webPreferences: {
      preload: join(__dirname, '../preload/index.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webSecurity: true
    }
  })

  const confirmDiscard = (closing: boolean): boolean => dialog.showMessageBoxSync(window, {
    type: 'warning', title: unsavedChangesCopy.title,
    message: unsavedChangesCopy.message, detail: unsavedChangesCopy.detail,
    buttons: [closing ? unsavedChangesCopy.stayInApplication : unsavedChangesCopy.stay, unsavedChangesCopy.leave],
    defaultId: 0, cancelId: 0, noLink: true
  }) === 1

  window.once('ready-to-show', () => window.show())
  window.webContents.setWindowOpenHandler(() => ({ action: 'deny' }))
  ipcMain.on('unsaved-changes:set', (event, dirty: unknown) => {
    if (event.sender === window.webContents && typeof dirty === 'boolean') hasUnsavedChanges = dirty
  })
  window.on('close', event => {
    if (!hasUnsavedChanges || allowClose) return
    event.preventDefault()
    if (confirmDiscard(true)) { allowClose = true; window.close() }
  })
  window.on('closed', () => ipcMain.removeAllListeners('unsaved-changes:set'))
  window.webContents.on('before-input-event', (event, input) => {
    const reload = input.type === 'keyDown'
      && (input.control || input.meta) && input.key.toLowerCase() === 'r'
    if (!hasUnsavedChanges || !reload) return
    event.preventDefault()
    if (confirmDiscard(false)) { hasUnsavedChanges = false; window.webContents.reload() }
  })
  window.webContents.on('will-navigate', (event, url) => {
    const allowedUrl = isDevelopment ? process.env.ELECTRON_RENDERER_URL : 'halerp://app'
    if ((allowedUrl && new URL(url).origin === new URL(allowedUrl).origin)
        || (!allowedUrl && new URL(url).protocol === 'file:')) return
    event.preventDefault()
  })

  if (isDevelopment && process.env.ELECTRON_RENDERER_URL) {
    void window.loadURL(process.env.ELECTRON_RENDERER_URL)
    window.webContents.openDevTools({ mode: 'detach' })
  } else {
    void window.loadURL('halerp://app/index.html')
  }
}

app.whenReady().then(async () => {
  if (!isDevelopment) await registerApplicationProtocol()
  ipcMain.handle('app:version', () => app.getVersion())
  ipcMain.handle('support:compose-mail', async (_event, address: unknown, subject: unknown, body: unknown) => {
    const url = buildMailtoUrl(address, subject, body)
    if (!url) return false
    try { await shell.openExternal(url); return true } catch { return false }
  })
  // Documents: the page being shown is printed to a real PDF (print stylesheet, A4, page numbers) or a CSV is written.
  ipcMain.handle('document:save-pdf', async (event, fileName: unknown, landscape: unknown) => {
    const owner = BrowserWindow.fromWebContents(event.sender)
    if (!owner) return 'failed'
    const target = await dialog.showSaveDialog(owner, { title: 'PDF olarak kaydet', defaultPath: safeFileName(fileName, 'pdf'), filters: [{ name: 'PDF', extensions: ['pdf'] }] })
    if (target.canceled || !target.filePath) return 'cancelled'
    try { await writeFile(target.filePath, await owner.webContents.printToPDF(pdfOptions(landscape === true))); return 'saved' } catch { return 'failed' }
  })
  ipcMain.handle('document:save-csv', async (event, fileName: unknown, content: unknown) => {
    const owner = BrowserWindow.fromWebContents(event.sender)
    if (!owner || typeof content !== 'string' || content.length > MAX_CSV_CHARS) return 'failed'
    const target = await dialog.showSaveDialog(owner, { title: 'CSV olarak kaydet', defaultPath: safeFileName(fileName, 'csv'), filters: [{ name: 'CSV', extensions: ['csv'] }] })
    if (target.canceled || !target.filePath) return 'cancelled'
    try { await writeFile(target.filePath, content, 'utf8'); return 'saved' } catch { return 'failed' }
  })
  ipcMain.handle('app:runtime-config', () => runtimeConfiguration())
  ipcMain.handle('support:export', async (_event, diagnostics: Record<string, unknown>) => {
    const result = await dialog.showSaveDialog({
      title: 'Destek bilgisini kaydet',
      defaultPath: `HAL-ERP-support-${new Date().toISOString().replace(/[:.]/g, '-')}.json`,
      filters: [{ name: 'JSON', extensions: ['json'] }]
    })
    if (result.canceled || !result.filePath) return false
    const safeBundle = {
      collectedAt: new Date().toISOString(),
      desktopVersion: app.getVersion(),
      runtime: { platform: process.platform, architecture: process.arch, osType: type(), osRelease: release(), hostName: hostname() },
      diagnostics: safeSupportDiagnostics(diagnostics)
    }
    await writeFile(result.filePath, `${JSON.stringify(safeBundle, null, 2)}\n`, { encoding: 'utf8', flag: 'wx' })
    return true
  })
  createWindow()
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow()
  })
})

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit()
})
