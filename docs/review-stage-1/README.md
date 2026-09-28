# Stage 1 — Foundation, security and tenant boundaries

Source-only review of `develop`, commit `4c356e43d14e35093554b36e650d165703e24445`, on 2026-09-28. The authoritative scope and file identities came from [Stage 0 coverage](../review-stage-0/coverage-checklist.csv) and [review batches](../review-stage-0/review-batches.csv). Stage 0 was not regenerated or edited.

**207 production files were inspected: 129 backend and 78 desktop, totaling 9,613 source lines.** Five findings are confirmed from source: one Medium and four Low. No cross-tenant HTTP access, tenant-to-SUPER_ADMIN escalation, or missing mutation authorization was confirmed in the inspected foundation call paths. This is a bounded conclusion, not a project-wide security clearance.

No application code was changed. No tests, builds, application processes, migrations, database connections, external-service connections, commits, merges or pushes were performed. Financial, inventory, HKS and e-invoice implementations were not reviewed. References to them inside shared code were inspected only as foundation dependencies.

“Confirmed” means a concrete failure follows from the inspected source and a stated scenario; it does not mean the scenario was executed. Deployment behavior, concurrency outcomes and framework wiring remain unvalidated where stated.

## A. Files actually reviewed

[FILES_REVIEWED.md](FILES_REVIEWED.md) contains every inspected path, its Stage 0 batch, exact group counts and a checked entry. [reviewed-files.csv](reviewed-files.csv) records the same 207 files with source line counts and SHA-256 snapshots. [coverage-checklist.csv](coverage-checklist.csv) retains all 1,107 authoritative entries: 207 `SOURCE_INSPECTED_STAGE_1`, 900 `NOT_REVIEWED_STAGE_1`. No imported file or discovered path was automatically marked reviewed.

| Scope | Files | Coverage |
| --- | ---: | --- |
| Backend shared, including security/configuration/validation | 26 | B001–B006 complete |
| Backend auth | 10 | B007–B008 complete |
| Backend organization | 29 | B009–B012 complete |
| Backend user | 19 | B013–B016 complete |
| Backend subscription authorization and recovery paths | 31 | B022–B025 complete |
| Backend platform account/provisioning/organization/subscription boundary support | 14 | Individual files in B017–B021; these batches are only partial |
| Desktop API/auth/routes/navigation/shared/shortcuts/type support | 48 | B184–B202 and B204 complete |
| Desktop process-shared helpers | 3 | B215 complete |
| Desktop subscription | 5 | B216–B220 complete |
| Desktop users/profile/password | 12 | B227–B231 complete |
| Desktop organization definitions and platform boundary support | 10 | Individual files in B146–B149, B170, B172; these batches are only partial |

Mixed-purpose files such as `App.tsx`, `definitions/api.ts`, `platform/api.ts` and shared document helpers were read in full for this Stage's purpose. Their business-module imports, endpoint implementations and financial correctness are not covered by that reading. Styles, migrations, runtime resource values, Electron main/preload implementation, product catalogue implementation and the remaining platform administration pages remain outside this Stage. Secret/environment values were not read.

## B. Security architecture and end-to-end traces

The backend uses a stateless bearer JWT, Spring request authorization, enabled method authorization, and explicit access helpers. The desktop keeps the bearer token in memory and derives its user and branch choices from `/api/auth/me`. Sidebar visibility and page guards provide user guidance; backend filters, controller annotations and selected service guards enforce access.

