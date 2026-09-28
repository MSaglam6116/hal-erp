# Stage 2 — Master data and commercial foundation

Source-only review of `develop` at **`4c356e43d14e35093554b36e650d165703e24445`**, 2026-09-28. Scope and file identities come from the unchanged [Stage 0 batches](../review-stage-0/review-batches.csv), [Stage 0 coverage](../review-stage-0/coverage-checklist.csv), and [Stage 1 record](../review-stage-1/coverage-checklist.csv). Neither previous stage was regenerated or edited. No Stage 1 correction was implemented.

**145 previously unreviewed production files were fully source-inspected: 122 backend and 23 desktop, totaling 5,992 physical source lines.** Backend comprises 102 core Java files, six supporting operational request DTOs, and 14 SQL migration sources. Cumulative coverage is **352 of 1,107 files; 755 remain NOT_REVIEWED as complete files**. Seven additional caller files were consulted in specified ranges only; these remain in the 755. Findings: **one Medium, six Low; no High or Critical confirmed defects**.

No application code changed. No tests, builds, application startup, database or external-service connections, migration execution, commits, merges or pushes occurred. SQL was read as text only. Operational callers were traced only to establish master-data eligibility and commercial-rule input/evaluation contracts; this is not a completed sales, receiving, inventory, finance, HKS or e-document review.

“Confirmed” means the failure follows from inspected source under the stated scenario, not that a runtime reproduction was performed. Concurrency, deployment configuration and database contents are unverified. No cross-organization HTTP access or duplicate-number allocation was confirmed in the reviewed paths. This conclusion is limited to this stage.

## A. Files actually reviewed

[FILES_REVIEWED.md](FILES_REVIEWED.md) lists every full-file inspection with its original batch and line count. [reviewed-files.csv](reviewed-files.csv) adds SHA-256 snapshots. [coverage-checklist.csv](coverage-checklist.csv) overlays Stage 2 on all 1,107 original checklist entries without changing their Stage 1 states. [context-files.csv](context-files.csv) distinguishes previous-stage context and partial caller inspections. [metrics.json](metrics.json) records exact totals.

| Review group | Newly reviewed files | Source lines | Extent |
| --- | ---: | ---: | --- |
| Backend businessnumber | 2 | 48 | B026–B027 complete |
| Backend producer | 9 | 399 | B028–B031 complete |
| Backend customer | 17 | 432 | B032–B035 complete |
| Backend product | 34 | 847 | B036–B040 complete |
| Backend commercial | 40 | 1,179 | B041–B045 complete |
| Backend supporting sale/receiving request DTOs | 6 | 117 | Explicit files in B046/B062; other files in those batches remain unreviewed |
| Backend schema/numbering/catalog SQL | 14 | 1,127 | Explicit migrations; migration batches remain partly unreviewed |
| Desktop definitions, party selector and product catalog | 10 | 439 | Explicit files in B147/B148/B169/B176–B178 |
| Desktop sale/receiving forms, item editors, request clients/types and format adapter | 13 | 1,404 | Supporting full-file inspections; complete operational workflows deferred |
| **Total** | **145** | **5,992** | **122 backend / 23 desktop** |

The SQL inspections are V3, V6, V10, V12, V19, V23, V26, V30, V31, V32, V33, V36, V37 and V51. V51 was read only as the current business-number registry extension; financial-account behavior was not reviewed. V29 concerns the subscription catalog and was excluded from new coverage after disambiguating its name.

Partial caller traces cover 532 unique physical lines in seven files, separately from the 5,992 full-file lines. Thus **6,524 new/full-or-partial source lines were inspected**, excluding repeat reads and previously reviewed context. Cumulative full-file source coverage is **15,605 lines** (Stage 1: 9,613 + Stage 2: 5,992). Physical counts include comments, blank lines, and static SQL seed rows; compressed Java/TSX lines can contain many statements. Discovery or a search match does not establish whole-file review.

All still-unreviewed Java files in the five requested core modules are covered. The related desktop definitions pages, customer-risk panel, shared party/product selectors, product thumbnails and official-catalog sources are covered. App routes, navigation, definition tabs/landing/API/types/helpers, decimal helpers and provisioning context retain their previous Stage 1 credit; they were not recounted.

## B. Workflow integrity summary

[FLOW_TRACE.md](FLOW_TRACE.md) records the form → validation → client → controller/DTO → service/domain → repository → response → display chains, route/role comparison, and the bounded operational caller traces.

