# Independent ZIP F01–F04 remediation evidence

## Scope and baseline

Campaign: `INDEPENDENT ZIP AUDIT / F01–F04 CONSOLIDATED REMEDIATION`.

`CURRENT_HEAD = 070a2799550d79f83c5dd02f1b000236b08d68aa`.
The initial branch was `develop`, `git status --short` was empty, `git diff --check`
passed, and `docker ps -a` showed no containers. HEAD was not changed. Work resumed
after the interruption without reverting or discarding any edits.

All four root families were `CONFIRMED_CURRENT_HEAD` before their production fixes.
The ZIP report was treated as a hypothesis; existing source, mounted React behavior,
and committed disposable PostgreSQL behavior supplied the evidence below.

Only the four roots and their immediate siblings were examined. No migration,
provider adapter, deployment topology, certification state, or broad release gate
was changed. No commit or push was performed.

## ZIP-F01 — desktop route identity

Severity: MEDIUM. Final status: CLOSED.

### Current-head confirmation and root

`PartyDetailPage`, `EditPartyPage`, `ProductDetailPage`, `EditProductPage`,
`GoodsReceiptDetailPage`, and `EditGoodsReceiptPage` loaded route entities without
the existing `RouteIdentityGuard`. React Router reused the component when its
parameter changed. A late request could replace the current detail/form, while
active mutations used the new route ID with old state, or receipt mutations used
the old loaded ID under the new route. Completion handlers could navigate away
from a newer route. Product option and media state had the same ownership gap.
Both Customer and Producer variants of the Party pages were affected.

Before production changes, the isolated Electron harness mounted the real pages
and controlled request completion with deferred promises. The original 43
scenarios produced 42 failing scenario assertions and one passing scenario;
Node also counted the failed parent test, giving 44 tests / 43 failures. Failures
included obsolete detail/form display, A→B→A first-generation acceptance,
retained dialogs, and obsolete save navigation. These were expected defect
reproductions, not accepted final verification results.

### Production fix

Reuse `RouteIdentityGuard` and `RouteRequest`; no second ownership framework.
Route keys include the entity and relevant organization/branch/unit dimensions.
Route changes invalidate ownership; effects clear entity, form eligibility,
options, media choices, errors, dialogs, and busy state as appropriate. The
accepted load retains its owner token. Mutations require the loaded ID to equal
the route ID and the owner to remain current. Obsolete success/error/finally work
cannot replace current UI state or navigate. Product save checks ownership again
before continuing to media operations. Receipt edit passes an ownership callback
to the real `GoodsReceiptForm`, including its save/dirty/navigation boundary.

The nested `CustomerRiskPanel` is route-keyed and checks its parent's owner both
before mutation and after completion, preventing an obsolete callback from
replacing the newer customer.

### Confirmed siblings

- `LotDetailPage`: unguarded late lot/detail responses and obsolete navigation.
- `InventoryProductDetailPage`: unguarded product/lot result batches under a
  newer product, branch or unit context.
- `CustomerRiskPanel`: obsolete risk mutation completion updated the parent
  customer through a captured callback.
- `CloneCommercialRulePage`: unguarded source load populated the current clone
  form; save used the new source route with old source-derived fields.

The clone sibling was independently reproduced with four additional mounted
tests before its fix: stale source/payload acceptance and retained clone form.
Its fix uses the same existing guard. Creation returns a new clone ID, so its
completion checks source ownership rather than equating the new ID to the source.

### Runtime and regression evidence

`zipRouteIdentity.test.cjs` + `zipRouteIdentity.scenarios.tsx`: **53 scenarios
passed** (54 Node tests including the parent), failures/errors/skips 0.

- A→B, A→B→C and A→B→A pass for Customer/Producer detail/edit, Product detail/edit,
  Receipt detail/edit, both inventory siblings, and rule clone.
