'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { execFileSync } = require('node:child_process');
const { begin, generate, verify, sourceState } = require('../release/artifactProvenance.cjs');
const repository = path.resolve(__dirname, '../..');
const jar = 'backend/target/backend-0.1.0.jar', installer = 'desktop/release/HAL ERP Setup 0.1.0.exe';

async function fixture(run) {
  const root = fs.mkdtempSync(path.join(repository, '.tmp-wave3-provenance-'));
  function put(file, bytes) { fs.mkdirSync(path.dirname(path.join(root,file)),{recursive:true}); fs.writeFileSync(path.join(root,file),bytes); }
  put('backend/pom.xml','<project><artifactId>backend</artifactId><version>0.1.0</version></project>');
  put('desktop/package.json',JSON.stringify({version:'0.1.0',build:{artifactName:'HAL ERP Setup ${version}.${ext}'}}));
  const options = {root,kind:'all',receipt:'build.json',output:'manifest.json',manifest:'manifest.json',allowDirty:true};
  try { await run({root,put,options}); }
  finally { assert.ok(root.startsWith(repository+path.sep)); fs.rmSync(root,{recursive:true,force:true}); }
}
test('captures actual HEAD and deterministic artifact bytes, sizes and versions; repeat verification succeeds', async () => fixture(async ({root,put,options}) => {
  const receipt=begin(options); put(jar,Buffer.from([0,1,2,255])); put(installer,'synthetic installer bytes');
  const record=await generate(options);
  assert.equal(record.gitCommit,execFileSync('git',['-C',repository,'rev-parse','HEAD'],{encoding:'utf8',windowsHide:true}).trim());
  assert.equal(record.sourceSha256,receipt.sourceSha256);
  for(const artifact of record.artifacts) {
    const bytes=fs.readFileSync(path.join(root,artifact.path));
    assert.equal(artifact.sha256,crypto.createHash('sha256').update(bytes).digest('hex'));
    assert.equal(artifact.size,bytes.length);assert.equal(artifact.version,'0.1.0');
  }
  assert.deepEqual(await verify(options),record);assert.deepEqual(await verify(options),record);
  assert.ok(Date.parse(record.generatedAtUtc)>=Date.parse(record.startedAtUtc));
}));
test('missing artifact fails clearly and does not write a partial manifest', async () => fixture(async ({root,put,options}) => {
  begin(options);put(jar,'synthetic jar');
  await assert.rejects(generate(options),/Missing artifact: desktop\/release/);
  assert.equal(fs.existsSync(path.join(root,options.output)),false);
}));
test('preexisting stale artifact fails even if HEAD matches', async () => fixture(async ({root,put,options}) => {
  put(jar,'old');put(installer,'old');
  for(const file of [jar,installer])fs.utimesSync(path.join(root,file),new Date(0),new Date(0));
  begin(options);await assert.rejects(generate(options),/predates build receipt/);
}));
test('artifact tampering and removal fail verification', async () => fixture(async ({root,put,options}) => {
  begin(options);put(jar,'original');put(installer,'synthetic');await generate(options);
  put(jar,'changed!');await assert.rejects(verify(options),/integrity mismatch/);
  fs.unlinkSync(path.join(root,jar));await assert.rejects(verify(options),/Missing artifact/);
}));
test('receipt and manifest are write-once; recording does not serialize secrets or source bytes', async () => fixture(async ({root,put,options}) => {
  begin(options);assert.throws(()=>begin(options),/EEXIST/);
  put(jar,'SYNTHETIC_SECRET_MARKER_NOT_A_CREDENTIAL');put(installer,'synthetic');const record=await generate(options);
  await assert.rejects(generate(options),/EEXIST/);
  const text=JSON.stringify(record);
  assert.doesNotMatch(text,/SYNTHETIC_SECRET_MARKER|password|token|hostname|DATABASE_URL|process\.env/i);
  assert.deepEqual(Object.keys(record.environment),['platform','architecture','nodeVersion','javaVersion']);
}));
test('mismatched commit, source fingerprint or artifact identity fails', async () => fixture(async ({root,put,options}) => {
  begin(options);put(jar,'synthetic');put(installer,'synthetic');const record=await generate(options);
  function replace(value){fs.writeFileSync(path.join(root,options.manifest),JSON.stringify(value));}
  replace({...record,gitCommit:'0'.repeat(40)});await assert.rejects(verify(options),/current HEAD/);
  replace({...record,sourceSha256:'0'.repeat(64)});await assert.rejects(verify(options),/sourceSha256/);
  replace({...record,artifacts:[{...record.artifacts[0],path:'../outside'},record.artifacts[1]]});await assert.rejects(verify(options),/identity mismatch/);
}));
test('default clean-commit policy and explicit dirty evidence agree with actual Git state', async () => fixture(async ({options}) => {
  const state=sourceState(repository);
  if(state.worktreeDirty)assert.throws(()=>begin({...options,allowDirty:false,receipt:'clean.json'}),/clean checkout/);
  else assert.equal(begin({...options,allowDirty:false,receipt:'clean.json'}).worktreeDirty,false);
  assert.equal(begin(options).worktreeDirty,state.worktreeDirty);
}));
