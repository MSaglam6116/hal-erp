const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const root = path.resolve(__dirname, '..')
if (process.argv.includes('--presentation-child')) {
  const { app, BrowserWindow } = require('electron')
  const runtime = process.argv.at(-1)
  app.setPath('userData', path.join(runtime, 'profile')); app.disableHardwareAcceleration()
  app.whenReady().then(async () => {
    const win = new BrowserWindow({ show: false, width: 1600, height: 1000, useContentSize: true, webPreferences: { sandbox: true, contextIsolation: true, nodeIntegration: false } })
    win.webContents.session.webRequest.onBeforeRequest((details, done) => done({ cancel: /^https?:/.test(details.url) }))
    await win.loadFile(path.join(runtime, 'index.html'))
    win.webContents.debugger.attach('1.3')
    await win.webContents.debugger.sendCommand('Emulation.setDeviceMetricsOverride', { width: 1600, height: 1000, deviceScaleFactor: 1, mobile: false })
    await win.webContents.executeJavaScript(fs.readFileSync(path.join(runtime, 'renderer.js'), 'utf8'))
    const results = await win.webContents.executeJavaScript('window.runPresentationScenarios()')
    process.stdout.write('PRESENTATION_RESULTS=' + JSON.stringify(results) + '\n')
    win.destroy(); app.exit(results.every(result => result.ok) ? 0 : 1)
  }).catch(error => { process.stderr.write(error.stack); app.exit(1) })
} else {
  require('node:test')('E2E regressions run mounted production components with production CSP and layout', async t => {
    fs.mkdirSync(path.join(root, 'out'), { recursive: true })
    const runtime = fs.mkdtempSync(path.join(root, 'out', 'e2e-presentation-'))
    try {
      const bundle = await require('esbuild').build({ entryPoints: [path.join(__dirname, 'e2ePresentation.scenarios.tsx')], bundle: true, write: false, format: 'iife', platform: 'browser', jsx: 'automatic', define: { 'process.env.NODE_ENV': '"development"' }, plugins: [{ name: 'offline-boundaries', setup(build) {
        build.onResolve({ filter: /(AuthContext|notifications|UnsavedChangesContext|\/catalog|\/api)$/ }, args => ({ path: args.path, namespace: 'fixture' }))
        build.onLoad({ filter: /.*/, namespace: 'fixture' }, args => {
          let contents
          if (args.path.endsWith('AuthContext')) contents = 'export const useAuth=()=>window.__presentation.auth;'
          else if (args.path.endsWith('notifications')) contents = 'export const useNotify=()=>({success(){},error(){}});'
          else if (args.path.endsWith('UnsavedChangesContext')) contents = 'export const useUnsavedChanges=()=>({setDirty(){}});'
          else if (args.path.endsWith('catalog')) contents = 'export const productCatalogApi={image:url=>window.__presentation.image(url)};'
          else contents = `import {ApiClientError} from ${JSON.stringify(path.join(root, 'src/renderer/api/client.ts'))};
            const api={accounts:async()=>[],submissions:async()=>[],listProducers:async()=>[{id:'producer',name:'Synthetic producer',active:true}],
              listProducts:async()=>Array.from({length:281},(_,i)=>({id:'product-'+i,code:'SYN-'+i,name:'Synthetic catalog product with long description '+i,defaultUnit:'KG',active:true})),
              createAccount:async()=>{throw new ApiClientError({status:503,message:window.__presentation.error})},
              createConsignmentReceipt:async(...args)=>{window.__presentation.writes.push(args);throw new ApiClientError({status:409,message:window.__presentation.error})}};
            export const receivingApi=api,hksApi=api,einvoiceApi=api;`
          return { loader: 'js', contents, resolveDir: root }
        })
      } }] })
      fs.writeFileSync(path.join(runtime, 'renderer.js'), bundle.outputFiles[0].text)
      const policy = fs.readFileSync(path.join(root, 'index.html'), 'utf8').match(/content="(default-src[^"\n]+)"/)[1]
      fs.writeFileSync(path.join(runtime, 'index.html'), `<!doctype html><html><head><meta http-equiv="Content-Security-Policy" content="${policy}"><link rel="stylesheet" href="./app.css"></head><body><div id="root"></div></body></html>`)
      fs.copyFileSync(path.join(root, 'src/renderer/styles/app.css'), path.join(runtime, 'app.css'))
      fs.writeFileSync(path.join(runtime, 'synthetic.png'), Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aX1sAAAAASUVORK5CYII=', 'base64'))
      const results = await new Promise((resolve, reject) => {
        const child = require('node:child_process').spawn(require('electron'), [__filename, '--presentation-child', runtime], { cwd: root, windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] })
        let stdout = '', stderr = ''; child.stdout.on('data', value => { stdout += value }); child.stderr.on('data', value => { stderr += value })
        const timeout = setTimeout(() => { child.kill(); reject(Error('presentation test timeout: ' + stderr)) }, 90000)
        child.on('error', error => { clearTimeout(timeout); reject(error) })
        child.on('exit', () => { clearTimeout(timeout); const line = stdout.split(/\r?\n/).find(line => line.startsWith('PRESENTATION_RESULTS=')); if (!line) reject(Error(stderr)); else resolve(JSON.parse(line.slice('PRESENTATION_RESULTS='.length))) })
      })
      assert.equal(results.length, 6)
      for (const result of results) await t.test(result.name, () => assert.equal(result.ok, true, result.error))
    } finally {
      assert.ok(path.resolve(runtime).startsWith(path.join(root, 'out') + path.sep))
      fs.rmSync(runtime, { recursive: true, force: true, maxRetries: 3 })
    }
  })
}