- Late A cannot replace current detail or populate the current form/payload.
- Current active mutations derive their requested state from the current entity.
- Stale product upload/remove choices and option responses cannot carry to B/C.
- Current B product save, removal and upload work.
- Receipt complete, cancel and reverse dialogs disappear on route change;
  current B actions target B. Current receipt edit submits B's fields.
- Obsolete mutation completion cannot change the newer UI/navigation or continue
  product media work; current risk mutation targets B.
- Current mutations continue to work; navigation remains available during loads.

The harness mounts real React/Router/pages and the real receipt form. API/auth
boundaries and unrelated selector/editor/note/movement children are substituted;
all HTTP requests are blocked in the Electron session. Synchronization uses
deferred promises and React `act`, with no timing sleeps.

Existing mounted regressions: Users 8 and Reports 35 scenarios passed. The report
tests also used synthetic backend DATE output and produced a real mounted PDF.
Existing shared guard/organization/receiving/inventory/navigation contracts:
44 tests passed. Desktop typecheck and production build passed.

### Historical consideration and uncertainty

Prior desktop requests could have mutated a legally accessible but unintended
entity. This campaign did not scan or repair historical data. An investigation
could compare operator reports with audit entity IDs and document histories;
the original route intent cannot necessarily be reconstructed.
Mounted coverage uses synthetic API responses; customer-specific installations
and provider behavior are not certified by these tests.

## ZIP-F02 — master-data concurrency

Severity: MEDIUM. Final status: CLOSED.

### Current-head confirmation and root

The unlocked writers were `CustomerService.updateActive`,
`ProducerService.updateActive`, `ProductService.updateActive`,
`ProductMediaService.replace`, and `ProductMediaService.remove`. Detail updates
already used `findByIdForUpdate`. Customer, Producer and Product have neither
`@Version` nor `@DynamicUpdate`; those annotations remain unchanged. These writers
use `saveAndFlush`. Media writes Product filename/content-type/size/timestamp
metadata, so it belongs to the same aggregate-row contract.

The corrected pre-fix race harness used separate Spring transactions and
connections, held the detail writer before commit, and intercepted the old
unlocked lookup with a real `EntityManager.find` followed by a latch. It showed
`pessimisticWait=false` and authoritative committed names reverting to
`Old customer`, `Old producer`, and `Old product`. Media/detail also reverted
`New product` to `Old product`. Concurrent media races left extra files.
This establishes stale managed-snapshot overwrite at Hibernate flush, rather
than relying only on assumptions about generated SQL.

### Production fix and lock order

All five writers now acquire the aggregate's existing pessimistic write lock
before loading mutable state. Customer/Producer active paths explicitly verify
organization ownership after the locked lookup. Media read remains read-only.
No version column, dynamic-update workaround, table lock or new isolation level
was added.

| Path | Before | After |
| --- | --- | --- |
| Customer/Producer detail | aggregate row lock | unchanged |
| Customer/Producer active | unlocked aggregate read → flush | aggregate row lock → mutation → audit |
| Product detail | Product row lock → catalog resolution | unchanged |
| Product active | unlocked Product read → flush | Product row lock → mutation → audit |
| Product replace/remove | unlocked Product read → file/metadata work | Product row lock → file/metadata work |
| Official-catalog configure, existing product | Organization lock → unlocked Product load → delegated mutation | Organization lock → locked Product load → delegated mutation |

Direct master-data mutations introduce no organization/company/branch parent
lock. Official-catalog configuration retains its existing Organization→Product
order. Each affected request locks one master-data aggregate row; no multiple-row
ordering or global synchronization was introduced.

### Confirmed sibling: official-catalog activation

`OfficialCatalogService.configure` loaded an existing Product by official variant
before delegating to `ProductService.updateActive`. Locking only in the delegated
method does not refresh the already-managed stale entity. A new committed race
independently reproduced `New product` → `Old product` even after the primary
active writer had been fixed. Configuration now uses
`findByOrganizationIdAndOfficialVariantIdForUpdate` on its initial lookup.
The existing read lookup remains available to read-only callers.

