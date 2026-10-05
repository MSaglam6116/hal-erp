'use strict';
const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const yaml=require('../../desktop/node_modules/js-yaml');
const root=path.resolve(__dirname,'../..');
const read=file=>fs.readFileSync(path.join(root,file),'utf8');
const installation=read('docs/production/INSTALLATION.md');
const release=read('docs/production/RELEASE.md');
const support=read('docs/production/SUPPORT.md');
const workflow=yaml.load(read('.github/workflows/critical-verification.yml'));
test('production runbooks use the current migration contract and preserve restore expectations',()=>{
  const latest=Math.max(...fs.readdirSync(path.join(root,'backend/src/main/resources/db/migration')).map(file=>Number(/^V(\d+)__/.exec(file)?.[1]??0)));
  assert.equal(latest,61);
  for(const doc of [installation,release,support]){assert.doesNotMatch(doc,/\bV24\b/);assert.match(doc,/V61/);}
  assert.match(support,/ExpectedSchemaVersion/);assert.match(support,/PowerShell runtime gate/);
});
test('provisioning instructions match platform authorization and opt-in source switches',()=>{
  const controller=read('backend/src/main/java/com/halerp/backend/platform/api/PlatformOrganizationController.java');
  assert.match(controller,/RequestMapping\("\/api\/platform\/organizations"\)/);
  assert.match(controller,/hasRole\('SUPER_ADMIN'\)/);
  assert.match(installation,/POST \/api\/platform\/organizations/);assert.match(installation,/SUPER_ADMIN/);
  const config=read('backend/src/main/resources/application.yaml');
  for(const flag of ['HALERP_PLATFORM_ADMIN_ENABLED','HALERP_TENANT_BOOTSTRAP_ENABLED']) {
    assert.ok(config.includes('${'+flag+':false}'));assert.ok(installation.includes(flag+'=true'));
  }
  assert.doesNotMatch(installation,/must currently be inserted|approved manual database procedure|P3\.2 must/);
  assert.match(installation,/merely setting `BOOTSTRAP_\*` does not enable it/);
});
test('storage prerequisites describe both required persistent roots and least privilege',()=>{
  const config=read('backend/src/main/resources/application-prod.yaml');
  for(const key of ['PRODUCT_MEDIA_DIRECTORY','SUBSCRIPTION_RECEIPT_DIRECTORY']) {
    assert.ok(config.includes('${'+key+'}'));assert.ok(installation.includes(key));
  }
  assert.match(installation,/least-privilege/);assert.match(installation,/JVM\/multipart temporary directory/);
  assert.doesNotMatch(installation,/write access only to the configured log directory/);
  assert.match(installation,/database-only dump/);
});
test('desktop config instructions follow the authoritative Electron resolution rule',()=>{
  const main=read('desktop/src/main/index.ts'),pkg=JSON.parse(read('desktop/package.json'));
  assert.match(main,/join\(app\.getPath\('userData'\), 'config.json'\)/);
  assert.equal(pkg.name,'hal-erp-desktop');assert.equal(pkg.build.productName,'HAL ERP');
  assert.match(installation,/app\.getPath\('userData'\)/);assert.match(installation,/configPath/);
  assert.doesNotMatch(installation,/Copy[^\n]*to `%APPDATA%\\HAL ERP\\config.json`/);
});
test('CI YAML has push/PR gates, least permissions and supported pinned major runtimes',()=>{
  assert.ok(workflow.on.push);assert.ok(workflow.on.pull_request!==undefined);
  assert.deepEqual(workflow.permissions,{contents:'read'});
  assert.equal(Object.keys(workflow.jobs).length,2);
  for(const job of Object.values(workflow.jobs)) {
    assert.ok(job['timeout-minutes']>0);
    assert.equal(job.steps.find(step=>step.uses==='actions/checkout@v4').with['persist-credentials'],false);
    assert.equal(job.steps.find(step=>step.uses==='actions/setup-node@v4').with['node-version'],read('.node-version').trim());
  }
  assert.equal(workflow.jobs.backend.steps.find(step=>step.uses==='actions/setup-java@v4').with['java-version'],'21');
  const source=read('.github/workflows/critical-verification.yml');
  assert.doesNotMatch(source,/secrets\.|pull_request_target|curl[^\n]*\|\s*(bash|sh)|uses:\s*actions\/upload-artifact|DATABASE_URL\s*:/);
});
test('every CI Maven test command uses explicit existing classes including disposable readiness regressions',()=>{
  const commands=workflow.jobs.backend.steps.map(step=>step.run??'').filter(command=>/\bmvn\b/.test(command));
  const selected=new Set();
  const sourceFiles=[];
  function walk(dir){for(const entry of fs.readdirSync(dir,{withFileTypes:true})){const full=path.join(dir,entry.name);if(entry.isDirectory())walk(full);else sourceFiles.push(entry.name);}}
  walk(path.join(root,'backend/src/test/java'));
  for(const command of commands)if(/\btest\b/.test(command)) {
    const selector=/-Dtest=([\w,]+)/.exec(command);assert.ok(selector,'unrestricted Maven tests');
    for(const name of selector[1].split(',')){assert.ok(sourceFiles.includes(name+'.java'),name);selected.add(name);}
  }
  for(const name of ['TestDatabaseSafetyTests','TestDatabaseIsolationSpringBootTests','PostgreSQLMigrationRuntimeValidationTests',
    'ProducerSettlementRecalculateConcurrencyPostgresTests','BranchLockOrderPostgresTests','ImportRecoveryPostgresTests',
    'Wave1SecurityImportHksPostgresTests','EInvoiceDetachedEntryPointsPostgresTests','HistoricalReconciliationPostgresTests'])assert.ok(selected.has(name),name);
  assert.match(read('backend/pom.xml'),/jdbc:halerp-test-isolation:required/);
});
test('CI enforces source contracts and builds provenance without publishing',()=>{
  const commands=Object.values(workflow.jobs).flatMap(job=>job.steps.map(step=>step.run??'')).join('\n');
  for(const file of ['backupRestoreContract.test.cjs','historicalReconciliationSql.test.cjs','phase5CertificationMatrix.test.cjs','phase6ReleaseGate.test.cjs'])assert.ok(commands.includes(file));
  for(const job of Object.values(workflow.jobs)) {
    const commands=job.steps.map(step=>step.run??'').join('\n');
    const begin=commands.indexOf('artifactProvenance.cjs begin'),generate=commands.indexOf('artifactProvenance.cjs generate'),verify=commands.indexOf('artifactProvenance.cjs verify');
    assert.ok(begin>=0&&generate>begin&&verify>generate);assert.doesNotMatch(commands,/--allow-dirty/);
  }
  assert.match(release,/write-once manifest/);assert.match(release,/not code signing/);
  assert.match(release,/-Dmaven.jar.forceCreation=true/);
});