| Flow | Desktop → controller/filter → service → repository | Conclusion |
| --- | --- | --- |
| 1. Login | `LoginPage` → `authApi.login` → `AuthController` → `AuthService.login`/`loginPlatform` → organization-code lookup then `findByOrganizationIdAndUsername`, or separate platform-user lookup | Organization code selects a server-resolved realm. A blank code selects platform authentication, with no tenant-user fallback. BCrypt, dummy password comparison for missing users, active-user/organization checks and generic invalid credentials are present. The controller supplies `getRemoteAddr()` to the limiter. |
| 2. Establish authentication/session | Login token → `AuthContext.establishSession` → `/auth/me`, then tenant subscription status → memory state; subsequent calls → `JwtAuthenticationFilter` → user repository | JWT account type, subject, username, organization, roles and security version are checked against current persisted user state. Login does not make the UI authenticated until user/subscription resolution succeeds. There is no refresh-token or server-session mechanism in these files. |
| 3. Resolve current user | `authApi.me` → `AuthController.me` → `AuthService.me` + `CurrentUser` → user and branch-access repositories | Trusted security principal identifies the user; no request user/org ID selects `/me`. Responses omit password hashes. Tenant branch choices filter inactive branches and companies; ORG_ADMIN receives all active branches in its own organization. |
| 4. Select organization | Login organization code → repository-resolved organization → JWT claim checked against user's organization | The inspected tenant UI has no in-session organization/company switch. Organization is fixed by login; changing it requires another login. Platform organization selection is administration through separate platform endpoints, not tenant impersonation. |
| 5. Select branch | `AppShell`/`ProfileMenu` → `AuthContext.selectBranch` → only IDs in `accessibleBranches`; server controller access predicates → `AccessControlService.branch`/`branchScope` → branch owner + user assignments | UI branch selection is a local filter, not a server credential. Server helpers independently check organization ownership and ORG_ADMIN/assignment access. The general helper deliberately does not check branch/company active state; mutation-specific enforcement outside this Stage remains to be verified. |
| 6. Authorize role | `navigation.roleAllowed`, page/shortcut guards → `SecurityConfig` request rules → `@PreAuthorize` → selected service guards | Tenant roles are an allowlist. User creation/access updates reject SUPER_ADMIN in both service and entity. Platform principals require PLATFORM account type and exactly SUPER_ADMIN; they are not a universal tenant-access bypass. |
| 7. Subscription/entitlement gate | `TenantApplicationRoute`, sidebar/shortcuts → `SubscriptionEnforcementFilter` after JWT authentication → organization-scoped access projection | Missing, expired, suspended or cancelled subscriptions block ordinary tenant `/api` calls. `/auth/me`, password change, status, overview and order recovery paths bypass this filter, but retain authentication/role/service checks. Status is visible to all tenant roles; commercial overview/orders require ORG_ADMIN or MANAGER. Platform principals bypass tenant entitlement enforcement. |
| 8. Controller authorization | Authenticated endpoint → method guards on organization/company/branch/user and platform/subscription controllers | Organization IDs and entity IDs in paths are checked, not accepted because the UI supplied them. Legacy organization creation is explicitly disabled with `@PreAuthorize("false")`. Company and branch mutations require ORG_ADMIN plus ownership predicates. User controller requires ORG_ADMIN. |
| 9. Service access validation | `UserService`, tenant/platform subscription services and platform organization/provisioning services → trusted `CurrentUser` + owner checks | User mutations repeat administrator checks and validate each assigned branch's organization. Subscription orders bind ownership to the current organization. Platform services explicitly require platform admin. Organization/company/branch services rely on controller preauthorization and lack independent tenant guards: see R1. |
| 10. Tenant-owned repository queries | Checked controller/service → organization-scoped queries, or global ID lookup followed by owner validation | Reviewed repositories contain both scoped and global queries. Global lookup is not itself an IDOR where the inspected caller establishes ownership. Global aggregate queries are used in guarded platform administration. Branch-access lookups by user ID rely on that user's trusted/scoped resolution. See repository details below. |

Key enforcement locations: [SecurityConfig.java](../../backend/src/main/java/com/halerp/backend/shared/security/SecurityConfig.java), lines 27–62; [JwtAuthenticationFilter.java](../../backend/src/main/java/com/halerp/backend/shared/security/JwtAuthenticationFilter.java), lines 57–100; [CurrentUser.java](../../backend/src/main/java/com/halerp/backend/shared/security/CurrentUser.java); [AccessControlService.java](../../backend/src/main/java/com/halerp/backend/shared/security/AccessControlService.java), lines 71–174; [SubscriptionEnforcementFilter.java](../../backend/src/main/java/com/halerp/backend/shared/security/SubscriptionEnforcementFilter.java), lines 28–75.

### Repository boundary assessment

