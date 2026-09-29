"""Documentation/metadata discovery only; no application import or execution."""
from pathlib import Path
import csv,json,hashlib,sys
root=Path(__file__).resolve().parents[2];out=Path(__file__).resolve().parent
sys.stdout.reconfigure(encoding='utf-8')
def rows(path):
    with path.open(encoding='utf-8-sig',newline='') as f:return list(csv.DictReader(f))
coverage=rows(root/'docs/review-stage-11/coverage-checklist.csv')
print('Rows',len(coverage));print('Columns',json.dumps(list(coverage[0]),ensure_ascii=False))
print('SHA columns',[(k,v) for k,v in coverage[0].items() if 'sha' in k.lower()])
print('Stage 12 finding fields',list(rows(root/'docs/review-stage-12/final-findings.csv')[0]))
manifest={str(p.relative_to(root)).replace('\\','/'):hashlib.sha256(p.read_bytes()).hexdigest() for stage in range(13) for p in (root/f'docs/review-stage-{stage}').rglob('*') if p.is_file()}
(out/'prior-document-hashes.json').write_text(json.dumps(manifest,indent=2)+'\n',encoding='utf-8')
print('Prior document files protected',len(manifest))
