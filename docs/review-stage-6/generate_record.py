"""Format the completed Stage 6 source inspection; no application execution."""
from pathlib import Path
import csv, hashlib, json, re
from collections import Counter, defaultdict

ROOT = Path(__file__).resolve().parents[2]
OUT = Path(__file__).resolve().parent
with (ROOT/'docs/review-stage-5/coverage-checklist.csv').open(encoding='utf-8-sig', newline='') as stream:
    previous = list(csv.DictReader(stream))
original = {r['file']: dict(r) for r in previous}
core = {f'B{i:03}' for i in range(67,75)} | {f'B{i:03}' for i in range(136,141)} | {f'B{i:03}' for i in range(223,227)}
java = 'backend/src/main/java/com/halerp/backend/'
desktop = 'desktop/src/renderer/'
sqlroot = 'backend/src/main/resources/db/migration/'
owned_sql = {sqlroot+p for p in ('V8__financial_ledger.sql','V9__collections_and_payments.sql','V20__treasury_foundation.sql','V21__collection_payment_treasury_integration.sql','V22__treasury_transfers.sql')}
context = {}
def add(path, ranges, purpose):
    assert path in original, path
    context[path] = (ranges, purpose)

# Exact inclusive source ranges inspected this Stage; discovery/search hits are excluded.
add(java+'report/api/ReportController.java',[(1,51)],'financial balance/risk report entrypoint, role, branch parameter and export contract context only; other report endpoints not reviewed')
add(java+'report/application/AdvancedReportService.java',[(1,6),(14,18)],'verify alleged missing reversals/settlements in financial branch-balance query; reporting module remains pending')
add(java+'onboarding/application/ImportChunkService.java',[(28,40),(66,97)],'current-account opening movement producer/customer posting boundary only; import lifecycle remains pending')
add(java+'onboarding/application/OpeningCorrectionService.java',[(1,14)],'current-account opening original/reversal ownership and sign boundary only')
add(java+'settlement/application/ProducerSettlementService.java',[(173,180),(203,215)],'only producer settlement ledger amount/reference/sign posting and reversal contract; no eligibility/calculation/lifecycle/UI review')
add(sqlroot+'V25__pilot_onboarding_and_import.sql',[(69,91)],'current-account opening type/sign/reversal constraint extension only')
add(sqlroot+'V50__phase_5f_producer_consignment_settlement.sql',[(1,37)],'settlement financial movement sign and original/reversal constraint extension only')
add(sqlroot+'V51__treasury_account_business_number.sql',[(1,12)],'previously full Stage 2 source: deliberate custom code policy and treasury numbering trigger; no new credit')
add(sqlroot+'V30__organization_business_numbering.sql',[(13,57),(99,139)],'previously reviewed atomic collection/payment/transfer allocator and immutable reference trigger context')
add(java+'sale/application/SaleService.java',[(211,337)],'previously reviewed final sale receivable equality and exact cancellation reversal; no unrelated sale findings reopened')
add(java+'receiving/application/GoodsReceiptService.java',[(232,308),(337,382)],'previously reviewed final producer payable equality and original receipt reversal boundary')
add(java+'shared/security/AccessControlService.java',[(69,103),(120,174)],'prior owner/branch assignment policy and branchScope booleans; service-entrypoint follow-up')
add(java+'shared/application/CreateSubmissionService.java',[(1,67)],'prior actor/org/operation/payload submission identity and transaction contract')
add(java+'shared/api/GlobalExceptionHandler.java',[(112,147),(162,194),(265,276),(286,299),(318,331)],'prior financial/treasury not-found, validation, conflict and safe tenant error contracts')
add(java+'audit/application/AuditService.java',[(55,80)],'MANDATORY current-org mutation audit guard context; full audit module remains pending')
add(java+'businessnumber/persistence/BusinessReferenceRepository.java',[(1,33)],'prior organization-scoped current-account/treasury source label batching')
add(desktop+'App.tsx',[(90,115)],'prior financial/treasury routes and unkeyed entity components; settlement routes discovery only')
add(desktop+'navigation.ts',[(18,26)],'prior navigation role visibility compared with actual financial/treasury controllers')
for name, length, purpose in (
    ('ConfirmDialog.tsx',56,'prior busy/confirmation component used by financial and treasury actions'),
    ('useCreateSubmission.ts',8,'prior form-owned submission object'),
    ('useSubmissionLock.ts',14,'prior synchronous duplicate-submit lock'),
    ('createSubmission.ts',20,'prior request fingerprint/key retry and pending promise behavior'),
    ('format.ts',29,'prior numeric wire/display money precision context'),
    ('UnsavedChangesContext.tsx',66,'prior dirty state, pending input and navigation guards')):
    add(desktop+'shared/'+name,[(1,length)],purpose+'; no new credit')

new, consulted, cumulative = [], [], []
overlap = 0
def old_indices(extent, length):
    if extent == 'FULL_FILE': return set(range(1,length+1))
    return {i for token in extent.split(';') if re.fullmatch(r'\d+-\d+',token)
            for i in range(int(token.split('-')[0]),int(token.split('-')[1])+1)}
