# Approved temporary build-dependency security exception

## Decision and approval fields

| Field | Value |
| --- | --- |
| Exception ID | HAL-SEC-EXCEPTION-GHSA-CH52-4W7C-C8XP |
| Advisory | GHSA-ch52-4w7c-c8xp / CVE-2026-93748 |
| Severity | HIGH |
| Affected installed package | http-cache-semantics@4.2.0 |
| Exception owner | HAL ERP Technical Owner |
| Security/release approver | HAL ERP Release Owner |
| Approval date | 2026-10-04 |
| Review due date (approval + 30 days) | 2026-11-03 |
| Maximum expiration date (approval + 90 days) | 2027-01-02 |
| Expiration date | 2027-01-02, or earlier upon an invalidating condition |
| Current decision | APPROVED_TEMPORARY_EXCEPTION |
| Explicit human confirmation received | YES |
| Approval authority | Explicit human operator confirmation in this session, using the accountable roles supplied below |
| Evidence revalidation date | 2026-10-04 |
| EXCEPTION_BASELINE_HEAD | 601ee99547752d13552368eecb57bfbf6ac8a868 |
| Baseline | develop; clean worktree; HEAD = origin/develop after fetch; git diff --check passed |

This document records explicit human approval of bounded acceptance for one packaging advisory. It does not fix the vulnerability, alter dependencies, suppress npm audit, make the HIGH count zero or approve production release. Codex records the operator's decision and is not the approving authority. Acceptance remains conditional on every validity requirement below.

## Explicit human approval record

The operator supplied these accountable roles and this exact confirmation in the current session:

```text
1. Exception owner: HAL ERP Technical Owner
2. Security/release approver: HAL ERP Release Owner

I approve the temporary GHSA-ch52-4w7c-c8xp build-dependency security exception under the documented 30-day review / maximum 90-day lifetime and invalidation conditions.
```

The accountable roles above came from the operator, not Git identity or an inferred name. Actual approval calendar date is 2026-10-04 in Europe/Istanbul. Review and maximum-expiration dates are calendar-day additions of 30 and 90 days respectively. Any earlier invalidation takes precedence over the maximum date.

**4.3.0 verification completed; remediation was not established:** the official package's integrity and publication were verified, but its max-stale reuse behavior remains the same as 4.2.0 for both previously reproduced scenarios. The two 4.3.0 security-remediation expectations failed. Therefore no dependency change was made. The human operator explicitly accepted the documented temporary build-chain risk after this evidence was presented. This is APPROVED_TEMPORARY_EXCEPTION, not NOT_REQUIRED_REMEDIATED.

## Evidence and current upstream change

Technical evidence: [HTTP_CACHE_SEMANTICS_HIGH_ADVISORY.md](../remediation/HTTP_CACHE_SEMANTICS_HIGH_ADVISORY.md). It preserves the 2026-10-03 triage and records the independent official 4.3.0 source/integrity and deterministic behavioral verification. This exception references that evidence without duplicating the full triage.

The committed deltas between the inspected artifact/source commit `2c639c6f3d11ef0880aeed3aa55b3e71f3c41941` and EXCEPTION_BASELINE_HEAD are the two advisory/exception documents only. Application source, package.json and package-lock.json are identical. The current narrow revalidation confirms full audit HIGH = 1 with only the known root, production audit total = 0, and installed/locked 4.2.0 in the same packaging chain. The retained ASAR hash matches the artifact whose inventory, compiled byte equivalence and absent runtime dependency/import were checked during the previous verification. No new candidate, installer acceptance or broad campaign was performed.

| Evidence | Total | Critical | High | Moderate | Low |
| --- | ---: | ---: | ---: | ---: | ---: |
| Historical full audit, 2026-10-03 | 8 | 0 | 8 | 0 | 0 |
| Current full audit, 2026-10-04 | 1 | 0 | 1 | 0 | 0 |
| Current production-only audit, 2026-10-04 | 0 | 0 | 0 | 0 | 0 |

The historical eight entries represented one advisory root and dependent-package propagation. The current JSON reports only the http-cache-semantics entry. The changed audit representation occurred with no lockfile or installed version change; it does not mean the installed vulnerability is fixed. Unique HIGH advisory roots remain one; executable vulnerable copies remain one. No additional HIGH root or CRITICAL advisory was found.

`npm ls http-cache-semantics --all` and `npm explain http-cache-semantics` confirm installed and locked 4.2.0. No patched version is currently resolved. The introducing packaging path remains:

```text
hal-erp-desktop@0.1.0
  -> electron-builder@26.15.3
  -> app-builder-lib@26.15.3
  -> @electron/get@3.1.0
  -> got@11.8.6
  -> cacheable-request@7.0.4
  -> http-cache-semantics@4.2.0
```

