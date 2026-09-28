"""Review-document integrity checks only; no application imports or runtime checks."""
from pathlib import Path
import csv, json, re
root=Path(__file__).resolve().parents[2]
out=Path(__file__).resolve().parent
report=(out/'README.md').read_text(encoding='utf-8')
assert re.findall(r'^## ([A-R])\.',report,re.M)==list('ABCDEFGHIJKLMNOPQR')
for name in ['README.md','FILES_REVIEWED.md','FINAL_COVERAGE.md']:
    text=(out/name).read_text(encoding='utf-8')
    for link in re.findall(r'\]\(([^)]+)\)',text):
        assert (out/link.split('#')[0]).resolve().exists(),(name,link)
with (out/'coverage-checklist.csv').open(encoding='utf-8',newline='') as f:after=list(csv.DictReader(f))
with (root/'docs/review-stage-10/coverage-checklist.csv').open(encoding='utf-8-sig',newline='') as f:before=list(csv.DictReader(f))
assert len(after)==len(before)==1107
pending={r['file'] for r in before if r['cumulative_state']=='NOT_REVIEWED'}
for old,new in zip(before,after):
    assert old['file']==new['file']
    for key,value in old.items():
        assert new[key]==value or (key=='cumulative_state' and old['file'] in pending)
assert len(pending)==32
assert {r['file'] for r in after if r['stage_11_state']=='SOURCE_INSPECTED_STAGE_11'}==pending
assert all(r['cumulative_state']!='NOT_REVIEWED' for r in after)
metrics=json.loads((out/'metrics.json').read_text(encoding='utf-8'))
assert metrics['full_file_lines']==10099 and metrics['cumulative_reviewed']==1107
assert sum(metrics['category_files'].values())==32
assert sum(metrics['category_lines'].values())==10099
assert metrics['confirmed_findings']=={'Critical':0,'High':0,'Medium':1,'Low':1}
assert re.findall(r'^### S11-C(\d+)',report,re.M)==['1','2']
print('PASS: report sections/links, exact 32-file credit, all prior fields preserved, 1107 unique coverage identities, metrics and finding IDs.')
