const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const root = path.resolve(__dirname, '..')

if (process.argv.includes('--pdf-child')) {
  const { app, BrowserWindow } = require('electron')
  const runtime = process.argv.at(-1)
  app.setPath('userData', path.join(runtime, 'profile'))
  app.disableHardwareAcceleration()
  app.whenReady().then(async () => {
    const win = new BrowserWindow({ show: false, width: 794, height: 1123,
      webPreferences: { sandbox: true, contextIsolation: true, nodeIntegration: false } })
    win.webContents.session.webRequest.onBeforeRequest((details, done) => done({ cancel: /^https?:/.test(details.url) }))
    await win.loadURL('data:text/html,<html><body><div id="root"></div></body></html>')
    await win.webContents.insertCSS(fs.readFileSync(path.join(root, 'src/renderer/styles/app.css'), 'utf8'))
    await win.webContents.executeJavaScript(fs.readFileSync(path.join(runtime, 'renderer.js'), 'utf8'))
    win.webContents.debugger.attach('1.3')
    await win.webContents.debugger.sendCommand('Emulation.setDeviceMetricsOverride', { width: 794, height: 1123, deviceScaleFactor: 1, mobile: false })
    const results = []
    for (const kind of ['products', 'sales']) {
      try {
        await win.webContents.debugger.sendCommand('Emulation.setEmulatedMedia', { media: 'screen' })
        await win.webContents.executeJavaScript('window.prepareProfitability(' + JSON.stringify(kind) + ')')
        const screenOverflow = await win.webContents.executeJavaScript('getComputedStyle(document.querySelector(".report-summary")).overflowX')
        assert.equal(screenOverflow, 'auto', 'narrow-screen interactive scrolling remains available')
        await win.webContents.debugger.sendCommand('Emulation.setEmulatedMedia', { media: 'print' })
        const layout = await win.webContents.executeJavaScript(`(() => {
          const summary = document.querySelector('.report-summary'), bounds = summary.getBoundingClientRect();
          return { overflow: getComputedStyle(summary).overflowX, wrap: getComputedStyle(summary).flexWrap,
            clientWidth: summary.clientWidth, scrollWidth: summary.scrollWidth,
            kpis: [...summary.children].map(element => { const box = element.getBoundingClientRect(); return {
              text: element.innerText, inside: box.left >= bounds.left && box.right <= bounds.right + 1, top: box.top }; }),
            headers: document.querySelectorAll('thead th').length,
            cells: [...document.querySelectorAll('tbody td')].map(element => element.innerText),
            tableOverflow: getComputedStyle(document.querySelector('.report-table-container')).overflowX };
        })()`)
        assert.equal(layout.overflow, 'visible', 'print cannot retain an interactive summary scrollbar')
        assert.equal(layout.wrap, 'wrap')
        assert.ok(layout.scrollWidth <= layout.clientWidth + 1, 'all summary data fits without clipping')
        assert.equal(layout.kpis.length, 7)
        assert.ok(layout.kpis.every(kpi => kpi.inside && kpi.text.trim()))
        assert.ok(new Set(layout.kpis.map(kpi => kpi.top)).size > 1, 'seven KPIs reflow over multiple rows at paper width')
        assert.match(layout.kpis.at(-1).text, /%50/)
        assert.equal(layout.headers, 10, 'all business columns remain present')
        assert.equal(layout.cells.length, 10)
        assert.equal(layout.cells.at(-1), '50')
        assert.equal(layout.tableOverflow, 'visible')
        const pdf = await win.webContents.printToPDF(require(path.join(runtime, 'options.cjs')).pdfOptions(true))
        assert.equal(pdf.subarray(0, 5).toString(), '%PDF-')
        assert.ok(pdf.length > 1000)
        results.push({ name: kind + ' profitability produces a real PDF with wrapping summary and every table column', ok: true })
      } catch (error) {
        results.push({ name: kind + ' profitability produces a real PDF with wrapping summary and every table column', ok: false, error: error.stack })
      }
    }
    process.stdout.write('PDF_RESULTS=' + JSON.stringify(results) + '\n')
    win.destroy(); app.exit(results.every(result => result.ok) ? 0 : 1)
  }).catch(error => { console.error(error.stack); app.exit(1) })
} else {
  const test = require('node:test')
  test('mounted profitability PDF print layout preserves data without interactive scrollbars', async t => {
    const evidenceRoot = path.join(root, '..', 'backend', 'target', 'profitability-pdf-tests')
    fs.mkdirSync(evidenceRoot, { recursive: true })
    const runtime = fs.mkdtempSync(path.join(evidenceRoot, 'run-'))
    try {
      const source = `
        import React,{act} from 'react';import {createRoot} from 'react-dom/client';
        import {MemoryRouter} from 'react-router-dom';
        import {ReportTablePage} from './src/renderer/features/reports/ReportTablePage';
        import {clearRememberedState} from './src/renderer/shared/rememberedState';
        globalThis.IS_REACT_ACT_ENVIRONMENT=true;let root;
        window.pdfFixture={auth:{currentUser:{id:'TEST',organizationId:'TEST',organizationName:'Synthetic PDF Test',roles:['ORG_ADMIN'],accessibleBranches:[]},selectedBranch:null}};
        window.prepareProfitability=async kind=>{
          if(root)await act(async()=>root.unmount());clearRememberedState();window.pdfFixture.ready=false;
          window.pdfFixture.page={content:[{productCode:'TEST-PNG',productName:'Synthetic Product',unit:'KG',quantitySold:10,lineRevenue:100,
            saleNumber:'STS-TEST',saleDate:'2026-10-04',branchCode:'TEST',customerName:'Synthetic Customer',revenue:100,
            knownCost:50,costComplete:true,incompleteCostQuantity:0,grossProfit:50,marginPercent:50}],number:0,size:25,totalElements:1,totalPages:1,first:true,last:true,
            summary:{productUnitCount:1,lineRevenue:100,completeCostGroupCount:1,incompleteCostGroupCount:0,
              completedSaleCount:1,revenue:100,completeCostSaleCount:1,incompleteCostSaleCount:0,knownCost:50,grossProfit:50,marginPercent:50}};
          window.desktop={savePdf:async()=>{window.pdfFixture.ready=true;return 'saved'}};
          root=createRoot(document.getElementById('root'));
          await act(async()=>root.render(<MemoryRouter><div className="app-layout"><aside className="sidebar">HAL ERP</aside>
            <div className="workspace"><main className="content-area"><ReportTablePage kind={'profitability/'+kind}/></main></div></div></MemoryRouter>));
          await act(async()=>document.querySelector('.export-button').click());
          await act(async()=>[...document.querySelectorAll('.export-panel button')].find(button=>button.querySelector('strong')?.textContent==='PDF olarak kaydet').click());
          await new Promise(resolve=>{const ready=()=>window.pdfFixture.ready?resolve():requestAnimationFrame(ready);ready()});
        };
      `
      const esbuild = require('esbuild')
      const bundle = await esbuild.build({ stdin: { contents: source, loader: 'jsx', resolveDir: root }, bundle: true,
        platform: 'browser', format: 'iife', write: false, define: { 'process.env.NODE_ENV': '"development"' },
        plugins: [{ name: 'offline-pdf-boundaries', setup(build) {
          build.onResolve({ filter: /(AuthContext|notifications|KeyboardShortcutsContext|\/api\/client|definitions\/api|treasury\/api)$/ }, args => ({ path: args.path, namespace: 'pdf' }))
          build.onLoad({ filter: /.*/, namespace: 'pdf' }, args => ({ loader: 'js', contents:
            args.path.endsWith('AuthContext') ? 'export const useAuth=()=>window.pdfFixture.auth;' :
            args.path.endsWith('notifications') ? 'export const useNotify=()=>({success:()=>{},error:()=>{}});' :
            args.path.endsWith('KeyboardShortcutsContext') ? 'export const useShortcutActions=()=>{};' :
            args.path.endsWith('definitions/api') ? 'export const definitionsApi={listCustomers:async()=>[],listProducers:async()=>[],listProducts:async()=>[]};' :
            args.path.endsWith('treasury/api') ? 'export const treasuryApi={list:async()=>[]};' :
            'export class ApiClientError extends Error{};export const apiRequest=async()=>window.pdfFixture.page;export const apiBlob=async()=>{throw Error("Unexpected CSV request")};'
          }))
        } }] })
      fs.writeFileSync(path.join(runtime, 'renderer.js'), bundle.outputFiles[0].text)
      fs.writeFileSync(path.join(runtime, 'options.cjs'), esbuild.transformSync(fs.readFileSync(path.join(root, 'src/shared/documentExport.ts'), 'utf8'), { loader: 'ts', format: 'cjs' }).code)
      const results = await new Promise((resolve, reject) => {
        const child = require('node:child_process').spawn(require('electron'), [__filename, '--pdf-child', runtime], { cwd: root, windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] })
        let stdout = '', stderr = ''
        child.stdout.on('data', value => { stdout += value }); child.stderr.on('data', value => { stderr += value })
        const timeout = setTimeout(() => { child.kill(); reject(Error('PDF test timeout')) }, 90000)
        child.on('error', error => { clearTimeout(timeout); reject(error) })
        child.on('exit', () => { clearTimeout(timeout)
          const line = stdout.split(/\r?\n/).find(value => value.startsWith('PDF_RESULTS='))
          if (!line) reject(Error('Missing PDF results: ' + stderr)); else resolve(JSON.parse(line.slice('PDF_RESULTS='.length)))
        })
      })
      assert.equal(results.length, 2)
      for (const result of results) await t.test(result.name, () => assert.equal(result.ok, true, result.error))
    } finally {
      assert.equal(path.dirname(path.resolve(runtime)), path.resolve(evidenceRoot))
      assert.ok(path.basename(runtime).startsWith('run-'))
      fs.rmSync(runtime, { recursive: true, force: true, maxRetries: 3 })
    }
  })
}
