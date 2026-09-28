"""Format Stage 9 static inspection records. Never import or execute HAL ERP code."""
from pathlib import Path
from collections import Counter, defaultdict
import csv
import hashlib
import json
import re

ROOT = Path(__file__).resolve().parents[2]
OUT = Path(__file__).resolve().parent
with (ROOT/'docs/review-stage-8/coverage-checklist.csv').open(encoding='utf-8-sig', newline='') as stream:
    previous = list(csv.DictReader(stream))
original = {row['file']: dict(row) for row in previous}
events = [json.loads(line) for line in (OUT/'read-events.jsonl').read_text(encoding='utf-8').splitlines()]
documents = [json.loads(line) for line in (OUT/'document-read-events.jsonl').read_text(encoding='utf-8').splitlines()]
seen = defaultdict(set)
for event in events:
    raw = (ROOT/event['file']).read_bytes()
    assert event['file'] in original
    assert hashlib.sha256(raw).hexdigest() == event['sha256']
    assert len(raw.decode('utf-8-sig').splitlines()) == event['length']
    for lo, hi in event['ranges']:
        assert 1 <= lo <= hi <= event['length']
        seen[event['file']].update(range(lo, hi+1))

java = 'backend/src/main/java/com/halerp/backend/einvoice/'
desktop = 'desktop/src/renderer/features/einvoice/'
sql = 'backend/src/main/resources/db/migration/'
owned = {path for path in original if path.startswith((java, desktop))
         or (path.startswith(sql) and re.search(r'/V5[23]__einvoice_', path))}

def ranges(indices):
    result = []
    for i in sorted(indices):
        if result and i == result[-1][1]+1:
            result[-1] = (result[-1][0], i)
        else:
            result.append((i, i))
    return ';'.join(f'{lo}-{hi}' for lo, hi in result)

def kind(path):
    if path.startswith(java): return 'backend'
    if path.startswith(desktop): return 'desktop'
    if path.startswith(sql): return 'migration'
    raise AssertionError(path)

def purpose(path):
    if path.startswith(java):
        return 'full e-invoice source: ownership, credentials, XML/transport, registry, numbering, submission/state and provider boundary appropriate to this layer'
    if path.startswith(desktop):
        return 'full e-invoice desktop source: state/entity identity, forms, API/enum contracts, issuance/status/cancellation, pending/errors and presentation'
    if path.startswith(sql):
        return 'complete applied e-invoice migration: encrypted storage, tenant/source identity, numbering, states, checks and triggers; never executed'
    raise AssertionError(path)

def context_purpose(path):
    if '/shared/security/' in path: return 'previously reviewed organization/role/branch authorization context; no new coverage'
    if '/shared/validation/' in path: return 'previously reviewed SafeText rule confirms accepted cancellation text has no hidden length restriction; no new coverage'
    if 'GlobalExceptionHandler' in path: return 'provider/category and safe generic exception response mapping; shared context only'
    if '/sale/' in path: return 'sale cancellation/locking boundary; no full sale rereview'
    if '/customer/' in path: return 'customer identifier input and persisted identity context; no full customer rereview'
    if 'AuditService' in path: return 'MANDATORY scoped audit participation; audit module remains pending'
    if path.endswith('application.yaml'): return 'e-invoice configuration names and static defaults only; mixed runtime file remains pending'
    return 'previously reviewed route/navigation/parent sale identity or shared dialog boundary; no new coverage'

new, consulted, cumulative = [], [], []
overlap = 0
for old in previous:
    row = dict(old)
    path = row['file']
    row.update(stage_9_state='', stage_9_extent='', stage_9_purpose='', stage_9_source_lines='', stage_9_sha256='')
    pending = old['cumulative_state'] == 'NOT_REVIEWED'
    if pending and path in owned:
        raw = (ROOT/path).read_bytes()
        length = len(raw.decode('utf-8-sig').splitlines())
        assert seen[path] == set(range(1, length+1)), ('incomplete inspection', path, ranges(set(range(1,length+1))-seen[path]))
        row.update(stage_9_state='SOURCE_INSPECTED_STAGE_9', stage_9_extent='FULL_FILE',
                   stage_9_purpose=purpose(path), stage_9_source_lines=length,
                   stage_9_sha256=hashlib.sha256(raw).hexdigest(), cumulative_state='SOURCE_INSPECTED_STAGE_9')
        earlier = set()
        for stage in range(1,9):
            extent = old.get(f'stage_{stage}_extent','')
            if extent == 'FULL_FILE': earlier.update(range(1,length+1))
            else:
                for token in extent.split(';'):
                    if re.fullmatch(r'\d+-\d+', token):
                        lo, hi = map(int, token.split('-'))
                        earlier.update(range(lo,hi+1))
        overlap += len(earlier)
        new.append(row)
    elif seen.get(path):
        raw = (ROOT/path).read_bytes()
        row.update(stage_9_state='BOUNDARY_CONTEXT_STAGE_9' if pending else 'PRIOR_REVIEW_CONTEXT_STAGE_9',
                   stage_9_extent=ranges(seen[path]), stage_9_purpose=context_purpose(path),
                   stage_9_source_lines=len(seen[path]), stage_9_sha256=hashlib.sha256(raw).hexdigest())
        consulted.append(row)
    cumulative.append(row)

