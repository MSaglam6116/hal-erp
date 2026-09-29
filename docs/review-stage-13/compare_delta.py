"""Hash/inventory reconciliation only. Does not import/run application code."""
from pathlib import Path
from collections import Counter
import csv,json,hashlib,re,subprocess
root=Path(__file__).resolve().parents[2];out=Path(__file__).resolve().parent
def digest(data):return hashlib.sha256(data).hexdigest()
def norm(data):return data.replace(b'\r\n',b'\n')
def read_csv(path):
    with path.open(encoding='utf-8-sig',newline='') as f:return list(csv.DictReader(f))
def git(*args):return subprocess.check_output(['git',*args],cwd=root)
prior_review={}
if (out/'delta-files.csv').is_file():
    prior_review={r['file']:(r.get('current_sha256'),r.get('stage13_full_review','NOT_INSPECTED')) for r in read_csv(out/'delta-files.csv')}
coverage=read_csv(root/'docs/review-stage-11/coverage-checklist.csv')
historical={r['file'] for r in coverage};assert len(coverage)==len(historical)==1107
sha_columns=['sha256']+[f'stage_{i}_sha256' for i in range(2,12)]
records=[];unresolved=[]
for r in coverage:
    sha_column=next(k for k in reversed(sha_columns) if r.get(k))
    recorded=r[sha_column];path=root/r['file']
    if not path.is_file():current=b'';state='MISSING';sha=''
    else:
        current=path.read_bytes();sha=digest(current)
        if sha==recorded:state='EXACT'
        elif digest(norm(current))==recorded or digest(norm(current).replace(b'\n',b'\r\n'))==recorded:state='EOL_ONLY'
        else:state='REAL_CONTENT';unresolved.append(r['file'])
    reviewed=prior_review.get(r['file'],('', 'NOT_INSPECTED'))
    review_state=reviewed[1] if reviewed[0]==sha else 'NOT_INSPECTED'
    records.append(dict(file=r['file'],review_group=r['review_group'],latest_sha_column=sha_column,historical_sha256=recorded,current_sha256=sha,current_normalized_sha256=digest(norm(current)) if sha else '',comparison=state,comparison_evidence='Direct SHA / normalized current LF or CRLF variant matches recorded SHA' if state!='REAL_CONTENT' else 'Normalized current variants do not match latest ledger SHA',stage13_full_review=review_state,current_lines=len(current.splitlines()) if sha else 0))
# Fetch historical blobs only for mismatches not already proven to be line endings.
# Raw bytes never printed; this is comparison evidence, not source-review credit.
baseline='4c356e43d14e35093554b36e650d165703e24445'
unverified=[]
for p in unresolved:
    r=next(x for x in records if x['file']==p)
    try:old=git('show',baseline+':'+p)
    except subprocess.CalledProcessError:r['comparison_evidence']='Historical Git blob unavailable; normalized-current variants mismatch';unverified.append(p);continue
    variants={digest(old),digest(norm(old)),digest(norm(old).replace(b'\n',b'\r\n'))}
    if r['historical_sha256'] not in variants:unverified.append(p)
    if norm(old)==norm((root/p).read_bytes()):
        r['comparison']='EOL_ONLY';r['comparison_evidence']='Historical Git blob normalized bytes match; recorded SHA provenance checked separately'
    else:r['comparison_evidence']='Current normalized bytes differ from historical Git blob; recorded SHA matches historical LF/CRLF variant' if p not in unverified else 'Normalized historical Git differs; ledger SHA not a known pure EOL variant'
