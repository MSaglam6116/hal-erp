# RC-01 clean final release candidate

Evidence date: 2026-10-05, Europe/Istanbul. Candidate ID: `RC01-20261005-2bf518c`.

**RC_01_CLEAN_FINAL_CANDIDATE = PASS. PRODUCTION_RELEASE_GATE = NOT_READY.**

This closes candidate construction and provenance only. Previously closed application findings remain closed; confirmed remaining product defects remain zero. Deployment, business, provider, environment and final release-smoke gates are not certified by this build. No installation or broad E2E campaign was repeated.

## Reviewed baseline and build isolation

- FINAL_SOURCE_HEAD: `2bf518cdcf88e9e604de51e452d0565f2be3c6dd`.
- Branch: `develop`; owner checkout initially clean; HEAD equalled `origin/develop` after successful `git fetch origin --prune`; `git diff --check` passed.
- The owner checkout's existing `backend/target/backend-0.1.0.jar` was locked by an existing process. No running backend, database or prior artifact was stopped, modified or reused.
- Fresh build root: `C:\Users\ASUS\IdeaProjects\hal-erp\.tmp-rc01-20261005-2bf518c\build-source`. Created by `git clone --local --no-hardlinks --branch develop --single-branch` from the synchronized owner repository. Its HEAD and branch matched, and its worktree was clean before the receipt, throughout builds and at final verification. Preserve this build root for verification of the official relative-path manifest.
- WORKTREE_DIRTY: `false` for the build receipt, official provenance and final candidate. The only owner-repository change after the build is this evidence document.
- Production-input fingerprint of the actual clean build checkout: `939e85d1e68f00da6169e6234ff3627989148dd1b196d0c52434b8d50f9f4816`.
- Owner-checkout input fingerprint: `ca4635cf7185e1be07ce2537cf17b9eb83b8a2265ba98b94f6ba962fc87ced48`.
- All tracked files were compared before building: 141 byte differences were exclusively CRLF/LF checkout differences; every file matched after CRLF-to-LF normalization. The fingerprints are byte-sensitive, so they are recorded separately. No application or build configuration was edited. An initial unused preparation clone at `.tmp-rc01-20261005-2bf518c/source` was not used for the receipt or artifacts.

## Exact retained artifacts

Retained directory: `C:\Users\ASUS\IdeaProjects\hal-erp\desktop\release\rc01-20261005-2bf518c`.

| Artifact / filename in retained directory | Bytes | SHA-256 |
| --- | ---: | --- |
| Backend / `backend-0.1.0.jar` | 62,874,592 | `99cea4bece9f0f1928d6adaf9250f607afde4c39e9907dd16840888a6ece0778` |
| NSIS / `HAL ERP Setup 0.1.0.exe` | 111,658,705 | `97539b4a09934c2d023ebe9a7b52a39a6e27d29ab29d0acdf8886ae301601524` |
| ASAR / `app.asar` | 2,122,551 | `9fe2b8860205a674dc5c93e6df837768c7f15eed70989aaf5fa2236a0804ac41` |

Original fresh build outputs are respectively `backend/target/backend-0.1.0.jar`, `desktop/release/HAL ERP Setup 0.1.0.exe` and `desktop/release/win-unpacked/resources/app.asar` under the build root. Retained copies were independently checked for matching byte lengths and SHA-256. No historical evidence was overwritten.

Artifact modification times UTC: JAR `2026-10-04T21:24:35.806Z`; installer `2026-10-04T21:25:16.326Z`; ASAR `2026-10-04T21:24:41.588Z`. The immutable records below contain receipt/start, generation and retention timestamps; every build output postdates the receipt.

## Build and write-once provenance

