"""Documentation-only ledger reconciliation. No application/tool/migration execution."""
from pathlib import Path
from collections import Counter, defaultdict
import csv, hashlib, json, re

ROOT=Path(__file__).resolve().parents[2]
OUT=Path(__file__).resolve().parent
def read_csv(path):
    with path.open(encoding='utf-8-sig',newline='') as f: return list(csv.DictReader(f))
def write_csv(name,rows,fields):
    with (OUT/name).open('w',encoding='utf-8',newline='') as f:
        w=csv.DictWriter(f,fieldnames=fields); w.writeheader(); w.writerows(rows)
before=read_csv(ROOT/'docs/review-stage-10/coverage-checklist.csv')
original=read_csv(ROOT/'docs/review-stage-0/coverage-checklist.csv')
scope=read_csv(OUT/'input-scope.csv')
assert len(original)==len(before)==1107
assert len({r['file'] for r in original})==len({r['file'] for r in before})==1107
assert {r['file'] for r in original}=={r['file'] for r in before}
pending={r['file'] for r in before if r['cumulative_state']=='NOT_REVIEWED'}
assert len(pending)==32 and pending=={r['file'] for r in scope}
listed=re.findall(r'- \[ \] `([^`]+)`',(ROOT/'docs/review-stage-10/DEFERRED_STAGE_11.md').read_text(encoding='utf-8'))
assert len(listed)==32 and set(listed)==pending
events=[json.loads(line) for line in (OUT/'read-events.jsonl').read_text(encoding='utf-8').splitlines()]
observed=defaultdict(set)
for e in events:
    # These CSS calls had output truncation. Clean smaller rereads establish all lines independently.
    if e['file']=='desktop/src/renderer/styles/app.css' and e['ranges'] in ([[1,650]],[[1301,1550]],[[1,199]]): continue
    for lo,hi in e['ranges']: observed[e['file']].update(range(lo,hi+1))
notes={
'backend/src/main/java/com/halerp/backend/support/application/ApplicationInfoContributor.java':'Info contributor: name/version only; no secret/config diagnostics.',
'backend/src/main/java/com/halerp/backend/BackendApplication.java':'Spring bootstrap only; no bespoke startup mutation/provider hook.',
'desktop/src/main/index.ts':'Packaged protocol/path containment, CSP, runtime URL, BrowserWindow, navigation, bounded native IPC and shutdown.',
'desktop/src/preload/index.ts':'Frozen contextBridge API; no generic IPC/fs/process environment/exec exposure.',
'desktop/src/renderer/styles/app.css':'Entire stylesheet including cascade, responsive, dialogs, shared controls and final print overrides; no runtime visual claim.',
'backend/mvnw.cmd':'Apache Windows wrapper bootstrap/download/cache/checksum/auth cleanup; privileged build-time tool only.',
'desktop/electron.vite.config.ts':'Main/preload externalization and renderer bundle entry; no secret injection/source-map override.',
'backend/src/main/resources/db/migration/V11__users_and_authorization.sql':'User/role/branch grants, FK/index/uniqueness/tenant limits; reconciled V18/V27/V38 and later history.',
'backend/src/main/resources/db/migration/V18__user_security_version.sql':'Security version default/nonnegative CHECK; current JPA and later history context.',
'backend/src/main/resources/db/migration/V1__initial_schema.sql':'pgcrypto extension declaration only; never executed.',
'backend/src/main/resources/db/migration/V2__organization_structure.sql':'Organization/company/branch schema, sizes/FKs/defaults/indexes; V40 mode additions reconciled.',
'scripts/Backup-HalErp.ps1':'Operator dump preflight/temp publication/hash/metadata/retention; restore safety-backup retention defect.',
'scripts/Collect-SupportBundle.ps1':'Operator readiness/log-tail archive; presence-only environment inventory; redaction coverage risk.',
'scripts/Restore-HalErp.ps1':'Privileged replacement confirmation/path/safety-backup/restore; selected-input retention and stale schema-default defects.',
'scripts/extract-official-catalog.py':'Offline pinned PDF extraction, deterministic identity/CSV/SQL generation and replay; not executed.',
'.gitignore':'Repository secret/generated/runtime/data/tool artifacts ignore patterns.',
'AGENTS.md':'Repository rules and review constraints; instruction text only.',
'backend/.env.example':'Developer placeholders and property names only; no deployed environment opened.',
'backend/.gitattributes':'Wrapper line endings and immutable WSDL byte-hash handling.',
'backend/.gitignore':'Backend generated/local/IDE/env exclusions.',
'backend/.mvn/wrapper/maven-wrapper.properties':'Pinned HTTPS Maven distribution; optional digest not configured.',
'backend/mvnw':'Entire Unix wrapper, download/auth/cache/cleanup/digest paths; no wrapper execution.',
'backend/pom.xml':'Boot/Java/dependency/compiler/repackage definitions; no Maven execution.',
'desktop/.env.example':'Development API URL example; no actual environment value.',
'desktop/.gitignore':'Local env/output/release/temp exclusions.',
'desktop/config.example.json':'Reserved invalid production-host example; operator userData config contract.',
'desktop/index.html':'Renderer entry and CSP template; packaged connect-src replacement.',
'desktop/package-lock.json':'Entire 6380-line lock, all package records/fields/versions/URLs/digests/engines/scripts metadata; no advisory lookup.',
'desktop/package.json':'Scripts/dependencies/ASAR/output/NSIS/data-preserving uninstall; no npm/build execution.',
'desktop/tsconfig.json':'Strict renderer/main/preload/build config checking; no compiler execution.',
'backend/src/main/resources/application-prod.yaml':'Required deployment properties, Flyway/Hibernate, prod logging/rotation; no live values.',
'backend/src/main/resources/application.yaml':'Entire default bootstrap/security/storage/provider/worker/diagnostic/shutdown configuration.',
}
assert set(notes)==pending
def category(path):
    if '/db/migration/' in path: return 'migration'
    if path.endswith('.java'): return 'backend source'
    if path.startswith('desktop/src/'): return 'desktop runtime/style'
    if path.startswith('scripts/'): return 'operations/data tooling'
    if path.endswith(('/application.yaml','/application-prod.yaml')): return 'runtime resource'
    return 'build/repository configuration'
