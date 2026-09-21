const assert = require('node:assert/strict')
const { mkdtempSync, readFileSync, rmSync, writeFileSync } = require('node:fs')
const { tmpdir } = require('node:os')
const { basename, dirname, join, resolve } = require('node:path')

// Produces a real PDF from a page shaped like the app (sidebar + content) with the app's own print stylesheet,
// and checks the print layout: chrome hidden, letterhead shown, long tables spill onto more pages instead of being clipped.
if (!process.versions.electron) {
  const profile = mkdtempSync(join(tmpdir(), 'hal-erp-pdf-export-'))
  try {
    const result = require('node:child_process').spawnSync(require('electron'), [__filename, profile], { stdio: 'inherit', windowsHide: true, timeout: 90000 })
    if (result.error) throw result.error
    process.exitCode = result.status ?? 1
  } finally {
    assert.equal(dirname(resolve(profile)), resolve(tmpdir()))
    assert.ok(basename(profile).startsWith('hal-erp-pdf-export-'))
    rmSync(profile, { recursive: true, force: true, maxRetries: 3 })
  }
} else {
  const { app, BrowserWindow } = require('electron')
  app.setPath('userData', process.argv[2])
  app.disableHardwareAcceleration()
  run().then(() => app.exit(0)).catch(error => { console.error(error); app.exit(1) })

  async function run() {
    await app.whenReady()
    const root = resolve(__dirname, '..')
    const bundled = require('esbuild').buildSync({ entryPoints: [join(root, 'src/shared/documentExport.ts')], bundle: true, format: 'cjs', platform: 'node', write: false }).outputFiles[0].text
    const moduleShim = { exports: {} }
    new Function('module', 'exports', bundled)(moduleShim, moduleShim.exports)
    const { pdfOptions } = moduleShim.exports

    const css = readFileSync(join(root, 'src/renderer/styles/app.css'), 'utf8')
    const rows = Array.from({ length: Number(process.env.ROWS || 160) }, (_, index) => `<tr><td>${index + 1}</td><td>Ürün ${index + 1}</td><td>Şube Çıkışı</td><td>${(index * 12.5).toFixed(2)}</td></tr>`).join('')
    const html = `<!doctype html><html><head><meta charset="utf-8"><style>${css}</style></head><body><div id="root">
      <div class="app-layout"><aside class="sidebar"><nav>Ana menü</nav></aside>
        <section class="workspace"><header class="topbar">Üst bar</header>
          <main class="content-area"><div class="feature-page">
            <div class="print-letterhead"><div class="print-brand"><strong>HAL ERP</strong><span>Test Organizasyon</span></div><div class="print-title"><strong>Stok Listesi</strong></div></div>
            <header class="page-header"><h1>Stok</h1><div class="toolbar-actions"><button>Dışa aktar</button></div></header>
            <section class="table-card table-scroll"><table class="data-table"><thead><tr><th>No</th><th>Ürün</th><th>Birim</th><th>Miktar</th></tr></thead><tbody>${rows}</tbody></table></section>
            <section class="print-signatures"><div class="print-signature"><strong>Teslim eden</strong><small>Satıcı</small><dl><div><dt>Ad Soyad</dt><dd>Test Admin</dd></div><div><dt>İmza / Kaşe</dt><dd></dd></div><div><dt>Tarih</dt><dd></dd></div></dl></div><div class="print-signature"><strong>Teslim alan</strong><small>Müşteri</small><dl><div><dt>Ad Soyad</dt><dd></dd></div><div><dt>İmza / Kaşe</dt><dd></dd></div><div><dt>Tarih</dt><dd></dd></div></dl></div></section>
          </div></main></section></div></div></body></html>`

    const window = new BrowserWindow({ show: false, width: 1280, height: 900, webPreferences: { sandbox: true } })
    await window.loadURL(`data:text/html;charset=utf-8,${encodeURIComponent(html)}`)

    // Print media: the application chrome disappears and the letterhead appears.
    window.webContents.debugger.attach('1.3')
    await window.webContents.debugger.sendCommand('Emulation.setEmulatedMedia', { media: 'print' })
    const styles = await window.webContents.executeJavaScript(`(() => {
      const display = selector => getComputedStyle(document.querySelector(selector)).display
      return { sidebar: display('.sidebar'), topbar: display('.topbar'), toolbar: display('.toolbar-actions'), letterhead: display('.print-letterhead'), layout: display('.app-layout'), signatures: display('.print-signatures') }
    })()`)
    assert.equal(styles.sidebar, 'none')
    assert.equal(styles.topbar, 'none')
    assert.equal(styles.toolbar, 'none')
    assert.equal(styles.letterhead, 'flex')
    assert.equal(styles.layout, 'block')
    assert.equal(styles.signatures, 'grid')
    if (process.env.DEBUG_WIDTHS) console.log(JSON.stringify(await window.webContents.executeJavaScript(`[...document.querySelectorAll('.app-layout,.workspace,.content-area,.feature-page,.print-letterhead,.table-card,table')].map(e => [e.className || e.tagName, e.scrollWidth, e.getBoundingClientRect().width])`)))
    if (process.env.PNG_OUT) { window.setContentSize(794, 700); writeFileSync(process.env.PNG_OUT, (await window.webContents.capturePage()).toPNG()) }
    await window.webContents.debugger.sendCommand('Emulation.setEmulatedMedia', { media: '' })
    window.webContents.debugger.detach()

    const pdf = await window.webContents.printToPDF(pdfOptions(false))
    assert.equal(pdf.subarray(0, 5).toString('latin1'), '%PDF-', 'a real PDF is produced')
    const pages = (pdf.toString('latin1').match(/\/Type\s*\/Page[^s]/g) ?? []).length
    assert.ok(process.env.ROWS || pages >= 3, `160 table rows must continue over several pages, got ${pages}`)

    if (process.env.PDF_OUT) writeFileSync(process.env.PDF_OUT, pdf)
    const landscape = await window.webContents.printToPDF(pdfOptions(true))
    assert.equal(landscape.subarray(0, 5).toString('latin1'), '%PDF-')
    console.log(`PASS: real PDF (${pdf.length} bytes, ${pages} pages), print layout hides the chrome and shows the letterhead`)
    window.destroy()
  }
}
