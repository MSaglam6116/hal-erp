"""Generate Stage 12 documentation/ledgers from prior review records only.
No application imports, execution, source reads, database or network operations.
"""
from pathlib import Path
from collections import Counter
import csv,json,re,posixpath,hashlib,sys
sys.dont_write_bytecode=True
from annotations import ROWS,BATCHES,EXTRA_BATCH_SITES,MODULE_OVERRIDES
from register_annotations import QUESTION_CATEGORIES,QUESTION_STATUS,TOPICS,RISK_STATUS
root=Path(__file__).resolve().parents[2];out=Path(__file__).resolve().parent
def read_json(name):return json.loads((out/name).read_text(encoding='utf-8'))
def read_csv(path):
    with path.open(encoding='utf-8-sig',newline='') as f:return list(csv.DictReader(f))
def write_csv(name,rows):
    assert rows
    with (out/name).open('w',encoding='utf-8',newline='') as f:
        w=csv.DictWriter(f,fieldnames=list(rows[0]));w.writeheader();w.writerows(rows)
def write_md(name,text):(out/name).write_text(text.rstrip()+'\n',encoding='utf-8')
def cell(value):return str(value).replace('|','\\|').replace('\n','<br>')
def table(headers,rows):return '\n'.join(['| '+' | '.join(headers)+' |','| '+' | '.join(['---']*len(headers))+' |']+['| '+' | '.join(cell(v) for v in row)+' |' for row in rows])
def ref(stage,line):return f'[Stage {stage}:{line}](../review-stage-{stage}/README.md#L{line})'
def label(r):return f"Stage {r['stage']} {r['original_id']}"
reports=read_json('extracted-reports.json');original=[r for s in reports for r in s['findings']]
assert len(original)==69 and len({(r['stage'],r['original_id']) for r in original})==69
annotations={(a[0],a[1]):a for a in ROWS};assert len(annotations)==len(ROWS)==69
assert set(annotations)=={(r['stage'],r['original_id']) for r in original}
coverage=read_csv(root/'docs/review-stage-11/coverage-checklist.csv')
initial=read_csv(root/'docs/review-stage-0/coverage-checklist.csv')
pathkey=next(k for k in coverage[0] if k in ('path','file','file_path'))
initialkey=next(k for k in initial[0] if k in ('path','file','file_path'))
paths={r[pathkey] for r in coverage};initialpaths={r[initialkey] for r in initial}
assert len(coverage)==len(paths)==len(initial)==len(initialpaths)==1107 and paths==initialpaths
assert all(r['cumulative_state']!='NOT_REVIEWED' for r in coverage)
def doc_file_footprint(f):
    found=set()
    for target in re.findall(r'\]\(([^)]+)\)',f['source_text']):
        target=target.split('#')[0].split(':')[0] # Prior docs use relative links with #Ln.
        if target.startswith(('http','mailto')):continue
        normalized=posixpath.normpath(posixpath.join(posixpath.dirname(f['report_file']),target))
        if normalized in paths or normalized.startswith('docs/'):found.add(normalized)
    # Resolve abbreviated filenames exclusively against the authoritative inventory.
    for filename in re.findall(r'\b([A-Za-z][A-Za-z0-9_.-]*\.(?:java|tsx|ts|sql|ps1|md))\b',f['source_text']):
        matches=[p for p in paths if p.rsplit('/',1)[-1]==filename]
        if len(matches)==1:found.update(matches)
    return sorted(found)
def batch_key(stage,oid):return f'{stage}:{oid}' if stage in (1,2) else oid
assignments={}
for bid,wave,title,ids,migration,risk,deps,purpose in BATCHES:
    for id in ids:
        assert id not in assignments,id
        assignments[id]=bid
