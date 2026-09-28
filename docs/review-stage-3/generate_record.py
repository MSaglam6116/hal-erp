"""Format the explicit Stage 3 source-inspection manifest; no application execution."""
from pathlib import Path
import csv, hashlib, json, re
from collections import Counter, defaultdict

ROOT = Path(__file__).resolve().parents[2]
OUT = Path(__file__).resolve().parent
with (ROOT/'docs/review-stage-2/coverage-checklist.csv').open(encoding='utf-8-sig', newline='') as stream:
    previous = list(csv.DictReader(stream))
original = {r['file']: dict(r) for r in previous}
core_batches = {f'B{i:03}' for i in range(46,55)}
desktop = {
    'desktop/src/renderer/features/receiving/components/ReceiptStatusBadge.tsx',
    'desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx',
    'desktop/src/renderer/features/receiving/GoodsReceiptDetailPage.tsx',
    'desktop/src/renderer/features/receiving/ReceivingListPage.tsx',
}
sql = {f'backend/src/main/resources/db/migration/{name}' for name in (
    'V4__goods_receipt_and_inventory.sql', 'V5__lot_number_sequence.sql',
    'V14__goods_receipt_reversal.sql', 'V39__create_submission_receipts.sql')}

# These sources were consulted at handoff boundaries, not reviewed as their own modules.
# Some small dependencies were read in full as text; this still gives no Stage 3 coverage credit.
context = {}
def add(path, ranges, purpose):
    context[path] = (ranges, purpose)
java = 'backend/src/main/java/com/halerp/backend/'
renderer = 'desktop/src/renderer/'
migration = 'backend/src/main/resources/db/migration/'
for path, ranges in {
    'inventory/domain/Lot.java':[(1,152)],
    'inventory/domain/InventoryMovement.java':[(1,89)],
    'inventory/persistence/LotRepository.java':[(1,61)],
    'inventory/persistence/InventoryMovementRepository.java':[(146,199)],
    'financial/application/FinancialLedgerService.java':[(1,109)],
    'financial/domain/FinancialMovement.java':[(1,67)],
    'financial/persistence/FinancialAccountStore.java':[(1,32)],
    'financial/persistence/FinancialMovementRepository.java':[(1,52)],
    'sale/application/SaleService.java':[(260,279),(340,399),(418,441),(450,466)],
    'settlement/application/ProducerSettlementService.java':[(36,53)],
    'settlement/persistence/ProducerSettlementLineRepository.java':[(15,50)],
}.items(): add(java+path, ranges, 'receiving/consignment inventory or payable handoff; full business-module review deferred')
add(java+'hks/api/HksIncomingController.java',[(1,33),(87,92)],'receipt-conversion controller boundary only')
add(java+'audit/application/AuditService.java',[(1,80)],'receipt audit MANDATORY transaction, tenant actor check and metadata allowlist; full audit module review deferred')
add(java+'hks/application/InboundShipmentWorkflowService.java',[(218,280),(368,397)],'local conversion, trusted branch lookup and receipt caller only; HKS review deferred')
add(renderer+'features/hks/HksIncomingPage.tsx',[(144,196)],'conversion-to-receipt UI boundary only; HKS review deferred')
add(renderer+'features/operational/NotesSection.tsx',[(1,15)],'generic notes embedded in goods receipt detail; operational module review deferred')
add(renderer+'styles/app.css',[(1680,1726)],'receipt PDF/print stylesheet only; full stylesheet review deferred')
add(migration+'V8__financial_ledger.sql',[(1,65)],'purchase payable source/reversal uniqueness and account tenant FK only; financial review deferred')
add(migration+'V15__stock_adjustments_and_lot_origins.sql',[(1,51)],'lot-origin evolution; stock-adjustment review deferred')
add(migration+'V40__hks_phase_1_domain_foundation.sql',[(1,208)],'consignment schema, tenant triggers, numbering, lot provenance and movement signs; later HKS schema not reviewed')
add(migration+'V42__hks_phase_3_incoming_goods.sql',[(284,299)],'inbound receipt FK/unique indexes only; HKS review deferred')

