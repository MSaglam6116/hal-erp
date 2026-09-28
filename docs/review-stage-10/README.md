# Stage 10 — remaining business, operational, reporting and administrative modules

Source/UI review of **develop at `4c356e43d14e35093554b36e650d165703e24445`**. Stages 0–9 remain unchanged. This report adds review documentation only. Application code, existing findings and historical migrations were not changed.

Starting coverage was **911 / 1,107**, with **196 NOT_REVIEWED**. This Stage fully inspected **164 new files: 109 backend Java, 46 desktop, 9 migrations and 0 standalone resources**; **6,894 full-file physical source lines**. Supporting reads account for **737 unique partial/context production lines** in 18 previously reviewed files, plus 56 business-document lines excluded from source coverage. Cumulative coverage is **1075 / 1,107**; **32 NOT_REVIEWED** remain for Stage 11.

Confirmed findings: **0 Critical, 0 High, 5 Medium and 5 Low**. Six verification risks are separate: 1 Medium and 5 Low. Stage 6 C1/C2, earlier stale-identity findings and Stage 9 High C1 are not counted again or implemented. The new audit sink/caller incompatibility is an independent root discovered during the audit review, using only bounded previously reviewed writer metadata as context.

No Maven/npm tests or builds ran; no application, database, external service, migration, HKS or Izibiz operation was started or contacted. No credential/environment secret values were read or printed. No commit, merge or push occurred. Source inspection does not certify runtime behavior, deployment settings or accounting/legal policy.

## A. Exact Stage 9 remaining-file inventory by group

The starting set was derived **before implementation inspection**, selecting only `cumulative_state == NOT_REVIEWED` from [Stage 9 coverage-checklist.csv](../review-stage-9/coverage-checklist.csv). [starting-not-reviewed.csv](starting-not-reviewed.csv) preserves all 196 entries and prior fields. [STARTING_INVENTORY.md](STARTING_INVENTORY.md) lists every path and counts by the actual `review_group`, backend module, desktop feature and migration/resource/runtime category. Folder discovery did not determine pending status.

| Starting dimension | Exact pending distribution | Total |
| --- | --- | ---: |
| Backend module | platform 22; operational 31; dashboard 5; report 11; audit 9; onboarding 30; support 2; bootstrap 1 | 111 |
| Desktop feature | audit 4; calendar 5; dashboard 10; onboarding 3; operational 5; platform 10; reports 6; support 3 | 46 |
| Other desktop production | Electron main 1; preload 1; generic style 1 | 3 |
| Migration/resource/runtime category | migrations 13; runtime resources 2; auxiliary executable/build tooling 2; operations/data tooling 4; repository configuration/assets 15 | 36 |
| **Starting NOT_REVIEWED** | Exact union of the above, without double counting | **196** |

[scope-decisions.csv](scope-decisions.csv) records an explicit business-versus-infrastructure decision for every starting entry. V29 was initially provisionally deferred, then fully inspected because its contents exclusively protect subscription product identity and commercial snapshots. It is business-owned alongside V27/V28/V34, not a mixed infrastructure migration. The final decision is **164 reviewed / 32 deferred**. No earlier-stage inventory was regenerated.

## B. Files actually reviewed

[FILES_REVIEWED.md](FILES_REVIEWED.md) enumerates all new full-file inspections with checked entries, original Stage 0 batches, physical line counts and exact review groups. [reviewed-files.csv](reviewed-files.csv) contains new credit only. [coverage-checklist.csv](coverage-checklist.csv) preserves the 1,107-file cumulative identity/order and all Stage 1–9 fields while adding Stage 10 extent, purpose, lines and SHA-256. [context-files.csv](context-files.csv) gives supporting inclusive ranges; those files receive **no new coverage**.

| Full-file review set | Backend | Desktop | Migrations |
| --- | ---: | ---: | ---: |
| Audit | 9 | 4 | V13 |
| Dashboard | 5 | 10 | — |
| Report / reports | 11 | 6 | — |
| Onboarding | 30 | 3 | V25 |
| Operational | 31 | 5 | V24 |
| Calendar desktop | — | 5 | — |
| Remaining platform administration | 22 | 10 | V27, V28, V29, V34, V35, V38 |
| Support business/API surface | 1 | 3 | — |
| **Total** | **109** | **46** | **9** |

Backend source lines: **3,535**; desktop: **2,602**; migrations: **757**. Counts include blank/comment lines. Minified classes/components were fully inspected, not credited by path or apparent size. Truncated reads were repaired with smaller complete ranges. Repeated reads do not increase line totals. Of the newly completed files, 295 physical lines had been consulted as partial context in previous stages; full-file credit occurs here for the first time.

DiagnosticsController is a user-facing authenticated API and is included. ApplicationInfoContributor is Actuator plumbing and stays deferred. PilotProvisioningRunner implements the onboarding business provisioner and is included; the generic BackendApplication bootstrap stays deferred. Already reviewed subscription services, platform API client, route/navigation, financial/inventory and security sources were context only.

## C. Onboarding/import architecture and workflows

