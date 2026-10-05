const fs = require('node:fs'), path = require('node:path'), assert = require('node:assert/strict')
const root = path.resolve(__dirname, '..')

if (process.argv.includes('--ia-child')) {
  const { app, BrowserWindow } = require('electron')
  const runtime = process.argv[process.argv.indexOf('--ia-child') + 1]
  app.setPath('userData', path.join(runtime, 'profile')); app.disableHardwareAcceleration()
  app.whenReady().then(async () => {
    const win = new BrowserWindow({ show: false, webPreferences: { sandbox: true, contextIsolation: true, nodeIntegration: false } })
    win.webContents.session.webRequest.onBeforeRequest((details, done) => done({ cancel: /^https?:/.test(details.url) }))
    await win.loadFile(path.join(runtime, 'index.html'))
    await win.webContents.executeJavaScript(fs.readFileSync(path.join(runtime, 'renderer.js'), 'utf8'))
    const results = await win.webContents.executeJavaScript('window.runIARemediation()')
    const pdf = await win.webContents.printToPDF({ printBackground: true })
    results.push({ name: 'snapshot preview exports a local PDF', ok: pdf.length > 1000 && pdf.subarray(0, 5).toString() === '%PDF-' })
    process.stdout.write('IA_RESULTS=' + JSON.stringify(results) + '\n')
    win.destroy(); app.exit(0)
  }).catch(error => { process.stderr.write(error.stack); app.exit(1) })
} else {
  require('node:test')('IA remediation mounted product, request ownership and invoice print scenarios', async t => {
    const runtime = fs.mkdtempSync(path.join(root, 'out', 'ia-remediation-'))
    try {
      const source = `
        import React,{act} from 'react'; import {createRoot} from 'react-dom/client';
        import {MemoryRouter,Routes,Route,useNavigate} from 'react-router-dom';
        import {NewProductPage,EditProductPage,ProductDetailPage} from './src/renderer/features/definitions/ProductPages';
        import {PlatformSubscriptionOrdersPage} from './src/renderer/features/platform/PlatformSubscriptionOrdersPage';
        import {SaleInvoicePreviewPage} from './src/renderer/features/einvoice/SaleInvoicePreviewPage';
        globalThis.IS_REACT_ACT_ENVIRONMENT=true;
        const check=(ok,message)=>{if(!ok)throw Error(message)};
        const deferred=()=>{let resolve,reject;const promise=new Promise((yes,no)=>{resolve=yes;reject=no});return {promise,resolve,reject}};
        let root,stored,writes,notices,orderRequests,loadRequests,nav;
        const body=()=>document.body.textContent;
        const button=text=>Array.from(document.querySelectorAll('button')).find(item=>item.textContent===text);
        const field=label=>Array.from(document.querySelectorAll('label')).find(item=>item.textContent.includes(label))?.querySelector('input,textarea');
        const input=async(element,value)=>act(async()=>{check(element,'input missing');Object.getOwnPropertyDescriptor(element instanceof HTMLTextAreaElement?HTMLTextAreaElement.prototype:HTMLInputElement.prototype,'value').set.call(element,value);element.dispatchEvent(new Event('input',{bubbles:true}))});
        const submit=async()=>act(async()=>document.querySelector('form').dispatchEvent(new Event('submit',{bubbles:true,cancelable:true})));
        const click=async(text)=>act(async()=>{check(button(text)&&!button(text).disabled,'enabled button missing: '+text);button(text).click()});
        const filter=async(value)=>act(async()=>{const select=document.querySelector('select');Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype,'value').set.call(select,value);select.dispatchEvent(new Event('change',{bubbles:true}))});
        function Navigation(){nav=useNavigate();return null}
        const order=id=>({id,orderReference:id,organizationName:'Synthetic '+id,organizationCode:'SYN',status:'PAYMENT_REPORTED',productName:'Synthetic',productSku:'SYN',durationValue:1,durationUnit:'MONTHS',grossAmount:10});
        const page=id=>({content:[order(id)],number:0,totalPages:1,first:true,last:true});
        async function mount(path='/review',deferLoads=false){
          if(root)await act(async()=>root.unmount());writes=[];notices=[];orderRequests=[];loadRequests=[];
          window.__ia.notices=notices;
          window.__ia.platform={subscriptionOrders:status=>{if(!deferLoads)return Promise.resolve(page(status==='PAYMENT_REPORTED'?'A':'B'));const request=deferred();loadRequests.push({status,...request});return request.promise},
            approveSubscriptionOrder:id=>{const request=deferred();writes.push({kind:'approve',id});orderRequests.push({id,...request});return request.promise},
            rejectSubscriptionOrder:(id,reason)=>{const request=deferred();writes.push({kind:'reject',id,reason});orderRequests.push({id,...request});return request.promise}};
          window.__ia.definitions={listProductOptions:async()=>({content:[]}),getProduct:async()=>structuredClone(stored),
            createProduct:async(org,payload)=>{writes.push({org,payload});stored={...payload,id:'P',organizationId:org,displayName:payload.name,source:'CUSTOM',active:true,imageUrl:null,createdAt:'2026-10-05T08:00:00Z',updatedAt:'2026-10-05T08:00:00Z'};return structuredClone(stored)},
            updateProduct:async(id,payload)=>{writes.push({id,payload});stored={...stored,...payload,displayName:payload.name};return structuredClone(stored)}};
          root=createRoot(document.getElementById('root'));
          await act(async()=>root.render(<MemoryRouter initialEntries={[path]}><Navigation/><Routes>
            <Route path='/review' element={<PlatformSubscriptionOrdersPage/>}/>
            <Route path='/app/definitions/products/new' element={<NewProductPage/>}/>
            <Route path='/app/definitions/products/:productId/edit' element={<EditProductPage/>}/>
            <Route path='/app/definitions/products/:productId' element={<ProductDetailPage/>}/>
            <Route path='/invoice/:saleId' element={<SaleInvoicePreviewPage/>}/>
          </Routes></MemoryRouter>));
        }
        window.__ia={notices:[]};
        const scenarios=[
          ['VAT create/read/edit/save/reload round-trip',async()=>{
            await mount('/app/definitions/products/new');check(field('KDV').value==='20.00','domain default VAT lost');
            await input(field('Ürün Kodu'),'SYN');await input(field('Ürün Adı'),'İğde');await input(field('KDV'),'1.00');await submit();
            check(writes.length===1&&writes[0].org==='ORG'&&writes[0].payload.defaultVatRate==='1.00','create VAT payload lost');check(body().includes('%1.00'),'read VAT lost');
            await act(async()=>nav('/app/definitions/products/P/edit'));check(field('KDV').value==='1.00','edit load VAT lost');await input(field('KDV'),'10.00');await submit();
            check(writes.length===2&&writes[1].id==='P'&&writes[1].payload.defaultVatRate==='10.00','edit target/VAT lost');
            await mount('/app/definitions/products/P/edit');check(field('KDV').value==='10.00','reload VAT lost');
          }],
          ['VAT empty/negative/out-of-range rejected; boundaries accepted',async()=>{
            await mount('/app/definitions/products/new');await input(field('Ürün Kodu'),'SYN');await input(field('Ürün Adı'),'İğde');
            for(const value of ['', '-1', '100.01']){await input(field('KDV'),value);await submit();check(writes.length===0,'invalid VAT submitted: '+value)}
            await input(field('KDV'),'0');await submit();check(writes[0].payload.defaultVatRate==='0','zero VAT rejected');
            await act(async()=>nav('/app/definitions/products/P/edit'));await input(field('KDV'),'100.00');await submit();check(writes[1].payload.defaultVatRate==='100.00','upper boundary rejected');
          }],
          ['late A approval cannot clear pending B; both double clicks guarded',async()=>{
            await mount();await act(async()=>{button('Onayla').click();button('Onayla').click()});check(writes.length===1&&writes[0].id==='A','A double submit');
            await filter('');check(!button('Onayla').disabled,'B inherits A busy');await act(async()=>{button('Onayla').click();button('Onayla').click()});check(writes.length===2&&writes[1].id==='B','B double submit');
            await act(async()=>orderRequests[0].resolve());check(button('Onayla').disabled,'A clears owned B busy');check(notices.length===0,'stale A notice');
            await act(async()=>orderRequests[1].resolve());check(!button('Onayla').disabled,'B cannot recover');check(notices.length===1,'B completion not owned');
          }],
          ['A to B to A retains per-target in-flight exclusion',async()=>{
            await mount();await click('Onayla');await filter('');await filter('PAYMENT_REPORTED');check(button('Onayla').disabled,'A double submit allowed after round trip');
            await act(async()=>orderRequests[0].resolve());check(!button('Onayla').disabled,'obsolete A finally cannot release A ownership');check(writes.length===1&&notices.length===0,'obsolete completion mutated active context');
          }],
          ['stale rejection failure does not overwrite B or clear B mutation',async()=>{
            await mount();await input(document.querySelector('textarea'),'A reason');await click('Reddet');await filter('');await input(document.querySelector('textarea'),'B reason');await click('Reddet');
            await act(async()=>orderRequests[0].reject(Error('obsolete A')));check(!document.querySelector('.page-error'),'stale A error visible');check(button('Reddet').disabled,'A failure clears B busy');
            await act(async()=>orderRequests[1].resolve());check(!button('Onayla').disabled,'B rejection did not recover');check(writes.length===2&&writes[0].id==='A'&&writes[1].id==='B','wrong rejection target');
          }],
          ['stale filter load cannot overwrite B loading/result',async()=>{
            await mount('/review',true);await filter('');await act(async()=>loadRequests[0].resolve(page('A')));check(!button('Onayla'),'stale A shown before B completes');
            await act(async()=>loadRequests[1].resolve(page('B')));check(body().includes('Synthetic B')&&!body().includes('Synthetic A')&&!button('Onayla').disabled,'B result/action missing');
          }],
          ['issued preview and print use frozen multi-line amounts and Turkish text',async()=>{
            const party={name:'İğde Şirketi',taxNumber:'1111111111',country:'TÜRKİYE'};
            const snapshot={saleId:'S',invoiceNumber:'EFT2026000000001',ettn:'B3F1C2F0-1111-2222-3333-444455556666',issueDate:'2026-10-05',issueTime:'01:30:00',documentType:'EFATURA',scenario:'TEMELFATURA',invoiceTypeCode:'SATIS',currencyCode:'TRY',seller:party,buyer:{...party,name:'Alıcı'},mockProvider:true,notes:[],commissionAndFees:[],amountInWords:'YüzYirmiTürkLirasıElliBirKuruş',
              lines:[{rowNumber:1,productCode:'A',productName:'İğde',quantity:'10',unit:'KG',unitPrice:'10',grossAmount:'100',vatRate:'20',vatAmount:'20',lineTotalInclVat:'120'},{rowNumber:2,productCode:'B',productName:'Armut',quantity:'1',unit:'KG',unitPrice:'0.50',grossAmount:'0.50',vatRate:'1',vatAmount:'0.01',lineTotalInclVat:'0.51'}],
              taxBreakdown:[{vatRate:'20',taxableAmount:'100',taxAmount:'20'},{vatRate:'1',taxableAmount:'0.50',taxAmount:'0.01'}],totals:{lineExtensionAmount:'100.50',commissionTotal:'0',marketFeeTotal:'0',serviceFeeTotal:'0',otherChargeTotal:'0',allowanceTotal:'0',taxExclusiveAmount:'100.50',taxTotal:'20.01',taxInclusiveAmount:'120.51',payableAmount:'120.51'}};
            window.__ia.einvoice={invoicePreview:async()=>structuredClone(snapshot)};await mount('/invoice/S');
            const before=document.querySelector('.invoice-sheet').textContent;check(before.includes('120,51 TL')&&before.includes('20,01 TL')&&before.includes(snapshot.amountInWords)&&before.includes('İğde'),'snapshot values not rendered');
            stored={...stored,defaultVatRate:'100.00',name:'Changed'};await mount('/invoice/S');check(document.querySelector('.invoice-sheet').textContent===before,'master edit changes issued print');
            let printed;window.print=()=>printed=document.querySelector('.invoice-sheet').textContent;await click('PDF olarak indir / Yazdır');check(printed===before,'print uses another document');
          }]
        ];
        window.runIARemediation=async()=>{const results=[];for(const [name,run] of scenarios){try{await run();results.push({name,ok:true})}catch(error){results.push({name,ok:false,error:error.stack})}}return results};
      `
      const bundle = await require('esbuild').build({ stdin: { loader: 'jsx', resolveDir: root, contents: source }, bundle: true, write: false, format: 'iife', platform: 'browser', define: { 'process.env.NODE_ENV': '"development"' }, plugins: [{ name: 'local-ia-boundaries', setup(build) {
        build.onLoad({ filter: /invoice-preview\.css$/ }, () => ({ loader: 'js', contents: '' }))
        build.onResolve({ filter: /(AuthContext|notifications|UnsavedChangesContext|^\.\/api)$/ }, args => ({ path: args.path === './api' ? (args.importer.includes('ProductPages') ? 'definitions' : args.importer.includes('PlatformSubscription') ? 'platform' : 'einvoice') : args.path.split('/').pop(), namespace: 'ia' }))
        build.onLoad({ filter: /.*/, namespace: 'ia' }, args => ({ loader: 'js', contents: {
          AuthContext: 'const current={organizationId:"ORG",roles:["ORG_ADMIN"]},platform={roles:["SUPER_ADMIN"]};export const useAuth=()=>({currentUser:current,platformUser:platform});',
          notifications: 'export const useNotify=()=>({success:x=>window.__ia.notices.push(x),error:x=>window.__ia.notices.push(x)});',
          UnsavedChangesContext: 'export const useUnsavedChanges=()=>({setDirty(){}});',
          definitions: 'export const definitionsApi=new Proxy({}, {get:(_,key)=>(...args)=>window.__ia.definitions[key](...args)});',
          platform: 'export const platformApi=new Proxy({}, {get:(_,key)=>(...args)=>window.__ia.platform[key](...args)});',
          einvoice: 'export const einvoiceApi=new Proxy({}, {get:(_,key)=>(...args)=>window.__ia.einvoice[key](...args)});'
        }[args.path] }))
      } }] })
      fs.writeFileSync(path.join(runtime, 'renderer.js'), bundle.outputFiles[0].text)
      fs.writeFileSync(path.join(runtime, 'index.html'), '<!doctype html><html><body><div id="root"></div></body></html>')
      const run = require('node:child_process').spawnSync(require('electron'), [__filename, '--ia-child', runtime], { cwd: root, encoding: 'utf8', windowsHide: true, timeout: 45000 })
      assert.equal(run.status, 0, run.stderr)
      const line = run.stdout.split(/\r?\n/).find(line => line.startsWith('IA_RESULTS=')); assert.ok(line, run.stderr)
      const results = JSON.parse(line.slice('IA_RESULTS='.length)); assert.equal(results.length, 8)
      for (const result of results) await t.test(result.name, () => assert.equal(result.ok, true, result.error))
    } finally {
      assert.ok(path.resolve(runtime).startsWith(path.join(root, 'out') + path.sep))
      fs.rmSync(runtime, { recursive: true, force: true })
    }
  })
}
