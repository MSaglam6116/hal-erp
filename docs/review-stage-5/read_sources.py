"""Read authoritative Stage 4 source checklist as text; never execute application code."""
from pathlib import Path
import csv, sys
sys.stdout.reconfigure(encoding='utf-8')
root=Path(__file__).resolve().parents[2]
with (root/'docs/review-stage-4/coverage-checklist.csv').open(encoding='utf-8-sig',newline='') as stream:
    entries=list(csv.DictReader(stream))
args=sys.argv[1:]
names=[arg.split('@')[0] for arg in args]
selected=[row for row in entries if row['batch'] in names or row['file'] in names]
if not selected: raise SystemExit('No checklist file selected')
for entry in selected:
    path=entry['file']
    source=(root/path).read_text(encoding='utf-8-sig').splitlines()
    if '--list' in args:
        print(entry['batch'],path,len(source),entry['cumulative_state']); continue
    print('\nFILE '+path+' ['+entry['batch']+']')
    ranges=[tuple(map(int,arg.split('@')[1].split(':'))) for arg in args if arg.startswith(path+'@')]
    if not ranges: ranges=[(1,len(source))]
    for i,line in enumerate(source,1):
        if any(lo<=i<=hi for lo,hi in ranges): print(f'{i:4} {line}')
