"""Read authoritative source checklist as text, never execute application code."""
from pathlib import Path
import csv, sys
sys.stdout.reconfigure(encoding='utf-8')
root=Path(__file__).resolve().parents[2]
with (root/'docs/review-stage-3/coverage-checklist.csv').open(encoding='utf-8-sig',newline='') as stream:
    entries=list(csv.DictReader(stream))
args=sys.argv[1:]
names=[a.split('@')[0] for a in args]
selected=[r for r in entries if r['batch'] in names or r['file'] in names]
if not selected: raise SystemExit('No checklist file selected')
for entry in selected:
    path=entry['file']
    source=(root/path).read_text(encoding='utf-8-sig').splitlines()
    if '--list' in args:
        print(entry['batch'],path,len(source),entry['cumulative_state']);continue
    print('\nFILE '+path+' ['+entry['batch']+']')
    ranges=[tuple(map(int,a.split('@')[1].split(':'))) for a in args if a.startswith(path+'@')]
    if not ranges: ranges=[(1,len(source))]
    for i,line in enumerate(source,1):
        if any(lo<=i<=hi for lo,hi in ranges): print(f'{i:4} {line}')
