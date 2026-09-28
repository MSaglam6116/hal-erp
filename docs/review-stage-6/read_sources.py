"""Read authoritative Stage 5 checklist sources as text; never execute application code."""
from pathlib import Path
import csv, sys
sys.stdout.reconfigure(encoding='utf-8')
root=Path(__file__).resolve().parents[2]
with (root/'docs/review-stage-5/coverage-checklist.csv').open(encoding='utf-8-sig',newline='') as stream:
    entries=list(csv.DictReader(stream))
args=sys.argv[1:]
names=[arg.split('@')[0] for arg in args if arg!='--list']
selected=[row for row in entries if row['batch'] in names or row['file'] in names]
matched={row['batch'] for row in selected}|{row['file'] for row in selected}
if set(names)-matched: raise SystemExit('Unmatched checklist selection: '+str(set(names)-matched))
if not selected: raise SystemExit('No checklist file selected')
for entry in selected:
    path=entry['file']
    source=(root/path).read_text(encoding='utf-8-sig').splitlines()
    if '--list' in args:
        print(entry['batch'],path,len(source),entry['cumulative_state']); continue
    print('\nFILE '+path+' ['+entry['batch']+']')
    ranges=[tuple(map(int,arg.split('@')[1].split(':'))) for arg in args if arg.startswith(path+'@')]
    if not ranges: ranges=[(1,len(source))]
    for lo,hi in ranges:
        if not 1<=lo<=hi<=len(source): raise SystemExit(f'Invalid range {path}@{lo}:{hi} ({len(source)} lines)')
    for i,line in enumerate(source,1):
        if any(lo<=i<=hi for lo,hi in ranges): print(f'{i:4} {line}')