for name in ('CreateGoodsReceiptItemRequest','CreateGoodsReceiptRequest','UpdateGoodsReceiptRequest'):
    path = java+'receiving/api/dto/'+name+'.java'
    add(path,[(1,len((ROOT/path).read_text(encoding='utf-8-sig').splitlines()))],'Stage 2 request validation context; no new coverage')
for path in (
    'features/receiving/api.ts','features/receiving/types.ts','features/receiving/format.ts',
    'features/receiving/components/GoodsReceiptForm.tsx','features/receiving/components/ReceiptItemsEditor.tsx',
    'features/receiving/NewGoodsReceiptPage.tsx','features/receiving/EditGoodsReceiptPage.tsx',
    'features/parties/PartySelector.tsx','features/products/ProductSelector.tsx',
    'shared/useCreateSubmission.ts','shared/createSubmission.ts','shared/useSubmissionLock.ts',
    'shared/ConfirmDialog.tsx','shared/ExportMenu.tsx','shared/export.ts','shared/exportDocument.ts',
    'shared/PrintLetterhead.tsx','shared/PrintSignatures.tsx','shared/UnsavedChangesContext.tsx',
):
    name = renderer+path
    add(name,[(1,len((ROOT/name).read_text(encoding='utf-8-sig').splitlines()))],'prior Stage 1/2 desktop contract, selector, submission or export context; no new coverage')
add(renderer+'shared/documentMath.ts',[(1,87)],'prior Stage 1 decimal arithmetic context')
add(renderer+'App.tsx',[(65,90),(177,188)],'prior Stage 1 route ancestry and subscription gate context')
add(renderer+'navigation.ts',[(1,21)],'prior Stage 1 receiving navigation/roles context')
add(renderer+'routes/AppShell.tsx',[(65,80),(134,142)],'prior Stage 1 branch-switch and unkeyed Outlet context')
add('desktop/src/main/index.ts',[(171,194)],'prior Stage 1 local PDF/CSV IPC boundary context')
add('desktop/src/preload/index.ts',[(1,12)],'prior Stage 1 local export bridge context')
add('desktop/src/shared/documentExport.ts',[(1,35)],'prior Stage 1 filename, CSV formula and PDF settings context')
add(java+'businessnumber/api/ServerNumberedRequest.java',[(1,15)],'prior Stage 2 server-owned numbering request guard')
add(java+'shared/application/CreateSubmissionService.java',[(1,67)],'prior Stage 1 idempotency transaction and actor scope')
add(java+'shared/security/AccessControlService.java',[(34,99),(106,112),(167,173)],'prior Stage 1 owner/branch assignment policy context')
add(java+'shared/api/GlobalExceptionHandler.java',[(120,194)],'prior Stage 1 receiving/consignment error mapping context')
add(java+'commercial/application/CommercialRuleResolver.java',[(1,39)],'prior Stage 2 preview/completion applicability parity')
add(java+'commercial/application/CommercialChargeCalculationService.java',[(1,52)],'prior Stage 2 shared commercial arithmetic')
add(java+'commercial/application/ManualCommercialRuleService.java',[(22,88)],'prior Stage 2 manual receipt selections and revalidation')
add(java+'commercial/application/CommercialChargeDefinitionService.java',[(89,120),(144,169)],'prior Stage 2 clone context and preview calculation')
add(java+'commercial/persistence/CommercialChargeDefinitionRepository.java',[(16,75)],'prior Stage 2 applicability dates/order and manual lock')
add(java+'commercial/domain/GoodsReceiptCharge.java',[(1,94)],'prior Stage 2 immutable tenant-checked charge snapshots')
add(java+'commercial/persistence/GoodsReceiptChargeRepository.java',[(1,11)],'prior Stage 2 charge duplicate check and response query')
add(migration+'V26__product_catalog_v2.sql',[(1,43)],'prior Stage 2 product schema context')
add(migration+'V30__organization_business_numbering.sql',[(34,47),(99,136)],'prior Stage 2 atomic tenant numbering and immutable references')
add(migration+'V31__legacy_receiving_lot_counter.sql',[(1,22)],'prior Stage 2 legacy lot counter preservation')
add(migration+'V32__official_product_catalog.sql',[(26,34)],'prior Stage 2 BUNCH unit schema evolution')