assert len(assignments)==69
wrong={'2:C1','S3-C2','S4-C3','S4-C4','S5-C1','S5-C2','S6-C3','S6-C4','S7-C2','S8-C6','S10-C5'}
stock={'S4-C4':'WRONG_DOCUMENT','S5-C1':'WRONG_DOCUMENT','S10-C3':'POTENTIAL_REPLAY_NEW_BATCH'}
customer={'S5-C1':'WRONG_DOCUMENT','S6-C3':'WRONG_PARTY','S10-C3':'POTENTIAL_REPLAY_NEW_BATCH'}
producer={'S4-C1':'OMITTED_ELIGIBILITY','S5-C4':'STALE_PAYABLE','S6-C3':'WRONG_PARTY','S8-C6':'INDIRECT_WRONG_PRODUCER','S10-C3':'POTENTIAL_REPLAY_NEW_BATCH'}
treasury={'S6-C3':'WRONG_PARTY_LINK','S6-C4':'WRONG_ACCOUNT_OR_DOCUMENT'}
reportonly={'1:C2','2:C2','2:C6','S3-C3','S4-C6','S6-C1','S6-C2','S6-C5','S6-C7','S7-C6','S8-C7','S8-C8','S9-C6','S10-C6','S10-C7','S10-C8'}
blocked={'S4-C2','S7-C1','S11-C2'}
provenance={'1:C3','S3-C1','S7-C4','S8-C2','S10-C9'}
findings=[]
for f in original:
    stage,oid,modules,classification,migration,data,rootcause,consequence,fix,test=annotations[(f['stage'],f['original_id'])]
    bk=batch_key(stage,oid)
    findings.append(dict(key=f['key'],original_id=oid,stage=stage,original_severity=f['severity'],final_severity=f['severity'],severity_change='NONE',title=f['title'],affected_modules=modules,classification=classification,root_cause=rootcause,consequence=consequence,correction_summary=fix,schema_migration_required={'Y':'YES','C':'CONDITIONAL','N':'NO'}[migration],historical_data_reconciliation={'D':'DEFINITE_IF_AFFECTED_ROWS_EXIST','P':'POTENTIAL','N':'NO_DATA_REPAIR'}[data],primary_batch=assignments[bk],source_report=f['report_file'],source_line=f['report_line'],reported_file_paths=';'.join(doc_file_footprint(f)),inventory_quantity_effect=stock.get(bk,'INDIRECT_DRAFT_INPUT' if bk in {'S3-C2','S4-C3','S5-C2'} else 'NONE_DIRECT'),customer_receivable_effect=customer.get(bk,'NONE_DIRECT'),producer_payable_effect=producer.get(bk,'NONE_DIRECT'),treasury_effect=treasury.get(bk,'NONE_DIRECT'),duplicate_posting_effect='EXTERNAL_DOCUMENT_SEND_PATH' if bk=='S9-C2' else 'POTENTIAL_NEW_IMPORT_BATCH' if bk=='S10-C3' else 'NO_CONFIRMED_DUPLICATE_LOCAL_POSTING',omitted_posting_effect='PRODUCER_SETTLEMENT_ELIGIBILITY' if bk=='S4-C1' else 'NONE_DIRECT',report_or_display_only='YES' if bk in reportonly else 'NO_OR_WORKFLOW',blocked_recovery='YES_SAFE_TRANSACTION_FAILURE' if bk in {'S4-C2','S7-C1'} else 'YES_FALSE_FAILURE_REPORT' if bk=='S11-C2' else 'NO',wrong_document_mutation='YES' if bk in wrong else 'LEGAL_DOCUMENT_BINDING' if bk=='S9-C3' else 'NO',audit_provenance_effect='YES' if bk in provenance else 'NO_PRIMARY',regression_scenario=test,original_finding_record=f['source_text']))
for f in findings:
    f['readiness_areas']=f['affected_modules']
    default={3:'consignment',4:'inventory',7:'settlement',8:'hks',9:'einvoice'}
    f['affected_modules']=MODULE_OVERRIDES.get(batch_key(f['stage'],f['original_id']),default.get(f['stage'],''))
    assert f['affected_modules'],f['key']
    if f['original_id']=='S11-C1':
        for field in ('inventory_quantity_effect','customer_receivable_effect','producer_payable_effect','treasury_effect'):
            f[field]='RECOVERY_TARGET_REPLACED_NOT_LEDGER_POSTING'
        f['blocked_recovery']='YES_RESTORE_FAILURE_WITH_SAFETY_BACKUP'
write_csv('final-findings.csv',findings)
bykey={r['key']:r for r in findings}
bybatchkey={batch_key(r['stage'],r['original_id']):r for r in findings}
risks=[]
for r in read_json('extracted-risks.json'):
    status,links,note=RISK_STATUS.get(r['key'],('OPEN','','Retain original scope/severity; no later documented resolution sufficient to close this record.'))
    risks.append({**r,'final_severity':r['original_severity'],'status':status,'active':str(status!='SUPERSEDED_SPLIT').lower(),'linked_records':links,'reconciliation_note':note})
