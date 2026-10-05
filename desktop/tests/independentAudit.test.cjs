const fs = require('node:fs'), path = require('node:path'), assert = require('node:assert/strict')
const root = path.resolve(__dirname, '..')

if (process.argv.includes('--independent-audit-child')) {
  const { app, BrowserWindow } = require('electron')
  const runtime = process.argv[process.argv.indexOf('--independent-audit-child') + 1]
  app.setPath('userData', path.join(runtime, 'profile')); app.disableHardwareAcceleration()
  app.whenReady().then(async () => {
    const win = new BrowserWindow({ show: false, webPreferences: { contextIsolation: true, nodeIntegration: false, sandbox: true } })
    win.webContents.session.webRequest.onBeforeRequest((details, done) => done({ cancel: /^https?:/.test(details.url) }))
    await win.loadFile(path.join(runtime, 'index.html'))
    await win.webContents.executeJavaScript(fs.readFileSync(path.join(runtime, 'renderer.js'), 'utf8'))
    const result = await win.webContents.executeJavaScript('window.independentSubscriptionAudit()')
    process.stdout.write('INDEPENDENT_AUDIT_RESULT=' + JSON.stringify(result) + '\n')
    win.destroy(); app.exit(0)
  }).catch(error => { process.stderr.write(error.stack); app.exit(1) })
} else {
  require('node:test')('new subscription review context must recover its busy state after obsolete approval', async () => {
    const runtime = fs.mkdtempSync(path.join(root, 'out', 'independent-audit-'))
    try {
      const bundled = await require('esbuild').build({ stdin: { loader: 'jsx', resolveDir: root, contents: `
        import React,{act} from 'react'; import {createRoot} from 'react-dom/client'; import {MemoryRouter} from 'react-router-dom';
        import {PlatformSubscriptionOrdersPage} from './src/renderer/features/platform/PlatformSubscriptionOrdersPage';
        globalThis.IS_REACT_ACT_ENVIRONMENT=true;
        let resolveApproval;const pending=new Promise(resolve=>resolveApproval=resolve);const writes=[];
        const row=id=>({id,orderReference:id,organizationName:'Synthetic organization',organizationCode:'SYNTHETIC',status:'PAYMENT_REPORTED',productName:'Synthetic',productSku:'SYNTHETIC',durationValue:1,durationUnit:'MONTHS',grossAmount:10});
        window.__auditApi={subscriptionOrders:async status=>({content:[row(status==='PAYMENT_REPORTED'?'A':'B')],number:0,totalPages:1,first:true,last:true}),approveSubscriptionOrder:id=>{writes.push(id);return pending}};
        window.independentSubscriptionAudit=async()=>{
          const root=createRoot(document.getElementById('root'));
          await act(async()=>root.render(<MemoryRouter><PlatformSubscriptionOrdersPage/></MemoryRouter>));
          const approve=()=>Array.from(document.querySelectorAll('button')).find(button=>button.textContent==='Onayla');
          await act(async()=>approve().click());
          await act(async()=>{const select=document.querySelector('select');Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype,'value').set.call(select,'');select.dispatchEvent(new Event('change',{bubbles:true}));});
          await act(async()=>resolveApproval());
          const result={writes,showsNewOrder:document.body.textContent.includes('B'),newApproveDisabled:approve().disabled};
          await act(async()=>root.unmount());return result;
        }` }, bundle: true, write: false, format: 'iife', platform: 'browser', define: { 'process.env.NODE_ENV': '"development"' }, plugins: [{ name: 'local-audit-boundaries', setup(build) {
          build.onResolve({ filter: /(AuthContext|notifications|^\.\/api)$/ }, args => ({ path: args.path.split('/').pop(), namespace: 'audit' }))
          build.onLoad({ filter: /.*/, namespace: 'audit' }, args => ({ loader: 'js', contents: {
            AuthContext: 'const user={id:"synthetic",roles:["SUPER_ADMIN"]}; export const useAuth=()=>({platformUser:user});',
            notifications: 'export const useNotify=()=>({success(){},error(){}});',
            api: 'export const platformApi=new Proxy({}, {get:(_,key)=>(...args)=>window.__auditApi[key](...args)});'
          }[args.path] }))
        } }] })
      fs.writeFileSync(path.join(runtime, 'renderer.js'), bundled.outputFiles[0].text)
      fs.writeFileSync(path.join(runtime, 'index.html'), '<!doctype html><html><body><div id="root"></div></body></html>')
      const run = require('node:child_process').spawnSync(require('electron'), [__filename, '--independent-audit-child', runtime], { cwd: root, encoding: 'utf8', windowsHide: true, timeout: 30000 })
      assert.equal(run.status, 0, run.stderr)
      const line = run.stdout.split(/\r?\n/).find(line => line.startsWith('INDEPENDENT_AUDIT_RESULT='))
      assert.ok(line, run.stderr)
      const result = JSON.parse(line.slice('INDEPENDENT_AUDIT_RESULT='.length))
      assert.deepEqual(result.writes, ['A']); assert.equal(result.showsNewOrder, true)
      assert.equal(result.newApproveDisabled, false, 'Obsolete A completion leaves new B approval disabled indefinitely')
    } finally {
      assert.ok(path.resolve(runtime).startsWith(path.join(root, 'out') + path.sep))
      fs.rmSync(runtime, { recursive: true, force: true })
    }
  })
}