| Reviewed repository | Scoped uses and global-query handling |
| --- | --- |
| `OrganizationRepository` | Login resolves organization code; tenant controller returns its current organization, not the service's global list. Global ID reads/locks require caller controls. Platform global enumeration is intentional. |
| `CompanyRepository` | Organization list methods receive IDs checked at the controller. Global company ID/lock methods are reached through company ownership guards. Services themselves do not repeat this check. |
| `BranchRepository` | Current-user branch enumeration is organization-scoped and active-filtered. Company/org lists are guarded. `findAllById` during access assignment is followed by existence, organization and active-state validation for every branch. Platform aggregate counts are global by design. |
| `AppUserRepository` | Login/list/count methods include organization. `/me` loads the authenticated subject. Detail global ID lookup is followed by owner check. Mutation global ID lookup locks before checking ownership; see R3. Platform count and organization-wide session invalidation are scoped to the guarded target organization. |
| `UserBranchAccessRepository` | Current-user queries use the trusted subject. User administration resolves own-organization users before querying assignments; bulk list assignment queries use IDs from the scoped user list. New assignments are validated by `UserService.loadBranches`. |
| `PlatformUserRepository` | Separate platform realm; global username/ID queries are appropriate for platform login/JWT revalidation. There is no organization field to trust. |
| `OrganizationSubscriptionRepository` | Tenant current/status queries use trusted organization ID. Global platform queries require platform service/controller guards. The filter's projection uses the principal organization. |
| `SubscriptionOrderRepository` | Tenant detail, mutation lock and receipt paths query order ID **and current organization**; platform detail/approval paths require platform actor before global lookup. |
| `SubscriptionEventRepository` | History is served through the platform-guarded subscription service; target organization is explicitly selected only by a platform administrator. |

No tenant organization ID is accepted from user creation/access payloads. Company/org IDs in definition routes are request inputs, but the inspected method predicates validate ownership before service execution. Subscription order payloads select a product, not a tenant. These conclusions do not certify repository consumers in later business modules.

## C. Confirmed defects

### C1 — Medium: in-flight requests can overwrite or terminate a later desktop session

- **Exact locations/methods:** [AuthContext.tsx](../../desktop/src/renderer/auth/AuthContext.tsx), `AuthProvider.refreshCurrentUser`, lines **111–120**, `refreshSubscription`, **92–95**, and `logout`, **35–44**; [client.ts](../../desktop/src/renderer/api/client.ts), `apiRequest`, **36, 61**, and `apiBlob`, **72–74**.
- **Concrete scenario:** Tenant user A begins a current-user refresh, then logs out while it is pending. User B logs in successfully. A's delayed successful `/auth/me` response then calls `setCurrentUser(A)` and selects A's branch although the global/React token belongs to B. This refresh subsequently requests subscription status with the current token B. The desktop now presents A's identity/roles/branch with B's credential and potentially B's entitlement. Alternatively, a delayed 401 for A's token triggers the global unauthorized handler and logs B out.
- **Evidence:** Logout clears values but does not invalidate pending operations. Refresh completions perform unconditional state setters; the provider remains mounted across logout/login. `sessionUser = currentUser ?? platformUser` and `authenticated` use that mutable state (lines 123, 132). The API client captures the token in the request header but checks the **current global token** when handling 401. No session-generation check or cancellation is present in these paths.
- **Impact/severity:** Incorrect identity/permission presentation and prior-user profile/branch information resurfacing on a shared desktop justify Medium. Backend token, tenant and role validation still apply; this is not a demonstrated backend privilege escalation or cross-tenant data API bypass. A stale response after logout alone does not restore authentication because the token remains null.
- **Smallest reasonable fix:** Introduce one monotonic session generation, invalidate it on logout/new login, and only apply login/refresh/error results when their captured generation still matches. Apply it to JSON and blob requests as well as provider setters; cancellation can supplement it. Clear both account-type branches on accepted refreshes.
- **Affected workflows:** Login, logout/relogin, current-user refresh after branch management, branch selection, UI role and entitlement gates, download error handling.

### C2 — Low: user list reports inactive branch assignments as accessible