Import matching only reads existing aggregates or creates through the regular
services. Official materialization inserts missing products and does not update
existing Product rows. They required no change.

### Committed runtime evidence

`ZipMasterDataPostgresTests`: **16 tests passed**, including seven committed races.
The real Spring ProductMediaService bean uses a test-owned directory under
`backend/target`. The fixed mutation paths use the real repositories; the old
unlocked snapshot hooks are not reached. `pg_blocking_pids` confirms blocking on
the first connection. Final verification showed different backend PIDs 63/64
and `pessimisticWait=true` for all seven races. No ambient test transaction,
arbitrary sleep, managed-state-only assertion or deadlock was used/observed.

| Race | Authoritative result after both commits |
| --- | --- |
| Customer active/detail | name `New customer`, city `New city`, active false; one actual deactivation event |
| Producer active/detail | name `New producer`, city `New city`, active false; one actual deactivation event |
| Product active/detail | name `New product`, active false |
| Product replace/detail | name `New product`; DB-owned image bytes match replacement; only the current file exists |
| Product replace/replace | second replacement owns the DB filename and matching bytes; no superseded/orphan file |
| Product replace/remove | image metadata null; tenant media directory has no file |
| Official activation/detail | name `New product`, active false; initial lookup waits for the Product row |

Replacement creates a unique file within the transaction. The existing completion
callback deletes the superseded file on commit or the newly created file on
rollback; remove deletes only after commit. Row serialization ensures these
callbacks cannot delete another transaction's current ownership. Rollback tests
preserve the old DB/file state for replace and remove. Cross-tenant mutations fail
without an audit or tenant-directory creation.

Focused Product API authorization tests (3) and Product catalog PostgreSQL tests
(2) also pass. Endpoint signatures, DTOs, status contracts and authorization
annotations were not changed.

### Historical consideration and uncertainty

Concurrent historical master-data changes may have lost newer values. This
campaign does not scan live data or restore values. Existing audit detail field
names, operator evidence and authorized offline snapshots could guide a later
investigation; overwritten values are not necessarily recoverable.
Filesystem tests cover normal I/O and transaction failures. Existing best-effort
file deletion and machine/disk/process-crash behavior were not redesigned or
certified. Deployment/storage resilience remains outside this closure.

## ZIP-F03 — Customer/Producer active-state audit

Severity: MEDIUM because active state controls operational availability.
Final status: CLOSED.

Both `updateActive` methods previously persisted state without `AuditService.record`.
The existing Product convention is one event per actual transition and no event
or save for a no-op. After the F02 lock, Customer and Producer now follow it.

Committed PostgreSQL tests verify Customer ACTIVATE, Customer DEACTIVATE,
Producer ACTIVATE and Producer DEACTIVATE, both no-op paths, and combined rollback.
The four event tests assert exact entity type, entity ID, organization ID, actor
user ID, ACTIVATE/DEACTIVATE, timestamp, and exactly the allowed `fromActive` /
`toActive` metadata keys. The two active/detail races also verify the committed
transition audit alongside the preserved details. No unrelated active event is
created. `AuditService` retains its existing MANDATORY transaction propagation.
After flushing both events inside a transaction and rolling it back, neither
business state change nor event survives.

Seven dedicated audit/rollback tests and two combined race tests pass within the
16-test committed class; `AuditServiceTests` adds nine focused passing tests.
No separate audit system or audit schema change was introduced.

Fixture corrections: activation fixtures set initial inactive state directly in
the synthetic DB, rather than deleting append-only audit records. The rollback
test flushes pending audit inserts before its in-transaction JDBC assertion.
The mounted API fixture also retains a valid risk DTO during active responses.
These test-development corrections were not production defects.

Historical activation events were absent and cannot necessarily be reconstructed.
No invented/backfilled audit event or historical repair SQL was written. Actor
and timestamp for missing events must not be guessed.

## ZIP-F04 — explicit customer-risk business date

Severity: MEDIUM. Final status: CLOSED.

