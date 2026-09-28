"""Format completed Stage 7 text inspection; never execute application code."""
from pathlib import Path
from collections import Counter, defaultdict
import csv, hashlib, json, re

ROOT = Path(__file__).resolve().parents[2]
OUT = Path(__file__).resolve().parent
with (ROOT / 'docs/review-stage-6/coverage-checklist.csv').open(encoding='utf-8-sig', newline='') as stream:
    previous = list(csv.DictReader(stream))
original = {row['file']: dict(row) for row in previous}
core = {'B075', 'B076', 'B077', 'B078', 'B212', 'B213', 'B214'}
java = 'backend/src/main/java/com/halerp/backend/'
desktop = 'desktop/src/renderer/'
sql = 'backend/src/main/resources/db/migration/'
owned_sql = {sql + 'V50__phase_5f_producer_consignment_settlement.sql'}
context = {}

def add(path, ranges, purpose):
    assert path in original, path
    context[path] = (ranges, purpose)

# Only inclusive physical ranges actually read; searches and discovery add no credit.
add(java+'inventory/domain/Lot.java', [(29,56),(87,145)], 'direct and transferred consignment ownership, sourceLot ancestry and provenance; prior Stage 4 full coverage')
add(java+'inventory/application/StockTransferService.java', [(12,12)], 'actual destination-lot creation/allocation handoff; one long physical source line, prior Stage 4 coverage')
add(java+'sale/domain/SaleItemLotAllocation.java', [(1,37)], 'actual consumed lot and immutable allocation quantity; prior Stage 5 coverage')
add(java+'sale/persistence/SaleItemLotAllocationRepository.java', [(1,15)], 'allocation fetch contract, entity graph, absence of sale/allocation locks or ordering; prior Stage 5 coverage')
add(java+'sale/persistence/SaleRepository.java', [(28,33)], 'verify actual pessimistic sale lifecycle lock used by cancellation; prior Stage 5 coverage')
add(java+'sale/application/SaleService.java', [(224,251),(285,367),(450,462)], 'sale monetary basis, cancellation hook/order, actual FIFO lot identity and scope; no full sale rereview')
add(java+'sale/api/dto/CreateSaleItemRequest.java', [(1,17)], 'legal source quantity/price precision for cent divergence and price-display examples; prior Stage 5 coverage')
add(java+'financial/application/FinancialLedgerService.java', [(26,106)], 'producer settlement posting sign, source uniqueness, account resolution and exact original reversal; prior Stage 6 coverage')
add(java+'financial/application/FinancialQueryService.java', [(105,151)], 'current-account statements/balances include settlement and reversal movements; prior Stage 6 coverage')
add(java+'financial/persistence/FinancialMovementRepository.java', [(20,46),(61,72)], 'all-type scoped producer balance and statement queries; prior Stage 6 coverage')
add(java+'financial/persistence/FinancialAccountStore.java', [(15,32)], 'organization/party/type account upsert; prior Stage 6 coverage')
add(java+'report/application/AdvancedReportService.java', [(4,5),(14,16)], 'only branch financial balance source whitelist and scope, Stage 6 C1 follow-up; reporting remains pending')
add(java+'shared/security/AccessControlService.java', [(81,96),(149,175)], 'established organization/branch assignment and SUPER_ADMIN policy; prior Stage 1 coverage')
add(java+'shared/security/CurrentUser.java', [(1,45)], 'authenticated principal and selected current organization context; prior Stage 1 coverage')
add(java+'shared/api/GlobalExceptionHandler.java', [(150,161),(383,431)], 'settlement-specific conflict/state errors, safe SQL error and generic 500 mapping; prior Stage 1 coverage')
add(java+'organization/persistence/BranchRepository.java', [(29,39)], 'draft creation branch pessimistic lock; prior Stage 1 coverage')
add(java+'organization/domain/Branch.java', [(110,124)], 'COMMISSION_AGENT operating mode policy; prior Stage 1 coverage')
add(java+'audit/application/AuditService.java', [(55,66)], 'MANDATORY organization-scoped audit participates in settlement transaction; audit module remains pending')
add(sql+'V17__stock_transfers.sql', [(1,20)], 'transfer schema ancestry/allocation provenance; prior Stage 4 coverage')
add(sql+'V40__hks_phase_1_domain_foundation.sql', [(137,170)], 'lot origin SQL rule requires transfer producer/consignment-receipt fields null; full HKS migration remains pending')
add(sql+'V52__einvoice_izibiz_phase_1.sql', [(90,101)], 'later audit entity constraint preserves settlement entity; full e-invoice migration remains pending')
add(desktop+'App.tsx', [(102,108)], 'unkeyed settlement list/detail routes; prior Stage 1 coverage')
add(desktop+'features/currentAccounts/components/AccountDetailPage.tsx', [(111,118)], 'producer account settlement entry link visibility; prior Stage 6 coverage')
add(desktop+'features/currentAccounts/format.ts', [(9,17)], 'missing settlement movement labels, Stage 6 C2 follow-up')
add(desktop+'features/currentAccounts/types.ts', [(1,15)], 'missing settlement movement enum variants, Stage 6 C2 follow-up')
add(desktop+'features/currentAccounts/components/FinancialMovementTable.tsx', [(7,16)], 'current-account direct movement label lookup, Stage 6 C2 follow-up')
add(desktop+'shared/format.ts', [(6,20)], 'two-decimal money versus four-decimal unit price formatter; prior shared coverage')
add(desktop+'shared/useSubmissionLock.ts', [(1,14)], 'synchronous draft-create submit lock; prior shared coverage')

