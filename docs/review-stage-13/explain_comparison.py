"""Bounded byte/hash provenance checks for the user's expected delta paths."""
from pathlib import Path
import json,csv,hashlib,subprocess,sys
root=Path(__file__).resolve().parents[2];out=Path(__file__).resolve().parent
sys.stdout.reconfigure(encoding='utf-8')
summary=json.loads((out/'comparison-summary.json').read_text(encoding='utf-8'))
with (out/'comparison.csv').open(encoding='utf-8',newline='') as f:records=list(csv.DictReader(f))
paths=summary['expected_but_not_real_delta']+[r['file'] for r in records if r['comparison']=='REAL_CONTENT']
result=[]
for p in sorted(paths):
    r=next(x for x in records if x['file']==p)
    old=subprocess.check_output(['git','show',summary['historical_snapshot']+':'+p],cwd=root)
    current=(root/p).read_bytes();sha=lambda v:hashlib.sha256(v).hexdigest()
    result.append(dict(file=p,latest_sha_column=r['latest_sha_column'],recorded_sha=r['historical_sha256'],current_sha=sha(current),git_baseline_sha=sha(old),current_equals_git_baseline_bytes=current==old,current_equals_git_baseline_lf=current.replace(b'\r\n',b'\n')==old.replace(b'\r\n',b'\n'),current_crlf_sequences=current.count(b'\r\n'),current_lf=current.count(b'\n')))
(out/'expected-delta-provenance.json').write_text(json.dumps(result,indent=2)+'\n',encoding='utf-8')
print('Expected-list provenance:')
for r in result:print(r['file'],r['latest_sha_column'],'exact_old_git='+str(r['current_equals_git_baseline_bytes']),'same_content='+str(r['current_equals_git_baseline_lf']),'CRLF='+str(r['current_crlf_sequences']))