The implemented import types are CUSTOMER, PRODUCER, PRODUCT, CUSTOMER_OPENING_BALANCE, PRODUCER_OPENING_BALANCE and OPENING_INVENTORY. This is adoption of opening state rather than historical document recreation, explicitly described in [PILOT_ONBOARDING.md:3](../onboarding/PILOT_ONBOARDING.md#L3). Treasury openings use the previously reviewed treasury workflow.

| Step | Source path and resulting behavior |
| --- | --- |
| Provision tenant | Opt-in PilotProvisioningRunner → transactional PilotProvisioningService → organization/company/branch/admin/access, official catalog materialization, catalog assignment and subscription snapshot/history, PROVISION audit. Retry with existing matching identity is a no-op; conflicting/incomplete identity fails. This is deployment-owned, not an HTTP tenant impersonation path. Password validation/hash occurs before persistence; logs show returned IDs, not the credential. |
| Select/upload | OnboardingPage selects type, CSV and adoption date for openings → onboardingApi multipart POST → ImportController ORG_ADMIN guard → ImportBatchService creates organization-owned staging batch/rows. No operational record is created before explicit confirm. Original CSV is not stored as an executable/file path. |
| Parse/normalize | Strict UTF-8/BOM and semicolon CSV, quoted-field parsing, bounded file/row/header contract, trimmed text, identifier validation and code/unit/type normalization. Limit: 2 MB / 10,000 rows; row pages cap at 100. Formula-prefixed nonnumeric input is rejected. |
| Validate/match | Owned master queries; product code is a natural key. Full TCKN/VKN produces candidates; name-only matches require operator decision and do not silently merge. Ambiguous/missing references produce row validation messages. Opening parties must resolve by identity; stock branch code must be unique within the organization. |
| Decisions | Batch+row ownership, mutable VALIDATED/READY state and allowed decision checks → MATCH_EXISTING, SKIP or narrowly allowed explicit CREATE_NEW → recount readiness. Existing matched master records are linked, not silently overwritten. |
| Confirm | [ImportCoordinator:11](../../backend/src/main/java/com/halerp/backend/onboarding/application/ImportCoordinator.java#L11) → short begin transaction → separate REQUIRES_NEW chunks of 100 → completion transaction. Each chunk locks the owned batch and processes only rows with no importedAt. A chunk failure rolls back that entire chunk, preserving prior committed chunks. |
| Apply master rows | ImportChunkService invokes normal CustomerService, ProducerService and ProductService. Their validations, uniqueness/numbering/domain/audit paths remain authoritative. It does not write alternative master entities behind those services. |
| Apply opening rows | Signed current-account posting or opening-record/lot/movement posting, plus row identity and audit, are committed in the same chunk. See D. |
| Retry/failure | Domain permits FAILED → IMPORTING; already processed rows remain excluded. Same-batch/row replay is protected. No whole-file hash/idempotency contract prevents intentional or accidental *new-batch* repetition. C3/C4 describe incorrect partial progress and missing desktop resume. R2 covers process interruption before fail can run. |
| Results | Returned batch counters/rows and org reconciliation → desktop row table, decisions, summary and completion message. Rows use actual server paging. The UI has no batch-history/reopen route/client despite backend GET list/get capability. |

CSV templates returned by ImportController use the parser's actual `type`, `unit`, identifier, quantity/cost/reason fields; no arbitrary client organization or producer/product UUID is accepted for opening CSVs. The desktop `fieldLabels` has some older label keys, so `type`/`unit` can fall back to technical text; this is a presentation mismatch, not a failed import contract.

The provisioner's `new OrganizationSubscription(..., now, now)` arguments mean **startsAt and creation time**, not immediate expiry: the already reviewed constructor computes endsAt from package duration. No expired-at-creation defect is asserted.

## D. Opening inventory/balance/correction trace

| Opening path | Validation / persistence | Downstream interpretation |
| --- | --- | --- |
| Customer balance | Owned customer identity; nonzero signed amount rounded HALF_UP to 2 places, supported monetary magnitude; `CUSTOMER_OPENING_BALANCE`, business adoption date, source `IMPORT_ROW` + row UUID and required description | Positive = customer owes business; negative = credit/advance. Canonical account sums/statement include it without a movement-type whitelist. No synthetic Sale or Treasury movement is made. |
| Producer balance | Same owned producer path, `PRODUCER_OPENING_BALANCE` | Positive = business owes producer; negative = advance. Normal account type/sign validation is reused. |
| Inventory | Revalidates owned unambiguous branch and owned active product; active branch, exact default unit, positive 3-place quantity; optional nonnegative cost. Persists OpeningInventoryRecord → Lot → positive OPENING_INVENTORY movement with source opening UUID and Istanbul adoption-date instant, plus audit | Actual ledger balance includes the movement. Lot origin is OPENING_INVENTORY, acquisition PURCHASE; there is no producer/consignment opening contract. Cost is null if unknown, zero only when explicitly supplied. FIFO later consumes this actual lot. |
| Financial correction | Locks original opening movement, checks current-org account and opening type, calls canonical exact-original negation with original IMPORT_ROW reference; reversal references original movement UUID | Original history remains; repeated compensation fails through existing reversal uniqueness. No rule forbids correcting a balance already used in later collections/payments. Such a correction changes current balance through a compensating entry rather than rewriting usage. |
| Inventory correction | Locks owned opening header then its actual lot; requires ACTIVE, active lot, exactly one movement and remaining quantity equal original. Writes negative OPENING_INVENTORY_REVERSAL, deactivates lot, marks header REVERSED and audits in one transaction | Consumed/transferred/adjusted opening stock cannot be silently reversed. Even net-restored history with additional movements is conservatively refused. Original quantity/cost/source is preserved. Required correction reason is lost: C9. |

The common lot lock is also used by existing stock consumers. This supports correction versus sale/transfer serialization at the lot boundary; no negative-stock race is newly asserted. V25 provides batch-row, opening-row and lot-opening uniqueness, opening-state/origin/type/sign constraints and FKs. Canonical financial original/reversal uniqueness remains the previously reviewed ledger contract.

Two deliberate limits need policy confirmation: imported opening stock checks branch/product active but does not independently check **company active** as ordinary adjustments do; `unit_cost` is parsed with 2-place money rounding then padded to the 4-place storage scale. Neither is labelled a defect without an opening-specific active-state/precision requirement. Stock unit/quantity ownership and conservation are enforced; ordinary stock history is not bypassed.

The correction API is named for onboarding. Financial reversal hardcodes original source IMPORT_ROW; a different manual opening reference is not a supported alternate source in this implementation. The desktop API exposes no correction method/UI, and no opening-record list/detail controller is present here. Whether operator-visible correction tooling is required is a product question; the APIs are not automatically classified as missing UI bugs.

## E. Reporting architecture and report matrix

ReportController and ProfitabilityReportController provide role guards and branch authorization. AdvancedReportService scopes SQL to current organization plus AccessControlService.branchScope booleans/assigned IDs; it does not trust client organization IDs. Filter values are bound parameters; dynamic tables/columns come only from fixed server choices. Empty scopes do not become whole-organization queries. ORG_ADMIN's no-branch choice is organization-wide; MANAGER's no-branch choice is assigned scope. Certain operational report roles require an explicit branch.

Every desktop report uses ReportTablePage config → matching `/api/reports/{kind}` filters → page+unpaged summary → configured columns and ReportSummaryStrip. Every table kind also has a same-filter backend `/export` CSV path. No server PDF report implementation exists here: ExportMenu captures the **displayed page** as PDF and labels it accordingly. CSV traverses the matching result, with an explicit 10,000-row error limit. Audit CSV separately advertises its most-recent-2,000-record cap. These stated scopes are not treated as silent export truncation defects.

| API / desktop report kind | Controller roles besides ORG_ADMIN | Source, status and aggregate definition | Scope / notable output |
| --- | --- | --- | --- |
| sales | MANAGER, SALES | Sale headers; optional DRAFT/COMPLETED/CANCELLED filter; stored subtotal, signed chargeTotal, totalAmount | Branch/date/customer/product/number; product EXISTS avoids duplicating header totals. |
| product-sales | MANAGER, SALES | COMPLETED sale items; quantity and line_total | Product+unit groups; returnedQuantity is currently literal zero because no sale-return implementation is used here. Sale-level charges are expressly not apportioned. |
| customer-sales | MANAGER, SALES | COMPLETED sale headers grouped by customer | Branch/date; stored header amounts including charges. |
| goods-receipts | MANAGER, RECEIVING | Receipt headers; optional state including REVERSED; stored purchase subtotal/charges/payable | Branch/date/producer/product/number; one header per document. |
| producer-purchases | MANAGER, RECEIVING | COMPLETED receipt headers grouped by producer | Row fields include count/subtotal/charges/payable. Aggregate summary currently returns producerCount and payable only; optional desktop summary keys for count/subtotal/charges are absent and therefore omitted. |
| customer-collections | MANAGER, CASHIER | Collection documents, not duplicate treasury joins; rows can include CANCELLED, summary amount sums COMPLETED only | Branch/date/customer/method/account/status/search; cancellation rows retained for history. |
| producer-payments | MANAGER, CASHIER | Same document-based payment semantics | Branch/date/producer/method/account/status/search. |
| customer-receivables | MANAGER, SALES, CASHIER | Signed financial amounts per customer, optional positiveOnly | No date filter; current position. Broken branch reference scope is existing Stage 6 C1. |
| producer-payables | MANAGER, CASHIER | Signed financial amounts per producer | Same C1, including missing settlement and reversals for restricted scope. |
| customer-risk | MANAGER, SALES, CASHIER | Configured/effective risk and CURRENT_DATE validity; signed receivable | Same C1 affects balance/total, not risk status itself. |
| profitability/sales | MANAGER | COMPLETED sale total revenue; actual allocations and known receipt/opening cost | Assigned scope/date/customer/product/number/completeness. Partial/unknown cost suppresses grossProfit/margin. |
| profitability/products | MANAGER | COMPLETED line revenue; allocation cost per product/unit | Explicitly excludes undistributed header commercial effects. |
| profitability/customers | MANAGER | COMPLETED sale total and verified FIFO costs grouped by customer | Completeness and incomplete-sale/quantity evidence retained. |
| operational-summary (API only) | MANAGER | COMPLETED branch sale/receipt totals, org current positive balances, org original collection/payment amounts | Selected branch applies to operational documents, not financial totals. Cancellation aggregation error is C8; financial scope definition is a question, not a newly established IDOR. |

Profitability cost follows STOCK_TRANSFER `source_lot_id` ancestry to receipt or opening origin, with depth/cycle guards. It uses actual allocation quantities × unit cost and rounds portions to 2 places. Missing allocations/unknown costs are surfaced, not converted into zero cost/profit. This is an ancestry path for **cost**, not a producer-settlement ownership repair for Stage 4 C1. No opening consignment acquisition is invented.

Rows/count/summary use matching filters; summaries cover all matching rows, not only the page. Collection/payment rows intentionally retain cancelled original amounts while the effective summary excludes them. CSV uses the same rows, so adding all displayed original amounts without status filtering is not the summary contract. Cost completeness and sale-level versus product-level revenue distinctions are documented in the UI.

## F. Dashboard metric trace

| Metric | Source / scope / period | Desktop interpretation |
| --- | --- | --- |
| Draft operational counts | Receipt/Sale repositories, selected branch, DRAFT; backend role determines available fields | Current DashboardPage does not render these DTO fields; an unused capability, not a broken mutation. |
| Today sales / receipts | COMPLETED headers, owned selected branch, server LocalDate.now | Stored sale total / receipt payable, count; role-specific cards. Cancelled/reversed headers are excluded. |
| Current stock | Canonical InventoryMovementRepository aggregation by selected branch/product/unit | Row, positive and zero row counts; no mutable quantity-only stock source and no invented valuation. |
| Current receivable/payable position | Canonical all-movement account sums, then positive balances only, organization-wide; **ORG_ADMIN only** | Clearly labelled organization/current position; credits/advances do not offset another party's positive balance. Includes opening, compensation and settlement types. |
| Today cash metrics | Original collection/payment plus corresponding reversal types on business date, organization-wide, negated display; ORG_ADMIN only | Cancellation nets to zero on original business date; distinct from C8's stale summary endpoint. |
| Trend | Last 7–90 inclusive days, zero filled; role-invisible series null. Branch sales/receipts and org effective cash | 7/30/90-day chart/table/total, labelled branch versus organization. No previous-period comparison is implemented. |
| Top products | COMPLETED sale line_total, selected branch/date window, ranked monetary revenue | Deliberately product line revenue, not document revenue or heterogeneous-unit quantity. |
| Recent activity | Role-appropriate existing sales/receipts list APIs, five latest records, selected branch | Links use returned entity IDs; request cleanup rejects late results. Fetch failure currently renders an empty list without explaining failure. |
| Report-center headline | COMPLETED current-month sale report, profitability report, current positive receivables report | Last item is lifetime current position despite sharing a headline area. Restricted-user receivable metric inherits Stage 6 C1. |
| Platform KPIs | PlatformDashboardService explicit platform actor; active org count, configured/usable subscription queries, expiring window 30 days, suspended count, PAYMENT_REPORTED orders and eight recent/expiring/audit entries | Cross-tenant aggregates are intentional SUPER_ADMIN administration. Active subscriptions are counted by subscription terms, not joined organization activity; clarify whether KPI should mean configured-active or usable tenant. |

DashboardPage clears state and uses requestSequence, including effect cleanup; preserving this protection avoids the recurring branch A→B response race. OverviewSection and RecentActivity reject late responses through live flags. They can retain old display briefly while replacement loads, but no wrong-entity mutation is present. Current cash cancellation uses the original business date, so compensation is included with its original in these period sums.

Date bases differ: dashboard uses JVM local date, risk SQL uses DB CURRENT_DATE, calendar works in user-local days, while reminder/business subscription periods explicitly use Europe/Istanbul. Deployment/timezone agreement remains R6; no runtime timezone was inspected or changed.

## G. Audit architecture/security trace

Business mutation → [AuditService.record:55](../../backend/src/main/java/com/halerp/backend/audit/application/AuditService.java#L55) MANDATORY joining transaction → current organization/actor references → whitelisted scalar/collection metadata → append-only AuditEvent → scoped query → tenant/platform UI. recordPlatform independently requires platform admin; null-tenant catalog events are constrained by V28/V35. Pilot provisioner intentionally records its system-established admin actor directly in the same transaction.

V13 prevents UPDATE/DELETE of audit history; JPA audit fields are not mutable business setters. V27 adds platform actor FK/single-actor check; V28/V35 restrict null-organization catalog/payment-setting audit events. Queries use organization and branchScope, including an explicit whitelist of organization-level null-branch events so a null branch cannot expose arbitrary branch document history to MANAGER. Date range is validated; results sort occurredAt and ID descending and cap page size at 100. Platform queries repeat actor checks.

Audit failure joins the calling business transaction and rolls back that transaction. It is not suppressed or committed as an unrelated side ledger. This is worth preserving, but also makes **C1's valid metadata incompatibility functional**, not just missing logging. For previously reviewed provider result writers, a sink rejection can roll back local result persistence after an external effect; no provider calls were made to exercise that possibility.

The audit API accepts filter fields, not arbitrary metadata. The sink allows no password/hash/token/ciphertext/UBL/XML key and rejects nested objects. The inspected Stage 10 callers use IDs, bounded labels, states, quantities/counts/amounts, change indicators and a masked payment destination. No actual secret/raw-UBL audit leak was established. Operational note auditLabel can include the first 120 characters of operator free text, so the whitelist is **not** a secret-content scrubber. Allowed String values have no universal length/content sanitizer; caller contracts remain necessary. Provider internals were not reopened.

Tenant AuditPage has incomplete action/entity types. Missing valid actions cause a concrete crash (C2); missing entity labels alone have a safe generic fallback and affect filterability. PlatformAuditPage uses string fallbacks and handles PROVISION. Filter/list requests in both pages can reorder (R3). ExportMenu produces a paged visual PDF; AuditPage CSV explicitly fetches up to 20 pages of 100.

## H. Subscription/entitlement trace

All subscription backend files, tenant subscription UI and platform organization management were already fully reviewed in Stage 1; this Stage does not claim new credit for them. The remaining platform catalog/payment/dashboard services, associated desktop administration and owned migrations are fully reviewed now.

Package create DRAFT → add dated price → activate → catalog selection/order or administrator assignment → subscription's frozen package/duration/price snapshot. Public catalog mutation/list/preview methods repeat isPlatformAdmin, use product row locks and expected version on metadata edits. Internal MANDATORY `assign` is trusted by provisioning/subscription services; it requires an ACTIVE duration-bearing product with an effective price and marks firstSoldAt. Hidden products remain assignable by explicit platform administration, whereas tenant ordering checks visibility too; no UI hiding substitutes for ownership.

Price intervals are half-open [from, until), TRY only, nonnegative net amount and 0–100 VAT, exact two-place price inputs, rounded gross. The service serializes through the product, closes a prior open interval and rejects overlaps/past starts. V28 also locks the parent and prevents overlapping or rewritten historical prices for direct SQL writers. V29/V34 protect sold SKU/duration/first-sale identity; used packages are archived/soft removed according to lifecycle, not destructively rewritten. Existing subscription snapshots/history are preserved when catalog presentation changes.

Payment settings require platform actor, validate normalized Turkish IBAN checksum, lock the singleton existing row and require its expected version. Audit includes only bank name plus masked last four IBAN digits and changed field names. Tenant orders intentionally snapshot the payment destination; no provider banking call/billing system is implemented. V35 creates the open-order uniqueness/state/reference/snapshot model; V38 adds tenant-composite creator/approved-subscription FKs, receipt digest requirements and snapshot immutability. Platform order approve/reject are locked, role-checked and repeat-aware through already reviewed services. The remaining UI drops all but the first result page (C7). Reference width fails at counter growth (C10).

Current subscription enforcement is the previously reviewed [SubscriptionEnforcementFilter:49](../../backend/src/main/java/com/halerp/backend/shared/security/SubscriptionEnforcementFilter.java#L49), querying current persisted terms on protected tenant API requests. Missing/expired/suspended/cancelled terms produce 403 independent of cached UI visibility. Status/password/order recovery paths remain available subject to their own role and organization checks. Platform principals bypass tenant entitlement, not platform authorization. No new feature-per-plan flags or automatic billing contract exists in these sources; package SKU/duration do not prove a granular feature entitlement model.

Platform dialog fieldsets freeze during mutation; catalog edits carry version and errors preserve inputs. PlatformPaymentSettingsPage and reminder/import forms have narrower pending-control/dirty-state weaknesses recorded as R5. The existing Stage 1 topbar entitlement visibility mismatch remains: CalendarMenu/NotificationBell can request protected operational APIs while subscription is blocked; backend denial is preserved.

## I. Remaining admin/operational UI trace

The context route tree gates tenant account/subscription, generally not per-page roles. Page-specific guards and backend checks supply actual authorization. Source-backed reachability below is not a claim that UI visibility authorizes requests.

| Page / entry | Actual route and visibility | API/service policy | Integrity result |
| --- | --- | --- | --- |
| Tenant home | `/app`, all tenant roles | Dashboard controller branch check; service org check and role-specific fields | Main sequence guard preserved; scoped stock and explicit org finance labels. |
| Audit | `/app/audit`, ORG_ADMIN/MANAGER nav and page guard | AuditController same roles; scoped query/branchScope | C2 invalid frontend enum coverage; R3 request ordering. |
| Onboarding | `/app/admin/onboarding`, ORG_ADMIN nav/page guard | Import/Correction controllers ORG_ADMIN; owned batch/row/master/opening validation | C3/C4 failure counter/resume; correction APIs absent from this UI. |
| Reports center / 13 tables | `/app/reports` plus catalog routes; center nav only ORG_ADMIN/MANAGER, individual catalog/table permits appropriate SALES/RECEIVING/CASHIER | Corresponding report controller roles plus branch scope, SQL org | Nonadmin direct route is supported for its report but normal center nav is hidden. R3 results; report hyperlinks can point to stricter target roles. |
| Reminders list/create/detail/edit | `/app/reminders`, `/new`, `/:reminderId`, `/:reminderId/edit`; all tenant roles | Authenticated endpoints; current organization, assignee/creator/admin, linked-entity role/branch checks; locked/versioned mutation | C5 stale form/detail identity; C6 paging; errors visible but generic. Detail offers lifecycle buttons for any OPEN row, even readers whom service denies. |
| Notifications | `/app/notifications`, all tenant roles | Organization/current-user scoped derived warnings with role/branch filters | No remote notification/send operation. Loading/error visible; unsequenced requests R3; pagination available. |
| Notes embedded | Customer/producer detail wrapper, sale/receipt detail; entity IDs in props | OperationalEntityAccessService validates linked type role/ownership/branch; author/admin mutation | C5 shared stale state; no parent-key reset. Archive preserves/read-displays history despite dialog text saying no longer listed. |
| Calendar | `/app/calendar`, topbar CalendarMenu link rather than sidebar | Own reminder API paths with server authorization | Day/week/month and shared range hook fully inspected; explicit max 500 records per range, no overflow message. Pending actions/error details are limited. |
| Platform home/catalog/subscriptions | `/app/platform`, `/app/platform/subscriptions` tabs and org filter; SUPER_ADMIN nav/platform-user page guard | Platform controller guards plus service actor checks | Frozen snapshots, explicit status errors, locked/versioned writes. Dialog state uses selected objects, not route UUID mutation. |
| Platform payment settings | `/app/platform/payment-settings`, SUPER_ADMIN | Same actor/version/IBAN policy | Error surfaced; editable while pending and no dirty-navigation guard R5. |
| Platform order review | `/app/platform/subscription-orders`, SUPER_ADMIN | Platform-only list/receipt/approve/reject | C7 page truncation; selected order source and backend lifecycle checks preserved. Filters/selection remain mutable while pending. |
| Platform audit | `/app/platform/audit`, SUPER_ADMIN | Repeated platform service actor check | Actual paging, fallback action/entity labels; R3 filter request ordering. |
| Support / FAQ | `/app/support`, `/app/support/faq`, tenant roles, tenant route/subscription gate | Local read UI; composeMail delegates previously reviewed Electron bridge | Encoded subject/body, organization/user/branch metadata, no credential state. Source explicitly labels contact values placeholders; product readiness question, no real message sent. |
| Diagnostics (API only) | GET `/api/diagnostics`, no current SupportPage fetch surface | Authenticated, optional branch helper; CurrentUser organization | Returns version/schema/profile/JVM/time metadata, not environment values or secrets. Future tooling caller unspecified; Stage 11 owns generic info/collection plumbing. |

Reminder link selectors use current role and chosen branch; selected existing links get individually loaded/validated. Selectors fetch capped first pages (masters 100, documents 100 or transfer page) and lack full search/paging, so selecting older/new linked records is a usability/product question. Backend link ownership checks remain authoritative. Active master data can be relevant to historical notes/reminders; inactive links are not new operational stock/financial transactions.

## J. Cross-module reconciliation findings

| Cross-module invariant | Established result |
| --- | --- |
| Opening financial balance = signed movements | Canonical account sums include opening/original/reversal/settlement without whitelist. Imported financial reconciliation explicitly joins original plus exact compensation by reversal_of_movement_id. Cancellation/correction does not erase history. |
| Opening stock explainable by history | Opening header → actual opening lot → positive source movement; sale/transfer/adjustment consumes ledger. Correction writes equal negative source movement and preserves original. Consumed stock is refused. |
| Adoption inventory reconciliation | Sums ACTIVE opening headers by unit and known/unknown cost, not current remaining stock. UI labels it opening stock, not available stock. Consumption alone does not reduce this adoption register. |
| Restricted financial reports | Existing S6-C1 persists for all three financial-reference-based reports and report-center receivable headline. Ordinary financial statements/dashboard/reconciliation use other sums and do not inherit that root. |
| Settlement / transfers | S7 producer posting belongs in all-movement sums; restricted payable query omits it under S6-C1. Profitability ancestry recovers transfer cost but does not repair lost producer_id eligibility from Stage 4 C1/Stage 7. No settlement internals were rereviewed. |
| Collections/payments in summaries | Dedicated documents and dashboard effective sums net cancellation. Operational-summary only sums originals: C8. Rows/export intentionally retain cancellation history, so raw row sum and effective summary differ by documented status semantics. |
| Audit after opening correction | Actor/type/source/quantity/time retained in same transaction. Inventory correction reason lost (C9); audit page may fail rendering valid opening actions (C2). |

There is no reconciliation claim of exactly-once *new-file* import, gapless numbering, statutory deductions, historical-document reconstruction, or cross-party netting. Those are contracts to decide, not inferred accounting bugs.

## K. Authorization/service-boundary findings

| Public HTTP family | Controller authorization | Service ownership/access | Repository/query boundary |
| --- | --- | --- | --- |
| Imports / corrections | ORG_ADMIN | Current-org owned batch; row belongs batch; master references org; opening original account/header org, lot derived from owned opening | Owned batch lock/list; org natural-key lookup; polymorphic/UUID writes receive validated entities |
| Notes / linked reminders | Authenticated tenant calls | Explicit per-entity roles and AccessControl helpers; note org/author/admin; reminder org/creator/assignee/admin; branch-valid active assignee | Org/link note list; org reminder spec/assigned branch filters; header lock/version |
| Derived notifications | Authenticated tenant call | Current organization/user/roles supplied by service, not request | Fixed SQL branch/role/current-user conditions and matching count |
| Dashboard | Branch/role guards | Org match; role-redacted outputs; does not repeat assignment check in every helper | Selected branch and org aggregates; R1 trusted entrypoint concern, no new HTTP bypass |
| Reports | Per-report role and optional/required branch helper | Advanced/Profitability use branchScope/current-org; summary checks org but relies on controller assignment/role | Fixed org predicates and boolean scope; S6-C1 changes attribution, not tenant root scope |
| Tenant audit | ORG_ADMIN/MANAGER | Query validates range/current-org/branchScope; no repeated tenant audit role check inside search | Scoped branch and null-branch type whitelist |
| Platform catalog/payment/dashboard/audit/order | SUPER_ADMIN | New public platform services repeat isPlatformAdmin; prior order/subscription services also guard actors | Catalog is intentionally platform-owned; tenant-targeted subscriptions/orders use their defined platform or scoped tenant path |
| Diagnostics | Authenticated plus optional branch helper | CurrentUser organization; no independent branch recheck after helper | Metadata query is instance-level, not arbitrary tenant record lookup |

No new reachable forged-UUID cross-tenant HTTP access was established in this Stage. Trusted internal provisioning/catalog/ledger helpers must not be mislabelled HTTP IDORs. Some services still rely on controller role/assignment guards, strengthening Stage 1 R1 as a future caller-contract risk. Tenant SUPER_ADMIN bypass was not added or inferred: platform actors use platform APIs, while tenant services require an organization principal.

## L. Confirmed defects

Each finding below is a source-supported failure, not a policy preference or a test result. Existing root findings are followed up in O, not counted again.

### S10-C1 — Medium: audit whitelist rejects valid e-document writer events

- **Exact file/method:** [AuditService.java:84](../../backend/src/main/java/com/halerp/backend/audit/application/AuditService.java#L84), `safeMetadata`; whitelist at 20–45, MANDATORY `record` at 55–61.
- **Concrete evidence:** Whitelist has no `invoiceNumber`/`documentType`, but previously reviewed [EInvoiceSubmissionWriter.java:47](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java#L47) calls record with those exact keys after saveAndFlush. Bounded context also establishes result keys `status`/`attemptCount` at 61–66, refresh `status`/`statusCode` at 78–80, cancellation `reason` at 91–92 are unsupported. Sink throws IllegalArgumentException, not sanitizes/skips those fields.
- **Realistic scenario:** ORG_ADMIN starts an otherwise valid owned issuance. Creating PENDING reaches the audit sink, which throws and rolls back that local transaction before the provider-send stage. Valid writer operations cannot commit through their normal audited path. For an existing submission, an external result followed by rejected audit metadata can also leave local outcome persistence rolled back; no actual remote operation was performed here.
- **Affected workflow/data:** E-document pending/result/status/cancellation audit and local persistence. Independent audit contract root; Stage 9 session-cache High finding remains unchanged. Some previously traced later issue behavior is conditional on first correcting this blocker.
- **Smallest safe correction:** Align writers with an explicitly approved bounded metadata schema (existing semantic keys where suitable, narrow new keys where necessary), with typed enum/count/string limits and no credentials/full UBL/provider payload. Preserve fail-closed validation and same-transaction audit; do not globally accept arbitrary metadata.

### S10-C2 — Medium: valid onboarding audit actions crash the tenant audit page

- **Exact file/component:** [audit/presentation.ts:19](../../desktop/src/renderer/features/audit/presentation.ts#L19), `auditActionPresentation`; [AuditPage.tsx:225](../../desktop/src/renderer/features/audit/AuditPage.tsx#L225) obtains view, then dereferences `view.tone`/`view.label` at 236. Frontend union/map at types:6 and presentation:4–15 omits backend actions.
- **Concrete evidence:** [AuditAction.java:6](../../backend/src/main/java/com/halerp/backend/audit/domain/AuditAction.java#L6) includes VALIDATE, CONFIRM, IMPORT, PROVISION and others. ImportBatchService emits VALIDATE at 59, ImportLifecycleService emits CONFIRM at 28 / IMPORT at 36; PilotProvisioningService emits PROVISION at 57. Audit query permits IMPORT_BATCH organization-level records at 26, so an ORG_ADMIN can receive them. JavaScript lookup of a missing action returns undefined; the page does not fall back before dereferencing it.
- **Realistic scenario:** An ORG_ADMIN uploads a valid CSV, then opens Denetim Kaydı with no excluding filter. A returned VALIDATE event makes that page render throw. No HKS/e-invoice action is required to trigger this.
- **Affected workflow/data:** Tenant audit visibility and CSV label creation; persisted audit remains intact. This differs from prior missing-audit findings and Stage 6 financial movement labels.
- **Smallest safe correction:** Complete frontend action union/presentation/verbs/filter parity and add a safe unknown-action fallback. Add valid entity types/labels for filter parity without weakening backend scope.

### S10-C3 — Medium: failed imports report zero committed progress after successful chunks

- **Exact file/class:** [ImportLifecycleService.java:41](../../backend/src/main/java/com/halerp/backend/onboarding/application/ImportLifecycleService.java#L41), `fail`; [ImportBatch.java:60](../../backend/src/main/java/com/halerp/backend/onboarding/domain/ImportBatch.java#L60), `fail`.
- **Concrete evidence:** [ImportChunkService.java:58](../../backend/src/main/java/com/halerp/backend/onboarding/application/ImportChunkService.java#L58) commits each chunk in REQUIRES_NEW. Header imported/skipped counters are populated only by complete at lifecycle:33–35/domain:57. fail changes status/message only. [OnboardingPage.tsx:175](../../desktop/src/renderer/features/onboarding/OnboardingPage.tsx#L175) presents this stale importedRowCount as actual imported progress.
- **Realistic scenario:** First 100 opening-stock rows commit. A product needed by row101 is then deactivated; chunk revalidation rejects that row. Header returns FAILED with importedRowCount still zero while 100 opening records/lots/movements already exist. After restoring that product, the operator can conclude nothing posted and upload a fresh batch, whose new row UUIDs do not replay-protect those first 100 openings.
- **Affected workflow/data:** Partial import visibility and reconciliation decisions; duplicate effects require a new operator submission, not automatic duplicate posting by the same batch.
- **Smallest safe correction:** Recount persisted imported/skipped rows in the failure transaction or derive response counters from persisted rows consistently; display partial success and remaining work explicitly. Do not roll back/delete committed history or disguise the whole batch as atomic.

### S10-C4 — Low: desktop cannot resume the failed batch supported by the backend contract

- **Exact file/component:** [OnboardingPage.tsx:110](../../desktop/src/renderer/features/onboarding/OnboardingPage.tsx#L110), closed-state calculation; action bar at 209–215 and confirmBlocker at 113.
- **Concrete evidence:** FAILED is closed, only "Yeni aktarım başlat" is offered; confirm is only enabled for READY. Backend [ImportBatch.java:52](../../backend/src/main/java/com/halerp/backend/onboarding/domain/ImportBatch.java#L52) permits FAILED retries, and [PILOT_ONBOARDING.md:42](../onboarding/PILOT_ONBOARDING.md#L42) explicitly promises failed batches resume from unprocessed rows. Existing API confirm can be reused, but UI never exposes it or batch history/reopen.
- **Realistic scenario:** A second-chunk failure is resolved without changing staged rows. Operator still has that FAILED batch on screen but cannot invoke its supported safe retry; re-upload is the only displayed continuation.
- **Affected workflow/data:** Recoverable import workflow; combined with C3 it encourages unsafe new-batch repetition, but this finding's severity counts only missing supported UI recovery.
- **Smallest safe correction:** Offer FAILED-batch resume with committed/unprocessed counts, reuse its UUID and confirm endpoint, and allow owned history/reopen. Keep FAILED decision-mutation restrictions unless separately designed.

### S10-C5 — Medium: operational editors/details retain actionable state across entity changes

- **Exact file/components:** [ReminderPages.tsx:47](../../desktop/src/renderer/features/operational/ReminderPages.tsx#L47), ReminderFormPage route load; save targets current reminderId at 52. ReminderDetailPage retains row at 58 and mutates row.id at 59. Shared [NotesSection.tsx:8](../../desktop/src/renderer/features/operational/NotesSection.tsx#L8) retains rows/edit/archive state on prop change; archive targets retained note.id at 11.
- **Concrete evidence:** No reset of initialized/form/baseline or row/dialog state on new reminderId; no latest-response/loaded-ID check. Form save remains enabled with old initialized state. Shared notes do not clear modal/data when entityType/entityId changes. Actual [App.tsx:188](../../desktop/src/renderer/App.tsx#L188) reuses unkeyed NotesSection when customer/producer route ID changes. Backend note-update rejects a changed parent, but archive validates the old note's own authorized parent, not the displayed new page.
- **Realistic scenario:** Load editable reminder A, navigate to editable B and save before B loads: form still describes A but PUT targets B. If B load fails, this remains possible. In detail, B route can still show actionable A and complete/cancel A. Separately navigate customer A→B while A's notes/confirmation are retained; archiving the displayed retained note changes A's note under B's page. Both records can be legitimately accessible; this is wrong-target integrity, not an authorization bypass.
- **Affected workflow/data:** Reminder text/links/assignment/lifecycle and embedded operational notes. These owning files were not reviewed in prior stages; one shared NotesSection occurrence is counted once across its callers.
- **Smallest safe correction:** Reset/key state per route/parent identity, reject late responses, bind initialized entity and dialogs to current identity, and require equality before mutation. Preserve server owner/state checks and note parent immutability.

### S10-C6 — Low: reminder pagination always resets to the first page

- **Exact file/component:** [ReminderPages.tsx:37](../../desktop/src/renderer/features/operational/ReminderPages.tsx#L37), ReminderListPage `change`; pagination calls at 38.
- **Concrete evidence:** change first writes the requested key/value, then unconditionally overwrites `page` with `0`. Next/Previous call change('page', ...), so their requested page is discarded.
- **Realistic scenario:** User has 26 reminders and clicks Next on a 25-row list. URL/request remain page=0, so the final reminder cannot be reached through paging.
- **Affected workflow/data:** Reminder list navigation, not stored reminders or backend pagination.
- **Smallest safe correction:** Reset page only when another filter changes; pass page changes directly and disable navigation while appropriate loads are pending.

### S10-C7 — Low: platform subscription orders silently discard every page after the first

- **Exact file/component:** [PlatformSubscriptionOrdersPage.tsx:24](../../desktop/src/renderer/features/platform/PlatformSubscriptionOrdersPage.tsx#L24), `load` and rendering at 30.
- **Concrete evidence:** Calls `platformApi.subscriptionOrders(status)` without page, retains only page.content and has no page state/navigation/total. Previously reviewed [platform/api.ts:10](../../desktop/src/renderer/features/platform/api.ts#L10) defaults page=0, size=25; platform backend returns a proper paged response.
- **Realistic scenario:** 26 APPROVED/REJECTED orders match the chosen filter. The older item and its receipt cannot be reached through this screen, while the UI presents the result as its order list. A PAYMENT_REPORTED queue can eventually be drained by acting on visible records, but historical paging remains unavailable.
- **Affected workflow/data:** Platform review/history/receipt discovery; no unauthorized or duplicate approval follows from this defect alone.
- **Smallest safe correction:** Retain server page metadata, add page navigation with reset on status change and latest-request handling, preserving selected order identity.

### S10-C8 — Medium: operational-summary cash totals ignore cancellations

- **Exact file/method:** [OperationalReportService.java:31](../../backend/src/main/java/com/halerp/backend/report/application/OperationalReportService.java#L31), `summary`; payment equivalent at 32. Public route [ReportController.java:20](../../backend/src/main/java/com/halerp/backend/report/api/ReportController.java#L20).
- **Concrete evidence:** Calls summarizeMovementType for CUSTOMER_COLLECTION / PRODUCER_PAYMENT only. [FinancialMovementRepository.java:106](../../backend/src/main/java/com/halerp/backend/financial/persistence/FinancialMovementRepository.java#L106) filters that exact type; compensation entries are different types. Canonical cancellation writes exact positive reversal at FinancialTransactionService:88–91/137–140 on the original business date; DashboardQueryService:94 includes both types. Dedicated report summaries at AdvancedReportService:13 include only still-COMPLETED documents. The repository's remediation report also explicitly notes this separate summary endpoint was left unchanged at 478.
- **Realistic scenario:** Record then cancel a 100 TRY collection in the requested period. Current account and treasury compensate and effective dashboard/dedicated summary show zero, but operational-summary still returns collections=100. Same issue for cancelled producer payment.
- **Affected workflow/data:** Cash summary API amounts and consumers; no financial ledger corruption. This is independent of S6-C1's branch-reference attribution whitelist and is counted once for both cash directions.
- **Smallest safe correction:** Sum original+reversal types under matching business-date semantics, or aggregate still-COMPLETED transaction documents. Preserve the deliberately chosen org/branch financial scope; resolve scope labelling separately.

### S10-C9 — Low: required inventory opening correction reason is discarded

- **Exact file/method:** [OpeningCorrectionService.java:15](../../backend/src/main/java/com/halerp/backend/onboarding/application/OpeningCorrectionService.java#L15), `reverseInventory`.
- **Concrete evidence:** [OpeningCorrectionRequest.java:6](../../backend/src/main/java/com/halerp/backend/onboarding/api/dto/OpeningCorrectionRequest.java#L6) requires bounded SafeText reason; controller passes it. reverseInventory never reads it: movement receives source/date/quantity only, opening.reverse has no argument, and audit Map contains quantity/unit/result only. [OpeningInventoryRecord.java:43](../../backend/src/main/java/com/halerp/backend/onboarding/domain/OpeningInventoryRecord.java#L43) retains original reason and sets status/time, not reversal explanation. Financial correction at service:14 does preserve reason in reversal description.
- **Realistic scenario:** Admin corrects untouched opening stock for "duplicate adoption entry". Compensation and actor audit succeed, but the mandatory explanation exists nowhere after the request; an auditor cannot distinguish that reason from other corrections.
- **Affected workflow/data:** Correction provenance/explanation, not amount/quantity conservation. This differs from previous absent-settlement-audit roots because a scoped audit event is recorded here.
- **Smallest safe correction:** Preserve a bounded correction-specific explanation in audited metadata or an immutable reversal field, without replacing original opening reason. Approve a narrow audit key/content contract; a persisted schema field requires a new migration.

### S10-C10 — Low: subscription order reference formatting truncates larger counters

- **Exact file/function:** [V35__subscription_bank_transfer_orders.sql:93](../../backend/src/main/resources/db/migration/V35__subscription_bank_transfer_orders.sql#L93), `assign_and_protect_subscription_order_reference`.
- **Concrete evidence:** Global NO CYCLE sequence is formatted with `lpad(nextval(...)::text, 6, '0')`; LPAD's fixed result length truncates an input longer than six characters. The same table makes order_reference unique at 26. Formatting 1000000 yields the six-character prefix 100000, already used at counter 100000 if that earlier order exists.
- **Realistic scenario:** As the global platform sequence eventually reaches seven digits, including values consumed by rolled-back inserts, a new order conflicts with a historical six-digit reference. This is a capacity-bound failure, not an immediate rollout outage or unlawful numbering-gap claim.
- **Affected workflow/data:** New subscription order creation at counter growth; uniqueness fails safely rather than overwriting history.
- **Smallest safe correction:** In a **new migration**, replace formatting so short counters pad to six and longer counters are retained in full. Keep the sequence and unique historical references; do not edit V35 or reset/rewrite history.

## M. High-confidence risks requiring later verification

| Risk | Evidence / practical uncertainty | Later verification / narrow direction |
| --- | --- | --- |
| **S10-R1 / Low — request-facing helpers retain controller-owned role/assignment policy** | Dashboard get/trend validate org and derive role-specific output but depend on controller branch check; OperationalReportService and AuditQueryService tenant search depend on controller role. Import public services depend on ORG_ADMIN controllers, while enforcing org ownership. No production unguarded HTTP caller established. | Keep controller gates; document trusted helpers or repeat agreed role/branch checks at request-facing entrypoints. Do not add tenant guards to deployment/platform provisioning indiscriminately. Stage 1 R1 remains open, not promoted to IDOR. |
| **S10-R2 / Medium — process interruption can strand a partially imported batch in IMPORTING** | Coordinator catches RuntimeException to mark FAILED, but termination/crash after begin/chunk commit does not execute that catch. Domain only allows READY/FAILED begin and forbids IMPORTING cancel; no import recovery worker/resume-owner token is present in this module. | Exercise crash/restart at chunk boundaries later; design an explicit owned recovery operation that first proves no live worker owns the batch. Preserve imported rows and source uniqueness, avoiding broad state resets/deletes. No crash was induced in this review. |
| **S10-R3 / Low — list/filter requests and bounded calendar retrieval can present incomplete or stale results** | ReportTablePage:85, AuditPage:121, platform audit:25, notifications:5 and reminder list:35 lack newest-request rejection. Calendar hook:27 caps five100-row pages without overflow indication. Reminder summary:27 counts assigned OPEN rows without the branch filter its list:18 uses; granted-branch removal can make counts and next/list disagree. | Delay/reorder responses, remove a branch grant and exceed range cap with static fixtures when tests are authorized. Align summary scope, expose caps and bind displayed data to active query. PDF current page versus CSV all matches is deliberate; no inherent export promise is invented. |
| **S10-R4 / Low — note update/archive concurrency has no version or header lock** | OperationalNoteService:12–14 uses unlocked find; domain has no optimistic version while reminders do. Stale update versus archive can contend and may overwrite archival fields under ordinary JPA updates. Source does not establish runtime SQL/interleaving outcome. | Verify actual ORM update columns and concurrent archive/update, then add minimal optimistic version or lock/state validation if needed. Current single-request archived mutation refusal remains correct. No confirmed unarchive race is claimed. |
| **S10-R5 / Low — editable or navigable state during pending business/admin saves can be lost** | Reminder form:52–53 clears baseline using captured form while inputs remain editable; detail confirmation always busy=false. Onboarding file/date controls and start-over/page state are not uniformly disabled; platform payment form:26 disables submit only and lacks dirty guard. Some order selection/filter controls remain available during approve/reject. | Verify delayed submit plus typing/navigation and result reconciliation. Freeze relevant controls or preserve captured request vs later edits/dirty state; use actual mutation busy guards. Server locks/versions protect repeated state writes where present; no duplicate ledger effect is inferred. |
| **S10-R6 / Low — business-day definitions depend on unverified deployment clock agreement** | Dashboard dates use JVM LocalDate.now (:91/:109), risk/notification SQL CURRENT_DATE, calendar date helpers use user local date, reminder/subscription business periods use Europe/Istanbul. Runtime configuration is intentionally Stage 11. | Verify JVM, DB session and desktop day behavior around Istanbul midnight with fixed clocks later; explicitly choose the business-day basis if required. No configured timezone values or live database state were read. |

## N. Correct protections worth preserving

- Import upload only stages; explicit ORG_ADMIN confirmation creates business data. Natural-key matching is tenant scoped, does not merge by name alone and does not overwrite matched cards. Existing normal master services are reused.
- Batch header locking, importedAt selection, row/source/opening uniqueness and per-chunk atomicity prevent same-batch double application; partial success is intentional and documented. Failed retry must preserve those invariants.
- Opening quantities/amounts use BigDecimal and normalized scale; signed balance meaning is explicit. Unknown stock cost stays null. Opening lots are explainable by source movements and canonical FIFO/profitability, not a mutable stock counter.
- Correction compensates exact original balance/quantity, preserves immutable original history, validates organization, and refuses consumed opening lots while sharing lot locks with normal consumers.
- Reporting uses fixed SQL plus bound filters, current organization and explicit branchScope booleans. Header product filters use EXISTS rather than duplicating document totals. Cost completeness is surfaced and distinct revenue definitions are labelled.
- Dashboard finances include all canonical valid balance types and cash reversals; branch operational KPIs and org financial KPIs are separately labelled/role gated. Main dashboard rejects late responses.
- Audit participates in the business transaction, enforces a strict key/value schema and tenant actor, and database history is append-only. Correct the incompatible caller schema while preserving these protections.
- Operational linked-entity service repeats role/owner/branch checks. Reminders lock/version transitions and enforce active same-tenant assignee plus branch access; notes preserve archive history and reject parent changes.
- Platform public services repeat platform actor checks. Catalog and price changes lock/validate versions, immutable sold identity and snapshot/event history survive later administration. Receipt/snapshot tenant FKs and state constraints remain in force.
- Backend entitlement enforcement reads current terms; recovery APIs remain separately authorized. Sidebar/route controls never replace HTTP/service scoping.
- CSV report output escapes delimiters/quotes and neutralizes formula-leading values; export caps are explicit. Support compose subject/body is encoded and contains contextual identifiers rather than credentials. No actual email was sent.

## O. Prior-stage follow-up

| Prior finding/risk | Stage 10 result |
| --- | --- |
| **Stage 6 C1 branch-scoped financial reporting** | Confirmed unchanged; full module establishes all affected reports: customer-receivables, producer-payables and customer-risk, including their rows/counts/totals/CSV and report-center receivable headline. Their shared FINANCIAL_MOVEMENT_SCOPE accepts direct SALE/GOODS_RECEIPT/CUSTOMER_COLLECTION/PRODUCER_PAYMENT only. Financial reversals reference FINANCIAL_MOVEMENT and settlements reference PRODUCER_SETTLEMENT, so restricted scope drops them. No duplicate count. |
| **Other movement references under C1** | IMPORT_ROW openings and their compensations are also omitted under restricted reference scope; manual OPENING_BALANCE references have no recognized branch source. Organization-wide current-account openings deliberately have no branch, so attribution policy is unresolved. Ordinary statements, org-wide balances and ORG_ADMIN broad report sums include them. |
| **Dashboard and exports versus C1** | Main dashboard canonical sums and effective cash/trend do not use the broken whitelist. Report center *does* call affected receivable summary for eligible restricted roles. Corresponding table totals/CSV share the same defective query rather than one being independently correct. C8 is a separate original-only cash summary root. |
| **Stage 6 C2 missing movement labels** | Remains unchanged in previously reviewed current-account types/labels/filters for settlement and opening/reversal types. Onboarding uses its own import-type labels and does not fix current-account labels. No duplicate severity. New C2 concerns audit actions, a different enum/sink. |
| **Stage 7 settlement report consequence** | Canonical sums/dashboard include PRODUCER_SETTLEMENT and reversal; restricted payable query omits them under S6-C1. Full settlement lifecycle/eligibility was not repeated. |
| **Stage 1 R1 service boundaries** | Additional controller-dependent dashboard/report/audit/import paths support R1; linked operational entities and public platform services mitigate locally with repeated checks. No new reachable HTTP UUID tenant bypass. |
| **Stage 1 R2 active/scope semantics** | Advanced/Profitability consume scope booleans correctly, preserving assigned/empty/org scopes; historical reports need not exclude inactive branches. Opening import validates active branch/product but not company and no master lock guarantees active through commit. Opening/historical active-state policy remains open. |
| **Stage 1 R5 assignment ownership** | New inspected pilot provisioner constructs user/branch in the same new organization before creating UserBranchAccess. No new foreign-branch assignment writer found. V38 composite FKs protect subscription creator/approved references, not assignment ownership; final generic schema coverage remains Stage 11. |
| **Stage 1 subscription UI observations** | Backend current subscription filter still denies protected topbar calendar/notification calls; no operational exemption introduced. Existing missing-entitlement UI visibility/polling mismatch remains, no new root count. |
| **Recurring stale UI identity** | Newly owned ReminderPages and shared NotesSection independently exhibit C5. Previously reviewed customer/sale/receipt/inventory/settlement/e-document pages are context only; their existing findings stay unchanged. New finding counts the shared note root once, not once per parent page. |
| **Stage 4 C1 transfer producer loss** | Report cost ancestry can find source cost but does not restore producer_id used by settlement. No alternative ownership fix introduced by onboarding/report/dashboard. No duplicate transferred-consignment defect. |
| **Stage 9 High Izibiz session-cache C1** | **Unchanged, not implemented or rereviewed.** Only existing submission writer audit Map ranges were consulted for the Stage 10 audit contract. No provider/session/transport internals or real calls were touched. |

## P. Business/product questions

1. Opening adoption semantics explicitly allow signed organization-wide balances and PURCHASE stock without producer ownership. Should company activity be required for adoption into an active branch? Should inactive historical parties be allowed, as current lookup permits? Decide independently of tenant ownership.
2. What unit-cost precision must imported openings retain: 2 decimals as implemented or 4 as schema can store? How should per-allocation rounding in profitability be reconciled with a whole-line cost? No apportionment or legal precision requirement is invented.
3. How should organization-wide opening balances be attributed in assigned-branch reports? Should a MANAGER's operational-summary financial fields remain organization-wide, like the readable current account, or align with assigned-branch reports? Dashboard intentionally restricts org financial cards to ORG_ADMIN; these distinct definitions need labels/policy, not an assumed cross-tenant leak finding.
4. Is deliberate re-upload of an opening file intended to add new balances/stock, or must the operator supply a new/replacement reference? Existing idempotency is same batch+row, not filename/content. Do not silently deduplicate legitimate additional opening entries by amount/name.
5. What batch-history, failed-resume and correction surface is intended for operators? Backend history/resume exists and should be connected as C4; correction commands currently lack desktop clients or opening-record discovery. Cancelling a partially successful FAILED batch preserves its chunks; a future UI must not claim that cancellation erases them.
6. Should corrections to already-used opening balances be restricted, or is exact compensation with follow-up balances sufficient? Stock correction currently takes the conservative untouched-only policy, even if subsequent movements net back to the initial amount.
7. Is report-center nav intentionally limited to ORG_ADMIN/MANAGER while catalog/table/API permit role-specific reports for SALES/RECEIVING/CASHIER? Should report hyperlinks suppress links to current-account/product/treasury pages the viewing role cannot open?
8. Which report aggregate KPIs and calendar/selector overflow controls are required? Producer-purchases lacks some optional summary keys; calendar caps 500 range records and selectors only fetch first pages. These limitations do not prove a financial ledger defect.
9. Should platform "active subscriptions" include subscriptions for inactive organizations? Current platform query counts subscription terms separately from organization availability. No granular plan-feature/billing model exists to certify.
10. Who may enter sensitive free text into notes/correction reasons, and what retention/access limits apply? Audit whitelist controls structure, not content; do not insert provider secrets or raw external payloads as labels/reasons.
11. Support contact data is explicitly placeholder source. What real organization support channel/availability should replace it before release? No actual contact or service validation was performed.

No statutory HKS/e-document/commission assumptions were reopened or certified. Number gaps are not classified as illegal; C10 concerns uniqueness-safe formatting capacity only.

## Q. Minimal corrections

| Priority / root | Narrow recommended change | Preserve |
| --- | --- | --- |
| C1 | Align audited writer fields with typed bounded sink contract; compatibility check of actual writer keys | Secret/payload exclusion, tenant actor, MANDATORY rollback behavior |
| C2 | Complete audit action/entity parity and add unknown presentation fallback | Backend query scope and immutable events |
| C3 / C4 | Recount committed row progress on failure and expose same-batch resume/history | Per-chunk atomicity, source uniqueness, staged row history |
| C5 | Key/reset operational loaded state and dialogs; latest-response/current-entity gate before mutations | Owner/state checks, immutable note parent, unsaved-change intent |
| C6 / C7 | Correct reminder page setter and retain platform order page metadata/navigation | Matching filter resets, selected entity identity |
| C8 | Effective original+reversal or completed-document cash aggregation | Business date and agreed financial scope; do not reopen S6-C1 under a second root |
| C9 | Retain bounded correction reason separately from original reason | Original history and compensation amount; strict metadata contract |
| C10 | New forward migration corrects subscription reference formatter width growth | Sequence/history/unique reference; no V35 editing or resetting |

Risks should be verified before broad authorization/locking/timezone changes. No application correction, new test or migration was implemented. Any additional schema remedy must be a **new** Flyway migration, not an edit to applied V13/V24/V25/V27/V28/V29/V34/V35/V38.

## R. Regression tests to add later

These are proposed assertions, **not tests run or newly implemented**. Existing tests were not used to prove hypotheses.

| Area | Future meaningful cases |
| --- | --- |
| Audit sink/UI, C1/C2 | Actual caller metadata for pending/result/refresh/cancel accepted under approved schema; unsupported credentials/payload rejected. All backend AuditAction values render safely, including VALIDATE/CONFIRM/IMPORT/PROVISION and unknown future action; secret/raw UBL absent in serialized audit. |
| Import lifecycle, C3/C4/R2 | 101+ rows with second-chunk failure: first100 retained, correct header/row/reconciliation counts; same UUID FAILED resume applies only remaining row; double confirm and lost-response retry do not duplicate. Crash after begin/chunk commit requires explicit safe recovery. |
| Import contract/security | Bad UTF-8/header/quoted CSV/oversize/formula text; same-tenant ambiguous branch code, foreign/inactive branch/product, unit mismatch; identity collisions and explicit decisions; normal master service validations/numbers preserved. No arbitrary client org/party scope accepted. |
| Opening balances/corrections | Positive/negative customer/producer signs; zero/magnitude/scale; sum/statement/reconciliation include originals and exact compensation. Repeated correction refused; no deletion; different-source manual opening handling follows approved contract. |
| Opening stock/C9 | Known/unknown/zero cost; quantities and source history; actual FIFO consumption; unused correction exactly offsets and records actor/date/reason; consumed/transferred/adjusted or previously corrected lot refused. Interleave normal stock consumer with correction under common lot lock. |
| Operational identity, C5 | A→B editor/detail/notes with delayed, failed and reversed-order responses; open dialog during route/parent change; no save/complete/cancel/archive targets mismatched identity. Note source cannot be moved by forged update. |
| Paging, C6/C7 | More25 reminders and subscription orders; next/previous and filter reset; select/download older historical order; loading/latest-query policy. |
| Report/summary reconciliation, C8 + existing S6-C1 | Cancelled sale/receipt/collection/payment, settlement+reversal, opening+correction: canonical balances, scoped report totals/rows/CSV and effective cash agree under approved attribution. Product EXISTS avoids multiplication; no-branch/empty assignments/ORG_ADMIN scope. |
| Profitability | Multiple-lot/opening/transfer ancestry, unknown/cycle/depth and incomplete allocations; complete-only profit/margin, charge-vs-line revenue labels, agreed portion rounding. Per-unit quantity groups; filters/count/summary/CSV parity and explicit >10k export limit. |
| Dashboard/R3/R6 | No data, cancelled documents, opening/settlement positions, exact cash compensation and role-null series; branch changes reject late results; fixed Istanbul midnight versus JVM/DB/desktop zones; report-center scoped receivable source. |
| Operational authorization/concurrency | Forged note/reminder/link/assignee UUID, wrong role, removed branch access, self/creator/admin transitions; archived note update and update/archive interleaving; summary/list agreement after assignment loss. |
| Platform catalog/subscription/C10 | Actor gates, expected version conflicts, overlapping/adjacent prices and sold identity immutability; snapshots/history unchanged by edits; IBAN validation/masking, order tenant FKs; sequence counters 999999 and1000000 with distinct references. New migration validated in an isolated later-approved environment. |
| Pending controls/recovery | Delayed save plus typing/navigation, retry after errors, subscription recovery/403 behavior independent of UI role visibility, correct dirty snapshot, no hidden operational lookup failure presented as empty success. |

## S. Exact files intentionally deferred to Stage 11

[DEFERRED_STAGE_11.md](DEFERRED_STAGE_11.md) lists **every exact remaining path** with Stage 0 batch and reason; [deferred-files.csv](deferred-files.csv) is the same set in ledger form. They remain NOT_REVIEWED. No file was consumed merely to reach 100%.

| Actual remaining review_group | Files |
| --- | ---: |
| auxiliary executable / build tooling | 2 |
| backend/(bootstrap)/configuration | 1 |
| backend/support/application | 1 |
| desktop/main/Electron runtime | 1 |
| desktop/preload/Electron runtime | 1 |
| desktop/renderer/styles/style | 1 |
| migration | 4 |
| operations / data tooling | 4 |
| repository configuration / asset | 15 |
| runtime resource | 2 |
| **Total remaining** | **32** |

Deferred migrations are V1, V2, V11 and V18. Generic application configuration/resources, BackendApplication, ApplicationInfoContributor, Electron main/preload/styles, wrapper/build/package/config assets and operations scripts remain for Stage 11. V29 is fully covered here because it is subscription/catalog business integrity. No partial context read of the deferred set is credited as complete.

Changed files: **only `docs/review-stage-10/` documentation and static review-record helpers**. Migrations added: **none**. Architectural decision: no application architecture change; preserve ledger-derived scope, current contracts and immutable applied migrations. Commands executed: read-only `git branch --show-current`, `git rev-parse HEAD`, `git status --short`, `git diff` checks, `rg`/`rg --files`/`type`, static `read_sources.py` text/inventory reads and Stage 10 scope/record formatting/consistency helpers; `apply_patch` wrote only Stage 10 records. These helper assertions validate documentation/ranges/hashes, not application tests.

Unresolved concerns: the six risks and questions above; prior findings remain open, including Stage 9 High C1. Runtime/framework/lock/provider/legal behavior was not exercised. **Stage 10 complete. Stop here and wait for approval before Stage 11.**