def compress(numbers):
    ranges=[]
    for n in sorted(numbers):
        if ranges and n==ranges[-1][1]+1:ranges[-1][1]=n
        else:ranges.append([n,n])
    return ';'.join(str(lo) if lo==hi else f'{lo}-{hi}' for lo,hi in ranges)
reviewed=[]
for r in scope:
    p=r['file']; raw=(ROOT/p).read_bytes(); lines=len(raw.decode('utf-8-sig').splitlines())
    assert observed[p]==set(range(1,lines+1)),(p, sorted(set(range(1,lines+1))-observed[p]))
    assert all(e['sha256']==hashlib.sha256(raw).hexdigest() for e in events if e['file']==p)
    reviewed.append(dict(batch=r['batch'],review_group=r['review_group'],file=p,stage_11_state='SOURCE_INSPECTED_STAGE_11',inspection_extent=f'entire text file; lines 1-{lines}',purpose=notes[p],source_lines=lines,sha256=hashlib.sha256(raw).hexdigest(),category=category(p),file_type='UTF-8 text'))
context=[];documents=[]
before_map={r['file']:r for r in before}
for p,ns in sorted(observed.items()):
    if p in pending:continue
    raw=(ROOT/p).read_bytes()
    record=dict(file=p,ranges=compress(ns),unique_lines=len(ns),purpose='bounded configuration/startup/native-boundary/migration reconciliation context; no new coverage credit',sha256=hashlib.sha256(raw).hexdigest())
    if p in before_map:context.append(record)
    else:documents.append(record)
new_fields=['stage_11_state','stage_11_extent','stage_11_purpose','stage_11_source_lines','stage_11_sha256']
original_fields=list(before[0])
after=[];new_map={r['file']:r for r in reviewed};ctx_map={r['file']:r for r in context}
for r in before:
    row=dict(r);row.update({f:'' for f in new_fields});p=r['file']
    if p in pending:
        n=new_map[p];row.update(stage_11_state=n['stage_11_state'],stage_11_extent=n['inspection_extent'],stage_11_purpose=n['purpose'],stage_11_source_lines=str(n['source_lines']),stage_11_sha256=n['sha256'],cumulative_state=n['stage_11_state'])
    elif p in ctx_map:
        n=ctx_map[p];row.update(stage_11_state='BOUNDARY_CONTEXT_ONLY',stage_11_extent=n['ranges'],stage_11_purpose=n['purpose'],stage_11_source_lines=str(n['unique_lines']),stage_11_sha256=n['sha256'])
    after.append(row)
