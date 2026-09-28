"""Offline Stage 0 inventory generator. Reads source; writes only this report directory."""
from pathlib import Path
import re, json, csv, subprocess, collections, hashlib

ROOT = Path(__file__).resolve().parents[2]
OUT = Path(__file__).resolve().parent
tracked = subprocess.check_output(['git','ls-files','-z'], cwd=ROOT).decode().split('\0')
tracked = sorted(p for p in tracked if p)
java = [p for p in tracked if p.startswith('backend/src/main/java/') and p.endswith('.java')]
front = [p for p in tracked if p.startswith('desktop/src/')]
resources = [p for p in tracked if p.startswith('backend/src/main/resources/')]
texts = {p:(ROOT/p).read_text(encoding='utf-8-sig') for p in java+front if p.endswith(('.java','.ts','.tsx','.css'))}
def line(s,pos): return s.count('\n',0,pos)+1
def clean(s):
    return re.sub(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*[\s\S]*?\*/', lambda m: m[0] if m[0][0] in '\"\'' else re.sub(r'[^\n]',' ',m[0]),s)
def csvout(name, rows, keys):
    with (OUT/name).open('w',encoding='utf-8-sig',newline='') as f:
        w=csv.DictWriter(f,fieldnames=keys);w.writeheader();w.writerows({k:r.get(k,'') for k in keys} for r in rows)
def table(headers,rows):
    esc=lambda v:str(v).replace('|','\\|').replace('\n',' ')
    return '| '+' | '.join(headers)+' |\n| '+' | '.join('---' for _ in headers)+' |\n'+''.join('| '+' | '.join(map(esc,r))+' |\n' for r in rows)
def md(name,s): (OUT/name).write_text(s,encoding='utf-8')

backend=[]; types=[]; endpoints=[]
layers=['api','application','domain','persistence','integration','security','configuration']
for p in java:
    s=clean(texts[p]);rel=p.split('com/halerp/backend/')[-1];parts=rel.split('/');module=parts[0] if len(parts)>1 else '(bootstrap)'
    layer=next((v for v in layers if v in parts[:-1]),'configuration' if 'config' in parts else 'support')
    if re.search(r'@Configuration\b|@ConfigurationProperties\b|@SpringBootApplication\b',s):layer='configuration'
    declarations=[]
    masked=re.sub(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'',lambda m:' '*len(m[0]),s)
    for m in re.finditer(r'\b(class|interface|record|enum)\s+(\w+)\b',masked):
        declarations.append(m[1]+' '+m[2]);types.append(dict(file=p,module=module,layer=layer,kind=m[1],name=m[2],line=line(s,m.start())))
    backend.append(dict(file=p,module=module,layer=layer,declarations='; '.join(declarations),review='NOT_REVIEWED'))
    if '@RestController' not in s and '@Controller' not in s: continue
    cm=re.search(r'\bclass\s+(\w+)',s)
    if not cm:continue
    mapping=re.search(r'@RequestMapping\s*\(([^)]*)\)',s[:cm.start()]);base=re.findall(r'"([^"\n]*)"',mapping[1])[0] if mapping else ''
    for m in re.finditer(r'@(Get|Post|Put|Patch|Delete|Request)Mapping\b\s*(?:\(([^)]*)\))?',s[cm.end():]):
        pos=cm.end()+m.start(); args=m[2] or ''; paths=re.findall(r'"([^"\n]*)"',args.split('produces')[0].split('consumes')[0]) or ['']
        following=s[cm.end()+m.end():];following=re.sub(r'@\w+(?:\((?:[^()"]|"(?:\\.|[^"\\])*"|\([^()]*\))*\))?','',following)
        method=re.search(r'\bpublic\s+[\w<>?,.\[\] ]+?\s+(\w+)\s*\(',following)
        for path in paths:
            endpoints.append(dict(file=p,controller=cm[1],handler=method[1] if method else '?',method=m[1].upper(),path=base+path,line=line(s,pos),frontend=[]))

# Imports establish module references, not runtime reachability.
imports=collections.defaultdict(list)
for p in front:
    for m in re.finditer(r'(?:from\s*|import\s*)[\'\"](\.[^\'\"]+)[\'\"]',texts.get(p,'')):
        target=(ROOT/p).parent/m[1]
        for suffix in ['','.ts','.tsx','/index.ts','/index.tsx']:
            q=Path(str(target)+suffix).resolve()
            if q.is_file():
                imports[q.relative_to(ROOT).as_posix()].append(p);break
app='desktop/src/renderer/App.tsx';s=texts[app]
component_files={}
for m in re.finditer(r'import\s*\{([^}]+)\}\s*from\s*[\'\"]([^\'\"]+)',s):
    for name in m[1].split(','):
        path=(ROOT/app).parent/(m[2]+'.tsx')
        if path.is_file():component_files[name.strip()]=path.resolve().relative_to(ROOT).as_posix()
component_files['PartyDetailWithNotes']=app
routes=[]
for m in re.finditer(r'<Route\b([\s\S]*?)(?=/>|>\s*\n)',s):
    t=m[1];pm=re.search(r'path="([^"]+)"',t);index=bool(re.search(r'\bindex\b',t))
    if not pm and not index:continue
    path=pm[1] if pm else '/app';path=path if path.startswith('/') or path=='*' else '/app/'+path
    comps=re.findall(r'<([A-Z]\w*)\b',t)
    comp=' / '.join(comps); props='; '.join(re.findall(r'(?:kind|to)="[^"]*"',t))
    routes.append(dict(path=path,component=comp,file='; '.join(dict.fromkeys(component_files.get(c,app) for c in comps)),line=line(s,m.start()),props=props))
nav=[]
for m in re.finditer(r'\{\s*label:\s*([\'\"])(.*?)\1,\s*path:\s*\'([^\']+)\'([^}]+)\}',texts['desktop/src/renderer/navigation.ts']):
    r=next((r for r in routes if r['path']==m[3] and r['component']=='DashboardPage'),None) or next((r for r in routes if r['path']==m[3]),{})
    nav.append(dict(label=m[2],path=m[3],component=r.get('component','UNRESOLVED'),file=r.get('file',''),visibility=m[4].strip(' ,')))

# Request literals and surrounding owning function/property. Preserve dynamic paths for explicit expansion.
calls=[]
for p in front:
    s=texts.get(p,'')
    owners=list(re.finditer(r'(?:export\s+)?(?:async\s+)?function\s+(\w+)\s*\(|(?:^|[\n,])\s*(\w+)\s*:\s*(?:async\s*)?\(|(?:export\s+)?const\s+(\w+)\s*=\s*(?:async\s*)?(?:\([^\n]*?\)|\w+)\s*=>',s))
    obj=re.search(r'export const (\w+Api)\s*=',s)
    for m in re.finditer(r'([\'\"`])(/api/[^\n]*?)\1',s):
        before=s[max(0,m.start()-220):m.start()]
        if not re.search(r'(?:apiRequest|apiBlob|active|fetch)\b',before):continue
        owner=next((o for o in reversed(owners) if o.start()<m.start()),None)
        name=next((v for v in owner.groups() if v), '(inline)') if owner else '(inline)'
        end=next((o.start() for o in owners if o.start()>m.start()),len(s))
        tail=s[m.end():min(end,m.end()+600)]
        mm=re.search(r'method\s*:\s*[\'\"](GET|POST|PUT|PATCH|DELETE)[\'\"]',tail) if tail.lstrip().startswith(',') else None
        verb=mm[1] if mm else 'GET'
        if re.search(r'active<[^>]+>\($',before.strip()):verb='PATCH'
        symbol=(obj[1]+'.' if obj else '')+name
        if p.endswith('/ReportTablePage.tsx'):symbol='ReportTablePage.load' if '/export' not in m[2] else 'ReportTablePage.csvContent'
        calls.append(dict(file=p,function=symbol,method=verb,path=m[2],line=line(s,m.start()),endpoints=[]))
# Product image URLs are provided by the backend and fetched through a variable.
imagefile='desktop/src/renderer/features/products/catalog.ts'
calls.append(dict(file=imagefile,function='productCatalogApi.image',method='GET',path='/api/products/${id}/image',line=line(texts[imagefile],texts[imagefile].index('image:(path:')),endpoints=[]))
def normalize(p):
    p=p.split('?')[0]
    p=re.sub(r'\$\{(?:query|parameters)[^}]*\}$','',p)
    return re.sub(r'\$\{[^}]*\}|\{[^}]*\}','{}',p)
for e in endpoints:
    for c in calls:
        paths=[c['path']]
        if '${kind}' in c['path'] and '/api/reports/' in c['path']:
            paths=[c['path'].replace('${kind}',r['path'].split('/app/reports/')[1]) for r in routes if r['path'].startswith('/app/reports/')]
        if c['file'].endswith('/PartySelector.tsx'):
            paths=[c['path'].replace('${plural}',v).replace("${kind === 'customer' ? 'customers' : 'producers'}",v) for v in ['customers','producers']]
        if c['file'].endswith('/ReportsPage.tsx') and '${path}' in c['path']:
            paths=[c['path'].replace('${path}',v) for v in ['sales','profitability/sales','customer-receivables']]
        if any(normalize(e['path'])==normalize(v) for v in paths) and e['method']==c['method']:
            e['frontend'].append(c['function']+' @ '+c['file']+':'+str(c['line']));c['endpoints'].append(e['method']+' '+e['path'])

frontend=[]
for p in front:
    name=Path(p).name;s=texts.get(p,'');part=p.split('/');group=part[4] if '/features/' in p else '/'.join(part[2:-1]) or 'src'
    role='API client' if name=='api.ts' or p.endswith('/api/client.ts') else 'types' if name in ['types.ts','env.d.ts'] else 'page' if re.search(r'Pages?\.tsx$',name) else 'hook' if name.startswith('use') else 'component / context' if name.endswith('.tsx') else 'style' if name.endswith('.css') else 'shared utility / configuration'
    if '/main/' in p or '/preload/' in p:role='Electron runtime'
    symbols=re.findall(r'(?:export\s+)?(?:async\s+)?function\s+(\w+)\b|export\s+const\s+(\w+)\b',s)
    frontend.append(dict(file=p,group=group,role=role,symbols='; '.join(a or b for a,b in symbols),imported_by='; '.join(imports[p]),routes='; '.join(r['path'] for r in routes if p in r['file'].split('; ')),review='NOT_REVIEWED'))
    if name=='catalog.ts' and 'productCatalogApi' in s:frontend[-1]['role']='API client'

migrations=[dict(version=int(re.search(r'/V(\d+)__',p)[1]),file=p,description=Path(p).stem.split('__',1)[1],review='NOT_REVIEWED') for p in resources if '/db/migration/' in p]
migrations.sort(key=lambda r:r['version'])
groups=collections.Counter((r['module'],r['layer']) for r in backend)
csvout('backend-files.csv',backend,['file','module','layer','declarations','review'])
csvout('java-declarations.csv',types,['file','module','layer','kind','name','line'])
csvout('frontend-files.csv',frontend,['file','group','role','symbols','routes','imported_by','review'])
csvout('routes.csv',routes,['path','component','file','line','props'])
csvout('navigation.csv',nav,['label','path','component','file','visibility'])
csvout('endpoints.csv',[dict(e,frontend='; '.join(e['frontend']),status='STATIC_CLIENT_MATCH' if e['frontend'] else 'NO_STATIC_CLIENT_MATCH') for e in endpoints],['method','path','controller','handler','file','line','frontend','status'])
csvout('frontend-api-calls.csv',[dict(c,endpoints='; '.join(c['endpoints'])) for c in calls],['file','function','method','path','line','endpoints'])
csvout('migrations.csv',migrations,['version','file','description','review'])

# Supplement the sidebar with all literal navigation targets, including menus, tabs and shortcuts.
links=[]
for p in front:
    for m in re.finditer(r'([\'\"`])(/app(?:/[^\n]*?)?)\1',texts.get(p,'')):
        target=m[2];base=target.split('?')[0];matches=[]
        for r in routes:
            pattern=re.sub(r':[A-Za-z]+',r'[^/]+',r['path'])
            if r['path']!='*' and re.fullmatch(pattern,base):matches.append(r)
        if matches:
            matches.sort(key=lambda r: (r['path'].count(':'),r['component']!='DashboardPage'))
            match=matches[0]
        else:match={}
        links.append(dict(file=p,line=line(texts[p],m.start()),target=target,route=match.get('path','DYNAMIC_OR_PREFIX'),component=match.get('component','')))
csvout('navigation-targets.csv',links,['file','line','target','route','component'])
functions=[]
for c in calls:
    symbol=c['function'];refs=[]
    if '.' in symbol:
        for p in front:
            if p==c['file']:continue
            for m in re.finditer(r'\b'+re.escape(symbol)+r'\b',texts.get(p,'')):refs.append(p+':'+str(line(texts[p],m.start())))
    functions.append(dict(c,callers='; '.join(refs),endpoints='; '.join(c['endpoints'])))
csvout('api-callers.csv',functions,['file','function','method','path','line','endpoints','callers'])

def scope(p):
    if p in java:return 'backend production Java'
    if p in front:return 'desktop production source'
    if '/db/migration/' in p and p in resources:return 'Flyway migration'
    if p in resources:return 'backend runtime resource'
    if '/src/test/' in p or p.startswith('desktop/tests/'):return 'test source / fixture (not executed)'
    if p.startswith('scripts/'):return 'operations / data tooling'
    if p.startswith('desktop/resources/'):return 'desktop packaged asset'
    if p.startswith('artifacts/'):return 'historical verification artifact'
    if p.startswith('docs/'):return 'documentation / reference'
    if p.endswith(('.java','.ts','.tsx','.js','.cjs','.mjs','.py','.ps1','.sh','.cmd','.cs')):return 'auxiliary executable / build tooling'
    return 'repository configuration / asset'
repo=[dict(file=p,group=scope(p),review='NOT_REVIEWED') for p in tracked]
csvout('repository-files.csv',repo,['file','group','review'])
coverage=[]
for r in backend:coverage.append(dict(file=r['file'],group='backend/'+r['module']+'/'+r['layer'],inventory='ENUMERATED',review='NOT_REVIEWED'))
for r in frontend:coverage.append(dict(file=r['file'],group='desktop/'+r['group']+'/'+r['role'],inventory='ENUMERATED',review='NOT_REVIEWED'))
for p in resources:coverage.append(dict(file=p,group='migration' if '/db/migration/' in p else 'runtime resource',inventory='PATH_ONLY',review='NOT_REVIEWED'))
for r in repo:
    if r['group'] in ['operations / data tooling','auxiliary executable / build tooling','desktop packaged asset','repository configuration / asset']:
        coverage.append(dict(file=r['file'],group=r['group'],inventory='PATH_ONLY',review='NOT_REVIEWED'))
csvout('coverage-checklist.csv',coverage,['file','group','inventory','review'])
md('BACKEND.md','# Backend inventory\n\nDeclaration discovery and endpoint wiring only; no implementation has been reviewed. `backend-files.csv` enumerates every production Java file; `java-declarations.csv` includes nested declarations. Package placement determines layer; support means no named architectural layer in the path.\n\n'+table(['Module']+[x.title() for x in layers]+['Support','Total'],[[module]+[groups[(module,l)] for l in layers]+[groups[(module,'support')],sum(v for (m,l),v in groups.items() if m==module)] for module in sorted({r['module'] for r in backend})])+'\n'+''.join('## '+module+'\n\n'+table(['Layer','File','Declarations'],[[r['layer'],r['file'],r['declarations']] for r in backend if r['module']==module])+'\n' for module in sorted({r['module'] for r in backend})))
md('FRONTEND.md','# Desktop inventory\n\nAll files, including shared components, hooks, API clients, styles, main and preload, appear below. Page files can export multiple pages. Routes are registration evidence, not proof of authorized runtime reachability.\n\n'+table(['Group','Files'],sorted(collections.Counter(r['group'] for r in frontend).items()))+'\n## Navigation to routes\n\n'+table(['Entry','Path','Component','Visibility'],[[r[k] for k in ['label','path','component','visibility']] for r in nav])+'\n## Route registrations\n\n'+table(['Path','Component','Source','Props'],[[r[k] for k in ['path','component','file','props']] for r in routes])+'\n## All production desktop files\n\n'+table(['Group','Role','File','Symbols'],[[r[k] for k in ['group','role','file','symbols']] for r in frontend]))
md('ENDPOINTS.md','# Backend endpoints and desktop callers\n\nController mappings are statically enumerated. Matching uses HTTP method and path shape, ignores query parameters and normalizes path variable names. Report `kind` is expanded from actual registered report routes. A match is not proof a caller is used. No match is a later verification candidate, not a defect or a claim that the endpoint is unused. See `frontend-api-calls.csv` for the reverse mapping. Framework-provided endpoints are outside controller counts.\n\n'+table(['Method','Path','Controller.handler','Source line','Desktop function and source'],[[e['method'],e['path'],e['controller']+'.'+e['handler'],e['file']+':'+str(e['line']),'; '.join(e['frontend']) or 'NO_STATIC_CLIENT_MATCH'] for e in endpoints]))
md('MIGRATIONS.md','# Flyway inventory\n\nFilename inventory only. SQL semantics, ordering dependencies and schema compatibility are deferred. Nothing was executed.\n\n'+table(['Version','File','Description'],[[r['version'],r['file'],r['description']] for r in migrations]))
summary=dict(commit=subprocess.check_output(['git','rev-parse','HEAD'],cwd=ROOT).decode().strip(),tracked=len(tracked),java_files=len(java),java_declarations=len(types),java_kinds=dict(collections.Counter(t['kind'] for t in types)),frontend_files=len(front),frontend_roles=dict(collections.Counter(r['role'] for r in frontend)),routes=len(routes),navigation=len(nav),controllers=len({e['controller'] for e in endpoints}),endpoints=len(endpoints),mapped_endpoints=sum(bool(e['frontend']) for e in endpoints),frontend_calls=len(calls),migrations=len(migrations),resources=len(resources),coverage_files=len(coverage),repository_groups=dict(collections.Counter(r['group'] for r in repo)))
(OUT/'inventory.json').write_text(json.dumps(dict(summary=summary,backend=backend,types=types,frontend=frontend,routes=routes,navigation=nav,endpoints=endpoints,calls=calls,migrations=migrations),ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps(summary,indent=2))
print('Unmatched frontend calls:')
for c in calls:
    if not c['endpoints']:print(c['function'],c['method'],c['path'])
