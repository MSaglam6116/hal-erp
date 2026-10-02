# A-to-Z re-audit Wave 1 remediation

Date: 2026-10-02. Baseline: clean `develop`, HEAD `dc3812965b329e33916ad09019f3e00a05326f5b`.
Scope: F01, F02, F04, F05, F08 only. This checkpoint preserves the fresh audit finding IDs and records independently checked current-source fixes. It does not replace historical audit or release evidence. Changes are uncommitted.

| Finding | Severity | Current root cause | Verified correction | Status |
|---|---|---|---|---|
| F01 | HIGH | Transactional self-service password change loaded an unversioned user without the administrative security-writer locks. A stale Hibernate update could overwrite committed deactivation/securityVersion. | Organization lock before user loading, then canonical user row lock; platform self-service sibling also locks its row. | CLOSED |
| F02 | MEDIUM | Opening unit costs were rounded by the two-place money parser during validation/materialization despite NUMERIC(19,4) storage. | Dedicated exact four-place parser in validation and materialization; generic money is unchanged. | CLOSED |
| F04 | MEDIUM | Reference fetch discarded truncation; cache and workplace consumers could infer completeness/absence from a retained prefix. | Local ReferenceResult carries entries and truncation; incomplete cache sync records failure/stale evidence without changing entries; workplace verification rejects incomplete evidence. | CLOSED |
| F05 | MEDIUM | Read parser accepted unrelated local-name XML wrappers; write parser also lacked root/body identity. | Shared SOAP 1.1 Envelope/Body/payload validation; read wrapper bound to requested operation and local WSDL namespace; Sonuc identity/cardinality checked; write parser shares envelope validation. | CLOSED |
| F08 | MEDIUM | Late A responses populated detail/access state under route B, whose ID was used for mutations. | Existing RouteIdentityGuard binds load and mutation completions to a route generation; loaded ID and route ID must agree before mutation. | CLOSED |

## Implementation and runtime evidence

### F01

`AuthService.changePassword` now follows the existing `UserService` organization -> AppUser pessimistic lock order inside its existing transaction, before reading mutable user state. Status, access, profile and reset administrative writers use this order; organization session invalidation also participates in the organization lock. AppUser has no optimistic version, so the ordering is material. Password policy, BCrypt encoding, audit, tenant ownership and securityVersion behavior remain intact. An authenticated request already in flight can finish its password change after deactivation, but cannot reactivate the account.

The platform branch uses `PlatformUserRepository.findByIdForUpdate` rather than an unlocked read; this is the immediate self-service sibling of the same root cause.

`PasswordChangeLockTests` proves normal operation, lock order, one increment, preservation of locked inactive/role state, current-password rejection, unchanged weak-password policy and wrong-organization rejection. Existing security audit, access and JWT tests pass.

`Wave1SecurityImportHksPostgresTests` uses real Spring/JPA services, separate transactions/connections, latches and PostgreSQL `pg_blocking_pids` to hold the administrative transaction until the password transaction is actually blocked. There is no simultaneous-start-only claim, arbitrary sleep, or ambient rollback transaction. Fresh committed reads prove:

- Deactivation + password change: active=false, securityVersion=2, original roles retained, new encoded password matches.
- Administrative access change + password change: MANAGER role retained, active=true, securityVersion=2, new encoded password matches.
- Real MockMvc/security-filter requests after deactivation: login with the new password=401; original-version JWT=401; current-version JWT for the disabled user=401.

### F02

`ImportRowValidator.unitCost` and `ImportChunkService.inventory` enforce the current OpeningInventoryRecord/Lot NUMERIC(19,4) contract. Nonnegative values exactly representable at four places are accepted, including zero, 0.0001, 1.2300, 1.2345 and normal two-place values. Decimal comma is supported. Maximum value 999999999999999.9999 is accepted. Extra nonzero fractional precision, negatives, invalid/ambiguous input and overflow are rejected rather than rounded; extra trailing zeroes are accepted when exactly representable. Generic two-place money rounding is unchanged.