for old in previous:
    row = dict(old)
    row.update(stage_6_state='',stage_6_extent='',stage_6_purpose='',stage_6_source_lines='',stage_6_sha256='')
    path = row['file']
    eligible = old['cumulative_state'] == 'NOT_REVIEWED'
    if eligible and (row['batch'] in core or path in owned_sql):
        raw = (ROOT/path).read_bytes()
        length = len(raw.decode('utf-8-sig').splitlines())
        purpose = ('financial/treasury owned SQL constraints and migration definitions, statically inspected only' if path in owned_sql else
                   'current-account/treasury desktop state, forms, labels, API contracts, actions and statements' if path.startswith('desktop/') else
                   row['review_group']+' posting, scope, amounts, lifecycle, locking and query integrity')
        row.update(stage_6_state='SOURCE_INSPECTED_STAGE_6',stage_6_extent='FULL_FILE',stage_6_purpose=purpose,
                   stage_6_source_lines=length,stage_6_sha256=hashlib.sha256(raw).hexdigest(),cumulative_state='SOURCE_INSPECTED_STAGE_6')
        earlier = set()
        for stage in range(1,6): earlier |= old_indices(old.get(f'stage_{stage}_extent',''),length)
        overlap += len(earlier)
        new.append(row)
    elif path in context:
        ranges, purpose = context[path]
        raw = (ROOT/path).read_bytes()
        length = len(raw.decode('utf-8-sig').splitlines())
        assert all(1<=lo<=hi<=length for lo,hi in ranges),(path,ranges,length)
        count = len({i for lo,hi in ranges for i in range(lo,hi+1)})
        row.update(stage_6_state='BOUNDARY_CONTEXT_STAGE_6' if eligible else 'PRIOR_REVIEW_CONTEXT_STAGE_6',
                   stage_6_extent=';'.join(f'{lo}-{hi}' for lo,hi in ranges),stage_6_purpose=purpose,
                   stage_6_source_lines=count,stage_6_sha256=hashlib.sha256(raw).hexdigest())
        consulted.append(row)
    cumulative.append(row)

fields = list(cumulative[0])
def write_csv(name, rows):
    with (OUT/name).open('w',encoding='utf-8',newline='') as stream:
        writer = csv.DictWriter(stream,fieldnames=fields)
        writer.writeheader(); writer.writerows(rows)
write_csv('coverage-checklist.csv',cumulative)
write_csv('reviewed-files.csv',new)
write_csv('context-files.csv',consulted)
counts = Counter('backend' if r['file'].startswith('backend/') else 'desktop' for r in new)
groups = defaultdict(list)
lines = Counter()
for row in new:
    groups[row['review_group']].append(row)
    lines['backend' if row['file'].startswith('backend/') else 'desktop'] += int(row['stage_6_source_lines'])
boundary = [r for r in consulted if r['stage_6_state']=='BOUNDARY_CONTEXT_STAGE_6']
prior_context = [r for r in consulted if r['stage_6_state']=='PRIOR_REVIEW_CONTEXT_STAGE_6']
prior_count = sum(r['cumulative_state']!='NOT_REVIEWED' for r in previous)
metrics = {
    'snapshot':'4c356e43d14e35093554b36e650d165703e24445','inventory_files':len(previous),
    'prior_reviewed':prior_count,'new_reviewed':len(new),'new_backend':counts['backend'],'new_desktop':counts['desktop'],
    'new_backend_java':sum(r['file'].endswith('.java') for r in new),'new_backend_sql':len(owned_sql),
    'full_file_source_lines':sum(lines.values()),'backend_lines':lines['backend'],'desktop_lines':lines['desktop'],
    'prior_partial_unique_lines_in_now_fully_reviewed_files':overlap,
    'boundary_context_files':len(boundary),'boundary_context_lines':sum(int(r['stage_6_source_lines']) for r in boundary),
    'prior_review_context_files':len(prior_context),'prior_review_context_lines':sum(int(r['stage_6_source_lines']) for r in prior_context),
    'partial_and_context_lines':sum(int(r['stage_6_source_lines']) for r in consulted),
    'cumulative_reviewed':prior_count+len(new),'remaining_not_reviewed':len(previous)-prior_count-len(new),
    'findings_by_severity':{'Critical':0,'High':0,'Medium':3,'Low':5},
    'risks_by_severity':{'Critical':0,'High':0,'Medium':1,'Low':4}
}
(OUT/'metrics.json').write_text(json.dumps(metrics,indent=2)+'\n',encoding='utf-8')
text = ['# Stage 6 files actually reviewed','',
    'Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.','',
    'Checked entries represent full-file source inspection for Stage 6, not runtime/test validation. Stage 0–5 documentation is unchanged. Every still-pending production entry in B067–B074, B136–B140 and B223–B226 was inspected, plus five owned schema migrations. V51 already has full Stage 2 credit and is context only.','',
    f'New coverage: **{len(new)} files** ({counts["backend"]} backend: 66 Java + 5 SQL; {counts["desktop"]} desktop), **{sum(lines.values()):,} physical source lines**. {overlap:,} lines in now-full files had earlier partial consultation; this Stage gives their first full-file credit.','',
    '| Review group | New files | Full-file lines |','| --- | ---: | ---: |']
