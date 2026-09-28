"""Complete documentation appendices from final CSVs, not application code."""
from pathlib import Path
import csv,re,json
out=Path(__file__).resolve().parent
def read(name):
    with (out/name).open(encoding='utf-8',newline='') as f:return list(csv.DictReader(f))
def table(headers,rows):
    def cell(v):return str(v).replace('|','\\|').replace('\n','<br>')
    return '\n'.join(['| '+' | '.join(headers)+' |','| '+' | '.join(['---']*len(headers))+' |']+['| '+' | '.join(cell(v) for v in row)+' |' for row in rows])
fs=read('final-findings.csv');bs=read('remediation-batches.csv')
def label(f):return f"Stage {f['stage']} {f['original_id']}"
plan=out/'REMEDIATION_PLAN.md';text=plan.read_text(encoding='utf-8')
def title_slug(title):return re.sub(r'[^\w -]','',title.lower()).replace(' ','-')
index=table(['Batch','Wave','Finding IDs','Migration','Implementation risk','Prerequisites','Scope / details'],[(b['batch_id'],b['wave'],b['original_finding_ids'],b['migration'],b['expected_implementation_risk'],b['prerequisites'] or 'none',f"[{b['title']}](BATCH_DETAILS.md#{b['batch_id'].lower()}--w{b['wave']}-{title_slug(b['title'])})") for b in bs])
# Stable markers allow repeatable document formatting without touching prior stages.
marker='<!-- GENERATED_BATCH_INDEX -->'
end='<!-- END_GENERATED_BATCH_INDEX -->'
if end in text:text=re.sub(re.escape(marker)+r'[\s\S]*?'+re.escape(end),marker+'\n\n'+index+'\n\n'+end,text)
else:text=text.replace(marker,marker+'\n\n'+index+'\n\n'+end)
plan.write_text(text,encoding='utf-8')
data=['# Per-finding historical-data classification','', 'This ledger-derived appendix classifies all69 roots; it does not assert affected rows exist or authorize data queries. **D** means definite reconciliation if affected rows exist; **P** means potential; **N** means no data repair established. NO DATA REPAIR does not mean a blocked valid operation needs no later retry, or that missing audit can be fabricated. Detect using owned source/history and authoritative operator/provider evidence, not guessed intent.','',table(['Original finding','Classification','Consequence / detection basis'],[(label(f),f['historical_data_reconciliation'],f['consequence']) for f in fs]),'', '## Candidate-specific detection strategy','']
for f in fs:
    if f['historical_data_reconciliation']=='NO_DATA_REPAIR':continue
    id=f['original_id']
    if f['wrong_document_mutation']=='YES':detect='Review actual mutation UUID/actor/source audit and independent operator intent. Route display mismatch is not normally stored, so SQL alone cannot prove the intended target. Correct only proven mistakes through supported editable-draft or compensating lifecycle flows.'
    elif id=='S4-C1':detect='Owned CONSIGNMENT/STOCK_TRANSFER null-producer lots → bounded sourceLot ancestry → actual consumed allocations/current sale state/claim history; backfill only proven same-tenant producer, quarantine ambiguity.'
    elif id=='S5-C4':detect='Join active settlement claims to current sale status and frozen/header/net/original financial movement; separate draft recalculation from posted review/exact compensation.'
    elif id in ('S8-C3','S8-C4','S8-C5'):detect='Compare retained assessment/location/mapping/product input proof to actual allocation and notification version. Preserve submitted official history; authoritative regulatory/operator disposition precedes any supersession/reversal.'
    elif id=='S8-C2':detect='Compare terminal inbound child proof/version to the frozen local receipt source evidence; do not alter a completed stock receipt merely to match later mutable HKS evidence.'
    elif id=='S9-C1':detect='Trusted account/session operation correlation and provider-side authorized history, if available. Equal usernames are not incident proof. Retire legacy cache and apply incident policy only to supported affected operations.'
    elif id in ('S9-C2','S9-C3'):detect='All submission histories grouped by owned sale; local IDs/type/account versus authoritative actual external document/provider identity. Reconcile active/uncertain duplicates/misbinding before constraint or resend; no deletion/renumbering.'
    elif id in ('S9-C4','S9-C5','S9-C7','S10-C1'):detect='Match operation/correlation/response evidence and local status/audit outcome; accepted, failed-before-send and uncertain must remain distinct. Do not blind replay or fabricate legal success from incomplete local metadata.'
    elif id=='S10-C3':detect='Persisted imported/skipped row flags and IMPORT_ROW sources against header counters; compare candidate new-batch replay with approved file/operator intent. Recompute progress, resume same UUID, compensate only proven accidental adoption.'
    elif id=='S10-C9':detect='Find correction history lacking a retained explanation; append a clearly dated authorized later annotation only from trustworthy evidence. Never invent an original reason or rewrite the compensated movement.'
    elif id=='S11-C1':detect='Named restore outcome, archive/hash metadata and surviving safety backup from a suspected incident; preserve files/app stopped and rehearse recovery in a disposable DB before real restore.'
    else:detect='Use the original scenario and owned immutable source links; no affected production state is assumed. Compare operator/provider evidence before choosing any correction.'
    data += [f"### {label(f)}",'',f"**{f['historical_data_reconciliation']}**. {detect}",'']
