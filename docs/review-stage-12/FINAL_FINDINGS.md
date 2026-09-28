# Final confirmed finding ledger

**69 unique confirmed roots: Critical 0 / High 1 / Medium 33 / Low 35.** All remain open; original severities are unchanged. Stage 1 and 2 reused C IDs, so stage-qualified keys identify rows without renaming original IDs. Follow-up evidence is linked in [ROOT_CAUSE_MAP.md](ROOT_CAUSE_MAP.md).

Every heading below reproduces its original finding record, including exact sites, evidence, scenario and correction. Editorial synthesis/schema/data/batch fields precede that record. Application links are historical snapshot evidence, not new Stage 12 coverage. Machine-readable equivalent: [final-findings.csv](final-findings.csv).

## Stage 1

### C1 — Medium: in-flight requests can overwrite or terminate a later desktop session

Original evidence: [Stage 1:68](../review-stage-1/README.md#L68). **Root:** Pending identity, subscription and unauthorized results are applied without a captured session generation/token identity.

**Consequence:** A previous login can replace the displayed identity or terminate a newer login; backend token checks still apply.

**Minimal correction:** Invalidate a monotonic generation on authentication changes; guard all setters and JSON/blob unauthorized handlers.

Modules: auth;desktop shared API. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B04**.

- **Exact locations/methods:** [AuthContext.tsx](../../desktop/src/renderer/auth/AuthContext.tsx), `AuthProvider.refreshCurrentUser`, lines **111–120**, `refreshSubscription`, **92–95**, and `logout`, **35–44**; [client.ts](../../desktop/src/renderer/api/client.ts), `apiRequest`, **36, 61**, and `apiBlob`, **72–74**.
- **Concrete scenario:** Tenant user A begins a current-user refresh, then logs out while it is pending. User B logs in successfully. A's delayed successful `/auth/me` response then calls `setCurrentUser(A)` and selects A's branch although the global/React token belongs to B. This refresh subsequently requests subscription status with the current token B. The desktop now presents A's identity/roles/branch with B's credential and potentially B's entitlement. Alternatively, a delayed 401 for A's token triggers the global unauthorized handler and logs B out.
- **Evidence:** Logout clears values but does not invalidate pending operations. Refresh completions perform unconditional state setters; the provider remains mounted across logout/login. `sessionUser = currentUser ?? platformUser` and `authenticated` use that mutable state (lines 123, 132). The API client captures the token in the request header but checks the **current global token** when handling 401. No session-generation check or cancellation is present in these paths.
- **Impact/severity:** Incorrect identity/permission presentation and prior-user profile/branch information resurfacing on a shared desktop justify Medium. Backend token, tenant and role validation still apply; this is not a demonstrated backend privilege escalation or cross-tenant data API bypass. A stale response after logout alone does not restore authentication because the token remains null.
- **Smallest reasonable fix:** Introduce one monotonic session generation, invalidate it on logout/new login, and only apply login/refresh/error results when their captured generation still matches. Apply it to JSON and blob requests as well as provider setters; cancellation can supplement it. Clear both account-type branches on accepted refreshes.
- **Affected workflows:** Login, logout/relogin, current-user refresh after branch management, branch selection, UI role and entitlement gates, download error handling.

### C2 — Low: user list reports inactive branch assignments as accessible

Original evidence: [Stage 1:77](../review-stage-1/README.md#L77). **Root:** UserService.findAll exposes raw retained assignments as effective accessible branches, unlike detail/me filtering.

**Consequence:** Administration reports an inactive branch as accessible; operational bypass is not established.

**Minimal correction:** Reuse bulk active branch/company filtering while preserving historical assignedBranches.

Modules: user;organization. Classification: backend;frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B40**.

- **Exact locations/methods:** [UserService.java](../../backend/src/main/java/com/halerp/backend/user/application/UserService.java), `findAll`, lines **80–86**, especially **86**; comparison `findById` at **94** and `visibleBranches` at **225–230**. [UsersListPage.tsx](../../desktop/src/renderer/features/users/UsersListPage.tsx), line **35** displays `user.accessibleBranches`.
- **Concrete scenario:** A SALES/RECEIVING/CASHIER/MANAGER user retains an assignment to a branch that is later deactivated. `GET /api/users` puts the inactive branch in `accessibleBranches`, while `GET /api/users/{id}` and `/api/auth/me` omit it from effective/visible access. An administrator sees inconsistent access information between the list and detail/session views.
- **Evidence:** The list's non-admin case passes `assigned` directly to `toResponse`. The detail helper explicitly filters `branch.isActive() && branch.getCompany().isActive()`. Historical assignments intentionally remain after deactivation.
- **Smallest reasonable fix:** Apply the same active-branch/company filtering to the list's non-admin effective collection; keep `assignedBranches` intact. Preserve the existing bulk queries rather than introducing a per-user query.
- **Affected workflows:** User-access administration and branch deactivation/access inspection. This finding concerns the response contract/UI, not proof that an inactive branch allows an operational mutation.

### C3 — Low: two security-sensitive mutation paths omit the audit event

Original evidence: [Stage 1:85](../review-stage-1/README.md#L85). **Root:** Organization active mutation and platform password change omit the existing critical audit call.

**Consequence:** Authorized sensitive changes lose application actor/action history, without an established authorization bypass.

**Minimal correction:** Add transaction-bound organization/platform audit events using approved metadata without credential material.

Modules: organization;auth;audit. Classification: backend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B41**.

- **Exact locations/methods:** [OrganizationService.java](../../backend/src/main/java/com/halerp/backend/organization/application/OrganizationService.java), `updateActive`, lines **52–55**, reached by [OrganizationController.java](../../backend/src/main/java/com/halerp/backend/organization/api/OrganizationController.java), **54–58**; [AuthService.java](../../backend/src/main/java/com/halerp/backend/auth/application/AuthService.java), platform branch of `changePassword`, **127–136**.
- **Concrete scenarios:** An authorized ORG_ADMIN directly calls `PATCH /api/organizations/{ownId}/active` with `false`; this disables organization authentication without recording the actor/transition in the application audit flow. Separately, a platform administrator changes its own password through `/api/auth/change-password`; the password/security-version change succeeds and returns before the audit call used for tenant accounts.
- **Evidence:** Organization service persists active state without any audit dependency/call. The corresponding platform organization service explicitly audits the same state transition at **82–84**. Platform password change returns at AuthService **136**, whereas the tenant path records `PASSWORD_CHANGE` at **146–147**. Entity lifecycle methods maintain timestamps, not actor/action audit records. No auditing aspect was found in the production-source search.
- **Basis/severity:** The repository rules require critical changes to be auditable. These changes control access to an entire tenant or the platform administrator credential. Missing actor/action history is Low here; the reviewed authorization and security-version checks still protect the mutations. No claim is made about independent infrastructure logs or database triggers.
- **Smallest reasonable fixes:** Record an organization ACTIVATE/DEACTIVATE event with prior/new state and trusted actor in the existing audit flow. Record platform password change through the existing platform audit mechanism before returning, without password/hash/token metadata. Confirm which target/organization convention platform-account audit events should use.
- **Affected workflows:** Organization access suspension and platform administrator password/session revocation.

### C4 — Low: login limiter's stated key limit is not a hard bound

Original evidence: [Stage 1:94](../review-stage-1/README.md#L94). **Root:** Login limiter crowding cleanup evicts only expired entries and always admits a fresh key.

**Consequence:** Fresh diverse failure keys exceed the advertised limit and increase cleanup work; no outage was measured.

**Minimal correction:** Bound admission and cleanup with a concurrency-safe aggregate fallback preserving throttling.

Modules: auth. Classification: backend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B42**.

- **Exact location/methods:** [LoginAttemptLimiter.java](../../backend/src/main/java/com/halerp/backend/auth/application/LoginAttemptLimiter.java), `MAX_TRACKED_KEYS`, line **28**; `recordFailure`, **43–47**; `evictIfCrowded`, **74–79**.
- **Concrete scenario:** Many distinct account/realm/address combinations fail within the retention window. Once the map reaches 10,000 keys, all entries can still be fresh, so eviction removes none. Each next failure inserts additional keys and scans the entire map again. The 30-failure address threshold limits a single address, but does not impose a global bound for many addresses.
- **Evidence:** The size threshold only decides whether to scan expired entries. `register` always follows that scan; there is no capacity/admission condition, capped eviction or global bucket. The source proves unbounded fresh-key growth, not a measured outage.
- **Smallest reasonable fix:** Use a concurrency-safe hard capacity/admission rule with a bounded aggregate fallback when capacity is exhausted, so both memory and cleanup work stay bounded without simply dropping all throttle protection. Preserve account/address throttling and safe error responses.
- **Affected workflow:** Public login failure handling and backend availability under diverse-source traffic. Actual load thresholds and deployment-level limits require later validation, so severity is Low rather than an asserted service-wide denial of service.

### C5 — Low: password guidance and client validation diverge from enforced policy

Original evidence: [Stage 1:102](../review-stage-1/README.md#L102). **Root:** Client password guidance/validation omits enforced byte, control, sequence and common-value rules.

**Consequence:** UI promises/accepts input the authoritative backend rejects.

**Minimal correction:** Align copy and client checks with the backend policy and normalized target username.

Modules: shared validation;user;auth;platform. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B40**.

- **Exact locations/functions:** [validation.ts](../../desktop/src/renderer/shared/validation.ts), `passwordCommon` and `passwordViolation`, **146–162**, compared with [PasswordPolicy.java](../../backend/src/main/java/com/halerp/backend/shared/validation/PasswordPolicy.java), **12–24, 29–50**. [NewUserPage.tsx](../../desktop/src/renderer/features/users/NewUserPage.tsx), **29**, and [UserDetailPage.tsx](../../desktop/src/renderer/features/users/UserDetailPage.tsx), **35**, advertise 8–64 characters.
- **Concrete scenario/evidence:** The hypothetical value `test123456` passes the desktop's length/composition/common-set checks but is in the backend common set and is rejected. A 38-character value consisting of 36 `ğ` characters followed by `A1` passes the desktop checks but is 74 UTF-8 bytes and exceeds the backend's 72-byte BCrypt limit. The desktop also omits backend control-character/sequence checks. The UI copy advertises eight characters, while both actual validators require ten.
- **Smallest reasonable fix:** Align client policy checks and visible copy with the backend's minimum, byte limit, control/sequence rules and common set; describe the byte constraint accurately. Keep backend enforcement authoritative. Supply the normalized target username consistently where the username exclusion is intended.
- **Affected workflows:** Tenant user creation, password reset/change and platform organization-admin provisioning. This is feedback/consistency failure; the backend rejects the weak/oversized examples.

## Stage 2

### C1 — Medium: commercial-rule detail can mutate a different rule from the one displayed

Original evidence: [Stage 2:53](../review-stage-2/README.md#L53). **Root:** Commercial rule route changes retain a previously loaded rule while mutations target the new route.

**Consequence:** An operator can change the status/expiry of another owned rule while viewing the old rule.

**Minimal correction:** Reset and key state by route; guard loaded identity, request generation and confirmation target.

Modules: commercial. Classification: frontend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B21**.

- **Files/lines/component:** [CommercialRulePages.tsx:52](../../desktop/src/renderer/features/definitions/CommercialRulePages.tsx#L52), `CommercialRuleDetailPage.load`, `toggle`, `expire`; [line 53](../../desktop/src/renderer/features/definitions/CommercialRulePages.tsx#L53), overlap links and action controls. [App.tsx:135](../../desktop/src/renderer/App.tsx#L135) supplies the same component for every rule ID (previous-stage context).
- **Evidence:** The overlap link navigates directly from rule A's detail to rule B's detail. The route has no entity key and the enclosing [AppShell.tsx:141](../../desktop/src/renderer/routes/AppShell.tsx#L141)/tenant route outlets have no path key, so parameter navigation retains the component. `load` sets `loading` but retains `row`; the loading screen appears only when `loading && !row`. There is no response cancellation or `row.id === definitionId` guard. The displayed name/status and confirmation derive from retained `row`, while mutations use the new route's `definitionId`. A failed new load also leaves the old row and actions present.
- **Scenario:** A manager opens active rule A, follows its overlap link to active rule B, and B's fetch is slow or fails. A is still displayed. Choosing “Pasife Al” and confirming sends PATCH for B. An expiry action can likewise write A's entered date to B. Both belong to the user's organization, so backend authorization correctly permits the wrong target.
- **Workflow/impact:** Commercial-rule navigation → status/expiry mutation; an unintended rule can stop applying to future completions. No cross-tenant bypass is alleged.
- **Smallest correction:** Clear/reset entity and dependent state on route-ID changes, discard superseded responses, and disable mutations until the loaded entity ID matches the route and loading is complete. Bind mutation/confirmation to the validated loaded entity ID.

### C2 — Low: every producer result receives a customer-risk warning

Original evidence: [Stage 2:61](../review-stage-2/README.md#L61). **Root:** PartySelector interprets absent risk as non-NORMAL even for producer DTOs without customer risk.

**Consequence:** Normal producer choices receive a misleading risk warning.

**Minimal correction:** Render customer risk only for an applicable present customer risk value.

Modules: customer;producer;desktop selectors. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B43**.

- **File/line/component:** [PartySelector.tsx:89](../../desktop/src/renderer/features/parties/PartySelector.tsx#L89), result rendering.
- **Evidence:** `row.risk?.effectiveStatus !== 'NORMAL'` is true when `risk` is absent. ProducerResponse has no risk field; the fallback label and style become “Risk Uyarısı”. [ProducerResponse.java:8](../../backend/src/main/java/com/halerp/backend/producer/api/dto/ProducerResponse.java#L8) and the shared selector's kind-specific search establish that this is an ordinary producer response.
- **Scenario:** A receiving user opens the müstahsil selector in a new goods receipt; all active producers appear to have a risk warning even though no producer-risk model exists.
- **Workflow/impact:** Producer selection; false warning and reduced trust in operational guidance.
- **Smallest correction:** Require a present risk response, or explicitly restrict customer-risk rendering to `kind === 'customer'`, before comparing the effective status.

### C3 — Low: changing party type can submit an invalid hidden identity field

Original evidence: [Stage 2:69](../review-stage-2/README.md#L69). **Root:** Changing party identity type hides but retains the other identity value in the payload.

**Consequence:** Backend rejects hidden invalid fields the operator cannot see.

**Minimal correction:** Clear/null inapplicable identity fields and validate the actual submitted contract.

Modules: customer;producer;desktop party forms. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B43**.

- **File/lines/component:** [PartyPages.tsx:48](../../desktop/src/renderer/features/definitions/PartyPages.tsx#L48), `NewPartyPage.submit`; lines 49 and 53–54, payload/type input/conditional identity fields. [CreateCustomerRequest.java:11](../../backend/src/main/java/com/halerp/backend/customer/api/dto/CreateCustomerRequest.java#L11) and [CreateProducerRequest.java:14](../../backend/src/main/java/com/halerp/backend/producer/api/dto/CreateProducerRequest.java#L14) constrain national IDs, with tax-number constraints on the following lines.
- **Evidence:** Type changes retain both stored identities. Frontend validation checks only the currently visible identity; the common payload sends both. Backend DTO validation still validates the hidden nonblank value. Field errors are stored by key, but the affected field is no longer rendered.
- **Scenario:** Start an individual customer or producer, enter an incomplete TCKN, then switch to Company and enter a valid tax number. Frontend validation passes; backend rejects the retained TCKN. The page tells the user to correct marked fields, but the failing TCKN input is hidden.
- **Workflow/impact:** Customer/producer creation after type changes; an avoidable failed submission with inaccessible validation feedback.
- **Smallest correction:** Send null for identities that are not applicable to the selected type, or clear them on type changes, consistent with the agreed identity contract. Retain backend validation.

### C4 — Low: invalid persisted manual rules can be added back through enabled chips

Original evidence: [Stage 2:77](../review-stage-2/README.md#L77). **Root:** Invalid persisted manual-rule choices are styled as selectable despite eligibility checks.

**Consequence:** A removed invalid rule can be re-added and then rejected at save/completion.

**Minimal correction:** Disable invalid unselected rules while retaining removal of existing invalid selections.

Modules: commercial;sale;receiving. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B44**.

- **Files/lines/components:** [SaleForm.tsx:202](../../desktop/src/renderer/features/sales/components/SaleForm.tsx#L202), `CommercialRulesSection`, especially 204–206; [GoodsReceiptForm.tsx:148](../../desktop/src/renderer/features/receiving/components/GoodsReceiptForm.tsx#L148), same component, especially 150–152.
- **Evidence:** `selectable` detects inactive/out-of-date/currently-invalid rules but only changes appearance/title. `disabled={disabled}` ignores this result; the handler always toggles the ID. Persisted rules remain in `visibleManualRules` after deselection. [ManualCommercialRuleService.java:75](../../backend/src/main/java/com/halerp/backend/commercial/application/ManualCommercialRuleService.java#L75) rejects these selections by owner/type/mode/status/date, using `invalidReason` at 80–85.
- **Scenario:** Edit a draft with a formerly selected manual rule that has since been deactivated. Remove its invalid chip, then click it again. The UI adds it back; preview and saving reject the draft until the user removes it again. Changing transaction date outside the rule's range has the same outcome.
- **Workflow/impact:** Manual-rule selection in sale/goods-receipt drafts; UI offers a selection the backend deliberately rejects. Server validation remains effective.
- **Smallest correction:** Allow removal of an invalid selected rule, but disable adding an invalid unselected rule, e.g. the equivalent of `disabled || (!selectable && !selected)`.

### C5 — Low: cancelling risk edits does not discard them; successful normalization is not reflected in the form

Original evidence: [Stage 2:85](../review-stage-2/README.md#L85). **Root:** Customer risk modal cancel and normalized server response do not reset its retained form.

**Consequence:** Reopening or changing risk displays stale reasons/values.

**Minimal correction:** Rebuild form from the loaded baseline on open, cancel and accepted response/identity change.

Modules: customer. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B43**.

- **File/line/component:** [CustomerRiskPanel.tsx:6](../../desktop/src/renderer/features/definitions/CustomerRiskPanel.tsx#L6), form initialization, cancel button and successful-save path. The entire component is compressed onto this source line.
- **Evidence:** Form state is initialized from props once. “Vazgeç” only sets `editing=false`; opening again does not reset the form. Saving NORMAL sends null reason/date values and receives the normalized risk response, but does not replace form state with that response.
- **Scenario:** A manager opens risk editing, changes Normal to Warning with a reason/date, cancels, and later reopens. The unsaved values remain as though current. Separately, changing Blocked to Normal correctly clears dates/reason on the server, but the next edit retains the old disabled values and can reuse them on a later status change.
- **Workflow/impact:** Customer risk edit/cancel/reopen; stale unsaved or server-cleared inputs can be saved later. Backend owner/date/reason validation and block confirmations remain in place.
- **Smallest correction:** Rebuild form state from current risk when opening/cancelling and from the returned normalized risk after saving; also reset on customer identity changes. Do not overwrite an intentional in-progress edit merely because unrelated props change.

### C6 — Low: rule-detail instructions contradict working manual selection and clone capabilities

Original evidence: [Stage 2:93](../review-stage-2/README.md#L93). **Root:** Commercial rule UI copy claims clone/edit capabilities that immutable terms and manual selection do not provide.

**Consequence:** Operators are guided toward unsupported commercial edits/selection semantics.

**Minimal correction:** Correct guidance to the existing new-rule and immutable clone contract.

Modules: commercial. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B44**.

- **File/lines/component:** [CommercialRulePages.tsx:52](../../desktop/src/renderer/features/definitions/CommercialRulePages.tsx#L52), manual mode label; [line 53](../../desktop/src/renderer/features/definitions/CommercialRulePages.tsx#L53), instruction to copy for a new rate/amount/mode; clone form at 57–58.
- **Evidence:** The label says “Manuel (henüz seçim akışı yok)” while the inspected sale/receipt forms have working manual selectors, request IDs, preview and service validation. The help text says to copy to change financial terms, but [cloneDefinition:107](../../backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeDefinitionService.java#L107) copies rate, amount, calculation type, effect and application mode unchanged. The clone request/form exposes only code/name/dates/active and no later financial-term update endpoint exists in the reviewed controller.
- **Scenario:** A manager reads a manual rule and concludes it cannot be selected; or follows the prescribed copy path to change commission from 5% to 6%, only to receive another 5% rule with no rate edit field. Creating a separate rule through “Yeni Ticari Kural” is available.
- **Workflow/impact:** Commercial-rule discovery/versioning; misleading guidance, not a defect in intentional financial immutability.
- **Smallest correction:** Describe manual selection in the existing draft forms and direct financial-term changes to the existing new-rule creation flow. Explain that cloning currently preserves financial terms. No new mutable API is recommended.

### C7 — Low: valid operational subtotal ranges exceed the preview request ceiling

Original evidence: [Stage 2:101](../review-stage-2/README.md#L101). **Root:** Preview DTO caps a valid commercial base below operational/domain amount limits.

**Consequence:** Valid large documents cannot preview rules even though production evaluation accepts them.

**Minimal correction:** Align preview bounds with the established amount precision and operation limits.

Modules: commercial. Classification: backend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B44**.

- **File/line/class:** [CommercialRulePreviewRequest.java:13](../../backend/src/main/java/com/halerp/backend/commercial/api/dto/CommercialRulePreviewRequest.java#L13), `baseAmount` validation.
- **Evidence:** Preview caps the base at 1,000,000,000. [CreateSaleItemRequest.java:13](../../backend/src/main/java/com/halerp/backend/sale/api/dto/CreateSaleItemRequest.java#L13) and line 15 permit quantity and unit price up to 1,000,000 each; the traced [SaleService.calculateItem:421](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L421) multiplies them and `ensureMoneyFits` at 480 permits 17 integer digits. Desktop SaleForm passes the resulting subtotal directly into preview at 68. Goods-receipt input has analogous ceilings. The shared commercial calculator also permits 17 integer digits.
- **Scenario:** A large bulk/multi-line draft with a permitted subtotal above one billion can be created using valid operational DTO values, yet its normal automatic rule preview fails DTO validation. For an explicit boundary example, permitted quantity 1,000,000 and unit price 1,001 yield 1,001,000,000. This is a range inconsistency; no claim is made that a current customer's data reaches it.
- **Workflow/impact:** Commercial preview/application parity on large valid draft inputs; preview unavailable while the operational calculation accepts the base range. Low severity because this affects unusually large drafts and does not change persisted arithmetic.
- **Smallest correction:** Align the preview ceiling with the supported operational money/base domain, or explicitly define and consistently enforce a smaller common operational limit. Preserve decimal/digit validation.

## Stage 3

### S3-C1 — Low: cancellation converts a reversed trader receipt to CANCELLED

Original evidence: [Stage 3:49](../review-stage-3/README.md#L49). **Root:** GoodsReceipt cancellation rejects only selected states, admitting REVERSED and recording DRAFT as prior state.

**Consequence:** Already reversed history changes to CANCELLED with a false audit transition; original compensation remains.

**Minimal correction:** Require DRAFT in service/domain and audit the actual prior state.

Modules: receiving;audit. Classification: backend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B09**.

- **File/line/method:** [GoodsReceiptService.java:379](../../backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptService.java#L379), `cancel`, especially 381–392; [GoodsReceipt.java:91](../../backend/src/main/java/com/halerp/backend/receiving/domain/GoodsReceipt.java#L91), `cancel`.
- **Evidence:** The service rejects only COMPLETED and CANCELLED. REVERSED passes those checks and `receipt.cancel()` unconditionally sets CANCELLED. The audit then reports `fromStatus=DRAFT`, even though the record was REVERSED. The UI explicitly offers cancellation only for drafts at [GoodsReceiptDetailPage.tsx:103](../../desktop/src/renderer/features/receiving/GoodsReceiptDetailPage.tsx#L103), and completion/reversal retain distinct historical states.
- **Realistic scenario:** An authorized receiving operator reverses an untouched completed receipt, then a client sends POST `/api/goods-receipts/{id}/cancel` for that same ID. The authorized endpoint accepts it, relabeling a reversed purchase as a cancelled draft and writing an incorrect audit transition.
- **Affected workflow/data:** Trader receipt lifecycle, status-filtered history and audit provenance. Existing inventory/financial reversals remain balanced; this is not a second financial reversal or tenant bypass.
- **Smallest correction:** Require exactly DRAFT before cancellation, and preferably enforce that transition in the aggregate too. Audit the actual validated previous status. No implementation was made.

### S3-C2 — Medium: consignment edit can save stale entity A into route entity B

Original evidence: [Stage 3:57](../review-stage-3/README.md#L57). **Root:** Consignment editor retains A fields but constructs update from current route B.

**Consequence:** An owned B draft can be overwritten with A input after route/load failure.

**Minimal correction:** Track loaded ID and latest request; clear stale form/actions before route transition.

Modules: consignment. Classification: frontend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B22**.

- **File/line/component:** [ConsignmentReceiptPages.tsx:104](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx#L104), `ConsignmentReceiptFormPage` load effect at 104–116, submission target at [139](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx#L139), render guard at 147.
- **Evidence:** A receipt-ID change sets `loading=true` but does not clear the previously loaded receipt/form or bind them to the new route ID. GET failure only sets an error, then clears loading. Late responses are not cancelled or rejected. Submission uses the current `receiptId`, while its payload comes from whichever form was last loaded. The status gate tests the retained `receipt`, with no `receipt.id === receiptId` check. The edit route uses the same unkeyed component at [App.tsx:85](../../desktop/src/renderer/App.tsx#L85); the outlet is unkeyed at [AppShell.tsx:141](../../desktop/src/renderer/routes/AppShell.tsx#L141).
- **Realistic scenario:** An operator has visited edit pages for two same-branch drafts. Browser/history navigation reuses the edit component from A to B; B's load fails transiently, or an older A response wins. The error and A's retained fields render under B's edit URL. Saving sends A's producer/date/items to PUT B. Valid same-organization references let the backend correctly authorize B and replace B's draft content.
- **Affected workflow/data:** Consignment draft producer, date, notes, items and manual measurements. This is wrong-document mutation within the user's permitted scope, not an IDOR.
- **Smallest correction:** Clear entity/form/error state on route change, ignore superseded load results, and render/enable submit only when the loaded receipt ID equals the route ID. Bind the submit target to that verified loaded entity. A route key can supplement but should not replace identity checks.

### S3-C3 — Low: consignment list silently truncates history at 100 records

Original evidence: [Stage 3:65](../review-stage-3/README.md#L65). **Root:** Consignment list fixes page zero/size 100 and ignores response pagination.

**Consequence:** Later matching receipts cannot be discovered.

**Minimal correction:** Expose response pagination and reset page only when filters change.

Modules: consignment. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B37**.

- **File/line/component:** [ConsignmentReceiptPages.tsx:52](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx#L52), `ConsignmentReceiptListPage`, request/response at 52–60 and render at 68–76.
- **Evidence:** Every request fixes `page=0,size=100`; only `page.content` is stored. No total count, last-page handling, next page or load-more control is rendered. The backend explicitly caps size at 100 and sorts newest first at [ConsignmentReceiptService.java:149](../../backend/src/main/java/com/halerp/backend/consignment/application/ConsignmentReceiptService.java#L149).
- **Realistic scenario:** A branch has 101 consignment receipts matching a status or unfiltered view. The oldest matching receipt is absent from the ordinary list, with no indication that another page exists. An operator needs its number or a direct URL to recover it through search/navigation.
- **Affected workflow/data:** Consignment list/history discovery; persisted records are not lost.
- **Smallest correction:** Retain backend page metadata and expose paging or load-more, resetting the page when filters change.

### S3-C4 — Low: consignment unit selector offers choices that the server always rejects

Original evidence: [Stage 3:73](../review-stage-3/README.md#L73). **Root:** Consignment unit selector offers all units while backend requires the product default unit.

**Consequence:** UI permits inputs rejected by the documented no-conversion contract.

**Minimal correction:** Bind quantity unit to the selected product default; retain backend validation.

Modules: consignment. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B22**.

- **File/line/component:** [ConsignmentReceiptPages.tsx:153](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx#L153), `ConsignmentReceiptFormPage` unit select; frontend validation at [231](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx#L231).
- **Evidence:** Product selection initially copies `defaultUnit`, but the visible unit control permits every unit in UNITS. Frontend validation checks only a nonempty unit. [ReceivingItemValidator.java:23](../../backend/src/main/java/com/halerp/backend/receiving/application/ReceivingItemValidator.java#L23) requires exact product default-unit equality, and consignment create/update call it at service lines 96/122. Completion rechecks equality too.
- **Realistic scenario:** The operator selects a KG product, then changes the offered unit to CRATE and enters its received crate quantity. The form treats the input as valid, but saving always returns ProductUnitMismatchException. No conversion exists in this flow.
- **Affected workflow/data:** Consignment create/edit input contract; invalid-unit inventory is correctly prevented.
- **Smallest correction:** Show the selected product's unit as fixed, matching trader receiving, or constrain the select to that unit and explain it. Do not add conversion behavior without a business contract.

### S3-C5 — Low: edits made during consignment submission are discarded as saved

Original evidence: [Stage 3:81](../review-stage-3/README.md#L81). **Root:** Editable consignment fields remain active after submission snapshot and success clears dirty state.

**Consequence:** Post-submit edits are discarded as though saved.

**Minimal correction:** Freeze mutable controls while saving or preserve a later dirty revision explicitly.

Modules: consignment. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B22**.

- **File/line/component:** [ConsignmentReceiptPages.tsx:135](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx#L135), `ConsignmentReceiptFormPage.submit`, especially 135–142; editable fields/actions at 151–156.
- **Evidence:** The payload is captured before awaiting create/update. `busy` disables only the save button; producer/date/notes/items, remove/add and unit/weight inputs remain editable. On success the handler unconditionally calls `setDirty(false)` and navigates away, irrespective of edits after payload capture. The shared dirty flag is cleared synchronously at [UnsavedChangesContext.tsx:19](../../desktop/src/renderer/shared/UnsavedChangesContext.tsx#L19).
- **Realistic scenario:** After clicking Save on a slow connection, the operator corrects the gross weight or note while “Kaydediliyor…” is visible. The original payload commits, success reports the draft saved and navigation discards the later edit without an unsaved-change prompt.
- **Affected workflow/data:** Consignment draft input and unsaved-change integrity. The server saves the submitted snapshot correctly; there is no duplicate inventory/financial posting.
- **Smallest correction:** Disable form controls and add/remove actions for the submission lifetime, using the synchronous submission guard pattern already present in trader receiving. If continued editing is deliberately supported, retain unsaved differences instead of clearing dirty state/navigating unconditionally.

Confirmed severity totals: **Critical 0, High 0, Medium 1, Low 4**. Prior-stage findings are not counted again.

## Stage 4

### S4-C1 — Medium: consignment transfer loses the producer required by settlement

Original evidence: [Stage 4:90](../review-stage-4/README.md#L90). **Root:** Transfer lot construction drops producer and V40 requires producer NULL for STOCK_TRANSFER even with CONSIGNMENT acquisition.

**Consequence:** Physical stock is conserved but consumed destination lots cannot satisfy producer settlement eligibility, including chained transfers.

**Minimal correction:** Co-deploy producer inheritance with forward constraint changes; reconcile same-tenant source ancestry before enforcing corrected history.

Modules: inventory;sale;settlement. Classification: backend;schema. Migration: **YES**. Historical data: **DEFINITE_IF_AFFECTED_ROWS_EXIST**. Primary batch: **B07**.

- **File/line/class/method:** [Lot.java:112](../../backend/src/main/java/com/halerp/backend/inventory/domain/Lot.java#L112), transfer constructor, especially **117**; called by [StockTransferService.java:12](../../backend/src/main/java/com/halerp/backend/inventory/application/StockTransferService.java#L12), `complete`.
- **Source evidence:** The constructor copies sourceLot and acquisitionType, but never assigns producer. Direct consignment construction assigns producer at Lot:92. The current [V40 constraint:158](../../backend/src/main/resources/db/migration/V40__hks_phase_1_domain_foundation.sql#L158) actually requires `producer_id IS NULL` for every STOCK_TRANSFER lot, irrespective of acquisition. [ProducerSettlementLineRepository.java:36](../../backend/src/main/java/com/halerp/backend/settlement/persistence/ProducerSettlementLineRepository.java#L36) requires destination lot organization, branch, **producer_id = selected producer**, CONSIGNMENT acquisition, completed sale/date and no active claim. It does not walk sourceLot. Both eligibility and draft recalculation invoke that query at [ProducerSettlementService.java:92](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L92) and [271](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L271).
- **Realistic scenario:** Producer P consigns 20 KG at commission-capable branch A. An authorized manager transfers 5 KG to commission-capable branch B in the same organization. The destination retains CONSIGNMENT but has no producer. A later completed sale allocating that destination lot is absent from P's eligible settlement portions at B. Another transfer of that lot retains the loss.
- **Affected data/workflow:** Consignment ownership metadata → transfer → subsequent sale allocation → producer settlement eligibility/proceeds. Physical transfer quantities still balance and source ancestry remains, so this is not claimed as erased history or a direct duplicate payable.
- **Smallest reasonable correction:** Inherit the producer for CONSIGNMENT destination lots and use a **new** Flyway migration to change the origin check accordingly. Existing transfer chains need a scoped ancestry backfill/recovery decision, since copying a null producer from a previously affected transfer is insufficient. Preserve physical origin/source references and acquisition semantics. A Java-only copy is insufficient under the current SQL constraint; do not modify historical migrations.

### S4-C2 — Medium: outgoing adjustment reversal rejects original consignment lots

Original evidence: [Stage 4:98](../review-stage-4/README.md#L98). **Root:** Adjustment restoration source validation lacks a CONSIGNMENT_RECEIPT case and falls into unrelated adjustment validation.

**Consequence:** Valid outgoing/waste compensation is blocked and transaction fails safely.

**Minimal correction:** Validate live consignment creating source explicitly, preserving locks and exact compensation.

Modules: inventory. Classification: backend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B08**.

- **File/line/class/method:** [StockAdjustmentService.java:191](../../backend/src/main/java/com/halerp/backend/inventory/application/StockAdjustmentService.java#L191), `validateRestorationLots`, especially **210–212**, called from `reverse` at 119–120.
- **Source evidence:** FIFO outgoing/waste creation at 238–259 has no origin restriction and can allocate active consignment lots. Restoration explicitly handles GOODS_RECEIPT, OPENING_INVENTORY and STOCK_TRANSFER. Every other origin goes to a stockAdjustment presence/status test. A valid CONSIGNMENT_RECEIPT lot has no stockAdjustment (Lot:88–103; V40:148–152), so it always throws the reversed-stock-entry conflict. [StockAdjustmentDetailPage.tsx:59](../../desktop/src/renderer/features/inventory/StockAdjustmentDetailPage.tsx#L59) describes returning outgoing quantities to those same lots without excluding consignment stock.
- **Realistic scenario:** An operator posts a mistaken 2 KG waste or outgoing adjustment against a completed, active consignment receipt's lot, then immediately reverses it. Exact original movement/allocation checks pass, but the service rejects restoration despite a valid live source receipt. A mixed-origin adjustment also fails as a whole if one allocation has this origin.
- **Affected data/workflow:** Consignment physical stock remains reduced; supported adjustment/waste correction is unavailable. The failed transaction does not post a partial reversal.
- **Smallest reasonable correction:** Add an explicit CONSIGNMENT_RECEIPT source check for a present, appropriately completed/live consignment receipt, and make STOCK_ADJUSTMENT explicit rather than the catch-all. Preserve lot locking, movement identity and parent-state protection.

### S4-C3 — Medium: transfer edit can overwrite route B using retained form A

Original evidence: [Stage 4:106](../review-stage-4/README.md#L106). **Root:** Transfer editor retains an old loaded draft and submits against the changed route.

**Consequence:** An owned transfer B can receive A draft fields.

**Minimal correction:** Clear state and require loaded ID/request generation match before update.

Modules: inventory. Classification: frontend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B23**.

- **File/line/component:** [StockTransferFormPage.tsx:33](../../desktop/src/renderer/features/inventory/StockTransferFormPage.tsx#L33), load effect; **37** `save`; **43** form gate.
- **Source evidence:** A transferId change does not clear form state, reset ready/immutable or store a verified loaded ID. The effect's `active` flag suppresses obsolete successful results, but ready remains true while the new GET is pending. A failed GET sets an error and ready=true, leaving the old form. Submit targets the current transferId with the retained fields. [App.tsx:99](../../desktop/src/renderer/App.tsx#L99) and the unkeyed [AppShell outlet:141](../../desktop/src/renderer/routes/AppShell.tsx#L141) permit component reuse for edit A → edit B.
- **Realistic scenario:** A manager visits two draft edit URLs using history navigation. B loads slowly or fails transiently after A was loaded. The still-enabled A fields can be saved to PUT B, replacing B's source/destination/date/items/notes. Both documents can be legitimately accessible and DRAFT, so backend authorization/state validation cannot identify the user's wrong-document intent.
- **Affected data/workflow:** Transfer draft editing and subsequent stock destination/quantity when B is completed. This is not cross-tenant IDOR.
- **Smallest reasonable correction:** Reset state/readiness on route change; ignore stale success, failure and finally results; retain a loaded transfer ID and require it equals the route ID before rendering/enabling save. Submit only against that verified entity and reset create-mode state explicitly.

### S4-C4 — Medium: stale adjustment/transfer detail can mutate another route document

Original evidence: [Stage 4:114](../review-stage-4/README.md#L114). **Root:** Transfer and adjustment details retain old confirmation/display data while targeting current route mutations.

**Consequence:** Operator can complete/cancel/reverse the wrong owned stock document; normal ledger invariants still run.

**Minimal correction:** Key detail/dialog state and bind every action to verified loaded identity.

Modules: inventory. Classification: frontend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B23**.

- **File/line/components:** [StockTransferDetailPage.tsx:21](../../desktop/src/renderer/features/inventory/StockTransferDetailPage.tsx#L21) `load`, **22** `run`, **24–28** retained-data actions; [StockAdjustmentDetailPage.tsx:27](../../desktop/src/renderer/features/inventory/StockAdjustmentDetailPage.tsx#L27) `load`, **39** `reverse`, **47–52** actions.
- **Source evidence:** Neither loader clears loaded data/action state on route change or rejects superseded responses. Failed loading clears loading, leaving old data displayed/actionable. Transfer mutations use current transferId; adjustment reversal uses current adjustmentId. No loaded-data ID comparison guards either. Both detail routes render unkeyed components at App:95/98. This is one shared failure pattern at two newly reviewed sites.
- **Realistic scenario:** An authorized manager reuses detail A → B through browser history. B's GET fails, or late A data wins. The screen/confirmation describes A; completing/cancelling/reversing a transfer sends POST B. Similarly, a displayed ACTIVE adjustment A can lead to reversing accessible ACTIVE B. If B has the state required by the requested action, its stock changes even though the operator confirmed A.
- **Affected data/workflow:** Wrong-document transfer completion/cancellation/reversal or adjustment reversal, within otherwise valid authorization boundaries.
- **Smallest reasonable correction:** Clear data/dialogs on identity change; reject superseded loads; disable actions until loaded ID equals route ID. Bind confirmed actions to that verified loaded ID and prevent stale action responses from populating another route. Server transition locks must remain.

### S4-C5 — Low: transfer form accepts edits during save and then discards them

Original evidence: [Stage 4:122](../review-stage-4/README.md#L122). **Root:** Transfer form permits editing after request payload capture and clears later edits on success.

**Consequence:** Post-submit unsaved changes are lost.

**Minimal correction:** Freeze fields/items while saving or retain post-capture revision as dirty.

Modules: inventory. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B23**.

- **File/line/component:** [StockTransferFormPage.tsx:37](../../desktop/src/renderer/features/inventory/StockTransferFormPage.tsx#L37), `save`; editable controls **44–46**, action buttons **53**.
- **Source evidence:** Save captures a payload before awaiting create/update. Only the submit button is disabled by busy; branch/date/notes/product/quantity/item controls and the cancel action remain enabled. Success unconditionally clears both dirty states and navigates away. The synchronous submission lock prevents duplicate request submission, but does not freeze captured form input.
- **Realistic scenario:** While an edit save is delayed, the manager changes a destination or quantity. Those changes are accepted visually, but were not in the sent payload. Success clears the dirty flag and navigates, silently losing those later edits.
- **Affected data/workflow:** Transfer draft form integrity; the saved draft contains the original captured payload, not the later displayed input. No extra stock posting is implied.
- **Smallest reasonable correction:** Disable all mutable fields/item actions/cancel while saving, using a disabled fieldset plus selector disabled state, or preserve a post-submit revision as explicitly unsaved. Keep the submission identity and lock.

### S4-C6 — Low: summary product drill-down opens the global branch instead

Original evidence: [Stage 4:130](../review-stage-4/README.md#L130). **Root:** Stock summary product drill-down omits the branch used by the summary.

**Consequence:** Drill-down balance/history refers to a different scope.

**Minimal correction:** Carry the verified authorized branch into detail/history queries.

Modules: inventory. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B45**.

- **File/line/components:** [InventoryOperationSummaryPage.tsx:65](../../desktop/src/renderer/features/inventory/InventoryOperationSummaryPage.tsx#L65), product link; [InventoryProductDetailPage.tsx:18](../../desktop/src/renderer/features/inventory/InventoryProductDetailPage.tsx#L18), selectedBranch; **32** branch-scoped requests.
- **Source evidence:** The summary supports an explicit applied branch selector at 51–53 independently of selectedBranch. Its product link includes product/unit but omits applied.branchId. Product detail always queries selectedBranch. The summary's separate movement link correctly passes branchId at 73, and movement page resolves that authorized linked branch at 19–20.
- **Realistic scenario:** The global branch is A. A user with A/B access filters the summary to B and clicks a product row. Product detail loads A's balance/lots, or shows no stock if that product has no history at A. The page does label A, so the issue is a broken drill-down, not concealed cross-tenant data.
- **Affected data/workflow:** Summary → inventory product/lot reconciliation and stock investigation.
- **Smallest reasonable correction:** Pass applied branch in the product link and have product detail resolve/check that accessible branch for all requests/presentation, carrying the scope through subsequent lot navigation. Alternatively use an explicit guarded branch-switch-and-navigation action consistently.

## Stage 5

### S5-C1 — Medium: sale detail actions are not bound to displayed sale identity

Original evidence: [Stage 5:133](../review-stage-5/README.md#L133). **Root:** Sale detail and embedded invoice state survive sale route changes without verified entity/submission ownership keys.

**Consequence:** Wrong sale lifecycle action or old legal submission refresh/cancel can remain actionable.

**Minimal correction:** Reset/key parent and embedded state, guard late responses and capture verified dialog identity.

Modules: sale;einvoice. Classification: frontend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B24**.

- **Exact file/line and component:** [SaleDetailPage.tsx:59](../../desktop/src/renderer/features/sales/SaleDetailPage.tsx#L59), `SaleDetailPage.runAction`; retained entity/load/render at 28, 36–47, 71 and actions at 85–88. Route reuse is supported by [App.tsx:89](../../desktop/src/renderer/App.tsx#L89) and the unkeyed Outlet at AppShell:141.
- **Source evidence:** Route `saleId` targets complete/cancel, while displayed document/status derive from retained `sale`. A route change sets loading without clearing it; loading blocks only when no sale exists. There is no `sale.id === saleId` gate or superseded-response rejection, and confirmations are not reset on identity change.
- **Realistic scenario:** On same-component history/deep-link navigation from accessible draft A to accessible draft B in the same branch, B's GET is delayed/fails, or A's old GET finishes last. A remains displayed. Confirming “complete” or “cancel” posts to B; the server validly changes B and its stock/receivable when its lifecycle permits.
- **Related sale-facing site:** [SaleEInvoiceSection.tsx:37](../../desktop/src/renderer/features/einvoice/SaleEInvoiceSection.tsx#L37) keeps old `submission`, decision and dialogs as `saleId` changes. After parent details successfully become completed B, A's prior invoice remains until lookup completes/fails; refresh/cancel at 66/74 uses A's submission ID. The server validates that invoice's owner, not that it belongs to displayed B. This is the same missing identity binding, recorded as one finding, with boundary-only file coverage.
- **Affected data/workflow:** Completion/cancellation of the wrong sale, corresponding physical/customer ledger effects, and possible cancellation of the wrong e-Arşiv document in the related site. Medium: authorized same-tenant wrong-document mutation; no tenant bypass asserted.
- **Smallest correction:** Clear/gate entity and pending dialogs by route/branch identity; ignore superseded loads; disable actions until matching identity is loaded and use that verified loaded ID. Reset/key the embedded invoice section by sale ID and require `submission.saleId === saleId` for document actions. A key alone does not replace mutation identity checks.

### S5-C2 — Medium: stale sale edit form can overwrite another route's draft

Original evidence: [Stage 5:142](../review-stage-5/README.md#L142). **Root:** Sale editor retains A form while constructing PUT from current route B.

**Consequence:** A different owned draft is overwritten.

**Minimal correction:** Require loaded sale ID/generation match and clear old form before load.

Modules: sale. Classification: frontend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B24**.

- **Exact file/line and component:** [EditSalePage.tsx:64](../../desktop/src/renderer/features/sales/EditSalePage.tsx#L64), `EditSalePage` onSubmit; load at 23–38 and render guards at 53–62.
- **Source evidence:** Load retains `loaded`; errors/loading replace the form only when `!loaded`. Form payload/branch/key come from loaded A, but PUT uses current route `saleId`. A failed B load clears loading and suppresses the error state because A exists. No loaded-ID equality or request-generation guard exists.
- **Realistic scenario:** A clean loaded draft A is followed by same-route edit navigation to accessible DRAFT B. B load fails transiently; A's form becomes save-enabled again. Editing/saving submits A's customer/date/items/manual IDs to B. All values can be valid owned master data, so service scope/state validation accepts a full replacement of B's draft.
- **Affected data/workflow:** Another sale draft's customer, date, notes, prices, items and manual rules are replaced. This differs from R2's two-editor revision policy: the UI presents the wrong document identity even for one operator.
- **Smallest correction:** Clear loaded/form state on route/scope change, discard old responses, require loaded sale ID equals route ID before rendering/saving, and target the verified loaded ID. Preserve the existing id/updatedAt form key and busy/dirty protections. This previously reviewed Stage 2 file receives context only; this is a new sale-flow finding, not a rewrite of a previous Stage report.

### S5-C3 — Medium: HKS notification can remain eligible after local sale cancellation

Original evidence: [Stage 5:150](../review-stage-5/README.md#L150). **Root:** HKS notification eligibility/dispatch checks allocation state without current underlying Sale.status.

**Consequence:** A locally CANCELLED sale with retained confirmed allocation can still reach provider dispatch when enabled.

**Minimal correction:** Validate owned COMPLETED source at creation and final coordinated pre-send lifecycle gate, without equating local/official cancellation.

Modules: sale;hks. Classification: backend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B15**.

- **Exact file/line and method:** [HksDispatchTransactions.java:271](../../backend/src/main/java/com/halerp/backend/hks/application/HksDispatchTransactions.java#L271), `saleSourceNoLongerEligible`; creation counterpart [HksNotificationService.java:231](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java#L231), `source(SALE_KUNYE_ALLOCATION)`.
- **Source evidence:** The helper rejects missing/wrong-account/non-CONFIRMED/under-bound allocation, then returns based on binding quantity at 272–273. It never reads current Sale.status. Prepare:72 and markDispatchStarted:128 use it. SaleService.cancel:285–337 leaves HKS allocation/binding state unchanged. Explicit reverse requires a separately committed local cancellation at HksKunyeAllocationService:180–191. The dispatch helper's own comment at 249–254 states the purpose of blocking an original queued notification when its sale was subsequently cancelled.
- **Realistic scenario:** Complete a sale, confirm a fully bound regulatory allocation and approve its notification. Cancel the local sale; do not yet explicitly reverse the regulatory allocation. With the sale-specific and general write switches deliberately enabled and mappings valid, a later worker prepare/final marker still passes, and HksSubmissionWorker:41–47 calls the gateway for the cancelled sale. No concurrency interleaving is necessary. A new notification source lookup can also accept that retained confirmed allocation.
- **Affected data/workflow:** Original outbound HKS sale notification inconsistent with already reversed local stock/customer receivable. Medium; default-off outbound switch materially limits current exposure, and external delivery is not claimed observed.
- **Smallest correction:** Require a fresh owned underlying sale in COMPLETED state when admitting the sale source and at the final dispatch gate, coordinated with cancellation's sale lock. Route ineligible queued work to existing review handling. Preserve explicit regulatory reversal and network-outside-transaction design; do not automatically represent local reversal as an official HKS cancellation.

### S5-C4 — Medium: a draft settlement can confirm cancelled sale proceeds

Original evidence: [Stage 5:158](../review-stage-5/README.md#L158). **Root:** Sale-cancel hook skips DRAFT settlements and confirmation trusts stored positive claims/net without current sale eligibility.

**Consequence:** Cancelled proceeds can generate producer payable from a stale draft.

**Minimal correction:** Revalidate all claims under a coordinated sale/header locking protocol; reject stale confirmation pending visible recalculation/review.

Modules: sale;settlement;financial. Classification: backend. Migration: **NO**. Historical data: **DEFINITE_IF_AFFECTED_ROWS_EXIST**. Primary batch: **B05**.

- **Exact file/line and method:** [ProducerSettlementService.java:235](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L235), `flagForCancelledAllocations`, and [ProducerSettlementService.java:172](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L172), `confirm`.
- **Source evidence:** Cancellation passes actual allocation IDs at SaleService:330. The hook locks matching settlement headers but immediately skips every non-CONFIRMED settlement. Existing DRAFT lines/totals remain. `confirm`:165–186 neither recalculates eligible allocations nor checks their Sale.status before changing status and posting the stored net payable. Domain confirm:137–148 checks only DRAFT and positive stored gross/net. Eligibility explicitly requires COMPLETED at ProducerSettlementLineRepository:40. V50:123–139/166–182 protects snapshots/tenant scope but supplies no sale-status check on header confirmation.
- **Realistic scenario:** Complete a direct consignment sale with positive price; create a draft settlement with positive net that includes its allocations. Cancel the sale successfully. Without clicking a separate recalculation, confirm that draft settlement through the authorized confirmation endpoint. It posts a producer payable from cancelled sale proceeds and is not marked NEEDS_REVIEW, because the cancellation hook already skipped it while DRAFT.
- **Affected data/workflow:** Sale cancellation → existing settlement claim → new producer payable. A freshly recalculated/new settlement correctly excludes the sale; the defect is the retained draft's immediate confirmation, not all settlement eligibility.
- **Smallest correction:** Before confirming/posting, validate each active claim's current sale eligibility and reject stale claims with a required-recalculation response. Coordinate confirmation/cancellation locking in a documented order to close the corresponding race without introducing a sale/settlement lock inversion. Preserve manual review for already confirmed payables; no automatic producer payment reversal is assumed required.

### S5-C5 — Low: embedded e-document lookup failure hides its error and retry path

Original evidence: [Stage 5:166](../review-stage-5/README.md#L166). **Root:** Embedded invoice empty-state early return hides lookup errors and admin-only calls/actions appear for lower sale roles.

**Consequence:** 403/outage looks like absent documents and retry/admin workflow is obscured.

**Minimal correction:** Render error/retry before empty state and align section lookup/actions to existing backend role policy.

Modules: sale;einvoice. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B24**.

- **Exact file/line and component:** [SaleEInvoiceSection.tsx:81](../../desktop/src/renderer/features/einvoice/SaleEInvoiceSection.tsx#L81), `SaleEInvoiceSection`; initial state at 28 and fetch/catch at 37–44.
- **Source evidence:** The initial lookup failure sets `error` but leaves `submission === undefined`. The component returns an empty fragment before reaching its error display at 85. There is no loading failure/retry rendering for this state.
- **Realistic scenario:** An ORG_ADMIN opens a completed sale and the submission-list request fails transiently. The e-document panel disappears with no explanation/retry. A MANAGER/SALES user consistently receives the backend's ORG_ADMIN-only 403 through the same hidden path.
- **Affected workflow:** Sale detail → existing invoice visibility/routing/issuance controls; usability/contract observability only. No issuance or permission bypass follows from it.
- **Smallest correction:** Represent loading and failure separately and show a retry/error state before the early return. Gate admin-only actions/lookup against the existing role policy; do not broaden backend permissions merely to conceal the mismatch.

## Stage 6

### S6-C1 — Medium: branch-scoped financial reports omit compensations and settlement postings

Original evidence: [Stage 6:125](../review-stage-6/README.md#L125). **Root:** Branch financial scope is a source-reference whitelist that does not trace reversals or settlement branch sources.

**Consequence:** Branch receivable/payable/risk reports and their CSV/headline consumers omit valid financial effects; canonical ledger is intact.

**Minimal correction:** Attribute reversal via original movement and settlement via owned branch, preserving access and agreed opening attribution.

Modules: financial;report;settlement. Classification: backend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B30**.

- **Exact file/method:** [AdvancedReportService.java:5](../../backend/src/main/java/com/halerp/backend/report/application/AdvancedReportService.java#L5), `FINANCIAL_MOVEMENT_SCOPE`; `receivables` at 14 and `risk` at 15; branch parameterization at 16. This is a bounded reporting dependency finding, not full reporting coverage.
- **Source evidence:** Scope recognizes only four original reference types. [FinancialLedgerService.java:65](../../backend/src/main/java/com/halerp/backend/financial/application/FinancialLedgerService.java#L65) writes reversals with FINANCIAL_MOVEMENT/original UUID. Settlement ledger call at ProducerSettlementService:175–178 writes PRODUCER_SETTLEMENT/settlement UUID. Both report queries SUM only rows admitted by that scope. AccessControlService:149–165 produces a non-wide assigned-branch scope for non-ORG_ADMIN callers; ReportController:34–38/46–48 reaches these queries and exports.
- **Realistic scenario:** A branch-assigned cashier sees a 100 TL sale, then its valid cancellation. Current account is 0; branch-attributed receivables/risk report remains 100 because the -100 reversal is excluded. Separately, a 300 TL consignment payable posted by settlement is absent from that branch's payable report; a 30 TL payment is included, making the report -30 instead of 270 (and potentially hiding the party under positiveOnly). An organization-wide ORG_ADMIN report includes these types.
- **Affected data/workflow:** Report rows, totalBalance/receivableTotal, positive-only filtering and CSV reports; ledger postings themselves remain correct.
- **Smallest safe correction:** Attribute reversals through their original movement's business source; add settlement-reference branch attribution using settlement ownership/branch. Preserve current organization/assignment gates. Define organization-wide opening attribution separately rather than arbitrarily assigning it to a branch.

### S6-C2 — Low: current-account enum, labels and filters omit six valid movement types

Original evidence: [Stage 6:133](../review-stage-6/README.md#L133). **Root:** Current-account client enum/labels/options omit implemented opening and settlement movement types.

**Consequence:** Correct ledger amounts receive blank/missing labels, filters and exports.

**Minimal correction:** Cover all current backend types and safe future-value fallback.

Modules: financial;settlement;onboarding. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B32**.

- **Exact file/component:** [types.ts:6](../../desktop/src/renderer/features/currentAccounts/types.ts#L6), `FinancialMovementType`; [format.ts:9](../../desktop/src/renderer/features/currentAccounts/format.ts#L9), `movementLabels`; [AccountDetailPage.tsx:171](../../desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx#L171), `movementOptions`; table label lookup at FinancialMovementTable:13 and export lookup at AccountDetailPage:122.
- **Source evidence:** Desktop declares only eight legacy types. Backend FinancialMovementType:8–17 adds four opening types and PRODUCER_SETTLEMENT / PRODUCER_SETTLEMENT_REVERSAL; statement returns them without narrowing. Label lookup has no fallback.
- **Realistic scenario:** A producer with confirmed settlement and its reversal sees their amounts in balance/statement but empty movement badges and export labels; cannot select those types in filters. Imported customer/producer opening and correction rows have the same problem.
- **Affected balances/workflow:** Amounts remain included; statement identification, type filtering and CSV interpretation are incomplete.
- **Smallest safe correction:** Add all six backend values, explicit Turkish labels and party-appropriate options; provide a safe unknown-type fallback. No settlement calculation/UI implementation change is needed.

### S6-C3 — Medium: current-account detail can post to a route party different from the displayed party

Original evidence: [Stage 6:141](../review-stage-6/README.md#L141). **Root:** Current-account header/dialog state retains A but collection/payment request takes route party B.

**Consequence:** Both ledgers can atomically post to the wrong owned party.

**Minimal correction:** Key party/type/branch state and mutation/export dialogs to verified loaded identity.

Modules: financial;treasury. Classification: frontend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B25**.

- **Exact file/component:** [AccountDetailPage.tsx:50](../../desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx#L50), `load` through 61; `submit` at 72–77; retained render/actions at 111–114/166. App.tsx:104/106 supplies unkeyed detail components.
- **Source evidence:** Route UUID is read separately from retained party state; loading does not clear/associate party identity; overlapping loads have no request-generation check. UI still renders/action-enables an old party while loading. Submission uses current `partyId`, not a verified match to `party.id`. An already-open dialog is reset on branch change only, not party route change.
- **Realistic scenario:** Detail A is loaded, user navigates to B, and B's request is delayed, or A's earlier response resolves after B. Header/balance show A while route is B. Operator submits a collection/payment believing it applies to A; request posts to B if B is an active owned party. Backend correctly authorizes B and cannot infer the UI identity mistake.
- **Affected balances/workflow:** Wrong customer's receivable/advance or wrong producer's payable/advance, plus treasury movement and business document.
- **Smallest safe correction:** Reset party/balance/statement/dialog/cancel/export state on route/type change, ignore obsolete responses, and require loaded party UUID/type to match the current route before mutations/exports. Capture that verified identity for the pending request.

### S6-C4 — Medium: treasury detail retains actionable old accounts/transfers across routes

Original evidence: [Stage 6:149](../review-stage-6/README.md#L149). **Root:** Treasury account detail/statement and transfer detail retain old entities across route changes.

**Consequence:** Opening/status/reversal and statement/header identity can diverge and act on the wrong owned record.

**Minimal correction:** Reset/key all detail/statement/dialog state and action targets to a verified entity.

Modules: treasury. Classification: frontend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B26**.

- **Exact file/component:** [TreasuryPages.tsx:37](../../desktop/src/renderer/features/treasury/TreasuryPages.tsx#L37), detail wrapper; `TreasuryAccountDetailCore` load/toggle/actions at 39–41; [TreasuryTransferPages.tsx:10](../../desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx#L10), `TreasuryTransferDetailPage`. Routes at App.tsx:113–114 are unkeyed.
- **Source evidence:** Account/transfer loads neither clear retained entity/modal state nor ignore obsolete responses. Errors retain the old entity. Account status/opening and transfer reversal use retained `row.id`; the account statement independently takes the current route `accountId`. No loaded-route equality gate exists.
- **Realistic scenario:** Navigate account A → B while loading or after B load fails. B's statement can appear beneath A's retained header/balance and A's opening/status actions. An opening entered while examining B's statement posts to A. Transfer A → B can leave A's reverse action available after a failed/late load.
- **Affected balances/workflow:** Wrong treasury account opening/status change or wrong transfer reversal; inconsistent account header/statement identity. Backend still checks ownership/lifecycle and prevents unauthorized/duplicate movement; those protections do not correct the selected-record error.
- **Smallest safe correction:** Reset/key account/transfer detail and dialog state by route; reject stale responses; render actionable detail only for a matching loaded ID and disable actions during route loading. Ensure statement identity matches the same verified account.

### S6-C5 — Low: successful treasury opening leaves its statement unchanged

Original evidence: [Stage 6:157](../review-stage-6/README.md#L157). **Root:** Treasury opening mutation refreshes header but has no statement/summary invalidation trigger.

**Consequence:** Statement and export display stale closing balance after a correct opening.

**Minimal correction:** Invalidate/reload both statement rows and summaries after accepted mutation.

Modules: treasury. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B26**.

- **Exact file/component:** [TreasuryPages.tsx:37](../../desktop/src/renderer/features/treasury/TreasuryPages.tsx#L37), detail wrapper; opening success at 41; [TreasuryStatementSection.tsx:8](../../desktop/src/renderer/features/treasury/TreasuryStatementSection.tsx#L8), load effect dependencies.
- **Source evidence:** Opening success updates only the detail core's row and closes its dialog. Its sibling statement reloads only when accountId/applied filters/page change; no mutation revision/invalidation flows to it.
- **Realistic scenario:** Load an empty account with a zero statement; add opening 1,000 TL. Header balance becomes 1,000, but statement shows no opening movement and zero closing balance. Immediate statement export fetches new rows while using retained zero summary metadata.
- **Affected balances/workflow:** Detail/statement/CSV summary consistency after first posting; stored ledger is correct.
- **Smallest safe correction:** Publish a successful mutation revision or shared refresh callback to reload both account and statement and use freshly fetched summaries for exports.

### S6-C6 — Low: cancelled collections/payments remain offered for cancellation in filtered or paged statements

Original evidence: [Stage 6:165](../review-stage-6/README.md#L165). **Root:** Cancellation visibility infers reversal existence only from currently visible movement rows.

**Consequence:** Already-cancelled original appears cancellable if its reversal is filtered or on another page; backend rejects safely.

**Minimal correction:** Expose authoritative per-row cancellation eligibility or original reversal linkage independently of displayed page.

Modules: financial. Classification: frontend;backend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B32**.

- **Exact file/component:** [FinancialMovementTable.tsx:8](../../desktop/src/renderer/features/currentAccounts/components/FinancialMovementTable.tsx#L8), `reversed`/`cancellable`; AccountDetailPage:160 passes only the visible page.
- **Source evidence:** Cancellation availability derives exclusively from reversal IDs found in the current supplied rows. Filtering by CUSTOMER_COLLECTION / PRODUCER_PAYMENT necessarily excludes the reversal type; pagination can put the original and reversal on separate pages. No source-status/already-reversed flag is returned on the original row.
- **Realistic scenario:** Cancel a collection, then filter statement to collections. The preserved original again displays “Tahsilatı İptal Et”; request fails because the document is CANCELLED. Producer payments behave identically.
- **Affected balances/workflow:** Misleading lifecycle action and avoidable conflict; no second compensation succeeds.
- **Smallest safe correction:** Return authoritative cancellation eligibility/original reversal status per row independent of row filters/pages, and use it for action visibility. Preserve backend lock/status/unique guards.

### S6-C7 — Low: statement exports silently stop at 10,000 movements while claiming the complete period

Original evidence: [Stage 6:173](../review-stage-6/README.md#L173). **Root:** Statement export loops stop at a silent fixed page cap but continue to claim complete period totals.

**Consequence:** Large exports omit movements while displaying full summaries.

**Minimal correction:** Export every page or reject an explicit size limit without returning incomplete success.

Modules: financial;treasury. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B32**.

- **Exact file/method:** [AccountDetailPage.tsx:84](../../desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx#L84), `fetchAllMovements` loop 87–93; [TreasuryStatementSection.tsx:8](../../desktop/src/renderer/features/treasury/TreasuryStatementSection.tsx#L8), `allMovements` loop.
- **Source evidence:** Both iterate at most 100 pages of size 100 and return accumulated rows even if the last response says `last=false`. Export surfaces call these helpers with “Dönemin tüm hareketleri” and no truncation indication/error. Backend page cap is 100; no backend total-period cap exists on statements.
- **Realistic scenario:** A multi-year customer/producer or treasury statement contains 10,050 movements. PDF/CSV claims all-period rows, exports only the first 10,000, and retains full-period opening/closing summary. Missing historical amounts cannot reconcile with the claimed row set.
- **Affected balances/workflow:** Shared/exported statements and reconciliation; database balances are unchanged.
- **Smallest safe correction:** Enforce and clearly reject an explicit export limit before returning incomplete data, or page to completion under an agreed bounded-export contract. Never present silent truncation as a full statement.

### S6-C8 — Low: new treasury transfer hides account-selector request failures

Original evidence: [Stage 6:181](../review-stage-6/README.md#L181). **Root:** New transfer treasury-account lookup lacks error/loading/retry handling.

**Consequence:** Lookup failure masquerades as an empty successful selector.

**Minimal correction:** Provide guarded loading, visible error and retry.

Modules: treasury. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B39**.

- **Exact file/component:** [TreasuryTransferPages.tsx:9](../../desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx#L9), `NewTreasuryTransferPage` account-loading effect.
- **Source evidence:** `treasuryApi.list(...).then(setAccounts)` has no catch/loading/error assignment. `accounts` starts empty; only save/submit failures set the displayed error. No selector-load retry is supplied.
- **Realistic scenario:** Account list request fails due to a temporary connection failure or backend error. Transfer form appears with empty selectors and no error; operator cannot distinguish failure from absence of accounts or recover in the page.
- **Affected balances/workflow:** Transfer creation blocked without actionable explanation; no ledger mutation.
- **Smallest safe correction:** Handle the selector promise with loading/error state and retry; disable submission until options load successfully.

## Stage 7

### S7-C1 — Medium: NEEDS_REVIEW reversal conflicts with the database state constraint

Original evidence: [Stage 7:168](../review-stage-7/README.md#L168). **Root:** NEEDS_REVIEW reversal preserves review evidence but surviving V50 CHECK permits that metadata only in NEEDS_REVIEW.

**Consequence:** Reversal flush fails and fully rolls back before claim release/financial compensation; recovery is blocked, not partially posted.

**Minimal correction:** Add a forward constraint/lifecycle correction preserving paired review evidence on REVERSED history.

Modules: settlement;financial. Classification: backend;schema. Migration: **YES**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B06**.

- **Class/method and exact locations:** [ProducerConsignmentSettlement.reverse:158](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerConsignmentSettlement.java#L158); [ProducerSettlementService.reverse:201](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L201); [V50 ck_pcs_review:107](../../backend/src/main/resources/db/migration/V50__phase_5f_producer_consignment_settlement.sql#L107).
- **Evidence:** `flagNeedsReview` populates reviewReason/flaggedForReviewAt (175–177). Reverse sets status/actor/time/reason (158–161) without clearing them. SQL requires both null whenever status is not NEEDS_REVIEW. Service flushes that contradictory header before deactivating lines or reversing the payable.
- **Scenario:** Confirm an icmal containing a consignment sale, cancel that sale, then use the advertised Tersine Al action. The status update fails its CHECK constraint, every attempt rolls back, and the producer payable/claims remain active.
- **Affected data/workflow:** Manual resolution after cancellation of settled sales; producer payable cannot be compensated by the supported review-reversal path. Severity is Medium because it blocks correction but does not partially write or silently corrupt the ledger.
- **Smallest safe correction:** Add a **new Flyway migration** aligning ck_pcs_review with permitted NEEDS_REVIEW → REVERSED history, allowing preserved paired review metadata in REVERSED while retaining state/confirmation/reversal invariants. Preserve review history. Do not edit applied V50 or simply discard review information without an agreed audit/archive design.

### S7-C2 — Medium: settlement route and preview changes leave old entities actionable

Original evidence: [Stage 7:176](../review-stage-7/README.md#L176). **Root:** Settlement detail actions and eligibility preview are not keyed to current settlement/producer/branch/cutoff identity.

**Consequence:** Operator may confirm/reverse a wrong record or create against a context different from the preview.

**Minimal correction:** Guard loaded ID and all preview criteria; reset dialogs and late responses on any context change.

Modules: settlement. Classification: frontend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B27**.

- **Components and exact locations:** [ProducerSettlementDetailPage.load:118](../../desktop/src/renderer/features/settlement/SettlementPages.tsx#L118), [execute:158](../../desktop/src/renderer/features/settlement/SettlementPages.tsx#L158), [ProducerSettlementListPage.loadPreview:51](../../desktop/src/renderer/features/settlement/SettlementPages.tsx#L51), create at 66, and [unkeyed App routes:107](../../desktop/src/renderer/App.tsx#L107).
- **Evidence:** Detail route changes do not clear row/action/reason, set loading true, or reject obsolete responses; mutations use retained `row.id` without matching settlementId/producerId. A pending action can outlive a route change. List preview is not invalidated on producer/global branch change; its late response is not keyed to context. Create uses the current producer/branch instead of the displayed preview context.
- **Scenario:** Open DRAFT A, navigate to DRAFT B while B loads or fails, and click confirm on the retained A. Request confirms A while the route identifies B. Alternatively open A's confirmation, navigate to B, let B replace row, and submit the still-open action: B is confirmed using an action initiated for A. In the new flow, a preview for branch A can remain while creation claims fresh branch B allocations.
- **Affected data/workflow:** Wrong icmal confirmation/reversal/deduction/recalculation or misleading producer/branch draft creation. Organization/branch authorization remains effective; this is an entity-identity/UI integrity failure, not cross-tenant authorization bypass.
- **Smallest safe correction:** Reset/key route-owned state, cancel or reject late responses, and gate every action on loaded identity matching current route/producer. Key eligible previews by producer+branch+cutoff and invalidate on each change. Bind confirmation target/context at dialog opening and block navigation/pending mutations as appropriate; do not allow a stale response to restore actionability.

### S7-C3 — Low: expected settlement validation failures become unexpected HTTP 500 errors

Original evidence: [Stage 7:184](../review-stage-7/README.md#L184). **Root:** Expected settlement lifecycle/amount violations use generic exceptions and incomplete explicit boundary validation.

**Consequence:** Valid negative/zero draft outcomes or invalid inputs surface generic 500s; failed writes are safe.

**Minimal correction:** Use typed controlled validation errors and matching DTO/domain limits with actionable UI feedback.

Modules: settlement. Classification: backend;frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B34**.

- **Class/method and exact locations:** [ProducerConsignmentSettlement.confirm:139](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerConsignmentSettlement.java#L139), [service.confirm:172](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L172), [GlobalExceptionHandler.handleUnexpected:407](../../backend/src/main/java/com/halerp/backend/shared/api/GlobalExceptionHandler.java#L407), [detail confirm button:172](../../desktop/src/renderer/features/settlement/SettlementPages.tsx#L172).
- **Evidence:** Empty gross and zero/negative net throw plain IllegalStateException. No settlement service translation or specific global handler covers that exception; the generic handler returns 500/UNEXPECTED_ERROR. UI enables Onayla for any DRAFT. Out-of-range create commission similarly throws plain IllegalArgumentException; PUT instead reaches SQL bound rejection.
- **Scenario:** Create a valid draft with commission rate 100%, leaving net 0, then press Onayla. The predictable refusal is presented as an unexpected failure with retry/support reference, without the domain's reduce-commission/deduction explanation.
- **Affected data/workflow:** Draft validation/confirmation feedback. Transaction rollback preserves claims/ledger/status; no invalid payable is posted.
- **Smallest safe correction:** Use the existing typed settlement validation/state exception for known user-correctable failures and apply matching create/update DTO/domain bounds. Disable/explain nonconfirmable totals in UI. Do not globally turn every IllegalStateException into a client error, since unexpected invariants should remain server errors.

### S7-C4 — Low: material draft changes and deduction removal omit required audit records

Original evidence: [Stage 7:192](../review-stage-7/README.md#L192). **Root:** Draft settlement update/recalculate/deduction removal omit critical audit calls.

**Consequence:** Changes to producer payable inputs lose operator/change history.

**Minimal correction:** Audit bounded before/after input changes in the same transaction; preserve disposable draft semantics.

Modules: settlement;audit. Classification: backend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B34**.

- **Class/method and exact locations:** [updateDraftAndRecalculate:116](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L116), recalculate at 128, [removeDeduction:152](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L152); requirement [analysis:234](../domain/TRADER_COMMISSION_AGENT_ANALYSIS.md#L234) and root AGENTS.md critical producer-settlement change rule.
- **Evidence:** These complete mutation methods update inputs/claims/totals or delete a deduction and return without AuditService.record. Their helpers (269–295) also do not audit. CREATE, deduction addition, CONFIRM, review flag and REVERSE do explicitly audit. Draft line/deduction deletions erase the removed data; version/updatedAt do not preserve actor or old values.
- **Scenario:** An administrator changes commission/cutoff through PUT or removes a contractual expense in the UI, recalculates, and later confirms. The final snapshot exists, but the mandated audit trail cannot establish the earlier material change/removal or its actor.
- **Affected data/workflow:** Settlement adjustment accountability and reconstruction of draft calculation decisions. Low because these are unposted draft changes, not missing financial reversal history.
- **Smallest safe correction:** Record transaction-bound audit entries for input changes, deduction removal and recalculation, with useful before/after input/amount/claim summaries and removed deduction identity. Preserve existing transaction rollback semantics; no need to prohibit legitimate disposable draft lines.

### S7-C5 — Low: settlement entry and draft controls expose an admin-only backend to broader roles

Original evidence: [Stage 7:200](../review-stage-7/README.md#L200). **Root:** Settlement links and mutation controls are visible to roles rejected by existing ORG_ADMIN API policy.

**Consequence:** Operators reach unusable 403 actions; backend authorization remains intact.

**Minimal correction:** Align routes/links/buttons to the established admin policy.

Modules: settlement;financial. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B46**.

- **Components/class and exact locations:** [AccountDetailPage İcmaller link:114](../../desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx#L114); [new settlement action:79](../../desktop/src/renderer/features/settlement/SettlementPages.tsx#L79), draft recalc at 171/deduction controls at 193–200; [ProducerSettlementController:22](../../backend/src/main/java/com/halerp/backend/settlement/api/ProducerSettlementController.java#L22).
- **Evidence:** The financial producer account is available to ORG_ADMIN/MANAGER/CASHIER ([Stage 6 record](../review-stage-6/README.md#L67)). İcmaller and the new form are not admin-gated; only confirm/reverse use the owned admin predicate. All settlement endpoints, including history and eligibility, require ORG_ADMIN.
- **Scenario:** A branch-authorized cashier follows the producer account's İcmaller link. History and preview return 403, while the page still presents Yeni İcmal and form controls for operations that the backend forbids.
- **Affected data/workflow:** Producer current-account navigation and settlement discoverability/action feedback. Backend authorization remains correct; no privilege escalation is established.
- **Smallest safe correction:** Align entry, route access and all action visibility with the existing ORG_ADMIN policy. If broader settlement read access is intended, approve that policy separately and implement matching scoped backend read rules; do not infer it by weakening controller authorization.

### S7-C6 — Low: settlement unit prices hide supported decimal precision

Original evidence: [Stage 7:208](../review-stage-7/README.md#L208). **Root:** Settlement uses two-decimal money formatting for a four-decimal unit price.

**Consequence:** Displayed line arithmetic appears inconsistent with correctly computed gross.

**Minimal correction:** Use existing unit-price precision formatter.

Modules: settlement. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B46**.

- **Components and exact locations:** [preview unit price:92](../../desktop/src/renderer/features/settlement/SettlementPages.tsx#L92), [detail line price:186](../../desktop/src/renderer/features/settlement/SettlementPages.tsx#L186); [shared formatMoney:6](../../desktop/src/renderer/shared/format.ts#L6); [line snapshot:53](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerSettlementLine.java#L53).
- **Evidence:** Both tables call two-decimal formatMoney for unitPrice, although sale input and the persisted settlement snapshot support four decimals. The existing formatUnitPrice supports up to four decimals.
- **Scenario:** An allocation of quantity 100 at unit price 1.2345 has gross 123.45. UI shows unit price 1.23, so multiplying the displayed inputs suggests 123.00 and obscures the calculation basis.
- **Affected data/workflow:** Eligible-sale preview and immutable settlement line explanation. Persisted gross/net and ledger amount are unchanged/correct under the implemented formula.
- **Smallest safe correction:** Use shared formatUnitPrice in both settlement tables; retain formatMoney for gross, commission, deductions and net.

## Stage 8

### S8-C1 — Medium: disabled sale notification blocks enabled incoming dispatch on its account

Original evidence: [Stage 8:247](../review-stage-8/README.md#L247). **Root:** Worker candidate and earlier-notification ordering queries include SALE work that the active sale gate prohibits.

**Consequence:** A due disabled sale notification blocks later eligible incoming work on the account.

**Minimal correction:** Apply source/write eligibility to candidate and predecessor predicates without enabling sale writes.

Modules: hks. Classification: backend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B16**.

- **Exact location / method:** [HksNotificationRepository.java:39](../../backend/src/main/java/com/halerp/backend/hks/persistence/HksNotificationRepository.java#L39), `claimCandidates`; [HksDispatchTransactions.java:50](../../backend/src/main/java/com/halerp/backend/hks/application/HksDispatchTransactions.java#L50), `claimEligible`; [HksNotificationService.java:117](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java#L117), `approve`.
- **Concrete evidence:** The candidate query requires no earlier due READY/RETRY_WAIT notification on the same account, regardless of source type. The service then skips the chosen SALE candidate when saleDispatchEnabled=false, leaving it READY/RETRY_WAIT. Approval does not require that flag. [HksWriteProperties:13](../../backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteProperties.java#L13) expressly supports general incoming dispatch while the independent sale switch is off.
- **Realistic scenario:** An enabled READ_WRITE account has an older approved SALE command and a newer approved GOODS_RECEIPT command. Global dispatch/transport are enabled, sale dispatch remains off. Every poll selects/skips the sale; the incoming command is excluded by the earlier-command subquery and never advances.
- **Affected workflow/data:** Incoming remote notification queue liveness on that account; no prohibited sale write is needed to demonstrate the block. The supported incoming-only configuration fails.
- **Smallest safe correction:** Pass source eligibility into candidate selection and its earlier-command exclusion predicate, so a disabled SALE command cannot block an eligible incoming command. Preserve the sale kill switch at claim and marker. Do not fix starvation by sending the disabled sale or weakening account ordering for eligible commands.

### S8-C2 — Medium: converted/cancelled incoming drafts still permit child evidence mutation

Original evidence: [Stage 8:255](../review-stage-8/README.md#L255). **Root:** Inbound child verify/enrichment methods lock parent but do not reject its terminal converted/cancelled lifecycle.

**Consequence:** Stored HKS proof can change after its local receipt snapshot is frozen.

**Minimal correction:** Check terminal parent state before mutations and again after remote enrichment before persistence.

Modules: hks;receiving. Classification: backend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B17**.

- **Exact location / method:** [InboundShipmentWorkflowService.java:160](../../backend/src/main/java/com/halerp/backend/hks/application/InboundShipmentWorkflowService.java#L160), `verifyLine`; [same file:194](../../backend/src/main/java/com/halerp/backend/hks/application/InboundShipmentWorkflowService.java#L194), `attachEnrichment`; [InboundShipmentLine.java:68](../../backend/src/main/java/com/halerp/backend/hks/domain/InboundShipmentLine.java#L68), `verify`.
- **Concrete evidence:** Both paths lock/own the header but omit its terminal-state guard before modifying children. `verify` overwrites measurements/actor/time without testing parent status; enrichment can append sources/lines and resolve products. `refreshStatus` returns for terminal drafts at [Workflow:354](../../backend/src/main/java/com/halerp/backend/hks/application/InboundShipmentWorkflowService.java#L354), so the header remains terminal. [InboundShipmentDraft:128](../../backend/src/main/java/com/halerp/backend/hks/domain/InboundShipmentDraft.java#L128) rejects terminal edits for other mutations, establishing the intended local freeze. [V42:270](../../backend/src/main/resources/db/migration/V42__hks_phase_3_incoming_goods.sql#L270) checks child tenant scope, not terminal parent immutability; no later HKS guard was found.
- **Realistic scenario:** Verify 10 units and convert to a local receipt draft containing 10. An authorized API caller later PUTs acceptedQuantity=20 with a valid discrepancy reason. Verification succeeds and historical proof now says 20, while the converted receipt still says 10 and the header still says CONVERTED. Enrichment can similarly alter its product/source evidence after conversion; cancelled drafts can also be changed.
- **Affected workflow/data:** Incoming verification/conversion provenance and retained audit meaning; it does not automatically add another inventory movement, but the evidence supporting the local receipt can diverge.
- **Smallest safe correction:** Enforce terminal-parent edit rejection under the header lock before every child mutation. Enrichment should preflight terminal state before its remote READ and recheck under lock before attachment. Preserve immutable observations/history; do not delete evidence. A new migration can add defensive child guards if desired; never edit V42.

### S8-C3 — Medium: in-hall rüsum classification uses an unpopulated dataset and treats absence as outside-hall proof

Original evidence: [Stage 8:263](../review-stage-8/README.md#L263). **Root:** Rüsum hall classification reads a non-populated dataset name and treats missing evidence as outside-hall.

**Consequence:** The wrong configured local rate/classification is selected without verification; statutory values are not certified.

**Minimal correction:** Use canonical verified persisted location evidence; classify unknown as review rather than false.

Modules: hks. Classification: backend. Migration: **CONDITIONAL**. Historical data: **DEFINITE_IF_AFFECTED_ROWS_EXIST**. Primary batch: **B18**.

- **Exact location / method:** [HksRusumCalculationService.java:176](../../backend/src/main/java/com/halerp/backend/hks/application/HksRusumCalculationService.java#L176), `calculate`; [HksOperation.java:23](../../backend/src/main/java/com/halerp/backend/hks/integration/contract/HksOperation.java#L23); [HksReferenceService.java:79](../../backend/src/main/java/com/halerp/backend/hks/application/HksReferenceService.java#L79), dataset validation.
- **Concrete evidence:** Calculation queries literal dataset `HAL_ICI_ISYERI`, then selects OUTSIDE_HALL when no row exists. The actual operation identifies dataset `HAL_ICI_ISYERLERI` and is READ, not REFERENCE. Reference sync rejects non-REFERENCE operations; ReadQueryService returns/audits workplace rows without writing cache, and [WorkplaceVerificationService:41](../../backend/src/main/java/com/halerp/backend/hks/application/HksWorkplaceVerificationService.java#L41) writes mapping evidence only. No production writer/seed populates the requested singular dataset. The calculator's fail-closed contract says unresolved material inputs require review.
- **Realistic scenario:** An operator remotely observes/verifies an in-hall workplace and creates an approved branch mapping. A taxable sale with a positive price reaches calculation. Despite that observed workplace, the lookup is empty and chooses OUTSIDE_HALL. Using V49's local seeded schedules, a 1,000.00 basis selects 20.00 instead of the configured IN_HALL 10.00; an unknown location also receives a calculated outside amount rather than review.
- **Affected workflow/data:** Local rüsum location/rate/amount snapshot for taxable SALE notifications. This establishes wrong selection relative to repository configuration, **not that either statutory percentage is legally correct**, and it does not establish an actual remote charge/payment.
- **Smallest safe correction:** Use canonical typed, persisted verified location evidence with a complete supported population path. Unknown location must produce NEEDS_REVIEW. Merely correcting singular/plural cannot fix the READ-versus-cache separation. Preserve existing assessment history; use an audited correction/new migration if schema changes are needed.

### S8-C4 — Medium: a sale notification can report a different approved product from the goods actually consumed

Original evidence: [Stage 8:271](../review-stage-8/README.md#L271). **Root:** Approved notification/reservation mapping is not cross-checked against actual consumed sale product/variant/unit identity.

**Consequence:** An internally approved mapping may describe a different product despite matching submitted IDs/quantity.

**Minimal correction:** Validate official product/cins/unit evidence against actual source/binding; unresolved mapping requires review.

Modules: hks;sale. Classification: backend. Migration: **NO**. Historical data: **DEFINITE_IF_AFFECTED_ROWS_EXIST**. Primary batch: **B19**.

- **Exact location / method:** [HksNotificationService.java:72](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java#L72), `create`; [same file:228](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java#L228), `source`; [same file:251](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java#L251), `validateProductMapping`. Earlier compatibility gaps occur at [HksLotAssociationService:74](../../backend/src/main/java/com/halerp/backend/hks/application/HksLotAssociationService.java#L74) and [HksKunyeAllocationService:96](../../backend/src/main/java/com/halerp/backend/hks/application/HksKunyeAllocationService.java#L96).
- **Concrete evidence:** SALE source validation checks allocation status/account/full bindings/exact quantity. Product validation checks that payload external IDs equal the chosen APPROVED mapping; it never compares the mapping's official product/variant with the allocation SaleItem.product official identity. Association/reservation check local quantity/unit/ownership but do not establish remote product/cins/unit compatibility. V47 validates the actual physical chain and local unit, while V48 does not add the missing product comparison. [HKS_KUNYE_MODEL:165](../domain/HKS_KUNYE_MODEL.md#L165) explicitly requires product/cins/unit-compatible regulatory binding; [Product:34](../../backend/src/main/java/com/halerp/backend/product/domain/Product.java#L34) supplies the actual official variant identity.
- **Realistic scenario:** A completed tomato sale consumes 10 KG and has a properly CONFIRMED/bound tomato regulatory allocation. The organization also has an approved cucumber mapping. Notification creation selects that cucumber mapping and a cucumber payload with quantity 10 and matching external IDs. Current checks accept it; unchanged mapping/quantity/binding checks permit approval and dispatch when switches are enabled, although physical evidence is for tomatoes. No cross-tenant ID or malicious provider behavior is needed.
- **Affected workflow/data:** Sale → künye → outgoing product provenance; remote command describes the wrong consumed product. Wrong compatible-looking unit/association choices are also not reliably proven by the current chain.
- **Smallest safe correction:** Validate the chosen mapping against the actual sale product's official product/variant and establish explicit supported HKS unit compatibility against source/künye evidence before command creation. Enforce corresponding compatibility when associating/reserving, or reject/review missing evidence. Never guess external unit meanings or authorize name matching. Preserve the actual consumed-lot binding and immutable prior commands.

### S8-C5 — Medium: replacement of an unsent command can retain a rüsum snapshot from materially different inputs

Original evidence: [Stage 8:279](../review-stage-8/README.md#L279). **Root:** Existing per-allocation rüsum assessment is reused despite materially changed inputs on an unsent replacement.

**Consequence:** Frozen exemption/rate/base can contradict the replacement payload.

**Minimal correction:** Compare immutable assessment provenance and reject changed inputs unless an explicit audited supersession contract exists.

Modules: hks. Classification: backend. Migration: **CONDITIONAL**. Historical data: **DEFINITE_IF_AFFECTED_ROWS_EXIST**. Primary batch: **B20**.

- **Exact location / method:** [HksRusumCalculationService.java:86](../../backend/src/main/java/com/halerp/backend/hks/application/HksRusumCalculationService.java#L86), `assessNewAllocationNotification`; [HksNotificationService.java:81](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java#L81), `create`; [same file:132](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java#L132), `cancel`; [V48:120](../../backend/src/main/resources/db/migration/V48__hks_phase_5d_sale_notification_source.sql#L120).
- **Concrete evidence:** The partial notification index permits a new version after CANCELLED_BEFORE_SEND. Command identity/replay validation is version-specific, so the replacement can carry different notification type, workplace or analysis inputs. The calculator unconditionally returns the existing allocation assessment, without comparing those inputs. Calculation explicitly derives taxable/exempt classification from notificationTypeId at [Calculator:146](../../backend/src/main/java/com/halerp/backend/hks/application/HksRusumCalculationService.java#L146). Recompute rejects CALCULATED/NOT_APPLICABLE at [Calculator:123](../../backend/src/main/java/com/halerp/backend/hks/application/HksRusumCalculationService.java#L123). One-per-allocation uniqueness is intentional; unchanged calculation inputs across replacement are not enforced.
- **Realistic scenario:** Version 1 uses an observed notification type administratively classified EXEMPT_EXPORT and creates NOT_APPLICABLE. It is cancelled before any send. Version 2 for the same allocation uses another observed type classified TAXABLE. It is a valid new command, yet returns/reuses the exemption assessment; the supported recompute endpoint cannot correct NOT_APPLICABLE. This example uses local configured classifications, not an assertion about official type numbers or exemptions.
- **Affected workflow/data:** New immutable outgoing payload and linked local rüsum classification/calculation can contradict each other; subsequent official evidence can attach to that stale local snapshot. No duplicate current-account payment is claimed.
- **Smallest safe correction:** Retain one-per-allocation/history, but reject replacement commands when material calculation inputs differ from frozen assessment provenance until an explicit audited correction/supersession contract exists. Persist/compare a provenance identity if needed through a new migration. Same-input retransmissions must continue to reuse the assessment; do not blindly recompute settled historical values or edit V49.

### S8-C6 — Medium: incoming draft selection retains another draft's producer override and branch/account context

Original evidence: [Stage 8:287](../review-stage-8/README.md#L287). **Root:** Incoming draft producer override and branch/account state persist across selected draft/context changes.

**Consequence:** B can be resolved/converted using A producer override while satisfying ordinary tenant checks.

**Minimal correction:** Reset context-owned overrides and guard loaded identity and request generation.

Modules: hks;producer;receiving. Classification: frontend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B28**.

- **Exact location / component:** [HksIncomingPage.tsx:38](../../desktop/src/renderer/features/hks/HksIncomingPage.tsx#L38), page-level producerId; [same file:60](../../desktop/src/renderer/features/hks/HksIncomingPage.tsx#L60), `update`; [same file:75](../../desktop/src/renderer/features/hks/HksIncomingPage.tsx#L75), `refreshDraft`; [same file:154](../../desktop/src/renderer/features/hks/HksIncomingPage.tsx#L154) and [159](../../desktop/src/renderer/features/hks/HksIncomingPage.tsx#L159), detail input/action. Backend consumer: [Workflow:290](../../backend/src/main/java/com/halerp/backend/hks/application/InboundShipmentWorkflowService.java#L290), `resolveParty`.
- **Concrete evidence:** producerId and other draft inputs are shared page state. Loading another draft sets draft without resetting the producer override. Select/action use `producerId || draft.producerId`, giving retained state precedence over the new persisted producer. Branch/organization effects at 47–56 neither clear the active draft nor guard response identity; account observation loads likewise have no sequence guard. Explicit producer selection is intentionally accepted as MATCHED if organization-owned.
- **Realistic scenario:** On draft A choose Alice as producer. Open draft B, whose persisted producer is Bob, then use “Eşleştirmeleri Kontrol Et” as a normal refresh. Retained Alice is sent for B and replaces Bob; conversion can create B's receipt under Alice. Switching branch can also leave a prior draft visible/actionable while new lists load, and late responses can reintroduce old context.
- **Affected workflow/data:** Incoming producer ownership and receipt/consignment linkage; this can affect later producer payable/settlement ownership. Server tenant guards remain effective, but cannot identify a wrong same-organization producer chosen by stale UI state.
- **Smallest safe correction:** Key/reset draft-owned form state by draft ID and context; initialize producer from the loaded entity rather than a prior draft override. Clear selected entity/observation IDs on branch/account/organization change and reject late responses by request identity. Capture target ID/context for mutations and prevent switching/editing relevant selectors while their mutation is pending.

### S8-C7 — Low: notification attempt history and safe-retry visibility can belong to a different selected command

Original evidence: [Stage 8:295](../review-stage-8/README.md#L295). **Root:** Notification attempt proof remains from a different selection across detail request reordering.

**Consequence:** UI presents wrong retry/reconciliation proof; backend still rejects an unsafe retry.

**Minimal correction:** Key attempt state and latest response to the selected notification.

Modules: hks. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B38**.

- **Exact location / component:** [HksNotificationQueuePage.tsx:57](../../desktop/src/renderer/features/hks/HksNotificationQueuePage.tsx#L57), selection effect; [same file:43](../../desktop/src/renderer/features/hks/HksNotificationQueuePage.tsx#L43), lastAttempt; [same file:131](../../desktop/src/renderer/features/hks/HksNotificationQueuePage.tsx#L131), retry action.
- **Concrete evidence:** A nonempty selectedId launches `notificationAttempts(...).then(setAttempts)` without clearing previous attempts, tagging their owner or guarding late responses. Actions also reload the closure-captured selectedId at line 66 while row selection remains available. Retry visibility uses attempts.at(-1) without confirming its notification identity.
- **Realistic scenario:** Select failed A with NOT_SENT history, then failed/review B with uncertain delivery. While B loads, or after A's slower response arrives, A's history appears under B and offers “Güvenli Yeniden Onayla”. [NotificationService:146](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java#L146) correctly fetches B's actual latest attempt and rejects an unsafe retry, so duplicate remote submission is **not** confirmed from this UI bug.
- **Affected workflow/data:** Misleading delivery proof, history and enabled retry action; avoid overstating it as backend idempotency failure.
- **Smallest safe correction:** Store owner ID with attempts, clear/show loading on selection changes and ignore stale results. Derive retry visibility only from loaded proof for the selected command; block action/selection conflicts until the current request resolves. Preserve the backend proof check.

### S8-C8 — Low: late read results are displayed/exported under a different account or query selection

Original evidence: [Stage 8:303](../review-stage-8/README.md#L303). **Root:** Read-only HKS results and export labeling are not keyed to current account/query criteria.

**Consequence:** Old account results appear/export beneath new criteria.

**Minimal correction:** Guard latest request criteria and derive export identity from accepted result context.

Modules: hks. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B38**.

- **Exact location / component:** [HksReadOnlyPage.tsx:82](../../desktop/src/renderer/features/hks/HksReadOnlyPage.tsx#L82), `sync`; [same file:95](../../desktop/src/renderer/features/hks/HksReadOnlyPage.tsx#L95), `query`; [same file:112](../../desktop/src/renderer/features/hks/HksReadOnlyPage.tsx#L112), account selector; [same file:156](../../desktop/src/renderer/features/hks/HksReadOnlyPage.tsx#L156), CSV filename.
- **Concrete evidence:** Results are committed after await without checking the captured account/dataset/query against current state. Account selection stays enabled during busy and clears results only at selection time; the old response can repopulate them. Query selector changes do not clear prior results, and export filename uses current queryType rather than result.queryType.
- **Realistic scenario:** Start a query for account A, select B before it completes, and receive A's rows beneath B's account context. Or view one query's rows, select another query type and export the old rows using the new type's filename.
- **Affected workflow/data:** Read evidence/account context and CSV identity. No cross-organization backend disclosure or remote write is established.
- **Smallest safe correction:** Capture a request key including account/query/dataset/parent/criteria; discard outdated responses and clear dependent result state. Either disable relevant selectors while pending or cancel/supersede the request. Derive export identity from the returned result and its captured account context.

## Stage 9

### S9-C1 — High: provider session reuse crosses organization/account and credential boundaries

Original evidence: [Stage 9:203](../review-stage-9/README.md#L203). **Root:** Singleton Izibiz sessions are keyed only by username; trusted org/account, credential revision and endpoint are absent and rotation does not invalidate.

**Consequence:** An owned second account with the same username can reuse another account bearer before its password is authenticated; all session-backed operations are affected.

**Minimal correction:** Propagate trusted scope into session keys, invalidate rotated generations and isolate concurrent login/401/expiry; clear legacy in-memory cache on rollout.

Modules: einvoice. Classification: backend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B03**.

- **Exact site/class/method:** [IzibizSessionCache.java:31](../../backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSessionCache.java#L31), `getOrLogin`; map declaration:22, hit return:34. [IzibizEInvoiceAdapter.java:86](../../backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizEInvoiceAdapter.java#L86), `withSession`, passes only username as key. Explicit login:19 also puts under username. [EInvoiceAccountService.java:73](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceAccountService.java#L73), `rotateCredentials`, changes encrypted credentials/revision without cache invalidation.
- **Concrete evidence:** A valid cached entry is returned before invoking the fresh-login supplier. The singleton map key contains no current organization, account UUID, credential revision, endpoint or password identity. The provider port passes credentials alone. Account creation/rotation permits each organization admin to configure a username/password pair; local account tenant checks do not affect cache lookup.
- **Realistic scenario:** Organization A successfully logs in with username U, warming a bearer token. Organization B configures its own permitted account with the same U and a different/invalid password. B's registry/status/send operation can obtain A's token without authenticating B's password. Source proves bearer reuse, including the wrong-account authentication bypass; it does **not** establish what records the provider would return or whether a particular remote mutation would be accepted. A same-username password rotation also continues using the old bearer until TTL/provider rejection or explicit connection login.
- **Affected workflow/data:** Every session-based provider read/write, tenant/provider authorization isolation and credential rotation. High because a tenant-controlled account can borrow another tenant's authenticated context. ORG_ADMIN and deployment default-off restrict reachability but do not isolate sessions after normal integration enablement.
- **Smallest safe correction:** Carry trusted organization/account UUID and credential revision/provider scope into the provider context and cache key; invalidate that account's prior sessions on rotation and as required by disable policy. Avoid raw passwords as keys. Preserve per-scope TTL and add per-scope single-flight login if required. Sharing one provider account across organizations must be explicit policy, not accidental username collision.

### S9-C2 — Medium: sale issuance does not atomically reserve the sale or current lifecycle

Original evidence: [Stage 9:211](../review-stage-9/README.md#L211). **Root:** Sale status/latest submission read and pending creation are not one locked reservation; V53 sale index is not active-sale uniqueness.

**Consequence:** Simultaneous issue requests can create/send separate legal identities for one sale, and cancellation can pass the unchecked reservation window.

**Minimal correction:** Reserve under owned sale lock with all-active check and stable request identity; add agreed active-sale uniqueness after duplicate reconciliation; keep network outside.

Modules: einvoice. Classification: backend;schema. Migration: **CONDITIONAL**. Historical data: **DEFINITE_IF_AFFECTED_ROWS_EXIST**. Primary batch: **B11**.

- **Exact site/class/method:** [SaleEInvoiceIssuanceService.java:64](../../backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java#L64), `issue`; unlocked sale read:104 and latest-submission check:70. [EInvoiceSubmissionWriter.java:31](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java#L31), `createPending`, checks number only at36 and commits at42–50. [EInvoiceSubmissionRepository.java:17](../../backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceSubmissionRepository.java#L17) has an unlocked latest lookup; its pessimistic lock applies only to an existing submission UUID at19. [V53:18](../../backend/src/main/resources/db/migration/V53__einvoice_sale_routing_phase_2.sql#L18) is a nonunique sale index; tenant trigger:23 does not check sale status.
- **Concrete evidence / complete interleaving:** A and B read the same owned COMPLETED sale and both pass the absent-active-submission check before either inserts. Neither caller owns a sale lock/transaction spanning this check and reservation. Counter allocation, when executed, can return distinct numbers N1/N2; two random UUIDs and distinct numbers satisfy all insert constraints. Each writer checks only its own number and can commit a different PENDING row for the same sale. Each then independently reaches provider send. There is no source uniqueness/reservation that makes the second caller discover the first. This is a missing intended single-active-sale-document guard, not an assertion that runtime tests have observed two accepted invoices. Allocator transaction uncertainty remains R1 and does not supply a sale guard.
- **Additional lifecycle evidence:** Cancellation locks sale in [SaleService.java:286](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L286). An issue call can pass COMPLETED, pause during registry work, then resume after cancellation committed; pending writer/provider do not lock/recheck current sale status. SQL accepts the same-tenant CANCELLED sale reference. The entrypoint's own COMPLETED-only contract is therefore vulnerable to stale state.
- **Realistic scenario:** Two authorized requests/repeated submissions overlap while registry lookup is delayed. Both can reserve/send distinct legal documents for one sale; or an already-started issue can continue after operational cancellation. Default-off transport limits remote execution until configured, but no local per-sale exclusion appears when enabled.
- **Affected workflow/data:** Duplicate sale document associations/submissions and issue-time sale lifecycle integrity. This **promotes the per-sale atomicity portion of Stage 5 S5-R4**; it is one finding, not a duplicate entry for the prior risk.
- **Smallest safe correction:** A short owned-sale locking transaction must revalidate current lifecycle and reserve one active submission/request identity, checking all active rows rather than only a latest row. Allocate identity and create pending state under a defined transaction. Add a **new** active-sale uniqueness migration if that is the contract, after historical duplicate reconciliation. Perform routing/provider network work outside critical transactions with an explicit reservation/state policy for cancellation and retries. Do not hold sale/stock locks across a provider call.

### S9-C3 — Medium: supplied document identity/content is not bound to the sale or generated submission

Original evidence: [Stage 9:220](../review-stage-9/README.md#L220). **Root:** Externally supplied UBL is unbound to locally allocated identity/sale metadata; archive actual returned identity is discarded.

**Consequence:** HAL can associate/cancel/status a legal document whose identity/content differs from its recorded sale document.

**Minimal correction:** Define external-document binding contract, securely validate bounded content and retain/adopt actual legal identity before provider write.

Modules: einvoice. Classification: backend. Migration: **NO**. Historical data: **DEFINITE_IF_AFFECTED_ROWS_EXIST**. Primary batch: **B12**.

- **Exact site/class/method:** [SaleEInvoiceIssuanceService.java:76](../../backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java#L76), `issue`, only decodes content; allocates new number/random UUID at90–94 without parsing/rewriting that content. [EInvoiceSubmissionService.java:75](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java#L75), `issue`, discards returned archive invoiceId and stores only WEB_KEY. [IzibizSoapEnvelopeWriter.java:74](../../backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSoapEnvelopeWriter.java#L74), `writeArchiveInvoiceExtended`, sends raw content and archive flags, **not** generated number/UUID/sender/customer metadata. The adapter retains provider invoiceId at55–58, so it is lost at the application boundary.
- **Concrete evidence:** The caller prepares XML before HAL allocates number and random UUID. No secure XML/ZIP extraction or sale/type/identity/amount comparison exists. EARSIV records those newly generated values locally even though they are absent from the actual archive submission. Later status query/cancellation uses the stored UUID/number, not parsed content identity or returned provider invoiceId. The DTO explicitly describes external UBL; that explains absent generation, not contradictory linked identity.
- **Realistic scenario:** An admin pastes a valid externally built archive document with ID X/UUID U for a sale. HAL allocates N/random R, sends the unchanged content containing X/U, then records N/R as that sale's document. If the provider accepts the supplied document under the stated external-content workflow, subsequent status/cancel references R/N rather than U/X. Even a returned archive invoiceId is discarded. The same absent validation also permits content with another receiver/sale amount while the row records current sale/customer metadata; no provider acceptance of invalid content is assumed.
- **Affected workflow/data:** Sale/legal document association, archive status/cancellation identity, sender/receiver and amount consistency. An external-document contract is deliberate; its binding is insufficient. No new tax, legal generation or apportionment requirement is invented.
- **Smallest safe correction:** Keep an explicit external-document mode, but bounded securely parse the supported XML/ZIP form and validate its document/source identity and agreed sale/receiver/amount contract. Either reserve and expose identity before external preparation, or adopt a validated external identity rather than generate unrelated metadata afterward. Persist/reconcile actual provider identity. Reject contradictions before send; do not silently rewrite arbitrary legal XML. Full UBL generation is a separate product choice.

### S9-C4 — Medium: archive cancellation sends before checking local lifecycle and resends cancelled documents

Original evidence: [Stage 9:228](../review-stage-9/README.md#L228). **Root:** Archive cancellation invokes provider before validating SUCCESS or reserving/replaying cancellation state.

**Consequence:** Pending/failed/already-cancelled documents can cause invalid or repeated remote cancel calls before local rejection.

**Minimal correction:** Validate/reserve cancellation in a short local transaction and replay known outcomes; record uncertainty and preserve network separation.

Modules: einvoice. Classification: backend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B14**.

- **Exact site/class/method:** [EInvoiceSubmissionService.java:107](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java#L107), `cancelArchiveInvoice`, checks type but sends at116 before writer117. [EInvoiceSubmission.java:94](../../backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceSubmission.java#L94), `cancel`, checks SUCCESS at98–100 only afterward; [writer:85](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java#L85) executes that check in its later transaction.
- **Concrete evidence:** No PENDING/RETRY_WAIT/CANCELLED guard or cancellation reservation precedes the provider write. A second sequential cancellation still reaches provider before the known CANCELLED state raises IllegalStateException. The UI's SUCCESS-only button cannot secure a directly reachable admin API.
- **Realistic scenario:** An admin retries a cancellation after a lost HTTP response, with local state already CANCELLED, or calls cancel on an uncertain/pending archive record. HAL issues a remote cancellation request for a state its domain refuses to cancel. If the provider accepts it, local recording subsequently rejects/rolls back; even a provider rejection needlessly attempted an ineligible mutation. This source path does not depend on an unproven parallel race.
- **Affected workflow/data:** Duplicate/ineligible archive cancellation calls, misleading failed local response and possible local/remote divergence. No assertion is made that a provider applies repeated cancellations twice.
- **Smallest safe correction:** Validate and reserve an allowed cancellation transition in a short scoped transaction before network, returning stored outcome or rejecting an already-cancelled request without remote send. Record result/uncertainty afterward under that reservation. Preserve EFATURA pre-send rejection and keep network outside DB locks. Sequential preflight alone also needs a defined concurrent cancellation protocol.

### S9-C5 — Medium: unrelated SOAP responses can become a negative taxpayer result or successful write

Original evidence: [Stage 9:236](../review-stage-9/README.md#L236). **Root:** SOAP response parser accepts the first body element without expected operation/namespace/required success evidence.

**Consequence:** Unrelated XML can be cached as not-taxpayer or treated as successful issuance/cancellation.

**Minimal correction:** Validate expected protocol wrapper and required correlation/result evidence; malformed/ambiguous responses stay failure/unknown, not negative taxpayer.

Modules: einvoice. Classification: backend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B13**.

- **Exact site/class/method:** [IzibizSoapResponseParser.java:97](../../backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSoapResponseParser.java#L97), `parseWrapper`, accepts the first body element without expected operation/namespace validation. `rejectErrorType`:113 treats absence as success. `parseCheckUser`:66–71 returns false without USER; `parseSendInvoice`:31 and `parseArchiveInvoiceExtended`:74 return nullable identities; `parseCancelEArchiveInvoice`:93 performs only the error-element check.
- **Concrete evidence:** An HTTP200 well-formed XML body with an unrelated empty response element passes the common wrapper/error checks. CheckUser returns not-registered and the application caches/routes it for 24 hours. Archive send returns null ID/WEB_KEY without failing, allowing SUCCESS; archive cancel returns normally, allowing CANCELLED. EFATURA send similarly records PROCESSING without verifying the response belongs to SendInvoice. These are deterministic parser acceptance paths, not a claim about actual vendor responses seen.
- **Realistic scenario:** A proxy/provider deployment responds with a different SOAP operation wrapper rather than the requested CheckUser/archive operation. HAL treats protocol mismatch as a valid negative registry answer or successful mutation. Ordinary XML parser errors and explicit SOAP faults remain safely categorized; the defect is accepting the wrong valid XML protocol message.
- **Affected workflow/data:** Routing to EARSIV on a malformed protocol result, false accepted/cancelled submission state and reconciliation evidence. All instances share one expected-response validation root.
- **Smallest safe correction:** Validate SOAP envelope/body namespace and expected operation wrapper per parser; validate required success evidence/correlation according to supported provider fixtures/contracts. Distinguish a legitimate expected empty CheckUser result from an unrelated response. Fail malformed messages without caching a negative result; preserve uncertain-send evidence and do not blindly retry. Do not invent mandatory optional vendor fields without contract support.

### S9-C6 — Low: mixed admin history still assumes EFATURA-only statuses and actions

Original evidence: [Stage 9:244](../review-stage-9/README.md#L244). **Root:** Invoice admin history assumes EFATURA and lacks CANCELLED/type-aware presentation for actual mixed submission DTOs.

**Consequence:** Archive/cancelled history has misleading labels/actions.

**Minimal correction:** Filter to declared scope or cover actual types/statuses/actions without overclaiming provider acceptance.

Modules: einvoice. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B47**.

- **Exact site/component:** [EInvoiceTestPage.tsx:21](../../desktop/src/renderer/features/einvoice/EInvoiceTestPage.tsx#L21), `statusLabel/statusTone` omit CANCELLED. Unfiltered history at220, blank label at224, unconditionally available fetch at230. [EInvoiceSubmissionService.java:120](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java#L120) lists both types; fetch at96 rejects EARSIV. Shared desktop types include CANCELLED; embedded section handles it correctly.
- **Concrete evidence:** Admin history calls the same all-submissions endpoint as sale detail and neither filters EFATURA nor displays document type. SUCCESS is labelled “GİB onayladı” for archive records even though the implemented domain assigns archive SUCCESS on accepted archive response, not a second GIB code query. Every row has Sorgula despite its explicit EFATURA-only backend contract.
- **Realistic scenario:** A sale creates an archive submission and it is legally cancelled through the supported path. Opening admin history shows its CANCELLED row without a status label; Sorgula on any archive row invokes an endpoint that necessarily rejects it. A successful archive row is presented under the wrong acceptance wording.
- **Affected workflow/data:** Admin document history/status/action clarity; no authorization bypass or financial mutation asserted. Distinct from previously counted S5-C1 wrong identity and S5-C5 hidden lookup errors.
- **Smallest safe correction:** Either explicitly filter this connectivity page to EFATURA, or display document type, cover all shared statuses and show fetch only for supported types. Use type-appropriate success text. Preserve the backend archive fetch guard; a new archive viewer is not required to correct the false action.

### S9-C7 — Medium: valid cancellation reasons exceed their persisted field after provider success

Original evidence: [Stage 9:252](../review-stage-9/README.md#L252). **Root:** API accepts 500 cancellation-reason characters but post-provider persistence writes a 300-character column.

**Consequence:** Accepted provider cancellation can be followed by local rollback, leaving legal/local outcomes unreconciled.

**Minimal correction:** Validate at most 300 before send, or choose forward wider/evidence storage with matching contract before preserving longer input.

Modules: einvoice. Classification: backend;schema. Migration: **CONDITIONAL**. Historical data: **POTENTIAL**. Primary batch: **B14**.

- **Exact site/class/method:** [CancelEArchiveInvoiceRequest.java:7](../../backend/src/main/java/com/halerp/backend/einvoice/api/dto/CancelEArchiveInvoiceRequest.java#L7) accepts up to500 characters. [EInvoiceSubmission.java:103](../../backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceSubmission.java#L103), `cancel`, assigns the entire reason to `gibStatusDescription`; its JPA field is length300 at28 and [V52:53](../../backend/src/main/resources/db/migration/V52__einvoice_izibiz_phase_1.sql#L53) is VARCHAR(300). [service:116](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java#L116) calls provider first, then [writer:85](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java#L85) persists cancellation/audit.
- **Concrete evidence:** A 301–500-character ordinary text reason meets NotBlank/Size/SafeText; shared SafeText rejects unsafe characters/markup but imposes no shorter length. No truncate/bound check occurs before send or storage. The later transaction must write a value exceeding the applied schema column limit.
- **Realistic scenario:** An ORG_ADMIN submits a legitimate 350-character explanation for an owned successful archive invoice. If the provider accepts that cancellation, local writer assigns all350 characters to VARCHAR(300); persistence cannot commit that value. Local cancellation and its audit transaction roll back while remote cancellation is already outside it. This is a confirmed request-to-schema mismatch; no actual provider request was made.
- **Affected workflow/data:** Local SUCCESS may remain after remote cancellation, with no committed cancellation audit/outcome. This is a separate root from C4: even a correct SUCCESS preflight cannot make accepted reason length fit.
- **Smallest safe correction:** Align validated request/domain length with the existing300-character storage contract **before provider send**, including UI guidance. If500 characters are required, add a separate appropriately sized cancellation-reason field or enlarge through a **new migration** and align mappings; preserve full agreed evidence rather than silently truncating the reason. Do not edit V52/V53.

## Stage 10

### S10-C1 — Medium: audit whitelist rejects valid e-document writer events

Original evidence: [Stage 10:210](../review-stage-10/README.md#L210). **Root:** Submission writer emits metadata keys rejected by the MANDATORY AuditService whitelist.

**Consequence:** Pending issuance rolls back before fiscal send; result/refresh/cancel persistence can roll back after provider outcome.

**Minimal correction:** Approve typed bounded operation metadata coherently at caller/sink while continuing to reject secrets/raw UBL.

Modules: audit;einvoice. Classification: backend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B01**.

- **Exact file/method:** [AuditService.java:84](../../backend/src/main/java/com/halerp/backend/audit/application/AuditService.java#L84), `safeMetadata`; whitelist at 20–45, MANDATORY `record` at 55–61.
- **Concrete evidence:** Whitelist has no `invoiceNumber`/`documentType`, but previously reviewed [EInvoiceSubmissionWriter.java:47](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java#L47) calls record with those exact keys after saveAndFlush. Bounded context also establishes result keys `status`/`attemptCount` at 61–66, refresh `status`/`statusCode` at 78–80, cancellation `reason` at 91–92 are unsupported. Sink throws IllegalArgumentException, not sanitizes/skips those fields.
- **Realistic scenario:** ORG_ADMIN starts an otherwise valid owned issuance. Creating PENDING reaches the audit sink, which throws and rolls back that local transaction before the provider-send stage. Valid writer operations cannot commit through their normal audited path. For an existing submission, an external result followed by rejected audit metadata can also leave local outcome persistence rolled back; no actual remote operation was performed here.
- **Affected workflow/data:** E-document pending/result/status/cancellation audit and local persistence. Independent audit contract root; Stage 9 session-cache High finding remains unchanged. Some previously traced later issue behavior is conditional on first correcting this blocker.
- **Smallest safe correction:** Align writers with an explicitly approved bounded metadata schema (existing semantic keys where suitable, narrow new keys where necessary), with typed enum/count/string limits and no credentials/full UBL/provider payload. Preserve fail-closed validation and same-transaction audit; do not globally accept arbitrary metadata.

### S10-C2 — Medium: valid onboarding audit actions crash the tenant audit page

Original evidence: [Stage 10:218](../review-stage-10/README.md#L218). **Root:** Audit UI presentation enum omits implemented VALIDATE/CONFIRM/IMPORT/PROVISION and dereferences absent mappings.

**Consequence:** Real business audit rows can crash audit administration.

**Minimal correction:** Cover current action enum and provide safe future-action fallback/filters.

Modules: audit;onboarding. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B33**.

- **Exact file/component:** [audit/presentation.ts:19](../../desktop/src/renderer/features/audit/presentation.ts#L19), `auditActionPresentation`; [AuditPage.tsx:225](../../desktop/src/renderer/features/audit/AuditPage.tsx#L225) obtains view, then dereferences `view.tone`/`view.label` at 236. Frontend union/map at types:6 and presentation:4–15 omits backend actions.
- **Concrete evidence:** [AuditAction.java:6](../../backend/src/main/java/com/halerp/backend/audit/domain/AuditAction.java#L6) includes VALIDATE, CONFIRM, IMPORT, PROVISION and others. ImportBatchService emits VALIDATE at 59, ImportLifecycleService emits CONFIRM at 28 / IMPORT at 36; PilotProvisioningService emits PROVISION at 57. Audit query permits IMPORT_BATCH organization-level records at 26, so an ORG_ADMIN can receive them. JavaScript lookup of a missing action returns undefined; the page does not fall back before dereferencing it.
- **Realistic scenario:** An ORG_ADMIN uploads a valid CSV, then opens Denetim Kaydı with no excluding filter. A returned VALIDATE event makes that page render throw. No HKS/e-invoice action is required to trigger this.
- **Affected workflow/data:** Tenant audit visibility and CSV label creation; persisted audit remains intact. This differs from prior missing-audit findings and Stage 6 financial movement labels.
- **Smallest safe correction:** Complete frontend action union/presentation/verbs/filter parity and add a safe unknown-action fallback. Add valid entity types/labels for filter parity without weakening backend scope.

### S10-C3 — Medium: failed imports report zero committed progress after successful chunks

Original evidence: [Stage 10:226](../review-stage-10/README.md#L226). **Root:** Import FAILED header counters are not updated from already committed REQUIRES_NEW chunks.

**Consequence:** Zero-progress failure presentation conceals real opening effects and can induce duplicate new-batch adoption.

**Minimal correction:** Recompute/persist committed row progress on failure and present partial success explicitly without undoing completed chunks.

Modules: onboarding;inventory;financial. Classification: backend;frontend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B10**.

- **Exact file/class:** [ImportLifecycleService.java:41](../../backend/src/main/java/com/halerp/backend/onboarding/application/ImportLifecycleService.java#L41), `fail`; [ImportBatch.java:60](../../backend/src/main/java/com/halerp/backend/onboarding/domain/ImportBatch.java#L60), `fail`.
- **Concrete evidence:** [ImportChunkService.java:58](../../backend/src/main/java/com/halerp/backend/onboarding/application/ImportChunkService.java#L58) commits each chunk in REQUIRES_NEW. Header imported/skipped counters are populated only by complete at lifecycle:33–35/domain:57. fail changes status/message only. [OnboardingPage.tsx:175](../../desktop/src/renderer/features/onboarding/OnboardingPage.tsx#L175) presents this stale importedRowCount as actual imported progress.
- **Realistic scenario:** First 100 opening-stock rows commit. A product needed by row101 is then deactivated; chunk revalidation rejects that row. Header returns FAILED with importedRowCount still zero while 100 opening records/lots/movements already exist. After restoring that product, the operator can conclude nothing posted and upload a fresh batch, whose new row UUIDs do not replay-protect those first 100 openings.
- **Affected workflow/data:** Partial import visibility and reconciliation decisions; duplicate effects require a new operator submission, not automatic duplicate posting by the same batch.
- **Smallest safe correction:** Recount persisted imported/skipped rows in the failure transaction or derive response counters from persisted rows consistently; display partial success and remaining work explicitly. Do not roll back/delete committed history or disguise the whole batch as atomic.

### S10-C4 — Low: desktop cannot resume the failed batch supported by the backend contract

Original evidence: [Stage 10:234](../review-stage-10/README.md#L234). **Root:** Desktop closes FAILED import with only new-upload path although backend supports same-batch resumption.

**Consequence:** Supported safe recovery is unreachable and encourages new batch replay.

**Minimal correction:** Expose owned failed-batch history/reopen/resume with committed progress.

Modules: onboarding. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B10**.

- **Exact file/component:** [OnboardingPage.tsx:110](../../desktop/src/renderer/features/onboarding/OnboardingPage.tsx#L110), closed-state calculation; action bar at 209–215 and confirmBlocker at 113.
- **Concrete evidence:** FAILED is closed, only "Yeni aktarım başlat" is offered; confirm is only enabled for READY. Backend [ImportBatch.java:52](../../backend/src/main/java/com/halerp/backend/onboarding/domain/ImportBatch.java#L52) permits FAILED retries, and [PILOT_ONBOARDING.md:42](../onboarding/PILOT_ONBOARDING.md#L42) explicitly promises failed batches resume from unprocessed rows. Existing API confirm can be reused, but UI never exposes it or batch history/reopen.
- **Realistic scenario:** A second-chunk failure is resolved without changing staged rows. Operator still has that FAILED batch on screen but cannot invoke its supported safe retry; re-upload is the only displayed continuation.
- **Affected workflow/data:** Recoverable import workflow; combined with C3 it encourages unsafe new-batch repetition, but this finding's severity counts only missing supported UI recovery.
- **Smallest safe correction:** Offer FAILED-batch resume with committed/unprocessed counts, reuse its UUID and confirm endpoint, and allow owned history/reopen. Keep FAILED decision-mutation restrictions unless separately designed.

### S10-C5 — Medium: operational editors/details retain actionable state across entity changes

Original evidence: [Stage 10:242](../review-stage-10/README.md#L242). **Root:** Reminder detail/editor and shared notes dialogs retain old entity/parent across route/context transitions.

**Consequence:** Wrong reminder or old-parent note can be mutated under a misleading current display.

**Minimal correction:** Key loaded record/parent, request and dialog identities; capture verified mutation targets.

Modules: operational. Classification: frontend. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B29**.

- **Exact file/components:** [ReminderPages.tsx:47](../../desktop/src/renderer/features/operational/ReminderPages.tsx#L47), ReminderFormPage route load; save targets current reminderId at 52. ReminderDetailPage retains row at 58 and mutates row.id at 59. Shared [NotesSection.tsx:8](../../desktop/src/renderer/features/operational/NotesSection.tsx#L8) retains rows/edit/archive state on prop change; archive targets retained note.id at 11.
- **Concrete evidence:** No reset of initialized/form/baseline or row/dialog state on new reminderId; no latest-response/loaded-ID check. Form save remains enabled with old initialized state. Shared notes do not clear modal/data when entityType/entityId changes. Actual [App.tsx:188](../../desktop/src/renderer/App.tsx#L188) reuses unkeyed NotesSection when customer/producer route ID changes. Backend note-update rejects a changed parent, but archive validates the old note's own authorized parent, not the displayed new page.
- **Realistic scenario:** Load editable reminder A, navigate to editable B and save before B loads: form still describes A but PUT targets B. If B load fails, this remains possible. In detail, B route can still show actionable A and complete/cancel A. Separately navigate customer A→B while A's notes/confirmation are retained; archiving the displayed retained note changes A's note under B's page. Both records can be legitimately accessible; this is wrong-target integrity, not an authorization bypass.
- **Affected workflow/data:** Reminder text/links/assignment/lifecycle and embedded operational notes. These owning files were not reviewed in prior stages; one shared NotesSection occurrence is counted once across its callers.
- **Smallest safe correction:** Reset/key state per route/parent identity, reject late responses, bind initialized entity and dialogs to current identity, and require equality before mutation. Preserve server owner/state checks and note parent immutability.

### S10-C6 — Low: reminder pagination always resets to the first page

Original evidence: [Stage 10:250](../review-stage-10/README.md#L250). **Root:** Reminder filter updater resets page to zero even for a page navigation change.

**Consequence:** Next-page action cannot advance.

**Minimal correction:** Separate page changes from filter changes that require reset.

Modules: operational. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B37**.

- **Exact file/component:** [ReminderPages.tsx:37](../../desktop/src/renderer/features/operational/ReminderPages.tsx#L37), ReminderListPage `change`; pagination calls at 38.
- **Concrete evidence:** change first writes the requested key/value, then unconditionally overwrites `page` with `0`. Next/Previous call change('page', ...), so their requested page is discarded.
- **Realistic scenario:** User has 26 reminders and clicks Next on a 25-row list. URL/request remain page=0, so the final reminder cannot be reached through paging.
- **Affected workflow/data:** Reminder list navigation, not stored reminders or backend pagination.
- **Smallest safe correction:** Reset page only when another filter changes; pass page changes directly and disable navigation while appropriate loads are pending.

### S10-C7 — Low: platform subscription orders silently discard every page after the first

Original evidence: [Stage 10:258](../review-stage-10/README.md#L258). **Root:** Platform subscription order UI reads only the first25 content rows without paging metadata.

**Consequence:** Older orders/downloads cannot be reached.

**Minimal correction:** Implement actual response pagination with guarded filters/loading.

Modules: platform;subscription. Classification: frontend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B37**.

- **Exact file/component:** [PlatformSubscriptionOrdersPage.tsx:24](../../desktop/src/renderer/features/platform/PlatformSubscriptionOrdersPage.tsx#L24), `load` and rendering at 30.
- **Concrete evidence:** Calls `platformApi.subscriptionOrders(status)` without page, retains only page.content and has no page state/navigation/total. Previously reviewed [platform/api.ts:10](../../desktop/src/renderer/features/platform/api.ts#L10) defaults page=0, size=25; platform backend returns a proper paged response.
- **Realistic scenario:** 26 APPROVED/REJECTED orders match the chosen filter. The older item and its receipt cannot be reached through this screen, while the UI presents the result as its order list. A PAYMENT_REPORTED queue can eventually be drained by acting on visible records, but historical paging remains unavailable.
- **Affected workflow/data:** Platform review/history/receipt discovery; no unauthorized or duplicate approval follows from this defect alone.
- **Smallest safe correction:** Retain server page metadata, add page navigation with reset on status change and latest-request handling, preserving selected order identity.

### S10-C8 — Medium: operational-summary cash totals ignore cancellations

Original evidence: [Stage 10:266](../review-stage-10/README.md#L266). **Root:** Operational cash summary sums original collection/payment movement types without their reversals.

**Consequence:** Operational summary overstates effective cash after cancellation while canonical treasury/dashboard remain correct.

**Minimal correction:** Net original/reversal effects with the agreed business-date policy or canonical completed-document source.

Modules: report;financial. Classification: backend. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B31**.

- **Exact file/method:** [OperationalReportService.java:31](../../backend/src/main/java/com/halerp/backend/report/application/OperationalReportService.java#L31), `summary`; payment equivalent at 32. Public route [ReportController.java:20](../../backend/src/main/java/com/halerp/backend/report/api/ReportController.java#L20).
- **Concrete evidence:** Calls summarizeMovementType for CUSTOMER_COLLECTION / PRODUCER_PAYMENT only. [FinancialMovementRepository.java:106](../../backend/src/main/java/com/halerp/backend/financial/persistence/FinancialMovementRepository.java#L106) filters that exact type; compensation entries are different types. Canonical cancellation writes exact positive reversal at FinancialTransactionService:88–91/137–140 on the original business date; DashboardQueryService:94 includes both types. Dedicated report summaries at AdvancedReportService:13 include only still-COMPLETED documents. The repository's remediation report also explicitly notes this separate summary endpoint was left unchanged at 478.
- **Realistic scenario:** Record then cancel a 100 TRY collection in the requested period. Current account and treasury compensate and effective dashboard/dedicated summary show zero, but operational-summary still returns collections=100. Same issue for cancelled producer payment.
- **Affected workflow/data:** Cash summary API amounts and consumers; no financial ledger corruption. This is independent of S6-C1's branch-reference attribution whitelist and is counted once for both cash directions.
- **Smallest safe correction:** Sum original+reversal types under matching business-date semantics, or aggregate still-COMPLETED transaction documents. Preserve the deliberately chosen org/branch financial scope; resolve scope labelling separately.

### S10-C9 — Low: required inventory opening correction reason is discarded

Original evidence: [Stage 10:274](../review-stage-10/README.md#L274). **Root:** Opening inventory correction requires a reason but omits it from immutable movement/header/audit evidence.

**Consequence:** Quantity compensation is correct but its operator explanation is lost.

**Minimal correction:** Persist bounded approved reason in transactional audit, or choose a new immutable reason column if required.

Modules: onboarding;inventory;audit. Classification: backend. Migration: **CONDITIONAL**. Historical data: **POTENTIAL**. Primary batch: **B35**.

- **Exact file/method:** [OpeningCorrectionService.java:15](../../backend/src/main/java/com/halerp/backend/onboarding/application/OpeningCorrectionService.java#L15), `reverseInventory`.
- **Concrete evidence:** [OpeningCorrectionRequest.java:6](../../backend/src/main/java/com/halerp/backend/onboarding/api/dto/OpeningCorrectionRequest.java#L6) requires bounded SafeText reason; controller passes it. reverseInventory never reads it: movement receives source/date/quantity only, opening.reverse has no argument, and audit Map contains quantity/unit/result only. [OpeningInventoryRecord.java:43](../../backend/src/main/java/com/halerp/backend/onboarding/domain/OpeningInventoryRecord.java#L43) retains original reason and sets status/time, not reversal explanation. Financial correction at service:14 does preserve reason in reversal description.
- **Realistic scenario:** Admin corrects untouched opening stock for "duplicate adoption entry". Compensation and actor audit succeed, but the mandatory explanation exists nowhere after the request; an auditor cannot distinguish that reason from other corrections.
- **Affected workflow/data:** Correction provenance/explanation, not amount/quantity conservation. This differs from previous absent-settlement-audit roots because a scoped audit event is recorded here.
- **Smallest safe correction:** Preserve a bounded correction-specific explanation in audited metadata or an immutable reversal field, without replacing original opening reason. Approve a narrow audit key/content contract; a persisted schema field requires a new migration.

### S10-C10 — Low: subscription order reference formatting truncates larger counters

Original evidence: [Stage 10:282](../review-stage-10/README.md#L282). **Root:** V35 subscription order formatter lpad truncates sequence text beyond six digits while reference uniqueness remains enforced.

**Consequence:** Later order creation fails safely on colliding references; no order overwrite.

**Minimal correction:** Replace formatter via new migration with minimum-width, never-truncating sequence formatting without renumber/reset.

Modules: subscription;platform. Classification: schema. Migration: **YES**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B36**.

- **Exact file/function:** [V35__subscription_bank_transfer_orders.sql:93](../../backend/src/main/resources/db/migration/V35__subscription_bank_transfer_orders.sql#L93), `assign_and_protect_subscription_order_reference`.
- **Concrete evidence:** Global NO CYCLE sequence is formatted with `lpad(nextval(...)::text, 6, '0')`; LPAD's fixed result length truncates an input longer than six characters. The same table makes order_reference unique at 26. Formatting 1000000 yields the six-character prefix 100000, already used at counter 100000 if that earlier order exists.
- **Realistic scenario:** As the global platform sequence eventually reaches seven digits, including values consumed by rolled-back inserts, a new order conflicts with a historical six-digit reference. This is a capacity-bound failure, not an immediate rollout outage or unlawful numbering-gap claim.
- **Affected workflow/data:** New subscription order creation at counter growth; uniqueness fails safely rather than overwriting history.
- **Smallest safe correction:** In a **new migration**, replace formatting so short counters pad to six and longer counters are retained in full. Keep the sequence and unique historical references; do not edit V35 or reset/rewrite history.

## Stage 11

### S11-C1 — Medium: restore safety backup can delete its selected input before replacement

Original evidence: [Stage 11:202](../review-stage-11/README.md#L202). **Root:** Nested safety backup retention can delete the already selected old restore archive/metadata in the same directory before target replacement.

**Consequence:** Target can be dropped/recreated before restore discovers missing input; separate safety backup remains recoverable.

**Minimal correction:** Protect selected input and metadata, suppress nested retention and recheck identity/integrity before destructive replacement.

Modules: backup/restore tooling. Classification: tooling. Migration: **NO**. Historical data: **POTENTIAL**. Primary batch: **B02**.

- **Exact locations / component:** [Restore-HalErp.ps1:42](../../scripts/Restore-HalErp.ps1#L42), `Restore-HalErp` safety-backup call; [Backup-HalErp.ps1:63–66](../../scripts/Backup-HalErp.ps1#L63), retention cleanup. Restore input restriction :22 and ordering :34–35/:44–52 complete the path.
- **Evidence:** Restore requires the input archive in the same backup directory, verifies its TOC, then invokes Backup-HalErp with that directory and no retention exception. Backup's default retention is14days (:4); cleanup selects **all** matching dump/json files older than cutoff, including the selected archive. It successfully returns. Restore then drops the target, creates a new database and asks pg_restore to read the now-deleted archive.
- **Realistic scenario:** Operator places a valid older retained/archive backup back into BACKUP_DIRECTORY with an old LastWriteTimeUtc, confirms replacement of an existing database and runs restore. Preflight succeeds; safety backup cleanup deletes the requested old input; replacement proceeds; pg_restore fails because the file disappeared. This path does not require concurrency or malicious input.
- **Affected workflow/data:** Disaster recovery / historical restore. The target has been replaced with an empty newly created database, the selected archive is lost locally and recovery is interrupted. A fresh safety backup of the former target normally survives, so permanent loss of all target data is **not** claimed. Operator privilege/exact confirmation bounds severity to Medium.
- **Smallest safe correction:** Add an explicit no-retention mode for restore's safety backup, or a protected-input exclusion covering archive and metadata. Revalidate selected input immediately before destructive replacement; retain it through successful verification. Do not merely lengthen retention or delete safety history. No application/schema change is required.

### S11-C2 — Low: schema-version default reports a current successful restore as failed

Original evidence: [Stage 11:210](../review-stage-11/README.md#L210). **Root:** Restore script expected-schema default remains24 while current schema is53 and validation occurs after restoration.

**Consequence:** A successful current restore is reported as failed; valid restored data remain intact.

**Minimal correction:** Require explicit expected version and preflight/document validation semantics while permitting intentional older restore.

Modules: backup/restore tooling. Classification: tooling. Migration: **NO**. Historical data: **NO_DATA_REPAIR**. Primary batch: **B02**.

- **Exact locations / component:** [Restore-HalErp.ps1:7](../../scripts/Restore-HalErp.ps1#L7), parameter `ExpectedSchemaVersion`; :54–59, post-restore version comparison/error exit.
- **Evidence:** Default is literal24. After restore, latest successful public Flyway version must equal that value. The current repository migration history reaches53. The supported runbook example ([BACKUP_RESTORE.md:52–55](../production/BACKUP_RESTORE.md#L52)) supplies no ExpectedSchemaVersion; its narrative also retains an older expected-version reference (:44).
- **Realistic scenario:** Operator restores a valid V53 backup using the documented basic invocation, with an otherwise successful pg_restore. The target is already restored, but comparison53 !=24 throws and exits1. Automation/operator receives failure instead of completion and may retry an already completed replacement.
- **Affected workflow/data:** Recovery status and automation reliability. This mismatch alone does not corrupt the restored records or roll them back. A successful source backup still reflects its own schema version; older-version restores may legitimately be intentional.
- **Smallest safe correction:** Require ExpectedSchemaVersion explicitly in recovery invocation and update the runbook to match that input, rather than permanently hardcoding the latest repository version. Perform whatever compatible version/metadata preflight is feasible before replacement and report whether failure occurred before or after restoring data. Changing the default to53 is a smaller immediate patch but retains the same future/older-backup ambiguity.
