"""Format completed Stage 8 static inspection. Never import or execute HAL ERP code."""
from pathlib import Path
from collections import Counter, defaultdict
import csv
import hashlib
import json
import re

ROOT = Path(__file__).resolve().parents[2]
OUT = Path(__file__).resolve().parent
with (ROOT / 'docs/review-stage-7/coverage-checklist.csv').open(encoding='utf-8-sig', newline='') as stream:
    previous = list(csv.DictReader(stream))
original = {row['file']: dict(row) for row in previous}
events = [json.loads(line) for line in (OUT/'read-events.jsonl').read_text(encoding='utf-8').splitlines()]
xml_events = [json.loads(line) for line in (OUT/'xml-read-events.jsonl').read_text(encoding='utf-8').splitlines()]
document_events = [json.loads(line) for line in (OUT/'document-read-events.jsonl').read_text(encoding='utf-8').splitlines()]
seen, characters = defaultdict(set), defaultdict(set)
for event in events + xml_events:
    assert event['file'] in original, event['file']
    raw = (ROOT/event['file']).read_bytes()
    assert hashlib.sha256(raw).hexdigest() == event['sha256'], event['file']
    assert len(raw.decode('utf-8-sig').splitlines()) == event['length']
for event in events:
    for lo, hi in event['ranges']:
        assert 1 <= lo <= hi <= event['length']
        seen[event['file']].update(range(lo, hi+1))
for event in xml_events:
    decoded = (ROOT/event['file']).read_bytes().decode('utf-8-sig')
    assert event['total'] == len(decoded)
    lo, hi = event['characters']
    assert 0 <= lo < hi <= len(decoded)
    characters[event['file']].update(range(lo, hi))

java = 'backend/src/main/java/com/halerp/backend/hks/'
desktop = 'desktop/src/renderer/features/hks/'
resource = 'backend/src/main/resources/hks/'
sql = 'backend/src/main/resources/db/migration/'
owned = {path for path in original if path.startswith((java, desktop, resource))
         or (path.startswith(sql) and re.search(r'/V4[0-9]__hks_', path))}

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
    if path.startswith(resource): return 'resource'
    if path.startswith(sql): return 'migration'
    raise AssertionError(path)

def purpose(path):
    if path.startswith(java):
        return 'full HKS source: contracts, ownership, lifecycle, amounts, locks, security and callers appropriate to this layer'
    if path.startswith(desktop):
        return 'full HKS desktop source: state/input identity, API/enum contracts, actions, pending/error handling and presentation'
    if path.startswith(resource):
        return 'complete stored WSDL text, including minified schema content; static contract inspection, no imports or remote validation'
    if path.startswith(sql):
        return 'complete HKS applied migration: tenant scope, state/quantity/source constraints, triggers and worker indexes; never executed'
    raise AssertionError(path)

def context_purpose(path):
    if '/shared/security/' in path: return 'previously reviewed current organization, branch access and SUPER_ADMIN authorization context'
    if 'GlobalExceptionHandler' in path: return 'HKS exception/sanitization response mapping; shared context only'
    if '/sale/' in path: return 'sale draft item replacement, local cancellation and lifecycle boundary; no full sale rereview'
    if '/inventory/' in path: return 'actual consumed/transferred lot provenance and producer fields; no full inventory rereview'
    if '/receiving/' in path or '/consignment/' in path: return 'local receipt draft handoff and downstream tenant/active-master-data guards'
    if '/product/' in path: return 'actual local product official-variant identity used to assess notification source compatibility'
    if 'AuditService' in path: return 'MANDATORY scoped audit participates in local HKS transaction; audit module remains pending'
    if 'application' in path and path.endswith('.yaml'): return 'HKS source configuration references/defaults only; mixed runtime file remains pending'
    if '/db/migration/' in path: return 'later-migration HKS references found by text search; no full settlement/e-invoice migration credit'
    return 'previously reviewed desktop navigation/route/definition visibility or shared HKS presentation context; no new full-file credit'

new, consulted, cumulative = [], [], []
overlap = 0
for old in previous:
    row = dict(old)
    path = row['file']
    row.update(stage_8_state='', stage_8_extent='', stage_8_purpose='', stage_8_source_lines='', stage_8_sha256='')
    pending = old['cumulative_state'] == 'NOT_REVIEWED'
    if pending and path in owned:
        raw = (ROOT/path).read_bytes()
        decoded = raw.decode('utf-8-sig')
        length = len(decoded.splitlines())
        if path.startswith(resource):
            assert characters[path] == set(range(len(decoded))), ('incomplete XML content', path)
        else:
            assert seen[path] == set(range(1, length+1)), ('incomplete source content', path, ranges(set(range(1,length+1))-seen[path]))
        row.update(stage_8_state='SOURCE_INSPECTED_STAGE_8', stage_8_extent='FULL_FILE',
                   stage_8_purpose=purpose(path), stage_8_source_lines=length,
                   stage_8_sha256=hashlib.sha256(raw).hexdigest(), cumulative_state='SOURCE_INSPECTED_STAGE_8')
        earlier = set()
        for stage in range(1,8):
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
        row.update(stage_8_state='BOUNDARY_CONTEXT_STAGE_8' if pending else 'PRIOR_REVIEW_CONTEXT_STAGE_8',
                   stage_8_extent=ranges(seen[path]), stage_8_purpose=context_purpose(path),
                   stage_8_source_lines=len(seen[path]), stage_8_sha256=hashlib.sha256(raw).hexdigest())
        consulted.append(row)
    cumulative.append(row)

