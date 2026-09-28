"""Format Stage 5's completed source inspection manifest; never execute application code."""
from pathlib import Path
import csv, hashlib, json, re
from collections import Counter, defaultdict

ROOT = Path(__file__).resolve().parents[2]
OUT = Path(__file__).resolve().parent
with (ROOT/'docs/review-stage-4/coverage-checklist.csv').open(encoding='utf-8-sig', newline='') as stream:
    previous = list(csv.DictReader(stream))
original = {row['file']: dict(row) for row in previous}
core_batches = {f'B{i:03}' for i in range(62, 67)} | {f'B{i:03}' for i in range(208, 212)}
sql = {'backend/src/main/resources/db/migration/V7__sales.sql'}
java = 'backend/src/main/java/com/halerp/backend/'
renderer = 'desktop/src/renderer/'
migration = 'backend/src/main/resources/db/migration/'
context = {}

def add(path, ranges, purpose):
    assert path in original, path
    context[path] = (ranges, purpose)

# Inclusive ranges actually read. Searches, path discovery and prior-stage text do not add lines.
# Reading the entire text of a small boundary dependency still gives no new module coverage credit.
for path in ('api/dto/CreateSaleItemRequest.java','api/dto/CreateSaleRequest.java','api/dto/UpdateSaleRequest.java'):
    file = java+'sale/'+path
    add(file, [(1,len((ROOT/file).read_text(encoding='utf-8-sig').splitlines()))],
        'prior Stage 2 sale request contract, DTO validation and server numbering; no new coverage')
for path in ('api.ts','types.ts','components/SaleForm.tsx','components/SaleItemsEditor.tsx','EditSalePage.tsx','NewSalePage.tsx'):
    file = renderer+'features/sales/'+path
    add(file, [(1,len((ROOT/file).read_text(encoding='utf-8-sig').splitlines()))],
        'prior Stage 2 sale form/API/types/create/edit state and commercial caller contract; no new coverage')

