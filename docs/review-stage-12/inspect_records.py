"""Print bounded documentation-derived records; no application source reads."""
from pathlib import Path
import json,sys,re,csv
root=Path(__file__).resolve().parents[2];out=Path(__file__).resolve().parent
sys.stdout.reconfigure(encoding='utf-8')
kind=sys.argv[1]
if kind in ('questions','risks','tests'):
    names={'questions':'extracted-questions.json','risks':'extracted-risks.json','tests':'extracted-test-recommendations.json'}
    for r in json.loads((out/names[kind]).read_text(encoding='utf-8')):
        if len(sys.argv)>2 and r['stage'] not in [int(x) for x in sys.argv[2].split(',')]:continue
        print(r.get('key',str(r['stage'])+':'+r.get('title','')),r.get('original_severity',''),r.get('text',r.get('source_text','')))
elif kind=='paths':
    with (root/'docs/review-stage-11/coverage-checklist.csv').open(encoding='utf-8-sig',newline='') as f: rows=list(csv.DictReader(f))
    pathkey=next(k for k in rows[0] if k in ('path','file','file_path'))
    patterns=sys.argv[2:]
    for r in rows:
        if any(p.lower() in r[pathkey].lower() for p in patterns):print(r[pathkey])
elif kind=='locations':
    for s in json.loads((out/'extracted-reports.json').read_text(encoding='utf-8')):
        if len(sys.argv)>2 and s['stage'] not in [int(x) for x in sys.argv[2].split(',')]:continue
        for r in s['findings']:
            print(r['key'])
            for line in r['source_text'].splitlines():
                if any(word in line.lower() for word in ('location','file:','sites','primary','evidence','constraint')):print(line)
elif kind=='batches':
    with (out/'remediation-batches.csv').open(encoding='utf-8',newline='') as f:
        for r in csv.DictReader(f):
            if len(sys.argv)>2 and r['batch_id'] not in sys.argv[2:]:continue
            print(r['batch_id'],r['original_finding_ids'])
            print(r['expected_existing_files'].replace(';','\n'))