fields = list(cumulative[0])
for name, rows in [('coverage-checklist.csv', cumulative), ('reviewed-files.csv', new), ('context-files.csv', consulted)]:
    with (OUT/name).open('w', encoding='utf-8', newline='') as stream:
        writer = csv.DictWriter(stream, fieldnames=fields)
        writer.writeheader()
        writer.writerows(rows)

counts = Counter(kind(row['file']) for row in new)
lines = Counter()
groups = defaultdict(list)
for row in new:
    lines[kind(row['file'])] += int(row['stage_8_source_lines'])
    groups[row['review_group']].append(row)
docs_seen = defaultdict(set)
for event in document_events:
    raw = (ROOT/event['file']).read_bytes()
    assert hashlib.sha256(raw).hexdigest() == event['sha256']
    for lo, hi in event['ranges']: docs_seen[event['file']].update(range(lo,hi+1))
boundary = [row for row in consulted if row['stage_8_state']=='BOUNDARY_CONTEXT_STAGE_8']
prior_context = [row for row in consulted if row['stage_8_state']=='PRIOR_REVIEW_CONTEXT_STAGE_8']
prior_count = sum(row['cumulative_state']!='NOT_REVIEWED' for row in previous)
metrics = {
    'snapshot':'4c356e43d14e35093554b36e650d165703e24445', 'inventory_files':len(previous),
    'prior_reviewed':prior_count, 'new_reviewed':len(new),
    **{f'new_{key}':counts[key] for key in ['backend','desktop','resource','migration']},
    'full_file_source_lines':sum(lines.values()),
    **{f'{key}_lines':lines[key] for key in ['backend','desktop','resource','migration']},
    'prior_partial_unique_lines_in_now_fully_reviewed_files':overlap,
    'boundary_context_files':len(boundary), 'boundary_context_lines':sum(int(row['stage_8_source_lines']) for row in boundary),
    'prior_review_context_files':len(prior_context), 'prior_review_context_lines':sum(int(row['stage_8_source_lines']) for row in prior_context),
    'partial_and_context_lines':sum(int(row['stage_8_source_lines']) for row in consulted),
    'supporting_business_document_lines':sum(len(indices) for indices in docs_seen.values()),
    'cumulative_reviewed':prior_count+len(new), 'remaining_not_reviewed':len(previous)-prior_count-len(new),
    'findings_by_severity':{'Critical':0,'High':0,'Medium':6,'Low':2},
    'risks_by_severity':{'Critical':0,'High':0,'Medium':2,'Low':3}
}
(OUT/'metrics.json').write_text(json.dumps(metrics,indent=2)+'\n',encoding='utf-8')
text = ['# Stage 8 files actually reviewed', '',
        'Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.', '',
        'Checked entries mean completed full-file static inspection. Discovery, searches and supporting excerpts grant no full-file credit. No runtime, provider, legal or database behavior was exercised. Stages 0–7 are unchanged.', '',
        f'**{len(new)} newly reviewed files**: {counts["backend"]} backend Java, {counts["desktop"]} desktop, {counts["resource"]} stored WSDL resources and {counts["migration"]} HKS SQL migrations. **{sum(lines.values()):,} full-file physical source lines**. All pending entries in B079–B097 and B154–B156, all three HKS WSDLs in B241, and V40–V49 are covered. Mixed runtime configuration receives only HKS context credit.', '',
        f'{overlap} lines in these newly credited full files were consulted partially in earlier stages; their first full-file credit is Stage 8.', '',
        '| Review group | Newly reviewed | Full-file physical lines |', '| --- | ---: | ---: |']
for group, rows in sorted(groups.items()):
    text.append(f'| {group} | {len(rows)} | {sum(int(row["stage_8_source_lines"]) for row in rows)} |')
for group, rows in sorted(groups.items()):
    text.extend(['', f'## {group}', ''])
    for row in rows:
        text.append(f'- [x] `{row["file"]}` — {row["batch"]}; {row["stage_8_source_lines"]} lines.')