new, consulted, cumulative = [], [], []
overlap = 0

def old_indices(extent, length):
    if extent == 'FULL_FILE':
        return set(range(1, length+1))
    return {i for token in extent.split(';') if re.fullmatch(r'\d+-\d+', token)
            for i in range(int(token.split('-')[0]), int(token.split('-')[1])+1)}

for old in previous:
    row = dict(old)
    row.update(stage_7_state='', stage_7_extent='', stage_7_purpose='', stage_7_source_lines='', stage_7_sha256='')
    path = row['file']
    pending = old['cumulative_state'] == 'NOT_REVIEWED'
    if pending and (row['batch'] in core or path in owned_sql):
        raw = (ROOT/path).read_bytes()
        length = len(raw.decode('utf-8-sig').splitlines())
        purpose = ('entire settlement schema, ledger/audit extensions, number allocation, checks and triggers; static SQL inspection only' if path in owned_sql else
                   'settlement list/new/detail state, inputs, API/types, actions and current-account links' if path.startswith('desktop/') else
                   row['review_group']+' eligibility, claims, lifecycle, scope, arithmetic, persistence and errors')
        row.update(stage_7_state='SOURCE_INSPECTED_STAGE_7', stage_7_extent='FULL_FILE', stage_7_purpose=purpose,
                   stage_7_source_lines=length, stage_7_sha256=hashlib.sha256(raw).hexdigest(), cumulative_state='SOURCE_INSPECTED_STAGE_7')
        earlier = set()
        for stage in range(1,7):
            earlier |= old_indices(old.get(f'stage_{stage}_extent',''), length)
        overlap += len(earlier)
        new.append(row)
    elif path in context:
        ranges, purpose = context[path]
        raw = (ROOT/path).read_bytes()
        length = len(raw.decode('utf-8-sig').splitlines())
        assert all(1 <= lo <= hi <= length for lo,hi in ranges), (path,ranges,length)
        count = len({i for lo,hi in ranges for i in range(lo,hi+1)})
        row.update(stage_7_state='BOUNDARY_CONTEXT_STAGE_7' if pending else 'PRIOR_REVIEW_CONTEXT_STAGE_7',
                   stage_7_extent=';'.join(f'{lo}-{hi}' for lo,hi in ranges), stage_7_purpose=purpose,
                   stage_7_source_lines=count, stage_7_sha256=hashlib.sha256(raw).hexdigest())
        consulted.append(row)
    cumulative.append(row)

fields = list(cumulative[0])
def write_csv(name, rows):
    with (OUT/name).open('w',encoding='utf-8',newline='') as stream:
        writer = csv.DictWriter(stream,fieldnames=fields)
        writer.writeheader()
        writer.writerows(rows)