assert len(risks)==len({r['key'] for r in risks})==54
write_csv('final-risks.csv',risks)
categories={'B':'BUSINESS_PRODUCT','L':'LEGAL_REGULATORY','E':'PROVIDER_EXTERNAL','R':'RUNTIME_DEPLOYMENT'}
questions=[]
for q in read_json('extracted-questions.json'):
    cat=QUESTION_CATEGORIES[q['stage']].split()[int(q['key'].split('-Q')[1])-1]
    status,note=QUESTION_STATUS.get(q['key'],('OPEN','No later report establishes a final approved policy or external/deployment answer.'))
    questions.append({**q,'primary_category':categories[cat],'status':status,'topic':TOPICS.get(q['key'],q['key']),'reconciliation_note':note,'id_origin':'Stage12 traceability key; original numbered/bulleted item preserved'})
assert len(questions)==len({r['key'] for r in questions})==103
write_csv('final-questions.csv',questions)
batches=[]
for bid,wave,title,ids,migration,risk,deps,purpose in BATCHES:
    fs=[bybatchkey[id] for id in ids]
    fileset={p for f in fs for p in f['reported_file_paths'].split(';') if p}
    extra,basis=EXTRA_BATCH_SITES.get(bid,([],''))
    assert all(p in paths for p in extra)
    files=sorted(fileset|set(extra))
    assert files,(bid,ids)
    batches.append(dict(batch_id=bid,wave=wave,title=title,finding_keys=';'.join(f['key'] for f in fs),original_finding_ids=';'.join(ids),expected_modules=';'.join(sorted({m for f in fs for m in f['affected_modules'].split(';')})),expected_existing_files=';'.join(files),additional_contract_basis=basis,purpose=purpose,migration=migration,expected_implementation_risk=risk,prerequisites=';'.join(deps),regression_scope=' | '.join(f['regression_scenario'] for f in fs),authorization='PROPOSED_ONLY; separate implementation authorization required'))
for b in batches:
    for dep in b['prerequisites'].split(';'):
        if dep:assert next(x for x in batches if x['batch_id']==dep)['wave']<=b['wave']
write_csv('remediation-batches.csv',batches)
def counts(values):
    counter=Counter(values)
    return {s:counter[s] for s in ['Critical','High','Medium','Low','UNSPECIFIED']}