fields = list(cumulative[0])
for name, rows in [('coverage-checklist.csv', cumulative), ('reviewed-files.csv', new), ('context-files.csv', consulted)]:
    with (OUT/name).open('w', encoding='utf-8', newline='') as stream:
        writer = csv.DictWriter(stream, fieldnames=fields)
        writer.writeheader()
        writer.writerows(rows)

counts, lines, groups = Counter(), Counter(), defaultdict(list)
for row in new:
    category = kind(row['file'])
    counts[category] += 1
    lines[category] += int(row['stage_9_source_lines'])
    groups[row['review_group']].append(row)
business_docs = defaultdict(set)
for event in documents:
    raw = (ROOT/event['file']).read_bytes()
    assert hashlib.sha256(raw).hexdigest() == event['sha256']
    if event['file'].startswith('docs/review-stage-'): continue  # Administrative records are not source coverage.
    for lo, hi in event['ranges']: business_docs[event['file']].update(range(lo,hi+1))
boundary = [row for row in consulted if row['stage_9_state']=='BOUNDARY_CONTEXT_STAGE_9']
prior_context = [row for row in consulted if row['stage_9_state']=='PRIOR_REVIEW_CONTEXT_STAGE_9']
prior_count = sum(row['cumulative_state']!='NOT_REVIEWED' for row in previous)
metrics = {
    'snapshot':'4c356e43d14e35093554b36e650d165703e24445', 'inventory_files':len(previous),
    'prior_reviewed':prior_count, 'new_reviewed':len(new),
    **{f'new_{key}':counts[key] for key in ['backend','desktop','resource','migration']},
    'full_file_source_lines':sum(lines.values()),
    **{f'{key}_lines':lines[key] for key in ['backend','desktop','resource','migration']},
    'prior_partial_unique_lines_in_now_fully_reviewed_files':overlap,
    'boundary_context_files':len(boundary), 'boundary_context_lines':sum(int(row['stage_9_source_lines']) for row in boundary),
    'prior_review_context_files':len(prior_context), 'prior_review_context_lines':sum(int(row['stage_9_source_lines']) for row in prior_context),
    'partial_and_context_lines':sum(int(row['stage_9_source_lines']) for row in consulted),
    'supporting_business_document_lines':sum(len(indices) for indices in business_docs.values()),
    'cumulative_reviewed':prior_count+len(new), 'remaining_not_reviewed':len(previous)-prior_count-len(new),
    'findings_by_severity':{'Critical':0,'High':1,'Medium':5,'Low':1},
    'risks_by_severity':{'Critical':0,'High':0,'Medium':3,'Low':3}
}
(OUT/'metrics.json').write_text(json.dumps(metrics,indent=2)+'\n', encoding='utf-8')
text = ['# Stage 9 files actually reviewed', '',
    'Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.', '',
    'Checked entries mean completed full-file static inspection, not discovery or test execution. Stages 0–8 are unchanged. No runtime, provider, database or statutory behavior was exercised.', '',
    f'**{len(new)} newly reviewed files**: {counts["backend"]} backend Java, {counts["desktop"]} desktop, 0 standalone runtime/provider resources and {counts["migration"]} SQL migrations. **{sum(lines.values()):,} full-file physical source lines**. All pending e-invoice entries in B098–B106 and B150–B153, plus V52 and V53 in B236, are covered.', '',
    'Java configuration/security/Izibiz/XML classes are included in backend credit. No e-invoice-owned WSDL/XML resource exists in the authoritative repository inventory. Only the e-invoice block of mixed application.yaml was consulted. The latest migration is V53; no later e-invoice alteration is present.', '',
    f'{overlap} physical lines in newly credited files were partially consulted in earlier stages; their first full-file credit is Stage 9.', '',
    '| Review group | Newly reviewed | Full-file physical lines |', '| --- | ---: | ---: |']
for group, rows in sorted(groups.items()):
    text.append(f'| {group} | {len(rows)} | {sum(int(row["stage_9_source_lines"]) for row in rows)} |')
