# Temporary build-dependency security exception proposal

## Decision and approval fields

| Field | Value |
| --- | --- |
| Exception ID | HAL-SEC-EXCEPTION-GHSA-CH52-4W7C-C8XP |
| Advisory | GHSA-ch52-4w7c-c8xp / CVE-2026-93748 |
| Severity | HIGH |
| Affected installed package | http-cache-semantics@4.2.0 |
| Exception owner | TBD |
| Security/release approver | TBD |
| Approval date | TBD |
| Expiration date | TBD |
| Current decision | PENDING_APPROVAL |
| Current approval eligibility | PENDING_HUMAN_RISK_REVIEW; no acceptance granted |
| Evidence revalidation date | 2026-10-04 |
| Reviewed HEAD | ad6f5f48b90b6b35a724630c54959236f9715c0a |
| Baseline | develop; clean worktree; HEAD = origin/develop after fetch; git diff --check passed |

This document proposes accountable, bounded acceptance of one packaging advisory. It grants no approval, changes no audit policy or dependency, and does not claim the vulnerability is fixed. Codex is not an approving authority. A human decision must be recorded explicitly before any exception can take effect.

**4.3.0 verification completed; remediation was not established:** the official package's integrity and publication were verified, but its max-stale reuse behavior remains the same as 4.2.0 for both previously reproduced scenarios. The two 4.3.0 security-remediation expectations failed. Therefore no dependency change was made and this proposal remains PENDING_APPROVAL, not APPROVED or NOT_REQUIRED_REMEDIATED. The human owner/approver must consider the recorded rejection evidence before any risk decision.

## Evidence and current upstream change

Technical evidence: [HTTP_CACHE_SEMANTICS_HIGH_ADVISORY.md](../remediation/HTTP_CACHE_SEMANTICS_HIGH_ADVISORY.md). It preserves the 2026-10-03 triage and now records the independent official 4.3.0 source/integrity and deterministic behavioral verification. This proposal references that evidence without duplicating the full triage.

The committed deltas between the inspected artifact/source commit `2c639c6f3d11ef0880aeed3aa55b3e71f3c41941` and reviewed HEAD are the two advisory/exception documents only. Application source, package.json and package-lock.json are identical and remain unchanged by this verification. Retained ASAR inventory, compiled byte equivalence and absent runtime dependency/import were freshly checked. No new candidate, installer acceptance or broad application campaign was performed.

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

**RESIDUAL BUILD-CHAIN RISK EXISTS.** A HIGH advisory remains installed in the packaging dependency graph. Exposure is build/packaging tooling; product runtime exposure is not reachable based on current evidence. Potential impact is confidentiality loss if a build integration creates the advisory's shared-cache/request-directive preconditions. The earlier local downloader probe did not exercise the vulnerable cache path in the default configuration; conditional exposure remains. No zero-risk or build-host security certification is claimed.

Existing evidence-backed controls and limitations:

- Deterministic committed package-lock and the established npm ci workflow; no install or resolution change occurred in this task.
- Current production-only audit is zero; full audit remains visible and failing.
- Recorded packaged runtime inspection, expected six-file ASAR inventory, no vulnerable runtime node_modules, and no affected runtime import path.
- Clean artifact provenance was verified for the prior build commit 2c639c6; it is not a newly generated manifest for the documentation-only HEAD ad6f5f4.
- Exact previously verified artifact hashes: backend JAR `d571bc54d9629b41e3dd188f26b0685afe67e91dcccc4783161c6aef229e5f83`; installer `593dbc93a130e7c453629a34d87148469bf1c37ef15845d89bd1cfa9e49b8a3d`; ASAR `42e9afe852488976a066294b95ab2bd4c6b25ea5a748eb37601154f92f7b940a`. Only the ASAR hash was freshly reread in this narrow revalidation; the other hashes are referenced prior evidence.
- The recorded build used the selected Node 24.21.0 toolchain and clean local checkout; verification used controlled synthetic data/profiles. This establishes a controlled local procedure, not a hermetic or hardened build environment. The owner must verify equivalent controls for the actual release build.
- Dependency changes require review and re-triage before release under this proposal. This is a mandatory process condition, not a claim of an independently enforced automated control.

## Exact scope and exclusions

Proposed acceptance is only for GHSA-ch52-4w7c-c8xp, http-cache-semantics@4.2.0, through the recorded packaging graph and unchanged runtime evidence. It can cover that advisory's dependent-package audit propagation, but cannot cover another advisory root.

Explicit exclusions: runtime vulnerabilities; application-source defects; other npm HIGH findings; future advisory roots; provider security issues; backend dependencies; infrastructure vulnerabilities. A new CRITICAL advisory or additional HIGH advisory root requires independent review and is never silently absorbed. This document grants no provider, deployment or production release approval.

## Mandatory conditions and invalidation