| Workflow | Source-supported result |
| --- | --- |
| Customer create/edit/status/risk/detail/selection | Generated, immutable organization-wide business number; editable contact fields and immutable type/identity; scoped HTTP guards and searches. Risk mutations validate owner/reason/date range and audit changes. Operational sale create/update/complete rejects inactive customers and BLOCKED risk effective on today **or** sale date. Some service reads/status mutations still rely on controller authorization. Desktop defects C2/C3/C5 apply. |
| Producer create/edit/status/detail/selection | Same numbering and editable/immutable split; producer search is organization-scoped and active-only in the shared operational selector. Goods-receipt callers validate producer owner and active state. Some read/status services still rely on controller guards. C2/C3 apply. |
| Product create/edit/status/image/selection | Tenant-owned SKU uniqueness, normalized category/variety/grade resolution, immutable SKU/official link, status audits and a service-level unit-history guard. Shared selectors request active products and operational callers recheck ownership, activity and unit. Image APIs recheck tenant owner and constrain names/types/size/signatures. Concurrency and legacy-normalization risks remain. |
| Official products/variants | Shared reference identity is distinct from tenant classifications and tenant operational Product. One linked Product per organization/variant; notification unit is separate from commercial unit. Materialization preserves existing linked UUIDs/status and creates missing links; configuration reuses the linked row. No invented HKS provider IDs. |
| Business-number generation/allocation | V30 atomic organization/type upsert + triggers + uniqueness + immutable organization/reference/counter guards; V31 preserves old lot labels and raises counters. Customer/producer DTOs reject forged automatic fields and Hibernate reads insert-generated values. SKU/rule codes remain semantic. No allocation HTTP endpoint or frontend allocator exists. |
| Commercial rules | Financial terms are intentionally immutable. Creation, cloning, active state and effective-to changes have backend paths. Clone copies financial terms; it does not provide a financial-term edit path. Overlaps are warnings and eligible rules **stack**, without a winning rule or compounded bases. Preview and completion share resolver/calculator and rounding. C1/C4/C6/C7 and the explicitly documented total-validation difference below apply. |

Commercial preview does use the same **per-rule calculation and applicability logic** as production. `resolveForPreview` and `resolveForCompletion` share automatic resolution; manual draft/completion paths use the same owner/type/mode/activity/date validator. Completion additionally locks manual definitions, rechecks master data and persists immutable charge snapshots. Desktop line subtotals use BigInt multiplication and HALF_UP rounding to two places, matching the traced sale/receiving bases. Percentages are percentage points: rate `5` means 5%, not 0.05%.

There are two boundary differences: C7 documents the narrower preview request ceiling; preview returns a possibly negative calculated total whereas completion normalizes the final amount through `money`, which rejects negative or oversized totals. The UI calls preview informational and says final values are determined at completion. The latter difference is therefore recorded as a contract question, **not** a confirmed calculation defect. State can also change between preview and completion; that is expected revalidation, not contradictory arithmetic.

## C. Confirmed defects

### C1 — Medium: commercial-rule detail can mutate a different rule from the one displayed