### Current-head confirmation, root and fix

`CustomerRiskService` used `LocalDate.now(Europe/Istanbul)`, while
`AdvancedReportService.risk` used PostgreSQL `current_date` and notification
content/count SQL used `CURRENT_DATE`. Sale create/update/complete delegate to
CustomerRiskService; Customer responses obtain the same risk projection.
The same-root validity search found these application/report/notification
evaluators. No deployment session timezone was assumed or inspected live.

`CustomerRiskBusinessDate` is a narrow shared component for this domain. It
receives the existing injectable UTC `Clock` bean and applies explicit
`ZoneId.of("Europe/Istanbul")`. Risk update/projection/enforcement, reports and
notifications all obtain their business date through it. Bulk risk projection
captures the date once per batch. Sale-date-specific blocking remains in place
alongside current-business-date blocking.

Risk SQL compares indexed `valid_from` / `valid_to` columns directly to
`CAST(:businessDate AS date)`; it does not convert the columns. The report binds
the authoritative date once for rows/count/summary, overriding caller map values.
The notification service passes it into both repository queries. Three source
SQL occurrences in report risk logic and four in notification content/count were
replaced; **zero same-root CURRENT_DATE occurrences remain**. Notification
`CURRENT_TIMESTAMP` reminder scheduling (two occurrences) is retained. No global
JVM/DB timezone, persisted DATE type, report normalization or generic timestamp
handling was changed.

### Deterministic PostgreSQL evidence

`ZipRiskBusinessDatePostgresTests`: **6 passing test cases** and eight cross-surface
evaluations. Fixtures commit outside any ambient test transaction. PostgreSQL
17 sessions are explicitly UTC. The application Clock is fixed, while the JVM
default-zone matrix covers Europe/Istanbul and UTC.

| Fixed instant / validity | Istanbul business date | Risk/Customer | Sale enforcement | Report | Notification |
| --- | --- | --- | --- | --- | --- |
| `2026-10-03T20:30Z` (23:30), validFrom Oct 4 | Oct 3 | NORMAL | allowed | NORMAL | absent |
| `2026-10-03T21:30Z` (00:30), validFrom Oct 4 | Oct 4 | BLOCKED | rejected | BLOCKED | included |
| 00:30, validTo Oct 4 | Oct 4 | BLOCKED, not expired | rejected | BLOCKED, not expired | included |
| 00:30, validTo Oct 3 | Oct 4 | NORMAL, expired | allowed for current date | NORMAL, expired | absent |
| 00:30, no validTo | Oct 4 | BLOCKED | rejected | BLOCKED | included |
| 00:30, validFrom Oct 5 | Oct 4 | NORMAL | allowed for current date | NORMAL | absent |

Both midnight rows are verified in each JVM-default-zone setting, with identical
results. The tests exercise real sale draft creation and prove a previously
created draft cannot complete after the block becomes effective. Notification
pagination/count and report summary agree with row inclusion. ValidTo is inclusive.

The former calendar conflict is demonstrated on PostgreSQL using that same fixed
instant: UTC calendar Oct 3 versus Istanbul calendar Oct 4. The server wall clock
was not changed to emulate historical CURRENT_DATE; closure additionally relies
on the real fixed-clock service/report/repository runtime tests above.

RR19-N01 regression: `ReportBusinessDatePostgresTests` (7), `ReportRowValuesTests`
(2), and the mounted report suite (35) pass. Sale DATE membership and JSON/CSV
display remain unchanged across five date boundaries; real TIMESTAMP instants
retain their time. Receipt, financial, risk and profitability DATE siblings pass.

Historical impact can include temporary report/notification disagreement near
Istanbul midnight. No historical risk profile corruption was demonstrated, and
no backfill or live-data scan was performed. Actual deployed timezone settings,
provider certification and production readiness remain unverified.

## Immediate sibling inventory