1. Acceptance applies only to GHSA-ch52-4w7c-c8xp and the recorded package/version/packaging paths.
2. PRODUCT_RUNTIME_EXPLOITABILITY must remain NOT_REACHABLE, supported by current candidate evidence.
3. Production audit must remain CRITICAL = 0 and HIGH = 0; the clean-runtime justification also requires its zero-vulnerability result to remain valid.
4. Every new CRITICAL advisory or additional HIGH root is excluded and requires independent review. Keep the complete audit visible.
5. Any package-lock change suspends applicability pending re-triage, even if an initial review considers it unrelated.
6. Any version change to electron-builder, app-builder-lib, @electron/get, got, cacheable-request or http-cache-semantics requires re-triage. New introducing paths require the same review.
7. A newly published official remediation candidate triggers immediate remediation review. The 4.3.0 trigger was investigated and rejected as a behavioral fix; future official candidates require the same review. Availability of an official safe fix ends any exception; do not wait for the periodic review.
8. Appearance of the affected package in the packaged runtime makes the exception INVALID immediately.
9. Demonstrated actual runtime reachability makes the exception INVALID immediately.
10. A material advisory severity/impact change suspends acceptance pending independent review and ends this proposal's existing scope.
11. Keep exact artifact identity, provenance and packaged exclusion evidence for the release using any approved exception; previous artifacts do not automatically certify future candidates.
12. No approval may be inferred from preparation, documentation, elapsed time or the product-runtime PASS classification. The human owner/approver must explicitly assess the failed 4.3.0 verification and all conditions before any acceptance decision.

## Review, expiry and remediation trigger

EXCEPTION_REVIEW_INTERVAL = 30 days. If approved, the owner must record the first review due at approval + 30 days and review at least every 30 days thereafter. Each review checks official upstream remediation, both audits, graph/versions, current runtime exclusion, advisory impact and continued release controls. An overdue mandatory review suspends acceptance until completed; it does not extend the maximum lifetime.

Maximum exception lifetime: 90 days from explicit human approval, without automatic renewal. Expiration is the earliest of:

- an official safe upstream fix becoming available;
- runtime reachability changing;
- a material dependency graph change;
- a material advisory severity/impact change;
- approval date + 90 days.

Approval and expiration dates remain TBD because there is no approval. When a human decision is recorded, the owner must calculate the latest expiration date and monitor earlier event-triggered expiry. A change requires a fresh decision; the lifetime cannot roll forward through routine reviews.

The official 4.3.0 review is complete for the specified fix criteria and rejected it as ineffective: unchanged implicated source methods and two failed behavioral remediation expectations. Follow-on clean install/build/security suites/NSIS were not run because there is no verified remediated graph. The next accountable decision is human risk review of this still-pending proposal or assessment of a future genuine upstream fix. This document approves neither. If a safe normal-resolution fix is later verified, remediation takes precedence and this exception becomes unnecessary/ineligible.

## Release gates and authority

Current state, restricted to this advisory's established product-runtime evidence:

```text
CONFIRMED_PRODUCT_VULNERABILITIES = 0
PRODUCT_RUNTIME_SECURITY_GATE = PASS
OPEN_HIGH_DEPENDENCY_ADVISORIES = 1
BUILD_DEPENDENCY_ADVISORY_GATE = PENDING_EXCEPTION_APPROVAL
SECURITY_EXCEPTION_DECISION = PENDING_APPROVAL
EXCEPTION_APPROVAL_ELIGIBILITY = PENDING_HUMAN_RISK_REVIEW
DEPENDENCY_REMEDIATION = NO_SAFE_UPSTREAM_FIX
DEPENDENCY_SECURITY_GATE = FAIL
PRODUCTION_RELEASE_GATE = NOT_READY
```

The independent 4.3.0 verification supports retaining NO_SAFE_UPSTREAM_FIX for this remediation attempt: an official release exists, but the specified fix is absent. No technical remediation has been performed and the installed advisory remains open. This does not certify every possible alternative dependency graph or future release.

Only if every condition still holds and the named human security/release approver explicitly approves after considering the verification evidence may the build gate become ACCEPTED_TEMPORARY_EXCEPTION. It must never be relabeled PASS. OPEN_HIGH_DEPENDENCY_ADVISORIES remains 1 and actual npm HIGH counts remain reported. Product-runtime PASS does not approve the build exception or the production release.

The owner maintains evidence and reviews; the security/release approver accepts or rejects residual risk and records the decision/date. Owner, approver, approval date and expiration date are TBD. Codex supplies the proposal and evidence, not approval.

## Change boundary and verification

This verification updates the two advisory/exception documents only; the historical review-stage findings register remains unchanged. package.json, package-lock.json, application/backend source and migrations changed: 0. Official-package inspection and synthetic verification occurred only in ignored evidence, without installed file patches. No root npm install/ci/update/fix, application build/test suites, NSIS, Maven, provider calls, external DB calls, live-data access, commit or push were performed.

ZIP-F01, ZIP-F02, ZIP-F03 and ZIP-F04 remain CLOSED. The parked installer-scope incident and its unverified clean Windows account/upgrade acceptance remain unchanged.

Executed baseline/fetch/synchronization and final git checks; before/after full and production audit JSON, npm ls/explain, configured registry/version/integrity/publication queries; official npm pack inspection and SHA-512 verification; source diff and deterministic policy/downloader probes; retained package graph/inventory/import/hash inspection. The earlier broad triage was not restarted. Only documentation changes are expected in the worktree, with raw responses retained as ignored local evidence.