assert set(context)|desktop|sql <= set(original)
new, consulted, cumulative = [], [], []
for old in previous:
    row = dict(old)
    path = row['file']
    eligible = old['cumulative_state']=='NOT_REVIEWED'
    full = eligible and (row['batch'] in core_batches or path in desktop or path in sql)
    row.update(stage_3_state='NOT_REVIEWED_STAGE_3',stage_3_extent='',stage_3_purpose='',stage_3_source_lines='',stage_3_sha256='')
    if full:
        raw = (ROOT/path).read_bytes()
        count = len(raw.decode('utf-8-sig').splitlines())
        group = row['review_group']
        purpose = ('receiving/consignment schema or submission/numbering support' if path in sql else
                   'receiving desktop lifecycle, state, API and detail/list/export behavior' if path in desktop else
                   'receiving/consignment '+group.rsplit('/',1)[-1]+' contracts, lifecycle and handoff integrity')
        row.update(stage_3_state='SOURCE_INSPECTED_STAGE_3',stage_3_extent='FULL_FILE',stage_3_purpose=purpose,
                   stage_3_source_lines=count,stage_3_sha256=hashlib.sha256(raw).hexdigest(),cumulative_state='SOURCE_INSPECTED_STAGE_3')
        new.append(row)
    elif path in context:
        ranges, purpose = context[path]
        length = len((ROOT/path).read_text(encoding='utf-8-sig').splitlines())
        assert all(1 <= lo <= hi <= length for lo,hi in ranges),path
        count = len({i for lo,hi in ranges for i in range(lo,hi+1)})
        row.update(stage_3_state='BOUNDARY_CONTEXT_STAGE_3' if eligible else 'PRIOR_REVIEW_CONTEXT_STAGE_3',
                   stage_3_extent=';'.join(f'{lo}-{hi}' for lo,hi in ranges),stage_3_purpose=purpose,stage_3_source_lines=count)
        consulted.append(row)
    cumulative.append(row)

fields = list(cumulative[0])
def write_csv(name,rows):
    with (OUT/name).open('w',encoding='utf-8',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=fields)
        writer.writeheader();writer.writerows(rows)
write_csv('coverage-checklist.csv',cumulative)
write_csv('reviewed-files.csv',new)
write_csv('context-files.csv',consulted)
groups=defaultdict(list)
for row in new: groups[row['review_group']].append(row)
counts=Counter('backend' if r['file'].startswith('backend/') else 'desktop' for r in new)
lines=Counter()
for r in new: lines['backend' if r['file'].startswith('backend/') else 'desktop']+=int(r['stage_3_source_lines'])
prior_count=sum(r['cumulative_state']!='NOT_REVIEWED' for r in previous)
boundary=[r for r in consulted if r['stage_3_state']=='BOUNDARY_CONTEXT_STAGE_3']
prior_context=[r for r in consulted if r['stage_3_state']=='PRIOR_REVIEW_CONTEXT_STAGE_3']
prior_partial_overlap=sum(int(r['stage_2_source_lines']) for r in new if r['stage_2_state']=='PARTIALLY_CONSULTED_STAGE_2')
metrics={
 'snapshot':'4c356e43d14e35093554b36e650d165703e24445','inventory_files':len(previous),'prior_reviewed':prior_count,
 'new_reviewed':len(new),'new_backend':counts['backend'],'new_desktop':counts['desktop'],
 'new_backend_java':sum(r['file'].endswith('.java') for r in new),'new_backend_sql':len(sql),
 'full_file_source_lines':sum(lines.values()),'backend_lines':lines['backend'],'desktop_lines':lines['desktop'],
 'prior_partial_lines_in_now_fully_reviewed_files':prior_partial_overlap,
 'boundary_context_files':len(boundary),'boundary_context_lines':sum(int(r['stage_3_source_lines']) for r in boundary),
 'prior_review_context_files':len(prior_context),'prior_review_context_lines':sum(int(r['stage_3_source_lines']) for r in prior_context),
 'partial_and_context_lines':sum(int(r['stage_3_source_lines']) for r in consulted),
 'cumulative_reviewed':prior_count+len(new),'remaining_not_reviewed':len(previous)-prior_count-len(new),
 'findings_by_severity':{'Critical':0,'High':0,'Medium':1,'Low':4}
}
(OUT/'metrics.json').write_text(json.dumps(metrics,indent=2)+'\n',encoding='utf-8')
text=['# Stage 3 files actually reviewed','',
 'Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.','',
 'Checked entries are full-file source inspections in this Stage, not tests or runtime verification. Previously reviewed files receive no new coverage. Broader inventory, financial, settlement, HKS, operational and style dependencies remain pending their own reviews even where a small source was consulted in full as boundary context.','',
 f"Newly reviewed: **{len(new)} files** ({counts['backend']} backend: 36 Java + 4 SQL; {counts['desktop']} desktop). **{sum(lines.values()):,} physical lines** including comments/blanks. **{prior_partial_overlap}** of these lines had been partially consulted in Stage 2; this is their first full-file coverage credit.",'',
 '| Review group | New files | Full-file lines |','| --- | ---: | ---: |']
