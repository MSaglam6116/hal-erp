"""Print inventory-owned source text for Stage 8; never execute application code."""
from pathlib import Path
import csv, sys, json, hashlib
sys.stdout.reconfigure(encoding='utf-8')
root = Path(__file__).resolve().parents[2]
out = Path(__file__).resolve().parent
with (root/'docs/review-stage-7/coverage-checklist.csv').open(encoding='utf-8-sig', newline='') as stream:
    entries = list(csv.DictReader(stream))
args = sys.argv[1:]
small = next((int(arg.split('=')[1]) for arg in args if arg.startswith('--small=')), None)
xml_part = next((tuple(map(int,arg.split('=')[1].split(':'))) for arg in args if arg.startswith('--chars=')), None)
names = list(dict.fromkeys(arg.split('@')[0] for arg in args if not arg.startswith('--')))
if '--hks-list' in args or '--remaining' in args:
    selected = [row for row in entries if 'hks' in row['review_group'].lower() or '/hks/' in row['file'] or '__hks_' in row['file']]
else:
    selected = [row for row in entries if row['batch'] in names or row['file'] in names]
    if '--document' in args:
        if any(not name.startswith('docs/') or not (root/name).is_file() for name in names): raise SystemExit('Invalid document path')
        selected = [{'file':name,'batch':'DOCUMENT'} for name in names]
    matched = {row['batch'] for row in selected}|{row['file'] for row in selected}
    if set(names)-matched: raise SystemExit('Unmatched selection: '+str(set(names)-matched))
if not selected: raise SystemExit('No checklist source selected')
for entry in selected:
    path = entry['file']
    raw = (root/path).read_bytes()
    source = raw.decode('utf-8-sig').splitlines()
    if xml_part is not None:
        decoded = raw.decode('utf-8-sig')
        lo, hi = xml_part
        if not 0 <= lo < hi <= len(decoded): raise SystemExit('Invalid character range')
        print('\nFILE '+path+f' characters {lo}:{hi} of {len(decoded)}')
        print(decoded[lo:hi].replace('><', '>\n<'))
        with (out/'xml-read-events.jsonl').open('a',encoding='utf-8') as log:
            log.write(json.dumps({'file':path,'characters':[lo,hi],'total':len(decoded),'length':len(source),'sha256':hashlib.sha256(raw).hexdigest()})+'\n')
        continue
    if small is not None:
        events = [json.loads(line) for line in (out/'read-events.jsonl').read_text(encoding='utf-8').splitlines()]
        seen = {i for event in events if event['file']==path for lo,hi in event['ranges'] for i in range(lo,hi+1)}
        if len(seen)==len(source) or len(source)>small: continue
    if '--remaining' in args:
        events = [json.loads(line) for line in (out/'read-events.jsonl').read_text(encoding='utf-8').splitlines()]
        seen = {i for event in events if event['file']==path for lo,hi in event['ranges'] for i in range(lo,hi+1)}
        if len(seen)==len(source): continue
        print(entry['batch'],path,'missing',len(source)-len(seen),'of',len(source),'chars',len(raw)); continue
    if '--list' in args or '--hks-list' in args:
        print(entry['batch'],entry['review_group'],path,len(source),entry['cumulative_state'])
        continue
    ranges = [tuple(map(int,arg.split('@')[1].split(':'))) for arg in args if arg.startswith(path+'@')]
    if not ranges: ranges = [(1,len(source))]
    if any(not 1<=lo<=hi<=len(source) for lo,hi in ranges): raise SystemExit(f'Invalid range {path}: {ranges} ({len(source)})')
    print('\nFILE '+path+' ['+entry['batch']+']')
    for i,line in enumerate(source,1):
        if any(lo<=i<=hi for lo,hi in ranges): print(f'{i:4} {line}')
    # Raw read events are not a review ledger: completeness and truncation checked separately.
    with (out/('document-read-events.jsonl' if '--document' in args else 'read-events.jsonl')).open('a',encoding='utf-8') as log:
        log.write(json.dumps({'file':path,'ranges':ranges,'length':len(source),'sha256':hashlib.sha256(raw).hexdigest()})+'\n')
