"""Format Stage 10 static review records; never execute or import application code."""
from pathlib import Path
from collections import Counter, defaultdict
import csv, hashlib, json, re

ROOT=Path(__file__).resolve().parents[2]
OUT=Path(__file__).resolve().parent
with (ROOT/'docs/review-stage-9/coverage-checklist.csv').open(encoding='utf-8-sig',newline='') as f:
    previous=list(csv.DictReader(f))
with (OUT/'scope-decisions.csv').open(encoding='utf-8-sig',newline='') as f:
    decisions=list(csv.DictReader(f))
original={r['file']:dict(r) for r in previous}
owned={r['file'] for r in decisions if r['stage_10_scope']=='REVIEW_FULL_STAGE_10'}
deferred={r['file'] for r in decisions if r['stage_10_scope']!='REVIEW_FULL_STAGE_10'}
seen=defaultdict(set)
for event in map(json.loads,(OUT/'read-events.jsonl').read_text(encoding='utf-8').splitlines()):
    raw=(ROOT/event['file']).read_bytes()
    assert event['file'] in original
    assert hashlib.sha256(raw).hexdigest()==event['sha256']
    assert len(raw.decode('utf-8-sig').splitlines())==event['length']
    for lo,hi in event['ranges']:
        assert 1<=lo<=hi<=event['length']
        seen[event['file']].update(range(lo,hi+1))

def ranges(indices):
    spans=[]
    for i in sorted(indices):
        if spans and i==spans[-1][1]+1:spans[-1]=(spans[-1][0],i)
        else:spans.append((i,i))
    return ';'.join(f'{lo}-{hi}' for lo,hi in spans)

def kind(path):
    if path.startswith('backend/src/main/java/'):return 'backend'
    if path.startswith('desktop/src/renderer/'):return 'desktop'
    if '/db/migration/' in path:return 'migration'
    return 'resource'

def purpose(row):
    if kind(row['file'])=='migration':return 'Complete owned applied migration: business state, tenant/source identity, amounts, uniqueness, audit/history constraints and triggers; never executed'
    if kind(row['file'])=='desktop':return 'Full '+row['review_group']+': route/entity/branch state, requests, validation, role visibility, pending/errors, pagination, exports and DTO presentation'
    return 'Full '+row['review_group']+': public caller/tenant boundary, lifecycle, source/query identity, amounts, transaction/locking and audit contracts appropriate to this layer'

def context_purpose(path):
    if '/einvoice/' in path:return 'Previously reviewed audit caller metadata only; no Izibiz/provider/session re-review or new coverage'
    if '/financial/' in path:return 'Previously reviewed canonical signed balances, exact compensation and effective original/reversal sum contracts; no new coverage'
    if '/inventory/' in path:return 'Previously reviewed opening lot provenance, common lot locks and ordinary active hierarchy boundary; no new coverage'
    if '/subscription/' in path or 'SubscriptionEnforcementFilter' in path:return 'Previously reviewed entitlement gate, subscription/order snapshot, role and query contracts for remaining platform UI; no new coverage'
    return 'Previously reviewed shared route/navigation/export/identity or service scope context; no new coverage'

