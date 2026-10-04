# HTTP cache semantics HIGH advisory triage

## Human-approved policy exception, 2026-10-04

The operator explicitly approved the narrowly scoped temporary exception after technical revalidation. Current policy decision is recorded in [SECURITY_EXCEPTION_GHSA_CH52_4W7C_C8XP.md](../release/SECURITY_EXCEPTION_GHSA_CH52_4W7C_C8XP.md): SECURITY_EXCEPTION_DECISION = APPROVED; BUILD_DEPENDENCY_ADVISORY_GATE = ACCEPTED_TEMPORARY_EXCEPTION; DEPENDENCY_SECURITY_GATE = PASS_WITH_APPROVED_TEMPORARY_EXCEPTION. Owner is HAL ERP Technical Owner; approver is HAL ERP Release Owner. Approval date is 2026-10-04, review due 2026-11-03, maximum expiration 2027-01-02 or earlier upon invalidation.

Technical findings are unchanged: full audit HIGH = 1, production audit total = 0, OPEN_HIGH_DEPENDENCY_ADVISORIES = 1, CONFIRMED_PRODUCT_VULNERABILITIES = 0, runtime NOT_REACHABLE, residual build-chain risk YES and DEPENDENCY_REMEDIATION = NO_SAFE_UPSTREAM_FIX. npm audit remains unsuppressed and failing on the installed advisory. The verification snapshots below predate human approval; their pending/failed policy status is historical, superseded only by this conditional exception decision. No vulnerability was fixed and PRODUCTION_RELEASE_GATE remains NOT_READY.

## Technical verification: official 4.3.0, 2026-10-04

Baseline HEAD `ad6f5f48b90b6b35a724630c54959236f9715c0a`, branch develop, clean worktree, HEAD = origin/develop after `git fetch origin --prune`; `git diff --check` passed. This verification is limited to the existing advisory and its packaging dependency path.

**4.3.0 is an official npm release, but it does not change the advisory-implicated max-stale behavior. No dependency change was made.** The candidate failed two security-remediation acceptance scenarios. npm's affected-version interpretation and verified source/runtime behavior disagree; a green audit from selecting a version outside its range would not establish remediation.

### Official registry and package identity

- Configured registry: `https://registry.npmjs.org/`.
- Registry latest/version list and explicit version query confirm 4.3.0 exists.
- Tarball: `https://registry.npmjs.org/http-cache-semantics/-/http-cache-semantics-4.3.0.tgz`.
- Published: `2026-10-04T02:56:05.593Z`.
- Integrity: `sha512-M5t5LlJpS1UHMjvwRQVdFHvPISGeLAxNcrWuJkeGh0KxsqCHZ1O3NXZU/8x7cD0BDcGW8kapxMKTvwlqrNkHkA==`.
- Published gitHead: `b1d4bd682fbab0252985de45219f4e7497c0067c`; official repository remains kornelski/http-cache-semantics.

Downloaded only the official package using `npm pack http-cache-semantics@4.3.0 --ignore-scripts --pack-destination <ignored evidence directory> --json`. Its bytes independently match the registry SHA-512 integrity and npm pack metadata. Inspected the archive's four entries before extracting inside the repository evidence directory. This tarball was inspected as evidence, never added as a dependency; installed node_modules was not patched.