add(java+'commercial/api/dto/SaleChargeResponse.java',[(1,15)],'prior Stage 2 immutable charge response fields; no new coverage')
add(java+'commercial/application/CommercialChargeCalculationService.java',[(1,52)],'prior Stage 2 exact shared calculation/sign/rounding and money bounds; no new coverage')
add(java+'commercial/application/CommercialRuleResolver.java',[(1,39)],'prior Stage 2 preview/completion automatic/manual resolution parity; no new coverage')
add(java+'commercial/application/ManualCommercialRuleService.java',[(21,92)],'prior Stage 2 manual selection ownership/effectivity/locking and persisted selection callers; no new coverage')
add(java+'commercial/application/CommercialChargeDefinitionService.java',[(142,218)],'prior Stage 2 preview shared evaluator and total-validation contract; no new coverage')
add(java+'commercial/persistence/CommercialChargeDefinitionRepository.java',[(22,70)],'prior Stage 2 automatic/manual organization/date filters and completion rule lock; no new coverage')
add(java+'commercial/domain/SaleCharge.java',[(21,89)],'prior Stage 2 sale applicability, tenant guard and immutable commercial snapshot construction; no new coverage')
add(java+'customer/application/CustomerRiskService.java',[(1,18)],'prior Stage 2 today plus sale-date risk validation under locked customer; no new coverage')
add(java+'customer/persistence/CustomerRepository.java',[(10,27),(39,43)],'prior Stage 2 organization-owned customer lookup and pessimistic risk serialization context; no new coverage')
add(java+'inventory/domain/Lot.java',[(88,129)],'prior Stage 4 direct/transferred consignment producer metadata boundary; no new coverage')
add(java+'inventory/domain/InventoryMovement.java',[(45,89)],'prior Stage 4 lot-derived scope/unit and SALE/SALE_RETURN sign validation; no new coverage')
add(java+'inventory/persistence/LotRepository.java',[(34,58)],'prior Stage 4 FIFO scope/unit/activity and shared pessimistic lot locks; no new coverage')
add(java+'inventory/persistence/InventoryMovementRepository.java',[(12,28),(131,170)],'prior Stage 4 sale balance and original/reversal movement-source queries; no new coverage')
add(java+'organization/persistence/BranchRepository.java',[(29,39)],'prior Stage 1 shared branch pessimistic locking; no new coverage')
add(java+'shared/security/AccessControlService.java',[(16,28),(72,111),(150,175)],'prior Stage 1 branch/sale/customer owner and assignment policy; no new coverage')
add(java+'shared/application/CreateSubmissionService.java',[(1,67)],'prior Stage 1 actor/organization/operation/payload create idempotency and transaction; no new coverage')
add(java+'shared/api/GlobalExceptionHandler.java',[(92,101),(128,147),(162,194),(274,280),(324,330),(383,423)],'prior Stage 1 sale stock/conflict/not-found/tenant error contract and safe constraint diagnostics; no new coverage')
add(java+'businessnumber/persistence/BusinessReferenceRepository.java',[(1,33)],'prior Stage 2 organization-scoped sale document source labels; no new coverage')
add(java+'audit/application/AuditService.java',[(55,80)],'MANDATORY sale audit and indirect current-organization rollback guard; broader audit review deferred')
add(java+'financial/application/FinancialLedgerService.java',[(1,109)],'sale-invoked customer receivable posting and exact original financial reversal only; full financial review deferred')
add(java+'financial/persistence/FinancialMovementRepository.java',[(1,117)],'sale financial source/balance query contract consultation; no broader financial coverage credit')
add(java+'financial/persistence/FinancialAccountStore.java',[(15,32)],'sale-invoked atomic organization/party account upsert only; full financial review deferred')
add(java+'settlement/persistence/ProducerSettlementLineRepository.java',[(1,50)],'actual consumed-lot producer eligibility, COMPLETED sale requirement and active claims only')
add(java+'settlement/application/ProducerSettlementService.java',[(37,48),(87,112),(164,192),(219,255),(267,306),(309,341),(345,358)],'sale allocation eligibility, cancellation hook, stale draft confirmation and price input boundary; broader settlement review deferred')
add(java+'settlement/domain/ProducerSettlementLine.java',[(29,71)],'sale allocation quantity/unit-price gross snapshot and claim deactivation boundary only')
add(java+'settlement/domain/ProducerConsignmentSettlement.java',[(18,35),(127,185)],'explicit separate commercial semantics and sale cancellation/confirmation state contract only')
add(java+'settlement/api/ProducerSettlementController.java',[(21,37),(57,77)],'reachable sale-portion eligibility, draft creation and stale-claim confirmation authorization only')
add(java+'hks/application/HksKunyeAllocationService.java',[(34,55),(94,219),(272,374)],'sale reserve/confirm/release/reverse and actual physical allocation binding boundary only')
add(java+'hks/domain/HksKunyeAllocation.java',[(20,43),(88,154)],'regulatory allocation immutable sale-item identity, release/reversal and retained binding lifecycle only')
add(java+'hks/persistence/HksKunyeAllocationRepository.java',[(1,44)],'occupying capacity states and allocation lock used at the sale boundary only')
add(java+'hks/application/HksNotificationService.java',[(68,130),(204,264)],'sale-source notification creation/approval and physical binding eligibility only')
add(java+'hks/application/HksDispatchTransactions.java',[(35,138),(243,287)],'sale dispatch kill switches, prepare/final marker and current lifecycle eligibility gate only')
add(java+'hks/application/HksSubmissionWorker.java',[(1,60)],'sale notification worker sequence and network outside committed DB steps only')
add(java+'hks/application/HksRusumCalculationService.java',[(83,104),(179,212)],'sale-facing notification assessment call and allocation unit-price basis only; legal/provider review deferred')
add(java+'hks/integration/soap/HksWriteProperties.java',[(9,34)],'default-disabled outbound sale dispatch contract only; no deployed configuration consulted')
add(java+'hks/api/HksKunyeAllocationController.java',[(13,44)],'reachable ORG_ADMIN regulatory sale allocation actions only')
add(java+'hks/api/HksNotificationController.java',[(19,34),(50,52)],'reachable ORG_ADMIN sale-source notification create/approve only')
add(java+'einvoice/application/SaleEInvoiceIssuanceService.java',[(1,125)],'sale-facing lifecycle, taxpayer routing, duplicate issue check and issuance handoff only')
add(java+'einvoice/api/EInvoiceSaleController.java',[(1,28)],'sale routing/issue role and request contract only')
add(java+'einvoice/api/dto/IssueSaleEInvoiceRequest.java',[(1,12)],'explicit caller-supplied UBL content contract only')
add(java+'einvoice/api/dto/EInvoiceRoutingDecisionResponse.java',[(1,10)],'sale/customer routing response contract only')
add(java+'einvoice/api/EInvoiceSubmissionController.java',[(19,38)],'embedded sale UI submission list/refresh/archive cancellation endpoint authorization only')
add(java+'einvoice/application/EInvoiceSubmissionService.java',[(40,81),(107,133)],'sale-facing committed pending write/network/result sequence and archive cancellation distinction only')
add(java+'einvoice/application/EInvoiceSubmissionWriter.java',[(1,105)],'sale issue pending uniqueness, persisted result and document cancellation contract only')
add(java+'einvoice/persistence/EInvoiceSubmissionRepository.java',[(1,22)],'sale-linked latest submission check and per-submission lock only')
add(java+'einvoice/persistence/EInvoiceNumberAllocator.java',[(1,38)],'separate legal invoice identity counter as consumed by sale issuance only')
add(java+'einvoice/application/EInvoiceTaxpayerService.java',[(21,65)],'sale customer registry routing and cache/network timing boundary only')
add(migration+'V8__financial_ledger.sql',[(1,65)],'sale receivable precision/sign, account tenant FK and source/reversal uniqueness only')
add(migration+'V4__goods_receipt_and_inventory.sql',[(104,134)],'prior Stage 3 movement source uniqueness and signed ledger schema; no new coverage')
add(migration+'V29__protect_catalog_first_sale_and_commercial_snapshots.sql',[(30,35)],'prior Stage 2 consulted historical-reference schema context; no new coverage')
add(migration+'V30__organization_business_numbering.sql',[(1,48),(81,93),(99,154)],'prior Stage 2 sale atomic organization numbering and immutable document identity; no new coverage')
add(migration+'V32__official_product_catalog.sql',[(24,40)],'prior Stage 2 six-unit constraint evolution; no new coverage')
add(migration+'V40__hks_phase_1_domain_foundation.sql',[(150,176)],'current transferred-lot producer-null constraint and sale movement types only')
add(migration+'V46__hks_phase_5c_kunye_allocation.sql',[(1,80)],'draft sale-item regulatory FK, retained released allocations and tenant scope boundary only')
add(migration+'V50__phase_5f_producer_consignment_settlement.sql',[(123,216)],'sale-portion active-claim uniqueness, frozen line/header triggers and absent confirmation sale-state gate only')
add(migration+'V52__einvoice_izibiz_phase_1.sql',[(27,82)],'sale-facing invoice number uniqueness and pending submission schema only')
add(migration+'V53__einvoice_sale_routing_phase_2.sql',[(1,72)],'sale document linkage, tenant trigger, active-state index and separate identity counter contract only')
for path, ranges, purpose in (
    ('App.tsx',[(65,110),(177,188)],'sale route elements, tenant/subscription ancestry and unkeyed parameter reuse'),
    ('routes/AppShell.tsx',[(28,80),(105,146)],'role-filtered navigation, guarded branch switching and unkeyed Outlet'),
    ('navigation.ts',[(1,105)],'sale role visibility and tenant/subscription route contract'),
    ('shared/documentMath.ts',[(1,95)],'exact BigInt quantity/price line rounding and subtotal'),
    ('shared/format.ts',[(1,29)],'persisted decimal/date and unit-price presentation'),
    ('shared/ExportMenu.tsx',[(1,62)],'sale-owned export caller capture and save result behavior'),
    ('shared/exportDocument.ts',[(1,33)],'sale CSV generation and PDF desktop boundary'),
    ('shared/export.ts',[(1,11)],'consulted shared CSV cell escaping context'),
    ('shared/ConfirmDialog.tsx',[(1,56)],'sale confirmation busy/close/keyboard behavior'),
    ('shared/UnsavedChangesContext.tsx',[(1,66)],'sale dirty state, guarded links/branch navigation and success clearing'),
    ('shared/useSubmissionLock.ts',[(1,14)],'sale action synchronous duplicate-submit protection'),
    ('shared/useCreateSubmission.ts',[(1,8)],'sale create per-form retry identity'),
    ('shared/createSubmission.ts',[(1,20)],'sale create lost-response retry and changed-payload identity'),
    ('features/products/ProductSelector.tsx',[(1,19)],'active organization product lookup/default-unit input'),
    ('features/parties/PartySelector.tsx',[(28,97)],'active organization customer lookup, selected metadata and risk display'),
): add(renderer+path,ranges,'prior Stage 1/2 '+purpose+'; no new coverage')
add('desktop/src/shared/documentExport.ts',[(1,35)],'prior Stage 1 shared CSV formula escaping, safe filenames and internal-document PDF footer; no new coverage')
add(renderer+'features/einvoice/SaleEInvoiceSection.tsx',[(1,121)],'embedded sale-facing routing/issue/archive cancellation UI state and errors only; full e-invoice UI review deferred')
add(renderer+'features/einvoice/api.ts',[(1,31)],'embedded sale-facing e-invoice API calls only; broader account/provider UI review deferred')
add(renderer+'features/einvoice/types.ts',[(1,31)],'embedded sale routing/submission/document status types only')

