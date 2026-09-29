"""Static bounded text inspection and read ledger, never application execution."""
from pathlib import Path
import json,hashlib,sys
root=Path(__file__).resolve().parents[2];out=Path(__file__).resolve().parent
sys.stdout.reconfigure(encoding='utf-8')
kind,path=sys.argv[1:3]
assert kind in ('DELTA','CONTEXT','DOC')
p=root/path;data=p.read_bytes();lines=data.decode('utf-8-sig').splitlines()
start,end=(1,len(lines)) if len(sys.argv)<4 else tuple(map(int,sys.argv[3].split(':')))
assert 1<=start<=end<=len(lines),(path,start,end,len(lines))
if kind=='DELTA':
    summary=json.loads((out/'comparison-summary.json').read_text(encoding='utf-8'))
    import csv
    with (out/'delta-files.csv').open(encoding='utf-8',newline='') as f:allowed={r['file'] for r in csv.DictReader(f)}
    assert path in allowed
for n in range(start,end+1):print(f'{path}:{n}: {lines[n-1]}')
with (out/'read-events.jsonl').open('a',encoding='utf-8') as f:
    f.write(json.dumps(dict(kind=kind,file=path,start=start,end=end,total_lines=len(lines),sha256=hashlib.sha256(data).hexdigest()),ensure_ascii=False)+'\n')