Repository-supported contract: [Release artifact provenance](../../production/RELEASE.md#artifact-provenance). Backend and desktop release versions remain `0.1.0`.

Toolchain: Java `21.0.12`, Maven `3.9.16`, build Node `24.21.0`, npm `11.19.0`, electron-builder `26.15.3`; Windows x64. The selected Node executable is the existing repository-local `backend/target/dependency-tools/node-v24.21.0-win-x64/node.exe`; its directory was prepended to the build process PATH only.

Operations, in the clean build checkout:

1. Invoked the existing `scripts/release/artifactProvenance.cjs` exported `begin` API through Node stdin with `kind: all`, the clean build root and receipt `desktop/release/rc01-20261005-2bf518c/build-receipt.json`. No dirty override was used.
2. Backend: `mvn -o "-DskipTests" "-Dmaven.jar.forceCreation=true" package` — PASS; production Spring Boot JAR repackaged. Test sources compiled; backend tests were intentionally not executed.
3. Desktop: `npm ci` — PASS; lockfile unchanged.
4. Desktop: `npm run package:win` — PASS; runs typecheck, production main/preload/renderer build and NSIS. `perMachine=false`; no installer was executed.
5. Fresh `npm audit --json`, `npm audit --omit=dev --json`, `npm ls http-cache-semantics --all --json`, and a narrow `npm view http-cache-semantics version --json` query; results retained.
6. `node --test --test-concurrency=1 tests/dependencySecurity.test.cjs tests/packagedNavigation.test.cjs` — 11 passed, 0 failed, 0 skipped.
7. `node --test scripts/tests/artifactProvenance.test.cjs` — 7 passed, 0 failed, 0 skipped.
8. `node scripts/release/artifactProvenance.cjs generate --receipt desktop/release/rc01-20261005-2bf518c/build-receipt.json --output desktop/release/rc01-20261005-2bf518c/provenance.json` — PASS.
9. `node scripts/release/artifactProvenance.cjs verify --manifest desktop/release/rc01-20261005-2bf518c/provenance.json` — PASS; independent artifact hashing also matched.

The first parallel two-file packaging test attempt had 10 passes and one Electron first-use extraction collision (`os error 183`, existing extraction directory). Both test processes attempted to initialize the tooling Electron installation concurrently. The final sequential execution passed all 11 checks without source, test, dependency or configuration changes. Both attempt logs are retained; this was not an application defect or an omitted failing check.

Write-once records, retained in the candidate directory:

- `build-receipt.json` and `provenance.json`: official tooling records. Their relative artifact paths resolve against the preserved **build root**, not the retained-copy directory or owner checkout.
- `candidate-details.json`: supplemental branch, runtime, ASAR, toolchain, commands, audit and independent hash evidence for original build outputs. Its provenance-command list includes the supported CLI equivalent of the programmatic begin operation; the actual invocation is recorded above and in the final candidate record.
- `RC01_CANDIDATE.json`: authoritative retained-copy paths, sizes and hashes, exact HEAD/tree, clean build status, fingerprints, timestamps, runtime/toolchain, exception evaluation, evidence-file hashes and original verification root. Created exclusively; SHA-256 `c1e3e203fbbcd0ab8adf7f2159e5971dda7c2e75fa7e6b951dfdd4d1999b483a`.

To reverify the official manifest, run the step-9 command from the preserved build root with the selected Node. Its unchanged clean source state and original artifacts are required. To verify retained copies independently, compare their sizes/hashes and the evidence-file hashes in `RC01_CANDIDATE.json`. Hashes establish identity/integrity; they do not establish Authenticode signing, installation acceptance or production certification.

## Packaging security and runtime

The packaged executable's Node-only version probe reported Electron **44.4.0**, Node **24.21.0**, Undici **7.29.1**. It did not start the backend or make network requests.

ASAR inventory contains exactly six files: package metadata and compiled main/preload/renderer output. Tests compare compiled bytes to ASAR bytes; no runtime `node_modules` or packaging dependency is included. Additional inspection found no import/require of the introducing packaging packages. `PACKAGED_HTTP_CACHE_SEMANTICS_PRESENT = NO`; `APPLICATION_RUNTIME_IMPORT_REACHABLE = NO`.

The secure hidden-window check executes the real compiled main/preload/renderer from ASAR, with HTTP(S) requests cancelled. Renderer `require` is unavailable; `contextIsolation`, `sandbox` and `webSecurity` remain enabled, `nodeIntegration` disabled, the bridge functions, and navigation/protocol confinement and unsaved-change IPC sender checks pass. This is packaging verification, not installed-account acceptance.

## Dependency-policy revalidation

| Audit | Total | Critical | High | Moderate | Low | Exit |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Full exact locked graph | 1 | 0 | 1 | 0 | 0 | 1 |
| Production-only exact locked graph | 0 | 0 | 0 | 0 | 0 | 0 |

The full audit **does not pass without an exception**. Its one root is `GHSA-ch52-4w7c-c8xp`, installed `http-cache-semantics@4.2.0`, one dev/build-only copy. The established chain remains:

`electron-builder@26.15.3 -> app-builder-lib@26.15.3 -> @electron/get@3.1.0 -> got@11.8.6 -> cacheable-request@7.0.4 -> http-cache-semantics@4.2.0`.

The locked DMG/Squirrel peer paths converge on the same copy; raw `dependency-paths.json` records the graph. The parsed lockfile exactly matches the committed lockfile. No parent/dependency versions, overrides or audit suppression changed.

The [approved exception](../../release/SECURITY_EXCEPTION_GHSA_CH52_4W7C_C8XP.md) still applies: approval `2026-10-04`, owner **HAL ERP Technical Owner**, approver **HAL ERP Release Owner**, review due `2026-11-03`, maximum expiration `2027-01-02` or earlier invalidation. No new root, CRITICAL finding, production vulnerability, runtime inclusion/import or material graph change was found. Latest registry version remains the already independently reviewed `4.3.0`; its unverified/failed fix behavior is preserved in the [technical advisory evidence](../../remediation/HTTP_CACHE_SEMANTICS_HIGH_ADVISORY.md). No full upstream reinvestigation or new exception approval was performed.

`RESIDUAL_BUILD_CHAIN_RISK = YES`; `OPEN_HIGH_DEPENDENCY_ADVISORIES = 1`; `DEPENDENCY_REMEDIATION = NO_SAFE_UPSTREAM_FIX`; `PRODUCT_RUNTIME_SECURITY_GATE = PASS`; `BUILD_DEPENDENCY_ADVISORY_GATE = ACCEPTED_TEMPORARY_EXCEPTION`; `DEPENDENCY_SECURITY_STATUS = PASS_WITH_APPROVED_TEMPORARY_EXCEPTION`; `SECURITY_EXCEPTION_APPLICABLE = YES`. Continue the documented 30-day review / maximum 90-day lifetime and automatic invalidation conditions. The vulnerability is not fixed.

## Scope and final checks

Application source, tests, dependencies, migrations and configuration changed: **0**. External DB accesses, provider calls and live-data accesses: **0**. No backend was launched, no Docker environment created or altered, and no existing installation was touched. No execution-policy changes, unrestricted Maven tests, commit or push occurred.

Final `git diff --check` passed. Owner-repository status showed only this new evidence directory (`?? docs/release-readiness/rc01/`); the preserved build checkout remained clean and HEAD still equalled `origin/develop`. Final official provenance verification passed again. PowerShell `Get-FileHash -Algorithm SHA256` independently matched all three retained artifacts and the write-once candidate record. Generated candidate artifacts/provenance are retained in ignored release/build directories, outside the tracked source diff. Prior evidence is retained unchanged.

**CONFIRMED_REMAINING_PRODUCT_DEFECTS = 0. PRODUCTION_RELEASE_GATE = NOT_READY.**