| Root | Sibling inspected | Confirmed | Fixed | Notes |
| --- | --- | --- | --- | --- |
| F01 | CustomerRiskPanel | yes | yes | parent owner before/after mutation; route-keyed panel |
| F01 | LotDetailPage | yes | yes | stale detail/navigation rejection |
| F01 | InventoryProductDetailPage | yes | yes | product/branch/unit batch ownership |
| F01 | CloneCommercialRulePage | yes | yes | four independent mounted reproductions/regressions |
| F01 | Users, Reports, Organization, Sales, Settlements, Treasury, Accounts, HKS, consignment and stock operation guard patterns | no additional missing guard changed | n/a | comparison/reference and focused existing regression coverage |
| F02 | OfficialCatalogService.configure | yes | yes | first Product lookup now locked; committed stale-flush reproduction |
| F02 | Import matching / official materialization | no existing-row mutation bypass found | n/a | reads or insert-only paths |
| F03 | Other Customer/Producer active writers | no additional writer found | n/a | active setters confined to the remediated services |
| F04 | Notification count; report count/summary; Customer projection; Sale create/update/complete | yes, same evaluators | yes | shared business date reaches every existing decision surface |

Sibling manifestation totals count distinct additional affected components: four
F01 components and one F02 component, **5**. F04 query sub-surfaces are included in
their primary finding, not double-counted. No unrelated new finding was confirmed.

## Commands and accepted verification totals

PowerShell focused Maven properties are quoted. The interrupted unquoted
comma-separated command produced a ParserError and ran no selected tests.
No unrestricted `mvn test` was run.

Accepted backend verification groups, from `backend`:

```powershell
mvn -o "-Dtest=MasterDataCorrectionServiceTests,PartyCreateAuditTests,ProductMediaServiceTests,CustomerRiskServiceTests,AdvancedReportServiceTests,OperationalNotificationServiceAuthorizationTests,AuditServiceTests,ReportRowValuesTests" test
mvn -o "-Dtest=ZipMasterDataPostgresTests,ZipRiskBusinessDatePostgresTests,OperationalNotificationPostgresTests,AdvancedReportPostgresTests,AdvancedReportPostgresResultTests,ReportBusinessDatePostgresTests" test
mvn -o "-Dtest=ZipMasterDataPostgresTests,ProductCatalogAuthorizationTests,ProductCatalogPostgresTests" test
```

These passed 32 + 34 + 21 = **87 test executions**, representing **72 distinct
tests**. The last group supersedes the earlier 15-test master-data run with its
final 16-test class. There are **37 distinct PostgreSQL runtime test cases** (52
passing executions across those accepted groups), including seven committed
F02 races. The final selected Surefire XML files show 72 tests, all passing,
failures/errors/skips 0. Pre-fix and intermediate diagnostic failures are excluded
from accepted final-verification totals and described above.

Desktop verification, from `desktop`:

```powershell
node --test tests/zipRouteIdentity.test.cjs
node --test tests/userRouteIdentity.test.cjs tests/reportResponseOwnership.test.cjs
node --experimental-specifier-resolution=node --test --experimental-test-isolation=none tests/organizationRouteIdentity.test.ts tests/mega3CommercialIntegrity.test.ts tests/mega3OperationalIntegrity.test.ts tests/mega4RecoveryUx.test.ts tests/mega5InventorySettlement.test.ts tests/rendererNavigation.test.ts
npm.cmd run typecheck
npm.cmd run build
```

53 new + 8 existing User + 35 existing Report = **96 passing mounted scenarios**.
There are also 44 passing shared/contract/navigation tests. Node reports 143 tests
including three mounted-suite parent tests. Typecheck and production renderer
build passed. The normal build script also compiles main/preload, but neither was
modified and installer certification was not repeated.

Baseline/final repository commands: `git status --short`, `git branch --show-current`,
`git rev-parse HEAD`, `git log -10 --oneline`, `git diff --check`, `git diff --stat`,
`docker ps -a`; targeted `rg`, file reads and diffs supplied source evidence.
Pre-fix focused race/clone runs intentionally reproduced defects. Sandbox-blocked
Maven/Electron/Docker operations were rerun with the normal approval mechanism;
test network boundaries and disposable DB isolation remained in force.

