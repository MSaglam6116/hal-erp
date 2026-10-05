const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const root = path.resolve(__dirname, '..')

if (process.argv.includes('--einvoice-merge-child')) {
  const { app, BrowserWindow } = require('electron')
  const index = process.argv.indexOf('--einvoice-merge-child')
  const runtime = process.argv[index + 1]
  app.setPath('userData', path.join(runtime, 'user-data'))
  app.disableHardwareAcceleration()
  app.whenReady().then(async () => {
    const win = new BrowserWindow({ show: false, webPreferences: { sandbox: true, contextIsolation: true, nodeIntegration: false } })
    win.webContents.session.webRequest.onBeforeRequest((details, done) => done({ cancel: /^https?:/.test(details.url) }))
    await win.loadURL('data:text/html,<html><body><div id="root"></div></body></html>')
    await win.webContents.executeJavaScript(fs.readFileSync(process.argv[index + 2], 'utf8'))
    const results = await win.webContents.executeJavaScript('window.runEInvoiceMergeScenarios()')
    process.stdout.write('EINVOICE_MERGE_RESULTS=' + JSON.stringify(results) + '\n')
    win.destroy(); app.exit(results.every(row => row.ok) ? 0 : 1)
  }).catch(error => { process.stderr.write(String(error.stack)); app.exit(1) })
} else {
  require('node:test')('merged sale e-document UI in isolated Electron', async t => {
    const source = `
      import React, {act} from 'react';
      import {createRoot} from 'react-dom/client';
      import {MemoryRouter,Routes,Route,useNavigate,useParams} from 'react-router-dom';
      import {SaleEInvoiceSection} from './src/renderer/features/einvoice/SaleEInvoiceSection';
      import {SaleInvoicePreviewPage} from './src/renderer/features/einvoice/SaleInvoicePreviewPage';
      globalThis.IS_REACT_ACT_ENVIRONMENT=true;
      let fixture,root;
      const check=(value,message)=>{if(!value)throw Error(message)};
      const deferred=()=>{let resolve,reject;const promise=new Promise((yes,no)=>{resolve=yes;reject=no});return {promise,resolve,reject}};
      const row=(id,number=id)=>({id:'submission-'+id,saleId:id,documentType:'EARSIV',invoiceNumber:number,status:'SUCCESS',sentAt:null});
      const body=()=>document.body.textContent;
      const click=async(text,scope=document)=>{const button=Array.from(scope.querySelectorAll('button')).find(b=>b.textContent===text);check(button&&!button.disabled,'enabled button missing: '+text);await act(async()=>button.click())};
      const navigate=async(id)=>act(async()=>fixture.navigate('/app/sales/'+id));
      const finish=async(index,rows)=>act(async()=>fixture.loads[index].resolve(rows));
      const setXml=async(value)=>act(async()=>{const input=document.querySelector('.confirm-dialog textarea');check(input,'XML input missing');Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype,'value').set.call(input,value);input.dispatchEvent(new Event('input',{bubbles:true}))});
      function Sale(){fixture.navigate=useNavigate();const {saleId}=useParams();return <SaleEInvoiceSection saleId={saleId}/>}
      async function mount(roles=['ORG_ADMIN']){
        if(root)await act(async()=>root.unmount());
        fixture={loads:[],writes:[],notices:[],roles};
        fixture.api={submissions(){const request=deferred();fixture.loads.push(request);return request.promise},
          routingDecision(id){const request=deferred();fixture.routing={id,...request};return request.promise},
          issueForSale(id,payload){fixture.writes.push({kind:'issue',id,payload});return fixture.issuePending?fixture.issuePending.promise:Promise.resolve(row(id))},
          refreshStatus(id){fixture.writes.push({kind:'refresh',id});return fixture.refreshPending.promise},
          cancelArchive(id,reason){fixture.writes.push({kind:'cancel',id,reason});return Promise.resolve({...row(id.replace('submission-','')),status:'CANCELLED'})}};
        window.__einvoiceMerge=fixture;root=createRoot(document.getElementById('root'));
        await act(async()=>root.render(<MemoryRouter initialEntries={['/app/sales/A']}><Routes><Route path='/app/sales/:saleId' element={<Sale/>}/></Routes></MemoryRouter>));
      }
      const previewRow=(id,label=id)=>({saleId:id,invoiceNumber:label,ettn:'synthetic-'+id,issueDate:'2026-10-05',issueTime:'10:00',documentType:'EARSIV',seller:{name:'Synthetic seller'},buyer:{name:'Synthetic buyer'},lines:[],commissionAndFees:[],taxBreakdown:[],totals:{commissionTotal:'0',marketFeeTotal:'0',serviceFeeTotal:'0',otherChargeTotal:'0'},notes:[],mockProvider:true});
      async function mountPreview(){
        if(root)await act(async()=>root.unmount());fixture={loads:[],roles:['ORG_ADMIN']};
        fixture.api={invoicePreview(id){const request=deferred();fixture.loads.push({id,...request});return request.promise}};
        window.__einvoiceMerge=fixture;root=createRoot(document.getElementById('root'));
        function Preview(){fixture.navigate=useNavigate();return <SaleInvoicePreviewPage/>}
        await act(async()=>root.render(<MemoryRouter initialEntries={['/app/sales/A/invoice-preview']}><Routes><Route path='/app/sales/:saleId/invoice-preview' element={<Preview/>}/></Routes></MemoryRouter>));
      }
      const navigatePreview=async(id)=>act(async()=>fixture.navigate('/app/sales/'+id+'/invoice-preview'));
      const scenarios=[
        ['new preview rejects late A and prints only current B',async()=>{await mountPreview();await navigatePreview('B');await finish(1,previewRow('B','B-preview'));await finish(0,previewRow('A','A-stale-preview'));check(body().includes('B-preview')&&!body().includes('A-stale-preview'),'obsolete preview became printable');check(document.querySelector('a').getAttribute('href')==='/app/sales/B','preview return target wrong');}],
        ['new preview clears old content and rejects A-to-B-to-A stale generation',async()=>{await mountPreview();await finish(0,previewRow('A','A-original'));await navigatePreview('B');check(!document.querySelector('.invoice-sheet')&&!document.querySelector('button'),'old preview remains printable while B loads');await navigatePreview('A');await finish(2,previewRow('A','A-fresh-preview'));await finish(1,previewRow('B','B-stale-preview'));check(body().includes('A-fresh-preview')&&!body().includes('B-stale-preview'),'preview route generation lost');}],
        ['new preview rejects old errors and mismatched response identity',async()=>{await mountPreview();await navigatePreview('B');await finish(1,previewRow('A','wrong-sale'));check(!document.querySelector('.invoice-sheet'),'wrong sale response rendered');await act(async()=>fixture.loads[0].reject(Error('old failure')));await navigatePreview('C');await finish(2,previewRow('C','C-preview'));check(body().includes('C-preview')&&!document.querySelector('.page-error'),'obsolete error blocked current preview');}],
        ['A-to-B stale history cannot replace B or redirect the invoice preview',async()=>{await mount();await navigate('B');await finish(1,[row('B','B-current')]);await finish(0,[row('A','A-stale')]);check(body().includes('B-current')&&!body().includes('A-stale'),'stale submission replaced B');check(document.querySelector('a').getAttribute('href')==='/app/sales/B/invoice-preview','preview belongs to wrong sale');}],
        ['A-to-B-to-C rejects obsolete histories',async()=>{await mount();await navigate('B');await navigate('C');await finish(2,[row('C','C-current')]);await finish(1,[row('B','B-stale')]);await finish(0,[row('A','A-stale')]);check(body().includes('C-current')&&!body().includes('B-stale')&&!body().includes('A-stale'),'rapid navigation ownership failed');}],
        ['A-to-B-to-A rejects the original A generation',async()=>{await mount();await navigate('B');await navigate('A');await finish(2,[row('A','A-fresh')]);await finish(0,[row('A','A-old')]);await finish(1,[row('B')]);check(body().includes('A-fresh')&&!body().includes('A-old'),'old A generation accepted');}],
        ['navigation clears A XML/dialog and B issues only B UTF-8 content',async()=>{await mount();await finish(0,[]);await click('Fatura Kes');await setXml('<Invoice>A-eski</Invoice>');await navigate('B');check(!document.querySelector('.confirm-dialog'),'old dialog retained');await finish(1,[]);await click('Fatura Kes');check(document.querySelector('textarea').value==='','A XML carried into B');const xml='<Invoice>B İzmir üzüm 😀</Invoice>';await setXml(xml);await click('Kes',document.querySelector('.confirm-dialog'));check(fixture.writes.length===1&&fixture.writes[0].id==='B','wrong issue target');check(new TextDecoder().decode(Uint8Array.from(atob(fixture.writes[0].payload),c=>c.charCodeAt(0)))===xml,'UTF-8 payload lost or stale');check(document.querySelector('a').getAttribute('href')==='/app/sales/B/invoice-preview','valid issuance preview missing');}],
        ['empty-content demo request works and obsolete issuance cannot modify B',async()=>{await mount();await finish(0,[]);fixture.issuePending=deferred();const pending=fixture.issuePending;await click('Fatura Kes');await click('Kes',document.querySelector('.confirm-dialog'));check(fixture.writes[0].id==='A'&&fixture.writes[0].payload===null,'demo omission contract lost');await navigate('B');await finish(1,[]);fixture.issuePending=null;await act(async()=>pending.resolve(row('A','obsolete-A')));check(!body().includes('obsolete-A')&&fixture.notices.length===0,'obsolete completion leaked');await click('Fatura Kes');await click('Kes',document.querySelector('.confirm-dialog'));check(fixture.writes[1].id==='B'&&fixture.notices.length===1,'valid B issuance blocked');}],
        ['late refresh cannot change B and valid B cancellation targets its submission',async()=>{await mount();await finish(0,[row('A')]);fixture.refreshPending=deferred();await click('Durumu Doğrula');await navigate('B');await finish(1,[row('B','B-current')]);await act(async()=>fixture.refreshPending.resolve(row('A','A-refreshed')));check(body().includes('B-current')&&!body().includes('A-refreshed'),'stale refresh accepted');await click('Faturayı İptal Et');await click('İptal Et',document.querySelector('.confirm-dialog'));check(fixture.writes[1].id==='submission-B'&&body().includes('İptal edildi'),'valid cancellation target/status wrong');}],
        ['obsolete routing response is ignored and current routing remains usable',async()=>{await mount();await finish(0,[]);await click('Fatura tipini kontrol et');const old=fixture.routing;await navigate('B');await finish(1,[]);await act(async()=>old.resolve({saleId:'A',customerVkn:'OLD-A',documentType:'EARSIV'}));check(!body().includes('OLD-A'),'old routing accepted');await click('Fatura tipini kontrol et');check(fixture.routing.id==='B','wrong routing target');await act(async()=>fixture.routing.resolve({saleId:'B',customerVkn:'B-VKN',documentType:'EFATURA'}));check(body().includes('B-VKN'),'valid B routing missing');}],
        ['current load failure remains visible and retry recovers',async()=>{await mount();await act(async()=>fixture.loads[0].reject(Error('synthetic')));check(body().includes('Tekrar Dene'),'retry UX lost');await click('Tekrar Dene');await finish(1,[row('A','A-recovered')]);check(body().includes('A-recovered')&&!document.querySelector('.page-error'),'retry failed');}],
        ['nonadministrators do not load or invoke e-document operations',async()=>{await mount(['SALES']);check(body().includes('yalnız organizasyon yöneticileri'),'role explanation lost');check(fixture.loads.length===0&&fixture.writes.length===0&&!document.querySelector('a'),'unauthorized controls or requests');}]
      ];
      window.runEInvoiceMergeScenarios=async()=>{const results=[];for(const [name,run] of scenarios){try{await run();results.push({name,ok:true})}catch(error){results.push({name,ok:false,error:error.stack})}}if(root)await act(async()=>root.unmount());return results};
    `
    fs.mkdirSync(path.join(root, 'out'), { recursive: true })
    const runtime = fs.mkdtempSync(path.join(root, 'out', 'einvoice-merge-'))
    try {
      const bundled = await require('esbuild').build({ stdin: { contents: source, loader: 'jsx', resolveDir: root }, bundle: true, write: false, format: 'iife', platform: 'browser', define: { 'process.env.NODE_ENV': '"development"' }, plugins: [{ name: 'e-document-boundaries', setup(build) {
        build.onLoad({filter:/invoice-preview\.css$/},()=>({loader:'js',contents:''}));
        build.onResolve({ filter: /(AuthContext|notifications|^\.\/api)$/ }, args => ({ path: args.path.split('/').pop(), namespace: 'einvoice-merge' }))
        build.onLoad({ filter: /.*/, namespace: 'einvoice-merge' }, args => ({ loader: 'js', contents: {
          AuthContext: 'export const useAuth=()=>({currentUser:{roles:window.__einvoiceMerge.roles}});',
          notifications: 'export const useNotify=()=>({success:x=>window.__einvoiceMerge.notices.push(x),error:x=>window.__einvoiceMerge.notices.push(x)});',
          api: 'export const einvoiceApi=new Proxy({}, {get:(_,key)=>(...args)=>window.__einvoiceMerge.api[key](...args)});'
        }[args.path] }))
      } }] })
      const bundle = path.join(runtime, 'renderer.js'); fs.writeFileSync(bundle, bundled.outputFiles[0].text)
      const results = await new Promise((resolve, reject) => {
        const child = require('node:child_process').spawn(require('electron'), [__filename, '--einvoice-merge-child', runtime, bundle], { cwd: root, windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] })
        let stdout = '', stderr = ''
        child.stdout.on('data', data => { stdout += data }); child.stderr.on('data', data => { stderr += data })
        const timeout = setTimeout(() => { child.kill(); reject(Error('Mounted e-document test timed out')) }, 90000)
        child.on('error', error => { clearTimeout(timeout); reject(error) })
        child.on('exit', () => {
          clearTimeout(timeout)
          const line = stdout.split(/\r?\n/).find(line => line.startsWith('EINVOICE_MERGE_RESULTS='))
          if (!line) reject(Error('No mounted results: ' + stderr)); else resolve(JSON.parse(line.slice('EINVOICE_MERGE_RESULTS='.length)))
        })
      })
      assert.equal(results.length, 12)
      for (const result of results) await t.test(result.name, () => assert.equal(result.ok, true, result.error))
    } finally {
      const target = path.resolve(runtime)
      assert.ok(target.startsWith(path.join(root, 'out') + path.sep))
      fs.rmSync(target, { recursive: true, force: true })
    }
  })
}