- **Exact locations/methods:** [UserService.java](../../backend/src/main/java/com/halerp/backend/user/application/UserService.java), `findAll`, lines **80–86**, especially **86**; comparison `findById` at **94** and `visibleBranches` at **225–230**. [UsersListPage.tsx](../../desktop/src/renderer/features/users/UsersListPage.tsx), line **35** displays `user.accessibleBranches`.
- **Concrete scenario:** A SALES/RECEIVING/CASHIER/MANAGER user retains an assignment to a branch that is later deactivated. `GET /api/users` puts the inactive branch in `accessibleBranches`, while `GET /api/users/{id}` and `/api/auth/me` omit it from effective/visible access. An administrator sees inconsistent access information between the list and detail/session views.
- **Evidence:** The list's non-admin case passes `assigned` directly to `toResponse`. The detail helper explicitly filters `branch.isActive() && branch.getCompany().isActive()`. Historical assignments intentionally remain after deactivation.
- **Smallest reasonable fix:** Apply the same active-branch/company filtering to the list's non-admin effective collection; keep `assignedBranches` intact. Preserve the existing bulk queries rather than introducing a per-user query.
- **Affected workflows:** User-access administration and branch deactivation/access inspection. This finding concerns the response contract/UI, not proof that an inactive branch allows an operational mutation.

### C3 — Low: two security-sensitive mutation paths omit the audit event

- **Exact locations/methods:** [OrganizationService.java](../../backend/src/main/java/com/halerp/backend/organization/application/OrganizationService.java), `updateActive`, lines **52–55**, reached by [OrganizationController.java](../../backend/src/main/java/com/halerp/backend/organization/api/OrganizationController.java), **54–58**; [AuthService.java](../../backend/src/main/java/com/halerp/backend/auth/application/AuthService.java), platform branch of `changePassword`, **127–136**.
- **Concrete scenarios:** An authorized ORG_ADMIN directly calls `PATCH /api/organizations/{ownId}/active` with `false`; this disables organization authentication without recording the actor/transition in the application audit flow. Separately, a platform administrator changes its own password through `/api/auth/change-password`; the password/security-version change succeeds and returns before the audit call used for tenant accounts.
- **Evidence:** Organization service persists active state without any audit dependency/call. The corresponding platform organization service explicitly audits the same state transition at **82–84**. Platform password change returns at AuthService **136**, whereas the tenant path records `PASSWORD_CHANGE` at **146–147**. Entity lifecycle methods maintain timestamps, not actor/action audit records. No auditing aspect was found in the production-source search.
- **Basis/severity:** The repository rules require critical changes to be auditable. These changes control access to an entire tenant or the platform administrator credential. Missing actor/action history is Low here; the reviewed authorization and security-version checks still protect the mutations. No claim is made about independent infrastructure logs or database triggers.
- **Smallest reasonable fixes:** Record an organization ACTIVATE/DEACTIVATE event with prior/new state and trusted actor in the existing audit flow. Record platform password change through the existing platform audit mechanism before returning, without password/hash/token metadata. Confirm which target/organization convention platform-account audit events should use.
- **Affected workflows:** Organization access suspension and platform administrator password/session revocation.

### C4 — Low: login limiter's stated key limit is not a hard bound

- **Exact location/methods:** [LoginAttemptLimiter.java](../../backend/src/main/java/com/halerp/backend/auth/application/LoginAttemptLimiter.java), `MAX_TRACKED_KEYS`, line **28**; `recordFailure`, **43–47**; `evictIfCrowded`, **74–79**.
- **Concrete scenario:** Many distinct account/realm/address combinations fail within the retention window. Once the map reaches 10,000 keys, all entries can still be fresh, so eviction removes none. Each next failure inserts additional keys and scans the entire map again. The 30-failure address threshold limits a single address, but does not impose a global bound for many addresses.
- **Evidence:** The size threshold only decides whether to scan expired entries. `register` always follows that scan; there is no capacity/admission condition, capped eviction or global bucket. The source proves unbounded fresh-key growth, not a measured outage.
- **Smallest reasonable fix:** Use a concurrency-safe hard capacity/admission rule with a bounded aggregate fallback when capacity is exhausted, so both memory and cleanup work stay bounded without simply dropping all throttle protection. Preserve account/address throttling and safe error responses.
- **Affected workflow:** Public login failure handling and backend availability under diverse-source traffic. Actual load thresholds and deployment-level limits require later validation, so severity is Low rather than an asserted service-wide denial of service.

### C5 — Low: password guidance and client validation diverge from enforced policy