def indices(extent, count):
    if not extent: return set()
    if extent == 'FULL_FILE': return set(range(1,count+1))
    result = set()
    for part in extent.split(';'):
        lo,hi = map(int,part.split('-'))
        result.update(range(lo,hi+1))
    return result

cumulative, new, consulted = [], [], []
overlap = 0
for old in previous:
    row = dict(old)
    row.update(stage_5_state='NOT_REVIEWED',stage_5_extent='',stage_5_purpose='',stage_5_source_lines='',stage_5_sha256='')
    path = row['file']
    eligible = old['cumulative_state']=='NOT_REVIEWED'
    if eligible and (row['batch'] in core_batches or path in sql):
        raw = (ROOT/path).read_bytes()
        count = len(raw.decode('utf-8-sig').splitlines())
        purpose = ('sale schema lifecycle, totals and allocation invariants, static source only' if path in sql else
                   'sale desktop lifecycle, route identity, API and persisted totals presentation' if path.startswith('desktop/') else
                   'sale '+row['review_group'].rsplit('/',1)[-1]+' lifecycle, ownership, arithmetic and handoff integrity')
        row.update(stage_5_state='SOURCE_INSPECTED_STAGE_5',stage_5_extent='FULL_FILE',stage_5_purpose=purpose,
                   stage_5_source_lines=count,stage_5_sha256=hashlib.sha256(raw).hexdigest(),cumulative_state='SOURCE_INSPECTED_STAGE_5')
        earlier = set()
        for stage in (1,2,3,4): earlier |= indices(old.get(f'stage_{stage}_extent',''),count)
        overlap += len(earlier)
        new.append(row)
    elif path in context:
        ranges,purpose = context[path]
        raw = (ROOT/path).read_bytes()
        length = len(raw.decode('utf-8-sig').splitlines())
        assert all(1<=lo<=hi<=length for lo,hi in ranges),(path,length,ranges)
        count = len({i for lo,hi in ranges for i in range(lo,hi+1)})
        row.update(stage_5_state='BOUNDARY_CONTEXT_STAGE_5' if eligible else 'PRIOR_REVIEW_CONTEXT_STAGE_5',
                   stage_5_extent=';'.join(f'{lo}-{hi}' for lo,hi in ranges),stage_5_purpose=purpose,
                   stage_5_source_lines=count,stage_5_sha256=hashlib.sha256(raw).hexdigest())
        consulted.append(row)
    cumulative.append(row)

