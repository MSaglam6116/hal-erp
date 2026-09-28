# Risk and policy-question reconciliation

**54 original risk records; 53 remaining.** Remaining: Medium15 / Low32 / UNSPECIFIED6; Critical0 / High0. Only S5-R4 is superseded/split. An unrated foundation risk is not implicitly Low. A later reviewed caller does not automatically close a different service-entrypoint risk.

## Risk accounting

| Original record | Original severity | Final status | Evidence / reconciliation |
| --- | --- | --- | --- |
| Stage 1 R1 | UNSPECIFIED | OPEN | [Stage 1:115](../review-stage-1/README.md#L115) Later actual callers retain controller guards and tenant checks. No new reachable IDOR established. Different application-service sites are a boundary pattern, not one automatic global permission patch. |
| Stage 1 R2 | UNSPECIFIED | OPEN | [Stage 1:116](../review-stage-1/README.md#L116) New normal operations generally validate active branch/company; historical reads/reversals differ deliberately. Sentinel consumers scoped safely where followed; remaining policy is explicit, not a cross-tenant defect. |
| Stage 1 R3 | UNSPECIFIED | OPEN | [Stage 1:117](../review-stage-1/README.md#L117) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 1 R4 | UNSPECIFIED | OPEN | [Stage 1:118](../review-stage-1/README.md#L118) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 1 R5 | UNSPECIFIED | OPEN | [Stage 1:119](../review-stage-1/README.md#L119) Stage 11 O establishes surviving independent assignment FKs. Reviewed writers validate ownership. Defense-in-depth risk remains without a demonstrated foreign assignment HTTP path. |
| Stage 1 R6 | UNSPECIFIED | OPEN | [Stage 1:120](../review-stage-1/README.md#L120) Foundation responses remain sanitized. Provider diagnostic bounds and support redaction have concrete narrower risks; no actual secret leak established. |
| Stage 2 S2-R1 | Medium | OPEN | [Stage 2:115](../review-stage-2/README.md#L115) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 2 S2-R2 | Low | OPEN | [Stage 2:116](../review-stage-2/README.md#L116) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 2 S2-R3 | Low | OPEN | [Stage 2:117](../review-stage-2/README.md#L117) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 2 S2-R4 | Low | OPEN | [Stage 2:118](../review-stage-2/README.md#L118) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 2 S2-R5 | Low | OPEN | [Stage 2:119](../review-stage-2/README.md#L119) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 3 S3-R1 | Medium | OPEN | [Stage 3:95](../review-stage-3/README.md#L95) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 3 S3-R2 | Low | OPEN | [Stage 3:96](../review-stage-3/README.md#L96) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 3 S3-R3 | Low | OPEN | [Stage 3:97](../review-stage-3/README.md#L97) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 4 S4-R1 | Medium | OPEN | [Stage 4:144](../review-stage-4/README.md#L144) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 4 S4-R2 | Low | OPEN | [Stage 4:145](../review-stage-4/README.md#L145) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 4 S4-R3 | Low | OPEN | [Stage 4:146](../review-stage-4/README.md#L146) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 4 S4-R4 | Low | OPEN | [Stage 4:147](../review-stage-4/README.md#L147) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 5 S5-R1 | Medium | OPEN | [Stage 5:178](../review-stage-5/README.md#L178) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 5 S5-R2 | Low | OPEN | [Stage 5:179](../review-stage-5/README.md#L179) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 5 S5-R3 | Low | OPEN | [Stage 5:180](../review-stage-5/README.md#L180) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 5 S5-R4 | Medium | SUPERSEDED_SPLIT | [Stage 5:181](../review-stage-5/README.md#L181) Per-sale reservation/issue race is now confirmed S9-C2. Distributed uncertainty is retained in S9-R2. Operational/legal cancellation policy remains questions. Retain original history; exclude only this superseded record from remaining-risk count. |
| Stage 5 S5-R5 | Medium | OPEN_PARTIALLY_SUPERSEDED | [Stage 5:182](../review-stage-5/README.md#L182) HKS committed-marker/network portion is followed in S8-R1. Claim insertion/cancellation and other cross-module concurrency obligations remain; do not treat the entire risk as closed. |
| Stage 6 S6-R1 | Medium | OPEN | [Stage 6:193](../review-stage-6/README.md#L193) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 6 S6-R2 | Low | OPEN | [Stage 6:194](../review-stage-6/README.md#L194) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 6 S6-R3 | Low | OPEN | [Stage 6:195](../review-stage-6/README.md#L195) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 6 S6-R4 | Low | OPEN | [Stage 6:196](../review-stage-6/README.md#L196) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 6 S6-R5 | Low | OPEN | [Stage 6:197](../review-stage-6/README.md#L197) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 7 S7-R1 | Medium | OPEN | [Stage 7:220](../review-stage-7/README.md#L220) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 7 S7-R2 | Low | OPEN | [Stage 7:221](../review-stage-7/README.md#L221) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 7 S7-R3 | Low | OPEN | [Stage 7:222](../review-stage-7/README.md#L222) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 7 S7-R4 | Low | OPEN | [Stage 7:223](../review-stage-7/README.md#L223) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 8 S8-R1 | Medium | OPEN | [Stage 8:317](../review-stage-8/README.md#L317) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 8 S8-R2 | Medium | OPEN | [Stage 8:318](../review-stage-8/README.md#L318) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 8 S8-R3 | Low | OPEN | [Stage 8:319](../review-stage-8/README.md#L319) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 8 S8-R4 | Low | OPEN | [Stage 8:320](../review-stage-8/README.md#L320) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 8 S8-R5 | Low | OPEN | [Stage 8:321](../review-stage-8/README.md#L321) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 9 S9-R1 | Medium | OPEN | [Stage 9:262](../review-stage-9/README.md#L262) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 9 S9-R2 | Medium | OPEN | [Stage 9:264](../review-stage-9/README.md#L264) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 9 S9-R3 | Medium | OPEN | [Stage 9:266](../review-stage-9/README.md#L266) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 9 S9-R4 | Low | OPEN | [Stage 9:268](../review-stage-9/README.md#L268) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 9 S9-R5 | Low | OPEN | [Stage 9:270](../review-stage-9/README.md#L270) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 9 S9-R6 | Low | OPEN | [Stage 9:272](../review-stage-9/README.md#L272) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 10 S10-R1 | Low | OPEN | [Stage 10:294](../review-stage-10/README.md#L294) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 10 S10-R2 | Medium | OPEN | [Stage 10:295](../review-stage-10/README.md#L295) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 10 S10-R3 | Low | OPEN | [Stage 10:296](../review-stage-10/README.md#L296) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 10 S10-R4 | Low | OPEN | [Stage 10:297](../review-stage-10/README.md#L297) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 10 S10-R5 | Low | OPEN | [Stage 10:298](../review-stage-10/README.md#L298) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 10 S10-R6 | Low | OPEN | [Stage 10:299](../review-stage-10/README.md#L299) Stage 11 UTC Clock does not establish JVM LocalDate/DB/workstation agreement. Deployment-specific midnight verification remains. |
| Stage 11 S11-R1 | Medium | OPEN | [Stage 11:222](../review-stage-11/README.md#L222) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 11 S11-R2 | Medium | OPEN | [Stage 11:223](../review-stage-11/README.md#L223) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 11 S11-R3 | Low | OPEN | [Stage 11:224](../review-stage-11/README.md#L224) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 11 S11-R4 | Low | OPEN | [Stage 11:225](../review-stage-11/README.md#L225) Retain original scope/severity; no later documented resolution sufficient to close this record. |
| Stage 11 S11-R5 | Low | OPEN | [Stage 11:226](../review-stage-11/README.md#L226) Retain original scope/severity; no later documented resolution sufficient to close this record. |

## Original risk evidence

### Stage 1 R1

| R1: Organization service boundaries depend on controller guards | `OrganizationService` lines 25–60, `CompanyService` and `BranchService` public ID-based reads/mutations have no `CurrentUser`/access predicate. Controllers do have ownership/role guards. `UserService` read methods also rely on controller role gating, while enforcing tenant scope. | Future internal callers can bypass controller policy if they call these services without equivalent validation. Verify caller contracts in later stages before classifying any reachable bypass. Minimal direction: validate tenant/role at public application boundaries, or explicitly isolate trusted internal operations. Do not blindly add a tenant guard to platform provisioning. |

Status: OPEN; links: Stage3:S3-R1;Stage4:S4-R1;Stage5:S5-R1;Stage6:S6-R1;Stage8:S8-R4;Stage10:S10-R1. Later actual callers retain controller guards and tenant checks. No new reachable IDOR established. Different application-service sites are a boundary pattern, not one automatic global permission patch.

### Stage 1 R2

| R2: Active-state and branch-scope semantics differ across layers | `AccessControlService.mayAccessBranch`, 168–171, checks organization/assignment but not active flags; `branchScope`, 157–163, includes inactive assignments. `/me` omits them. Empty scope and ORG_ADMIN scope use an organization UUID as a nonempty list sentinel at 155/165. | Historic reads may legitimately remain accessible. Verify each later consumer checks the scope booleans and scopes tenant queries; verify new operations validate branch/company active state. No failed consumer or cross-tenant query was established here. |

Status: OPEN; links: S3-Q2;S4-Q6;S6-Q3. New normal operations generally validate active branch/company; historical reads/reversals differ deliberately. Sentinel consumers scoped safely where followed; remaining policy is explicit, not a cross-tenant defect.

### Stage 1 R3

| R3: Foreign user IDs are locked before ownership rejection | `UserService.requireOwnOrganizationForUpdate`, 187–190, calls the global locking query in `AppUserRepository`, 19–21, then checks organization. | A foreign UUID cannot be modified through the inspected service, but may briefly contend on another tenant's row. Verify lock timeout/contention impact later. Small direction: query/lock by ID and trusted organization together. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 1 R4

| R4: Security-version increments may race across password/access changes | `AppUser.securityVersion` is a plain field (35–36), increments in memory (59–72), with no entity `@Version`. `AuthService.changePassword`, 138–145, uses an unlocked read/save; administrator access/reset paths lock the organization/user. `PlatformUser` also lacks an optimistic version for concurrent password changes. | Two operations may read version N and both save N+1; one security change can then fail to invalidate a token issued between commits. Verify actual persistence update/concurrency behavior with coordinated transactions later. Consider one consistent user lock order or atomic increment/optimistic concurrency handling. No database race was executed. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 1 R5

| R5: Branch assignment ownership is enforced at service creation, not in the assignment entity | `UserService.loadBranches`, 204–214, validates ownership; `UserBranchAccess` constructor, 25, only stores both entities. `/me` assignment traversal does not independently compare branch organization. | Verify later assignment writers and migration constraints before claiming a cross-tenant assignment can be created. Existing reviewed public writers validate ownership. Adding read-side owner filtering can provide defense in depth. |

Status: OPEN; links: S1-Q7. Stage 11 O establishes surviving independent assignment FKs. Reviewed writers validate ownership. Defense-in-depth risk remains without a demonstrated foreign assignment HTTP path.

### Stage 1 R6

| R6: Error/log safety depends on later exception producers | `GlobalExceptionHandler.handleUnexpected`, 407–420, returns a safe reference ID but logs the throwable at 414; many typed handlers return domain exception messages. Data-integrity diagnostics are deliberately sanitized at 394–404. | Inspect later integration/business exception producers for secret-bearing messages before asserting a leak. No password/hash/token leak was identified in these foundation responses. Maintain safe client errors and constrain secret-bearing exception logging if found. |

Status: OPEN; links: Stage9:S9-R4;Stage11:S11-R3. Foundation responses remain sanitized. Provider diagnostic bounds and support redaction have concrete narrower risks; no actual secret leak established.

### Stage 2 S2-R1

| S2-R1 / Medium | ProductMediaService `replace/remove` at 11–14 reads the Product through unlocked `findById`; Product has no version field. ProductService status/edit uses a row lock. Two image writers, or image + ordinary edit, can load old metadata concurrently; filesystem cleanup schedules deletion using the old filename. | Verify actual ORM update columns and concurrent interleavings under authorized persistence tests. Look for a lost image pointer, a pointer restored to a deleted file, or an orphaned upload. Use the same product row lock in media mutations, or a verified optimistic-concurrency policy, and retain transaction-completion cleanup. No directory traversal or remote-upload exploit was confirmed. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 2 S2-R2

| S2-R2 / Low | ProductSelector/PartySelector resolve an already selected ID once and skip reload when its ID is unchanged. Product/party eligibility and customer risk can change in another session. Product list search also lacks superseded-response rejection; official-catalog search does implement it. | Verify stale labels/risk/active state after a concurrent master-data edit or overlapping searches. Refresh selected metadata at an appropriate boundary; discard obsolete list responses. Operational services still reject inactive/blocked records, so this is not an authorization bypass. Foundation session-state C1 is not reopened here. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 2 S2-R3

| S2-R3 / Low | ProductCatalogService `resolve/createOption` at 16–17 is find-then-insert under a unique organization/type/normalized-name key. Two distinct product creations can concurrently discover the same new option missing and one can hit a conflict, despite nonconflicting SKUs. | Later verify transaction/conflict handling. Preserve uniqueness; consider a narrow insert-if-absent + reread strategy appropriate to the transaction, without retrying blindly in a failed persistence transaction. No duplicate number/option persistence was demonstrated. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 2 S2-R4

| S2-R4 / Low | V26 normalization at 32/44/47 uses uppercase plus a limited Turkish-letter translation; current ProductTextNormalizer.fold at 9 uses Unicode decomposition/mark removal and dotless-i handling. If pre-V26 data contains non-Turkish accents, e.g. `Jalapeño`, old normalized keys/search text can differ from current `JALAPENO`. Later materialization SQL also uses limited translation. | Inspect legacy normalized rows under a separately authorized data review; reconcile migration-time and runtime folding without renaming identities or editing applied migrations. Current seed spellings were read; no affected deployed row was assumed. A new data-fix migration would require collision analysis first. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 2 S2-R5

| S2-R5 / Low | CustomerService/ProducerService `updateActive` at 71–74 saves status without an audit call, unlike create/edit/risk and product/rule activation. Their status changes affect eligibility for new operations. | Confirm the required master-data audit policy. If these are critical status changes, record ACTIVATE/DEACTIVATE with actor/scope/from/to and skip no-ops. The omission is source-confirmed; classification as a mandatory audit defect needs an explicit business-audit contract. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 3 S3-R1

| S3-R1 / Medium — trader service entrypoints depend on caller authorization | GoodsReceiptService `createFromInboundDraft` 115–150, `findByBranch` 198–201, `search` 220–230, `findById` 234–238, `complete` 242–309 and `cancel` 379–394 lack independent current-user owner/branch checks. `getForUpdate` 397–399 is ID-only. Update and reverse explicitly check access. AuditService.record 55–66 indirectly rejects a foreign organization in mutating paths, but does not validate branch assignment or caller role; it does not protect reads. | Every production caller found is either the guarded GoodsReceiptController or the organization/branch-checked HKS conversion path. No reachable unguarded HTTP caller was found. Stage 1 R1 is strengthened specifically for service reads and same-organization branch/role policy, with cross-organization mutation mitigated by audit rollback. Verify trusted internal contracts; consider narrow receipt/branch guards. Do not invent a SUPER_ADMIN tenant bypass. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 3 S3-R2

| S3-R2 / Low — list/detail loaders can retain superseded responses | ReceivingListPage 76–105 and consignment list 49–64 lack request generations/cleanup. GoodsReceiptDetailPage 35–55 keeps the old receipt while loading; consignment detail 171–180 has neither entity reset nor loading identity gate. | Overlapping filter/refresh requests or same-component route changes can present stale rows/counts/detail; verify normal navigation and response ordering in future UI checks. Detail mutations use the loaded entity's ID, so they do not reproduce C2's route-ID write mismatch, but stale actions/dialogs can remain available. Clear/gate stale identity and ignore superseded requests. This is separate from prior session-state findings. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 3 S3-R3

| S3-R3 / Low — concurrent draft edits have no stale-write contract | Receipt repository write locks serialize update/complete/reverse; both receipt aggregates have no version field, and update DTOs contain no expected revision or timestamp. Each update replaces the full draft item set. | Two operators can submit different snapshots sequentially after loading the same draft. Determine whether last-save-wins is intended before calling this a defect. If conflict detection is required, use a small expected-revision/optimistic-concurrency contract. There is no evidence of duplicate completion from this absence. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 4 S4-R1

| S4-R1 / Medium — read service boundary relies on callers | InventoryQueryService:37–48/71–81, InventoryMovementQueryService:54–77 and InventoryOperationSummaryService:34–46 take branch/lot IDs without CurrentUser owner/access checks. Master/lot filter compatibility is validated but caller access is not. Discovered HTTP calls are all guarded in InventoryController:37–105. | Carry forward Stage 1 R1; define trusted internal entrypoints and audit new noncontroller callers when their modules are reviewed. No presently reachable unauthorized HTTP read is asserted. Adjustment/transfer service owner/branch checks mitigate this risk locally. Mutation role checks still live at controllers. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 4 S4-R2

| S4-R2 / Low — concurrent draft editors can overwrite each other | StockTransferService:10 locks and replaces DRAFT items; StockTransfer:4–7 has no version and request DTO has no expected revision. Two previously loaded editors serialize but the later stale payload still replaces the earlier update. | Extends Stage 3 S3-R3, not a duplicate completion claim. Confirm whether last-save-wins is accepted or stale-save conflict is required; only then choose an expected revision/version. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 4 S4-R3

| S4-R3 / Low — overlapping inventory loaders can present stale scope/balances | InventoryListPage:23–31 clears rows but has no generation guard; InventoryProductDetailPage:27–44 and LotDetailPage:22–36 similarly accept late results. Movement/summary/transfer list loaders retain data with no generation/identity tag. StockTransferFormPage:34 loads source stock without cancellation and finds displayed stock by product alone at 46. | Later controlled UI verification should delay/reorder requests for different scopes/filters. Keep query results attached to branch/product/unit/filter identity and clear/reset history page when scope changes. AppShell's ordinary global branch switch navigates back to inventory and mitigates some reuse paths; this does not dismiss late same-component requests or the separate confirmed mutation identity issues. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 4 S4-R4

| S4-R4 / Low — summary/history day boundaries use different timezones | Summary service:19/40–41 uses Europe/Istanbul; InventoryMovementsPage:72–73 turns the linked dates into Instants using the desktop's local timezone. | Verify supported desktop timezone configurations. Outside Istanbul-equivalent offsets, a summary's “Hareketleri Gör” can include/exclude different near-midnight movements. Normalize the shared business-day contract if other local timezones are supported. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 5 S5-R1

| **S5-R1 / Medium — sale service entrypoints depend on caller authorization** | SaleService.create:103, branch reads/search:185–203, findById:205, complete:212 and cancel:286 lack independent caller branch/role checks. Only update calls requireSaleAccess:463. AuditService.record:55–66 indirectly rolls back foreign-organization mutations but does not enforce branch assignment or role; reads lack that guard. SaleLastPriceService checks organization but relies on the controller for branch assignment/customer authorization. | Production executable SaleService callers discovered are the guarded SaleController; HKS references are lifecycle comments. No additional unguarded HTTP caller was found. Carry Stage 1 R1 forward as trusted service-boundary risk. Preserve controller guards; define narrow service owner/branch expectations for future internal callers without blindly imposing request roles on every trusted helper. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 5 S5-R2

| **S5-R2 / Low — serialized stale draft overwrite** | Sale has no version; UpdateSaleRequest has no expected revision; update:141–181 locks DRAFT and replaces the full item set. | Extends S3-R3/S4-R2. Two editors' old snapshots can save serially; decide whether last-save-wins is accepted. If conflicts are required, add a narrow expected revision contract. This is distinct from confirmed wrong-route C2 and does not establish duplicate completion. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 5 S5-R3

| **S5-R3 / Low — stale lists and advisory lookups** | SalesListPage:28–42 accepts responses without generation/cleanup and retains prior rows/counts on failure. EditSalePage:40–48 stock refresh similarly accepts late results. SaleForm last-price/preview effects do reject late effects, but retain advisory values while a replacement request is pending. | Verify reordered filter/refresh/customer/branch requests and pagination after scope changes. Ordinary AppShell branch switching clears remembered state/navigates to the list, mitigating some reuse. Keep displayed result identity tied to its query and label advisory values appropriately. Backend stock/risk/price input checks remain authoritative; detail/edit mutation identity is already C1/C2. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 5 S5-R4

| **S5-R4 / Medium — e-invoice per-sale claim and cancellation timing are not atomic** | SaleEInvoiceIssuanceService:65–94 performs unlocked sale/status/latest-submission reads, registry work, separate number allocation and writer call. Writer:31–50 checks only invoice number. V53:18 is a nonunique sale index. Local sale cancellation has no submission check. Embedded issue uses state busy without request identity. | Under later authorized controlled persistence/provider-stub tests, check concurrent issue calls, cancellation during registry lookup/pending creation and lost-response retries. Two prechecks can both pass; no runtime duplicate/invalid invoice is claimed here. Establish a short atomic per-sale issue reservation with current lifecycle/repeat identity, then perform network work outside it. Decide which existing document states block or flag local cancellation. |

Status: SUPERSEDED_SPLIT; links: Stage9:S9-C2;Stage9:S9-R2;S5-Q1;S9-Q7. Per-sale reservation/issue race is now confirmed S9-C2. Distributed uncertainty is retained in S9-R2. Operational/legal cancellation policy remains questions. Retain original history; exclude only this superseded record from remaining-risk count.

### Stage 5 S5-R5

| **S5-R5 / Medium — downstream cancellation serialization remains incomplete** | Cancellation locks sale then matching settlement headers; eligibility reads COMPLETED without locking the sale. A newly inserted/confirmed claim can race cancellation's claim discovery. HKS final marker commits before network, and local cancellation does not lock/change the HKS allocation/notification. | Verify cancellation versus draft-claim creation/confirmation and the HKS final-marker-to-send window. C3/C4 are sequential source defects, not speculative race findings; correcting their gates does not alone define every concurrent outcome. Agree on lock order/reservation/review protocol without provider calls inside stock transactions. |

Status: OPEN_PARTIALLY_SUPERSEDED; links: Stage8:S8-R1;Stage5:S5-C4. HKS committed-marker/network portion is followed in S8-R1. Claim insertion/cancellation and other cross-module concurrency obligations remain; do not treat the entire risk as closed.

### Stage 6 S6-R1

| **S6-R1 / Medium — financial service entrypoints rely on controller scope/role gates** | FinancialQueryService:49–103 loads UUID/org arguments without CurrentUser validation. FinancialTransactionService:51/102 checks party against branch-derived org, not caller branch assignment; cancel:76/126 relies on controller branch access. TreasuryLedgerService:26 checks current organization/active account but not branch assignment. Audit indirectly rolls back foreign-org mutations; it does not supply role/branch policy. Actual HTTP FinancialController has independent role/owner/branch guards. | Stage 1 R1 strengthened, no newly reachable HTTP IDOR established. Keep guarded callers; add narrow owner/branch contracts for public request-facing application entrypoints or explicitly isolate trusted internal ledger operations. Treasury account/transfer services already repeat owner/access checks, but mutation roles remain at controllers. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 6 S6-R2

| **S6-R2 / Low — active-party/hierarchy decision is not serialized with deactivation** | FinancialTransactionService activeBranch:151–155 and customer/producer reads at 54/105 use unlocked findById; account lock serializes treasury funding but not party/branch deactivation. | If policy requires active at commit, interleave deactivation with collection/payment create before choosing master/branch lock or version validation. Current source does validate active at the check; a runtime race was not demonstrated. Historical cancellation need not require the party active. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 6 S6-R3

| **S6-R3 / Low — overlapping filter/page/list requests can retain out-of-order results** | AccountsListPage:22–32, TreasuryPages:23, TreasuryStatementSection:8 and TreasuryTransferPages:8 have no latest-request check. Treasury statement/transfer pagination remains clickable during fetch; refresh/filter state and returned data may diverge. | Delay/reorder requests and assert newest party/filter/page/account identity. Apply a small request generation/abort guard and pending pagination policy. Wrong-route mutations are already confirmed separately as C3/C4; this risk concerns list/filter/period presentation. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 6 S6-R4

| **S6-R4 / Low — treasury account create has no retry identity** | TreasuryController:7 and treasury API:14 do not use CreateSubmissionService/key. NewTreasuryAccountPage:33 uses only React busy state. Blank code yields a fresh generated KSA code for each request; explicit code uniqueness is a guard only for that supplied code. | A lost success followed by retry can create two separate accounts with identical name/scope and distinct generated codes. Decide whether account-creation retries require replay identity; if so use the existing narrow submission mechanism. Do not deduplicate intentional accounts by name. No duplicate ledger posting follows merely from this risk. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 6 S6-R5

| **S6-R5 / Low — some treasury form fields remain editable during a pending save** | NewTreasuryAccountPage:34, OpeningBalanceDialog:44 and NewTreasuryTransferPage:9 disable action buttons but not form inputs. Success navigates/closes and clears dirty state without comparing edits made after request capture; transfer reverse dialog always passes busy=false at :10. | Verify delayed save plus input edits/navigation. Freeze inputs while posting or preserve an explicit request snapshot and unsaved changes until resolved; add actual pending state to reverse confirmation. Server locking/unique keys prevent repeated reversal, so no duplicate compensation defect is asserted. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 7 S7-R1

- **S7-R1 / Medium — Commission input precision can diverge from its persisted rate.** Rate NUMERIC(7,4) and money NUMERIC(19,2) coexist with unnormalized request BigDecimals, no @Digits guards and immediate calculations on the managed object ([domain:53](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerConsignmentSettlement.java#L53), constructor 99; [service:298](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java#L298)). For gross 100000 and input rate 1.23444, raw calculation gives 1234.44 while persisted rate 1.2344 implies 1234.40. Whether Hibernate refreshes these ordinary fields at the relevant flush must be verified later; no ORM/DB experiment was run. Define/reject precision or canonicalize before all calculations, rather than relying on database rounding.

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 7 S7-R2

- **S7-R2 / Low — Serialized updates do not reject stale operator snapshots.** @Version/header locks protect overlapping database writes, but DTOs carry no expected revision. A stale PUT obtains the latest row then replaces its inputs; another operator's recalc can change totals after this UI loaded them, and confirm does not carry expected approved values. Whether confirmation requires explicit approval of a specific revision is a business contract to resolve. This is separate from confirmed route identity C2 and sale eligibility Stage 5 C4.

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 7 S7-R3

- **S7-R3 / Low — Multi-header cancellation locks lack deterministic ordering.** Cancellation is sale → affected settlement headers; the hook uses a Set and locks headers without sorting (service 232–237). Settlements can contain different portions of multiple sales. Concurrent cancellations touching overlapping headers need a lock-order/deadlock test; deadlock outcome was not observed or asserted. The database would roll back a victim, not leave a partial cancellation. Future C4 fixes must avoid header → sale locking opposite the existing sale → header order.

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 7 S7-R4

- **S7-R4 / Low — Request identity and pending-form protections are incomplete.** Draft creation has a synchronous UI submission lock but no persistent request key; a successful response lost in transit then retried can create an additional empty/new-eligibility draft and ICM, while claim uniqueness prevents duplicate active portions. Detail uses asynchronous busy state without a synchronous submission guard; fields remain editable during mutations, and there is no dirty-navigation guard. Duplicate financial confirmation/reversal remains protected. Later verify retry/deduction behavior and input-loss expectations before deciding whether idempotency or a pending-form guard is required.

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 8 S8-R1

| **S8-R1 / Medium — remote fate and lifecycle ordering after a committed marker** | [Worker:41–54](../../backend/src/main/java/com/halerp/backend/hks/application/HksSubmissionWorker.java#L41), [DispatchTransactions:85](../../backend/src/main/java/com/halerp/backend/hks/application/HksDispatchTransactions.java#L85), expired-claim recovery and reconciliation preserve uncertainty. Marker locks release before provider send; local cancel/reverse or lease recovery can occur in that interval. Token checks fence local persistence, not an already released network action | Use controlled provider stubs/fault injection later for crash before send, after acceptance, delayed worker beyond lease and cancel/reverse after marker. Define dispatch-in-flight coordination/review and provider correlation semantics. Keep UNKNOWN_OUTCOME conservative; do not claim a guaranteed duplicate submission or hold stock/financial locks across network |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 8 S8-R2

| **S8-R2 / Medium — incoming command-version identity may allow repeat reporting of the same source** | [NotificationService:81](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java#L81) includes commandVersion in identity; [V48:120](../../backend/src/main/resources/db/migration/V48__hks_phase_5d_sale_notification_source.sql#L120) restricts live SALE allocations only. Distinct versions for the same incoming source can both be approved/sent; there is no proven provider deduplication or mandatory predecessor/correction contract | Agree whether version change denotes legitimate official correction, replacement or duplicate. Then test concurrent version creation, accepted-send/lost-response and second-version approval with controlled stubs. Enforce source-level identity/explicit correction eligibility if required; do not prohibit supported corrections by assumption |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 8 S8-R3

| **S8-R3 / Low — streaming response deadline is not explicit** | [JdkHksHttpExchange](../../backend/src/main/java/com/halerp/backend/hks/integration/soap/JdkHksHttpExchange.java#L1), [JdkHksWriteHttpExchange](../../backend/src/main/java/com/halerp/backend/hks/integration/soap/JdkHksWriteHttpExchange.java#L1) set connect/request timeout then consume an InputStream with a size bound. Source does not establish a separate deadline for a slowly trickling body after headers | Verify the deployed JDK's behavior with a controlled local transport fixture later. If the read setting does not cover full consumption, enforce a bounded overall read deadline and preserve MAY_HAVE_BEEN_SENT handling for writes. Do not claim the existing JDK timeout is ineffective without that evidence |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 8 S8-R4

| **S8-R4 / Low — trusted internal calls depend on caller role/approval discipline** | [SoapCommandGateway](../../backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapCommandGateway.java#L1) enforces scoped account lookup, while lower command request has no source type/approval proof. Administrative services mostly use CurrentUser scope and controller ORG_ADMIN guards. The only production commands.submit caller found is the correctly staged worker | Continue Stage 1 R1 tracking for future callers. Document ports as trusted; optionally restrict low-level command access or add worker-owned source proof before expanding callers. Do not report a reachable role bypass when the HTTP call graph has controller guards |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 8 S8-R5

| **S8-R5 / Low — approval and remote-reference freshness are not uniformly revalidated at every consuming boundary** | [ProductMappingService](../../backend/src/main/java/com/halerp/backend/hks/application/HksProductMappingService.java#L1), [WorkplaceVerificationService](../../backend/src/main/java/com/halerp/backend/hks/application/HksWorkplaceVerificationService.java#L1), [Workflow:219](../../backend/src/main/java/com/halerp/backend/hks/application/InboundShipmentWorkflowService.java#L219) and versioned notification guards use different readiness/freshness evidence. A draft retains resolved local products; reference existence/local approval is not always current remote observation | Agree freshness policy for creation, conversion and final dispatch. Later exercise reference withdrawal, mapping rejection/change after draft verification and master-data deactivation. Preserve downstream active/tenant checks; require fresh resolution when the accepted contract demands it. Missing freshness policy is not automatically a statutory violation |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 9 S9-R1

**S9-R1 / Medium — numbering transaction ownership is not explicit.** NumberAllocator.next:21 uses an EntityManager native mutating-returning query without @Transactional; the sale issuance caller also has none. Atomic SQL is sound once executed in a properly owned transaction, but @Repository alone does not declare its commit/rollback boundary. Controlled PostgreSQL/JPA checks must establish whether the present provider setup rejects transactionless execution or executes with another boundary, and whether allocation survives a later pending insert failure. Do not claim an observed TransactionRequiredException or successful autocommit. Minimal direction: assign short transactional counter/reservation ownership explicitly, preserving atomic SQL and no network in the transaction.

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 9 S9-R2

**S9-R2 / Medium — durable unknown outcomes and archive recovery are incomplete.** SubmissionService:65 commits pending before credentials/send, while result writer:54 is separate. The module stores no submitted bytes/hash, delivery phase, durable provider request receipt or cancellation attempt. A crash before send and a crash after remote acceptance both can leave PENDING/attempt0; a caught timeout becomes RETRY_WAIT with no delivery-certainty distinction. Pending/RETRY_WAIT blocks ordinary sale reissue, so this does **not** prove automatic duplicate resending. EFATURA status may recover via1300; archive status only changes descriptions and cannot resolve RETRY_WAIT to SUCCESS. A proven provider failure before processing has no effective payload resend workflow either. Later fault-injection/provider fixtures should define identity-based reconciliation, safe request replay and operator review. Request number/UUID are useful correlations, but source does not establish vendor idempotency; earchive request omits them entirely (C3). The single HTTP401/403 replay also rests on an unverified “no business processing” assumption. This risk preserves the distributed-uncertainty portion of S5-R4 rather than asserting exactly-once delivery or a runtime duplicate.

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 9 S9-R3

**S9-R3 / Medium — taxpayer and provider response correlation assumes an external contract.** Cache key is organization+identifier, independent of selected account/environment; `parseCheckUser`:69 accepts first USER without checking returned IDENTIFIER or alias role/list. Status/fetch results carry ID/UUID, but refresh persists fields without matching them to the requested document. Source does not establish provider environment equivalence or guaranteed single requested taxpayer/document response. Verify fixtures for multi-alias records, different identifiers, production/test account change, malformed registered records and mismatched status identity; decide cache scope/refresh policy. C5 already covers accepting an unrelated wrapper and is not counted again here. Twenty-four-hour caching is explicit, not itself a defect or a claim of legal noncompliance.

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 9 S9-R4

**S9-R4 / Low — raw remote diagnostic strings are not demonstrably safe or bounded.** Parser:117–119 passes ERROR_SHORT_DES into an exception message; issue:78–79 stores that message, writer:101 returns it, and embedded UI:58 shows it. SOAP faultcode can reach health-error code. Fixed messages keep transport/XML failures safe and generic handler responses avoid exposing exception internals, but remote short text is neither sanitized against credential echo nor bounded to500/100-character columns. A long/sensitive provider response could fail outcome persistence or leak material into support/API/UI fields. No credential echo or actual secret leak was found. Later fixtures should verify filtering/length handling and error-state durability; retain categorized public messages with bounded safe codes instead of untrusted detail.

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 9 S9-R5

**S9-R5 / Low — large XML input conversion and pending form behavior need browser verification.** Both UI converters spread every UTF-8 byte as a function argument (`SaleEInvoiceSection`:21; TestPage:40). XML textareas have no input-size bound while DTO permits6,000,000 Base64 characters. Browser argument limits can make otherwise server-permitted payloads fail client conversion; exact thresholds were not executed. Fields remain editable during mutation, so response completion can clear/change state entered after the request was captured. Verify realistic sizes, error wording, edits while pending and duplicate clicks. Minimal direction: bounded/chunked Base64 conversion, matching byte limits and input/identity guards during confirmed mutations. No provider zip-bomb or observed browser crash is alleged.

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 9 S9-R6

**S9-R6 / Low — refresh response order can overwrite newer state/evidence.** refreshStatus:83 reads/request outside the result lock; writer:71 locks only when recording and domain:81 accepts the returned status without request generation/expected version/transition ordering. Two responses can arrive in the opposite order and the older one can replace descriptions or EFATURA terminal state. Whether vendor responses are monotonic or later state changes legitimate is not established. Test controlled ordering, refresh versus cancellation and source identity before deciding terminal transition policy. Account health-check results have the analogous old-credentials-versus-rotation boundary. The source's locks protect row writes, not freshness of external evidence; do not infer a demonstrated deadlock or vendor regression.

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 10 S10-R1

| **S10-R1 / Low — request-facing helpers retain controller-owned role/assignment policy** | Dashboard get/trend validate org and derive role-specific output but depend on controller branch check; OperationalReportService and AuditQueryService tenant search depend on controller role. Import public services depend on ORG_ADMIN controllers, while enforcing org ownership. No production unguarded HTTP caller established. | Keep controller gates; document trusted helpers or repeat agreed role/branch checks at request-facing entrypoints. Do not add tenant guards to deployment/platform provisioning indiscriminately. Stage 1 R1 remains open, not promoted to IDOR. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 10 S10-R2

| **S10-R2 / Medium — process interruption can strand a partially imported batch in IMPORTING** | Coordinator catches RuntimeException to mark FAILED, but termination/crash after begin/chunk commit does not execute that catch. Domain only allows READY/FAILED begin and forbids IMPORTING cancel; no import recovery worker/resume-owner token is present in this module. | Exercise crash/restart at chunk boundaries later; design an explicit owned recovery operation that first proves no live worker owns the batch. Preserve imported rows and source uniqueness, avoiding broad state resets/deletes. No crash was induced in this review. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 10 S10-R3

| **S10-R3 / Low — list/filter requests and bounded calendar retrieval can present incomplete or stale results** | ReportTablePage:85, AuditPage:121, platform audit:25, notifications:5 and reminder list:35 lack newest-request rejection. Calendar hook:27 caps five100-row pages without overflow indication. Reminder summary:27 counts assigned OPEN rows without the branch filter its list:18 uses; granted-branch removal can make counts and next/list disagree. | Delay/reorder responses, remove a branch grant and exceed range cap with static fixtures when tests are authorized. Align summary scope, expose caps and bind displayed data to active query. PDF current page versus CSV all matches is deliberate; no inherent export promise is invented. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 10 S10-R4

| **S10-R4 / Low — note update/archive concurrency has no version or header lock** | OperationalNoteService:12–14 uses unlocked find; domain has no optimistic version while reminders do. Stale update versus archive can contend and may overwrite archival fields under ordinary JPA updates. Source does not establish runtime SQL/interleaving outcome. | Verify actual ORM update columns and concurrent archive/update, then add minimal optimistic version or lock/state validation if needed. Current single-request archived mutation refusal remains correct. No confirmed unarchive race is claimed. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 10 S10-R5

| **S10-R5 / Low — editable or navigable state during pending business/admin saves can be lost** | Reminder form:52–53 clears baseline using captured form while inputs remain editable; detail confirmation always busy=false. Onboarding file/date controls and start-over/page state are not uniformly disabled; platform payment form:26 disables submit only and lacks dirty guard. Some order selection/filter controls remain available during approve/reject. | Verify delayed submit plus typing/navigation and result reconciliation. Freeze relevant controls or preserve captured request vs later edits/dirty state; use actual mutation busy guards. Server locks/versions protect repeated state writes where present; no duplicate ledger effect is inferred. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 10 S10-R6

| **S10-R6 / Low — business-day definitions depend on unverified deployment clock agreement** | Dashboard dates use JVM LocalDate.now (:91/:109), risk/notification SQL CURRENT_DATE, calendar date helpers use user local date, reminder/subscription business periods use Europe/Istanbul. Runtime configuration is intentionally Stage 11. | Verify JVM, DB session and desktop day behavior around Istanbul midnight with fixed clocks later; explicitly choose the business-day basis if required. No configured timezone values or live database state were read. |

Status: OPEN; links: S11-Q3. Stage 11 UTC Clock does not establish JVM LocalDate/DB/workstation agreement. Deployment-specific midnight verification remains.

### Stage 11 S11-R1

| **S11-R1 / Medium — custom-origin navigation/native trust** | Main:156–160 compares Node URL.origin for `halerp://app`. Node WHATWG non-special scheme origins serialize opaquely; comparing them cannot distinguish all other opaque/custom/file origins. Main:173–208 handlers omit frame-origin validation except dirty channel's sender check. No source path proving hostile navigation into the preloaded window was found; actual Chromium navigation/preload behavior was not executed. | Verify packaged scheme/file/data/other-host navigation, redirects/subframes and IPC senderFrame handling offline. If guard admits other documents, require exact scheme+host (safe URL parse), main-frame/document allowlist for native handlers. Preserve sandbox and native dialogs; do not invent XSS/RCE. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 11 S11-R2

| **S11-R2 / Medium — recovery after post-drop failure remains manual** | Restore:44–55 force-replaces then restores without transaction/automatic recovery; TOC check is not body-integrity validation, expected-version check is after replacement, hash comparison remains runbook step. Non-public DATABASE_SCHEMA is supported by YAML but script checks public history only. | In an authorized disposable environment later, exercise corrupt/truncated archive, restore failure and non-public schema; verify selected archive/hash before replacement, preserve/recover safety backup and keep application stopped. This is intentional privileged replacement with a failure window, not a remote exploit or proof of partial failure today; C1/C2 are counted separately. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 11 S11-R3

| **S11-R3 / Low — support sanitization is not complete for all log formats** | Collect-SupportBundle:12–20 key-value regex stops at whitespace/comma/semicolon and JSON regex does not parse escaped quoted values; XML credential elements are not a covered shape. Default bounded log tails may contain untrusted diagnostic strings; no actual secret-bearing log was inspected. | Later synthetic fixtures only: multiword/escaped values, SOAP/XML tags and provider error echoes. Preserve bounded collection and presence-only env reporting; sanitize whole structured fields or omit risky diagnostics. No confirmed provider credential leak. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 11 S11-R4

| **S11-R4 / Low — developer property imports remain eligible in prod** | Base YAML:5–10 imports local .env files unconditionally; prod adds required settings but does not remove imports. If a stale developer file is present in the working directory and a higher-priority setting absent, its values can participate in production configuration. No such deployed file/value was read, and prod does not default-activate itself. | Later isolated property-binding fixtures with dummy values verify precedence/profiles and ensure installer/service uses intended config sources. Decide whether local developer imports should be profile-limited; never silently substitute example key text. Configuration provenance risk only. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

### Stage 11 S11-R5

| **S11-R5 / Low — Maven bootstrap distribution has no configured independent digest** | wrapper properties:3 pins HTTPS version but contains no distributionSha256Sum; mvnw:225–245/CMD checksum path validate only if provided. Network download/installed tool integrity was not evaluated. HTTPS/pinned version reduce risk; no tampering/unsafe transport default is alleged. | Later approved build-tool verification checks trusted published digest and wrapper provenance; configure supported digest if policy requires, preserving upstream wrapper behavior. Do not rewrite the wrapper or claim a CVE from dependency metadata. |

Status: OPEN; links: original stage recommendation. Retain original scope/severity; no later documented resolution sufficient to close this record.

## Question accounting

**103 original traceable question items**, all open or partially resolved. Primary categories: {'BUSINESS_PRODUCT': 72, 'RUNTIME_DEPLOYMENT': 13, 'PROVIDER_EXTERNAL': 13, 'LEGAL_REGULATORY': 5}. These are compound numbered/bulleted source items, with seven Stage 11 paragraph clauses; they are not 103 independent policy roots. The CSV preserves full text, source line and links repeated topics without deleting history. Stage 12 Q keys were added for traceability only.

### S1-Q1 — BUSINESS_PRODUCT

Is tenant-admin self-deactivation of the entire organization through the legacy active endpoint intentional? It is authorized in source and therefore was not labelled privilege escalation or an availability vulnerability. Platform recovery exists, but its business policy needs an owner decision.

[Stage 1:158](../review-stage-1/README.md#L158); original item 1; topic `S1-Q1`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S1-Q2 — BUSINESS_PRODUCT

What is the required server-side logout policy? Current logout discards the local token; a copied token remains usable until expiry or a security-version change. That is expected for this stateless design unless immediate server revocation is a requirement.

[Stage 1:159](../review-stage-1/README.md#L159); original item 2; topic `logout/revocation`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S1-Q3 — BUSINESS_PRODUCT

Are inactive-branch historic reads intended? Which mutations must refuse inactive branches/companies? This requires later module-specific inspection, not a blanket denial in the shared helper.

[Stage 1:160](../review-stage-1/README.md#L160); original item 3; topic `historic activity/access`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S1-Q4 — BUSINESS_PRODUCT

How should platform-account audit events be represented without a tenant target? Existing tenant password audit cannot simply be reused without confirming this contract.

[Stage 1:161](../review-stage-1/README.md#L161); original item 4; topic `S1-Q4`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S1-Q5 — RUNTIME_DEPLOYMENT

Is deployment behind a proxy and does servlet `getRemoteAddr()` identify individual clients? A shared proxy address could combine their limiter buckets. Forwarded-header trust, deployment ingress limits and multi-instance topology were not inspected. The limiter explicitly documents single-instance support.

[Stage 1:162](../review-stage-1/README.md#L162); original item 5; topic `deployment security/clock`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S1-Q6 — RUNTIME_DEPLOYMENT

Are tokens/signing keys shared across environments? No issuer/audience validation is configured in the inspected JWT decoder. Without deployment/key-sharing evidence this is a configuration question, not a confirmed cross-environment replay defect.

[Stage 1:163](../review-stage-1/README.md#L163); original item 6; topic `deployment security/clock`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S1-Q7 — RUNTIME_DEPLOYMENT

Are there existing database constraints/triggers supporting assignment ownership or audit? Migrations were not reviewed or executed in this Stage. No existing test suite was assessed or run, so proposed tests below may overlap tests already present.

[Stage 1:164](../review-stage-1/README.md#L164); original item 7; topic `schema ownership/audit`; status **PARTIALLY_RESOLVED**. Stage 11 O establishes independent assignment FKs and existing writers; no new public foreign-assignment path. Audit SQL cannot replace missing event calls. Existing test-suite clause remains unassessed.

### S2-Q1 — BUSINESS_PRODUCT

Should a negative projected commercial total be returned with an explicit “cannot complete” warning, or rejected like production? Should aggregate precision/final-total validation be identical even though preview is informational? Preserve identical per-rule evaluation either way.

[Stage 2:168](../review-stage-2/README.md#L168); original item 1; topic `commercial preview contract`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S2-Q2 — BUSINESS_PRODUCT

Do party type changes require clearing the other identity field, or can both TCKN/VKN legitimately coexist? Align conditional forms/payload validation without adding an unsupported natural-key uniqueness rule.

[Stage 2:169](../review-stage-2/README.md#L169); original item 2; topic `S2-Q2`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S2-Q3 — BUSINESS_PRODUCT

Are customer/producer status changes mandatory critical audit events? Is duplicate legal identity/name within one organization allowed, and are customer and producer roles for the same legal party intentionally separate records?

[Stage 2:170](../review-stage-2/README.md#L170); original item 3; topic `S2-Q3`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S2-Q4 — BUSINESS_PRODUCT

Should inactive category/variety/grade options block an unrelated name/image/unit edit that retains an existing option? ProductCatalogService currently rejects inactive resolved options even when unchanged. Is a catalog-option activation surface intended for desktop administrators?

[Stage 2:171](../review-stage-2/README.md#L171); original item 4; topic `S2-Q4`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S2-Q5 — BUSINESS_PRODUCT

Is the unit-history guard intended to include all draft consignment references and future document kinds? ProductService checks its explicit history repositories; completeness against unreviewed operational modules remains a later-stage task.

[Stage 2:172](../review-stage-2/README.md#L172); original item 5; topic `S2-Q5`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S2-Q6 — BUSINESS_PRODUCT

Are rules intentionally organization-wide across all companies/branches? Current request/schema/UI/service contracts say yes; no branch/company applicability field was found. There is no source basis to invent branch-specific precedence.

[Stage 2:173](../review-stage-2/README.md#L173); original item 6; topic `commercial applicability`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S2-Q7 — RUNTIME_DEPLOYMENT

Which clock defines desktop “today”/effective badges when a workstation is outside Turkey or misconfigured? Customer risk uses Europe/Istanbul server dates; desktop rule badges/default dates use workstation local dates. Chosen transaction dates are correctly LocalDate inputs, but a central business-date display policy was not established.

[Stage 2:174](../review-stage-2/README.md#L174); original item 7; topic `deployment security/clock`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S2-Q8 — BUSINESS_PRODUCT

Is the current organization tab the desired product default, or should the older official-catalog document govern? V51 also makes the old numbering inventory's treasury-account classification obsolete; later financial review must resolve that module's supplied-code policy.

[Stage 2:175](../review-stage-2/README.md#L175); original item 8; topic `S2-Q8`; status **PARTIALLY_RESOLVED**. Stage 6 treasury trace resolves supplied code: V51 accepts custom immutable code, otherwise server KSA numbering. Product default-page policy remains open.

### S2-Q9 — RUNTIME_DEPLOYMENT

Must image acceptance prove a decodable image and impose pixel limits, or are size/type/signature checks sufficient? No decoder/pixel validation exists; no browser-executable upload type was found. Filesystem/symlink permissions and deployed multipart limits were not tested.

[Stage 2:176](../review-stage-2/README.md#L176); original item 9; topic `input/resource bounds`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S2-Q10 — BUSINESS_PRODUCT

What are the intended preview/operational maximum subtotal and wire decimal representation? Correct C7 against that contract; do not silently lower an operational limit just to match preview.

[Stage 2:177](../review-stage-2/README.md#L177); original item 10; topic `decimal/preview contract`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S3-Q1 — BUSINESS_PRODUCT

Should users be able to cancel/archive abandoned consignment drafts? The current aggregate has only DRAFT/COMPLETED/REVERSED, with no cancellation capability in controller or UI. No unsupported feature is assumed.

[Stage 3:156](../review-stage-3/README.md#L156); original item 1; topic `S3-Q1`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S3-Q2 — BUSINESS_PRODUCT

Should an inactive branch/company remain readable and reversible for assigned users? Current source allows historic read/reversal but blocks new/create/update/complete operations. Neither behavior is called a defect without policy.

[Stage 3:157](../review-stage-3/README.md#L157); original item 2; topic `historic activity/access`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S3-Q3 — BUSINESS_PRODUCT

Are quantity, net KG and optional unit weight independent measurements, or must KG quantity equal measured net weight? Shared validation checks gross/tare/net relationships only when sufficient inputs exist; there is no documented cross-field conversion contract.

[Stage 3:158](../review-stage-3/README.md#L158); original item 3; topic `S3-Q3`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S3-Q4 — BUSINESS_PRODUCT

Is a zero-cost or zero-net-payable trader receipt acceptable? Current DTO, commercial calculation and financial sign rules allow zero. Negative final payable is rejected, even though informational preview can display a negative calculated total.

[Stage 3:159](../review-stage-3/README.md#L159); original item 4; topic `S3-Q4`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S3-Q5 — BUSINESS_PRODUCT

Are additive overlapping commercial rules and changes between draft/preview/completion acceptable? Source/UI explicitly recalculate at completion and freeze final snapshots; preview is not a reservation. No precedence or frozen-draft guarantee is inferred.

[Stage 3:160](../review-stage-3/README.md#L160); original item 5; topic `commercial applicability`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S3-Q6 — BUSINESS_PRODUCT

Should concurrent draft editors receive a stale-revision conflict rather than last-save-wins? See S3-R3; pessimistic transition locking and stale-form conflict detection solve different problems.

[Stage 3:161](../review-stage-3/README.md#L161); original item 6; topic `draft revision policy`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S3-Q7 — BUSINESS_PRODUCT

Must historical PDF/CSV producer/product labels be snapshots? Existing records preserve IDs and numeric/commercial values but render live master labels.

[Stage 3:162](../review-stage-3/README.md#L162); original item 7; topic `historical labels`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S3-Q8 — PROVIDER_EXTERNAL

Which downstream HKS association/notification and treasury reconciliation states must block receipt reversal beyond physical consumption? The receipt services themselves do not consult those modules. Resolve this at their stages; do not assume network cancellation is part of the current receipt reversal contract.

[Stage 3:163](../review-stage-3/README.md#L163); original item 8; topic `official/local cancellation`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S3-Q9 — BUSINESS_PRODUCT

Should HKS product-grouped input also be validated against ordinary DTO quantity/measurement maximums at the service boundary? Conversion constructs request records directly, so controller Bean Validation is not automatically applied to those aggregate values. This is a later HKS boundary question, not a claim of actual corrupt input.

[Stage 3:164](../review-stage-3/README.md#L164); original item 9; topic `internal validation contract`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S4-Q1 — BUSINESS_PRODUCT

Should an assigned user with access to only one participating branch read the transfer's full detail? List includes it for either branch; StockTransferService requires both. AccessControlService.stockTransfer uses OR, but this helper is not used by this controller. Decide read versus mutation scope explicitly before changing it.

[Stage 4:182](../review-stage-4/README.md#L182); original item 1; topic `branch read scope`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S4-Q2 — BUSINESS_PRODUCT

Are same-organization, cross-company transfers meant to be physically/financially neutral as the UI says? Current inventory source permits them and sets destination company correctly; no intercompany financial workflow is inferred as required.

[Stage 4:183](../review-stage-4/README.md#L183); original item 2; topic `S4-Q2`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S4-Q3 — BUSINESS_PRODUCT

Must a CONSIGNMENT transfer's destination support COMMISSION_AGENT mode? Transfer does not check mode; settlement draft creation does. Use a commission-capable destination in C1's confirmed scenario so this question does not weaken its evidence.

[Stage 4:184](../review-stage-4/README.md#L184); original item 3; topic `consignment destination mode`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S4-Q4 — BUSINESS_PRODUCT

Does FIFO age at the destination start at transfer posting time or preserve the original acquisition time? Current destination receivedAt is posting time; sourceLot retains original ancestry. No original-age policy is established here.

[Stage 4:185](../review-stage-4/README.md#L185); original item 4; topic `FIFO age`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S4-Q5 — BUSINESS_PRODUCT

Is transferDate solely a reference date, or should history/period reporting use it? Current movements use Instant.now at posting. Opening inventory boundary supports business-date posting, but the contracts differ and no defect is inferred from that alone.

[Stage 4:186](../review-stage-4/README.md#L186); original item 5; topic `business-date semantics`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S4-Q6 — BUSINESS_PRODUCT

Should inactive branches/products/producers remain readable/reversible? Stock cleanup/reversal uses historical activity/access policies; producer activity is not checked during physical transfer. Requiring an active producer for moving existing consignment stock needs a custody policy, not an assumed master-selection rule.

[Stage 4:187](../review-stage-4/README.md#L187); original item 6; topic `historic activity/access`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S4-Q7 — BUSINESS_PRODUCT

Is “never subsequently touched” reversal intentionally permanent after a later operation is itself reversed? Current incoming/transfer/receipt reversal counts/types conservatively reject such history, consistently with transfer/incoming UI explanations.

[Stage 4:188](../review-stage-4/README.md#L188); original item 7; topic `untouched reversal policy`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S4-Q8 — BUSINESS_PRODUCT

Is last-save-wins acceptable for drafts? If not, define stale revision handling narrowly (R2).

[Stage 4:189](../review-stage-4/README.md#L189); original item 8; topic `draft revision policy`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S4-Q9 — BUSINESS_PRODUCT

Which inventory reconciliation discrepancies should be diagnosed by a dedicated UI/report, and should positive-lot lists distinguish inactive positive anomalies explicitly? No normal positive inactive state was confirmed here.

[Stage 4:190](../review-stage-4/README.md#L190); original item 9; topic `S4-Q9`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S4-Q10 — BUSINESS_PRODUCT

Should cross-branch lot links carry an authorized scope rather than require global branch switching, and which opening/transfer filters need intended desktop surfaces? Resolve alongside C6's explicit summary drill-down correction.

[Stage 4:191](../review-stage-4/README.md#L191); original item 10; topic `S4-Q10`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S5-Q1 — LEGAL_REGULATORY

Must a local sale cancellation be blocked or reviewed when an e-Fatura/e-Arşiv submission is pending, accepted or successful? Which actor performs the independent legal cancellation, and how should uncertain provider outcomes appear? Source currently has separate operations; no automatic legal reversal is assumed.

[Stage 5:223](../review-stage-5/README.md#L223); original item 1; topic `official/local cancellation`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S5-Q2 — PROVIDER_EXTERNAL

What operator-visible coordination is required for reserved/confirmed HKS quantities after local cancellation? Explicit release/reverse is supported and intentionally separate; decide prompts/review requirements and the post-marker cancellation protocol before outbound sale dispatch is enabled.

[Stage 5:224](../review-stage-5/README.md#L224); original item 2; topic `official/local cancellation`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S5-Q3 — BUSINESS_PRODUCT

Should settlement draft confirmation validate existing claims and require explicit recalculation, or recalculate automatically with operator approval of changed totals? C4 requires preventing stale posting either way; confirmed settlements should retain the current review/history contract.

[Stage 5:225](../review-stage-5/README.md#L225); original item 3; topic `stale-claim operator approval`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S5-Q4 — BUSINESS_PRODUCT

How should allocation rounding reconcile to a sale line across multiple lots/producers? For quantity 1 at unit price 0.01 split into 0.5 + 0.5, the sale rounds to 0.01 while two independently rounded settlement portions sum to 0.02. Source defines portion-rounded gross; no agreed cent-apportionment rule was established, so this is a policy question for the settlement Stage, not a new arithmetic defect here.

[Stage 5:226](../review-stage-5/README.md#L226); original item 4; topic `allocation cent rounding`; status **OPEN**. Stage 7 E confirms the split example can total .02 versus .01. Current portion-rounded source contract is known; desired apportionment remains a business decision.

### S5-Q5 — BUSINESS_PRODUCT

Do any SALE commercial ADD/DEDUCT charges economically belong to a consignment producer? Current settlement source explicitly separates them and snapshots gross unit-price proceeds; define any exception before allocating customer-side charges into producer payables.

[Stage 5:227](../review-stage-5/README.md#L227); original item 5; topic `producer charge allocation`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S5-Q6 — BUSINESS_PRODUCT

Is last-save-wins acceptable for drafts? What master/rule eligibility snapshot should be guaranteed against concurrent deactivation at the precise completion boundary? Locks protect customer risk and stock; product/automatic-rule terms are sampled at completion rather than reserved in a draft.

[Stage 5:228](../review-stage-5/README.md#L228); original item 6; topic `draft revision policy`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S5-Q7 — BUSINESS_PRODUCT

What is the supported monetary wire/presentation ceiling? Form computation is decimal-exact, but JSON number decoding and Number-based formatters can lose cents at unusually large valid totals. Define and verify the decimal serialization/presentation contract before changing common types.

[Stage 5:229](../review-stage-5/README.md#L229); original item 7; topic `decimal/wire contract`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S5-Q8 — BUSINESS_PRODUCT

Must internal sale exports freeze customer/product names, show every charge individually in CSV, or allow e-document history to remain visible after local cancellation? Current behavior is live master labels, aggregate commercial CSV total, and completed-only invoice section. No documented mandatory alternative was found.

[Stage 5:230](../review-stage-5/README.md#L230); original item 8; topic `historical labels`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S5-Q9 — BUSINESS_PRODUCT

Should UI risk blocking include transaction-date windows, and should optional admin-only invoice functionality be explicitly described to other sale roles? Backend enforcement already handles both date/risk and role authority.

[Stage 5:231](../review-stage-5/README.md#L231); original item 9; topic `S5-Q9`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S5-Q10 — BUSINESS_PRODUCT

Are DRAFT sales intentionally no longer editable after any HKS reservation, even after its explicit release? [V46:15](../../backend/src/main/resources/db/migration/V46__hks_phase_5c_kunye_allocation.sql#L15), retained allocation identity and the full item replacement currently enforce that outcome without a specific preflight explanation. Decide whether to restrict reservation timing, explain a frozen draft, or preserve coordinated item identity before changing history or scope.

[Stage 5:232](../review-stage-5/README.md#L232); original item 10; topic `DRAFT HKS reservation identity`; status **OPEN**. Stage 8 G/S follows retained reservation FK and draft item replacement; BUSINESS-RULE DEPENDENT, not a confirmed freeze defect.

### S6-Q1 — BUSINESS_PRODUCT

Are assigned-branch financial reports intended to be branch-attributed while current accounts remain organization-wide? Whatever that choice, originals and their compensations must share attribution, and settlement branch sources must be included in a payable report. How should organization-wide imported opening balances be attributed?

[Stage 6:242](../review-stage-6/README.md#L242); original item 1; topic `opening/branch attribution`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S6-Q2 — BUSINESS_PRODUCT

Should treasury movement.branch denote account scope, as implemented, or the transaction's branch? Organization-wide accounts create null treasury branch even for branch collections/payments; source documents preserve their branch. Do future reports require both fields? Transfers between companies are within organization; no company ledger/currency exists.

[Stage 6:243](../review-stage-6/README.md#L243); original item 2; topic `cash branch attribution`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S6-Q3 — BUSINESS_PRODUCT

Should historical collection/payment/transfer compensation require accounts active and outgoing funds available? Current source does. Reactivation or restoring funds can permit correction; inability to cancel under those conditions is not classified as a bug without policy. Should transfer proceed using an active account attached to a now-inactive branch/company? Creation validates account and branch access, not branch/company active state.

[Stage 6:244](../review-stage-6/README.md#L244); original item 3; topic `historic activity/access`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S6-Q4 — BUSINESS_PRODUCT

Is an immutable positive treasury opening without correction endpoint sufficient? Current-account imported openings permit both signs and have separate original-based correction. The two concepts should not be assumed interchangeable.

[Stage 6:245](../review-stage-6/README.md#L245); original item 4; topic `S6-Q4`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S6-Q5 — BUSINESS_PRODUCT

Is two-decimal TRY the complete supported currency/precision contract? Are maximum NUMERIC values expected in desktop statements? Should treasury opening align its DTO scale/ceiling with collection/transfer requests?

[Stage 6:246](../review-stage-6/README.md#L246); original item 5; topic `decimal/wire contract`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S6-Q6 — BUSINESS_PRODUCT

Should account creation replay lost-response retries, and should collection/payment/transfer idempotency remain optional for non-desktop clients? A new UUID source is a new event; source uniqueness is not semantic deduplication by amount/date.

[Stage 6:247](../review-stage-6/README.md#L247); original item 6; topic `submission/replay policy`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S6-Q7 — BUSINESS_PRODUCT

Should dirty transaction/opening dialogs block branch/route/window navigation? Which account/statement refresh guarantees are expected after other operators post concurrently? Decide this separately from confirmed wrong-entity mutations and missing successful-opening invalidation.

[Stage 6:248](../review-stage-6/README.md#L248); original item 7; topic `dirty dialog policy`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S7-Q1 — BUSINESS_PRODUCT

Must combined producer gross reconcile exactly to rounded sale-item totals, and if so how are residual cents apportioned across allocations/producers/dates? Current portion rounding is established; an apportionment rule is not.

[Stage 7:254](../review-stage-7/README.md#L254); original item 1; topic `allocation cent rounding`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S7-Q2 — BUSINESS_PRODUCT

Should signed sale-level commercial charges be included in producer gross, and which producer/portion bears them? Current formula excludes them and manual commission does not derive from catalog rules.

[Stage 7:255](../review-stage-7/README.md#L255); original item 2; topic `producer charge allocation`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S7-Q3 — BUSINESS_PRODUCT

Is 0 net confirmation intentionally forbidden, and how should abandoned/empty drafts release claims? Source currently requires positive gross and net and offers no draft cancellation.

[Stage 7:256](../review-stage-7/README.md#L256); original item 3; topic `S7-Q3`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S7-Q4 — BUSINESS_PRODUCT

Should an inactive producer's historical settlement list remain available? `findByProducer` calls active-only loadProducer, whereas direct historical get remains allowed. Should later producer/branch/mode deactivation block confirmation or only new drafts?

[Stage 7:257](../review-stage-7/README.md#L257); original item 4; topic `historic activity/access`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S7-Q5 — BUSINESS_PRODUCT

Is UI editing of existing cutoff/commission/notes, branch settlement lists, per-allocation selection, explicit recalculation differences or an alternative review-resolution action required? Current backend capabilities and minimal UI do not settle those contracts.

[Stage 7:258](../review-stage-7/README.md#L258); original item 5; topic `S7-Q5`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S7-Q6 — BUSINESS_PRODUCT

Should reversal use an operator-selected business date or a configured tenant timezone instead of server date? How should settlement reversal interact with independently posted payments? Source reverses the payable only, not treasury/payment history.

[Stage 7:259](../review-stage-7/README.md#L259); original item 6; topic `business-date semantics`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S7-Q7 — BUSINESS_PRODUCT

What precision may operators enter for rate/fixed commission/deductions and what expected revision must be approved? These contracts affect R1/R2 corrections.

[Stage 7:260](../review-stage-7/README.md#L260); original item 7; topic `settlement input/approval contract`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S7-Q8 — LEGAL_REGULATORY

**Legal assumptions remain unverified.** No statutory commission percentage, rüsum liability allocation, producer deduction requirement or certificate compliance is certified here. [REGULATORY_ASSUMPTIONS:108](../domain/REGULATORY_ASSUMPTIONS.md#L108) explicitly records unresolved assumptions. Categories are manual CONTRACTUAL_EXPENSE/OTHER; the module deliberately does not automatically deduct HKS rüsum. That behavior is documented, not labelled a statutory defect without independently verified requirements.

[Stage 7:261](../review-stage-7/README.md#L261); original item 8; topic `statutory deductions`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q1 — PROVIDER_EXTERNAL

Which official local-source states permit incoming notification creation/send? Current source types include local receipt/inbound drafts without completion checks. Documenting that contract precedes calling draft notification invalid.

[Stage 8:349](../review-stage-8/README.md#L349); original item 1; topic `official source lifecycle`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q2 — BUSINESS_PRODUCT

Must DRAFT sale reservation intentionally freeze subsequent draft editing, or should reservation wait for posted sales/preserve item identity? How should the operator see the reason, including after release?

[Stage 8:350](../review-stage-8/README.md#L350); original item 2; topic `DRAFT HKS reservation identity`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q3 — PROVIDER_EXTERNAL

What explicit release/reverse/review steps must local sale cancellation prompt or enqueue for RESERVED/CONFIRMED allocations and unsent/sent notifications? What prevents invalid new sends while preserving records of completed official operations?

[Stage 8:351](../review-stage-8/README.md#L351); original item 3; topic `official/local cancellation`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q4 — PROVIDER_EXTERNAL

What is the permitted post-marker cancellation/reversal protocol and remote-correlation/reconciliation process? Is a provider idempotency key officially supported? Current source cannot establish it.

[Stage 8:352](../review-stage-8/README.md#L352); original item 4; topic `provider idempotency/uncertainty`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q5 — PROVIDER_EXTERNAL

What does a new incoming commandVersion mean and when is a predecessor required? A legitimate official correction must be distinguished from accidental duplicate reporting.

[Stage 8:353](../review-stage-8/README.md#L353); original item 5; topic `official supersession`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q6 — RUNTIME_DEPLOYMENT

Is account environmentProfile informational only, or should different profiles select different endpoints/credential environments? Source uses deployment endpoints, not per-account profiles.

[Stage 8:354](../review-stage-8/README.md#L354); original item 6; topic `provider environment selection`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q7 — PROVIDER_EXTERNAL

What authoritative evidence proves in-hall/outside-hall location? Absence from an incomplete cache cannot suffice. How fresh must workplace/reference approval be at conversion/dispatch?

[Stage 8:355](../review-stage-8/README.md#L355); original item 7; topic `official location evidence`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q8 — PROVIDER_EXTERNAL

What maps numeric HKS unit identities to local KG/PIECE/CRATE/BOX/BAG, including factors? Conversion currently uses local product.defaultUnit; names/IDs alone do not establish quantity equivalence.

[Stage 8:356](../review-stage-8/README.md#L356); original item 8; topic `official unit mapping`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q9 — LEGAL_REGULATORY

Which source-approved HKS rates, taxable/exempt classifications, laboratory conditions and allocation/incidence rules are legally correct? The seeded numbers/comment citations are unverified. Does absent analysis flag establish false, or require review? Which legal/business date chooses a rate?

[Stage 8:357](../review-stage-8/README.md#L357); original item 9; topic `statutory deductions`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q10 — BUSINESS_PRODUCT

Should allocation portions apportion rounding to a sale-level total, or are independently rounded regulatory events authoritative? No rule is invented here. Are sale commercial effects relevant to rüsum basis or payload.salePrice? Current calculator uses actual item unit price only.

[Stage 8:358](../review-stage-8/README.md#L358); original item 10; topic `allocation cent rounding`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q11 — BUSINESS_PRODUCT

Which material input changes are permissible after an unsent notification replacement, and what audited assessment correction is required? One-per-allocation reuse must not silently contradict the new payload (C5).

[Stage 8:359](../review-stage-8/README.md#L359); original item 11; topic `assessment supersession`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q12 — BUSINESS_PRODUCT

Should all READ/REFERENCE/provider observation modes be available on disabled/inactive local branches for historical inspection? Administrative regulatory provenance should not be conflated with new stock permission.

[Stage 8:360](../review-stage-8/README.md#L360); original item 12; topic `historic activity/access`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q13 — BUSINESS_PRODUCT

Is admin API provisioning sufficient for mappings, allocation/reversal, notification composition and rüsum review, or is a desktop operator workspace required before rollout? How are REQUIRES_REVIEW/REVERSAL_NEEDS_REVIEW cases resolved when no complete UI/API action exists?

[Stage 8:361](../review-stage-8/README.md#L361); original item 13; topic `S8-Q13`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q14 — PROVIDER_EXTERNAL

How should repeated A/B/A remote observations, current-versus-historical selected versions and operator acknowledgement affect eligibility? Current immutable hashes protect evidence but do not define official supersession semantics.

[Stage 8:362](../review-stage-8/README.md#L362); original item 14; topic `official supersession`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S8-Q15 — BUSINESS_PRODUCT

Which diagnostics should runtime status expose, especially saleDispatchEnabled, blocked source reason and reconciliation requirements? Non-admin incoming operators also need guidance that HKS settings require admin access.

[Stage 8:363](../review-stage-8/README.md#L363); original item 15; topic `S8-Q15`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S9-Q1 — BUSINESS_PRODUCT

**External UBL contract:** Must HAL accept only an externally generated document matching frozen sale/customer/amount identity, or will a later generator own it? Which line, commercial-charge, currency/tax fields must reconcile? Source explicitly defers generation and does not define a Turkish tax schema. C3 can be corrected by validated binding without inventing those rules.

[Stage 9:302](../review-stage-9/README.md#L302); original item 1; topic `external UBL binding`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S9-Q2 — LEGAL_REGULATORY

**Legal numbering:** Which sender/company/account owns each series; which issue/business date controls year; are gaps acceptable and how should a reserved-but-unsent number be represented? No gapless statutory requirement is certified. Comments citing provider guides do not replace verified requirements.

[Stage 9:303](../review-stage-9/README.md#L303); original item 2; topic `legal numbering/gaps`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S9-Q3 — PROVIDER_EXTERNAL

**Registry:** Is24-hour caching allowed at legal issuance; do provider environments share one registry; how should multiple PK/GB aliases be selected; is nationalId fallback appropriate for all supported customer contracts? Current taxNumber-first rule is established source behavior.

[Stage 9:304](../review-stage-9/README.md#L304); original item 3; topic `registry/alias contract`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S9-Q4 — BUSINESS_PRODUCT

**Sender/environment selection:** Alphabetical enabled account is current behavior; environmentProfile is only a note. Should company/branch choose sender, should test/admin actions be limited to test endpoints, and should disabling prevent historical read/cancel? No stronger existing source contract was located.

[Stage 9:305](../review-stage-9/README.md#L305); original item 4; topic `sender/environment selection`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S9-Q5 — PROVIDER_EXTERNAL

**Remote identity/status:** Which provider fields are required and authoritative for each wrapper; how should archive return ID/WEB_KEY be correlated with content; which archive statuses prove success/cancellation; can EFATURA terminal states change? These need authorized provider fixtures/documentation later, not real calls in this review.

[Stage 9:306](../review-stage-9/README.md#L306); original item 5; topic `provider identity/status`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S9-Q6 — PROVIDER_EXTERNAL

**Uncertain outcomes/reissue:** Who reviews PENDING/RETRY_WAIT, how is an already-accepted remote document discovered, and when is new FAILED/CANCELLED reissue safe? UI currently has no reissue button for existing terminal submission and no automatic resend. Preserve uncertainty rather than translating a timeout to definitely-not-sent.

[Stage 9:307](../review-stage-9/README.md#L307); original item 6; topic `provider idempotency/uncertainty`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S9-Q7 — LEGAL_REGULATORY

**Local cancellation:** Should a sale with pending/accepted/unknown legal document be blocked, warned, marked for review, or cancellable with separate legal action? Do not equate operational cancellation with official legal cancellation. Define legal-action access after parent becomes CANCELLED.

[Stage 9:308](../review-stage-9/README.md#L308); original item 7; topic `official/local cancellation`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S9-Q8 — BUSINESS_PRODUCT

**Evidence and credentials:** Are original payload/hash, provider receipts, alias/sender snapshots, cancellation reasons and attempt history needed for operational retention? Is WEB_KEY sensitive bearer material? Should dialogs clear credentials on close and account disable revoke cached sessions? Existing audits omit secrets/full UBL; preserve that property.

[Stage 9:309](../review-stage-9/README.md#L309); original item 8; topic `evidence retention`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S9-Q9 — PROVIDER_EXTERNAL

**Provider authentication retry:** Does HTTP401/403 guarantee no business processing for every provider/proxy path? Current one-replay safety comment is unverified. Likewise8-hour provider-session lifetime and source code's GIB mappings are not certified legal/provider facts.

[Stage 9:310](../review-stage-9/README.md#L310); original item 9; topic `provider idempotency/uncertainty`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S10-Q1 — BUSINESS_PRODUCT

Opening adoption semantics explicitly allow signed organization-wide balances and PURCHASE stock without producer ownership. Should company activity be required for adoption into an active branch? Should inactive historical parties be allowed, as current lookup permits? Decide independently of tenant ownership.

[Stage 10:334](../review-stage-10/README.md#L334); original item 1; topic `opening adoption semantics`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S10-Q2 — BUSINESS_PRODUCT

What unit-cost precision must imported openings retain: 2 decimals as implemented or 4 as schema can store? How should per-allocation rounding in profitability be reconciled with a whole-line cost? No apportionment or legal precision requirement is invented.

[Stage 10:335](../review-stage-10/README.md#L335); original item 2; topic `opening precision/rounding`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S10-Q3 — BUSINESS_PRODUCT

How should organization-wide opening balances be attributed in assigned-branch reports? Should a MANAGER's operational-summary financial fields remain organization-wide, like the readable current account, or align with assigned-branch reports? Dashboard intentionally restricts org financial cards to ORG_ADMIN; these distinct definitions need labels/policy, not an assumed cross-tenant leak finding.

[Stage 10:336](../review-stage-10/README.md#L336); original item 3; topic `opening/branch attribution`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S10-Q4 — BUSINESS_PRODUCT

Is deliberate re-upload of an opening file intended to add new balances/stock, or must the operator supply a new/replacement reference? Existing idempotency is same batch+row, not filename/content. Do not silently deduplicate legitimate additional opening entries by amount/name.

[Stage 10:337](../review-stage-10/README.md#L337); original item 4; topic `submission/replay policy`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S10-Q5 — BUSINESS_PRODUCT

What batch-history, failed-resume and correction surface is intended for operators? Backend history/resume exists and should be connected as C4; correction commands currently lack desktop clients or opening-record discovery. Cancelling a partially successful FAILED batch preserves its chunks; a future UI must not claim that cancellation erases them.

[Stage 10:338](../review-stage-10/README.md#L338); original item 5; topic `opening recovery surface`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S10-Q6 — BUSINESS_PRODUCT

Should corrections to already-used opening balances be restricted, or is exact compensation with follow-up balances sufficient? Stock correction currently takes the conservative untouched-only policy, even if subsequent movements net back to the initial amount.

[Stage 10:339](../review-stage-10/README.md#L339); original item 6; topic `untouched reversal policy`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S10-Q7 — BUSINESS_PRODUCT

Is report-center nav intentionally limited to ORG_ADMIN/MANAGER while catalog/table/API permit role-specific reports for SALES/RECEIVING/CASHIER? Should report hyperlinks suppress links to current-account/product/treasury pages the viewing role cannot open?

[Stage 10:340](../review-stage-10/README.md#L340); original item 7; topic `S10-Q7`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S10-Q8 — BUSINESS_PRODUCT

Which report aggregate KPIs and calendar/selector overflow controls are required? Producer-purchases lacks some optional summary keys; calendar caps 500 range records and selectors only fetch first pages. These limitations do not prove a financial ledger defect.

[Stage 10:341](../review-stage-10/README.md#L341); original item 8; topic `S10-Q8`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S10-Q9 — BUSINESS_PRODUCT

Should platform "active subscriptions" include subscriptions for inactive organizations? Current platform query counts subscription terms separately from organization availability. No granular plan-feature/billing model exists to certify.

[Stage 10:342](../review-stage-10/README.md#L342); original item 9; topic `S10-Q9`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S10-Q10 — BUSINESS_PRODUCT

Who may enter sensitive free text into notes/correction reasons, and what retention/access limits apply? Audit whitelist controls structure, not content; do not insert provider secrets or raw external payloads as labels/reasons.

[Stage 10:343](../review-stage-10/README.md#L343); original item 10; topic `sensitive free text policy`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S10-Q11 — BUSINESS_PRODUCT

Support contact data is explicitly placeholder source. What real organization support channel/availability should replace it before release? No actual contact or service validation was performed.

[Stage 10:344](../review-stage-10/README.md#L344); original item 11; topic `S10-Q11`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S11-Q1 — RUNTIME_DEPLOYMENT

who may enable first-admin/provisioning and how is one-shot config removed

[Stage 11:268](../review-stage-11/README.md#L268); original item paragraph clause 1; topic `deployment bootstrap`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S11-Q2 — RUNTIME_DEPLOYMENT

whether runtime/migration roles must differ in prod

[Stage 11:268](../review-stage-11/README.md#L268); original item paragraph clause 2; topic `deployment DB privileges`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S11-Q3 — RUNTIME_DEPLOYMENT

intended DB schema/business timezone/proxy/body-limit policy

[Stage 11:268](../review-stage-11/README.md#L268); original item paragraph clause 3; topic `deployment security/clock`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S11-Q4 — RUNTIME_DEPLOYMENT

production selection of all three provider endpoints

[Stage 11:268](../review-stage-11/README.md#L268); original item paragraph clause 4; topic `provider environment selection`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S11-Q5 — RUNTIME_DEPLOYMENT

backup retention/off-host/ACL/encryption and recoverability targets

[Stage 11:268](../review-stage-11/README.md#L268); original item paragraph clause 5; topic `recovery objectives`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S11-Q6 — RUNTIME_DEPLOYMENT

signing/update/fuse policy

[Stage 11:268](../review-stage-11/README.md#L268); original item paragraph clause 6; topic `packaging policy`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.

### S11-Q7 — RUNTIME_DEPLOYMENT

intended native-navigation allowlist and all unsaved reload paths.

[Stage 11:268](../review-stage-11/README.md#L268); original item paragraph clause 7; topic `native trust/dirty policy`; status **OPEN**. No later report establishes a final approved policy or external/deployment answer.