- **Exact locations/functions:** [validation.ts](../../desktop/src/renderer/shared/validation.ts), `passwordCommon` and `passwordViolation`, **146–162**, compared with [PasswordPolicy.java](../../backend/src/main/java/com/halerp/backend/shared/validation/PasswordPolicy.java), **12–24, 29–50**. [NewUserPage.tsx](../../desktop/src/renderer/features/users/NewUserPage.tsx), **29**, and [UserDetailPage.tsx](../../desktop/src/renderer/features/users/UserDetailPage.tsx), **35**, advertise 8–64 characters.
- **Concrete scenario/evidence:** The hypothetical value `test123456` passes the desktop's length/composition/common-set checks but is in the backend common set and is rejected. A 38-character value consisting of 36 `ğ` characters followed by `A1` passes the desktop checks but is 74 UTF-8 bytes and exceeds the backend's 72-byte BCrypt limit. The desktop also omits backend control-character/sequence checks. The UI copy advertises eight characters, while both actual validators require ten.
- **Smallest reasonable fix:** Align client policy checks and visible copy with the backend's minimum, byte limit, control/sequence rules and common set; describe the byte constraint accurately. Keep backend enforcement authoritative. Supply the normalized target username consistently where the username exclusion is intended.
- **Affected workflows:** Tenant user creation, password reset/change and platform organization-admin provisioning. This is feedback/consistency failure; the backend rejects the weak/oversized examples.

## D. High-confidence risks requiring later verification

These are not confirmed HTTP authorization defects and are not included in the confirmed severity count.

| ID | Source evidence | What remains to verify |
| --- | --- | --- |
| R1: Organization service boundaries depend on controller guards | `OrganizationService` lines 25–60, `CompanyService` and `BranchService` public ID-based reads/mutations have no `CurrentUser`/access predicate. Controllers do have ownership/role guards. `UserService` read methods also rely on controller role gating, while enforcing tenant scope. | Future internal callers can bypass controller policy if they call these services without equivalent validation. Verify caller contracts in later stages before classifying any reachable bypass. Minimal direction: validate tenant/role at public application boundaries, or explicitly isolate trusted internal operations. Do not blindly add a tenant guard to platform provisioning. |
| R2: Active-state and branch-scope semantics differ across layers | `AccessControlService.mayAccessBranch`, 168–171, checks organization/assignment but not active flags; `branchScope`, 157–163, includes inactive assignments. `/me` omits them. Empty scope and ORG_ADMIN scope use an organization UUID as a nonempty list sentinel at 155/165. | Historic reads may legitimately remain accessible. Verify each later consumer checks the scope booleans and scopes tenant queries; verify new operations validate branch/company active state. No failed consumer or cross-tenant query was established here. |
| R3: Foreign user IDs are locked before ownership rejection | `UserService.requireOwnOrganizationForUpdate`, 187–190, calls the global locking query in `AppUserRepository`, 19–21, then checks organization. | A foreign UUID cannot be modified through the inspected service, but may briefly contend on another tenant's row. Verify lock timeout/contention impact later. Small direction: query/lock by ID and trusted organization together. |
| R4: Security-version increments may race across password/access changes | `AppUser.securityVersion` is a plain field (35–36), increments in memory (59–72), with no entity `@Version`. `AuthService.changePassword`, 138–145, uses an unlocked read/save; administrator access/reset paths lock the organization/user. `PlatformUser` also lacks an optimistic version for concurrent password changes. | Two operations may read version N and both save N+1; one security change can then fail to invalidate a token issued between commits. Verify actual persistence update/concurrency behavior with coordinated transactions later. Consider one consistent user lock order or atomic increment/optimistic concurrency handling. No database race was executed. |
| R5: Branch assignment ownership is enforced at service creation, not in the assignment entity | `UserService.loadBranches`, 204–214, validates ownership; `UserBranchAccess` constructor, 25, only stores both entities. `/me` assignment traversal does not independently compare branch organization. | Verify later assignment writers and migration constraints before claiming a cross-tenant assignment can be created. Existing reviewed public writers validate ownership. Adding read-side owner filtering can provide defense in depth. |
| R6: Error/log safety depends on later exception producers | `GlobalExceptionHandler.handleUnexpected`, 407–420, returns a safe reference ID but logs the throwable at 414; many typed handlers return domain exception messages. Data-integrity diagnostics are deliberately sanitized at 394–404. | Inspect later integration/business exception producers for secret-bearing messages before asserting a leak. No password/hash/token leak was identified in these foundation responses. Maintain safe client errors and constrain secret-bearing exception logging if found. |

