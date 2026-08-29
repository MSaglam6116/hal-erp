import { app, BrowserWindow, dialog, ipcMain } from 'electron'
import { join } from 'node:path'

const isDevelopment = !app.isPackaged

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

  const confirmDiscard = (): boolean => dialog.showMessageBoxSync(window, {
    type: 'warning', title: 'Kaydedilmemiş değişiklikler',
    message: 'Kaydedilmemiş değişiklikler var. Sayfadan ayrılırsanız değişiklikler kaybolacak.',
    buttons: ['Sayfada Kal', 'Değişiklikleri Kaybet'], defaultId: 0, cancelId: 0, noLink: true
  }) === 1

  window.once('ready-to-show', () => window.show())
  window.webContents.setWindowOpenHandler(() => ({ action: 'deny' }))
  ipcMain.on('unsaved-changes:set', (event, dirty: unknown) => {
    if (event.sender === window.webContents && typeof dirty === 'boolean') hasUnsavedChanges = dirty
  })
  window.on('close', event => {
    if (!hasUnsavedChanges || allowClose) return
    event.preventDefault()
    if (confirmDiscard()) { allowClose = true; window.close() }
  })
  window.on('closed', () => ipcMain.removeAllListeners('unsaved-changes:set'))
  window.webContents.on('before-input-event', (event, input) => {
    const reload = input.type === 'keyDown' && (input.key === 'F5'
      || ((input.control || input.meta) && input.key.toLowerCase() === 'r'))
    if (!hasUnsavedChanges || !reload) return
    event.preventDefault()
    if (confirmDiscard()) { hasUnsavedChanges = false; window.webContents.reload() }
  })
  window.webContents.on('will-navigate', (event, url) => {
    const allowedUrl = isDevelopment ? process.env.ELECTRON_RENDERER_URL : undefined
    if ((allowedUrl && new URL(url).origin === new URL(allowedUrl).origin)
        || (!allowedUrl && new URL(url).protocol === 'file:')) return
    event.preventDefault()
  })

  if (isDevelopment && process.env.ELECTRON_RENDERER_URL) {
    void window.loadURL(process.env.ELECTRON_RENDERER_URL)
    window.webContents.openDevTools({ mode: 'detach' })
  } else {
    void window.loadFile(join(__dirname, '../renderer/index.html'))
  }
}

app.whenReady().then(() => {
  ipcMain.handle('app:version', () => app.getVersion())
  createWindow()
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow()
  })
})

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit()
})
