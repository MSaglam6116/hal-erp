"""Read Stage 0-listed source with line numbers; no application imports or execution."""
from pathlib import Path
import csv, sys
sys.stdout.reconfigure(encoding='utf-8')
root=Path(__file__).resolve().parents[2]
with (root/'docs/review-stage-0/review-batches.csv').open(encoding='utf-8-sig',newline='') as f:
    entries=list(csv.DictReader(f))
args=sys.argv[1:]
names=[a.split('@')[0] for a in args]
selected=[r for r in entries if r['batch'] in names or r['file'] in names]
if not selected:raise SystemExit('No checklist file selected')
for r in selected:
    print('\nFILE '+r['file']+' ['+r['batch']+']')
    ranges=[a.split('@')[1] for a in args if a.startswith(r['file']+'@')]
    start,end=map(int,ranges[0].split(':')) if ranges else (1,10**9)
    for i,line in enumerate((root/r['file']).read_text(encoding='utf-8-sig').splitlines(),1):
        if start<=i<=end:print(f'{i:4} {line}')