new=[];context=[];cumulative=[];overlap=0
for old in previous:
    row=dict(old);path=row['file']
    row.update(stage_10_state='',stage_10_extent='',stage_10_purpose='',stage_10_source_lines='',stage_10_sha256='')
    if path in owned:
        assert old['cumulative_state']=='NOT_REVIEWED'
        raw=(ROOT/path).read_bytes();length=len(raw.decode('utf-8-sig').splitlines())
        assert seen[path]==set(range(1,length+1)),('Incomplete full-file read',path,ranges(set(range(1,length+1))-seen[path]))
        row.update(stage_10_state='SOURCE_INSPECTED_STAGE_10',stage_10_extent='FULL_FILE',stage_10_purpose=purpose(row),stage_10_source_lines=length,stage_10_sha256=hashlib.sha256(raw).hexdigest(),cumulative_state='SOURCE_INSPECTED_STAGE_10')
        earlier=set()
        for stage in range(1,10):
            extent=old.get(f'stage_{stage}_extent','')
            if extent=='FULL_FILE':earlier.update(range(1,length+1))
            else:
                for token in extent.split(';'):
                    if re.fullmatch(r'\d+-\d+',token):
                        lo,hi=map(int,token.split('-'));earlier.update(range(lo,hi+1))
        overlap+=len(earlier)
        new.append(row)
    elif seen.get(path):
        raw=(ROOT/path).read_bytes()
        row.update(stage_10_state='BOUNDARY_CONTEXT_STAGE_10' if old['cumulative_state']=='NOT_REVIEWED' else 'PRIOR_REVIEW_CONTEXT_STAGE_10',stage_10_extent=ranges(seen[path]),stage_10_purpose=context_purpose(path),stage_10_source_lines=len(seen[path]),stage_10_sha256=hashlib.sha256(raw).hexdigest())
        context.append(row)
    cumulative.append(row)

fields=list(cumulative[0])
for name,rows in [('coverage-checklist.csv',cumulative),('reviewed-files.csv',new),('context-files.csv',context),('deferred-files.csv',[r for r in cumulative if r['file'] in deferred])]:
    with (OUT/name).open('w',encoding='utf-8',newline='') as f:
        w=csv.DictWriter(f,fieldnames=fields);w.writeheader();w.writerows(rows)
counts=Counter(kind(r['file']) for r in new)
lines=Counter()
groups=defaultdict(list)
for r in new:lines[kind(r['file'])]+=int(r['stage_10_source_lines']);groups[r['review_group']].append(r)
docs=defaultdict(set)
for event in map(json.loads,(OUT/'document-read-events.jsonl').read_text(encoding='utf-8').splitlines()):
    assert hashlib.sha256((ROOT/event['file']).read_bytes()).hexdigest()==event['sha256']
    if event['file'].startswith('docs/review-stage-'):continue
    for lo,hi in event['ranges']:docs[event['file']].update(range(lo,hi+1))
metrics={'snapshot':'4c356e43d14e35093554b36e650d165703e24445','inventory_files':len(previous),'prior_reviewed':911,'starting_not_reviewed':196,'new_reviewed':len(new),**{f'new_{k}':counts[k] for k in ['backend','desktop','migration','resource']},'full_file_source_lines':sum(lines.values()),**{f'{k}_lines':lines[k] for k in ['backend','desktop','migration','resource']},'prior_partial_unique_lines_in_now_fully_reviewed_files':overlap,'context_files':len(context),'partial_and_context_lines':sum(int(r['stage_10_source_lines']) for r in context),'supporting_business_document_lines':sum(len(v) for v in docs.values()),'cumulative_reviewed':911+len(new),'remaining_not_reviewed':196-len(new),'remaining_groups':dict(sorted(Counter(original[p]['review_group'] for p in deferred).items())),'findings_by_severity':{'Critical':0,'High':0,'Medium':5,'Low':5},'risks_by_severity':{'Critical':0,'High':0,'Medium':1,'Low':5}}
(OUT/'metrics.json').write_text(json.dumps(metrics,indent=2)+'\n',encoding='utf-8')
text=['# Stage 10 files actually reviewed','','Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.','','Checked entries mean completed full-file static inspection, not path discovery or test execution. Stages 0–9 are unchanged. No runtime, provider or database behavior was exercised.','',f'**{len(new)} newly reviewed files**: {counts["backend"]} backend Java, {counts["desktop"]} desktop, {counts["migration"]} SQL migrations and {counts["resource"]} standalone resources. **{sum(lines.values()):,} full-file physical source lines**. Selection came only from the 196 pending Stage 9 ledger entries and the explicit Stage 10 decisions.','',f'{overlap} physical lines in newly completed files were partially consulted in previous stages; first full-file credit occurs here.','','| Actual review group | Files | Physical lines |','| --- | ---: | ---: |']
for group,rows in sorted(groups.items()):text.append(f'| {group} | {len(rows)} | {sum(int(r["stage_10_source_lines"]) for r in rows)} |')
for group,rows in sorted(groups.items()):
    text.extend(['',f'## {group}',''])
    for r in rows:text.append(f'- [x] `{r["file"]}` — {r["batch"]}; {r["stage_10_source_lines"]} lines.')