`OpeningUnitCostTests` has 17 cases. The real synthetic CSV opening-inventory lifecycle stages `1.2345`, confirms COMPLETED, and commits both opening-record unit_cost and lot opening_unit_cost as 1.2345 with quantity 1000.000. Stored quantity * unit_cost is 1234.5000. A real completed sale consumes the lot; the real profitability report returns knownCost=1234.50 and grossProfit=765.50 for revenue 2000.00. This is opening-inventory evidence, not an inference from CUSTOMER recovery tests.

### F04

`HksReferenceGateway.ReferenceResult` preserves returned rows and `truncated` without exposing provider parser objects. Gateway tests prove propagation. `HksReferenceCacheWriter.success` refuses truncated results before changing entries and uses the existing DATA_QUALITY_ERROR / TRUNCATED_RESULT failure contract. With previous success it records STALE; without previous success it records SYNC_FAILED and no successful-sync timestamp. It does not merge the partial prefix into a complete cache. `HksWorkplaceVerificationService.verify` refuses truncated results before recording either presence or absence.

Committed PostgreSQL verification seeds two complete historical observations, then parses a changed two-row response with limit=1. The sync is STALE/TRUNCATED_RESULT, cached count remains two, and identities, currently_observed, hashes and last-seen timestamps remain unchanged. A truncated workplace response omitting the target leaves NOT_CHECKED and a null verification timestamp; a complete response subsequently records OBSERVED. Unit coverage also rejects truncated positive-prefix evidence. Configured result limits remain enforced.

Immediate consumers were checked: reconciliation already refuses truncated results before conclusive evidence; read queries and incoming-import responses preserve the flag; observation attachment adds returned observations without inferring absence; connection-health fetch establishes reachability rather than complete reference evidence. No unrelated consumer was changed.

### F05

Repository-pinned WSDLs establish SOAP 1.1 and `http://www.gtb.gov.tr//WebServices` response wrappers. The output is `BaseResponseMessageOf_...Cevap`, not a guessed operation-name Response wrapper. `HksOperation.responseWrapper` maps these local identities. The snapshot regression follows each of 24 portType operation outputs through its message/part QName and verifies the expected wrapper/namespace; existing pinned-byte hashes remain unchanged. Operations sharing an identical WSDL output shape cannot be distinguished beyond that shape; no stronger live correlation is claimed.

`HksSoapEnvelope.payload` requires the SOAP Envelope QName, one correctly namespaced Body and exactly one payload. Read parsing requires the requested operation's wrapper QName and a correctly namespaced, nonduplicate Sonuc. SOAP Fault identity is also namespace checked. The write-parser sibling shares root/body validation and retains its existing strict write-result identity/correlation and uncertain-delivery semantics.

Offline regressions cover non-SOAP root, unrelated SOAP/wrapper namespace, missing Body, unrelated wrapper, wrong-operation wrapper, extra payload, duplicate/wrong-namespace result, malformed XML, valid local positive cases, SOAP Fault handling and DOCTYPE/XXE rejection. Existing secure XML factory settings remain intact. No live provider fixtures or calls were used.

UNVERIFIED_PROVIDER_CONTRACT remains applicable to live response/pagination/correlation semantics and certification. UNVERIFIED_REGULATORY_CONTRACT remains unchanged. This local fix does not enable transport or certify HKS.

### F08

`UserDetailPage` and `UserAccessEditPage` reuse the shared RouteIdentityGuard. State is usable only when its load request still belongs to the current generation and its entity ID matches the current route. Route changes invalidate state immediately and clear dialogs/form data in the load effect. Mutations address the validated loaded ID; stale success/error/finally completions cannot replace data, notify, navigate or change busy state in a newer route. The A -> B -> A case also checks generation, not merely equal IDs.