## E. Correct protections to preserve

- Every authenticated JWT request rechecks persisted user activity, organization activity, account type, role set, username and security version. User deactivation, access changes and password changes invalidate older tokens in normal sequential flows. Signed roles alone do not grant access.
- Platform and tenant users are separate entities/realms. `CurrentUser.isPlatformAdmin` requires both PLATFORM and the exact role; tenant entities/services reject SUPER_ADMIN. Platform authorization is repeated in the inspected platform services. Provisioning generates a tenant ORG_ADMIN rather than accepting arbitrary administrator roles.
- Authentication errors are generic; missing users still incur dummy BCrypt work. The limiter separates organization realms and account/address keys. Login storage remembers only selected organization/username metadata, not the password or JWT.
- User mutation services derive organization from the principal, validate every branch assignment, disallow self-deactivation/self-access changes, and serialize last-active-admin protection with an organization lock. Old inactive assignments can be retained without allowing new inactive assignments.
- Subscription enforcement runs on the backend for ordinary tenant API calls. Recovery exceptions do not make commercial order/detail/receipt endpoints public: controller/service roles and organization ownership remain required. Tenant status redacts commercial price terms for non-commercial roles.
- Subscription receipt download validates tenant order ownership before reading storage. Storage keys are generated, paths contained, file size/type/signature checked, and response DTOs do not expose raw storage paths.
- Branch/company ownership relationships are not mutable through the inspected update payloads. Branch state/operating-mode changes and user mutations use existing audit flows. Platform organization state changes invalidate tenant sessions and audit the transition.
- Explicit CORS origins reject wildcard/null origins; browser credentials are disabled. JWT key construction rejects short/placeholder secrets and nonpositive expiration. Stateless bearer authentication explains the disabled CSRF setting in these sources; no browser cookie session was found.
- Validation/unreadable-body/integrity errors avoid raw rejected rows or parser diagnostics; generic unexpected responses contain a reference ID. DTOs reviewed for current/user/platform identity omit password hashes.
- Desktop navigation and keyboard shortcuts check roles. The tenant route guard rejects platform accounts and unusable subscriptions; individual inspected administration pages add user-facing guards. These controls supplement backend enforcement.

## F. Desktop/backend authorization comparison

| UI/navigation → routes/pages | Backend controller policy | Service/repository check | Result |
| --- | --- | --- | --- |
| Login `/login` → `LoginPage` | Public POST tenant/platform login | Realm lookup, active checks, password/limiter | Aligned; blank organization code means platform realm. |
| Users sidebar ORG_ADMIN → `/app/users`, new/detail/access/profile pages | `UserController` ORG_ADMIN | Mutation ORG_ADMIN checks; trusted org; foreign target rejected; branch assignment ownership | Aligned authorization. Effective branch information differs between list/detail: C2. |
| Definitions company/branch tabs/cards ORG_ADMIN → company/branch pages with `AdminOnly` | Company/Branch controllers ORG_ADMIN plus owning organization/company/branch | Controller-owned boundary; service guard gap R1 | No confirmed bypass. Some page effects start their requests before the wrapper redirects a non-admin; backend rejects these requests. |
| Branch switch/profile menu → `selectBranch` | `/auth/me` authenticated; tenant branch data derived server-side | Owner/assignment checks for backend branch helpers | UI choices are guidance only. Active-state differences require R2 follow-up. |
| “Aboneliğim” all tenant roles → `/app/subscription` outside tenant operational guard | Status all tenant roles; overview/orders ORG_ADMIN or MANAGER | Trusted org, commercial role checks, tenant order ownership | Aligned; recovery remains available without usable subscription. Commercial information is gated/redacted server-side. |
| Profile security → `/app/profile/security` outside entitlement guard | `/auth/change-password` authenticated, no usable-subscription prerequisite | Current subject + existing password + security-version increment | Aligned recovery; platform audit omission is C3. UI logs out after successful change. |
| Platform sidebar SUPER_ADMIN → platform organization list/create/detail routes | `/api/platform/**` SUPER_ADMIN; inspected controllers repeat role guard | `isPlatformAdmin` guard before target organization access/provisioning | Inspected organization pages guard `platformUser` locally. No generic platform route wrapper exists in `App.tsx`; other platform page guards remain outside this review. This is not evidence of an API bypass. |
| Operational navigation and shortcuts hide when entitlement unusable | Subscription filter blocks ordinary tenant API calls | Subsequent module service validation not reviewed | Gate aligned at the shared layer; module-specific role/scope behavior deferred. |

