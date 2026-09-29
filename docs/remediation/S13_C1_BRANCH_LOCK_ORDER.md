# S13-C1 — Branch Administration Lock Order

Finding: S13-C1  
Severity: Medium  
Status: remediated in current source

## Original lock graph

Both operations are independently reachable through ORG_ADMIN-authorized PATCH endpoints and execute in default `@Transactional` service transactions. `CompanyRepository.findByIdForUpdate` and `BranchRepository.findByIdForUpdate` use `PESSIMISTIC_WRITE`, so each first lock remains held while the second is requested.

Before remediation:

- T1 `BranchService.updateActive`: lock company C, then request branch B.
- T2 `BranchService.updateOperatingMode`: lock branch B, then request company C.
- T1 can wait for B while T2 waits for C, forming a database deadlock cycle.

## Canonical order

Organization hierarchy mutations now use parent before child:

`company -> branch`

Both `updateActive` and `updateOperatingMode` call the same `lockBranchInHierarchyOrder` helper. The helper performs a non-locking branch lookup only to identify the authoritative parent, acquires the company write lock, then acquires the branch write lock. After both locks are held, it verifies that the branch still belongs to the locked company and organization before allowing mutation.

This removes the original cycle because neither operation can hold B while waiting for C. Contending operations serialize on C and then acquire B in the same direction. Both locks, the mutation, persistence and audit remain within the existing service transaction; exception rollback behavior is unchanged.

Authorization and controller mappings were not changed. Active-state checks, deactivation dependency checks, operating-mode validation, organization IDs, branch audit IDs, actions and before/after audit metadata remain unchanged.

## Bounded dual-lock search

The organization module was checked for `findByIdForUpdate`, `getCompanyForUpdate`, branch locks, company locks and transaction helpers.

- `BranchService.updateActive` and `updateOperatingMode` were the only existing methods acquiring both company and branch rows.
- `BranchService.create` locks the company only before inserting a new branch.
- `CompanyService.updateActive` locks the company only and performs an unlocked active-branch existence query.
- Organization mutations do not acquire a company/branch lock pair.
- No other reverse company/branch acquisition path was found in the bounded organization-module search.

## Files changed

- `backend/src/main/java/com/halerp/backend/organization/application/BranchService.java`
- `backend/src/test/java/com/halerp/backend/organization/application/OrganizationStructureServiceTests.java`
- `backend/src/test/java/com/halerp/backend/organization/application/BranchLockOrderPostgresTests.java`
- `docs/remediation/S13_C1_BRANCH_LOCK_ORDER.md`

## Tests

Unit tests exercise the real `BranchService` methods with mocked repositories:

- `updateActive` calls company write lock before branch write lock;
- `updateOperatingMode` uses the same sequence;
- active and operating-mode mutations still produce the expected response and exact audit metadata;
- a changed company/organization relationship after locking is rejected before persistence or audit.

Executed:

`mvn -o -Dtest=OrganizationStructureServiceTests test`

Result: 7 tests, 0 failures, 0 errors. The first attempt stopped at test compilation because the new Mockito `InOrder` type import was missing; the import was added and two subsequent focused runs passed. The final run also compiled the added PostgreSQL regression test.

`BranchLockOrderPostgresTests` creates a disposable organization/company/branch and invokes both service mutations concurrently against the same rows. It is protected by the repository's test-database isolation guardrail and can only use the disposable PostgreSQL Testcontainer.

PostgreSQL concurrency status: **NOT RUN — Docker unavailable.** No alternate profile or external datasource was used.

## Migration and limitations

Migration added: none.

The real PostgreSQL concurrency regression still needs execution on a machine or CI worker with Docker and the pinned PostgreSQL test image available. No external database or provider call was performed during this remediation.

No other product finding was changed or marked resolved.
