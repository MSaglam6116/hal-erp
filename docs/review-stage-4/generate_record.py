"""Format the completed Stage 4 inspection manifest; never execute application code."""
from pathlib import Path
import csv, hashlib, json, re
from collections import Counter, defaultdict

ROOT = Path(__file__).resolve().parents[2]
OUT = Path(__file__).resolve().parent
with (ROOT/'docs/review-stage-3/coverage-checklist.csv').open(encoding='utf-8-sig', newline='') as stream:
    previous = list(csv.DictReader(stream))
original = {row['file']: dict(row) for row in previous}
core_batches = {f'B{i:03}' for i in range(55, 62)} | {f'B{i:03}' for i in range(157, 161)}
sql = {f'backend/src/main/resources/db/migration/{name}' for name in (
    'V15__stock_adjustments_and_lot_origins.sql', 'V16__stock_adjustment_reversal.sql', 'V17__stock_transfers.sql')}

# Explicit ranges actually read in this Stage, inclusive. Searches/path discovery do not count.
# Even full text consultation of a small dependency gives no new module coverage credit.
java = 'backend/src/main/java/com/halerp/backend/'
renderer = 'desktop/src/renderer/'
migration = 'backend/src/main/resources/db/migration/'
context = {}
def add(path, ranges, purpose):
    context[path] = (ranges, purpose)
add(java+'sale/application/SaleService.java', [(252,263),(345,382),(450,466)],
    'FIFO consumer ordering, allocation primitive and tenant boundary only; full sales workflow deferred')
add(java+'sale/persistence/SaleItemLotAllocationRepository.java', [(1,15)],
    'movement provenance and settlement allocation linkage only; sales module review deferred')
add(java+'settlement/persistence/ProducerSettlementLineRepository.java', [(1,50)],
    'exact consignment producer/branch/acquisition eligibility contract; full settlement review deferred')
add(java+'settlement/application/ProducerSettlementService.java', [(87,104),(267,298)],
    'eligibility and recalculation callers only; full settlement workflow deferred')
add(java+'onboarding/application/OpeningCorrectionService.java', [(15,15)],
    'opening-lot reversal lock and untouched-balance boundary only; onboarding review deferred')
add(java+'audit/application/AuditService.java', [(55,80)],
    'MANDATORY audit transaction and actor-organization boundary; audit module review deferred')
add(migration+'V25__pilot_onboarding_and_import.sql', [(113,161)],
    'opening-lot schema evolution and movement sign constraints only; mixed migration remains pending')
add(migration+'V40__hks_phase_1_domain_foundation.sql', [(120,191)],
    'acquisition/consignment lot constraints and final movement signs; HKS schema review deferred')
add(java+'receiving/application/GoodsReceiptService.java', [(221,358)],
    'prior Stage 3 upstream lot/movement creation and reversal boundary; no new coverage')
add(java+'consignment/application/ConsignmentReceiptService.java', [(161,257)],
    'prior Stage 3 consignment lot/movement creation and reversal boundary; no new coverage')
add(java+'shared/security/AccessControlService.java', [(1,175)],
    'prior Stage 1 branch/lot/transfer authorization policy; no new coverage')
add(java+'organization/persistence/BranchRepository.java', [(1,39)],
    'prior Stage 1 pessimistic branch locking and active branch context; no new coverage')
add(java+'shared/application/CreateSubmissionService.java', [(1,67)],
    'prior Stage 1 create idempotency and transaction/actor contract; no new coverage')
add(java+'shared/api/GlobalExceptionHandler.java', [(124,147),(175,194),(294,303),(336,343)],
    'prior Stage 1 inventory not-found/conflict/filter/tenant error mapping; no new coverage')
add(migration+'V4__goods_receipt_and_inventory.sql', [(67,134)],
    'prior Stage 3 lot quantities/FKs and movement reference uniqueness; no new coverage')
add(migration+'V30__organization_business_numbering.sql', [(90,110)],
    'prior Stage 2 organization-scoped immutable numbering constraint context; no new coverage')
add(migration+'V32__official_product_catalog.sql', [(24,40)],
    'prior Stage 2 BUNCH unit evolution; no new coverage')