fields = list(cumulative[0])
def write_csv(name, rows):
    with (OUT/name).open('w',encoding='utf-8',newline='') as stream:
        writer=csv.DictWriter(stream,fieldnames=fields)
        writer.writeheader(); writer.writerows(rows)
write_csv('coverage-checklist.csv',cumulative)
write_csv('reviewed-files.csv',new)
write_csv('context-files.csv',consulted)
counts = Counter('backend' if r['file'].startswith('backend/') else 'desktop' for r in new)
lines = Counter()
groups = defaultdict(list)
for row in new:
    groups[row['review_group']].append(row)
    lines['backend' if row['file'].startswith('backend/') else 'desktop'] += int(row['stage_5_source_lines'])
boundary = [r for r in consulted if r['stage_5_state']=='BOUNDARY_CONTEXT_STAGE_5']
prior_context = [r for r in consulted if r['stage_5_state']=='PRIOR_REVIEW_CONTEXT_STAGE_5']
prior_count = sum(r['cumulative_state']!='NOT_REVIEWED' for r in previous)
metrics = {
    'snapshot':'4c356e43d14e35093554b36e650d165703e24445','inventory_files':len(previous),
    'prior_reviewed':prior_count,'new_reviewed':len(new),'new_backend':counts['backend'],'new_desktop':counts['desktop'],
    'new_backend_java':sum(r['file'].endswith('.java') for r in new),'new_backend_sql':len(sql),
    'full_file_source_lines':sum(lines.values()),'backend_lines':lines['backend'],'desktop_lines':lines['desktop'],
    'prior_partial_unique_lines_in_now_fully_reviewed_files':overlap,
    'boundary_context_files':len(boundary),'boundary_context_lines':sum(int(r['stage_5_source_lines']) for r in boundary),
    'prior_review_context_files':len(prior_context),'prior_review_context_lines':sum(int(r['stage_5_source_lines']) for r in prior_context),
    'partial_and_context_lines':sum(int(r['stage_5_source_lines']) for r in consulted),
    'cumulative_reviewed':prior_count+len(new),'remaining_not_reviewed':len(previous)-prior_count-len(new),
    'findings_by_severity':{'Critical':0,'High':0,'Medium':4,'Low':1},
    'risks_by_severity':{'Critical':0,'High':0,'Medium':3,'Low':2}
}
(OUT/'metrics.json').write_text(json.dumps(metrics,indent=2)+'\n',encoding='utf-8')
text = ['# Stage 5 files actually reviewed','',
    'Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.','',
    'Checked entries mean full-file source inspection, not tests/runtime verification. Stage 0–4 records are unchanged. The nine sale requests/forms/API/type files already fully reviewed in Stage 2 were consulted without new credit. Financial, settlement, HKS and e-invoice dependencies receive boundary/context ranges only, even where their entire small text was read.','',
    f"New coverage: **{len(new)} files** ({counts['backend']} backend: 26 Java + V7 sales SQL; {counts['desktop']} desktop), **{sum(lines.values()):,} physical source lines**. {overlap} unique lines in these files had prior partial consultation and receive their first full-file credit here.",'',
    '| Review group | Newly reviewed files | Full-file lines |','| --- | ---: | ---: |']