## Changed files

Production backend (11):

- `customer/application/CustomerService.java`
- `customer/application/CustomerRiskService.java`
- `customer/application/CustomerRiskBusinessDate.java` (new)
- `producer/application/ProducerService.java`
- `product/application/ProductService.java`
- `product/application/ProductMediaService.java`
- `product/application/OfficialCatalogService.java`
- `product/persistence/ProductRepository.java`
- `report/application/AdvancedReportService.java`
- `operational/application/OperationalNotificationService.java`
- `operational/persistence/OperationalNotificationRepository.java`

Paths above are relative to `backend/src/main/java/com/halerp/backend`.

Production desktop (9), relative to `desktop/src/renderer/features`:

- `definitions/PartyPages.tsx`
- `definitions/ProductPages.tsx`
- `definitions/CustomerRiskPanel.tsx`
- `definitions/CommercialRulePages.tsx` (clone only)
- `receiving/GoodsReceiptDetailPage.tsx`
- `receiving/EditGoodsReceiptPage.tsx`
- `receiving/components/GoodsReceiptForm.tsx`
- `inventory/LotDetailPage.tsx`
- `inventory/InventoryProductDetailPage.tsx`

Backend tests (7), relative to `backend/src/test/java/com/halerp/backend`:

- `masterdata/ZipMasterDataPostgresTests.java` (new)
- `customer/application/ZipRiskBusinessDatePostgresTests.java` (new)
- `customer/application/CustomerRiskServiceTests.java`
- `product/application/ProductMediaServiceTests.java`
- `report/application/AdvancedReportServiceTests.java`
- `operational/application/OperationalNotificationServiceAuthorizationTests.java`
- `operational/application/OperationalNotificationPostgresTests.java`

Desktop tests (2): `desktop/tests/zipRouteIdentity.test.cjs` and
`desktop/tests/zipRouteIdentity.scenarios.tsx` (both new).
Documentation (1): this file. Total changed/new files: **30**. Migration files: **0**.

## Final safety and classification

All test database connections were supplied by the existing fail-closed test
bootstrap using disposable `postgres:17-alpine` (runtime PostgreSQL 17.11).
External DB calls **0**, provider calls **0**, live-data accesses **0**.
All 59 migration sources and provider adapters are unchanged. Test-created media
directories and mounted helper/runtime directories were removed. Final Docker
listing is empty. No broad readiness document or deployment setting was edited.
`git diff --check` passes; Git's LF/CRLF notices are informational.

| Total | Value |
| --- | --- |
| Production backend files | 11 |
| Production desktop files | 9 |
| Backend test files | 7 |
| Desktop test files | 2 |
| Documentation files | 1 |
| Migration files | 0 |
| Accepted backend test executions / passed | 87 / 87 (72 distinct) |
| Distinct PostgreSQL runtime scenarios | 37 (7 committed races) |
| Mounted desktop scenarios / passed | 96 / 96 (53 new) |
| Final failures / errors / skipped | 0 / 0 / 0 |
| External DB / provider / live-data accesses | 0 / 0 / 0 |
| Additional sibling manifestations fixed | 5 |
| New unrelated findings | 0 |
| Unresolved ZIP findings | 0 |

`ZIP_F01_F04_REMEDIATION = PASS`

`ZIP-F01 = CLOSED`, `ZIP-F02 = CLOSED`, `ZIP-F03 = CLOSED`, `ZIP-F04 = CLOSED`.

`INDEPENDENT_ZIP_CONFIRMED_DEFECTS_REMAINING = 0` within this authorized campaign.

`PRODUCTION_RELEASE_GATE = NOT_READY`.

These closures do not certify providers, regulations, deployments, storage crash
recovery, historical data integrity, or production operation. Verified changes
remain uncommitted in the working tree for review.
