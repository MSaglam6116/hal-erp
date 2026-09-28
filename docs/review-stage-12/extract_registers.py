"""Extract original risk/question/test records from stage reports. Documentation only."""
from pathlib import Path
import json,re
out=Path(__file__).resolve().parent
reports=json.loads((out/'extracted-reports.json').read_text(encoding='utf-8'))
risks=[];questions=[];tests=[]
for report in reports:
    stage=report['stage']
    for s in report['sections']:
        lines=s['text'].splitlines();heading=s['heading'].lower()
        if 'high-confidence risks' in heading:
            for offset,line in enumerate(lines):
                match=re.search(r'(?<![\w-])((?:S\d+-)?R\d+)\s*(?:/\s*(Medium|Low))?',line)
                if not match or not (line.startswith('|') or line.startswith('- **') or line.startswith('**')):continue
                rid=match.group(1);severity=match.group(2) or 'UNSPECIFIED'
                if line.startswith('|'):
                    parts=line.strip('|').split('|')
                    title=parts[0].replace('**','').strip()
                    evidence=parts[1].strip();verification=' | '.join(parts[2:]).strip()
                else:
                    title=line.split('**',2)[1];evidence=line.split('**',2)[2].strip();verification='See complete source risk paragraph and linked stage regression plan.'
                risks.append(dict(key=f'Stage{stage}:{rid}',stage=stage,original_id=rid,original_severity=severity,title=title,evidence=evidence,verification=verification,source_file=report['path'],source_line=s['line']+offset,source_text=line))
        if 'question' in heading:
            for offset,line in enumerate(lines):
                match=re.match(r'^(?:- |\d+\. )(.+)',line)
                if not match:continue
                value=match.group(1)
                if value.startswith('No live UI'):continue # Explicit verification limit, not a new policy question.
                index=1+sum(q['stage']==stage for q in questions)
                questions.append(dict(key=f'S{stage}-Q{index}',stage=stage,original_item=str(index),text=value,source_file=report['path'],source_line=s['line']+offset))
        if 'regression' in heading:
            for offset,line in enumerate(lines):
                if not line.startswith('|') or '---' in line:continue
                parts=[x.strip() for x in line.strip('|').split('|')]
                if len(parts)<2:continue
                if parts[0].lower() in ('area','workflow','test','scenario','target','finding / boundary','boundary','area / finding','scope'):continue
                tests.append(dict(stage=stage,title=parts[0],scenario=' | '.join(parts[1:]),source_file=report['path'],source_line=s['line']+offset,source_text=line))
    if stage==11:
        for s in report['sections']:
            for offset,line in enumerate(s['text'].splitlines()):
                if not line.startswith('Unresolved operational/product questions:'):continue
                items=line.split(':',1)[1].strip().split('; ')
                for index,item in enumerate(items,1):
                    questions.append(dict(key=f'S11-Q{index}',stage=11,original_item=f'paragraph clause {index}',text=item.replace('Source cannot determine actual deployed answers or provider/legal guarantees.','').strip(),source_file=report['path'],source_line=s['line']+offset))
for name,value in [('extracted-risks.json',risks),('extracted-questions.json',questions),('extracted-test-recommendations.json',tests)]:
    (out/name).write_text(json.dumps(value,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
from collections import Counter
print('Original risk records',len(risks),Counter(r['original_severity'] for r in risks))
print('Original question records',len(questions),Counter(q['stage'] for q in questions))
print('Original test recommendation rows',len(tests),Counter(t['stage'] for t in tests))
