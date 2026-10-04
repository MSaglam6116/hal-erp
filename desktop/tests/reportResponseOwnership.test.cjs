const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const root = path.resolve(__dirname, '..')

if (process.argv.includes('--wave2-child')) {
  const { app, BrowserWindow } = require('electron')
  const index = process.argv.indexOf('--wave2-child'), runtime = process.argv[index + 1]
  fs.mkdirSync(path.join(runtime, 'user-data'), { recursive: true })
  app.setPath('userData', path.join(runtime, 'user-data'))
  app.disableHardwareAcceleration()
  app.whenReady().then(async () => {
    const win = new BrowserWindow({ show: false, webPreferences: { sandbox: true, contextIsolation: true, nodeIntegration: false } })
    win.webContents.session.webRequest.onBeforeRequest((details, done) => done({ cancel: /^https?:/.test(details.url) }))
    await win.loadURL('data:text/html,<html><body><div id="root"></div></body></html>')
    win.webContents.debugger.attach('1.3')
    await win.webContents.debugger.sendCommand('Emulation.setTimezoneOverride', { timezoneId: 'Europe/Istanbul' })
    await win.webContents.executeJavaScript(fs.readFileSync(process.argv[index + 2], 'utf8'))
    const apiEvidence = path.join(root, '..', 'backend', 'target', 'report-date-evidence', 'Europe-Istanbul')
    if (fs.existsSync(path.join(apiEvidence, 'report.json'))) {
      const evidence = { page: JSON.parse(fs.readFileSync(path.join(apiEvidence, 'report.json'), 'utf8')), csv: fs.readFileSync(path.join(apiEvidence, 'report.csv'), 'utf8') }
      await win.webContents.executeJavaScript('window.__reportDateEvidence=' + JSON.stringify(evidence))
    }
    const results = await win.webContents.executeJavaScript('window.runWaveTwoReportScenarios()')
    try {
      await win.webContents.executeJavaScript('window.prepareDateReportForPrint()')
      await win.webContents.insertCSS(fs.readFileSync(path.join(root, 'src', 'renderer', 'styles', 'app.css'), 'utf8'))
      await win.webContents.debugger.sendCommand('Emulation.setEmulatedMedia', { media: 'print' })
      const date = await win.webContents.executeJavaScript('document.querySelector("tbody tr td:nth-child(2)").textContent')
      assert.equal(date, '2026-10-01')
      const pdf = await win.webContents.printToPDF({ landscape: true, pageSize: 'A4', printBackground: true })
      assert.equal(pdf.subarray(0, 5).toString(), '%PDF-')
      assert.ok(pdf.length > 1000)
      const evidenceDir = path.join(root, '..', 'backend', 'target', 'report-date-evidence', 'desktop-print')
      fs.mkdirSync(evidenceDir, { recursive: true }); fs.writeFileSync(path.join(evidenceDir, 'report.pdf'), pdf)
      results.push({ name: 'real PDF from mounted report preserves the print-source calendar date', ok: true,
        evidence: { desktopTimezone: 'Europe/Istanbul', printedDate: date, pdfBytes: pdf.length,
          apiEvidenceUsed: fs.existsSync(path.join(apiEvidence, 'report.json')) } })
    } catch (error) { results.push({ name: 'real PDF from mounted report preserves the print-source calendar date', ok: false, error: error.stack }) }
    process.stdout.write('WAVE2_RESULTS=' + JSON.stringify(results) + '\n')
    win.destroy(); app.exit(results.every(result => result.ok) ? 0 : 1)
  }).catch(error => { process.stderr.write(String(error.stack) + '\n'); app.exit(1) })
} else {
  const test = require('node:test')
  const source = `
    import React,{act,useState} from 'react';
    import {createRoot} from 'react-dom/client';
    import {MemoryRouter} from 'react-router-dom';
    import {ReportTablePage} from './src/renderer/features/reports/ReportTablePage';
    import {ReportsPage} from './src/renderer/features/reports/ReportsPage';
    import {clearRememberedState} from './src/renderer/shared/rememberedState';
    import {toBase64} from './src/renderer/features/einvoice/encoding';
    globalThis.IS_REACT_ACT_ENVIRONMENT=true;
    let fixture,root;
    const check=(value,message)=>{if(!value)throw Error(message)};
    const deferred=()=>{let resolve,reject;const promise=new Promise((yes,no)=>{resolve=yes;reject=no});return {promise,resolve,reject}};
    const page=(label,number=0)=>({content:[{saleNumber:label,customerName:label,branchCode:label,totalAmount:100}],number,size:25,totalElements:label==='B'?900:label==='C'?901:100,totalPages:4,first:number===0,last:false,summary:{saleCount:label==='B'?900:label==='C'?901:100,totalAmount:100}});
    const text=()=>document.body.textContent;
    const click=async(selector)=>{const button=typeof selector==='string'?document.querySelector(selector):selector;check(button&&!button.disabled,'enabled control missing');await act(async()=>button.click())};
    const labelButton=label=>Array.from(document.querySelectorAll('button')).find(button=>button.textContent===label);
    const finish=async(index,label,number=0)=>act(async()=>fixture.requests[index].resolve(page(label,number)));
    async function filter(key,value){if(!document.querySelector('#report-filter-panel'))await click('.filter-button');const control=key==='from'||key==='to'?document.querySelectorAll('.filter-date-row input')[key==='from'?0:1]:Array.from(document.querySelectorAll('.filter-select')).find(label=>label.textContent.startsWith(key))?.querySelector('select');check(control,'filter missing: '+key);await act(async()=>{Object.getOwnPropertyDescriptor(control.tagName==='SELECT'?HTMLSelectElement.prototype:HTMLInputElement.prototype,'value').set.call(control,value);control.dispatchEvent(new Event(control.tagName==='SELECT'?'change':'input',{bubbles:true}))})}
    const branch=id=>filter('Şube',id);
    function Probe(){const [kind,setKind]=useState('sales');const [home,setHome]=useState(false);const [revision,setRevision]=useState(0);fixture.home=setHome;fixture.kind=setKind;fixture.rerender=()=>setRevision(value=>value+1);return <MemoryRouter>{home?<ReportsPage/>:<ReportTablePage kind={kind}/>}<span hidden>{revision}</span></MemoryRouter>}
    const branches=ids=>ids.map(id=>({id,code:id,name:id}));
    const permissions=async(roles,ids)=>{fixture.auth={...fixture.auth,currentUser:{...fixture.auth.currentUser,roles,accessibleBranches:branches(ids)}};await act(async()=>fixture.rerender())};
    const headlines=async(indices,amount)=>{for(const index of indices)await act(async()=>fixture.requests[index].resolve({summary:{totalAmount:amount,grossProfit:amount,totalBalance:amount,partyCount:amount/100,marginPercent:90}}))};
    const headlineText=()=>Array.from(document.querySelectorAll('.report-kpi-card strong')).map(element=>element.textContent).join(' ');
    async function mount({roles=['ORG_ADMIN'],branchIds=['A','B','C'],deferOptions=false}={}){
      if(root)await act(async()=>root.unmount());clearRememberedState();
      fixture={requests:[],blobs:[],options:[],pdf:[],csv:[],notices:[],timers:[],deferOptions,auth:{currentUser:{id:'ADMIN',organizationId:'ORG-A',organizationName:'Synthetic',roles,accessibleBranches:branches(branchIds)},selectedBranch:{id:'A',code:'A',name:'A'}}};
      fixture.request=(url,blob=false)=>{const request=deferred();request.url=url;(blob?fixture.blobs:fixture.requests).push(request);return request.promise};
      fixture.option=(org)=>{if(!fixture.deferOptions)return Promise.resolve([]);const request=deferred();request.org=org;fixture.options.push(request);return request.promise};
      window.__wave2=fixture;
      window.desktop={savePdf:async()=>{fixture.pdf.push(text());return 'saved'},saveCsv:async(name,content)=>{fixture.csv.push({name,content});return 'saved'}};
      root=createRoot(document.getElementById('root'));await act(async()=>root.render(<Probe/>));
    }
    const realTimer=window.setTimeout.bind(window);
    window.setTimeout=(callback,delay,...args)=>{if(delay===120){fixture.timers.push(()=>callback(...args));return 123456}return realTimer(callback,delay,...args)};
    const exportMenu=async label=>{await click('.export-button');await click(Array.from(document.querySelectorAll('.export-panel button')).find(button=>button.querySelector('strong')?.textContent===label))};
    const flushPdf=async()=>act(async()=>{const callback=fixture.timers.shift();check(callback,'PDF capture timer missing');callback()});
    const scenarios=[
      ...[['sales',{status:'COMPLETED'},['Tamamlandı']],['goods-receipts',{status:'COMPLETED'},['Tamamlandı']],
        ['customer-collections',{status:'COMPLETED',paymentMethod:'CASH'},['Tamamlandı','Nakit']],
        ['customer-risk',{configuredStatus:'NORMAL',effectiveStatus:'WARNING'},['Normal','Uyarı']]].map(([kind,fields,labels])=>[
        kind+' mounted report displays business labels while request filters remain canonical',async()=>{
          await mount();if(kind!=='sales')await act(async()=>fixture.kind(kind));
          await act(async()=>fixture.requests.at(-1).resolve({...page('Synthetic'),content:[{...page('Synthetic').content[0],...fields}]}));
          const cells=document.querySelector('tbody').textContent;
          for(const label of labels)check(cells.includes(label),'missing localized label '+label);
          for(const value of Object.values(fields))check(!cells.includes(value),'raw enum visible '+value);
          if(kind==='sales'){
            await filter('Durum','COMPLETED');check(fixture.requests.at(-1).url.includes('status=COMPLETED'),'localized filter changed canonical request');
            await act(async()=>fixture.requests.at(-1).resolve({...page('Synthetic'),content:[{...page('Synthetic').content[0],...fields}]}));
            await exportMenu('CSV olarak kaydet');await act(async()=>fixture.blobs[0].resolve({text:async()=> '\\uFEFF"Durum"\\r\\n"Tamamlandı"\\r\\n'}));
            check(fixture.csv[0].content.includes('Tamamlandı')&&!fixture.csv[0].content.includes('COMPLETED'),'export lost localized backend CSV');
          }
        }]),
      ['SQL DATE API strings display unchanged for all five business boundary dates',async()=>{
        await mount();const dates=['2026-10-01','2026-01-01','2026-03-29','2026-10-25','2026-12-31'];
        const rows=dates.map((date,index)=>({...page('DATE').content[0],saleId:'DATE-'+index,saleDate:date}));
        await act(async()=>fixture.requests[0].resolve({...page('DATE'),content:rows}));
        const values=Array.from(document.querySelectorAll('tbody tr')).map(row=>row.children[1].textContent);
        check(JSON.stringify(values)===JSON.stringify(dates),'calendar dates changed in actual ReportTablePage');
        check(Intl.DateTimeFormat().resolvedOptions().timeZone==='Europe/Istanbul','desktop reproduction timezone wrong');
        check(!document.querySelector('tbody').textContent.includes('T21:00:00'),'previous-day timestamp displayed');
      }],
      ['receipt, financial, risk and profitability sibling DATE columns display as dates',async()=>{
        const cases=[['goods-receipts',{receiptDate:'2026-10-01'}],['customer-collections',{transactionDate:'2026-10-01'}],
          ['producer-payments',{transactionDate:'2026-10-01'}],['customer-risk',{validFrom:'2026-10-01',validTo:'2026-12-31'}],
          ['profitability/sales',{saleDate:'2026-10-01'}]];
        for(const [kind,fields] of cases){await mount();await act(async()=>fixture.kind(kind));
          await act(async()=>fixture.requests[fixture.requests.length-1].resolve({...page('DATE'),content:[{...page('DATE').content[0],...fields}]}));
          const cells=Array.from(document.querySelectorAll('tbody td')).map(cell=>cell.textContent);
          for(const date of Object.values(fields))check(cells.includes(date),'sibling calendar date changed: '+kind);
        }
      }],
      ['calendar date CSV reaches the actual export save boundary unchanged',async()=>{
        await mount();const evidence=window.__reportDateEvidence??{page:{...page('DATE'),content:[{...page('DATE').content[0],saleDate:'2026-10-01'}]},csv:'"Date"\\r\\n"2026-10-01"\\r\\n'};
        await act(async()=>fixture.requests[0].resolve(evidence.page));await exportMenu('CSV olarak kaydet');
        await act(async()=>fixture.blobs[0].resolve({text:async()=>evidence.csv}));
        check(fixture.csv.length===1&&fixture.csv[0].content.endsWith(evidence.csv),'CSV bytes changed');
        check(fixture.csv[0].content.includes('"2026-10-01"')&&!fixture.csv[0].content.includes('T21:00:00'),'CSV date is an instant');
      }],
      ['calendar date PDF save captures the current mounted report without timezone compensation',async()=>{
        await mount();const evidence=window.__reportDateEvidence?.page??{...page('DATE'),content:[{...page('DATE').content[0],saleDate:'2026-10-01'}]};
        await act(async()=>fixture.requests[0].resolve(evidence));await exportMenu('PDF olarak kaydet');await flushPdf();
        check(fixture.pdf.length===1&&fixture.pdf[0].includes('2026-10-01')&&!fixture.pdf[0].includes('T21:00:00'),'PDF save source changed calendar date');
      }],
      ['branch late A cannot replace B rows, totals or export eligibility',async()=>{await mount();await branch('B');check(document.querySelector('.export-button').disabled,'stale export enabled');await finish(1,'B');await finish(0,'A');check(text().includes('B')&&!document.querySelector('tbody').textContent.includes('A')&&text().includes('900 kayıt'),'stale branch rows/totals');}],
      ['date-range response belongs to its exact requested dates',async()=>{await mount();await filter('from','2026-09-01');check(fixture.requests[1].url.includes('from=2026-09-01'),'date did not create new query');await finish(1,'B');await finish(0,'A');check(document.querySelector('tbody').textContent.includes('B')&&!document.querySelector('tbody').textContent.includes('A'),'stale dates');}],
      ['report kind change rejects prior report data',async()=>{await mount();await act(async()=>fixture.kind('customer-sales'));check(fixture.requests[1].url.includes('/customer-sales?'),'kind missing');await finish(1,'B');await finish(0,'A');check(document.querySelector('tbody').textContent.includes('B')&&!document.querySelector('tbody').textContent.includes('A'),'stale kind');}],
      ['pagination and branch changes retain newest page and totals',async()=>{await mount();await finish(0,'A');await click(labelButton('Sonraki'));check(fixture.requests[1].url.includes('page=1'),'page did not change');await branch('B');await finish(2,'B');await click(labelButton('Sonraki'));await finish(3,'C',1);await finish(1,'A',1);check(document.querySelector('tbody').textContent.includes('C')&&text().includes('901 kayıt')&&text().includes('Sayfa 2 / 4'),'stale page overwrite');}],
      ['stale error cannot replace newer success or loading state',async()=>{await mount();await branch('B');await finish(1,'B');await act(async()=>fixture.requests[0].reject(Error('old error')));check(!document.querySelector('.page-error')&&!document.querySelector('.export-button').disabled,'stale error/finally');}],
      ['stale success cannot clear the newer failure or enable export',async()=>{await mount();await branch('B');await act(async()=>fixture.requests[1].reject(Error('current error')));await finish(0,'A');check(!!document.querySelector('.page-error')&&!document.querySelector('tbody')&&document.querySelector('.export-button').disabled,'old success cleared error');}],
      ['obsolete CSV completion cannot save; current export uses B query and data',async()=>{await mount();await finish(0,'A');await exportMenu('CSV olarak kaydet');await branch('B');await finish(1,'B');await act(async()=>fixture.blobs[0].resolve({text:async()=> 'STALE-A'}));check(fixture.csv.length===0,'obsolete CSV saved');await exportMenu('CSV olarak kaydet');check(fixture.blobs[1].url.includes('branchId=B'),'B export query wrong');await act(async()=>fixture.blobs[1].resolve({text:async()=> 'CURRENT-B'}));check(fixture.csv.length===1&&fixture.csv[0].content.endsWith('CURRENT-B'),'valid B CSV failed');}],
      ['obsolete delayed PDF cannot capture; valid B PDF captures current data',async()=>{await mount();await finish(0,'A');await exportMenu('PDF olarak kaydet');await branch('B');await finish(1,'B');await flushPdf();check(fixture.pdf.length===0,'obsolete PDF invoked');await exportMenu('PDF olarak kaydet');await flushPdf();check(fixture.pdf.length===1&&fixture.pdf[0].includes('900 kayıt'),'valid B PDF failed');}],
      ['rapid A-to-B-to-C retains C after both obsolete responses',async()=>{await mount();await branch('B');await branch('C');await finish(2,'C');await finish(1,'B');await finish(0,'A');check(document.querySelector('tbody').textContent.includes('C')&&text().includes('901 kayıt'),'rapid context lost C');}],
      ['same-context refresh owns a new generation',async()=>{await mount();await act(async()=>fixture.actions.refresh());await finish(1,'B');await finish(0,'A');check(document.querySelector('tbody').textContent.includes('B'),'older same-context response accepted');}],
      ['organization and option requests cannot leak older labels or report data',async()=>{await mount();fixture.deferOptions=true;await branch('B');const old=fixture.options[0];fixture.auth={...fixture.auth,currentUser:{...fixture.auth.currentUser,organizationId:'ORG-B'}};await act(async()=>fixture.rerender());const current=fixture.options.find(request=>request.org==='ORG-B');check(old&&current,'option requests missing');await act(async()=>current.resolve([{id:'new',name:'NEW-ORG-B'}]));await act(async()=>old.resolve([{id:'old',name:'OLD-ORG-A'}]));await finish(2,'C');await finish(1,'B');await finish(0,'A');check(text().includes('NEW-ORG-B')&&!text().includes('OLD-ORG-A')&&text().includes('901 kayıt'),'old organization options/report accepted');}],
      ['report-centre organization change invalidates headlines and obsolete requests',async()=>{await mount();await act(async()=>fixture.home(true));fixture.auth={...fixture.auth,currentUser:{...fixture.auth.currentUser,organizationId:'ORG-B'}};await act(async()=>fixture.rerender());check(fixture.requests.length===7,'organization did not restart headline requests');check(!document.querySelector('.report-kpis'),'old headlines visible');for(const index of [4,5,6])await act(async()=>fixture.requests[index].resolve({summary:{totalAmount:900,grossProfit:900,totalBalance:900,partyCount:9,marginPercent:90}}));for(const index of [1,2,3])await act(async()=>fixture.requests[index].resolve({summary:{totalAmount:100,grossProfit:100,totalBalance:100,partyCount:1,marginPercent:10}}));const values=Array.from(document.querySelectorAll('.report-kpi-card strong')).map(element=>element.textContent).join(' ');check(values.includes('900')&&!values.includes('100'),'old organization headlines accepted');check(fixture.requests.length===7,'unexpected re-request');}],
      ['report-centre branch change cannot retain previously loaded figures',async()=>{await mount();await act(async()=>fixture.home(true));for(const index of [1,2,3])await act(async()=>fixture.requests[index].resolve({summary:{totalAmount:100,grossProfit:100,totalBalance:100,partyCount:1,marginPercent:10}}));fixture.auth={...fixture.auth,selectedBranch:{id:'B',code:'B',name:'B'}};await act(async()=>fixture.rerender());check(!document.querySelector('.report-kpis'),'loaded A figures shown under B');check(fixture.requests[4].url.includes('branchId=B'),'headline branch wrong');for(const index of [4,5,6])await act(async()=>fixture.requests[index].resolve({summary:{totalAmount:900,grossProfit:900,totalBalance:900,partyCount:9,marginPercent:90}}));const values=Array.from(document.querySelectorAll('.report-kpi-card strong')).map(element=>element.textContent).join(' ');check(values.includes('900')&&!values.includes('100'),'B headline load failed');}],
      ['ORG_ADMIN to MANAGER rejects the closure-audit all-branch response and totals',async()=>{
        await mount();await branch('');const requestsBefore=fixture.requests.length;
        await permissions(['MANAGER'],['A']);check(fixture.requests.length===requestsBefore+1,'permission change did not start authoritative request');
        check(!document.querySelector('tbody')&&document.querySelector('.export-button').disabled,'privileged data stayed actionable');
        await finish(2,'B');await finish(1,'OLD-ADMIN-WIDE');await finish(0,'OLD-ADMIN-WIDE');
        const oldAdminRowsAccepted=document.querySelector('tbody').textContent.includes('OLD-ADMIN-WIDE');
        check(!oldAdminRowsAccepted&&document.querySelector('tbody').textContent.includes('B'),'old admin rows accepted');
        check(document.querySelector('.report-summary').textContent.includes('900')&&text().includes('900 kayıt'),'old admin totals replaced manager totals');
        check(text().includes('Sayfa 1 / 4')&&fixture.csv.length===0&&fixture.pdf.length===0,'stale paging or save boundary');
        fixture.evidence={requestsBefore,requestsAfter:fixture.requests.length,oldAdminRowsAccepted,staleSaveBoundary:fixture.csv.length+fixture.pdf.length===0?'NOT_REACHED':'REACHED'};
      }],
      ['MANAGER branch reduction A,B to A rejects the earlier scoped request',async()=>{
        await mount({roles:['MANAGER'],branchIds:['A','B']});await branch('');await permissions(['MANAGER'],['A']);
        check(fixture.requests.length===3,'branch removal did not invalidate request');await finish(2,'B');await finish(1,'OLD-WIDER');await finish(0,'OLD-WIDER');
        check(document.querySelector('tbody').textContent.includes('B')&&!text().includes('OLD-WIDER'),'removed branch scope accepted');
      }],
      ['MANAGER branch expansion A to A,B rejects the earlier scoped request',async()=>{
        await mount({roles:['MANAGER'],branchIds:['A']});await branch('');await permissions(['MANAGER'],['A','B']);
        check(fixture.requests.length===3,'branch addition did not invalidate request');await finish(2,'B');await finish(1,'OLD-NARROWER');await finish(0,'OLD-NARROWER');
        check(document.querySelector('tbody').textContent.includes('B')&&!text().includes('OLD-NARROWER'),'added branch scope lost');
      }],
      ['different roles that both allow the report still own distinct requests',async()=>{
        await mount({roles:['MANAGER'],branchIds:['A']});await permissions(['SALES'],['A']);
        check(fixture.requests.length===2,'allowed role change ignored');await finish(1,'B');await finish(0,'OLD-ROLE');
        check(document.querySelector('tbody').textContent.includes('B')&&!text().includes('OLD-ROLE'),'obsolete allowed role response');
      }],
      ['equivalent reordered roles preserve pending requests, loaded rows and filter options',async()=>{
        await mount({roles:['MANAGER','SALES'],branchIds:['A','B'],deferOptions:true});
        await permissions(['SALES','MANAGER','SALES'],['A','B']);
        check(fixture.requests.length===1&&fixture.options.length===2,'equivalent roles restarted requests');
        await finish(0,'B');await act(async()=>fixture.options[0].resolve([{id:'same',name:'SAME-PERMISSIONS'}]));await click('.filter-button');
        check(text().includes('SAME-PERMISSIONS'),'equivalent roles cancelled filter options');
        await permissions(['MANAGER','SALES'],['A','B']);
        check(fixture.requests.length===1&&fixture.options.length===2&&document.querySelector('tbody').textContent.includes('B')&&!document.querySelector('.loading-state'),'equivalent roles cleared valid data');
      }],
      ['equivalent reordered branches preserve rows and a pending valid CSV save',async()=>{
        await mount({roles:['MANAGER'],branchIds:['A','B'],deferOptions:true});await permissions(['MANAGER'],['B','A']);
        check(fixture.requests.length===1&&fixture.options.length===2,'branch order restarted requests');await finish(0,'B');await exportMenu('CSV olarak kaydet');
        await permissions(['MANAGER'],['A','B']);await act(async()=>fixture.blobs[0].resolve({text:async()=> 'SAME-SCOPE-B'}));
        check(fixture.requests.length===1&&fixture.options.length===2&&fixture.csv.length===1&&fixture.csv[0].content.endsWith('SAME-SCOPE-B'),'equivalent branches cancelled valid export');
      }],
      ['permission reduction clears displayed rows and makes old export controls inert',async()=>{
        await mount();await finish(0,'OLD-PRIVILEGED');await click('.export-button');const oldButtons=Array.from(document.querySelectorAll('.export-panel button'));
        await permissions(['MANAGER'],['A']);
        check(!document.querySelector('tbody')&&!document.querySelector('.report-summary')&&!document.querySelector('.list-footer')&&document.querySelector('.export-button').disabled,'old displayed evidence retained');
        await act(async()=>oldButtons.forEach(button=>button.click()));
        check(fixture.blobs.length===0&&fixture.pdf.length===0&&fixture.csv.length===0,'old controls reached export/save');await finish(1,'B');
        check(!document.querySelector('.export-button').disabled&&document.querySelector('tbody').textContent.includes('B'),'current data did not restore export');
      }],
      ['permission change during CSV rejects obsolete save and allows the new current export',async()=>{
        await mount();await finish(0,'OLD-PRIVILEGED');await exportMenu('CSV olarak kaydet');await permissions(['MANAGER'],['A']);
        await act(async()=>fixture.blobs[0].resolve({text:async()=> 'OLD-PRIVILEGED-CSV'}));check(fixture.csv.length===0,'obsolete permission CSV reached save');
        await finish(1,'B');await exportMenu('CSV olarak kaydet');await act(async()=>fixture.blobs[1].resolve({text:async()=> 'CURRENT-MANAGER-CSV'}));
        check(fixture.csv.length===1&&fixture.csv[0].content.endsWith('CURRENT-MANAGER-CSV'),'valid current CSV failed');
      }],
      ['permission change during delayed PDF rejects obsolete save and allows current PDF',async()=>{
        await mount();await finish(0,'OLD-PRIVILEGED');await exportMenu('PDF olarak kaydet');await permissions(['MANAGER'],['A']);await flushPdf();
        check(fixture.pdf.length===0,'obsolete permission PDF reached save');await finish(1,'B');await exportMenu('PDF olarak kaydet');await flushPdf();
        check(fixture.pdf.length===1&&fixture.pdf[0].includes('900 kayıt')&&!fixture.pdf[0].includes('OLD-PRIVILEGED'),'current PDF used obsolete content');
      }],
      ['obsolete permission error cannot change current loading or manager success',async()=>{
        await mount();await permissions(['MANAGER'],['A']);await act(async()=>fixture.requests[0].reject(Error('obsolete permission')));
        check(!document.querySelector('.page-error')&&!!document.querySelector('.loading-state')&&document.querySelector('.export-button').disabled,'old error/finally changed current loading');
        await finish(1,'B');check(!document.querySelector('.page-error')&&!document.querySelector('.loading-state')&&document.querySelector('tbody').textContent.includes('B'),'current success lost');
      }],
      ['obsolete permission success cannot clear the current report error',async()=>{
        await mount();await permissions(['MANAGER'],['A']);await act(async()=>fixture.requests[1].reject(Error('current permission')));await finish(0,'OLD-PRIVILEGED');
        check(!!document.querySelector('.page-error')&&!document.querySelector('tbody')&&document.querySelector('.export-button').disabled,'old permission response cleared newer failure');
      }],
      ['filter options belong to canonical permissions and reject old labels and errors',async()=>{
        await mount({roles:['MANAGER'],branchIds:['A','B'],deferOptions:true});await click('.filter-button');
        await act(async()=>fixture.options[0].resolve([{id:'old',name:'OLD-OPTION'}]));check(text().includes('OLD-OPTION'),'old option fixture missing');
        await permissions(['MANAGER'],['A']);check(fixture.options.length===4&&!text().includes('OLD-OPTION'),'old options remained visible');
        await act(async()=>fixture.options[2].resolve([{id:'new',name:'NEW-OPTION'}]));await act(async()=>fixture.options[1].reject(Error('obsolete option permission')));await finish(1,'B');
        check(text().includes('NEW-OPTION')&&!text().includes('OLD-OPTION')&&!document.querySelector('.page-error'),'old options affected current page');
      }],
      ['late filter-option success cannot replace current permission labels',async()=>{
        await mount({roles:['MANAGER'],branchIds:['A','B'],deferOptions:true});await click('.filter-button');await permissions(['MANAGER'],['A']);
        check(fixture.options.length===4,'permission options did not restart');await act(async()=>fixture.options[2].resolve([{id:'new',name:'CURRENT-OPTION'}]));
        await act(async()=>fixture.options[0].resolve([{id:'old',name:'OBSOLETE-OPTION'}]));await finish(1,'B');
        check(text().includes('CURRENT-OPTION')&&!text().includes('OBSOLETE-OPTION'),'late option success escaped permission owner');
      }],
      ['pending report-centre headlines reject a changed branch permission set',async()=>{
        await mount({roles:['MANAGER'],branchIds:['A','B']});await act(async()=>fixture.home(true));await permissions(['MANAGER'],['A']);
        check(fixture.requests.length===7,'branch permissions did not restart headlines');await headlines([4,5,6],900);await headlines([1,2,3],100);
        check(headlineText().includes('900')&&!headlineText().includes('100'),'obsolete branch permissions replaced headlines');
      }],
      ['loaded report-centre headlines invalidate immediately on permission reduction',async()=>{
        await mount();await act(async()=>fixture.home(true));await headlines([1,2,3],100);check(!!document.querySelector('.report-kpis'),'old headlines missing');
        await permissions(['MANAGER'],['A']);check(!document.querySelector('.report-kpis')&&fixture.requests.length===7,'privileged headlines retained');await headlines([4,5,6],900);
        check(headlineText().includes('900')&&!headlineText().includes('100'),'current headlines failed');
      }],
      ['report-centre canonical reordering preserves pending and displayed headlines',async()=>{
        await mount({roles:['MANAGER','SALES'],branchIds:['A','B']});await act(async()=>fixture.home(true));await permissions(['SALES','MANAGER'],['B','A']);
        check(fixture.requests.length===4,'equivalent headline permissions restarted requests');await headlines([1,2,3],900);await permissions(['MANAGER','SALES'],['A','B']);
        check(fixture.requests.length===4&&headlineText().includes('900'),'equivalent permissions cleared headlines');
      }],
      ['browser UTF-8 encoder roundtrips 1 MiB and both current document bounds',async()=>{for(const size of [1_048_576,4_500_000,6_000_000]){const xml='<Invoice>'+ 'x'.repeat(size-19)+'</Invoice>';const encoded=toBase64(xml);check(atob(encoded)===xml,'browser bytes differ at '+size)}const unicode='<Invoice>İzmir 😀🍇</Invoice>';check(new TextDecoder().decode(Uint8Array.from(atob(toBase64(unicode)),char=>char.charCodeAt(0)))===unicode,'browser unicode changed');}]
    ];
    window.runWaveTwoReportScenarios=async()=>{const results=[];for(const [name,run] of scenarios){try{await run();results.push({name,ok:true,evidence:fixture.evidence})}catch(error){results.push({name,ok:false,error:error.stack})}}if(root)await act(async()=>root.unmount());return results};
    window.prepareDateReportForPrint=async()=>{await mount();await act(async()=>fixture.requests[0].resolve(window.__reportDateEvidence?.page??{...page('DATE'),content:[{...page('DATE').content[0],saleDate:'2026-10-01'}]}))};
  `
  test('mounted report request ownership and browser document encoding', async t => {
    fs.mkdirSync(path.join(root, 'out'), { recursive: true })
    const runtime = fs.mkdtempSync(path.join(root, 'out', 'wave2-reports-'))
    try {
      const bundle = await require('esbuild').build({ stdin: { contents: source, loader: 'jsx', resolveDir: root }, bundle: true,
        platform: 'browser', format: 'iife', write: false, define: { 'process.env.NODE_ENV': '"development"' },
        plugins: [{ name: 'offline-boundaries', setup(build) {
          build.onResolve({ filter: /(AuthContext|notifications|KeyboardShortcutsContext|\/api\/client|definitions\/api|treasury\/api)$/ }, args => ({ path: args.path, namespace: 'wave2' }))
          build.onLoad({ filter: /.*/, namespace: 'wave2' }, args => ({ loader: 'js', contents:
            args.path.endsWith('AuthContext') ? 'export const useAuth=()=>window.__wave2.auth;' :
            args.path.endsWith('notifications') ? 'export const useNotify=()=>({success:message=>window.__wave2.notices.push(message),error:message=>window.__wave2.notices.push(message)});' :
            args.path.endsWith('KeyboardShortcutsContext') ? 'export const useShortcutActions=actions=>{window.__wave2.actions=actions};' :
            args.path.endsWith('definitions/api') ? 'export const definitionsApi={listCustomers:org=>window.__wave2.option(org),listProducers:org=>window.__wave2.option(org),listProducts:org=>window.__wave2.option(org)};' :
            args.path.endsWith('treasury/api') ? 'export const treasuryApi={list:()=>Promise.resolve([])};' :
            'export class ApiClientError extends Error{};export const apiRequest=url=>window.__wave2.request(url);export const apiBlob=url=>window.__wave2.request(url,true);'
          }))
        } }] })
      const script = path.join(runtime, 'renderer.js'); fs.writeFileSync(script, bundle.outputFiles[0].text)
      const results = await new Promise((resolve, reject) => {
        const child = require('node:child_process').spawn(require('electron'), [__filename, '--wave2-child', runtime, script], { cwd: root, windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] })
        let stdout = '', stderr = ''; child.stdout.on('data', value => { stdout += value }); child.stderr.on('data', value => { stderr += value })
        const timeout = setTimeout(() => { child.kill(); reject(Error('mounted test timeout')) }, 90000)
        child.on('error', error => { clearTimeout(timeout); reject(error) })
        child.on('exit', () => { clearTimeout(timeout); const line = stdout.split(/\r?\n/).find(value => value.startsWith('WAVE2_RESULTS='));
          if (!line) reject(Error('No mounted results: ' + stderr)); else resolve(JSON.parse(line.slice('WAVE2_RESULTS='.length))) })
      })
      assert.equal(results.length, 39)
      for (const result of results) {
        if (result.evidence) console.log('F09_EVIDENCE=' + JSON.stringify(result.evidence))
        await t.test(result.name, () => assert.equal(result.ok, true, result.error))
      }
    } finally {
      assert.ok(path.resolve(runtime).startsWith(path.join(root, 'out') + path.sep))
      fs.rmSync(runtime, { recursive: true, force: true, maxRetries: 3 })
    }
  })
}