text.extend(['','## Supporting context','',f'**{metrics["partial_and_context_lines"]} unique production context lines** in {len(context)} already-reviewed supporting files. Exact merged inclusive ranges, SHA-256 and purposes appear in [context-files.csv](context-files.csv). Context earns no new coverage.','',f'{metrics["supporting_business_document_lines"]} supporting business-document lines are excluded from production counts:',''])
for p,indices in sorted(docs.items()):text.append(f'- `{p}` — {ranges(indices)} ({len(indices)} lines).')
text.extend(['','Physical counts include blank/comment lines. Repeated reads and discovery searches are not counted again. Truncated output was repaired by smaller complete reads before full-file credit; raw read requests alone are not a declaration of inspection. Minified files were inspected in their entirety despite their small physical line counts.','',f'**Cumulative: {metrics["cumulative_reviewed"]} / 1,107 reviewed; {metrics["remaining_not_reviewed"]} NOT_REVIEWED.** [coverage-checklist.csv](coverage-checklist.csv) preserves all prior fields and Stage 0 identities/batches. [DEFERRED_STAGE_11.md](DEFERRED_STAGE_11.md) enumerates the exact deferred paths.',''])
(OUT/'FILES_REVIEWED.md').write_text('\n'.join(text),encoding='utf-8')

# Documentation/ledger consistency only; no application tests.
assert len(previous)==1107 and sum(r['cumulative_state']=='NOT_REVIEWED' for r in previous)==196
assert len(owned)==164 and len(deferred)==32 and not owned&deferred
assert owned|deferred=={r['file'] for r in previous if r['cumulative_state']=='NOT_REVIEWED'}
assert owned=={r['file'] for r in new}
assert not any(r['stage_10_state']=='BOUNDARY_CONTEXT_STAGE_10' for r in context)
for r in cumulative:
    for k,v in original[r['file']].items():
        if k!='cumulative_state':assert r[k]==v,(r['file'],k)
    if r['file'] not in owned:assert r['cumulative_state']==original[r['file']]['cumulative_state']
with (ROOT/'docs/review-stage-0/review-batches.csv').open(encoding='utf-8-sig',newline='') as f:
    inv={r['file']:r for r in csv.DictReader(f)}
assert set(inv)==set(original)
assert all(r['batch']==inv[r['file']]['batch'] for r in cumulative)
if (OUT/'README.md').exists():
    report=(OUT/'README.md').read_text(encoding='utf-8')
    confirmed=re.findall(r'^### (S10-C\d+) — (Critical|High|Medium|Low):',report,re.M)
    risks=re.findall(r'\*\*(S10-R\d+) / (Critical|High|Medium|Low) —',report)
    assert {c for c,_ in confirmed}=={f'S10-C{i}' for i in range(1,11)}
    assert {c for c,_ in risks}=={f'S10-R{i}' for i in range(1,7)}
    assert Counter(s for _,s in confirmed)=={k:v for k,v in metrics['findings_by_severity'].items() if v}
    assert Counter(s for _,s in risks)=={k:v for k,v in metrics['risks_by_severity'].items() if v}
    assert re.findall(r'^## ([A-S])\.',report,re.M)==list('ABCDEFGHIJKLMNOPQRS')
for doc in OUT.glob('*.md'):
    for target in re.findall(r'\[[^\]]+\]\(([^)]+)\)',doc.read_text(encoding='utf-8')):
        relative,_,anchor=target.partition('#');linked=(OUT/relative).resolve()
        assert linked.is_file(),(doc.name,target)
        if re.fullmatch(r'L\d+',anchor):assert int(anchor[1:])<=len(linked.read_text(encoding='utf-8-sig').splitlines()),(doc.name,target)
print(json.dumps(metrics,indent=2))
print('Prior fields, complete source ranges/hashes, explicit scope, inventory identities, counts and documentation links verified.')
