const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')

if (process.argv.includes('--wave1-child')) {
  const { app, BrowserWindow } = require('electron')
  const index = process.argv.indexOf('--wave1-child')
  const runtime = process.argv[index + 1], bundle = process.argv[index + 2]
  fs.mkdirSync(path.join(runtime, 'user-data'), { recursive: true })
  app.setPath('userData', path.join(runtime, 'user-data'))
  app.commandLine.appendSwitch('disable-gpu')
  app.whenReady().then(async () => {
    const win = new BrowserWindow({ show: false, webPreferences: { sandbox: true, contextIsolation: true, nodeIntegration: false } })
    // No backend/server/provider: mount real React and Router entirely in this isolated window.
    win.webContents.session.webRequest.onBeforeRequest((details, callback) => {
      callback({ cancel: /^https?:/.test(details.url) })
    })
    await win.loadURL('data:text/html,<html><body><div id="root"></div></body></html>')
    await win.webContents.executeJavaScript(fs.readFileSync(bundle, 'utf8'))
    const results = await win.webContents.executeJavaScript('window.runWaveOneUserScenarios()')
    process.stdout.write('WAVE1_RESULTS=' + JSON.stringify(results) + '\n')
    win.destroy(); app.exit(results.every(result => result.ok) ? 0 : 1)
  }).catch(error => { process.stderr.write(String(error.stack) + '\n'); app.exit(1) })
} else {
  const test = require('node:test')
  const { spawn } = require('node:child_process')
  const esbuild = require('esbuild')
  const root = path.resolve(__dirname, '..')
  const scenarioSource = `
    import React, {act} from 'react';
    import {createRoot} from 'react-dom/client';
    import {MemoryRouter,Routes,Route,useNavigate} from 'react-router-dom';
    import {UserDetailPage} from './src/renderer/features/users/UserDetailPage';
    import {UserAccessEditPage} from './src/renderer/features/users/UserAccessEditPage';
    globalThis.IS_REACT_ACT_ENVIRONMENT=true;
    let fixture,root;
    const check=(value,message)=>{if(!value)throw Error(message)};
    const deferred=()=>{let resolve,reject;const promise=new Promise((yes,no)=>{resolve=yes;reject=no});return {promise,resolve,reject}};
    const user=(id,username=id)=>({id,username,firstName:id,lastName:id,email:null,active:false,
      roles:id==='A'?['ORG_ADMIN','MANAGER']:['SALES'],assignedBranches:[{id:'branch-'+id,code:id,name:id}],accessibleBranches:[],
      createdAt:'2026-10-01T00:00:00Z',updatedAt:'2026-10-01T00:00:00Z'});
    const body=()=>document.body.textContent;
    const buttons=()=>Array.from(document.querySelectorAll('button'));
    const click=async(text,scope=document)=>{const button=Array.from(scope.querySelectorAll('button')).find(b=>b.textContent===text);check(button&&!button.disabled,'enabled button missing: '+text);await act(async()=>button.click())};
    const navigate=async(id,access=false)=>act(async()=>fixture.navigate('/users/'+id+(access?'/access':'')));
    const finish=async(id,index=0,username=id)=>act(async()=>fixture.pending[id][index].resolve(user(id,username)));
    function Probe(){fixture.navigate=useNavigate();return <Routes><Route path='/users/:userId' element={<UserDetailPage/>}/><Route path='/users/:userId/access' element={<UserAccessEditPage/>}/></Routes>}
    async function mount(access=false){
      if(root)await act(async()=>root.unmount());
      fixture={pending:{},writes:[],notices:[],currentUser:{id:'ADMIN',roles:['ORG_ADMIN'],accessibleBranches:['A','B','C'].map(id=>({id:'branch-'+id,code:id,name:id}))}};
      fixture.api={get(id){const request=deferred();(fixture.pending[id]??=[]).push(request);return request.promise},
        async setActive(id,value){fixture.writes.push({kind:'active',id,value});if(fixture.activation)return fixture.activation.promise;return {...user(id),active:value}},
        async resetPassword(id,password){fixture.writes.push({kind:'password',id});},
        async updateAccess(id,value){fixture.writes.push({kind:'access',id,value});}};
      window.__wave1=fixture;root=createRoot(document.getElementById('root'));
      await act(async()=>root.render(<MemoryRouter initialEntries={['/users/A'+(access?'/access':'')]}><Probe/></MemoryRouter>));
    }
    const scenarios=[
      ['detail A-to-B late response retains B and valid activation targets B',async()=>{await mount();await navigate('B');await finish('B');await finish('A');check(document.querySelector('h1').textContent==='B','stale detail replaced B');await click('Aktif Et');check(fixture.writes.length===1&&fixture.writes[0].id==='B'&&fixture.writes[0].value===true,'valid B activation wrong');}],
      ['route transition clears password dialog and stale confirm cannot reset B',async()=>{await mount();await finish('A');await click('Şifre Sıfırla');const old=document.querySelector('.confirm-dialog .dialog-actions button:last-child');await navigate('B');check(!document.querySelector('.confirm-dialog'),'stale dialog retained');await act(async()=>old.click());check(fixture.writes.length===0,'stale reset submitted');await finish('B');await click('Şifre Sıfırla');const input=document.querySelector('.confirm-dialog input');await act(async()=>{Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set.call(input,'Strong-New-Password-57!');input.dispatchEvent(new Event('input',{bubbles:true}))});await click('Şifreyi Sıfırla',document.querySelector('.confirm-dialog'));check(fixture.writes.length===1&&fixture.writes[0].id==='B','valid B reset failed');}],
      ['detail A-to-B-to-C rejects both older responses',async()=>{await mount();await navigate('B');await navigate('C');await finish('C');await finish('B');await finish('A');check(document.querySelector('h1').textContent==='C','rapid route lost C');}],
      ['access late A cannot populate B roles or branches; valid B save works',async()=>{await mount(true);await navigate('B',true);await finish('B');await finish('A');check(document.querySelector('h1').textContent==='B','stale access name');const roles=Array.from(document.querySelectorAll('.role-options input'));check(!roles[0].checked&&!roles[1].checked&&roles[2].checked,'A roles populated B');await act(async()=>roles[1].click());await click('Erişimi Kaydet');const write=fixture.writes[0];check(write.id==='B'&&write.value.roles.includes('SALES')&&write.value.roles.includes('MANAGER')&&!write.value.roles.includes('ORG_ADMIN')&&JSON.stringify(write.value.branchIds)==='["branch-B"]','access payload borrowed A');}],
      ['access transition removes actionable A form while B loads',async()=>{await mount(true);await finish('A');const old=document.querySelector('.role-options input');await navigate('B',true);check(!document.querySelector('.role-options'),'A access form retained');await act(async()=>old.click());check(fixture.writes.length===0,'stale access submitted');await finish('A');check(!document.querySelector('.role-options'),'late A enabled B form');await finish('B');check(document.querySelector('h1').textContent==='B','B load failed');}],
      ['obsolete errors do not replace B success; current errors remain visible',async()=>{await mount();await navigate('B');await finish('B');await act(async()=>fixture.pending.A[0].reject(Error('obsolete')));check(!document.querySelector('.page-error')&&document.querySelector('h1').textContent==='B','obsolete error leaked');await navigate('C');await act(async()=>fixture.pending.C[0].reject(Error('current')));check(!!document.querySelector('.page-error')&&!buttons().some(b=>b.textContent==='Aktif Et'),'current error left stale mutation');}],
      ['obsolete activation completion cannot replace the newer user',async()=>{await mount();await finish('A');fixture.activation=deferred();await click('Aktif Et');await navigate('B');await finish('B');await act(async()=>fixture.activation.resolve({...user('A'),active:true}));check(document.querySelector('h1').textContent==='B'&&buttons().some(b=>b.textContent==='Aktif Et'&&!b.disabled),'old mutation changed B');}],
      ['A-to-B-to-A rejects the first A generation',async()=>{await mount();await navigate('B');await navigate('A');await finish('A',1,'Fresh-A');await finish('A',0,'Old-A');await finish('B');check(document.querySelector('h1').textContent==='Fresh-A','first A generation accepted');}]
    ];
    window.runWaveOneUserScenarios=async()=>{const results=[];for(const [name,run] of scenarios){try{await run();results.push({name,ok:true})}catch(error){results.push({name,ok:false,error:error.stack})}}if(root)await act(async()=>root.unmount());return results};
  `
  test('mounted user administration route ownership in isolated Electron', async t => {
    fs.mkdirSync(path.join(root, 'out'), { recursive: true })
    const temporary = fs.mkdtempSync(path.join(root, 'out', 'wave1-users-'))
    try {
      const result = await esbuild.build({ stdin: { contents: scenarioSource, loader: 'jsx', resolveDir: root }, bundle: true,
        format: 'iife', platform: 'browser', write: false, define: { 'process.env.NODE_ENV': '"development"' },
        plugins: [{ name: 'wave1-boundaries', setup(build) {
          build.onResolve({ filter: /(AuthContext|notifications|UnsavedChangesContext|^\.\/api)$/ }, args => ({ path: args.path.split('/').pop(), namespace: 'wave1' }))
          build.onLoad({ filter: /.*/, namespace: 'wave1' }, args => ({ loader: 'js', contents: {
            AuthContext: 'export const useAuth=()=>({currentUser:window.__wave1.currentUser});',
            notifications: 'export const useNotify=()=>({success:message=>window.__wave1.notices.push(message)});',
            UnsavedChangesContext: 'export const useUnsavedChanges=()=>({setDirty(){},guardAction:fn=>fn()});',
            api: 'export const usersApi={get:(...args)=>window.__wave1.api.get(...args),setActive:(...args)=>window.__wave1.api.setActive(...args),resetPassword:(...args)=>window.__wave1.api.resetPassword(...args),updateAccess:(...args)=>window.__wave1.api.updateAccess(...args)};'
          }[args.path] }))
        } }] })
      const bundle = path.join(temporary, 'renderer.js'); fs.writeFileSync(bundle, result.outputFiles[0].text)
      const output = await new Promise((resolve, reject) => {
        const child = spawn(require('electron'), [__filename, '--wave1-child', temporary, bundle], { cwd: root, windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] })
        let stdout = '', stderr = ''; child.stdout.on('data', data => { stdout += data }); child.stderr.on('data', data => { stderr += data })
        const timeout = setTimeout(() => { child.kill(); reject(Error('Electron test timeout')) }, 90000)
        child.on('error', error => { clearTimeout(timeout); reject(error) })
        child.on('exit', code => { clearTimeout(timeout); const line=stdout.split(/\r?\n/).find(value=>value.startsWith('WAVE1_RESULTS='));
          if(!line)reject(Error('Electron test did not return results: '+stderr));else resolve(JSON.parse(line.slice('WAVE1_RESULTS='.length))) })
      })
      assert.equal(output.length, 8)
      for (const result of output) await t.test(result.name, () => assert.equal(result.ok, true, result.error))
    } finally {
      const target = path.resolve(temporary)
      assert.ok(target.startsWith(path.join(root, 'out') + path.sep))
      fs.rmSync(target, { recursive: true, force: true })
    }
  })
}
