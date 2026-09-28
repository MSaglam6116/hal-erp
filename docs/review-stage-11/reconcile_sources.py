"""Read-only inventory/DDL context extraction; never imports HAL ERP or runs SQL."""
import csv, json, re, sys, hashlib
from pathlib import Path
from collections import Counter
sys.stdout.reconfigure(encoding='utf-8')
root=Path(__file__).resolve().parents[2]
def ledger(stage):
    with (root/f'docs/review-stage-{stage}/coverage-checklist.csv').open(encoding='utf-8-sig',newline='') as f:
        return list(csv.DictReader(f))
rows=ledger(10)
if '--schema' in sys.argv:
    print('STAGE 0 columns',list(ledger(0)[0]))
    print('STAGE 10 columns',list(rows[0]))
    print('STAGE 10 first row',json.dumps(rows[0],ensure_ascii=False))
    print('STAGE 10 pending example',json.dumps(next(r for r in rows if r['cumulative_state']=='NOT_REVIEWED'),ensure_ascii=False))
    pending=[r for r in rows if r['cumulative_state']=='NOT_REVIEWED']
    print('TOTAL pending source lines',sum(len((root/r['file']).read_text(encoding='utf-8-sig').splitlines()) for r in pending))
    print('CATEGORIES',Counter(r.get('category','') for r in pending))
    raise SystemExit(0)
# Every migration path comes from the authoritative ledger, not a directory scan.
migrations=[r['file'] for r in rows if r['review_group']=='migration']
migrations.sort(key=lambda p:int(re.search(r'/V(\d+)__',p).group(1)))
patterns=[
    r'(?i)\b(?:add|drop)\s+constraint\b',
    r'(?i)\balter\s+column\b',
    r'(?i)\b(?:create|drop)\s+(?:unique\s+)?index\b',
    r'(?i)\b(?:create|drop)\s+trigger\b',
    r'(?i)\bcreate\s+(?:or\s+replace\s+)?function\b',
    r'(?i)\b(?:rename|truncate|drop\s+table)\b',
]
for path in migrations:
    version=int(re.search(r'/V(\d+)__',path).group(1))
    if '--from' in sys.argv and version<int(sys.argv[sys.argv.index('--from')+1]): continue
    if '--to' in sys.argv and version>int(sys.argv[sys.argv.index('--to')+1]): continue
    lines=(root/path).read_text(encoding='utf-8-sig').splitlines()
    hits=[(i+1,line) for i,line in enumerate(lines) if any(re.search(p,line) for p in patterns)]
    print('\n'+path)
    for n,line in hits: print(f'{n}: {line}')
    if hits:
        with (root/'docs/review-stage-11/read-events.jsonl').open('a',encoding='utf-8') as f:
            f.write(json.dumps({'file':path,'ranges':[[n,n] for n,_ in hits],'length':len(lines),'sha256':hashlib.sha256((root/path).read_bytes()).hexdigest(),'method':'bounded DDL header scan; not full-file inspection'})+'\n')
print('\nMigration count',len(migrations))
