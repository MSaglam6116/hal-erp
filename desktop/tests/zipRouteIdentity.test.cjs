const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const root = path.resolve(__dirname, '..')
if (process.argv.includes('--zip-child')) {
  const { app, BrowserWindow } = require('electron')
  const i = process.argv.indexOf('--zip-child'), runtime = process.argv[i + 1]
  app.setPath('userData', path.join(runtime, 'user-data'))
  app.disableHardwareAcceleration()
  app.whenReady().then(async () => {
    const win = new BrowserWindow({ show: false, webPreferences: { sandbox: true, contextIsolation: true, nodeIntegration: false } })
    win.webContents.session.webRequest.onBeforeRequest((details, done) => done({ cancel: /^https?:/.test(details.url) }))
    await win.loadURL('data:text/html,<html><body><div id="root"></div></body></html>')
    await win.webContents.executeJavaScript(fs.readFileSync(process.argv[i + 2], 'utf8'))
    const results = await win.webContents.executeJavaScript('window.runZipScenarios()')
    process.stdout.write('ZIP_RESULTS=' + JSON.stringify(results) + '\n')
    win.destroy(); app.exit(0)
  }).catch(e => { process.stderr.write(e.stack); app.exit(1) })
} else {
  require('node:test')('ZIP-F01 mounted route ownership', async t => {
    fs.mkdirSync(path.join(root, 'out'), { recursive: true })
    const runtime = fs.mkdtempSync(path.join(root, 'out', 'zip-routes-'))
    try {
      const bundle = await require('esbuild').build({ entryPoints: [path.join(__dirname, 'zipRouteIdentity.scenarios.tsx')], bundle: true, write: false, format: 'iife', platform: 'browser', define: { 'process.env.NODE_ENV': '"development"' }, plugins: [{ name: 'isolated-boundaries', setup(build) {
        build.onResolve({ filter: /(AuthContext|notifications|UnsavedChangesContext|KeyboardShortcutsContext|PartySelector|ReceiptItemsEditor|InventoryMovementSection|NotesSection|\/api)$/ }, args => ({ path: args.path, namespace: 'zip' }))
        build.onLoad({ filter: /.*/, namespace: 'zip' }, args => {
          let contents
          if (args.path.endsWith('AuthContext')) contents = 'export const useAuth=()=>window.__zip;'
          else if (args.path.endsWith('notifications')) contents = 'export const useNotify=()=>({success:x=>window.__zip.notices.push(x)});'
          else if (args.path.endsWith('UnsavedChangesContext')) contents = 'export const useUnsavedChanges=()=>({setDirty(){},guardAction:fn=>fn()});'
          else if (args.path.endsWith('KeyboardShortcutsContext')) contents = 'export const useShortcutActions=()=>{};'
          else if (args.path.endsWith('PartySelector')) contents = 'export const PartySelector=()=>null;'
          else if (args.path.endsWith('ReceiptItemsEditor')) contents = 'export const ReceiptItemsEditor=()=>null;'
          else if (args.path.endsWith('InventoryMovementSection')) contents = 'export const InventoryMovementSection=()=>null;'
          else if (args.path.endsWith('NotesSection')) contents = 'export const NotesSection=()=>null;'
          else if (args.importer) throw Error('unexpected boundary')
          else contents = `const api=new Proxy({}, {get:(_,name)=>(...a)=>{
            const f=window.__zip;
            if(['getCustomer','getProducer','getProduct','getReceipt','getLotInventory','getRule'].includes(name))return f.get(a[0]);
            if(name==='getProductLots')return f.get(a[1]);
            if(name==='getBranchInventory')return Promise.resolve(['A','B','C'].map(id=>({productId:id,productName:id,productCode:id,unit:'KG',totalQuantity:'1'})));
            if(name==='listProductOptions'){if(f.deferOptions){let resolve;const promise=new Promise(r=>{resolve=r});f.deferOptions.push({resolve});return promise}return Promise.resolve({content:[]})}
            if(['listProducers','listProducts','selectableManualRules'].includes(name))return Promise.resolve([]);
            if(name==='previewRules')return Promise.resolve({matchingRules:[],automaticCommercialAdjustment:'0',manualCommercialAdjustment:'0',calculatedTotal:'2'});
            const kinds={setCustomerActive:'active',setProducerActive:'active',setProductActive:'active',updateCustomer:'update',updateProducer:'update',updateProduct:'update',updateReceipt:'update',removeProductImage:'remove',uploadProductImage:'upload',completeReceipt:'complete',cancelReceipt:'cancel',reverseReceipt:'reverse',updateCustomerRisk:'risk',cloneRule:'clone'};
            if(kinds[name])return f.write(kinds[name],a[0],a[1]);throw Error('Unexpected API '+name);
          }});export const definitionsApi=api,receivingApi=api,inventoryApi=api;`
          return { loader: 'js', contents }
        })
      } }] })
      const script = path.join(runtime, 'renderer.js'); fs.writeFileSync(script, bundle.outputFiles[0].text)
      const results = await new Promise((resolve, reject) => {
        const child = require('node:child_process').spawn(require('electron'), [__filename, '--zip-child', runtime, script], { cwd: root, windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] })
        let stdout = '', stderr = ''; child.stdout.on('data', x => { stdout += x }); child.stderr.on('data', x => { stderr += x })
        const timeout = setTimeout(() => { child.kill(); reject(Error('mounted timeout')) }, 90000)
        child.on('error', e => { clearTimeout(timeout); reject(e) })
        child.on('exit', () => { clearTimeout(timeout); const line = stdout.split(/\r?\n/).find(x => x.startsWith('ZIP_RESULTS=')); if (!line) reject(Error(stderr)); else resolve(JSON.parse(line.slice(12))) })
      })
      assert.equal(results.length, 58)
      for (const result of results) await t.test(result.name, () => assert.equal(result.ok, true, result.error))
    } finally {
      assert.ok(path.resolve(runtime).startsWith(path.join(root, 'out') + path.sep))
      fs.rmSync(runtime, { recursive: true, force: true })
    }
  })
}
