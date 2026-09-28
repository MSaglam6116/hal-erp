"""Format the explicit Stage 2 inspection manifest; never run application code."""
from pathlib import Path
import csv, hashlib, json, re
from collections import Counter, defaultdict

ROOT = Path(__file__).resolve().parents[2]
OUT = Path(__file__).resolve().parent
with (ROOT / 'docs/review-stage-1/coverage-checklist.csv').open(encoding='utf-8-sig', newline='') as f:
    prior = list(csv.DictReader(f))

# These batches were read in full, including exceptions, DTOs and enums.
core_batches = {f'B{i:03}' for i in range(26, 46)}
desktop = '''features/definitions/CustomerRiskPanel.tsx
features/definitions/PartyPages.tsx
features/definitions/ProductPages.tsx
features/definitions/CommercialRulePages.tsx
features/parties/PartySelector.tsx
features/products/catalog.ts
features/products/OfficialCatalogGroups.tsx
features/products/ProductSelector.tsx
features/products/ProductThumbnail.tsx
features/products/OfficialCatalogPage.tsx
features/sales/api.ts
features/sales/types.ts
features/sales/components/SaleForm.tsx
features/sales/components/SaleItemsEditor.tsx
features/sales/NewSalePage.tsx
features/sales/EditSalePage.tsx
features/receiving/api.ts
features/receiving/types.ts
features/receiving/components/GoodsReceiptForm.tsx
features/receiving/components/ReceiptItemsEditor.tsx
features/receiving/NewGoodsReceiptPage.tsx
features/receiving/EditGoodsReceiptPage.tsx
features/receiving/format.ts'''.splitlines()
sql = '''V3__producer_and_product.sql
V6__customer.sql
V10__commercial_calculation_foundation.sql
V12__dynamic_commercial_rules.sql
V19__draft_manual_commercial_rule_selections.sql
V23__customer_risk_management.sql
V26__product_catalog_v2.sql
V30__organization_business_numbering.sql
V31__legacy_receiving_lot_counter.sql
V32__official_product_catalog.sql
V33__seed_official_teblig_catalog.sql
V36__official_catalog_default_active.sql
V37__complete_official_catalog_materialization.sql
V51__treasury_account_business_number.sql'''.splitlines()
supplement = {f'desktop/src/renderer/{p}': 'desktop workflow/selector support' for p in desktop}
supplement.update({f'backend/src/main/resources/db/migration/{p}': 'schema/numbering/catalog support (SQL source only)' for p in sql})
for module, names in [('sale', ['CreateSaleRequest', 'UpdateSaleRequest', 'CreateSaleItemRequest']), ('receiving', ['CreateGoodsReceiptRequest', 'UpdateGoodsReceiptRequest', 'CreateGoodsReceiptItemRequest'])]:
    for name in names:
        supplement[f'backend/src/main/java/com/halerp/backend/{module}/api/dto/{name}.java'] = 'operational request contract for master-data/rule inputs'

