# Dependency security remediation

Date: 2026-10-02. Baseline: clean `develop`, HEAD `d0dd845d22af1b36d2e5336191c4ba50ebe5a9ae`.

Scope: DA03, DA01 and DA02 only. Dependency advisory remediation does not establish a previously exploitable HAL ERP product vulnerability. Confirmed product vulnerabilities remain zero. No application business logic, backend dependency, migration or provider implementation changed.

## Baseline and final audit

The current locked graph reproduced **9 HIGH package records**, **3 vulnerable leaf package groups**, and **6 distinct HIGH advisory roots**. Parent records inherit dependency advisories; they are not nine independent vulnerabilities. Baseline npm metadata also reported 4 MODERATE package records, 0 LOW and 0 CRITICAL. Baseline host Node was 24.19.0, npm 11.17.0 and embedded host Undici 7.29.0.

Fresh post-install lockfile audits (`npm audit --package-lock-only --json` and the corresponding `--omit=dev` audit) both report **0 HIGH, 0 MODERATE, 0 LOW, 0 CRITICAL**, and zero total package advisory records. Unique remaining HIGH packages and HIGH advisory roots: zero. Production-only npm audit does not inspect Electron's embedded Node dependencies; those were verified separately in the actual executable.

Local raw evidence is retained under ignored `desktop/release/dependency-security-evidence/`: `baseline-tree.json`, `baseline-audit.json`, `final-audit.json`, `final-production-audit.json`, and `runtime.json`. No new HIGH advisory root was discovered.

## DA03 — Undici and embedded runtime

| Location | Before | After |
| --- | --- | --- |
| npm: node-gyp nested Undici | 6.28.0 | 6.28.1 |
| npm: @electron/get Undici | 7.29.0 | 7.29.1 |
| Electron | 44.0.0 | 44.4.0 |
| Electron embedded Node | 24.18.1 | 24.21.0 |
| Electron embedded Undici | 7.29.0 | 7.29.1 |
| Selected build Node / embedded Undici | 24.19.0 / 7.29.0 | 24.21.0 / 7.29.1 |

