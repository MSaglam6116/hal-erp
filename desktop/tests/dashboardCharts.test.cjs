const assert = require('node:assert/strict')
const { mkdtempSync, readFileSync, rmSync, writeFileSync } = require('node:fs')
const { tmpdir } = require('node:os')
const { basename, dirname, join, resolve } = require('node:path')

// Renders the home-page charts in Chromium with real data and checks the geometry the user actually sees:
// the series draw inside the plot area, the legend names every series, the tooltip follows the pointer,
// and the same numbers are available as a table.
if (!process.versions.electron) {
  const profile = mkdtempSync(join(tmpdir(), 'hal-erp-charts-'))
  try {
    const result = require('node:child_process').spawnSync(require('electron'), [__filename, profile], { stdio: 'inherit', windowsHide: true, timeout: 90000 })
    if (result.error) throw result.error
    process.exitCode = result.status ?? 1
  } finally {
    assert.equal(dirname(resolve(profile)), resolve(tmpdir()))
    assert.ok(basename(profile).startsWith('hal-erp-charts-'))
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
    const bundle = await require('esbuild').build({
      stdin: { resolveDir: root, loader: 'tsx', contents: `
        import React from 'react'
        import { createRoot } from 'react-dom/client'
        import { flushSync } from 'react-dom'
        import { TrendChart, compactMoney, niceMax } from './src/renderer/features/dashboard/components/TrendChart'
        import { BarList } from './src/renderer/features/dashboard/components/BarList'
        const dates = Array.from({ length: 30 }, (_, i) => { const d = new Date(2026, 7, 23 + i); return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0') })
        const sales = dates.map((_, i) => (i % 7 === 3 ? 0 : 2500 + ((i * 937) % 6400)))
        const receipts = dates.map((_, i) => (i % 5 === 1 ? 0 : 4000 + ((i * 1523) % 11000)))
        window.helpers = { compactMoney, niceMax }
        flushSync(() => createRoot(document.getElementById('root')).render(
          <div style={{ display: 'grid', gap: 16, padding: 16, width: 980 }}>
            <div className="dashboard-panel"><TrendChart title="Satış ve mal kabul" dates={dates} series={[
              { key: 'sales', label: 'Satış', color: '--series-1', values: sales }, { key: 'receipts', label: 'Mal kabul (üretici alacağı)', color: '--series-2', values: receipts }]} /></div>
            <div className="dashboard-panel"><BarList title="En çok satan ürünler · son 30 gün" items={[
              { id: 'a', label: 'Domates (sofralık)', value: 7700 }, { id: 'b', label: 'Biber (çarliston)', value: 1380 }, { id: 'c', label: 'Salatalık (silor)', value: 640 }]} /></div>
          </div>))
      `, sourcefile: 'charts-entry.tsx' },
      bundle: true, write: false, platform: 'browser', format: 'iife', jsx: 'automatic', target: 'chrome120', logLevel: 'silent'
    })
    const css = readFileSync(join(root, 'src/renderer/styles/app.css'), 'utf8')
    const html = `<!doctype html><html><head><meta charset="utf-8"><style>${css}</style></head><body><div id="root"></div><script>${bundle.outputFiles[0].text.replace(/<\/script/g, '<\\/script')}</script></body></html>`
    const window = new BrowserWindow({ show: false, width: 1040, height: 900, webPreferences: { sandbox: true } })
    const page = join(process.argv[2], 'charts.html')
    writeFileSync(page, html)
    await window.loadFile(page)
    await new Promise(resolvePromise => setTimeout(resolvePromise, 400))

    const report = await window.webContents.executeJavaScript(`(() => {
      const svg = document.querySelector('.trend-frame svg'); const box = svg.getBoundingClientRect()
      const lines = [...svg.querySelectorAll('polyline')].map(line => { const b = line.getBoundingClientRect(); return { left: b.left - box.left, right: box.right - b.right, top: b.top - box.top, bottom: box.bottom - b.bottom } })
      return {
        lines, legend: [...document.querySelectorAll('.trend-legend li')].map(li => li.textContent),
        ticks: [...svg.querySelectorAll('.trend-tick')].map(t => t.textContent),
        rows: document.querySelectorAll('.trend-table tbody tr').length, footer: document.querySelector('.trend-table tfoot')?.textContent,
        bars: [...document.querySelectorAll('.bar-fill')].map(b => Math.round(b.getBoundingClientRect().width)),
        helpers: [window.helpers.compactMoney(0), window.helpers.compactMoney(950), window.helpers.compactMoney(12500), window.helpers.compactMoney(2400000), window.helpers.niceMax(0), window.helpers.niceMax(9300), window.helpers.niceMax(16200)]
      }
    })()`)
    assert.equal(report.lines.length, 2, 'both series are drawn')
    for (const line of report.lines) assert.ok(line.left >= 0 && line.right >= 0 && line.top >= 0 && line.bottom >= 0, 'lines stay inside the chart frame')
    assert.deepEqual(report.legend, ['Satış', 'Mal kabul (üretici alacağı)'])
    assert.ok(report.ticks[0].includes('0') && report.ticks.some(text => /bin/.test(text)), 'axis uses compact money labels')
    assert.equal(report.rows, 30, 'the table view lists every day')
    assert.match(report.footer, /Toplam/)
    assert.ok(report.bars[0] > report.bars[1] && report.bars[1] > report.bars[2], 'bars are proportional to their values')
    assert.deepEqual(report.helpers, ['0', '950', '12,5 bin', '2,4 Mn', 1, 10000, 20000])

    // Hover: the tooltip follows the pointer and names both series.
    const target = await window.webContents.executeJavaScript(`(() => { const rect = document.querySelector('.trend-frame svg rect[fill="transparent"]').getBoundingClientRect(); return { x: rect.left + rect.width / 2, y: rect.top + rect.height / 2 } })()`)
    window.webContents.sendInputEvent({ type: 'mouseMove', x: Math.round(target.x), y: Math.round(target.y) })
    await new Promise(resolvePromise => setTimeout(resolvePromise, 200))
    const tooltip = await window.webContents.executeJavaScript(`document.querySelector('.trend-tooltip')?.textContent ?? ''`)
    assert.match(tooltip, /Satış/); assert.match(tooltip, /Mal kabul/); assert.match(tooltip, /TL/)

    if (process.env.PNG_OUT) writeFileSync(process.env.PNG_OUT, (await window.webContents.capturePage()).toPNG())
    console.log('PASS: dashboard charts render inside their frame, show legend, tooltip and table view')
    window.destroy()
  }
}