for path, ranges, purpose in (
    ('App.tsx',[(1,39),(65,106),(177,188)],'route ownership, unkeyed inventory elements and tenant/subscription ancestry'),
    ('routes/AppShell.tsx',[(28,80),(105,146)],'navigation visibility, guarded branch switch and unkeyed Outlet'),
    ('navigation.ts',[(1,105)],'inventory navigation roles and subscription routing context'),
    ('shared/useSubmissionLock.ts',[(1,14)],'synchronous form/action submission lock'),
    ('shared/useCreateSubmission.ts',[(1,8)],'per-form idempotency helper'),
    ('shared/createSubmission.ts',[(1,20)],'retry key and pending-request contract'),
    ('shared/ConfirmDialog.tsx',[(1,56)],'confirmation/pending state and focus behavior'),
    ('shared/UnsavedChangesContext.tsx',[(1,66)],'dirty state, navigation guard and clearing after success'),
    ('features/products/ProductSelector.tsx',[(1,19)],'active organization product search and persisted-ID display'),
): add(renderer+path, ranges, 'prior Stage 1/2 '+purpose+'; no new coverage')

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
    row.update(stage_4_state='NOT_REVIEWED',stage_4_extent='',stage_4_purpose='',stage_4_source_lines='',stage_4_sha256='')
    path = row['file']
    eligible = old['cumulative_state']=='NOT_REVIEWED'
    if eligible and (row['batch'] in core_batches or path in sql):
        raw = (ROOT/path).read_bytes()
        count = len(raw.decode('utf-8-sig').splitlines())
        purpose = ('inventory schema invariants and migration evolution, static source only' if path in sql else
                   'inventory desktop state/input, API contract, routing and presentation' if path.startswith('desktop/') else
                   'inventory '+row['review_group'].rsplit('/',1)[-1]+' stock lifecycle, scope and ledger integrity')
        row.update(stage_4_state='SOURCE_INSPECTED_STAGE_4',stage_4_extent='FULL_FILE',stage_4_purpose=purpose,
                   stage_4_source_lines=count,stage_4_sha256=hashlib.sha256(raw).hexdigest(),cumulative_state='SOURCE_INSPECTED_STAGE_4')
        earlier = set()
        for stage in (1,2,3):
            earlier |= indices(old.get(f'stage_{stage}_extent',''),count)
        overlap += len(earlier)
        new.append(row)
    elif path in context:
        ranges,purpose = context[path]
        raw = (ROOT/path).read_bytes()
        length = len(raw.decode('utf-8-sig').splitlines())
        assert all(1<=lo<=hi<=length for lo,hi in ranges),path
        count = len({i for lo,hi in ranges for i in range(lo,hi+1)})
        row.update(stage_4_state='BOUNDARY_CONTEXT_STAGE_4' if eligible else 'PRIOR_REVIEW_CONTEXT_STAGE_4',
                   stage_4_extent=';'.join(f'{lo}-{hi}' for lo,hi in ranges),stage_4_purpose=purpose,
                   stage_4_source_lines=count,stage_4_sha256=hashlib.sha256(raw).hexdigest())
        consulted.append(row)
    cumulative.append(row)

fields = list(cumulative[0])
def write_csv(name, rows):
    with (OUT/name).open('w',encoding='utf-8',newline='') as stream:
        writer=csv.DictWriter(stream,fieldnames=fields)
        writer.writeheader()
        writer.writerows(rows)
write_csv('coverage-checklist.csv',cumulative)
write_csv('reviewed-files.csv',new)
write_csv('context-files.csv',consulted)
counts = Counter('backend' if r['file'].startswith('backend/') else 'desktop' for r in new)
lines = Counter()
groups = defaultdict(list)
for row in new:
    groups[row['review_group']].append(row)
    lines['backend' if row['file'].startswith('backend/') else 'desktop'] += int(row['stage_4_source_lines'])
