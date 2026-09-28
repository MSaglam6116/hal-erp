"""Stage 12 documentation reader/extractor. Never reads or imports application code."""
from pathlib import Path
import re, json, sys, hashlib
root=Path(__file__).resolve().parents[2]
out=Path(__file__).resolve().parent
sys.stdout.reconfigure(encoding='utf-8')
def sections(text):
    matches=list(re.finditer(r'^## (.+)$',text,re.M))
    return [(m.group(1), text[m.start():matches[i+1].start() if i+1<len(matches) else len(text)],text[:m.start()].count('\n')+1) for i,m in enumerate(matches)]
def findings(stage,text):
    result=[]
    for heading,block,start in sections(text):
        if 'Confirmed defects' not in heading:continue
        matches=list(re.finditer(r'^### ((?:S\d+-)?C\d+)\s+[—–-]\s+(Critical|High|Medium|Low):\s*(.+)$',block,re.M))
        for i,m in enumerate(matches):
            part=block[m.start():matches[i+1].start() if i+1<len(matches) else len(block)].strip()
            result.append(dict(stage=stage,original_id=m.group(1),key=f'Stage{stage}:{m.group(1)}',severity=m.group(2),title=m.group(3),report_file=f'docs/review-stage-{stage}/README.md',report_line=start+block[:m.start()].count('\n'),source_text=part))
    return result
data=[]
for stage in range(1,12):
    path=root/f'docs/review-stage-{stage}/README.md'
    text=path.read_text(encoding='utf-8-sig')
    data.append(dict(stage=stage,path=str(path.relative_to(root)).replace('\\','/'),sha256=hashlib.sha256(path.read_bytes()).hexdigest(),findings=findings(stage,text),sections=[dict(heading=h,line=n,text=b) for h,b,n in sections(text)]))
if '--extract' in sys.argv:
    (out/'extracted-reports.json').write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    manifest={str(p.relative_to(root)).replace('\\','/'):hashlib.sha256(p.read_bytes()).hexdigest() for stage in range(12) for p in (root/f'docs/review-stage-{stage}').rglob('*') if p.is_file()}
    (out/'prior-document-hashes.json').write_text(json.dumps(manifest,indent=2)+'\n',encoding='utf-8')
    from collections import Counter
    print('Confirmed',len([f for s in data for f in s['findings']]),Counter(f['severity'] for s in data for f in s['findings']))
    for s in data: print('Stage',s['stage'],'findings',len(s['findings']))
    raise SystemExit(0)
stage=int(sys.argv[1]);kind=sys.argv[2] if len(sys.argv)>2 else 'all';selected=next(s for s in data if s['stage']==stage)
if kind=='findings':
    for f in selected['findings']: print(f"\n{f['report_file']}:{f['report_line']}\n{f['source_text']}")
elif kind=='headings':
    for section in selected['sections']: print(section['line'],section['heading'])
elif kind=='range':
    lo,hi=map(int,sys.argv[3].split(':'))
    lines=(root/selected['path']).read_text(encoding='utf-8-sig').splitlines()
    assert 1<=lo<=hi<=len(lines)
    for n in range(lo,hi+1):print(f'{n}: {lines[n-1]}')
else:
    wanted={'risks':'risk','questions':'question','tests':'Regression','followup':'follow-up','protections':'protections'}
    for section in selected['sections']:
        if kind=='all' or wanted.get(kind,kind).lower() in section['heading'].lower():
            print(f"\n{selected['path']}:{section['line']}\n{section['text']}")
