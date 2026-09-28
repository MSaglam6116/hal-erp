"""Inventory reconciliation only; does not execute application code."""
import json,csv,re,collections,subprocess
from pathlib import Path
out=Path(__file__).resolve().parent;root=out.parents[1]
d=json.loads((out/'inventory.json').read_text(encoding='utf-8'))
def rows(name):
    with (out/name).open(encoding='utf-8-sig',newline='') as f:return list(csv.DictReader(f))
coverage=rows('coverage-checklist.csv');batches=rows('review-batches.csv')
assert len(coverage)==len({r['file'] for r in coverage})
assert collections.Counter(r['file'] for r in coverage)==collections.Counter(r['file'] for r in batches)
assert all(r['review']=='NOT_REVIEWED' for r in coverage)
assert all(r['declarations'] for r in d['backend'])
assert all(e['handler']!='?' for e in d['endpoints'])
assert all(n['component']!='UNRESOLVED' for n in d['navigation'])
assert all(c['endpoints'] for c in d['calls'])
assert [m['version'] for m in d['migrations']]==list(range(1,54))
assert len(re.findall(r'<Route\b',(root/'desktop/src/renderer/App.tsx').read_text(encoding='utf-8')))==len(d['routes'])+1
count=0
for r in d['backend']:
    text=(root/r['file']).read_text(encoding='utf-8')
    count+=len(re.findall(r'@(Get|Post|Put|Patch|Delete)Mapping\b',text))
assert count==len(d['endpoints'])
assert not subprocess.check_output(['git','diff','--name-only'],cwd=root).strip()
repo=rows('repository-files.csv')
assert len(repo)==sum(d['summary']['repository_groups'].values())
assert all((root/r['file']).is_file() for r in repo)
print('Reconciled:',len(repo),'tracked paths;',len(coverage),'unique coverage files;',count,'endpoint annotations;',len(d['routes']),'routes plus pathless guard.')
print('No tracked files modified. Detailed-review states: NOT_REVIEWED.')
print('API members without qualified external reference:')
for c in rows('api-callers.csv'):
    if not c['callers'] and 'Api.' in c['function']:print(c['function'])