for group, rows in sorted(groups.items()):
    text.append(f'| {group} | {len(rows)} | {sum(int(r["stage_5_source_lines"]) for r in rows)} |')
for group, rows in sorted(groups.items()):
    text.extend(['',f'## {group}',''])
    for row in rows: text.append(f'- [x] `{row["file"]}` — {row["batch"]}; {row["stage_5_source_lines"]} lines; {row["stage_5_purpose"]}.')
text.extend(['','## Context and cumulative coverage','',
    f"[context-files.csv](context-files.csv) records {len(boundary)} pending boundary files / {metrics['boundary_context_lines']:,} lines and {len(prior_context)} previously reviewed files / {metrics['prior_review_context_lines']:,} lines: **{metrics['partial_and_context_lines']:,} context lines**. Inclusive ranges count each line once per file in this Stage; repeated reads and grep-only discovery add no lines. Newly full-file inspections are excluded from context totals.",'',
    'V7 contains only sale/item/allocation definitions and its inventory-required-lot constraint. Its complete static inspection receives coverage, consistently with prior-stage owned migrations. V8/V40/V50/V52/V53 remain NOT_REVIEWED as broader module migrations: only sale-boundary constraints were consulted. Findings in boundary files do not imply their whole financial/settlement/HKS/e-invoice module was reviewed.','',
    'Physical lines include blanks/comments and may contain long minified statements; they measure source lines, not logical statements or review difficulty. Context measures the inspected range, not a declaration of full-file coverage.','',
    f"Cumulative full-file coverage: **{metrics['cumulative_reviewed']}** of {len(previous)}; remaining **NOT_REVIEWED: {metrics['remaining_not_reviewed']}**. All sale Java and desktop sale checklist entries are covered. [reviewed-files.csv](reviewed-files.csv) lists new full inspections; [coverage-checklist.csv](coverage-checklist.csv) preserves all earlier fields and original file/batch identities with this Stage's overlay.",''])
