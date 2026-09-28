"""Verify review-document accounting only; never runs application/tests/SQL/network."""
from pathlib import Path
from collections import Counter
import csv,json,re,hashlib,posixpath,sys
out=Path(__file__).resolve().parent;root=out.parents[1]
def csv_rows(name):
    with (out/name).open(encoding='utf-8',newline='') as f:return list(csv.DictReader(f))
def j(name):return json.loads((out/name).read_text(encoding='utf-8'))
reports=j('extracted-reports.json');original=[f for s in reports for f in s['findings']]
fs=csv_rows('final-findings.csv');rs=csv_rows('final-risks.csv');qs=csv_rows('final-questions.csv');bs=csv_rows('remediation-batches.csv');ts=csv_rows('test-recommendation-provenance.csv');metrics=j('metrics.json')
expected={f['key']:f for f in original}
for report in reports:
    live=(root/report['path']).read_text(encoding='utf-8-sig')
    parsed=re.findall(r'^### ((?:S\d+-)?C\d+)\s+[—–-]\s+(Critical|High|Medium|Low):\s*(.+)$',live,re.M)
    assert parsed==[(f['original_id'],f['severity'],f['title']) for f in report['findings']]
assert len(fs)==len({f['key'] for f in fs})==len(expected)==69
assert set(f['key'] for f in fs)==set(expected)
for f in fs:
    old=expected[f['key']]
    assert f['original_id']==old['original_id'] and f['original_severity']==old['severity']==f['final_severity']
    assert f['original_finding_record']==old['source_text']
    assert f['root_cause'] and f['correction_summary'] and f['regression_scenario'] and f['reported_file_paths']
stage=None;headings=[]
for line in (out/'FINAL_FINDINGS.md').read_text(encoding='utf-8').splitlines():
    m=re.match(r'^## Stage (\d+)$',line)
    if m:stage=int(m.group(1))
    m=re.match(r'^### ((?:S\d+-)?C\d+) — (Critical|High|Medium|Low):',line)
    if m:headings.append((stage,m.group(1),m.group(2)))
assert len(headings)==len(set(headings))==69
assert set(headings)=={(f['stage'],f['original_id'],f['severity']) for f in original}
original_risks=j('extracted-risks.json');original_questions=j('extracted-questions.json')
assert len(rs)==len({r['key'] for r in rs})==54 and {r['key'] for r in rs}=={r['key'] for r in original_risks}
assert len(qs)==len({q['key'] for q in qs})==103 and {q['key'] for q in qs}=={q['key'] for q in original_questions}
for r in rs:
    old=next(x for x in original_risks if x['key']==r['key'])
    assert r['source_text']==old['source_text'] and r['original_severity']==old['original_severity']
    if r['active']=='false':assert r['status']=='SUPERSEDED_SPLIT' and r['reconciliation_note'] and r['linked_records']
for q in qs:assert q['text']==next(x['text'] for x in original_questions if x['key']==q['key'])
assert sum(r['active']=='true' for r in rs)==53
assigned=[x for b in bs for x in b['finding_keys'].split(';')]
assert len(bs)==47 and len(assigned)==len(set(assigned))==69 and set(assigned)==set(expected)
graph={b['batch_id']:[d for d in b['prerequisites'].split(';') if d] for b in bs}
def visit(k,stack):
    assert k not in stack,('cycle',stack,k)
    for d in graph[k]:assert d in graph;visit(d,stack+[k])
for k in graph:visit(k,[])
assert {int(b['wave']) for b in bs}==set(range(7))
assert len(ts)==149 and all(t.get('primary_family') for t in ts)
assert [t['source_text'] for t in ts]==[t['source_text'] for t in j('extracted-test-recommendations.json')]
hashes=j('prior-document-hashes.json')
assert len(hashes)==138
assert all((root/p).is_file() and hashlib.sha256((root/p).read_bytes()).hexdigest()==h for p,h in hashes.items())
required=['README.md','FINAL_FINDINGS.md','ROOT_CAUSE_MAP.md','REMEDIATION_PLAN.md','MIGRATION_AND_DATA_PLAN.md','REGRESSION_TEST_PLAN.md','EXTERNAL_VALIDATION.md','READINESS_MATRIX.md','final-findings.csv','final-risks.csv','final-questions.csv','remediation-batches.csv','metrics.json']
assert all((out/p).is_file() and (out/p).stat().st_size for p in required)
badlinks=[];checked=0;badanchors=[]
def slug(heading):return re.sub(r'[^\w\- ]','',heading.lower()).replace(' ','-')
for file in sorted(out.glob('*.md')):
    text=file.read_text(encoding='utf-8')
    for target in re.findall(r'\]\(([^)]+)\)',text):
        if target.startswith(('http:','https:','mailto:')):continue
        path,_,fragment=target.partition('#')
        resolved=(file.parent/path).resolve() if path else file
        # Metadata/existence only: do not inspect application file contents.
        if not resolved.is_file():badlinks.append((file.name,target));continue
        checked+=1
        if fragment and not re.match(r'^L\d+$',fragment) and resolved.parent==out and resolved.suffix=='.md':
            headings=re.findall(r'^#{1,6} (.+)$',resolved.read_text(encoding='utf-8'),re.M)
            if fragment not in {slug(h) for h in headings}:badanchors.append((file.name,target))
assert not badlinks,badlinks
assert not badanchors,badanchors
severities=Counter(f['original_severity'] for f in fs)
assert metrics['confirmed_findings']['by_severity']=={s:severities[s] for s in ('Critical','High','Medium','Low')}
assert metrics['remediation']['mandatory_migration_findings']==sum(f['schema_migration_required']=='YES' for f in fs)==3
assert metrics['remediation']['conditional_migration_findings']==sum(f['schema_migration_required']=='CONDITIONAL' for f in fs)==5
assert metrics['remediation']['historical_reconciliation_candidates']==sum(f['historical_data_reconciliation']!='NO_DATA_REPAIR' for f in fs)==28
assert metrics['static_coverage']['reviewed']==1107 and metrics['static_coverage']['not_reviewed']==0
print(json.dumps(dict(status='PASS — DOCUMENTATION CONSISTENCY ONLY',confirmed_headings=69,original_risks=54,remaining_risks=53,questions=103,batches=47,waves=7,test_source_rows=149,prior_documents_unchanged=138,local_links_checked=checked,missing_links=badlinks,missing_anchors=badanchors),ensure_ascii=False,indent=2))
if '--remove-generated-cache' in sys.argv:
    cache=(out/'__pycache__').resolve()
    assert cache.parent==out.resolve() # Refuse redirected/out-of-directory targets.
    for name in ('annotations.cpython-313.pyc','register_annotations.cpython-313.pyc'):
        p=cache/name
        if p.exists():
            assert p.resolve().parent==cache
            p.unlink() # Only the two artifacts generated by this documentation task.
    if cache.exists():cache.rmdir() # Empty-directory removal, never recursive.