confirmed_counts=counts(r['original_severity'] for r in findings);confirmed_counts.pop('UNSPECIFIED')
assert confirmed_counts=={'Critical':0,'High':1,'Medium':33,'Low':35}
original_risks=counts(r['original_severity'] for r in risks)
active_risks=counts(r['final_severity'] for r in risks if r['active']=='true')
baseline=read_json('prior-document-hashes.json')
changed=[p for p,digest in baseline.items() if not (root/p).is_file() or hashlib.sha256((root/p).read_bytes()).hexdigest()!=digest]
assert not changed,changed
metrics=dict(snapshot='4c356e43d14e35093554b36e650d165703e24445',branch='develop',static_coverage=dict(authority='docs/review-stage-11/FINAL_COVERAGE.md and metrics.json',original_unique_paths=1107,reviewed=1107,not_reviewed=0,new_stage12_credit=0,application_source_files_consulted=0),confirmed_findings=dict(total=len(findings),unique_roots=len(findings),by_severity=confirmed_counts,by_stage=dict(sorted(Counter(r['stage'] for r in findings).items())),severity_changes=0),risks=dict(original_records=len(risks),remaining_records=sum(r['active']=='true' for r in risks),original_by_severity=original_risks,remaining_by_severity=active_risks,superseded_records=[r['key'] for r in risks if r['active']=='false'],note='UNSPECIFIED preserves the six unrated Stage 1 risks; recurring risk sites remain separately traceable.'),questions=dict(original_traceable_records=len(questions),remaining_records=sum(r['status'] in ('OPEN','PARTIALLY_RESOLVED') for r in questions),by_primary_category=dict(sorted(Counter(r['primary_category'] for r in questions).items())),partially_resolved=[r['key'] for r in questions if r['status']=='PARTIALLY_RESOLVED'],note='Counts original compound source items, not independent deduplicated legal/business topics; repeated topics cross-linked.'),remediation=dict(waves=len({b['wave'] for b in batches}),implementation_batches=len(batches),mandatory_migration_findings=sum(r['schema_migration_required']=='YES' for r in findings),conditional_migration_findings=sum(r['schema_migration_required']=='CONDITIONAL' for r in findings),schema_candidate_findings=sum(r['schema_migration_required']!='NO' for r in findings),historical_data_by_classification=dict(sorted(Counter(r['historical_data_reconciliation'] for r in findings).items())),historical_reconciliation_candidates=sum(r['historical_data_reconciliation']!='NO_DATA_REPAIR' for r in findings)),regression=dict(original_recommendation_rows=len(read_json('extracted-test-recommendations.json')),high_medium_findings_with_primary_scenario=sum(r['original_severity'] in ('High','Medium') and bool(r['regression_scenario']) for r in findings),test_implementation=False,test_execution=False),reconciliation=dict(every_confirmed_heading_preserved_exactly_once=True,every_risk_accounted=True,every_question_accounted=True,stage0_and_stage11_path_sets_identical=True,prior_documents_unchanged=True,prior_document_files_hashed=len(baseline),missing_findings=[],duplicates=[],differences=['Stages 1 and 2 use C1 etc; original IDs retained and keys stage-qualified.','Stage 1 six risks have no original severity; classified UNSPECIFIED, not silently Low.','S5-R4 is superseded/split into S9-C2, S9-R2 and cancellation policy questions.','Stage 11 seven questions are clauses in one paragraph; Stage 12 keys are synthetic.','149 original test-table rows preserved as provenance; Scope table header excluded.']),execution=dict(application_changes=False,prior_stage_changes=False,migrations_added=False,tests_or_builds=False,application_start=False,database_or_provider_calls=False,deployed_environment_read=False,git_commit_merge_push=False))
(out/'metrics.json').write_text(json.dumps(metrics,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
write_csv('test-recommendation-provenance.csv',read_json('extracted-test-recommendations.json'))

body=['# Final confirmed finding ledger','',f'**69 unique confirmed roots: Critical 0 / High 1 / Medium 33 / Low 35.** All remain open; original severities are unchanged. Stage 1 and 2 reused C IDs, so stage-qualified keys identify rows without renaming original IDs. Follow-up evidence is linked in [ROOT_CAUSE_MAP.md](ROOT_CAUSE_MAP.md).','', 'Every heading below reproduces its original finding record, including exact sites, evidence, scenario and correction. Editorial synthesis/schema/data/batch fields precede that record. Application links are historical snapshot evidence, not new Stage 12 coverage. Machine-readable equivalent: [final-findings.csv](final-findings.csv).','']
for stage in range(1,12):
    body += [f'## Stage {stage}','']
    for f in [x for x in findings if x['stage']==stage]:
        body += [f"### {f['original_id']} — {f['original_severity']}: {f['title']}",'',f"Original evidence: {ref(stage,f['source_line'])}. **Root:** {f['root_cause']}",'',f"**Consequence:** {f['consequence']}",'',f"**Minimal correction:** {f['correction_summary']}",'',f"Modules: {f['affected_modules']}. Classification: {f['classification']}. Migration: **{f['schema_migration_required']}**. Historical data: **{f['historical_data_reconciliation']}**. Primary batch: **{f['primary_batch']}**.",'',f['original_finding_record'].split('\n',1)[1].strip(),'']
write_md('FINAL_FINDINGS.md','\n'.join(body))

body=['# Risk and policy-question reconciliation','', '**54 original risk records; 53 remaining.** Remaining: Medium15 / Low32 / UNSPECIFIED6; Critical0 / High0. Only S5-R4 is superseded/split. An unrated foundation risk is not implicitly Low. A later reviewed caller does not automatically close a different service-entrypoint risk.','', '## Risk accounting','',table(['Original record','Original severity','Final status','Evidence / reconciliation'],[(label(r),r['original_severity'],r['status'],ref(r['stage'],r['source_line'])+' '+r['reconciliation_note']) for r in risks]),'', '## Original risk evidence','']
for r in risks:
    body += [f"### {label(r)}",'',r['source_text'],'',f"Status: {r['status']}; links: {r['linked_records'] or 'original stage recommendation'}. {r['reconciliation_note']}",'']
body+=['## Question accounting','',f"**103 original traceable question items**, all open or partially resolved. Primary categories: {dict(Counter(q['primary_category'] for q in questions))}. These are compound numbered/bulleted source items, with seven Stage 11 paragraph clauses; they are not 103 independent policy roots. The CSV preserves full text, source line and links repeated topics without deleting history. Stage 12 Q keys were added for traceability only.",'']
for q in questions:
    body += [f"### {q['key']} — {q['primary_category']}",'',q['text'],'',f"{ref(q['stage'],q['source_line'])}; original item {q['original_item']}; topic `{q['topic']}`; status **{q['status']}**. {q['reconciliation_note']}",'']
write_md('RISKS_AND_QUESTIONS.md','\n'.join(body))

batchtext=['## Practical implementation batches','', 'Each confirmed finding is assigned to exactly one primary batch below. This is a proposed scope, not authorization. Expected files come from original finding links/abbreviations resolved against the review inventory; comparison sites may need inspection/tests without edits. No new application file was scanned to derive these paths. Keep unrelated roots distinct even when their fixes share a batch.','']
for b in batches:
    batchtext += [f"### {b['batch_id']} — W{b['wave']}: {b['title']}",'',f"Findings: **{b['original_finding_ids']}**. Migration: {b['migration']}. Implementation risk: {b['expected_implementation_risk']}. Prerequisites: {b['prerequisites'] or 'none beyond agreed contract and safety conditions'}. Purpose: {b['purpose']}",'', 'Expected existing report-linked sites:','']
    batchtext += [f'- [{p}](../../{p})' for p in b['expected_existing_files'].split(';')]
    batchtext += ['',f"Regression scope: {b['regression_scope']}",'']
    if b['additional_contract_basis']:batchtext += [f"Additional reported contract basis: {b['additional_contract_basis']}",'']
write_md('BATCH_DETAILS.md','\n'.join(batchtext))

matrix=table(['Finding','Stock quantity','Customer balance','Producer balance','Treasury','Duplicate / omitted','Report/display only','Recovery blocked','Wrong document','Audit/provenance'],[(label(f),f['inventory_quantity_effect'],f['customer_receivable_effect'],f['producer_payable_effect'],f['treasury_effect'],f['duplicate_posting_effect']+' / '+f['omitted_posting_effect'],f['report_or_display_only'],f['blocked_recovery'],f['wrong_document_mutation'],f['audit_provenance_effect']) for f in findings])
write_md('INTEGRITY_MATRIX.md','# Financial, stock and document impact matrix\n\nThis matrix answers impact per confirmed root, including non-financial/UI roots. NONE_DIRECT means the root does not itself prove a wrong HAL ledger amount; it is not a claim that no downstream misuse is possible. Draft-input and wrong-document effects preserve ordinary ledger arithmetic but can encode the wrong operator intent. External legal-document send/binding is not a duplicate customer/producer financial posting.\n\n'+matrix+'\n\nS4-C2 and S7-C1 fail safely with full rollback; they block compensation rather than partially changing ledgers. S11-C2 is a false recovery-failure report after valid data restoration. S6-C1 and S10-C8 are different reporting roots and require recomputation, not ledger repair. S10-C3 permits an operator-induced new-batch replay, not a proven same-batch duplicate. S9-C2 is a confirmed duplicate-send source path, not proof the provider accepts duplicates.\n')

areas=['tenant/security','master data','receiving','inventory','sales','financial/treasury','settlement','HKS','e-invoice','onboarding/import','reporting/dashboard','audit','operational UI','runtime/Electron','backup/recovery']
rows=[]
for area in areas:
    fs=[r for r in findings if area in r['readiness_areas'].split(';')]
    c=Counter(f['original_severity'] for f in fs)
    external={'HKS':'Official rates, unit/correction/cancellation/idempotency contracts unresolved.','e-invoice':'Legal identity/numbering/cancel and Izibiz protocol/correlation guarantees unresolved.','settlement':'Producer rounding/charge allocation and legal deductions unresolved.','runtime/Electron':'Deployment config and packaged trust/signing policy unverified.','backup/recovery':'Off-host/retention/ACL/encryption and restore objectives unverified.'}.get(area,'Business contracts/deployment questions remain where linked; no independent external certification claimed.')
    rows.append((area,'COMPLETE',f"{len(fs)} (High {c['High']}, Medium {c['Medium']}, Low {c['Low']})",'; '.join(label(f) for f in fs) or 'none in this category','NOT VALIDATED IN THIS REVIEW',external))
write_md('READINESS_MATRIX.md','# Factual readiness view\n\nStatic review completion is **1107/1107** at the recorded snapshot. COMPLETE describes source-review coverage, not release validation. Findings may appear in more than one affected area; row counts must not be summed into the 69-root total. Runtime status means this review did not execute checks, not that the repository has no tests. Zero new runtime/Electron confirmed defects does not close S11-R1 or deployment questions.\n\n'+table(['Area','Static coverage','Confirmed open defects','Original IDs','Runtime validation','External/legal/deployment status'],rows)+'\n\nA production release decision still requires authorized implementation and ledger-safe deployment of selected corrections, closed or explicitly accepted risks/policies, PostgreSQL transaction/concurrency/migration validation, fixture-only provider/security validation, packaged Electron and disposable restore checks, and authoritative external/legal requirements. No overall production-ready verdict is inferred from static coverage. Default-off integrations mitigate reachability but remain disabled until the specific release gates in REMEDIATION_PLAN.md are met.\n')

print(json.dumps(metrics,ensure_ascii=False,indent=2))
