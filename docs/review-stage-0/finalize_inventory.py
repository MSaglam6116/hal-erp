"""Produce planning documents offline, without executing application code."""
import csv,json,re,collections
from pathlib import Path
OUT=Path(__file__).resolve().parent
ROOT=OUT.parents[1]
d=json.loads((OUT/'inventory.json').read_text(encoding='utf-8'));s=d['summary']
def table(headers,rows):
    return '| '+' | '.join(headers)+' |\n| '+' | '.join('---' for _ in headers)+' |\n'+''.join('| '+' | '.join(str(v).replace('|','\\|').replace('\n',' ') for v in row)+' |\n' for row in rows)
def write(name,text): (OUT/name).write_text(text,encoding='utf-8')
def readcsv(name):
    with (OUT/name).open(encoding='utf-8-sig',newline='') as f:return list(csv.DictReader(f))
coverage=readcsv('coverage-checklist.csv')
order=['shared','auth','organization','user','platform','subscription','businessnumber','producer','customer','product','commercial','receiving','consignment','inventory','sale','financial','treasury','settlement','hks','einvoice','operational','dashboard','report','audit','onboarding','support','(bootstrap)']
def key(row):
    g=row['group'].split('/')
    if g[0]=='backend':return (0,order.index(g[1]) if g[1] in order else 99,g[2],row['file'])
    if g[0]=='desktop':return (1,g[1],g[2],row['file'])
    return (2,row['group'],'',row['file'])
batches=[];current=[];group=None;lines=0
for row in sorted(coverage,key=key):
    p=row['file']
    n=len((ROOT/p).read_text(encoding='utf-8-sig').splitlines()) if p.endswith(('.java','.ts','.tsx','.css','.sql','.wsdl','.ps1','.py','.cmd')) else 0
    if current and (group!=row['group'] or len(current)>=12 or lines+n>1800):
        batches.append((group,current,lines));current=[];lines=0
    group=row['group'];current.append(row);lines+=n
if current:batches.append((group,current,lines))
assignments=[]
for i,(g,rows,n) in enumerate(batches,1):
    for row in rows:assignments.append(dict(batch=f'B{i:03}',file=row['file'],group=g,review='NOT_REVIEWED'))
with (OUT/'review-batches.csv').open('w',encoding='utf-8-sig',newline='') as f:
    w=csv.DictWriter(f,fieldnames=['batch','file','group','review']);w.writeheader();w.writerows(assignments)