This scope also includes the already documented electron-builder -> dmg-builder@26.15.3 -> app-builder-lib route and installed DMG/Squirrel peer cycles that converge on this same copy. It does not include a future package version or a new introducing path without re-triage. Classification remains PACKAGING_ONLY.

Current registry metadata reports latest http-cache-semantics 4.3.0, official repository `kornelski/http-cache-semantics`, and published gitHead `b1d4bd682fbab0252985de45219f4e7497c0067c`. Configured registry is `https://registry.npmjs.org/`; official tarball origin and SHA-512 integrity were independently verified; publication time is `2026-10-04T02:56:05.593Z`. This version is outside npm's reported affected range `<=4.2.0` and within cacheable-request's existing `^4.0.0` range, but it failed the specified behavioral security acceptance. The range alone cannot establish remediation.

Sources: [official registry metadata](https://registry.npmjs.org/http-cache-semantics), [official release commit](https://github.com/kornelski/http-cache-semantics/commit/b1d4bd682fbab0252985de45219f4e7497c0067c), and [GitHub advisory](https://github.com/advisories/GHSA-ch52-4w7c-c8xp). The GitHub advisory page still lists no patched version at this check. [PR #58](https://github.com/kornelski/http-cache-semantics/pull/58) is closed rather than merged. Source comparison found evaluateRequest/maxAge and related reuse methods identical; 4.3.0's changes concern Vary matching/status reporting. Both synthetic Set-Cookie and proxy-revalidate max-stale cases still reproduce, including serialized policies and bare directives. Neither this result nor advisory disagreement is an audit suppression or approval.

Latest stable electron-builder/app-builder-lib remain 26.15.3, with the same nested @electron/get selection. No parent upgrade, override, fork, downgrade, audit exception or suppression has been applied.

Original proposal-preparation evidence remains under ignored `desktop/release/security-exception-7a13f18-20261004/`. Fresh official-package/source/probe and before/after audit evidence is separately under `desktop/release/http-cache-4.3.0-ad6f5f4-20261004/`. Full audit remains HIGH = 1 and exits 1; production audit and graph commands pass. Eight synthetic policy evaluations include four baseline reproduction/control passes and, for 4.3.0, two control passes and two failed security-remediation expectations. The real downloader's limited synthetic 4.3.0 smoke passes through an in-memory test seam; no dependency files were patched or updated.

Finalization revalidation evidence is separately retained under ignored `desktop/release/exception-finalization-601ee99-20261004/`: full/production audit JSON, npm ls and a single official latest-version query. Latest remains the already reviewed 4.3.0. The full audit contains only GHSA-ch52-4w7c-c8xp; critical/moderate/low are zero, production counts are all zero. No new advisory root, graph change, application-input change or runtime evidence contradiction was found. This did not repeat the upstream investigation or synthetic tests.

## Technical justification and its limits

| Basis | Evidence and current conclusion |
| --- | --- |
| A: Clean production dependency audit | Current production-only audit contains zero vulnerabilities |
| B: Package absent from product | Previously inspected ASAR/resources contain no affected package; unchanged source and ASAR hash preserve the evidence's applicability |
| C: No runtime import path | Recorded main/preload/renderer inspection found no affected package or introducing parent import |
| D: No vulnerable shared runtime cache | The packaged application does not expose this package's shared HTTP response cache or user-controlled cache directives |
| E: Build/packaging scope | Installed dependency chain belongs to electron-builder's artifact downloader |
| F: Product exploit not demonstrated | No advisory-matching exploitation was demonstrated in the packaged product; product runtime is NOT_REACHABLE on this evidence |
| G: No safe upstream remediation | Official 4.3.0 was independently reviewed and does not eliminate the implicated behavior. No verified safe fix has been established; npm fixAvailable alone is insufficient |
| H: Unsupported changes introduce uncertainty | An unverified fork, override or downgrade could create supply-chain/compatibility risk. This is not a reason to avoid reviewing the official release |

Production-only audit success is supported by packaged inventory/import evidence; devDependency labels alone are insufficient. Product conclusions apply to this advisory and the inspected unchanged payload, not every release or all possible application vulnerabilities.

## Residual risk and compensating controls

**RESIDUAL_BUILD_CHAIN_RISK = YES.** A HIGH advisory remains installed in the packaging dependency graph. Exposure is build/packaging tooling; product runtime exposure is not reachable based on current evidence. Potential impact is confidentiality loss if a build integration creates the advisory's shared-cache/request-directive preconditions. The earlier local downloader probe did not exercise the vulnerable cache path in the default configuration; conditional exposure remains. No zero-risk, resolved-vulnerability or build-host security certification is claimed.

Existing evidence-backed controls and limitations:

- Deterministic committed package-lock and the established npm ci workflow; no install or resolution change occurred in this task.
- Current production-only audit is zero; full audit remains visible and failing.
- Recorded packaged runtime inspection, expected six-file ASAR inventory, no vulnerable runtime node_modules, and no affected runtime import path.
- Clean artifact provenance was verified for the prior build commit 2c639c6; it is not a newly generated manifest for the documentation-only EXCEPTION_BASELINE_HEAD 601ee99.
- Exact previously verified artifact hashes: backend JAR `d571bc54d9629b41e3dd188f26b0685afe67e91dcccc4783161c6aef229e5f83`; installer `593dbc93a130e7c453629a34d87148469bf1c37ef15845d89bd1cfa9e49b8a3d`; ASAR `42e9afe852488976a066294b95ab2bd4c6b25ea5a748eb37601154f92f7b940a`. Only the ASAR hash was freshly reread in this narrow revalidation; the other hashes are referenced prior evidence.
- The recorded build used the selected Node 24.21.0 toolchain and clean local checkout; verification used controlled synthetic data/profiles. This establishes a controlled local procedure, not a hermetic or hardened build environment. The owner must verify equivalent controls for the actual release build.
- Dependency changes require review and re-triage before release under this exception. This is a mandatory process condition, not a claim of an independently enforced automated control.

## Exact scope and exclusions

Approved temporary acceptance is only for GHSA-ch52-4w7c-c8xp, http-cache-semantics@4.2.0, through the recorded packaging graph and unchanged runtime evidence. It covers that advisory's dependent-package audit propagation, but cannot cover another advisory root.

Explicit exclusions: runtime vulnerabilities; application-source defects; other npm HIGH findings; future advisory roots; provider security issues; backend dependencies; infrastructure vulnerabilities. A new CRITICAL advisory or additional HIGH advisory root requires independent review and is never silently absorbed. This document grants no provider, deployment or production release approval.

## Mandatory validity conditions

Any approved exception remains valid only while ALL ten conditions hold:

1. The only accepted advisory is GHSA-ch52-4w7c-c8xp, through the recorded package/version/build paths.
2. Production-only audit remains CRITICAL = 0 and HIGH = 0; its established zero-vulnerability result must remain valid.
3. PRODUCT_RUNTIME_EXPLOITABILITY remains NOT_REACHABLE on current candidate evidence.
4. The affected package remains absent from packaged runtime and its runtime import path remains absent.
5. No additional HIGH advisory root is introduced.
6. No CRITICAL advisory is introduced.
7. The dependency graph remains materially equivalent. Every lockfile or named tooling-version change requires security re-triage before reliance on this exception.
8. No evidence demonstrates actual vulnerable build/runtime exploitation in HAL ERP.
9. No safe verified official upstream remediation becomes available. New official candidates trigger immediate review; 4.3.0 was reviewed and failed the specified fix criteria.
10. Release artifacts continue to have clean provenance, exact artifact identity/hash verification and expected packaging/runtime exclusion controls. Prior artifacts do not automatically certify future candidates.

No approval may be inferred from documentation, elapsed time, audit-range interpretation or product-runtime PASS. The named human owner/approver must assess the evidence and all conditions before acceptance.

## Automatic invalidation

An approved exception becomes INVALID immediately, without waiting for the 30-day review, if any of these occurs:

- Safe official upstream remediation is verified.
- The affected package enters packaged runtime.
- Application runtime begins importing the affected dependency path.
- Production-only audit becomes non-zero at any severity.
- A new HIGH advisory root appears or any CRITICAL advisory appears.
- Advisory severity/impact materially increases. Other material impact changes also require review and end the existing decision's scope.
- The electron-builder/app-builder-lib/@electron/get/got/cacheable-request/http-cache-semantics path or dependency graph materially changes.
- package-lock changes without security re-triage; any version change to the named path requires re-triage.
- Evidence contradicts NOT_REACHABLE, or demonstrates actual vulnerable build/runtime exploitation in HAL ERP.
- Required clean provenance, artifact identity or packaging controls are no longer maintained.

Invalidation ends acceptance; it cannot be silently absorbed, waived or automatically renewed. Additional advisories always require independent review.

## Review, expiry and remediation trigger

REVIEW_INTERVAL = 30 DAYS. First review is due 2026-11-03, actual approval date + 30 days; the owner must review at least every 30 days thereafter during the exception's lifetime. Each review checks official upstream remediation, both audits, graph/versions, current runtime exclusion, advisory impact and continued release controls. An overdue mandatory review suspends acceptance until completed; it does not extend the maximum lifetime.

MAXIMUM_EXCEPTION_LIFETIME = 90 DAYS from explicit human approval, without automatic renewal. Expiration is the earliest of:

- an official safe upstream fix becoming available;
- any invalidating condition;
- approval date + 90 days.

Approval date is 2026-10-04; first review due date is 2026-11-03; maximum expiration date is 2027-01-02. Expiration occurs sooner if any invalidating condition is met. Renewal requires new technical revalidation AND new explicit human approval; the lifetime cannot roll forward through routine reviews.

The official 4.3.0 review is complete for the specified fix criteria and rejected it as ineffective: unchanged implicated source methods and two failed behavioral remediation expectations. Follow-on clean install/build/security suites/NSIS were not run because there is no verified remediated graph. Human approval now accepts only this documented build-chain risk temporarily; it does not reverse the technical result. If a safe normal-resolution fix is later verified, remediation takes precedence and this exception becomes INVALID immediately.

## Release gates and authority

Current state, restricted to this advisory's established product-runtime evidence:

```text
CONFIRMED_PRODUCT_VULNERABILITIES = 0
PRODUCT_RUNTIME_SECURITY_GATE = PASS
OPEN_HIGH_DEPENDENCY_ADVISORIES = 1
BUILD_DEPENDENCY_ADVISORY_GATE = ACCEPTED_TEMPORARY_EXCEPTION
SECURITY_EXCEPTION_DECISION = APPROVED
EXPLICIT_HUMAN_CONFIRMATION_RECEIVED = YES
DEPENDENCY_REMEDIATION = NO_SAFE_UPSTREAM_FIX
DEPENDENCY_SECURITY_GATE = PASS_WITH_APPROVED_TEMPORARY_EXCEPTION
PRODUCTION_RELEASE_GATE = NOT_READY
```

The independent 4.3.0 verification supports retaining NO_SAFE_UPSTREAM_FIX for this remediation attempt: an official release exists, but the specified fix is absent. No technical remediation has been performed and the installed advisory remains open. This does not certify every possible alternative dependency graph or future release.

The required explicit human approval was received after the narrow revalidation passed and the evidence/conditions were presented. The build gate is ACCEPTED_TEMPORARY_EXCEPTION while all conditions hold; it must never be relabeled PASS. OPEN_HIGH_DEPENDENCY_ADVISORIES remains 1 and actual npm HIGH counts remain reported. Product-runtime PASS and this conditional build acceptance do not approve the production release.

Decision = APPROVED_TEMPORARY_EXCEPTION and SECURITY_EXCEPTION_DECISION = APPROVED reflect the human risk decision. DEPENDENCY_SECURITY_GATE = PASS_WITH_APPROVED_TEMPORARY_EXCEPTION is a qualified policy acceptance, not an npm audit PASS. PRODUCT_RUNTIME_SECURITY_GATE = PASS, CONFIRMED_PRODUCT_VULNERABILITIES = 0 and OPEN_HIGH_DEPENDENCY_ADVISORIES = 1 remain visible for this advisory's scope. DEPENDENCY_REMEDIATION remains NO_SAFE_UPSTREAM_FIX. PRODUCTION_RELEASE_GATE remains NOT_READY.

HAL ERP Technical Owner maintains evidence and reviews; HAL ERP Release Owner is the supplied approving accountable role. The operator's explicit confirmation and ISO dates are recorded above. Codex records that human decision, not its own approval.

## Change boundary and verification

Finalization updates this exception document, adds a dated policy-status clarification to the technical triage so its historical pending snapshot is not confused with the approved decision, and adds only a concise reference to the existing Phase 6 final release-gate document. package.json, package-lock.json, application/backend source and migrations changed: 0. The previous official-package/synthetic verification is referenced evidence, not repeated work. No root npm install/ci/update/fix, application build/test suites, NSIS, Maven, provider calls, external DB calls, live-data access, commit or push were performed.

ZIP-F01, ZIP-F02, ZIP-F03 and ZIP-F04 remain CLOSED. The parked installer-scope incident and its unverified clean Windows account/upgrade acceptance remain unchanged.

Executed baseline status/branch/HEAD/log/fetch/synchronization/diff checks; narrow full and production audit JSON, npm ls and official latest-version query; committed-delta comparison and retained ASAR SHA-256 continuity check; approval-date clock check and calendar arithmetic; final git diff/check/stat/status. No full triage was restarted. Human approval, accountable roles and dates are recorded only after the explicit operator response.