(OUT/'FILES_REVIEWED.md').write_text('\n'.join(text),encoding='utf-8')

# Documentation consistency checks only: no application imports, tests, startup or database calls.
with (ROOT/'docs/review-stage-0/review-batches.csv').open(encoding='utf-8-sig',newline='') as stream:
    inventory={r['file']:r for r in csv.DictReader(stream)}
assert len(cumulative)==len(inventory)==1107
assert {r['file'] for r in cumulative}==set(inventory)
assert all(r['batch']==inventory[r['file']]['batch'] for r in cumulative)
assert len(new)==len({r['file'] for r in new})==30
assert counts=={'backend':27,'desktop':3}
assert prior_count==473
assert set(context)=={r['file'] for r in consulted}
for row in cumulative:
    for key,value in original[row['file']].items():
        if key!='cumulative_state': assert row[key]==value,(row['file'],key)
    if row not in new: assert row['cumulative_state']==original[row['file']]['cumulative_state']
assert all(r['cumulative_state']=='NOT_REVIEWED' for r in boundary)
assert all(r['cumulative_state']!='NOT_REVIEWED' for r in cumulative if r['batch'] in core_batches)
for folder in (ROOT/'backend/src/main/java/com/halerp/backend/sale',ROOT/'desktop/src/renderer/features/sales'):
    for path in folder.rglob('*'):
        if path.is_file():
            relative=path.relative_to(ROOT).as_posix()
            assert relative in original,relative
            assert next(r for r in cumulative if r['file']==relative)['cumulative_state']!='NOT_REVIEWED',relative
for doc in OUT.glob('*.md'):
    for target in re.findall(r'\[[^\]]+\]\(([^)]+)\)',doc.read_text(encoding='utf-8')):
        relative,_,anchor=target.partition('#')
        linked=(OUT/relative).resolve()
        assert linked.is_file(),(doc.name,target)
        if re.fullmatch(r'L\d+',anchor): assert int(anchor[1:])<=len(linked.read_text(encoding='utf-8-sig').splitlines()),(doc.name,target)
print(json.dumps(metrics,indent=2))
print('Inventory identities, prior ledger fields, full Stage 5 checklist and documentation links verified.')