write_csv('coverage-checklist.csv', cumulative)
write_csv('reviewed-files.csv', new)
write_csv('context-files.csv', consulted)
counts = Counter('backend' if row['file'].startswith('backend/') else 'desktop' for row in new)
groups = defaultdict(list)
lines = Counter()
for row in new:
    groups[row['review_group']].append(row)
    lines['backend' if row['file'].startswith('backend/') else 'desktop'] += int(row['stage_7_source_lines'])
boundary = [r for r in consulted if r['stage_7_state']=='BOUNDARY_CONTEXT_STAGE_7']
prior_context = [r for r in consulted if r['stage_7_state']=='PRIOR_REVIEW_CONTEXT_STAGE_7']
prior_count = sum(row['cumulative_state']!='NOT_REVIEWED' for row in previous)
metrics = {
    'snapshot':'4c356e43d14e35093554b36e650d165703e24445', 'inventory_files':len(previous),
    'prior_reviewed':prior_count, 'new_reviewed':len(new), 'new_backend':counts['backend'], 'new_desktop':counts['desktop'],
    'new_backend_java':sum(row['file'].endswith('.java') for row in new), 'new_backend_sql':len(owned_sql),
    'full_file_source_lines':sum(lines.values()), 'backend_lines':lines['backend'], 'desktop_lines':lines['desktop'],
    'prior_partial_unique_lines_in_now_fully_reviewed_files':overlap,
    'boundary_context_files':len(boundary), 'boundary_context_lines':sum(int(row['stage_7_source_lines']) for row in boundary),
    'prior_review_context_files':len(prior_context), 'prior_review_context_lines':sum(int(row['stage_7_source_lines']) for row in prior_context),
    'partial_and_context_lines':sum(int(row['stage_7_source_lines']) for row in consulted),
    'supporting_business_document_lines':54,
    'cumulative_reviewed':prior_count+len(new), 'remaining_not_reviewed':len(previous)-prior_count-len(new),
    'findings_by_severity':{'Critical':0,'High':0,'Medium':2,'Low':4},
    'risks_by_severity':{'Critical':0,'High':0,'Medium':1,'Low':3}
}
(OUT/'metrics.json').write_text(json.dumps(metrics,indent=2)+'\n',encoding='utf-8')
text = ['# Stage 7 files actually reviewed', '',
    'Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.', '',
    'Checked entries mean full-file static source inspection. They do not mean runtime, legal or accounting-policy validation. Every pending production entry in B075–B078 and B212–B214 was inspected, plus all of V50. Stage 0–6 records are unchanged.', '',
    f'New coverage: **{len(new)} files** ({counts["backend"]} backend: 21 Java + 1 SQL; {counts["desktop"]} desktop), **{sum(lines.values()):,} physical source lines**. {overlap} lines in these files were previously consulted partially; this is their first full-file credit.', '',
    '| Review group | Newly reviewed | Full-file lines |','| --- | ---: | ---: |']
for group, rows in sorted(groups.items()):
    text.append(f'| {group} | {len(rows)} | {sum(int(row["stage_7_source_lines"]) for row in rows)} |')
for group, rows in sorted(groups.items()):
    text.extend(['',f'## {group}',''])
    for row in rows:
        text.append(f'- [x] `{row["file"]}` — {row["batch"]}; {row["stage_7_source_lines"]} lines; {row["stage_7_purpose"]}.')