Three confirmed presentation mismatches need attention without implying an authorization bypass:

1. [AppShell.tsx](../../desktop/src/renderer/routes/AppShell.tsx), **132**, uses `subscription?.usable ?? true` for QuickCreate. Missing subscription is treated as usable there while `TenantApplicationRoute` treats it as unusable (App **184**). The menu can display actions that route back to subscription or fail server entitlement checks. Use the same false fallback.
2. AppShell **134–135** mounts CalendarMenu and NotificationBell for every tenant current user, even when subscription is blocked. NotificationBell starts ordinary protected requests; the shared backend filter denies them. Gate these operational controls/polling consistently with usable entitlement, or expressly support a corresponding recovery capability. Their operational endpoint implementations were not reviewed.
3. Password text/validation diverges from backend policy (C5); branch access list/detail diverge (C2). Backend enforcement still decides access and password acceptance.

The route tree generally guards tenant account type and subscription, not each route's role. The inspected user/organization pages add role guards and the backend independently checks them. Role-specific behavior for financial/inventory/HKS/e-invoice route targets is not certified by reading `App.tsx`.

## G. Unresolved questions and limits

- Is tenant-admin self-deactivation of the entire organization through the legacy active endpoint intentional? It is authorized in source and therefore was not labelled privilege escalation or an availability vulnerability. Platform recovery exists, but its business policy needs an owner decision.
- What is the required server-side logout policy? Current logout discards the local token; a copied token remains usable until expiry or a security-version change. That is expected for this stateless design unless immediate server revocation is a requirement.
- Are inactive-branch historic reads intended? Which mutations must refuse inactive branches/companies? This requires later module-specific inspection, not a blanket denial in the shared helper.
- How should platform-account audit events be represented without a tenant target? Existing tenant password audit cannot simply be reused without confirming this contract.
- Is deployment behind a proxy and does servlet `getRemoteAddr()` identify individual clients? A shared proxy address could combine their limiter buckets. Forwarded-header trust, deployment ingress limits and multi-instance topology were not inspected. The limiter explicitly documents single-instance support.
- Are tokens/signing keys shared across environments? No issuer/audience validation is configured in the inspected JWT decoder. Without deployment/key-sharing evidence this is a configuration question, not a confirmed cross-environment replay defect.
- Are there existing database constraints/triggers supporting assignment ownership or audit? Migrations were not reviewed or executed in this Stage. No existing test suite was assessed or run, so proposed tests below may overlap tests already present.
- No live UI behavior, framework authorization wiring, token-expiry edge cases, lock behavior, concurrent writes or load thresholds were executed. Supporting catalogue/audit services were not fully reviewed; their behavior is not implicitly covered by callers.

## H. Suggested minimal fixes — not implemented

| Priority | Proposed bounded change | Preserve |
| --- | --- | --- |
| 1 | C1: session-generation ownership for provider setters and API response handlers; optional cancellation | Backend JWT revalidation; memory-only credential storage; fresh login after password change |
| 2 | C2: reuse effective active-branch/company filtering in user-list response | Historical assignments and current bulk queries |
| 3 | C3: audit tenant organization state transition and platform password change | Existing authorized flows; exclude password/hash/token data |
| 4 | C4: enforce bounded failure-state admission and cleanup with an aggregate throttle fallback | Current per-account/per-address protection; no new infrastructure dependency |
| 5 | C5: align client checks/copy with server policy; decide uniform username exclusion across create/reset/platform paths | Server-side policy remains authoritative |
| 6 | F: make null subscription fail closed in QuickCreate and gate operational topbar controls/polling | Subscription/password recovery access |

R1–R6 fixes should follow verification of the stated caller, historic-access, concurrency and deployment contracts. A broad rewrite or unconditional SUPER_ADMIN tenant bypass is not justified by this review.

## I. Regression tests to add or confirm in a later authorized task

No tests were created or run during Stage 1.