boundary = [r for r in consulted if r['stage_4_state']=='BOUNDARY_CONTEXT_STAGE_4']
prior_context = [r for r in consulted if r['stage_4_state']=='PRIOR_REVIEW_CONTEXT_STAGE_4']
prior_count = sum(r['cumulative_state']!='NOT_REVIEWED' for r in previous)
metrics = {
    'snapshot':'4c356e43d14e35093554b36e650d165703e24445', 'inventory_files':len(previous),
    'prior_reviewed':prior_count,'new_reviewed':len(new),'new_backend':counts['backend'],'new_desktop':counts['desktop'],
    'new_backend_java':sum(r['file'].endswith('.java') for r in new),'new_backend_sql':len(sql),
    'full_file_source_lines':sum(lines.values()),'backend_lines':lines['backend'],'desktop_lines':lines['desktop'],
    'prior_partial_unique_lines_in_now_fully_reviewed_files':overlap,
    'boundary_context_files':len(boundary),'boundary_context_lines':sum(int(r['stage_4_source_lines']) for r in boundary),
    'prior_review_context_files':len(prior_context),'prior_review_context_lines':sum(int(r['stage_4_source_lines']) for r in prior_context),
    'partial_and_context_lines':sum(int(r['stage_4_source_lines']) for r in consulted),
    'cumulative_reviewed':prior_count+len(new),'remaining_not_reviewed':len(previous)-prior_count-len(new),
    'findings_by_severity':{'Critical':0,'High':0,'Medium':4,'Low':2},
    'risks_by_severity':{'Critical':0,'High':0,'Medium':1,'Low':3}
}
(OUT/'metrics.json').write_text(json.dumps(metrics,indent=2)+'\n',encoding='utf-8')
text = ['# Stage 4 files actually reviewed','',
    'Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.','',
    'Checked entries represent full-file source inspection, not tests or runtime verification. Existing Stage 0–3 records are unchanged. Consulted sales, settlement, onboarding and audit dependencies receive no new file credit even where their complete text was read at a boundary.','',
    f"New coverage: **{len(new)} files** ({counts['backend']} backend: 57 Java + 3 inventory SQL; {counts['desktop']} desktop), **{sum(lines.values()):,} physical source lines**. {overlap} unique lines in these files had previously been consulted partially; they receive their first full-file credit here.",'',
    '| Review group | Newly reviewed files | Full-file lines |','| --- | ---: | ---: |']
for group, rows in sorted(groups.items()):
    text.append(f'| {group} | {len(rows)} | {sum(int(r["stage_4_source_lines"]) for r in rows)} |')
for group, rows in sorted(groups.items()):
    text.extend(['',f'## {group}',''])
    for row in rows:
        text.append(f'- [x] `{row["file"]}` — {row["batch"]}; {row["stage_4_source_lines"]} lines; {row["stage_4_purpose"]}.')
text.extend(['','## Context and cumulative coverage','',
    f"[context-files.csv](context-files.csv) records {len(boundary)} pending boundary dependencies / {metrics['boundary_context_lines']} lines and {len(prior_context)} prior-reviewed files / {metrics['prior_review_context_lines']} lines: **{metrics['partial_and_context_lines']} context lines** total. Inclusive ranges count each line once per file in this Stage; repeated reads and grep-only discovery do not add lines. Context excludes newly full-file inspections.",'',
    'V15–V17 are wholly inventory schema definitions and were reviewed fully as static supporting production sources. V25/V40 are mixed schema dependencies consulted in ranges only and remain NOT_REVIEWED. Receiving/consignment, shared security, shared desktop and product selector files retain their existing coverage.','',
    'Physical lines include blanks/comments. Minified Java and TSX contain long physical lines; these totals measure source lines, not review difficulty or logical statements.','',
    f"Cumulative full-file coverage: **{metrics['cumulative_reviewed']}** of {len(previous)}; remaining **NOT_REVIEWED: {metrics['remaining_not_reviewed']}**. All inventory Java and inventory desktop checklist entries are covered. [reviewed-files.csv](reviewed-files.csv) records new full inspections; [coverage-checklist.csv](coverage-checklist.csv) is the cumulative overlay, preserving previous stage fields and file/batch identities.",''])
(OUT/'FILES_REVIEWED.md').write_text('\n'.join(text),encoding='utf-8')

# Documentation consistency checks only. No application imports, tests, startup or DB access.
with (ROOT/'docs/review-stage-0/review-batches.csv').open(encoding='utf-8-sig',newline='') as stream:
    inventory={r['file']:r for r in csv.DictReader(stream)}
assert len(cumulative)==len(inventory)==1107
assert {r['file'] for r in cumulative}==set(inventory)
assert all(r['batch']==inventory[r['file']]['batch'] for r in cumulative)
assert len(new)==len({r['file'] for r in new})==77
assert counts=={'backend':60,'desktop':17}
assert prior_count==396
for row in cumulative:
    for key,value in original[row['file']].items():
        if key!='cumulative_state': assert row[key]==value,(row['file'],key)
    if row not in new: assert row['cumulative_state']==original[row['file']]['cumulative_state']
assert all(r['cumulative_state']=='NOT_REVIEWED' for r in boundary)
assert all(r['cumulative_state']!='NOT_REVIEWED' for r in cumulative if r['batch'] in core_batches)
for folder in (ROOT/'backend/src/main/java/com/halerp/backend/inventory',ROOT/'desktop/src/renderer/features/inventory'):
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
        if re.fullmatch(r'L\d+',anchor):
            assert int(anchor[1:])<=len(linked.read_text(encoding='utf-8-sig').splitlines()),(doc.name,target)
print(json.dumps(metrics,indent=2))
print('Original inventory identities, prior fields, complete Stage 4 coverage and documentation links verified.')