text.extend(['','## Context and cumulative record','',
    f'[context-files.csv](context-files.csv) records **{metrics["partial_and_context_lines"]:,} partial/context physical lines**: {len(boundary)} pending boundary files / {metrics["boundary_context_lines"]} lines and {len(prior_context)} previously reviewed files / {metrics["prior_review_context_lines"]} lines. Inclusive ranges count each physical line once per file this Stage. Searches, rereads and full-file Stage 7 coverage add no context lines.', '',
    'AuditService, AdvancedReportService and mixed V40/V52 migrations remain NOT_REVIEWED. Only their settlement-facing snippets were inspected. Prior security/organization/inventory/sale/financial/current-account/shared sources receive no new full-file credit. All settlement sources and V50 were read entirely even if earlier stages had partial consultation.', '',
    'Supporting business documentation: docs/domain/TRADER_COMMISSION_AGENT_ANALYSIS.md lines 224–237 and 269–278 (24 lines); docs/domain/REGULATORY_ASSUMPTIONS.md lines 108–137 (30 lines). These 54 lines are separate from production source totals and grant no coverage credit. Prior-stage reports/ledgers were consulted as the authoritative record; those administrative reads are not source inspection counts.', '',
    'Physical source lines include blanks/comments and long minified statements. SHA-256 hashes identify the inspected snapshot. Neither line count nor a checked file implies every runtime behavior is established.', '',
    f'Cumulative full-file coverage: **{metrics["cumulative_reviewed"]} / {len(previous)}**; **NOT_REVIEWED: {metrics["remaining_not_reviewed"]}**. [coverage-checklist.csv](coverage-checklist.csv) preserves Stage 0 identities/batches and every Stage 1–6 field; only Stage 7 full inspections advance cumulative_state. [reviewed-files.csv](reviewed-files.csv) contains only the 25 new full-file inspections.',''])
(OUT/'FILES_REVIEWED.md').write_text('\n'.join(text),encoding='utf-8')

# Documentation/ledger consistency checks only; not application tests.
with (ROOT/'docs/review-stage-0/review-batches.csv').open(encoding='utf-8-sig',newline='') as stream:
    inventory = {row['file']:row for row in csv.DictReader(stream)}
assert len(cumulative)==len(inventory)==1107
assert set(original)==set(inventory)=={row['file'] for row in cumulative}
assert all(row['batch']==inventory[row['file']]['batch'] for row in cumulative)
assert prior_count==594 and len(new)==25 and counts=={'backend':22,'desktop':3}
assert len(new)==len({row['file'] for row in new})
assert set(context)=={row['file'] for row in consulted}
for row in cumulative:
    for key, value in original[row['file']].items():
        if key!='cumulative_state':
            assert row[key]==value, (row['file'],key)
    if row not in new:
        assert row['cumulative_state']==original[row['file']]['cumulative_state']
assert all(row['cumulative_state']=='NOT_REVIEWED' for row in boundary)
assert all(row['cumulative_state']!='NOT_REVIEWED' for row in cumulative if row['batch'] in core)
by_path = {row['file']:row for row in cumulative}
for folder in (ROOT/(java+'settlement'), ROOT/(desktop+'features/settlement')):
    for path in folder.rglob('*'):
        if path.is_file():
            relative = path.relative_to(ROOT).as_posix()
            assert relative in original, relative
            assert by_path[relative]['cumulative_state']!='NOT_REVIEWED', relative
for doc in OUT.glob('*.md'):
    for target in re.findall(r'\[[^\]]+\]\(([^)]+)\)',doc.read_text(encoding='utf-8')):
        relative, _, anchor = target.partition('#')
        linked = (OUT/relative).resolve()
        assert linked.is_file(), (doc.name,target)
        if re.fullmatch(r'L\d+',anchor):
            assert int(anchor[1:])<=len(linked.read_text(encoding='utf-8-sig').splitlines()), (doc.name,target)
report = (OUT/'README.md').read_text(encoding='utf-8')
confirmed = re.findall(r'^### (S7-C\d+) — (Critical|High|Medium|Low):',report,re.M)
risks = re.findall(r'\*\*(S7-R\d+) / (Critical|High|Medium|Low) —',report)
assert {code for code,_ in confirmed}=={f'S7-C{i}' for i in range(1,7)}
assert {code for code,_ in risks}=={f'S7-R{i}' for i in range(1,5)}
assert Counter(severity for _,severity in confirmed)=={key:value for key,value in metrics['findings_by_severity'].items() if value}
assert Counter(severity for _,severity in risks)=={key:value for key,value in metrics['risks_by_severity'].items() if value}
print(json.dumps(metrics,indent=2))
print('Stage 0 identities, prior ledger fields, settlement owned-file completeness, source ranges, documentation links and finding counts verified.')
