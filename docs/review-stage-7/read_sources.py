"""Read Stage 6 checklist sources as text; do not execute application code."""
from pathlib import Path
import csv, sys
sys.stdout.reconfigure(encoding='utf-8')
root=Path(__file__).resolve().parents[2]
with (root/'docs/review-stage-6/coverage-checklist.csv').open(encoding='utf-8-sig',newline='') as stream:
    entries=list(csv.DictReader(stream))
args=sys.argv[1:]
names=list(dict.fromkeys(arg.split('@')[0] for arg in args if arg not in ('--list','--document')))
if '--document' in args:
    entries=[{'file':name,'batch':'DOCUMENT_CONTEXT','cumulative_state':'NO_PRODUCTION_CREDIT'} for name in names]
    if any(not name.startswith('docs/') or not (root/name).is_file() for name in names):
        raise SystemExit('Document context must be a repository docs file')
selected=[row for row in entries if row['batch'] in names or row['file'] in names]
matched={row['batch'] for row in selected}|{row['file'] for row in selected}
if set(names)-matched: raise SystemExit('Unmatched checklist selection: '+str(set(names)-matched))
if not selected: raise SystemExit('No checklist file selected')
for entry in selected:
    path=entry['file']
    source=(root/path).read_text(encoding='utf-8-sig').splitlines()
    if '--list' in args:
        print(entry['batch'],path,len(source),entry['cumulative_state']); continue
    ranges=[tuple(map(int,arg.split('@')[1].split(':'))) for arg in args if arg.startswith(path+'@')]
    if not ranges: ranges=[(1,len(source))]
    if any(not 1<=lo<=hi<=len(source) for lo,hi in ranges):
        raise SystemExit(f'Invalid range {path}: {ranges} ({len(source)} lines)')
    print('\nFILE '+path+' ['+entry['batch']+']')
    for i,line in enumerate(source,1):
        if any(lo<=i<=hi for lo,hi in ranges): print(f'{i:4} {line}')