# Only these ranges were traced; all of these files remain unreviewed as whole files.
partial = {
 'backend/src/main/java/com/halerp/backend/sale/application/SaleService.java': [(97,179),(199,267),(396,457),(473,487)],
 'backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptService.java': [(108,201),(238,292),(407,453)],
 'backend/src/main/java/com/halerp/backend/sale/api/SaleController.java': [(27,34)],
 'backend/src/main/java/com/halerp/backend/receiving/api/GoodsReceiptController.java': [(28,35)],
 'desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx': [(75,163)],
 'desktop/src/renderer/features/inventory/StockTransferFormPage.tsx': [(46,46)],
 'desktop/src/renderer/features/inventory/NewStockAdjustmentPage.tsx': [(86,86)],
}
context = {
 'desktop/src/renderer/App.tsx': 'route ancestry 70-136 and tenant/party wrappers 181-188; prior Stage 1 inspection retained',
 'desktop/src/renderer/routes/AppShell.tsx': 'full reread to verify unkeyed Outlet at 141; prior Stage 1 inspection retained',
 'desktop/src/renderer/navigation.ts': 'definition navigation entries; prior Stage 1 inspection retained',
 'desktop/src/renderer/features/definitions/api.ts': 'full reread of relevant contracts; prior Stage 1 inspection retained',
 'desktop/src/renderer/features/definitions/types.ts': 'full reread; prior Stage 1 inspection retained',
 'desktop/src/renderer/features/definitions/shared.tsx': 'full reread; prior Stage 1 inspection retained',
 'desktop/src/renderer/features/definitions/DefinitionsTabs.tsx': 'full reread; prior Stage 1 inspection retained',
 'desktop/src/renderer/features/definitions/DefinitionsLandingPage.tsx': 'full reread; prior Stage 1 inspection retained',
 'desktop/src/renderer/shared/documentMath.ts': 'full reread of decimal helpers; prior Stage 1 inspection retained',
 'backend/src/main/java/com/halerp/backend/platform/application/PlatformProvisioningService.java': 'materialization call at 79; prior Stage 1 inspection retained',
 'backend/src/main/resources/db/migration/V29__protect_catalog_first_sale_and_commercial_snapshots.sql': 'consulted to disambiguate subscription catalog from operational product catalog; excluded from Stage 2 coverage',
}
new = []
known = {r['file'] for r in prior}
assert set(supplement) | set(partial) | set(context) <= known
prior_count = sum(r['stage_1_state'] == 'SOURCE_INSPECTED_STAGE_1' for r in prior)
for old in prior:
    r = dict(old)
    path = r['file']
    previously = r['stage_1_state'] == 'SOURCE_INSPECTED_STAGE_1'
    full = r['batch'] in core_batches or path in supplement
    assert not (full and previously), path
    r.update(stage_2_state='NOT_REVIEWED_STAGE_2', stage_2_extent='', stage_2_purpose='', stage_2_source_lines='', stage_2_sha256='', cumulative_state='SOURCE_INSPECTED_STAGE_1' if previously else 'NOT_REVIEWED')
    if full:
        raw = (ROOT / path).read_bytes()
        lines = len(raw.decode('utf-8-sig').splitlines())
        r.update(stage_2_state='SOURCE_INSPECTED_STAGE_2', stage_2_extent='FULL_FILE', stage_2_purpose=supplement.get(path, 'Stage 2 core module'), stage_2_source_lines=lines, stage_2_sha256=hashlib.sha256(raw).hexdigest(), cumulative_state='SOURCE_INSPECTED_STAGE_2')
        new.append(r)
    elif path in partial:
        ranges = partial[path]
        covered = {i for lo, hi in ranges for i in range(lo,hi+1)}
        r.update(stage_2_state='PARTIALLY_CONSULTED_STAGE_2', stage_2_extent=';'.join(f'{lo}-{hi}' for lo,hi in ranges), stage_2_purpose='master-data/rule caller trace only; whole module review deferred', stage_2_source_lines=len(covered))
    elif path in context:
        r.update(stage_2_state='CONTEXT_ONLY_STAGE_2', stage_2_extent=context[path], stage_2_purpose='not counted as a new Stage 2 review')
    old.clear(); old.update(r)

fields = list(prior[0])
def write_csv(name, rows, columns=fields):
    with (OUT / name).open('w', encoding='utf-8', newline='') as f:
        writer = csv.DictWriter(f, fieldnames=columns)
        writer.writeheader(); writer.writerows(rows)
write_csv('coverage-checklist.csv', prior)
write_csv('reviewed-files.csv', new)
write_csv('context-files.csv', [r for r in prior if r['stage_2_state'] in {'PARTIALLY_CONSULTED_STAGE_2','CONTEXT_ONLY_STAGE_2'}])
groups = defaultdict(list)
for r in new:
    path = r['file']
    group = 'backend schema/numbering/catalog SQL' if '/db/migration/' in path else ('backend operational request DTO support' if r['stage_2_purpose'].startswith('operational request') else ('backend ' + path.split('/backend/')[1].split('/')[0] if path.startswith('backend/') else 'desktop ' + path.split('/renderer/')[1].split('/')[1]))
    groups[group].append(r)
counts = Counter('backend' if r['file'].startswith('backend/') else 'desktop' for r in new)
lines = Counter()
for r in new:
    lines['backend' if r['file'].startswith('backend/') else 'desktop'] += int(r['stage_2_source_lines'])