text.extend(['', '## Partial/context coverage', '',
    f'**{metrics["partial_and_context_lines"]:,} unique physical context lines**: {len(prior_context)} previously reviewed files / {metrics["prior_review_context_lines"]} lines, and {len(boundary)} pending boundary files / {metrics["boundary_context_lines"]} lines. Inclusive merged ranges and purposes are in [context-files.csv](context-files.csv). Previously reviewed files receive no new credit. Pending boundary files remain NOT_REVIEWED, even when a short supporting file was read entirely.', '',
    'HKS-specific Java configuration is fully inspected. Only the HKS block of mixed application.yaml was consulted; unrelated mixed configuration and application-prod.yaml remain for their inventory batches. Later V50/V52 mention HKS patterns but do not alter HKS tables; only those references were read. No full e-invoice review began.', '',
    'All WSDL text was inspected in complete, nonoverlapping character chunks to avoid truncating minified schemas. Physical counts remain BildirimService 242, GenelService 1 and UrunService 157 lines; readability breaks are not counted as new lines. [xml-read-events.jsonl](xml-read-events.jsonl) records the character coverage and original hashes. The external schema import described by GenelService was not fetched.', '',
    f'**{metrics["supporting_business_document_lines"]} supporting business-document lines**, excluded from production totals and coverage:', ''])
for path, indices in sorted(docs_seen.items()): text.append(f'- `{path}` — {ranges(indices)} ({len(indices)} lines).')
text.extend(['',
    'Counts include physical blanks/comments and long statements. SHA-256 identifies each inspected source. Raw read events alone do not declare review completion: truncated output was reread in smaller sections before ledger credit; rereads and searches do not inflate counts. Administrative reads of Stage 0–7 records are excluded.', '',
    f'**Cumulative: {metrics["cumulative_reviewed"]} / {len(previous)} fully reviewed; {metrics["remaining_not_reviewed"]} NOT_REVIEWED.** [coverage-checklist.csv](coverage-checklist.csv) preserves every Stage 0 identity/batch and Stage 1–7 field; only Stage 8 full inspections advance cumulative_state. [reviewed-files.csv](reviewed-files.csv) contains only this Stage’s new credit.', ''])
(OUT/'FILES_REVIEWED.md').write_text('\n'.join(text),encoding='utf-8')

# Review-document consistency validation only; not HAL ERP tests.
assert len(previous)==1107 and prior_count==619
assert set(owned)=={row['file'] for row in new}
assert len(new)==len({row['file'] for row in new})
for row in cumulative:
    for key, value in original[row['file']].items():
        if key!='cumulative_state': assert row[key]==value, (row['file'],key)
    if row['file'] not in owned: assert row['cumulative_state']==original[row['file']]['cumulative_state']
assert all(row['cumulative_state']=='NOT_REVIEWED' for row in boundary)
by_path = {row['file']:row for row in cumulative}
for folder in [ROOT/java, ROOT/desktop, ROOT/resource]:
    for path in folder.rglob('*'):
        if path.is_file():
            relative = path.relative_to(ROOT).as_posix()
            assert relative in owned, ('source outside authoritative owned inventory',relative)
            assert by_path[relative]['cumulative_state']=='SOURCE_INSPECTED_STAGE_8'
with (ROOT/'docs/review-stage-0/review-batches.csv').open(encoding='utf-8-sig',newline='') as stream:
    inventory = {row['file']:row for row in csv.DictReader(stream)}
assert set(inventory)==set(original)
assert all(row['batch']==inventory[row['file']]['batch'] for row in cumulative)
if (OUT/'README.md').exists():
    report = (OUT/'README.md').read_text(encoding='utf-8')
    confirmed = re.findall(r'^### (S8-C\d+) — (Critical|High|Medium|Low):', report,re.M)
    risks = re.findall(r'\*\*(S8-R\d+) / (Critical|High|Medium|Low) —',report)
    assert {code for code,_ in confirmed}=={f'S8-C{i}' for i in range(1,9)}
    assert {code for code,_ in risks}=={f'S8-R{i}' for i in range(1,6)}
    assert Counter(severity for _,severity in confirmed)=={key:value for key,value in metrics['findings_by_severity'].items() if value}
    assert Counter(severity for _,severity in risks)=={key:value for key,value in metrics['risks_by_severity'].items() if value}
    assert f"{metrics['partial_and_context_lines']} unique partial/context production lines" in report
    assert f"{metrics['full_file_source_lines']:,} full-file physical source lines" in report
    assert f"{metrics['cumulative_reviewed']} / 1,107" in report
    assert f"{metrics['remaining_not_reviewed']} NOT_REVIEWED" in report
for doc in OUT.glob('*.md'):
    for target in re.findall(r'\[[^\]]+\]\(([^)]+)\)',doc.read_text(encoding='utf-8')):
        relative, _, anchor = target.partition('#')
        linked = (OUT/relative).resolve()
        assert linked.is_file(), (doc.name,target)
        if re.fullmatch(r'L\d+',anchor): assert int(anchor[1:])<=len(linked.read_text(encoding='utf-8-sig').splitlines()), (doc.name,target)
print(json.dumps(metrics,indent=2))
print('Stage 0 identities, prior fields, HKS owned-source completeness, hashes, XML character coverage, ranges and document counts verified.')