for group, rows in sorted(groups.items()):
    text.extend(['',f'## {group}',''])
    for row in rows:
        text.append(f'- [x] `{row["file"]}` — {row["batch"]}; {row["stage_9_source_lines"]} lines.')
text.extend(['','## Partial/context coverage','',
    f'**{metrics["partial_and_context_lines"]} unique physical production context lines**: {len(prior_context)} previously reviewed files / {metrics["prior_review_context_lines"]} lines and {len(boundary)} pending boundary files / {metrics["boundary_context_lines"]} lines. [context-files.csv](context-files.csv) records exact merged inclusive ranges, SHA-256 and purpose. Neither kind receives new full-file credit; pending boundary files stay NOT_REVIEWED.', '',
    f'**{metrics["supporting_business_document_lines"]} supporting business-document lines**, excluded from production counts:', ''])
for path, indices in sorted(business_docs.items()):
    text.append(f'- `{path}` — {ranges(indices)} ({len(indices)} lines).')
text.extend(['',
    'Counts include physical blank/comment lines. Searches, repeated reads and administrative review documents do not inflate counts. The initial truncated domain output was repaired by complete smaller reads before full-file credit; raw events alone do not declare review completion. No minified resource character accounting is needed this Stage.', '',
    f'**Cumulative: {metrics["cumulative_reviewed"]} / {len(previous)} fully reviewed; {metrics["remaining_not_reviewed"]} NOT_REVIEWED.** [coverage-checklist.csv](coverage-checklist.csv) preserves all Stage 0 identities/batches and Stage 1–8 fields. [reviewed-files.csv](reviewed-files.csv) contains only new Stage 9 credit.', ''])
(OUT/'FILES_REVIEWED.md').write_text('\n'.join(text),encoding='utf-8')

# Review-record consistency checks only; these do not execute application tests.
assert len(previous)==1107 and prior_count==840
assert owned=={row['file'] for row in new}
assert len(new)==len({row['file'] for row in new})
for row in cumulative:
    for key, value in original[row['file']].items():
        if key!='cumulative_state': assert row[key]==value, (row['file'],key)
    if row['file'] not in owned: assert row['cumulative_state']==original[row['file']]['cumulative_state']
assert all(row['cumulative_state']=='NOT_REVIEWED' for row in boundary)
for folder in [ROOT/java, ROOT/desktop]:
    for path in folder.rglob('*'):
        if path.is_file(): assert path.relative_to(ROOT).as_posix() in owned
with (ROOT/'docs/review-stage-0/review-batches.csv').open(encoding='utf-8-sig',newline='') as stream:
    inventory = {row['file']:row for row in csv.DictReader(stream)}
assert set(inventory)==set(original)
assert all(row['batch']==inventory[row['file']]['batch'] for row in cumulative)
if (OUT/'README.md').exists():
    report = (OUT/'README.md').read_text(encoding='utf-8')
    confirmed = re.findall(r'^### (S9-C\d+) — (Critical|High|Medium|Low):',report,re.M)
    risks = re.findall(r'\*\*(S9-R\d+) / (Critical|High|Medium|Low) —',report)
    assert {code for code,_ in confirmed}=={f'S9-C{i}' for i in range(1,8)}
    assert {code for code,_ in risks}=={f'S9-R{i}' for i in range(1,7)}
    assert Counter(severity for _,severity in confirmed)=={key:value for key,value in metrics['findings_by_severity'].items() if value}
    assert Counter(severity for _,severity in risks)=={key:value for key,value in metrics['risks_by_severity'].items() if value}
    assert f"{metrics['partial_and_context_lines']} unique partial/context production lines" in report
    assert f"{metrics['full_file_source_lines']:,} full-file physical source lines" in report
    assert f"{metrics['cumulative_reviewed']} / 1,107" in report
    assert f"{metrics['remaining_not_reviewed']} NOT_REVIEWED" in report
    assert re.findall(r'^## ([A-W])\.',report,re.M)==list('ABCDEFGHIJKLMNOPQRSTUVW')
for doc in OUT.glob('*.md'):
    for target in re.findall(r'\[[^\]]+\]\(([^)]+)\)',doc.read_text(encoding='utf-8')):
        relative, _, anchor = target.partition('#')
        linked = (OUT/relative).resolve()
        assert linked.is_file(), (doc.name,target)
        if re.fullmatch(r'L\d+',anchor):
            assert int(anchor[1:])<=len(linked.read_text(encoding='utf-8-sig').splitlines()), (doc.name,target)
print(json.dumps(metrics,indent=2))
print('Prior inventory/fields, owned-source completeness, hashes, ranges, counts and documentation links verified.')