metrics = {'inventory_files': len(prior), 'prior_reviewed': prior_count, 'new_reviewed': len(new), 'new_backend':counts['backend'], 'new_desktop':counts['desktop'], 'new_backend_java':sum(r['file'].endswith('.java') for r in new), 'new_backend_sql':len(sql), 'new_source_lines':sum(lines.values()), 'backend_lines':lines['backend'], 'desktop_lines':lines['desktop'], 'cumulative_reviewed':prior_count+len(new), 'remaining_not_reviewed':len(prior)-prior_count-len(new), 'partial_caller_files':len(partial), 'partial_caller_lines':sum(int(r['stage_2_source_lines']) for r in prior if r['stage_2_state']=='PARTIALLY_CONSULTED_STAGE_2'), 'findings_by_severity':{'Critical':0,'High':0,'Medium':1,'Low':6}}
(OUT/'metrics.json').write_text(json.dumps(metrics, indent=2)+'\n', encoding='utf-8')
text = ['# Stage 2 files actually reviewed', '', 'Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.', '', 'Checked entries below mean the full production file was source-inspected in Stage 2. This does not mean tests passed, runtime behavior was validated, or every downstream business module was reviewed. Stage 1 files are not recounted.', '', f"New files: **{len(new)}** ({counts['backend']} backend, {counts['desktop']} desktop); **{sum(lines.values()):,} physical source lines**, including blanks/comments and seeded SQL rows. Repeated reads count once.", '', '| Review group | Files | Source lines |', '| --- | ---: | ---: |']
for group, rows in sorted(groups.items()):
    text.append(f'| {group} | {len(rows)} | {sum(int(r["stage_2_source_lines"]) for r in rows)} |')
for group, rows in sorted(groups.items()):
    text.extend(['',f'## {group}', ''])
    text.extend(f'- [x] `{r["file"]}` — {r["batch"]}; {r["stage_2_source_lines"]} lines.' for r in rows)
text.extend(['', '## Context and incomplete caller inspections', '', 'See [context-files.csv](context-files.csv) for exact ranges/purpose. Partial callers retain cumulative `NOT_REVIEWED`; previously inspected Stage 1 files retain their prior state. V29 was consulted only to identify an unrelated subscription-catalog migration and was excluded.', '', 'The cumulative checklist is an overlay on the unchanged Stage 1 record and unchanged Stage 0 inventory. Unlisted/discovered files were not promoted to reviewed.', ''])
(OUT/'FILES_REVIEWED.md').write_text('\n'.join(text), encoding='utf-8')
print(json.dumps(metrics, indent=2))

# Documentation consistency only: no application import, execution or test.
with (ROOT/'docs/review-stage-0/review-batches.csv').open(encoding='utf-8-sig', newline='') as f:
    authoritative = {r['file']: r for r in csv.DictReader(f)}
assert len(authoritative) == len(prior) == 1107
assert {r['file'] for r in prior} == set(authoritative)
assert all(r['batch'] == authoritative[r['file']]['batch'] for r in prior)
assert len(new) == len({r['file'] for r in new}) == 145
assert all(r['cumulative_state'] == 'NOT_REVIEWED' for r in prior if r['file'] in partial)
with (ROOT/'docs/review-stage-1/coverage-checklist.csv').open(encoding='utf-8-sig', newline='') as f:
    unchanged_prior = {r['file']: r for r in csv.DictReader(f)}
assert all(all(r[k] == value for k,value in unchanged_prior[r['file']].items()) for r in prior)
for doc in ('README.md', 'FLOW_TRACE.md', 'FILES_REVIEWED.md'):
    file = OUT/doc
    if not file.exists():
        continue
    for target in re.findall(r'\[[^\]]+\]\(([^)]+)\)', file.read_text(encoding='utf-8')):
        relative, _, anchor = target.partition('#')
        linked = (OUT/relative).resolve()
        assert linked.is_file(), (doc, target)
        if re.fullmatch(r'L\d+', anchor):
            assert int(anchor[1:]) <= len(linked.read_text(encoding='utf-8-sig').splitlines()), (doc,target)
print('Documentation links, counts, original inventory identities and preserved Stage 1 fields verified.')
