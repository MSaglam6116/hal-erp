"""Print authoritative inventory source text; never execute application code."""
from pathlib import Path
import csv, sys, json, hashlib
sys.stdout.reconfigure(encoding='utf-8')
ROOT = Path(__file__).resolve().parents[2]
OUT = Path(__file__).resolve().parent
with (ROOT/'docs/review-stage-8/coverage-checklist.csv').open(encoding='utf-8-sig',newline='') as stream:
    entries=list(csv.DictReader(stream))
args=sys.argv[1:]
names=list(dict.fromkeys(arg.split('@')[0] for arg in args if not arg.startswith('--')))
if '--owned-list' in args or '--remaining' in args:
    selected=[r for r in entries if '/einvoice/' in r['file'] or '__einvoice_' in r['file']]
else:
    selected=[r for r in entries if r['batch'] in names or r['file'] in names]
    if '--document' in args:
        if any(not name.startswith('docs/') or not (ROOT/name).is_file() for name in names): raise SystemExit('Invalid document path')
        selected=[{'file':name,'batch':'DOCUMENT'} for name in names]
    matched={r['batch'] for r in selected}|{r['file'] for r in selected}
    if set(names)-matched: raise SystemExit('Unmatched selection: '+str(set(names)-matched))
if not selected: raise SystemExit('No source selected')
for row in selected:
    path=row['file']; raw=(ROOT/path).read_bytes(); lines=raw.decode('utf-8-sig').splitlines()
    if '--owned-list' in args or '--list' in args:
        print(row['batch'],path,len(lines),row.get('cumulative_state','')); continue
    if '--remaining' in args:
        events=[json.loads(line) for line in (OUT/'read-events.jsonl').read_text(encoding='utf-8').splitlines()]
        seen={i for e in events if e['file']==path for lo,hi in e['ranges'] for i in range(lo,hi+1)}
        missing=set(range(1,len(lines)+1))-seen
        if missing: print(row['batch'],path,'missing',len(missing),'of',len(lines))
        continue
    ranges=[tuple(map(int,arg.split('@')[1].split(':'))) for arg in args if arg.startswith(path+'@')]
    if not ranges: ranges=[(1,len(lines))]
    if any(not 1<=lo<=hi<=len(lines) for lo,hi in ranges): raise SystemExit(f'Invalid range: {path} {ranges} length {len(lines)}')
    print('\nFILE '+path+' ['+row['batch']+']')
    for i,line in enumerate(lines,1):
        if any(lo<=i<=hi for lo,hi in ranges): print(f'{i:4} {line}')
    with (OUT/('document-read-events.jsonl' if '--document' in args else 'read-events.jsonl')).open('a',encoding='utf-8') as log:
        log.write(json.dumps({'file':path,'ranges':ranges,'length':len(lines),'sha256':hashlib.sha256(raw).hexdigest()})+'\n')