write('REVIEW_BATCHES.md','# Proposed review sequence\n\nStart only after Stage 1 approval. Every coverage-checklist file is assigned exactly once in `review-batches.csv`. These are source-review work packets, not claims of review. Each packet contains at most 12 files and targets at most 1,800 lines; an oversized single file must be split at type/method boundaries during review and remains pending until all portions are reviewed. Related migrations and desktop counterparts should be consulted as context without marking them reviewed early.\n\nSequence: shared tenant/security boundaries; authentication/organization/users; platform/subscriptions; numbering and master data; commercial rules; receiving/consignment; inventory; sales; financial/treasury/settlements; HKS in sublayers; e-invoice; operational/reporting/audit/onboarding/support; desktop groups; migrations/resources and delivery tooling. A workflow integration pass follows the relevant source batches.\n\nFor each batch, record files actually inspected, evidence and unresolved questions. Keep discovery, structural mapping, detailed review and runtime validation separate. Do not run tests or services without a later explicit change of scope. End each packet with a resumable note; avoid re-reading unrelated modules.\n\n'+table(['Batch','Review group','Files','Source lines','Size note'],[[f'B{i:03}',g,len(rows),n,'Split single file into sections' if n>1800 else ''] for i,(g,rows,n) in enumerate(batches,1)]))
unmatched=[e for e in d['endpoints'] if not e['frontend']]
unused=[c for c in readcsv('api-callers.csv') if not c['callers'] and 'Api.' in c['function']]
write('CANDIDATES.md','# Candidates for later verification\n\nThese are static discovery results, not defect findings. Lack of a desktop caller does not establish an unused endpoint: internal services, scheduled jobs, other clients and intended API-only capabilities require later verification. No feature was exercised.\n\n## Page and route reachability\n\nAll 27 sidebar entries resolve to route registrations. No page file lacks an incoming relative import. `OfficialCatalogPage` is embedded by `ProductListPage`; `SaleEInvoiceSection` is embedded by sale details. These must not be called orphaned merely because they lack standalone routes. Shared `AccountDetailPage` and `AccountsListPage` are used by customer/producer wrappers. `PartyDetailWithNotes` wraps party detail plus notes/reminder navigation. Role/subscription gates still require detailed verification. Calendar, password change, report variants and settlement detail use secondary navigation rather than a sidebar entry.\n\n`desktop/src/renderer/shared/export.ts` has no incoming production relative import in this snapshot. Verify whether its CSV helpers are obsolete or externally referenced before proposing removal. Main/preload entrypoints, renderer `main.tsx` and `env.d.ts` are expected import-graph roots, not orphan candidates.\n\n## Endpoints without a mapped desktop caller\n\n'+table(['Method','Endpoint','Controller.handler'],[[e['method'],e['path'],e['controller']+'.'+e['handler']] for e in unmatched])+'\n## API members with no qualified reference outside their defining file\n\nThis is a text-reference candidate list, not a dead-code proof; aliases, destructuring and same-file callers require follow-up.\n\n'+table(['Function','Definition','Endpoint'],[[c['function'],c['file']+':'+c['line'],c['method']+' '+c['path']] for c in unused])+'\n## Duplicate or overlapping surfaces\n\n- Party/product reads recur across definitions, currentAccounts, receiving and sales API files, products/catalog.ts and PartySelector.tsx. Compare contracts and intended ownership before consolidation.\n- shared/export.ts, shared/exportDocument.ts, shared/ExportMenu.tsx, cross-process src/shared/documentExport.ts and main-process export handlers overlap in export concerns; they are not established duplicates.\n- Customer/producer wrappers deliberately share account components. Verify intended specialization.\n- Tenant and platform subscription/order controllers have distinct administrative surfaces for related records. Verify boundaries and repeated logic later.\n- Trader and consignment receipts have parallel document flows with different business meaning. Compare shared concerns without treating them as interchangeable.\n- HKS künye/allocation/rüsum and mapping endpoints include surfaces with no desktop caller. Trace internal pipeline usage and intended access later.\n\nFull cross references: api-callers.csv, frontend-files.csv, navigation-targets.csv and endpoints.csv.\n')
write('README.md',f'''# HAL ERP Stage 0 — complete repository inventory

Snapshot: local `develop`, commit `{s['commit']}`. Initial tracked working tree: clean. No fetch or remote comparison. Inventory date: 2026-09-28.

Stage 0 is complete. **No implementation is marked reviewed. Stage 1 has not started and requires approval.**

## Deliverables

- [Backend modules, layers and every Java file](BACKEND.md); [all declarations including nested types](java-declarations.csv).
- [Desktop files, symbols, navigation and routes](FRONTEND.md); [routes](routes.csv); [sidebar mapping](navigation.csv); [secondary navigation targets](navigation-targets.csv).
- [Every controller endpoint and frontend mapping](ENDPOINTS.md); [reverse mapping](frontend-api-calls.csv); [API caller references](api-callers.csv).
- [All migrations](MIGRATIONS.md), including V52 `einvoice_izibiz_phase_1` and V53 `einvoice_sale_routing_phase_2`.
- [Multi-page/module workflows](WORKFLOWS.md); [later-verification candidates](CANDIDATES.md).
- [Coverage checklist](coverage-checklist.csv); [every tracked repository path](repository-files.csv).
- [Small ordered review batches](REVIEW_BATCHES.md); [exact file assignments](review-batches.csv).
- [Consolidated machine-readable inventory](inventory.json).

## Exact counts

'''+table(['Inventory group','Count'],[
['Tracked snapshot files',s['tracked']],['Production Java files',s['java_files']],['Java declarations including nested',s['java_declarations']],
*[(f'Java {k} declarations',v) for k,v in s['java_kinds'].items()],['Desktop production source files',s['frontend_files']],
*[(f'Desktop {k} files',v) for k,v in s['frontend_roles'].items()],['Route registrations including shell/redirects',s['routes']],
['Sidebar navigation entries',s['navigation']],['Controllers exposing endpoints',s['controllers']],['Controller method/path endpoints',s['endpoints']],
['Endpoints with static desktop match',s['mapped_endpoints']],['Endpoints without static desktop match',s['endpoints']-s['mapped_endpoints']],
['Frontend request occurrences including variable image request',s['frontend_calls']],['Flyway migrations',s['migrations']],['Other backend runtime resources',s['resources']-s['migrations']],
['Coverage checklist files including delivery/configuration',s['coverage_files']],['Detailed-reviewed files',0],['Proposed review batches',len(batches)]])+
'\nRepository-wide reconciliation (mutually exclusive groups):\n\n'+table(['Group','Files'],s['repository_groups'].items())+'''
Backend module/layer counts are in BACKEND.md; desktop feature counts in FRONTEND.md. Every batch has an exact count in REVIEW_BATCHES.md. File roles are mutually exclusive; pages may also contain hooks, components, types or API calls. The symbols column retains named function/export declarations, including hooks inside pages.

## Scope and evidence limits

Every tracked path is enumerated, covering production source, runtime resources, migrations, operational scripts and delivery/configuration. Tests, historical artifacts and reference documents are separately enumerated, not executed or counted as production source. Ignored generated/dependency/build/runtime material is outside this tracked source baseline. The untracked-file check found only this report directory. Environment/configuration paths are listed without reading their values.

Source text was scanned for declarations, mappings, imports and request/navigation literals. Selected wiring was inspected to resolve dynamic report/party paths and embedded pages. This is structural inventory, not semantic review. All checklist states remain NOT_REVIEWED. Migration SQL correctness is unassessed. Source line numbers are snapshot-specific.

Endpoint counts cover application controllers, not framework-provided endpoints or external provider operations. Query parameters/path-variable names are normalized. Dynamic report/party requests are expanded from source wiring; product image fetching follows a server-provided URL. Matches do not verify payloads, authorization, transactions, UI execution or provider contracts. Unused/unreachable/duplicate surfaces remain candidates only.

## Changes, commands and unresolved work

Only docs/review-stage-0/ was added: reports, CSV/JSON inventories and three offline inventory scripts. No application code or migrations changed. No architectural change: existing layers/modules are classified, with configuration annotations taking precedence over package placement.

Commands/tools: git status --short --branch; git rev-parse HEAD; git ls-files including untracked enumeration; rg --files and targeted rg -n searches; type for AGENTS.md and selected source; attempted Get-Location; node --version and local TypeScript availability probe; dir for that dependency path; Python report-only inventory scripts; apply_patch for report files. Initial PowerShell launch was blocked by OS policy, so cmd.exe was used. Some exploratory commands had a guessed missing filename or quoting error; corrected scans supplied the inventory. No dependency was installed.

No Maven/npm tests, application startup, database access, external calls, migrations, commits, merges or pushes occurred. Inventory-level candidates and semantic/runtime integrity questions remain deferred. Stage 0 does not certify functionality.
''')
print('Batches:',len(batches),'; assigned files:',len(assignments),'; unmatched endpoints:',len(unmatched),'; unused API candidates:',len(unused))