Sources: [official npm metadata](https://registry.npmjs.org/http-cache-semantics), [official published commit](https://github.com/kornelski/http-cache-semantics/commit/b1d4bd682fbab0252985de45219f4e7497c0067c), [advisory](https://github.com/advisories/GHSA-ch52-4w7c-c8xp). The advisory page still lists affected versions <=4.2.0 and no patched version at this check.

### Security content and deterministic reproduction

Compared installed 4.2.0/index.js with the integrity-verified official 4.3.0/index.js. `evaluateRequest()`, `maxAge()`, `satisfiesWithoutRevalidation()`, `storable()`, `_useStaleIfError()` and `useStaleWhileRevalidate()` are identical. The source diff changes Vary matching, response status reporting and related comments. It adds no guard preventing max-stale from reusing the two responses reproduced by the previous triage.

Ran synthetic policy cases against both real implementations with explicit fixed response time, response Date, resident age and request headers; no sleeps or external requests. Tested valued `max-stale=999999`, bare `max-stale`, and `toObject()/fromObject()` policy restoration.

| Scenario | 4.2.0 | Official 4.3.0 | 4.3.0 acceptance |
| --- | --- | --- | --- |
| Shared Set-Cookie response, max-age=3600 | storable; maxAge=0; normal reuse rejected; max-stale accepted with cookie retained | Same, including serialized policy and bare directive | FAIL: implicated reuse still occurs |
| Shared proxy-revalidate response, max-age=3600 | storable; maxAge=0; normal reuse rejected; max-stale accepted | Same, including serialized policy and bare directive | FAIL: implicated reuse still occurs |
| must-revalidate control | max-stale rejected | Rejected | PASS |
| Explicit private response control | Not storable in shared cache | Not storable in shared cache | PASS |

Eight version/scenario evaluations: baseline 4.2.0 four passed their reproduction/control expectations; 4.3.0 two controls passed and two remediation expectations failed. Helper exit 2 denotes the failed security acceptance, not a tooling crash. An initial helper method-name typo was corrected to `_useStaleIfError` before this completed run; no installed source edits were involved.

The real nested @electron/get@3.1.0 GotDownloader was also exercised with the extracted 4.3.0 injected into its cacheable-request import through a temporary test-only in-memory module seam. Both loopback synthetic downloads succeeded, loaded the candidate and reached the origin; policy evaluation count remained zero because default HTTP caching is disabled. The seam was restored and synthetic download state removed. This proves limited downloader compatibility, not remediation or a fully rebuilt dependency graph.

Current npm advisory JSON reports range `<=4.2.0` and `fixAvailable: true`. Consequently its metadata excludes 4.3.0 from that range. This is recorded separately from `GHSA_FIX_PRESENT_IN_4_3_0 = NO`; no HAL ERP audit with an updated lockfile was generated or represented as PASS. There is no demonstrated HAL ERP product exploit: product runtime remains NOT_REACHABLE. These probes establish continued advisory-implicated library behavior, not exploitation of HAL ERP or every shared-cache integration.

### Resolution decision, audits and packaging boundary

cacheable-request@7.0.4 declares http-cache-semantics `^4.0.0`, which permits 4.3.0. Normal targeted resolution would be the preferred method if a genuine fix were verified. Security verification failed before that step, so no lockfile refresh, npm update/fix, parent upgrade, override, fork or audit suppression was applied. Installed/locked version remains 4.2.0; package.json and package-lock.json changes = 0; unrelated graph churn = 0.

Both simple paths and the previously documented peer cycles are unchanged: desktop -> electron-builder@26.15.3 -> app-builder-lib@26.15.3 -> @electron/get@3.1.0 -> got@11.8.6 -> cacheable-request@7.0.4 -> http-cache-semantics@4.2.0; the second path inserts dmg-builder@26.15.3 before app-builder-lib. There is one executable vulnerable copy. Fresh npm ls/explain and lockfile graph output agree.

| Audit of unchanged HAL ERP graph | Total | Critical | High | Moderate | Low |
| --- | ---: | ---: | ---: | ---: | ---: |
| Before full | 1 | 0 | 1 | 0 | 0 |
| After candidate rejection, full | 1 | 0 | 1 | 0 | 0 |
| Before production-only | 0 | 0 | 0 | 0 | 0 |
| After candidate rejection, production-only | 0 | 0 | 0 | 0 | 0 |

Freshly reinspected the retained packaged artifact: expected six-file ASAR inventory, current compiled byte equivalence, no affected package/parent import, no runtime node_modules or unpacked ASAR tree; 73 packaged files scanned. ASAR SHA-256 remains `42e9afe852488976a066294b95ab2bd4c6b25ea5a748eb37601154f92f7b940a`. PACKAGED_HTTP_CACHE_SEMANTICS_PRESENT = NO. This is a static check of the retained candidate, not a new 4.3.0 package or installed acceptance.

Follow-on npm ci, typecheck/build, existing security/navigation/diagnostics suites and NSIS packaging were not run in this verification: the prerequisite security fix failed and there is no remediated graph to certify. Earlier compatibility/security results below remain historical evidence, not fresh 4.3.0 results. No clean release candidate was generated or declared. The temporary exception remains PENDING_APPROVAL, was never approved, and is not NOT_REQUIRED_REMEDIATED.

Local evidence: ignored `desktop/release/http-cache-4.3.0-ad6f5f4-20261004/`, including registry/publication responses, tarball/integrity metadata, source diff, `verify-official-release.cjs`, `security-verification.json`, complete graph, package proof and before/after audit JSON. Preserve the historical evidence directory separately.

```text
OFFICIAL_4_3_0_RELEASE_VERIFIED = YES
GHSA_FIX_PRESENT_IN_4_3_0 = NO
OPEN_HIGH_DEPENDENCY_ADVISORIES = 1
CONFIRMED_PRODUCT_VULNERABILITIES = 0
PRODUCT_RUNTIME_EXPLOITABILITY = NOT_REACHABLE
BUILD_CHAIN_EXPOSURE = YES
DEPENDENCY_REMEDIATION = NO_SAFE_UPSTREAM_FIX
DEPENDENCY_SECURITY_GATE = FAIL
BUILD_DEPENDENCY_ADVISORY_GATE = PENDING_EXCEPTION_APPROVAL
SECURITY_EXCEPTION_DECISION = PENDING_APPROVAL
CLEAN_RELEASE_CANDIDATE = FAIL
PRODUCTION_RELEASE_GATE = NOT_READY
```

Only the two advisory/exception documents change. Backend/application source, migrations and dependency files change: 0. External DB/provider/live-data accesses: 0. No commit or push. ZIP-F01-F04 remain CLOSED. Final git diff/check/stat/status are required after documentation edits.

## Historical 2026-10-03 triage

Verified on 2026-10-03. Scope: GHSA-ch52-4w7c-c8xp and its introducing desktop dependency paths only.

## Baseline and outcome

- CURRENT_HEAD: `2c639c6f3d11ef0880aeed3aa55b3e71f3c41941`.
- Branch: `develop`; worktree clean at baseline; `git diff --check` passed.
- No dependency remediation applied: no official patched release is currently available.
- Classification: `BUILD_ONLY_NON_RUNTIME`, specifically packaging/download tooling.
- `PRODUCT_RUNTIME_EXPLOITABILITY = NOT_REACHABLE` for this advisory in the inspected candidate.
- `BUILD_CHAIN_EXPOSURE = YES`: affected executable dependencies remain installed in the packaging toolchain. Exploitation of the default build/download configuration was not demonstrated.
- `DEPENDENCY_REMEDIATION = NO_SAFE_UPSTREAM_FIX`.
- `DEPENDENCY_SECURITY_GATE = FAIL`; `CLEAN_RELEASE_CANDIDATE = FAIL`.
- ZIP-F01, ZIP-F02, ZIP-F03 and ZIP-F04 remain CLOSED. This triage changes none of their implementations or established evidence.
- `PRODUCTION_RELEASE_GATE = NOT_READY`.

Raw JSON, graph, probes and logs are retained locally under ignored `desktop/release/http-cache-triage-2c639c6-20261003/`. Historical candidate evidence was not overwritten.

## Reproduced audit

Used the existing Node 24.21.0 toolchain and repository lockfile with `npm ci`; the install succeeded and package.json/package-lock.json remained unchanged. Captured both audit JSON responses independently.

| Graph | vulnerabilities.total | Critical | High | Moderate | Low | Audit exit |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Full | 8 | 0 | 8 | 0 | 0 | 1 |
| Production (`--omit=dev`) | 0 | 0 | 0 | 0 | 0 | 0 |

The full audit contains eight affected package entries:

1. `http-cache-semantics`
2. `cacheable-request`
3. `got`
4. `@electron/get`
5. `app-builder-lib`
6. `dmg-builder`
7. `electron-builder-squirrel-windows`
8. `electron-builder`

There is exactly one advisory object in the audit's `via` arrays: GHSA-ch52-4w7c-c8xp. The other entries are dependent-package meta vulnerabilities. These are not eight independent advisory roots or eight physical copies of the vulnerable library.

The lockfile and installed tree contain exactly one executable copy: `desktop/node_modules/http-cache-semantics@4.2.0`. `@types/http-cache-semantics@4.2.0` is a separate declaration package, not another executable copy.

The production-only result alone does not establish runtime safety: this repository also declares bundled renderer libraries as dev dependencies. The artifact inventory and import analysis below establish the distinction.

## Complete introducing dependency graph

Two simple root-to-copy paths exist, both `PACKAGING_ONLY`:

```text
hal-erp-desktop@0.1.0
  -> electron-builder@26.15.3
  -> app-builder-lib@26.15.3
  -> @electron/get@3.1.0
  -> got@11.8.6
  -> cacheable-request@7.0.4
  -> http-cache-semantics@4.2.0

hal-erp-desktop@0.1.0
  -> electron-builder@26.15.3
  -> dmg-builder@26.15.3
  -> app-builder-lib@26.15.3
  -> @electron/get@3.1.0
  -> got@11.8.6
  -> cacheable-request@7.0.4
  -> http-cache-semantics@4.2.0
```

The nested downloader is physically `node_modules/app-builder-lib/node_modules/@electron/get`. The separate root `@electron/get@5.1.0`, selected by `electron@44.4.0`, does not introduce this chain.

All introducing edges, including peer cycles:

| From | To | Selection | Role |
| --- | --- | --- | --- |
| desktop | electron-builder 26.15.3 | dev dependency `^26.15.3` | NSIS packaging entry point |
| electron-builder 26.15.3 | app-builder-lib 26.15.3 | dependency `26.15.3` | Packaging |
| electron-builder 26.15.3 | dmg-builder 26.15.3 | dependency `26.15.3` | Installed packaging dependency; DMG target unused |
| dmg-builder 26.15.3 | app-builder-lib 26.15.3 | dependency `26.15.3` | Same library copy |
| app-builder-lib 26.15.3 | dmg-builder 26.15.3 | optional peer `26.15.3` | Cycle; no new vulnerable copy |
| app-builder-lib 26.15.3 | electron-builder-squirrel-windows 26.15.3 | optional peer `26.15.3` | Installed peer; Squirrel target unused |
| electron-builder-squirrel-windows 26.15.3 | app-builder-lib 26.15.3 | dependency `26.15.3` | Cycle; no new vulnerable copy |
| app-builder-lib 26.15.3 | @electron/get 3.1.0 | dependency `^3.0.0` | Electron artifact downloader |
| @electron/get 3.1.0 | got 11.8.6 | dependency `^11.8.5` | Download HTTP client |
| got 11.8.6 | cacheable-request 7.0.4 | dependency `^7.0.2` | Optional HTTP cache implementation |
| cacheable-request 7.0.4 | http-cache-semantics 4.2.0 | dependency `^4.0.0` | Cache policy |

Traversals through the DMG and Squirrel peer cycles return to the same app-builder-lib and then the same downloader chain. The finite edge table describes every such traversal; cycles do not represent additional installations. `npm ls --all`, `npm explain` and direct lockfile resolution agree (`complete-graph.json`). Actual package use, builder inclusion rules and artifact inspection establish packaging-only classification; no runtime direct/transitive path was found.

## Advisory and official upstream state

[GitHub advisory GHSA-ch52-4w7c-c8xp](https://github.com/advisories/GHSA-ch52-4w7c-c8xp), also CVE-2026-93748, was published September 18, 2026 and updated October 2, 2026. Affected versions: `<=4.2.0`; patched versions: none. Its stated impact is confidentiality; integrity and availability impact are none.

Exploitation requires a shared HTTP response cache retaining a restricted response and an attacker whose request for the same cache entry supplies a permissive `max-stale` directive. This can expose another user's response and session cookie. The relevant decision is cached-response reuse, not merely downloading an HTTP resource.

[Upstream issue #56](https://github.com/kornelski/http-cache-semantics/issues/56) discusses Set-Cookie and proxy-revalidate restrictions. Its original version wording is narrower than the current advisory; the installed 4.2.0 reproduction below confirms the current affected range matters here.

[Proposed upstream PR #58](https://github.com/kornelski/http-cache-semantics/pull/58), opened September 21, is still open/unmerged. A proposed fork commit is not an official patched release and was not adopted.

Direct npm registry metadata checks found:

| Package | Latest stable | Relevant current selection |
| --- | --- | --- |
| http-cache-semantics | 4.2.0 | No newer patched published version; beta/next tags are 4.2.0 prereleases |
| electron-builder | 26.15.3 | Already selected |
| app-builder-lib | 26.15.3 | Still selects `@electron/get ^3.0.0` |
| @electron/get | 5.1.0 | Different major, outside the builder's selected range |

Registry source: [http-cache-semantics metadata](https://registry.npmjs.org/http-cache-semantics), [electron-builder metadata](https://registry.npmjs.org/electron-builder), [app-builder-lib metadata](https://registry.npmjs.org/app-builder-lib), [@electron/get metadata](https://registry.npmjs.org/@electron%2fget). Captured responses are `upstream-*.json` in local evidence.

The audit's `fixAvailable` suggests electron-builder 26.5.0 and labels it a semver-major change. That is a downgrade outside this project's `^26.15.3` selection, not a patched http-cache-semantics release. No compatibility/security proof supports adopting that downgrade; it was not applied. No compatible official patched package or newer stable parent fix was available to resolve this advisory safely.

## Deterministic local runtime reproduction

`offline-advisory-probe.cjs` exercises the real installed 4.2.0 CachePolicy using synthetic requests/responses and a controlled policy clock. It changes no node_modules files, uses no sleeps, and makes no external HTTP requests.

| Scenario | Normal stale reuse | With max-stale | Result |
| --- | --- | --- | --- |
| Shared response with Set-Cookie and security-zeroed maxAge | Rejected | Accepted; synthetic cookie retained | Defect reproduced |
| Shared proxy-revalidate response with zeroed maxAge | Rejected | Accepted | Same root reproduced |
| must-revalidate negative control | Rejected | Rejected | Control passed |

The same helper runs the real nested @electron/get GotDownloader twice against an ephemeral loopback server serving only synthetic bytes. Both downloads reach the origin; cache-policy evaluation count is zero; got's default cache option is undefined. The test server and temporary download directory are removed. `offline-advisory-proof.json` records PASS, two origin requests and zero external requests.

Source evidence agrees: `got/dist/source/index.js` defaults to `cache: undefined`; core `_makeRequest` chooses its cacheable request implementation only when `options.cache` is enabled. The nested `@electron/get/dist/cjs/GotDownloader.js` streams with got options; `app-builder-lib/out/util/electronGet.js` does not enable an HTTP response cache in its download options. The downloader's filesystem archive cache and URL-derived directory name are separate from CachePolicy's shared HTTP response cache. Archive checksum verification also exists; this triage does not claim supply-chain certification from that fact.

## Packaged presence and HAL ERP reachability

Inspected the existing clean candidate from CURRENT_HEAD, not a stale earlier candidate. Its existing release manifest was independently verified before adding this documentation:

- Commit: `2c639c6f3d11ef0880aeed3aa55b3e71f3c41941`; `worktreeDirty = false`.
- Build-input fingerprint: `0198a28b2caec8a82b41b5f1635908a4dcbdde498098fdc9b2b1cc4b7f9577d2`.
- Provenance verification: PASS for backend JAR and installer hashes/sizes.
- ASAR SHA-256: `42e9afe852488976a066294b95ab2bd4c6b25ea5a748eb37601154f92f7b940a`.

`package-proof.json` records six ASAR files: package.json, main index.js, preload index.js, renderer index.html, renderer JS and renderer CSS. Packaged package.json is intentionally builder-sanitized; its application identity matches and it has no dependencies/devDependencies/scripts. All five compiled application files match this task's production rebuild byte for byte.

All 73 files (387,631,194 bytes) under win-unpacked were scanned, including ASAR, executable, resource PAKs and runtime resources. No vulnerable package/policy identifiers, runtime node_modules directory, or app.asar.unpacked tree were present. The resources directory contains app.asar and elevate.exe. Main imports only Electron and Node built-ins; preload imports only Electron; renderer has no corresponding parent/package import. No imports of got, cacheable-request, http-cache-semantics, @electron/get, app-builder-lib or electron-builder were found in the application bundles. This is evidence about this npm package, not a claim that Electron contains no other cache implementation.

| Question | Result | Evidence/limit |
| --- | --- | --- |
| A: Package loaded by installed application? | NO | Absent from the inspected packaged payload and executable/resource scan; no application import path |
| B: HAL ERP shared response cache through this package? | NO | No bundled implementation or imports |
| C: Different application users share entries through it? | NO | No such runtime cache exists in this payload |
| D: User-controlled directives reach vulnerable runtime logic? | NO | Runtime code path absent |
| E: Dependency belongs to build/package/download tooling? | YES | Exact builder/downloader graph and source use above |
| F: Demonstrated build-integrity compromise? | NO | Default HTTP cache disabled; local downloader probe passes; advisory integrity impact none. Conditional build-tool misuse remains a residual risk, not a proven exploit |

`PACKAGED_HTTP_CACHE_SEMANTICS_PRESENT = NO`.
`APPLICATION_RUNTIME_IMPORT_REACHABLE = NO`.
`CONFIRMED_PRODUCT_VULNERABILITIES = 0` in this advisory's scope.

## Verification and unchanged versions

No package.json/lockfile edit, override, parent upgrade, fork, audit exception or suppression was added. Before and after versions are identical: http-cache-semantics 4.2.0, builder/app-builder-lib 26.15.3, nested downloader 3.1.0, got 11.8.6 and cacheable-request 7.0.4. There is no resolved safe version to report. Full/production audit counts remain 8 HIGH / zero respectively; this is post-triage evidence, not a claimed successful remediation.

- `npm run typecheck`: PASS.
- `npm run build`: PASS, including main/preload/production renderer and its typecheck.
- `node --test tests/dependencySecurity.test.cjs tests/supportDiagnostics.test.cjs`: 21 passed, zero failed/errors/skipped (10 dependency/security contracts, 11 diagnostics contracts).
- `node --test tests/packagedNavigation.test.cjs`: one passed, zero failed/errors/skipped.
- Total focused desktop tests: 22 passed. Offline advisory/downloader probes and resource scan are additional evidence, not counted as node:test cases.
- Packaged executable's independent Node-mode version probe: Electron 44.4.0, Node 24.21.0, Undici 7.29.1; unchanged.
- Secure packaged-ASAR hidden-window test executes real main/preload/renderer from the archive, with a packaging metadata facade, isolated synthetic profile, and blocked HTTP. Verified renderer require unavailable, contextIsolation true, nodeIntegration false, sandbox true, webSecurity true, confined custom protocol/navigation, denied child windows and IPC sender ownership.
- Existing builder file matcher and NSIS schema contracts pass; expected ASAR inventory and rebuilt byte equivalence pass.
- No new NSIS installer was built: dependencies did not change, so the user's conditional repackaging requirement does not apply. The exact current certified installer/ASAR and packaged executable were checked; no new installed-acceptance or clean Windows account claim is made.
- No backend tests or Maven commands were required or run. No runtime/backend dependency changed. F01-F04 full campaigns and broad RR19 acceptance were not repeated.

Initial sandboxed esbuild/build attempts failed on filesystem access. Re-execution outside that sandbox passed with no source edits. A temporary evidence helper initially compared builder-sanitized package.json to the original raw bytes; its check was corrected to validate packaged identity and exclusions, while retaining byte equality for every compiled application file. That was a probe assumption, not a product defect. No new product defect was found.

## Commands and residual risk

Executed baseline git status/branch/HEAD/log/diff checks; npm ci; npm audit --json; npm audit --omit=dev --json; npm ls http-cache-semantics --all (text and JSON); npm explain http-cache-semantics; official npm view metadata queries; authoritative advisory/upstream reads; typecheck; production build; the two exact focused node:test selections above; synthetic CachePolicy/GotDownloader and graph/package probes; Electron Node-mode version inspection; existing provenance verification; final git diff --check/stat/status.

Only this documentation is a tracked-worktree addition. Production application source changes: 0; backend changes: 0; package.json/package-lock.json changes: 0; migrations: 0; permanent test-source changes: 0. No commit or push. External DB calls: 0; provider calls: 0; live-data accesses: 0. npm/upstream public metadata and dependency downloads are not ERP provider or database calls. Synthetic profile/download state created by probes was removed; ignored evidence logs/helpers are retained for review.

The default packaging path did not satisfy the advisory's shared-cache/directive prerequisites. Nevertheless an affected executable dependency remains in the build graph. Non-default builder/download extensions could alter that condition; no future upstream release or other build-host configuration is certified here. Preserve the zero-HIGH policy and recheck official package/parent releases before selecting a minimal compatible remediation. Do not substitute production-only audit success for the full dependency security gate.

```text
UNIQUE_HIGH_ADVISORY_ROOTS = 1
OPEN_HIGH_DEPENDENCY_ADVISORIES = 1
CONFIRMED_PRODUCT_VULNERABILITIES = 0
PRODUCT_RUNTIME_EXPLOITABILITY = NOT_REACHABLE
BUILD_CHAIN_EXPOSURE = YES
DEPENDENCY_REMEDIATION = NO_SAFE_UPSTREAM_FIX
DEPENDENCY_SECURITY_GATE = FAIL
CLEAN_RELEASE_CANDIDATE = FAIL
ZIP-F01 = CLOSED
ZIP-F02 = CLOSED
ZIP-F03 = CLOSED
ZIP-F04 = CLOSED
PRODUCTION_RELEASE_GATE = NOT_READY
```

Installer-scope incident remains `SAFE_REPRODUCTION_ENVIRONMENT_REQUIRED`; clean Windows profile and upgrade/rollback acceptance remain NOT_VERIFIED. They were not reopened.