`userRouteIdentity.test.cjs` bundles/mounts the real React pages and React Router in a hidden sandboxed Electron window, stubbing API/auth/notification boundaries only. Deferred promises control response order; HTTP(S) requests are blocked. Eight scenarios (nine Node test records including the enclosing test) prove late A after B, A -> B -> C, A -> B -> A, obsolete errors and activation completions, removed stale reset/access controls, B-only role/branch payload and valid B activation/reset/access mutations. Temporary runtime files/user data are created under desktop/out and removed.

Existing route/session/password tests pass. UserProfileEditPage already cancels obsolete loads and requires loaded-user/route agreement before submitting; no wrong-target sibling change was needed there. Desktop typecheck and production main/preload/renderer build pass; installer certification is not claimed.

## Verification commands and final counts

Commands were run from backend/desktop as appropriate, with local cache/Docker/hidden Electron permissions where needed:

```text
mvn -o "-Dtest=PasswordChangeLockTests,SecurityAuditHardeningTests,UserAccessHardeningTests,JwtSecurityVersionTests,OpeningUnitCostTests,ImportRowValidatorTests,HksSoapResponseParserTests,HksContractSnapshotTests,HksSoapGatewayCoverageTests,HksReferenceCacheWriterTests,HksWorkplaceVerificationServiceTests,HksIncompleteEvidenceTests,HksReadOnlySoapClientTests,HksPhase4WriteBoundaryTests" test
mvn -o "-Dtest=Wave1SecurityImportHksPostgresTests" test
mvn -o "-Dtest=HksContractSnapshotTests" test
node --test tests/userRouteIdentity.test.cjs
node --experimental-specifier-resolution=node --test --experimental-test-isolation=none tests/organizationRouteIdentity.test.ts tests/mega3SessionIntegrity.test.ts tests/mega5AuthSecurity.test.ts
npm.cmd run build
git diff --check
git diff --stat
git status --short
docker ps -a
```

Final counts use each test's latest result and do not double-count reruns: 78 backend unit/local tests across 14 selected classes (77 combined, followed by the five-test snapshot class adding one new case), five committed PostgreSQL scenarios, nine mounted desktop test records, and 11 existing desktop tests. Total 103 passed; zero final failures/errors/skips. Typecheck and production build passed separately.

Intermediate verification corrected interrupted-test syntax, an incorrect enum expectation, the profitability test's omitted controller-supplied costComplete filter, and a desktop source assertion for optional username access after the loaded-user guard became mandatory. These were test fixture/assertion corrections, not new product findings. Initial failing results are not claimed as passes.

## Historical impact and boundaries

Five finding-specific historical investigations may be needed, subject to later authorization; none was performed:

- F01: possible account active/securityVersion/role inconsistency after earlier concurrent security writes.
- F02: possible opening-inventory valuation and profitability distortion.
- F04: possible reference observation/verification inconsistency if HKS transport was enabled.
- F05: possible trusted evidence from structurally unrelated XML if HKS transport was enabled.
- F08: possible user-administration intent/target mismatch; recorded audit target may not reveal the intended target.

No live data scan, data repair or repair SQL. No external database/provider calls, real credentials or customer data. PostgreSQL 17.11 ran only in guardrail-owned disposable Testcontainers; test isolation guardrails were unchanged. V1-V59 and all deployment configuration, dependency manifests and broad release/certification documents are unchanged. No migration was needed. Docker final inventory is empty; temporary Electron directories were removed. Production changes: 15 files; test changes: 13 files; this narrow checkpoint: one file.

NEW_FINDING_DURING_WAVE1: 0. Unresolved Wave 1 findings: 0. Wave 2/3 were not started. No commit or push.

WAVE1_REMEDIATION = PASS

F01 = CLOSED

F02 = CLOSED

F04 = CLOSED

F05 = CLOSED

F08 = CLOSED

PRODUCTION_RELEASE_GATE = NOT_READY

The current Phase 6 release contract retains its independent live-data, provider, regulatory, restore, deployment, business-decision and final-smoke gates. This Wave 1 source/remediation checkpoint does not close those gates.