| Area | Meaningful future scenario/assertion |
| --- | --- |
| Desktop session race, C1 | Delay user A's `/me` and subscription response; logout/login B; release A's responses; B's identity/branch/entitlement must remain. Repeat with A's delayed JSON/blob 401; B must stay authenticated. Logout alone must not repopulate identity state. |
| Login realm isolation | Same username in two organizations and platform realm; organization code selects exactly one realm; blank code does not authenticate a tenant account; wrong realm/missing/inactive user/org returns equivalent safe credentials error. |
| JWT current-state validation | Expired/malformed/altered tokens; wrong account/org/role; inactive user/org; password/access version changes; PLATFORM+tenant claim and tenant SUPER_ADMIN must reject. Rejected responses must not disclose hash/claim internals. |
| User IDOR and role escalation | Tenant A ORG_ADMIN reads/mutates tenant B user UUID; rejected/no changes. Submit B's branch IDs or SUPER_ADMIN; reject atomically, including mixed own/foreign IDs. Test SALES calling mutation endpoints directly. |
| Last administrator and self rules | Concurrent remove/deactivate-last-admin attempts leave an active ORG_ADMIN; self-active/access changes and self-reset are rejected; self password flow requires old password. |
| Branch access and presentation, C2/R2 | Keep inactive assignment; user list/detail/me effective collections agree while assigned collection remains. Test foreign branch, inactive company/branch, no assignments and ORG_ADMIN scope. In later modules test sentinel/booleans and mutation active-state enforcement. |
| Subscription gate | Missing/expired/suspended/cancelled state blocks ordinary tenant read/mutation calls, including direct requests hidden in UI; password/status/recovery paths remain authenticated and correctly role-gated. Non-commercial users never receive commercial status fields or orders/receipts. Exact expiration boundary and valid start-period policy must agree. |
| Subscription order tenancy | Tenant A requests/cancels/reports/downloads B's order; reject without storage access or mutation. Platform actor can act on selected tenant order; tenant actor cannot use platform endpoints. |
| Audit, C3 | Authorized tenant organization transition and platform password change emit correct actor/action/state; no-op policy is explicit; no password/hash/token in metadata. |
| Limiter capacity, C4 | Many fresh distinct keys and concurrent failure registrations cannot exceed the hard bound; cleanup stays bounded; saturation retains aggregate throttling. Test account/address thresholds, cooldown, success reset and safe Retry-After response. |
| Password consistency, C5 | Shared policy cases: 8/9/10 characters, common values, Unicode UTF-8 limits, controls, sequences and normalized username inclusion. UI copy agrees with the enforced minimum; backend remains safe if client checks are bypassed. |
| Revocation concurrency, R4 | Coordinate self-password change with admin reset/access change, then issue a token between commits; every subsequent security mutation invalidates preceding tokens and cannot overwrite another actor's security change. Cover platform concurrent password changes. Requires later authorized persistence/concurrency validation. |
| UI/backend parity | Compare direct route and direct API calls for each reviewed role/account/subscription state. Missing subscription must hide QuickCreate and stop operational topbar polling while allowing subscription/password recovery. |
| Safe errors | Invalid payload, enum, UUID, duplicate row, denied access and unexpected failure return correct statuses with no rejected password, raw SQL row, stack trace or secret-bearing message. Later inspect secret-bearing exception producers before extending assertions. |

## Work record and stopping point

Changed files: only the six new documentation/review-record files in `docs/review-stage-1/`: this report, `FILES_REVIEWED.md`, two CSVs, `read_sources.py`, and `generate_record.py`. The Python utilities read source/checklist files and format documentation; they do not import or run application code. No migrations were added. No architectural change was made; the proposed fixes are recommendations only.

Commands executed were read-only `git` branch/status/revision/diff checks, `rg` file/text searches, source/document reads through `type` and `python docs\review-stage-1\read_sources.py <batch-or-file>`, and `python docs\review-stage-1\generate_record.py` to write the separate review ledger. Initial PowerShell execution was blocked by OS policy, so local commands used `cmd.exe`; early reader/quoting/CSV-column errors were corrected only in documentation tooling. Documentation patches and final ledger/link integrity checks also ran. No Maven/npm command or prohibited runtime/network operation was used.

Stage 1 is complete at the source-inspection level. The concerns and unvalidated outcomes above remain open. **Stop here; await approval before any subsequent Stage or implementation.**