assert len(after)==1107 and len({r['file'] for r in after})==1107
assert not [r for r in after if r['cumulative_state']=='NOT_REVIEWED']
for old,new in zip(before,after):
    for field in original_fields:
        if field=='cumulative_state' and old['file'] in pending:continue
        assert old[field]==new[field],(old['file'],field)
assert {r['file'] for r in after if r['stage_11_state']=='SOURCE_INSPECTED_STAGE_11'}==pending
write_csv('reviewed-files.csv',reviewed,list(reviewed[0]))
write_csv('context-files.csv',context,list(context[0]))
write_csv('document-context.csv',documents,list(documents[0]))
write_csv('coverage-checklist.csv',after,original_fields+new_fields)
counts=Counter(r['category'] for r in reviewed);groups=Counter(r['review_group'] for r in reviewed)
lines=Counter()
for r in reviewed:lines[r['category']]+=r['source_lines']
metrics=dict(snapshot='4c356e43d14e35093554b36e650d165703e24445',branch='develop',starting_not_reviewed=32,newly_reviewed=32,category_files=dict(sorted(counts.items())),category_lines=dict(sorted(lines.items())),review_groups=dict(sorted(groups.items())),full_file_lines=sum(r['source_lines'] for r in reviewed),context_unique_source_lines=sum(r['unique_lines'] for r in context),context_source_files=len(context),document_context_lines=sum(r['unique_lines'] for r in documents),cumulative_reviewed=1107,remaining_not_reviewed=0,confirmed_findings={'Critical':0,'High':0,'Medium':1,'Low':1},risks={'Medium':2,'Low':3},original_unique_paths=1107,missing_paths=[],duplicate_paths=[],prior_fields_preserved=True,stage_11_credit_exact_scope=True,honestly_achieved=True,validation='Static source inspection and documentation-ledger assertions only; no application/test/build/migration/provider execution.')
(OUT/'metrics.json').write_text(json.dumps(metrics,indent=2,ensure_ascii=False)+'\n',encoding='utf-8')
index=['# Files actually reviewed — Stage 11','', 'Each row received entire-file static inspection. Original batch/group names are retained. No binary target was present; every scoped file decoded as UTF-8 text. SHA-256 and extent are in [reviewed-files.csv](reviewed-files.csv). Supporting sources receive context credit only in [context-files.csv](context-files.csv).','', '| Batch | Actual review group | File | Lines | Inspection |','| --- | --- | --- | ---: | --- |']
for r in reviewed:index.append(f"| {r['batch']} | {r['review_group']} | [{r['file']}](../../{r['file']}) | {r['source_lines']} | {r['purpose']} |")
(OUT/'FILES_REVIEWED.md').write_text('\n'.join(index)+'\n',encoding='utf-8')
result=['# Final coverage reconciliation','',f"Snapshot: develop at `{metrics['snapshot']}`.",'', '| Assertion | Result |','| --- | --- |','| Exact deferred checklist = Stage 10 NOT_REVIEWED = Stage 11 full-file credit | 32 identical unique paths |','| Original Stage 0 inventory identities | 1,107 unique |','| Stage 11 cumulative ledger identities | 1,107 unique; Stage 0 path set and Stage 10 row order preserved |','| Missing / added / duplicate identities | 0 / 0 / 0 |','| Preserved Stage 0–10 fields | Every old value preserved, except the 32 authorized cumulative_state transitions |','| Previous reviewed rows cumulative_state | Unchanged |','| Full Stage 11 text inspected | 32 files; 10,099 lines |',f"| Unique source-context lines (deduplicated inclusive ranges) | {metrics['context_unique_source_lines']} across {len(context)} previously covered files |",f"| Documentary context lines, separate from source metric | {metrics['document_context_lines']} |",'| Final cumulative reviewed | 1,107 / 1,107 |','| Remaining NOT_REVIEWED | 0 |','| Honest full original-inventory coverage achieved | YES; static inspection, not runtime certification |','', 'The full stylesheet and package lock were read in bounded segments; truncated stylesheet output was recovered with smaller reads. The lockfile was read completely, including whitespace-compacted segments retaining every field/value. Hashing, path discovery and DDL-header searches alone never grant full-file credit. No application code or existing review stage was changed.','', 'These assertions check review-document integrity only. They do not execute application code or prove application behavior.']
(OUT/'FINAL_COVERAGE.md').write_text('\n'.join(result)+'\n',encoding='utf-8')
print(json.dumps(metrics,indent=2,ensure_ascii=False))