counts=Counter(r['comparison'] for r in records)
production_roots=['backend/src/main/java','backend/src/main/resources','desktop/src/main','desktop/src/preload','desktop/src/renderer']
# Exact application roots only: no tests, generated target/out/dist or review docs.
current_production={str(p.relative_to(root)).replace('\\','/') for prefix in production_roots for p in (root/prefix).rglob('*') if p.is_file()}
newpaths=sorted(current_production-historical)
tracked=set(git('ls-files','--',*production_roots).decode('utf-8').splitlines())
newrecords=[]
for p in newpaths:
    data=(root/p).read_bytes()
    sha=digest(data);reviewed=prior_review.get(p,('', 'NOT_INSPECTED'))
    newrecords.append(dict(file=p,review_group='NEW_PRODUCTION',latest_sha_column='',historical_sha256='',current_sha256=sha,current_normalized_sha256=digest(norm(data)),comparison='NEW_PRODUCTION',comparison_evidence='New path under explicitly enumerated application source roots',stage13_full_review=reviewed[1] if reviewed[0]==sha else 'NOT_INSPECTED',current_lines=len(data.splitlines()),tracked=str(p in tracked).lower()))
expected=[
'backend/src/main/java/com/halerp/backend/organization/application/BranchService.java',
'backend/src/main/java/com/halerp/backend/receiving/api/dto/CreateGoodsReceiptItemRequest.java',
'backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptService.java',
'backend/src/main/java/com/halerp/backend/receiving/domain/GoodsReceipt.java',
'backend/src/main/java/com/halerp/backend/inventory/application/InventoryMovementQueryService.java',
'backend/src/main/java/com/halerp/backend/inventory/domain/Lot.java',
'backend/src/main/java/com/halerp/backend/inventory/persistence/InventoryMovementRepository.java',
'backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java',
'backend/src/main/java/com/halerp/backend/audit/application/AuditService.java',
'desktop/src/renderer/features/dashboard/components/QuickActions.tsx',
'desktop/src/renderer/features/definitions/DefinitionsTabs.tsx',
'desktop/src/renderer/features/definitions/DefinitionsLandingPage.tsx',
'desktop/src/renderer/features/definitions/OrganizationStructurePages.tsx',
'desktop/src/renderer/features/definitions/types.ts',
'desktop/src/renderer/features/inventory/LotDetailPage.tsx',
'desktop/src/renderer/features/inventory/types.ts',
'desktop/src/renderer/features/products/catalog.ts',
'desktop/src/renderer/features/receiving/ReceivingListPage.tsx',
'desktop/src/renderer/routes/createMenu.ts',
'desktop/src/renderer/shortcuts/shortcutDefinitions.ts']
actual={r['file'] for r in records if r['comparison']=='REAL_CONTENT'}
scope=[r for r in records if r['comparison']=='REAL_CONTENT']+newrecords
for name,value in [('comparison.csv',records),('delta-files.csv',scope)]:
    if not value:continue
    keys=list(dict.fromkeys(k for r in value for k in r))
    with (out/name).open('w',encoding='utf-8',newline='') as f:
        w=csv.DictWriter(f,fieldnames=keys);w.writeheader();w.writerows(value)
result=dict(historical_snapshot=baseline,current_head=git('rev-parse','HEAD').decode().strip(),branch=git('branch','--show-current').decode().strip(),historical_paths=1107,present=1107-counts['MISSING'],exact=counts['EXACT'],eol_only=counts['EOL_ONLY'],real_content=counts['REAL_CONTENT'],missing=counts['MISSING'],new_production_paths=newpaths,new_production_count=len(newpaths),new_untracked_production_count=sum(r['tracked']=='false' for r in newrecords),expected_counts_match=(counts['EXACT'],counts['EOL_ONLY'],counts['REAL_CONTENT'],counts['MISSING'])==(778,309,20,0),expected_delta_paths_match=actual==set(expected),unexpected_delta_paths=sorted(actual-set(expected)),expected_but_not_real_delta=sorted(set(expected)-actual),unverified_historical_sha_provenance=unverified,production_roots_scanned=production_roots,delta_files=len(scope))
(out/'comparison-summary.json').write_text(json.dumps(result,indent=2)+'\n',encoding='utf-8')
print(json.dumps(result,indent=2))
