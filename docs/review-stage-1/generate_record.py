"""Write the Stage 1 record from explicitly inspected Stage 0 checklist entries.

This does not discover review scope, review code automatically, or change Stage 0.
"""
from pathlib import Path
import csv
import hashlib
from collections import Counter, defaultdict

root = Path(__file__).resolve().parents[2]
output = root / 'docs/review-stage-1'
with (root / 'docs/review-stage-0/review-batches.csv').open(encoding='utf-8-sig', newline='') as stream:
    entries = list(csv.DictReader(stream))

complete_batches = ({f'B{i:03}' for i in range(1, 17)}
    | {f'B{i:03}' for i in range(22, 26)}
    | {f'B{i:03}' for i in range(184, 203)}
    | {'B204', 'B215'}
    | {f'B{i:03}' for i in range(216, 221)}
    | {f'B{i:03}' for i in range(227, 232)})

backend_prefix = 'backend/src/main/java/com/halerp/backend/'
desktop_prefix = 'desktop/src/renderer/features/'
supplemental = {backend_prefix + file for file in [
    'platform/api/PlatformAuthController.java',
    'platform/api/PlatformOrganizationController.java',
    'platform/api/PlatformSubscriptionController.java',
    'platform/api/PlatformSubscriptionOrderController.java',
    'platform/api/dto/PlatformOrganizationDetailResponse.java',
    'platform/api/dto/PlatformOrganizationResponse.java',
    'platform/api/dto/PlatformProvisioningRequest.java',
    'platform/api/dto/PlatformProvisioningResponse.java',
    'platform/application/PlatformAdminInitializer.java',
    'platform/application/PlatformOrganizationService.java',
    'platform/application/PlatformProvisioningService.java',
    'platform/application/PlatformProvisioningConflictException.java',
    'platform/domain/PlatformUser.java',
    'platform/persistence/PlatformUserRepository.java',
]} | {desktop_prefix + file for file in [
    'definitions/api.ts', 'definitions/types.ts', 'definitions/shared.tsx',
    'definitions/DefinitionsTabs.tsx', 'definitions/DefinitionsLandingPage.tsx',
    'definitions/OrganizationStructurePages.tsx',
    'platform/api.ts', 'platform/PlatformOrganizationCreatePage.tsx',
    'platform/PlatformOrganizationDetailPage.tsx', 'platform/PlatformOrganizationsPage.tsx',
]}
assert supplemental <= {entry['file'] for entry in entries}

records = []
for entry in entries:
    inspected = entry['batch'] in complete_batches or entry['file'] in supplemental
    path = root / entry['file']
    records.append({
        'batch': entry['batch'], 'review_group': entry['group'], 'file': entry['file'],
        'stage_0_state': entry['review'],
        'stage_1_state': 'SOURCE_INSPECTED_STAGE_1' if inspected else 'NOT_REVIEWED_STAGE_1',
        'inspection_extent': 'entire file; Stage 1 foundation/authorization scope' if inspected else '',
        'validation': 'static source only; no runtime validation' if inspected else '',
        'source_lines': len(path.read_text(encoding='utf-8-sig').splitlines()) if inspected else '',
        'sha256': hashlib.sha256(path.read_bytes()).hexdigest() if inspected else '',
    })

def write_csv(name, rows):
    with (output / name).open('w', encoding='utf-8', newline='') as stream:
        writer = csv.DictWriter(stream, fieldnames=list(records[0]))
        writer.writeheader()
        writer.writerows(rows)

reviewed = [r for r in records if r['stage_1_state'] == 'SOURCE_INSPECTED_STAGE_1']
write_csv('coverage-checklist.csv', records)
write_csv('reviewed-files.csv', reviewed)
groups = defaultdict(list)
for row in reviewed:
    groups[row['review_group']].append(row)
lines = ['# Files actually inspected in Stage 1', '',
    'Authoritative file identities and batch assignments come from Stage 0. Every checked entry below had its entire source text inspected for this Stage. This is not runtime validation or a review of all business behavior in a mixed-purpose file. Files imported or referenced by these sources are not implicitly covered.', '',
    f'Total: **{len(reviewed)}** files; **{sum(r["file"].startswith("backend/") for r in reviewed)}** backend and **{sum(r["file"].startswith("desktop/") for r in reviewed)}** desktop. **{len(records)-len(reviewed)}** other Stage 0 entries remain unreviewed in this Stage.', '',
    'The full 1,107-entry checklist is in `coverage-checklist.csv`; the inspected subset, source line counts and SHA-256 snapshots are in `reviewed-files.csv`. Stage 0 files have not been rewritten.', '',
    '| Stage 0 review group | Inspected files | Lines |', '| --- | ---: | ---: |']
for group, rows in sorted(groups.items()):
    lines.append(f'| {group} | {len(rows)} | {sum(r["source_lines"] for r in rows)} |')
lines += ['', '## Batch completion', '',
    'Complete Stage 1 batches: ' + ', '.join(sorted(complete_batches)) + '.', '',
    'Supplemental files are individual entries in B017–B021, B146–B149, B170 and B172. Those batches remain partially reviewed; their other files are not covered.', '']
for group, rows in sorted(groups.items()):
    lines += ['## ' + group, '']
    for row in rows:
        lines.append(f'- [x] `{row["batch"]}` [{row["file"]}](../../{row["file"]}) — entire source inspected, Stage 1 scope.')
    lines.append('')
(output / 'FILES_REVIEWED.md').write_text('\n'.join(lines), encoding='utf-8')
print(f'Inspected {len(reviewed)} files; {len(records)-len(reviewed)} not reviewed; {sum(r["source_lines"] for r in reviewed)} inspected source lines.')

# Documentation integrity only; no application code or tests are executed.
assert len(records) == 1107 and len({r['file'] for r in records}) == 1107
assert len(reviewed) == 207
assert Counter(r['file'].split('/')[0] for r in reviewed) == {'backend': 129, 'desktop': 78}
for name in ('README.md', 'FILES_REVIEWED.md'):
    import re
    for target in re.findall(r'\]\(([^)]+)\)', (output / name).read_text(encoding='utf-8')):
        assert (output / target).resolve().is_file(), (name, target)
print('Coverage identities, counts and documentation links verified.')
