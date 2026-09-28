"""Static inventory/text inspection only. Never import application code or contact services."""
from pathlib import Path
from collections import Counter
import csv, sys, json, hashlib
sys.stdout.reconfigure(encoding='utf-8')
ROOT=Path(__file__).resolve().parents[2]
OUT=Path(__file__).resolve().parent
with (ROOT/'docs/review-stage-9/coverage-checklist.csv').open(encoding='utf-8-sig',newline='') as f:
    rows=list(csv.DictReader(f))
pending=[r for r in rows if r['cumulative_state']=='NOT_REVIEWED']
assert len(rows)==1107 and len(pending)==196
args=sys.argv[1:]
if '--inventory' in args:
    with (OUT/'starting-not-reviewed.csv').open('w',encoding='utf-8',newline='') as f:
        w=csv.DictWriter(f,fieldnames=list(rows[0]));w.writeheader();w.writerows(pending)
    text=['# Exact Stage 9 remaining inventory','',
          'Derived only from Stage 9 cumulative_state == NOT_REVIEWED: **196 files**. Discovery gives no review credit. Snapshot develop at 4c356e43d14e35093554b36e650d165703e24445.','',
          '| Actual review_group | Pending files |','| --- | ---: |']
    for group,count in sorted(Counter(r['review_group'] for r in pending).items()): text.append(f'| {group} | {count} |')
    def dimension(path):
        if path.startswith('backend/src/main/java/com/halerp/backend/'):
            rest=path.removeprefix('backend/src/main/java/com/halerp/backend/')
            return 'backend module',rest.split('/')[0] if '/' in rest else '(bootstrap)'
        if path.startswith('desktop/src/renderer/features/'):
            return 'desktop feature',path.split('/')[4]
        if '/db/migration/' in path:return 'migration/resource/runtime category','migration'
        if path.startswith('backend/src/main/resources/'):return 'migration/resource/runtime category','runtime resource'
        if path.startswith('desktop/src/main/') or path.startswith('desktop/src/preload/'):
            return 'migration/resource/runtime category','Electron runtime'
        if path.endswith('.css'):return 'migration/resource/runtime category','generic style'
        return 'migration/resource/runtime category',next(r['review_group'] for r in pending if r['file']==path)
    for axis in ['backend module','desktop feature','migration/resource/runtime category']:
        counts=Counter(value for r in pending for kind,value in [dimension(r['file'])] if kind==axis)
        text.extend(['',f'## Counts by {axis}','','| Actual category | Pending files |','| --- | ---: |'])
        for name,count in sorted(counts.items()):text.append(f'| {name} | {count} |')
    for group in sorted({r['review_group'] for r in pending}):
        text.extend(['',f'## {group}',''])
        for r in pending:
            if r['review_group']==group:text.append(f'- `{r["file"]}` — {r["batch"]}.')
    (OUT/'STARTING_INVENTORY.md').write_text('\n'.join(text)+'\n',encoding='utf-8')
    for group,count in sorted(Counter(r['review_group'] for r in pending).items()):print(count,group)
    print('FILES')
    for r in pending:print(r['batch'],r['review_group'],r['file'])
    raise SystemExit(0)
names=list(dict.fromkeys(a.split('@')[0] for a in args if not a.startswith('--')))
selected=[r for r in rows if r['batch'] in names or r['file'] in names]
if '--pending' in args:selected=[r for r in selected if r['cumulative_state']=='NOT_REVIEWED']
if '--document' in args:
    if any(not n.startswith('docs/') or not (ROOT/n).is_file() for n in names):raise SystemExit('Invalid document')
    selected=[{'file':n,'batch':'DOCUMENT'} for n in names]
matched={r['batch'] for r in selected}|{r['file'] for r in selected}
if set(names)-matched:raise SystemExit('Unmatched selection: '+str(set(names)-matched))
if not selected:raise SystemExit('No sources selected')
for r in selected:
    path=r['file'];raw=(ROOT/path).read_bytes();lines=raw.decode('utf-8-sig').splitlines()
    if '--list' in args:print(r['batch'],path,len(lines),r.get('cumulative_state',''));continue
    ranges=[tuple(map(int,a.split('@')[1].split(':'))) for a in args if a.startswith(path+'@')]
    if not ranges:ranges=[(1,len(lines))]
    if any(not 1<=lo<=hi<=len(lines) for lo,hi in ranges):raise SystemExit('Invalid range '+path)
    print('\nFILE '+path+' ['+r['batch']+']')
    for i,line in enumerate(lines,1):
        if any(lo<=i<=hi for lo,hi in ranges):print(f'{i:4} {line}')
    with (OUT/('document-read-events.jsonl' if '--document' in args else 'read-events.jsonl')).open('a',encoding='utf-8') as f:
        f.write(json.dumps({'file':path,'ranges':ranges,'length':len(lines),'sha256':hashlib.sha256(raw).hexdigest()})+'\n')
