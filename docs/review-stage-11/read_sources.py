"""Documentation-only static reader. Never imports application code or executes tooling."""
from pathlib import Path
from collections import Counter
import csv, json, sys, hashlib, re
sys.stdout.reconfigure(encoding='utf-8')
ROOT=Path(__file__).resolve().parents[2]
OUT=Path(__file__).resolve().parent
with (ROOT/'docs/review-stage-10/coverage-checklist.csv').open(encoding='utf-8-sig',newline='') as f: rows=list(csv.DictReader(f))
pending=[r for r in rows if r['cumulative_state']=='NOT_REVIEWED']
listed=re.findall(r'- \[ \] `([^`]+)`', (ROOT/'docs/review-stage-10/DEFERRED_STAGE_11.md').read_text(encoding='utf-8'))
assert len(rows)==1107 and len(pending)==32 and len(listed)==32
assert set(listed)=={r['file'] for r in pending}
args=sys.argv[1:]
compact='--compact' in args
args=[a for a in args if a!='--compact']
if '--inventory' in args:
    with (OUT/'input-scope.csv').open('w',encoding='utf-8',newline='') as f:
        w=csv.DictWriter(f,fieldnames=list(rows[0]));w.writeheader();w.writerows(pending)
    for group,count in sorted(Counter(r['review_group'] for r in pending).items()):print(count,group)
    for r in pending:
        raw=(ROOT/r['file']).read_bytes();print(len(raw.decode('utf-8-sig').splitlines()),r['file'])
    raise SystemExit(0)
for arg in args:
    path,_,spec=arg.partition('@')
    assert path in {r['file'] for r in rows} or path.startswith('docs/'),path
    raw=(ROOT/path).read_bytes();lines=raw.decode('utf-8-sig').splitlines()
    lo,hi=map(int,spec.split(':')) if spec else (1,len(lines))
    assert 1<=lo<=hi<=len(lines),(path,lo,hi,len(lines))
    print('\nFILE '+path)
    if compact:
        print(f'LINES {lo}:{hi} (only indentation/newlines compacted; every source character otherwise preserved)')
        print(' '.join(line.strip() for line in lines[lo-1:hi]))
    else:
        for n in range(lo,hi+1):print(f'{n:4} {lines[n-1]}')
    with (OUT/'read-events.jsonl').open('a',encoding='utf-8') as f:
        f.write(json.dumps({'file':path,'ranges':[[lo,hi]],'length':len(lines),'sha256':hashlib.sha256(raw).hexdigest()})+'\n')
