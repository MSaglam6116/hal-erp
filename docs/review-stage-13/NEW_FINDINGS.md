# New confirmed findings

Two genuinely new roots were established from bounded current-source checks required by Stage 13. Neither is a production delta; both existed in unchanged context and were absent from the Stage 12 finding/risk/question registers.

## S13-C1 — Medium: branch activation and operating-mode updates acquire company/branch locks in opposite order

- **Exact source:** backend/src/main/java/com/halerp/backend/organization/api/BranchController.java, independently reachable PATCH endpoints lines 60-71; backend/src/main/java/com/halerp/backend/organization/application/BranchService.java, updateActive lines 106-124 and updateOperatingMode lines 127-146; backend/src/main/java/com/halerp/backend/organization/application/CompanyService.java, getCompanyForUpdate lines 89-91; backend/src/main/java/com/halerp/backend/organization/persistence/BranchRepository.java, findByIdForUpdate lines 36-38; backend/src/main/java/com/halerp/backend/organization/persistence/CompanyRepository.java, findByIdForUpdate lines 18-20
- **Root cause:** Both BranchService methods are @Transactional. updateActive obtains the parent company PESSIMISTIC_WRITE lock and then the branch PESSIMISTIC_WRITE lock; updateOperatingMode obtains those same rows in branch-then-company order. The first locks remain transaction-held while the second locks are requested.
- **Concrete scenario:** For branch B under company C, T1 updateActive locks C; T2 updateOperatingMode locks B; T1 waits for B; T2 waits for C. The database must abort a deadlock victim, so one valid admin operation fails.
- **Consequence:** Reachable administrative concurrency failure. Transaction rollback prevents a supported claim of partial data corruption.
- **Smallest safe correction:** Use one company-then-branch acquisition order in both paths and revalidate the branch-company relationship after locks are held.
- **Deduplication:** No matching root in final-findings.csv, final-risks.csv, or final-questions.csv; S7-R3 concerns settlement-header ordering, not organization locks.

## S13-C2 — Medium: organization detail routes retain and mutate stale company/branch identity

- **Exact source:** desktop/src/renderer/features/definitions/OrganizationStructurePages.tsx, CompanyDetailPage line 24, BranchDetailPage line 30, and BranchOperatingModePanel lines 32-36; desktop/src/renderer/App.tsx route definitions lines 139 and 142
- **Root cause:** The unkeyed route components do not clear entity/company/dialog state or reject obsolete requests when route IDs change. Company activation uses retained row.id; branch activation uses retained row.id; operating-mode save uses the retained branch prop's id. None proves correspondence to the current route parameter.
- **Concrete scenario:** A is displayed and loading; navigation changes the parameter to B. A completes late (or its confirmation remains open), leaving A displayed under B's URL. Toggle or operating-mode save then mutates A. The backend correctly authorizes A, so the wrong-entity action can succeed.
- **Consequence:** Wrong-company/branch mutation for entities the admin may legitimately access; no cross-tenant bypass is claimed.
- **Smallest safe correction:** Clear row/company/dialog state on route change, ignore stale responses with a request generation/abort guard, key/reset the mode panel by branch ID, and require loaded ID equals route ID before mutation.
- **Deduplication:** No organization-detail root appears in the Stage 12 registers. It shares a route-state pattern with other findings but is a separate code site and mutation target.