- **Files/lines/component:** [CommercialRulePages.tsx:52](../../desktop/src/renderer/features/definitions/CommercialRulePages.tsx#L52), `CommercialRuleDetailPage.load`, `toggle`, `expire`; [line 53](../../desktop/src/renderer/features/definitions/CommercialRulePages.tsx#L53), overlap links and action controls. [App.tsx:135](../../desktop/src/renderer/App.tsx#L135) supplies the same component for every rule ID (previous-stage context).
- **Evidence:** The overlap link navigates directly from rule A's detail to rule B's detail. The route has no entity key and the enclosing [AppShell.tsx:141](../../desktop/src/renderer/routes/AppShell.tsx#L141)/tenant route outlets have no path key, so parameter navigation retains the component. `load` sets `loading` but retains `row`; the loading screen appears only when `loading && !row`. There is no response cancellation or `row.id === definitionId` guard. The displayed name/status and confirmation derive from retained `row`, while mutations use the new route's `definitionId`. A failed new load also leaves the old row and actions present.
- **Scenario:** A manager opens active rule A, follows its overlap link to active rule B, and B's fetch is slow or fails. A is still displayed. Choosing “Pasife Al” and confirming sends PATCH for B. An expiry action can likewise write A's entered date to B. Both belong to the user's organization, so backend authorization correctly permits the wrong target.
- **Workflow/impact:** Commercial-rule navigation → status/expiry mutation; an unintended rule can stop applying to future completions. No cross-tenant bypass is alleged.
- **Smallest correction:** Clear/reset entity and dependent state on route-ID changes, discard superseded responses, and disable mutations until the loaded entity ID matches the route and loading is complete. Bind mutation/confirmation to the validated loaded entity ID.

### C2 — Low: every producer result receives a customer-risk warning

- **File/line/component:** [PartySelector.tsx:89](../../desktop/src/renderer/features/parties/PartySelector.tsx#L89), result rendering.
- **Evidence:** `row.risk?.effectiveStatus !== 'NORMAL'` is true when `risk` is absent. ProducerResponse has no risk field; the fallback label and style become “Risk Uyarısı”. [ProducerResponse.java:8](../../backend/src/main/java/com/halerp/backend/producer/api/dto/ProducerResponse.java#L8) and the shared selector's kind-specific search establish that this is an ordinary producer response.
- **Scenario:** A receiving user opens the müstahsil selector in a new goods receipt; all active producers appear to have a risk warning even though no producer-risk model exists.
- **Workflow/impact:** Producer selection; false warning and reduced trust in operational guidance.
- **Smallest correction:** Require a present risk response, or explicitly restrict customer-risk rendering to `kind === 'customer'`, before comparing the effective status.

### C3 — Low: changing party type can submit an invalid hidden identity field

- **File/lines/component:** [PartyPages.tsx:48](../../desktop/src/renderer/features/definitions/PartyPages.tsx#L48), `NewPartyPage.submit`; lines 49 and 53–54, payload/type input/conditional identity fields. [CreateCustomerRequest.java:11](../../backend/src/main/java/com/halerp/backend/customer/api/dto/CreateCustomerRequest.java#L11) and [CreateProducerRequest.java:14](../../backend/src/main/java/com/halerp/backend/producer/api/dto/CreateProducerRequest.java#L14) constrain national IDs, with tax-number constraints on the following lines.
- **Evidence:** Type changes retain both stored identities. Frontend validation checks only the currently visible identity; the common payload sends both. Backend DTO validation still validates the hidden nonblank value. Field errors are stored by key, but the affected field is no longer rendered.
- **Scenario:** Start an individual customer or producer, enter an incomplete TCKN, then switch to Company and enter a valid tax number. Frontend validation passes; backend rejects the retained TCKN. The page tells the user to correct marked fields, but the failing TCKN input is hidden.
- **Workflow/impact:** Customer/producer creation after type changes; an avoidable failed submission with inaccessible validation feedback.
- **Smallest correction:** Send null for identities that are not applicable to the selected type, or clear them on type changes, consistent with the agreed identity contract. Retain backend validation.

### C4 — Low: invalid persisted manual rules can be added back through enabled chips

- **Files/lines/components:** [SaleForm.tsx:202](../../desktop/src/renderer/features/sales/components/SaleForm.tsx#L202), `CommercialRulesSection`, especially 204–206; [GoodsReceiptForm.tsx:148](../../desktop/src/renderer/features/receiving/components/GoodsReceiptForm.tsx#L148), same component, especially 150–152.
- **Evidence:** `selectable` detects inactive/out-of-date/currently-invalid rules but only changes appearance/title. `disabled={disabled}` ignores this result; the handler always toggles the ID. Persisted rules remain in `visibleManualRules` after deselection. [ManualCommercialRuleService.java:75](../../backend/src/main/java/com/halerp/backend/commercial/application/ManualCommercialRuleService.java#L75) rejects these selections by owner/type/mode/status/date, using `invalidReason` at 80–85.
- **Scenario:** Edit a draft with a formerly selected manual rule that has since been deactivated. Remove its invalid chip, then click it again. The UI adds it back; preview and saving reject the draft until the user removes it again. Changing transaction date outside the rule's range has the same outcome.
- **Workflow/impact:** Manual-rule selection in sale/goods-receipt drafts; UI offers a selection the backend deliberately rejects. Server validation remains effective.
- **Smallest correction:** Allow removal of an invalid selected rule, but disable adding an invalid unselected rule, e.g. the equivalent of `disabled || (!selectable && !selected)`.

### C5 — Low: cancelling risk edits does not discard them; successful normalization is not reflected in the form

- **File/line/component:** [CustomerRiskPanel.tsx:6](../../desktop/src/renderer/features/definitions/CustomerRiskPanel.tsx#L6), form initialization, cancel button and successful-save path. The entire component is compressed onto this source line.
- **Evidence:** Form state is initialized from props once. “Vazgeç” only sets `editing=false`; opening again does not reset the form. Saving NORMAL sends null reason/date values and receives the normalized risk response, but does not replace form state with that response.
- **Scenario:** A manager opens risk editing, changes Normal to Warning with a reason/date, cancels, and later reopens. The unsaved values remain as though current. Separately, changing Blocked to Normal correctly clears dates/reason on the server, but the next edit retains the old disabled values and can reuse them on a later status change.
- **Workflow/impact:** Customer risk edit/cancel/reopen; stale unsaved or server-cleared inputs can be saved later. Backend owner/date/reason validation and block confirmations remain in place.
- **Smallest correction:** Rebuild form state from current risk when opening/cancelling and from the returned normalized risk after saving; also reset on customer identity changes. Do not overwrite an intentional in-progress edit merely because unrelated props change.

### C6 — Low: rule-detail instructions contradict working manual selection and clone capabilities

- **File/lines/component:** [CommercialRulePages.tsx:52](../../desktop/src/renderer/features/definitions/CommercialRulePages.tsx#L52), manual mode label; [line 53](../../desktop/src/renderer/features/definitions/CommercialRulePages.tsx#L53), instruction to copy for a new rate/amount/mode; clone form at 57–58.
- **Evidence:** The label says “Manuel (henüz seçim akışı yok)” while the inspected sale/receipt forms have working manual selectors, request IDs, preview and service validation. The help text says to copy to change financial terms, but [cloneDefinition:107](../../backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeDefinitionService.java#L107) copies rate, amount, calculation type, effect and application mode unchanged. The clone request/form exposes only code/name/dates/active and no later financial-term update endpoint exists in the reviewed controller.
- **Scenario:** A manager reads a manual rule and concludes it cannot be selected; or follows the prescribed copy path to change commission from 5% to 6%, only to receive another 5% rule with no rate edit field. Creating a separate rule through “Yeni Ticari Kural” is available.
- **Workflow/impact:** Commercial-rule discovery/versioning; misleading guidance, not a defect in intentional financial immutability.
- **Smallest correction:** Describe manual selection in the existing draft forms and direct financial-term changes to the existing new-rule creation flow. Explain that cloning currently preserves financial terms. No new mutable API is recommended.

### C7 — Low: valid operational subtotal ranges exceed the preview request ceiling

- **File/line/class:** [CommercialRulePreviewRequest.java:13](../../backend/src/main/java/com/halerp/backend/commercial/api/dto/CommercialRulePreviewRequest.java#L13), `baseAmount` validation.
- **Evidence:** Preview caps the base at 1,000,000,000. [CreateSaleItemRequest.java:13](../../backend/src/main/java/com/halerp/backend/sale/api/dto/CreateSaleItemRequest.java#L13) and line 15 permit quantity and unit price up to 1,000,000 each; the traced [SaleService.calculateItem:421](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java#L421) multiplies them and `ensureMoneyFits` at 480 permits 17 integer digits. Desktop SaleForm passes the resulting subtotal directly into preview at 68. Goods-receipt input has analogous ceilings. The shared commercial calculator also permits 17 integer digits.
- **Scenario:** A large bulk/multi-line draft with a permitted subtotal above one billion can be created using valid operational DTO values, yet its normal automatic rule preview fails DTO validation. For an explicit boundary example, permitted quantity 1,000,000 and unit price 1,001 yield 1,001,000,000. This is a range inconsistency; no claim is made that a current customer's data reaches it.
- **Workflow/impact:** Commercial preview/application parity on large valid draft inputs; preview unavailable while the operational calculation accepts the base range. Low severity because this affects unusually large drafts and does not change persisted arithmetic.
- **Smallest correction:** Align the preview ceiling with the supported operational money/base domain, or explicitly define and consistently enforce a smaller common operational limit. Preserve decimal/digit validation.

## D. High-confidence risks requiring later verification

These are structural risks with stated conditions, not additional confirmed defects.

| ID / priority | Evidence and condition | Later verification / minimal direction |
| --- | --- | --- |
| S2-R1 / Medium | ProductMediaService `replace/remove` at 11–14 reads the Product through unlocked `findById`; Product has no version field. ProductService status/edit uses a row lock. Two image writers, or image + ordinary edit, can load old metadata concurrently; filesystem cleanup schedules deletion using the old filename. | Verify actual ORM update columns and concurrent interleavings under authorized persistence tests. Look for a lost image pointer, a pointer restored to a deleted file, or an orphaned upload. Use the same product row lock in media mutations, or a verified optimistic-concurrency policy, and retain transaction-completion cleanup. No directory traversal or remote-upload exploit was confirmed. |
| S2-R2 / Low | ProductSelector/PartySelector resolve an already selected ID once and skip reload when its ID is unchanged. Product/party eligibility and customer risk can change in another session. Product list search also lacks superseded-response rejection; official-catalog search does implement it. | Verify stale labels/risk/active state after a concurrent master-data edit or overlapping searches. Refresh selected metadata at an appropriate boundary; discard obsolete list responses. Operational services still reject inactive/blocked records, so this is not an authorization bypass. Foundation session-state C1 is not reopened here. |
| S2-R3 / Low | ProductCatalogService `resolve/createOption` at 16–17 is find-then-insert under a unique organization/type/normalized-name key. Two distinct product creations can concurrently discover the same new option missing and one can hit a conflict, despite nonconflicting SKUs. | Later verify transaction/conflict handling. Preserve uniqueness; consider a narrow insert-if-absent + reread strategy appropriate to the transaction, without retrying blindly in a failed persistence transaction. No duplicate number/option persistence was demonstrated. |
| S2-R4 / Low | V26 normalization at 32/44/47 uses uppercase plus a limited Turkish-letter translation; current ProductTextNormalizer.fold at 9 uses Unicode decomposition/mark removal and dotless-i handling. If pre-V26 data contains non-Turkish accents, e.g. `Jalapeño`, old normalized keys/search text can differ from current `JALAPENO`. Later materialization SQL also uses limited translation. | Inspect legacy normalized rows under a separately authorized data review; reconcile migration-time and runtime folding without renaming identities or editing applied migrations. Current seed spellings were read; no affected deployed row was assumed. A new data-fix migration would require collision analysis first. |
| S2-R5 / Low | CustomerService/ProducerService `updateActive` at 71–74 saves status without an audit call, unlike create/edit/risk and product/rule activation. Their status changes affect eligibility for new operations. | Confirm the required master-data audit policy. If these are critical status changes, record ACTIVATE/DEACTIVATE with actor/scope/from/to and skip no-ops. The omission is source-confirmed; classification as a mandatory audit defect needs an explicit business-audit contract. |

Existing Stage 1 service-boundary concerns are recorded in G rather than duplicated as new security findings. Grade validation asymmetry and catalog-option UI coverage are recorded in F/H; no XSS, arbitrary-file read or schema-corruption exploit was invented from them.

## E. Correct protections worth preserving

- Every reviewed controller mutation requires backend roles and owner predicates or an explicit service-owner check. UI hiding is supplementary. Master-data create/edit/search validates the current organization where implemented; manual commercial rules validate every selected definition's owner. No core create DTO binds an organization/company/branch owner from its body.
- Operational sale/receipt traces validate customer/producer/product organization membership and active state on new drafts and completion. A previously selected inactive record may remain visible when opening an existing draft; this preserves identity and does not authorize a new transaction.
- Customer risk uses inclusive configured dates, requires reasons for WARNING/BLOCKED, normalizes NORMAL, locks the customer on updates and audits the mutation. Sale creation/update/completion calls the server risk gate; frontend warnings or a disabled button are not the sole protection.
- Business numbers use atomic database allocation, organization/type uniqueness and document organization/reference immutability. Counters cannot decrease, move or be deleted. Ordinary party requests reject automatic-number smuggling; reference resolution unions scope every branch to organization and batch at most 100 IDs. Rollbacks do not persist allocation; gapless/legal numbering is not promised.
- SKU and commercial-rule codes have organization-scoped unique constraints and uppercase normalization. Tax/contact identifiers and human names are not used as UUID foreign keys or automatically renumbered. No universal natural-identity uniqueness requirement was established.
- Product option resolution uses the trusted owning Organization, option type and normalized name. Status mutation rechecks option owner. Product unit changes check operational history; ordinary product editing does not alter its SKU or official variant ID.
- Images are tenant-authorized on write/read/delete, use generated filenames and per-organization directories, reject path separators/traversal tokens, restrict MIME/extension/signature/size, and serve no original filename as a filesystem path. Reads return private caching. Old files are removed only after commit; new files are removed on rollback. No SVG/HTML type is accepted.
- Official master metadata is shared reference data, not tenant-private business data. V32 uniqueness separates tenant configuration from that identity; V36/V37/materialization preserve existing linked products and status. Kg/Adet/Bağ map consistently to KG/PIECE/BUNCH; BAG remains distinct. Notification units remain source-owned; commercial-unit customization does not imply automatic notification conversion.
- Rule terms are immutable; status/end-date changes and clones audit appropriate events. Effective ranges are inclusive. All eligible automatic and selected manual rules apply to the same subtotal, each rounded HALF_UP, with explicit signed effects. Stable query ordering does not imply winner precedence. Snapshot entities validate document/definition tenant/type/base and copy commercial values, preserving completed history.
- OfficialCatalogPage cancels obsolete search results; party/product search selectors also discard obsolete search/detail resolution responses. Sale/receipt edit forms remount by document ID/update timestamp after reload, and request payloads carry decimal strings rather than frontend floating-point products.

## F. Desktop/backend contract mismatches

| Area | Observed comparison | Classification |
| --- | --- | --- |
| Party creation | Type-conditional frontend identity validation versus submission/backend validation of both retained values | Confirmed C3 |
| Producer selection | Optional customer-risk property treated as warning when absent | Confirmed C2 |
| Risk editor | Local cancel/normalized-save state differs from persisted/returned risk | Confirmed C5 |
| Commercial actions | Displayed entity and route mutation target can differ | Confirmed C1 |
| Manual chips | UI permits adding a rule it marks invalid; server rejects it | Confirmed C4 |
| Rule help/versioning | Manual selection exists; clone retains all financial terms despite instructions suggesting a rate-change path | Confirmed C6; immutable terms themselves are intended |
| Preview base range | Operational allowed subtotal can exceed preview DTO maximum | Confirmed C7 |
| Negative projected total | Preview can display negative total; completion rejects it using `money` | Question H1; informative preview does not promise successful completion |
| Product option management | Backend supports create and active status APIs. Desktop lists options and implicitly creates them via product edits, but has no dedicated create/status API wrapper or management surface in the inspected sources | Capability/UI gap; confirm intended admin surface before calling it a defect |
| Grade input | Create/UpdateProductRequest has `@Size` but omits `@SafeText` on grade while category/variety and ProductCatalogOptionRequest apply it. The resolve path cleans/folds but does not call that text validator | Validation asymmetry; no unsafe sink or exploit established. Consider consistent validation under the agreed text policy |
| Product edit body | Shared payload includes readonly `code`; UpdateProductRequest does not bind a code mutation | Redundant body field, not demonstrated SKU override |
| Frontend types | Definition preview types omit additive auto/manual/calculated-total fields used by the operational clients; sale/receipt ProductResponse types are subsets of the richer product response. Definition decimal types say string while backend fields are BigDecimal without per-field string serialization | Type drift/partial projections; current inspected displays do not demonstrate a missing-field crash. Verify actual wire serialization and large returned values later |
| Documentation/current behavior | Official-catalog document says default official tab; ProductPages currently initializes the organization tab. Numbering document predates V51 account registration | Stale or changed contract; current intent unresolved, not an invented implementation defect |

No unreachable Stage 2 route, UI action lacking its existing mutation endpoint, or controller protected only by UI visibility was confirmed. Product-option administration is the specific unconnected capability noted above. No arbitrary mutable-rule financial edit API was expected merely because the requested review flow mentioned “edit”.

## G. Stage 1 risks: resolved, strengthened or still open

| Prior risk | Stage 2 evidence | Result |
| --- | --- | --- |
| R1 — missing service scope validation behind guarded controllers | Customer/Producer `findById`, `findByOrganization`, `updateActive` do not independently enforce CurrentUser owner; their controllers do. Commercial definition create/list/detail likewise rely on controller guards, while status/clone/expiry/overlaps/preview recheck owner. Product services/media/official paths and party create/edit/search have owner checks. Bounded sale/receipt create/complete caller traces also illustrate controller-protected service entrypoints. | **Strengthened as a service-entrypoint risk; no HTTP IDOR confirmed.** Preserve current controller guards and consider narrow service-owner validation for externally callable entrypoints. Internal evaluators must remain explicit about trusted organization arguments rather than blindly requiring a request-bound principal. |
| R2 — inactive assignments / branchScope sentinel misuse | No file in the five fully inspected core modules calls `branchScope`. They are intentionally organization-wide; OrganizationNotice states branch selection does not change the list. Traced sale/receipt create/update/complete checks active organization/company/branch and owned master-data refs; controller create/complete access checks remain. | **Mitigated for inactive operational writes in these traced consumers; globally still open.** No sentinel misuse found in Stage 2 because these modules do not consume that scope object. Historical reads and other branch-scope consumers are not dismissed. |
| R5 — UserBranchAccess lacks constructor ownership validation / read filtering relies on safe writers | No Stage 2 core module reads or writes UserBranchAccess. Product-option, risk, manual-rule and charge relationships have their own ownership checks but do not prove the branch-assignment invariant. | **Still open globally; these modules eliminated as assignment writers.** No new assignment writer, exploit or resolving database invariant was found. Do not mark R5 resolved from an unrelated association's validation. |

No unrelated Stage 1 confirmed finding or risk was reopened. Previously inspected CurrentUser, AccessControlService, AuthContext and organization context were not promoted to new Stage 2 coverage.

## H. Unresolved business-rule questions

1. Should a negative projected commercial total be returned with an explicit “cannot complete” warning, or rejected like production? Should aggregate precision/final-total validation be identical even though preview is informational? Preserve identical per-rule evaluation either way.
2. Do party type changes require clearing the other identity field, or can both TCKN/VKN legitimately coexist? Align conditional forms/payload validation without adding an unsupported natural-key uniqueness rule.
3. Are customer/producer status changes mandatory critical audit events? Is duplicate legal identity/name within one organization allowed, and are customer and producer roles for the same legal party intentionally separate records?
4. Should inactive category/variety/grade options block an unrelated name/image/unit edit that retains an existing option? ProductCatalogService currently rejects inactive resolved options even when unchanged. Is a catalog-option activation surface intended for desktop administrators?
5. Is the unit-history guard intended to include all draft consignment references and future document kinds? ProductService checks its explicit history repositories; completeness against unreviewed operational modules remains a later-stage task.
6. Are rules intentionally organization-wide across all companies/branches? Current request/schema/UI/service contracts say yes; no branch/company applicability field was found. There is no source basis to invent branch-specific precedence.
7. Which clock defines desktop “today”/effective badges when a workstation is outside Turkey or misconfigured? Customer risk uses Europe/Istanbul server dates; desktop rule badges/default dates use workstation local dates. Chosen transaction dates are correctly LocalDate inputs, but a central business-date display policy was not established.
8. Is the current organization tab the desired product default, or should the older official-catalog document govern? V51 also makes the old numbering inventory's treasury-account classification obsolete; later financial review must resolve that module's supplied-code policy.
9. Must image acceptance prove a decodable image and impose pixel limits, or are size/type/signature checks sufficient? No decoder/pixel validation exists; no browser-executable upload type was found. Filesystem/symlink permissions and deployed multipart limits were not tested.
10. What are the intended preview/operational maximum subtotal and wire decimal representation? Correct C7 against that contract; do not silently lower an operational limit just to match preview.

The official reference seed was inspected as production SQL. This stage did not re-extract or independently certify the external ministry PDF, refresh an official service catalog, or assume source-key identities equal provider IDs.

## I. Minimal recommended corrections — not implemented

First correct C1's entity/route identity gate and stale-response handling. Then fix C2's present-risk predicate, C3's type-aware identity payload, C4's invalid unselected-chip gate, and C5's risk edit baseline/reset. Update C6's instructions using existing capabilities. Align C7 after confirming the money-domain ceiling.

For the risks, verify product-media interleavings before choosing a locking/version strategy; unify normalization only after checking legacy collisions; retain the catalog-option unique key and handle creation conflicts deliberately. Add narrowly scoped service-owner checks for Stage 1 R1 where service entrypoints are externally usable. Resolve audit/text/catalog UI questions before expanding functionality. Preserve atomic numbering, tenant constraints, server eligibility checks, immutable commercial terms and snapshots.

No application patch, migration, dependency, architecture change or feature implementation was made. Applied migration files must not be edited; any eventual data normalization needs an explicitly reviewed forward migration.

## J. Regression tests to add later — not run

| Area | Required cases |
| --- | --- |
| C1 detail identity | Navigate A → overlap B with delayed/failed B fetch and superseded A response; no A display can submit B mutation. Confirmations/expiry belong to the loaded ID; route changes reset dependent state. |
| C2 producer selector | Producer without risk renders no risk badge. Customer NORMAL/WARNING/BLOCKED renders the correct badge. |
| C3 party type | Switch Individual ↔ Company with invalid/valid retained identities; no hidden identity can cause inaccessible feedback. Cover both customer and producer. |
| C4 manual selections | Persisted inactive/expired/type-invalid rule may be removed; once unselected it cannot be re-added. Active valid manual rules still work. Cover sale/receipt and date changes; preserve server denial for forged IDs. |
| C5 risk editor | Cancel discards values; reopening uses current response; NORMAL clears reason/dates in form and server; customer-ID changes reset baseline; intentional in-progress edits are not silently overwritten. |
| C6 guidance | Detail text points to actual manual selection and valid new-rule creation; cloned terms remain immutable and equal to source terms. |
| C7 preview ceiling | Same allowed large base is accepted by preview and calculator/operational input domain, including a subtotal immediately above 1,000,000,000 and upper precision boundaries. |
| Tenant/role authorization | Direct endpoint calls with foreign owner IDs, same-tenant unauthorized roles, forged body owner/number fields, foreign options/variants/manual IDs and mismatched master refs. Include internal service calls targeted by R1; shared official reference reads remain allowed only through authorized org contexts. |
| Active/risk gates | Inactive customer/producer/product/hierarchy on create/edit/completion; customer block effective today versus sale date; inclusive start/end, future/expired risk, NORMAL reset. Test inactive historic detail access separately from new selection. |
| Number allocation | Concurrent same-org/type and different-org/type allocation, multiple branches sharing counter, rollback/retry/idempotency, seven-plus-digit padding, legacy initialization, supplied-number rejection, immutable owner/reference/counter. Requires later authorized database tests, not an in-memory max+1 substitute. |
| Catalog/variants | Case/Turkish/Unicode accent normalization, legacy accented names, option get-or-create contention, org/type uniqueness, inactive option retention policy, official source/name/notification-unit mapping, linked UUID/status preservation, code collisions and repeated/new-tenant materialization. Compare persisted reference tuples to pinned local artifact in an authorized later test. |
| Product media | Foreign-product read/write/remove, traversal/separator names, zero/oversize/type/signature mismatch, forged signature-only content as policy requires, rollback/commit cleanup, two concurrent replacements and image + ordinary edit interleavings. |
| Commercial parity | Exact per-rule rounded amounts/signs and sums for fixed/percentage/automatic/manual mixes, overlapping stacked rules, inclusive dates, legacy exclusion, invalid/manual foreign IDs, immutable completion snapshots after subsequent status/end changes. Define expected negative/overflow preview behavior first. |
| Wire/UI contracts | Actual JSON decimal representation, very large decimal precision, additional ProductResponse/preview fields, obsolete option/search responses, selected master-data refresh, and active-only product/party selection across required operational consumers. |

## Work record and stopping point

Changed files are documentation and review tooling only under `docs/review-stage-2/`: `README.md`, `FLOW_TRACE.md`, `FILES_REVIEWED.md`, `coverage-checklist.csv`, `reviewed-files.csv`, `context-files.csv`, `metrics.json`, `read_sources.py`, `generate_record.py`. No migrations were added. No architectural decision was implemented; the recommendations above preserve the existing modular monolith and trusted owner relationships.

Commands used: read-only git branch/revision/status/diff checks; `rg` path/text searches; `type` source/document reads; `python docs\review-stage-2\read_sources.py <batch-or-path[@range]>`; `python docs\review-stage-2\generate_record.py` to format this separate inspection ledger; and documentation/ledger consistency checks. Documentation-only `apply_patch` writes created these artifacts. Initial PowerShell execution was blocked by OS policy, so commands used `cmd.exe`; reader/quoting/path lookup failures were corrected in documentation tooling only. The Python helpers read local text/CSV and write review artifacts, without importing or executing application code. No Maven/npm or prohibited runtime/network command was used.

**Stage 2 is complete at the source-inspection level. Stop here and await approval before Stage 3 or any correction.** Risks, deployment/concurrency outcomes and the business questions above remain unresolved as stated.