for group, rows in sorted(groups.items()):
    text.append(f'| {group} | {len(rows)} | {sum(int(r["stage_6_source_lines"]) for r in rows)} |')
for group, rows in sorted(groups.items()):
    text.extend(['',f'## {group}',''])
    for row in rows:
        text.append(f'- [x] `{row["file"]}` — {row["batch"]}; {row["stage_6_source_lines"]} lines; {row["stage_6_purpose"]}.')
text.extend(['','## Context and cumulative record','',
    f'[context-files.csv](context-files.csv) records {len(boundary)} pending boundary files / {metrics["boundary_context_lines"]:,} lines and {len(prior_context)} prior-reviewed files / {metrics["prior_review_context_lines"]:,} lines: **{metrics["partial_and_context_lines"]:,} partial/context lines**. Each physical line is counted once per file this Stage; rereads and searches add no lines. Full-file coverage is excluded from context totals.','',
    'ReportController was read as financial query entrypoint context, including surrounding endpoint declarations; this grants no reporting implementation credit. AdvancedReportService was limited to financial scope/query helpers. Opening imports/corrections, audit and settlement posting snippets remain NOT_REVIEWED for their later module review. No full settlement calculation, eligibility, confirmation/reversal lifecycle or settlement UI review occurred. V25/V50 remain mixed boundary migrations, not full inspections.','',
    'Physical lines include blanks/comments and long minified Java/TSX statements. Counts measure text, not logical statement count or complexity. Inclusive ranges and SHA-256 hashes make the record reproducible without running application code.','',
    f'Cumulative full-file coverage: **{metrics["cumulative_reviewed"]} / {len(previous)}**; **NOT_REVIEWED: {metrics["remaining_not_reviewed"]}**. [coverage-checklist.csv](coverage-checklist.csv) preserves all original identities, batches and Stage 1–5 fields. [reviewed-files.csv](reviewed-files.csv) lists only new full-file inspections.',''])
(OUT/'FILES_REVIEWED.md').write_text('\n'.join(text),encoding='utf-8')

# Documentation consistency checks only, never application tests.
with (ROOT/'docs/review-stage-0/review-batches.csv').open(encoding='utf-8-sig',newline='') as stream:
    inventory = {r['file']:r for r in csv.DictReader(stream)}
assert len(cumulative)==len(inventory)==1107
assert {r['file'] for r in cumulative}==set(inventory)
assert all(r['batch']==inventory[r['file']]['batch'] for r in cumulative)
assert prior_count==503 and len(new)==91 and counts=={'backend':71,'desktop':20}
assert len(new)==len({r['file'] for r in new})
assert set(context)=={r['file'] for r in consulted}
for row in cumulative:
    for key, value in original[row['file']].items():
        if key!='cumulative_state': assert row[key]==value,(row['file'],key)
    if row not in new: assert row['cumulative_state']==original[row['file']]['cumulative_state']
assert all(r['cumulative_state']=='NOT_REVIEWED' for r in boundary)
assert all(r['cumulative_state']!='NOT_REVIEWED' for r in cumulative if r['batch'] in core)
by_path={r['file']:r for r in cumulative}
for folder in (ROOT/'backend/src/main/java/com/halerp/backend/financial',ROOT/'backend/src/main/java/com/halerp/backend/treasury',ROOT/'desktop/src/renderer/features/currentAccounts',ROOT/'desktop/src/renderer/features/treasury'):
    for path in folder.rglob('*'):
        if path.is_file():
            relative=path.relative_to(ROOT).as_posix()
            assert relative in original,relative
            assert by_path[relative]['cumulative_state']!='NOT_REVIEWED',relative
for doc in OUT.glob('*.md'):
    for target in re.findall(r'\[[^\]]+\]\(([^)]+)\)',doc.read_text(encoding='utf-8')):
        relative,_,anchor=target.partition('#')
        linked=(OUT/relative).resolve()
        assert linked.is_file(),(doc.name,target)
        if re.fullmatch(r'L\d+',anchor):
            assert int(anchor[1:])<=len(linked.read_text(encoding='utf-8-sig').splitlines()),(doc.name,target)
report = (OUT/'README.md').read_text(encoding='utf-8')
confirmed = re.findall(r'^### (S6-C\d+) — (Critical|High|Medium|Low):',report,re.M)
risks = re.findall(r'\*\*(S6-R\d+) / (Critical|High|Medium|Low) —',report)
assert {code for code,_ in confirmed}=={f'S6-C{i}' for i in range(1,9)}
assert {code for code,_ in risks}=={f'S6-R{i}' for i in range(1,6)}
assert Counter(severity for _,severity in confirmed)=={k:v for k,v in metrics['findings_by_severity'].items() if v}
assert Counter(severity for _,severity in risks)=={k:v for k,v in metrics['risks_by_severity'].items() if v}
print(json.dumps(metrics,indent=2))
print('Stage 0 identities, prior ledger fields, all Stage 6 owned sources, documentation links and finding counts verified.')