for group,rows in sorted(groups.items()): text.append(f'| {group} | {len(rows)} | {sum(int(r["stage_3_source_lines"]) for r in rows)} |')
for group,rows in sorted(groups.items()):
    text.extend(['',f'## {group}',''])
    text.extend(f'- [x] `{r["file"]}` — {r["batch"]}; {r["stage_3_source_lines"]} lines; {r["stage_3_purpose"]}.' for r in rows)
text.extend(['','## Context and retained coverage','',
 f"[context-files.csv](context-files.csv) records **{len(boundary)}** pending dependency files / **{metrics['boundary_context_lines']:,}** consulted lines and **{len(prior_context)}** previously reviewed context files / **{metrics['prior_review_context_lines']:,}** consulted lines; **{metrics['partial_and_context_lines']:,}** context lines total. Ranges are inclusive, merged per file, and counted once in this Stage. File discovery/grep matches do not grant coverage or enter these line counts.",'',
 'The three receiving request DTOs already inspected in Stage 2 remain Stage 2 coverage. GoodsReceiptService, GoodsReceiptController and ConsignmentReceiptPages were previously partial callers and are now fully reviewed. Every prior ledger field except the current cumulative state is preserved. All 1,107 Stage 0 identities/batches remain unchanged.','',
 f"Cumulative full-file coverage: **{metrics['cumulative_reviewed']}**. Remaining **NOT_REVIEWED: {metrics['remaining_not_reviewed']}**. [coverage-checklist.csv](coverage-checklist.csv) is the cumulative overlay; [reviewed-files.csv](reviewed-files.csv) contains only the new full inspections.",''])
(OUT/'FILES_REVIEWED.md').write_text('\n'.join(text),encoding='utf-8')

# Documentation consistency checks only; do not import application code or invoke test tooling.
with (ROOT/'docs/review-stage-0/review-batches.csv').open(encoding='utf-8-sig',newline='') as f:
    inventory={r['file']:r for r in csv.DictReader(f)}
assert len(cumulative)==len(inventory)==1107
assert {r['file'] for r in cumulative}==set(inventory)
assert all(r['batch']==inventory[r['file']]['batch'] for r in cumulative)
assert len(new)==len({r['file'] for r in new})==44
assert counts=={'backend':40,'desktop':4}
assert prior_count==352
for row in cumulative:
    for key,value in original[row['file']].items():
        if key!='cumulative_state': assert row[key]==value,(row['file'],key)
    if row not in new: assert row['cumulative_state']==original[row['file']]['cumulative_state']
assert all(r['cumulative_state']=='NOT_REVIEWED' for r in boundary)
assert all(r['cumulative_state']!='NOT_REVIEWED' for r in cumulative if r['batch'] in core_batches)
for doc in OUT.glob('*.md'):
    for target in re.findall(r'\[[^\]]+\]\(([^)]+)\)',doc.read_text(encoding='utf-8')):
        relative,_,anchor=target.partition('#')
        linked=(OUT/relative).resolve()
        assert linked.is_file(),(doc.name,target)
        if re.fullmatch(r'L\d+',anchor): assert int(anchor[1:])<=len(linked.read_text(encoding='utf-8-sig').splitlines())
print(json.dumps(metrics,indent=2))
print('Inventory identities, retained prior coverage, full receiving/consignment completion and documentation links verified.')