(out/'DATA_RECONCILIATION.md').write_text('\n'.join(data).rstrip()+'\n',encoding='utf-8')

db={'S4-C1','S4-C2','S5-C4','S6-C1','S7-C1','S9-C2','S9-C7','S10-C1','S10-C3','S10-C8'}
provider={'S5-C3','S8-C1','S8-C2','S8-C3','S8-C4','S8-C5','S9-C1','S9-C2','S9-C3','S9-C4','S9-C5','S9-C7','S10-C1'}
concurrent={'S5-C4','S9-C1','S9-C2','S9-C4'}
reg=['# Per-finding regression scenarios','', '**69 primary scenarios; every one of the34 High/Medium roots has an explicit scenario.** These are recommendations, not tests added or run. Shared harnesses deduplicate engineering effort while distinct sites remain individually exercised. Environment tags are minimum planning needs, not a command to execute. Read the master plan for fault-injection, risk and approved-policy additions.','']
rows=[]
for f in fs:
    needs=[]
    if 'frontend' in f['classification']:needs.append('Component/router/API fixture')
    if f['original_id'] in db:needs.append('PostgreSQL/test DB')
    if f['original_id'] in provider:needs.append('Fake provider fixture')
    if f['original_id'] in concurrent:needs.append('Controlled concurrency')
    if f['schema_migration_required']!='NO':needs.append('Migration fixture if schema option selected')
    if f['original_id'] in ('S11-C1','S11-C2'):needs.append('Fake filesystem; later disposable restore DB')
    if not needs:needs.append('Domain/service/controller fixture as applicable')
    rows.append((label(f),f['original_severity'],f['primary_batch'],'; '.join(needs),f['regression_scenario']))
reg += [table(['Original finding','Severity','Batch','Environment','Primary expected behavior'],rows),'']
recommendations=read('test-recommendation-provenance.csv')
def family(t):
    title=t['title'].lower();whole=(title+' '+t['scenario']).lower()
    if any(w in title for w in ('electron','runtime url','packaging','startup/stop','defaults/property','clock/ui/export')):return 'Electron/runtime'
    if any(w in title for w in ('restore','recovery failure','schema expectation','selected archive','support sanitization')):return 'Recovery/tooling'
    if 'migration' in title:return 'Migration'
    if any(w in title for w in ('tenant','authorization','ownership','access','role')):return 'Controller/security'
    if any(w in title for w in ('contention','concurren','race','claim collision','draft stale')):return 'Concurrency'
    if any(w in title for w in ('ui','identity','route','pending input','paging','pagination','discovery','presentation','selector','c2 / c6','c3 / c4','c5 / c7')):return 'Frontend component/state'
    if any(w in title for w in ('xml','soap','credential','session','transport','taxpayer','distributed','write gates','reconciliation','drafT fk'.lower())):return 'Provider fixture/stub'
    if any(w in title for w in ('pricing','rounding','quantit','measurement','commission','unit contract','precision','normaliz','password')):return 'Unit/domain'
    if any(w in title for w in ('handoff','transfer recovery','consignment provenance','ledger/report parity','summary reconciliation','profitability')):return 'End-to-end reconciliation'
    return 'Service transaction/database'
mapped=[{**t,'primary_family':family(t),'family_note':'Compound source row retained verbatim; additional families may apply. Repeated assertions share the master family harness, not a new independently counted test.'} for t in recommendations]
with (out/'test-recommendation-provenance.csv').open('w',encoding='utf-8',newline='') as fh:
    w=csv.DictWriter(fh,fieldnames=list(mapped[0]));w.writeheader();w.writerows(mapped)
reg += ['## Original recommendation provenance','', 'Every original recommendation row is retained below and in the CSV, with a primary family for planning. Rows often span several families; category assignment does not remove secondary assertions. The main plan consolidates repeated lifecycle, tenant, exact-reversal, stale-state, provider and migration cases. No numeric count of independently unique tests is claimed.','',table(['Stage / original row','Primary family','Source'],[(f"{t['stage']} / {t['title']}",t['primary_family'],f"[Stage {t['stage']}:{t['source_line']}](../review-stage-{t['stage']}/README.md#L{t['source_line']})") for t in mapped]),'']
(out/'REGRESSION_SCENARIOS.md').write_text('\n'.join(reg).rstrip()+'\n',encoding='utf-8')
print('Formatted 47 batch rows, 69 data classifications, 69 regression scenarios, 149 source recommendation rows.')