HIGH roots: [GHSA-rfgv-xxqx-mfg5](https://github.com/advisories/GHSA-rfgv-xxqx-mfg5) and [GHSA-w293-vg96-wgc3](https://github.com/advisories/GHSA-w293-vg96-wgc3).

Paths: desktop → electron → @electron/get → undici; desktop → electron-builder → app-builder-lib → @electron/rebuild → node-gyp → undici. These npm copies are installation/build tooling, not packaged application modules. Electron's separate embedded Undici is present in the shipped runtime.

Electron is pinned explicitly to 44.4.0, preserving major 44. Its published dependency metadata was inspected. Ordinary targeted Undici resolution selected newer 6.29.0/7.30.0 versions; to minimize this campaign, only the two lock entries' version, registry URL and integrity were set to the verified published 6.28.1/7.29.1 patches. Existing parent ranges admit those patches. Lockfile normalization and clean `npm ci` validated that graph and package integrity. No override or parent upgrade was needed.

The build toolchain now selects Node 24.21.0 in `.node-version` and both CI jobs; desktop engines require `>=24.21.0 <25`. Local verification used the official Node Windows archive with published SHA-256 `158f7685b44de51f6c0df1d153526cbcd3e1bc739a8dfc607721cef75de9e541`, scoped under ignored `backend/target/dependency-tools/`. System Node was not replaced. Effective local npm was 11.19.0. The selected build process and both installed/packaged Electron executables independently reported patched embedded Undici.

Security regression evidence includes actual production ASAR startup through the existing secure packaged-handler harness, custom protocol serving, BrowserWindow security settings, navigation/window-open restrictions, exposed preload bridge, and rejected unrelated IPC sender versus accepted owning sender. Context isolation, sandbox, disabled Node integration and web security remain intact. Real Electron PDF generation succeeded; this does not certify deployment or installer signing.

## DA01 — brace-expansion

| Major line | Before | After | Lockfile copies |
| --- | --- | --- | --- |
| 1.x | 1.1.18 | 1.1.21 | 3 |
| 2.x | 2.1.4 | 2.1.7 | 2 |
| 5.x | 5.0.9 | 5.0.12 | 1 |

HIGH roots: [GHSA-qhr7-859c-m2p7](https://github.com/advisories/GHSA-qhr7-859c-m2p7) and [GHSA-6j4f-fj2g-mc7p](https://github.com/advisories/GHSA-6j4f-fj2g-mc7p). The chosen patches also remove the related MODERATE quadratic-expansion advisory.

All paths enter through electron-builder/app-builder-lib tooling: @electron/asar/glob/minimatch (1.x), @electron/universal/dir-compare/minimatch (1.x), @electron/universal/minimatch (2.x), ejs/jake/filelist/minimatch (2.x), and app-builder-lib/minimatch (5.x). Shared installation entries are counted once, even where multiple paths use them. No brace-expansion module is included in the final application ASAR.

Explicit targeted ordinary lockfile resolution preserved each major line; there are no overrides. Tests exercised all three actual installed major lines with ordinary brace globs and bounded hostile nesting/comma inputs. Real builder file matchers preserved compiled application inclusion and source/test/dependency exclusions. ASAR creation and Windows NSIS packaging passed.

## DA02 — fast-uri

Before 3.1.6; after 3.1.8. HIGH roots: [GHSA-qw65-cvwx-89v3](https://github.com/advisories/GHSA-qw65-cvwx-89v3) and [GHSA-58mr-gqgx-xq4g](https://github.com/advisories/GHSA-58mr-gqgx-xq4g). The same patch also removes the related MODERATE host-normalization advisory.

Path: desktop → electron-builder 26.15.3 → app-builder-lib 26.15.3 → ajv 8.20.0 → fast-uri. AJV's existing declared range accepts the 3.x patch. Explicit targeted ordinary resolution required neither an override nor an AJV/builder upgrade. This is packaging/configuration-validation tooling; its module is absent from the final application ASAR.

The actual installed parser rejected malformed port injection and preserved ordinary URI roundtrips offline. Current builder/NSIS configuration passed the real AJV validation boundary. Production build, ASAR and NSIS creation passed.

## Lockfile and CI review

Only ten existing package entries changed version/registry URL/integrity: Electron, two Undici entries, six brace-expansion entries and fast-uri. No package entries were added or removed. Apart from root Electron/Node declarations, other package metadata, parent ranges, install hooks and registry sources are unchanged. React, Vite, TypeScript, electron-builder and AJV did not drift. No dependency overrides were added.

The existing least-privilege workflow retains `contents: read`, Java 21, explicit backend test selections and disposable Testcontainers-only database verification. Desktop uses clean locked installation and the patched Node selection. Diagnostics and new dependency/packaged runtime regressions were added to its existing focused test commands. The desktop/source-contract workflow commands were validated locally. Hosted GitHub Actions execution is not claimed; backend commands were not rerun because backend behavior/dependencies are unchanged and outside this campaign.

No `npm audit fix`, broad `npm update`, framework major upgrade, new dependency or provider/network exploit probe was used. Package installation and official release/registry downloads were the only required external build traffic. Existing unrelated deprecation/install-script allowlist warnings were not used as grounds to broaden scope; build and package verification completed successfully.

## Verification commands and results

All desktop commands below used the selected Node 24.21.0 toolchain. Registry/cache or parent-path sandbox blocks were rerun with the required execution permission; they did not become unresolved test failures.

| Verification | Result |
| --- | --- |
| Baseline `npm ls --all`, audit and published patch metadata inspection | Complete |
| Targeted lockfile resolution; `npm ci` | PASS |
| `npm ls undici brace-expansion fast-uri electron --all`; `npm explain` for each affected group | Patched paths confirmed |
| Focused TS tests (navigation, encoding, presentation, catalog, export, session integrity, permission-context canonicalization) | 49/49 PASS |
| Mounted user/report races and support diagnostics | 51/51 PASS |
| Provenance and CI/source static tests | 14/14 PASS |
| Backup/restore source contract tests | 12/12 PASS |
| Secure packaged navigation and new dependency-security tests | 11/11 PASS |
| **Total Node test cases** | **137 executed; 137 passed; 0 failed; 0 errors; 0 skipped** |
| Real Electron PDF, separate standalone check | PASS: 61,699-byte, 4-page PDF; portrait/landscape and print output verified |
| Reconciliation source contract, separate script check | PASS: 28 candidates, 7 definite, 21 potential, 28 read-only sections |
| Phase 5 certification source contract, separate script check | PASS: 86 items, 17 synthetic fixtures; no provider certification claimed |
| Phase 6 release-gate source contract, separate script check | PASS; external/deferred gates remain |
| `npm run typecheck`, `npm run build`, `npm run package:win` | PASS |
| Installer payload inspection | Embedded executable and ASAR hashes match verified unpacked files; temporary extraction removed |
| New manifest generation and verification | PASS |
| Full lockfile and production-only npm audit | Zero advisories |

Focused TS command: `node --experimental-specifier-resolution=node --test --experimental-test-isolation=none tests/rendererNavigation.test.ts tests/einvoiceEncoding.test.ts tests/reportPresentation.test.ts tests/reportCatalog.test.ts tests/documentExport.test.ts tests/mega3SessionIntegrity.test.ts tests/reportPermissionContext.test.ts`.

Mounted command: `node --test tests/userRouteIdentity.test.cjs tests/reportResponseOwnership.test.cjs tests/supportDiagnostics.test.cjs`. F08: eight mounted scenarios; F09: 29 mounted scenarios, plus browser encoding test and suite containers included in the runner count. Actual F09 reproduction emitted `requestsBefore=2`, `requestsAfter=3`, `oldAdminRowsAccepted=false`, `staleSaveBoundary=NOT_REACHED`. Navigation predicates: 19 test cases; diagnostics: 11; secure packaged-window regression: one runtime case. All remain passing under the patched runtime.

Other commands: `node --test scripts/tests/artifactProvenance.test.cjs scripts/tests/wave3Contracts.test.cjs`; the four existing backup/reconciliation/phase5/phase6 source-contract scripts; `node --test tests/packagedNavigation.test.cjs tests/dependencySecurity.test.cjs`; and standalone `node tests/pdfExport.test.cjs`. Synthetic PDF output is retained in ignored `desktop/release/dependency-security-evidence/report-electron-44.4.0.pdf`.

## Artifact evidence

New, write-once local build receipt: `desktop/release/dependency-security-build-20261002.json`.

New, write-once local manifest: `desktop/release/dependency-security-provenance-20261002.json`, generated after this build and verified with the existing `scripts/release/artifactProvenance.cjs` tool. Earlier manifests were not overwritten. This is traceability, not cryptographic signing/authenticity or installer deployment certification.

- Git commit: `d0dd845d22af1b36d2e5336191c4ba50ebe5a9ae`; **worktreeDirty=true**, honestly representing uncommitted remediation.
- Build-input fingerprint: `13ebe8916698ab333c24c9f0728a5e12bc500e69443a49c74626b312c5d0e07d`.
- Build environment: Windows x64, Node 24.21.0; installed Java 21.0.12 recorded as environment metadata only.
- Installer: `desktop/release/HAL ERP Setup 0.1.0.exe`, version 0.1.0, **111,657,815 bytes**, SHA-256 `558982d1869c4e1d3c4fbda17465130990f8b259faac001eb7ae2da12bd57677`.
- ASAR: `desktop/release/win-unpacked/resources/app.asar`, **2,111,650 bytes**, SHA-256 `a150ea8dac33a6fbcaa6a73184c478d647df97fb0989f42e35e19247ec341bcc`.
- Executable SHA-256: `6cbf2672206ce627c47ee608614e9c95fb7f8fcc81b1054a57606c77f8f4e24f`; the installer payload matches the unpacked executable byte for byte.
- Actual runtime probe: Electron 44.4.0 / Node 24.21.0 / Undici 7.29.1. ASAR inventory contains exactly the compiled main, preload, renderer and package metadata, with compiled bytes matching build output and no node_modules.

Provenance commands used `begin --kind desktop --receipt desktop/release/dependency-security-build-20261002.json --allow-dirty`, then `generate --receipt ... --output desktop/release/dependency-security-provenance-20261002.json`, then `verify --manifest ...`. No backend JAR was rebuilt or included in this desktop-only manifest; no claim is made about a reused JAR's freshness.

## Final state and limitations

DA03 = CLOSED. DA01 = CLOSED. DA02 = CLOSED. CURRENT_HIGH_ADVISORY_ROOTS = 0. OPEN_HIGH_DEPENDENCY_ADVISORIES = 0. CONFIRMED_PRODUCT_VULNERABILITIES = 0. DEPENDENCY_REMEDIATION = PASS.

No new dependency advisory or dependency-induced application regression was found. External database calls: NONE. Provider calls: NONE. Live customer data: NONE. Migrations and backend/desktop business source: unchanged. No commit or push performed. Permanent regression tests and ignored local build/evidence artifacts are retained; temporary installer extraction was removed.

The audit result reflects current registry metadata and this resolved graph, not a guarantee against future advisories. Hosted CI, deployment validation, signing, external/provider/regulatory, business and other existing production gates remain separate. **PRODUCTION_RELEASE_GATE = NOT_READY**.
