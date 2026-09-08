# HAL ERP P5.1 — Implementation and acceptance report

Implementation: 7 September 2026; acceptance closure: 8 September 2026. Scope: platform productization, persistent ERP subscription catalog, unified authentication UX and platform administration. No commit or push performed.

## A. Final verdict

PASS — P5.1 implementation and acceptance are complete. The final real-backend built-Electron smoke passed, followed by the requested full backend/frontend validation. The four unrelated fixture-dependent report-test skips are explicitly disclosed in section R; no P5.1 acceptance check remains blocked.

## B. Architecture review

The existing Spring modular monolith, REST boundaries, tenant-scoped ERP modules, UUID identities, BigDecimal commercial values, Flyway and Hibernate `validate` remain intact. No new dependency or infrastructure was introduced.

The platform module owns commercial products and versioned prices. The subscription module owns the organization agreement, commercial snapshots and lifecycle events. Existing platform audit records administrative actors and actions. The existing atomic organization/company/branch/first-administrator/subscription transaction now assigns a catalog product and its effective price.

Product assignment and price writers lock the product row; subscription transitions lock the subscription. Product metadata also requires the optimistic version. Current-price lists use one bulk query, organization lists use grouped counts and bulk subscriptions, and the dashboard uses a bounded summary endpoint. No price-history request per table row or tenant operational access for SUPER_ADMIN was added.

## C. NevAs concepts adapted

Read-only reference review covered NevAs product/product-price entities and services, product family and lifecycle rules, company subscriptions, subscription events and lifecycle policy, order snapshots/first-sale assignment, and the platform billing product table.

Adapted: persistent product identity, explicit lifecycle, effective price periods, immutable commercial terms, first-sale semantics, subscription snapshots, lifecycle events, administrative product/price actions and compact catalog presentation.

Not copied: communication products, SMS/WhatsApp credits, wallets, credit ledgers, reservations, orders/payments, settlement and payment reports. HAL ERP supports only `HAL_ERP_SUBSCRIPTION`; the visible package choices are records created by SUPER_ADMIN, not enums.

No supplied screenshot files were found in the accessible repository/reference assets. Existing pages and NevAs UI source were reviewed; real HAL ERP screenshots are recorded under [screenshots](screenshots).

## D. Database / migrations

- V28 adds `platform_products`, `platform_product_prices`, subscription commercial snapshots/foreign keys, append-only `subscription_events`, effective-price integrity guards and narrowly scoped platform catalog audit support.
- V29 strengthens commercial snapshot NULL checks, compatibility SKU equality, first-sale immutability and referenced-product protection. V28 had already been applied during validation, so the additional protections were added forward-only.
- V1–V27 are unchanged. All migrations are PostgreSQL compatible; no extension installation is required.
- Existing distinct P5.0 plan codes become inactive historical catalog records. Existing subscription start/end/status values remain unchanged, including perpetual records. Unknown historical duration, net amount, VAT and currency remain NULL; no commercial prices are fabricated. A MIGRATED baseline preserves the old agreement.
- Product, price, organization/subscription and event scope foreign keys and useful catalog/effective-price/history indexes are present. Existing audit append-only protection is preserved; event and price history also have database guards.

Rollback risk: these are forward-only migrations. Old P5.0 binaries cannot safely create subscriptions against the new required product/snapshot columns. Roll out backend and desktop together; retain a verified database backup before deployment. Recovery should use a reviewed forward fix or a complete pre-upgrade backup, not dropping the new history tables or editing Flyway checksums.

## E. Product catalog

SUPER_ADMIN can create products, edit descriptions/name/sort order/visibility, explicitly activate/deactivate or archive, and remove only an unused draft. Draft removal is recoverable soft removal, preserving audit and price records. Archived products are read-only. Referenced products are never physically deleted by the application.

SKU is normalized and unique. Duration is 1–120 calendar months for new products. First assignment records `firstSoldAt` once; subsequent assignments do not overwrite it. Sold SKU and duration cannot change. Names and future prices can change without rewriting old subscription snapshots.

Legacy products with unknown duration remain inactive. Define a new commercial package to replace them; the application does not guess their original terms. No decorative or unenforced user/branch/feature limits were added.

## F. Price history

Prices store net amount and VAT separately as BigDecimal, with TRY currency and Turkish business dates. Periods are half-open: `[validFrom, validUntil)`. Today's effective price is resolved server-side.

New later prices close an earlier open period and append a new record. Existing amounts, VAT, currency and start dates cannot be overwritten. Same-start and overlapping periods are rejected by application validation and database protection. Future-dated prices and optional explicit end dates are supported. No backdated price creation or payment processing is implemented.

An ACTIVE product must have an effective price at activation and assignment. A later pricing gap leaves existing subscriptions untouched and blocks new assignment until a valid price exists.

## G. Subscription model

Every subscription references a persistent product and preserves product SKU/name/duration and agreed price/VAT/currency. The selected price record is also referenced. The old `plan_code` remains only as a compatibility SKU snapshot, never as the commercial selection source.

CREATED, EXTENDED, PRODUCT_CHANGED, SUSPENDED, REACTIVATED and CANCELLED events capture lifecycle state, actor and before/after commercial snapshots. Creation is immediately active, so a redundant ACTIVATED event is not emitted. Migrated subscriptions have a MIGRATED baseline.

Explicit product change accepts today's commercial terms but preserves the existing end date. Explicit administrator extension changes the end date without inventing a new charge or silently reactivating a suspended subscription. Cancellation is terminal under the retained P5.0 lifecycle. All transitions remain backend-validated.

Remaining days and ACTIVE / EXPIRING_SOON (30 days) / CRITICAL (7 days) / EXPIRED / SUSPENDED / CANCELLED presentation are derived, not persisted.

## H. Unified login

The existing marketing panel is retained. One form accepts organization code, username and password; no organization/platform selector remains.

`POST /api/auth/login`: nonblank organization code selects only tenant authentication; blank/omitted code selects only platform authentication. Failed tenant authentication never falls back to platform, and failed platform authentication never searches tenant accounts. Responses explicitly contain account type, checked again against `/api/auth/me` by the desktop.

The older platform login API remains for backend compatibility, but the desktop uses only the unified form. Generic credential failures, password hashing and existing JWT validation remain in place. Tokens are not persisted by the desktop.

## I. Platform dashboard

`/api/platform/dashboard` provides real active-organization/active-subscription/expiring/suspended counts, upcoming expirations, recent organizations and recent administrative actions. SUPER_ADMIN lands here. No synthetic analytics were introduced.

## J. Package management UI

Paketler ve Abonelikler has Paketler and Abonelikler tabs. The package table shows order, SKU, name, duration, lifecycle, effective net price plus VAT, first sale and compact actions. Separate product and price-history dialogs support creation/editing and scheduled prices.

## K. Subscription management UI

Organization-centric rows show product snapshots, start/end dates, remaining days and expiration state. Detail/history, extension, package change, suspension, reactivation and cancellation are available where valid. Organization active/passive status is explicitly distinct from subscription status. Catalog choices are loaded dynamically.

## L. Organization provisioning

The frontend wizard has organization/company, first branch, first administrator, subscription and final summary steps. Intermediate steps keep local state only. A backend quote supplies product price/VAT/gross and calendar-month end date; only final submission creates records in one transaction.

The provisioning request accepts product ID and start, not a client-authoritative end or commercial price. Inactive products and missing effective prices are rejected. The explicitly enabled operator pilot workflow also requires an active catalog product for new provisioning; its exact-existing retry remains a no-op.

## M. Organization detail

The read-oriented detail endpoint/view exposes organization identity/status/creation, companies, branches, total users, active administrator count and subscription terms. It links to subscription management without enabling tenant sales/inventory/customer operations.

## N. Platform audit

Append-only semantics are retained. Turkish user-facing copy replaces developer wording. Date, organization, action and platform-username filters, pagination and meaningful empty states are available. Global catalog records are shown as Platform; noncatalog audit records retain required organization scope.

## O. Sidebar / UI fixes

Navigation uses fixed 40 px flex rows with no row growth, a clear active state, Ana Sayfa, a PLATFORM section and bottom keyboard help. No tenant branch selector or operational modules appear for SUPER_ADMIN.

Native modal dialogs constrain body scrolling and keep actions reachable; they restore focus, support Escape and advertise modal state to the existing shortcut provider. Tables scroll within their cards rather than overflowing the page. Existing HAL ERP colors and layout identity remain.

## P. Bootstrap safety

Tenant bootstrap now requires `HALERP_TENANT_BOOTSTRAP_ENABLED=true`; the default is disabled, so stale optional tenant bootstrap fields are a true no-op. Explicitly enabled bootstrap still fails safely for a missing organization and never silently creates one.

Platform bootstrap remains explicitly opt-in. If the intended normalized username already exists, it does not require stale creation fields and does not alter passwords, status or roles. It still refuses creation of another bootstrap administrator when a different platform account already exists. Existing production configuration safety checks were not weakened.

## Q. Security / tenant isolation

Platform controllers and service boundaries require SUPER_ADMIN. Existing JWT realm checks and current-user validation remain unchanged: platform tokens have no organization and cannot become tenant tokens. ORG_ADMIN cannot access catalog/dashboard/platform management endpoints. Tenant business APIs and organization-scoped subscription enforcement remain protected.

No credentials/tokens were committed, logged by the new code or stored in smoke artifacts. Smoke credentials are generated in memory and handed to the hidden Electron process through a one-use loopback connection. No secrets or environment-value files were read.

## R. Test results

| Validation | Result |
| --- | --- |
| `mvn clean test` | BUILD SUCCESS; 312 tests, 307 passed, 5 skipped, 0 failures/errors; 4:58; rerun after the final smoke |
| `npm run typecheck` | PASS (also rerun by the final build) |
| `npm run test:document-summary` | 3/3 PASS |
| `npm run test:p5` | 8/8 PASS |
| `npm run build` | PASS; main, preload and renderer built |
| `git diff --check` | PASS |

The five full-suite skips are the opt-in desktop smoke (run separately) and four pre-existing reporting tests whose assumptions require existing organization/business fixtures: `AdvancedReportPostgresTests`, `AdvancedReportPostgresResultTests`, `ProfitabilityReportPostgresTests`, and `ProfitabilityReportPostgresResultTests`. No financial records were created merely to bypass those assumptions.

All 33 default P5.1 tests passed (6 bootstrap, 8 catalog domain, 13 PostgreSQL catalog/integration, 1 V27-to-V29 migration, 5 unified authentication). Existing P5 platform/security/enforcement, branch-scope, JWT security-version and production-configuration tests also passed.

Added coverage includes catalog creation/duplicate SKU, lifecycle/deletion/archive rules, effective and historical pricing, application/database overlap protection, snapshots, first sale, calendar durations, lifecycle events, provisioning authority, unified realms/no fallback, role authorization, bootstrap no-op and expiration thresholds.

The legacy migration test creates its own disposable schema at V27, inserts STANDARD/PRO/ENTERPRISE/custom historical agreements, migrates forward and checks preservation. It removes only its own validated disposable schema afterward.

The existing operational notification test fixture was made self-contained after the first full run revealed that it assumed an organization already existed in the configured database. Only that test fixture changed; notification production behavior was not modified.

## S. Real-backend smoke

The final built-UI smoke passed with `P51_UI_SMOKE_PASS`, one test and zero failures/errors (2:16 command duration). It includes the final tenant-dashboard network-settling assertion, not just successful navigation before requests finish.

Harness: `P51DesktopSmokeTests` plus `desktop/tests/p51-ui-smoke.cjs`, explicitly enabled with `-Dhalerp.p51.ui-smoke=true`. It starts real Spring HTTP on a random loopback port, migrates a generated isolated PostgreSQL schema, serves the built Electron renderer and makes real API calls. No API mocks or operational/financial tenant transactions are used.

| Requested smoke check | Evidence |
| --- | --- |
| 1. Unified SUPER_ADMIN login | Single login form; response account type PLATFORM |
| 2. Platform dashboard | Empty and populated real summaries rendered |
| 3. Create package | HAL-YILLIK created through the application |
| 4. Define price | TRY 21,600 net and 20% VAT persisted |
| 5. Edit package metadata | Name changed through the product editor |
| 6. Preserve price history | Future TRY 24,000 price added; two price records retained; current agreement still uses 21,600 |
| 7. Provision with dynamic product | Wizard selects the newly created product UUID; final HTTP request provisions atomically |
| 8. First ORG_ADMIN | Detail reports one user/one active administrator; tenant authentication succeeds |
| 9. Subscription snapshot | Product identity/name and agreed 21,600 + 20% remain after later catalog name change |
| 10. Calculated dates | Twelve-month product produces the verified one-year term |
| 11. First sale | firstSoldAt becomes populated and remains unchanged after later metadata edits |
| 12. Organization appears | Created organization appears in the real organization list/detail/dashboard |
| 13. Subscription appears | Organization-centric subscription row displays the selected package and dates |
| 14. Suspend/reactivate | Both UI actions persist the expected backend status |
| 15. Audit/history | CREATED/SUSPENDED/REACTIVATED lifecycle events and platform audit visible |
| 16. Same-screen tenant login | Organization code + first administrator enters the tenant app |
| 17. Catalog authorization | ORG_ADMIN token receives HTTP 403; platform credentials with a tenant code receive 401, without fallback |
| 18. Sidebar dimensions | Every rendered navigation row is 36–44 px (CSS target 40 px) |
| 19. Layout | Login, dashboard, package/price dialogs, wizard steps, detail, subscriptions, history and audit fit 1366x768; extra 900x700 dialog bounds check passes |
| 20. Error check | No unexpected HTTP 5xx or renderer errors during the flow |

Additional assertions verify modal focus, Escape close/focus restoration, F1 isolation while a modal is open, and independent-HTTP rollback when provisioning is attempted with an inactive product.

Temporary database schemas are regex-validated and dropped after the run; no demo business records are retained. The disposable Electron profile and stale failed-attempt screenshot are removed after validation. These disposable artifacts are not backed up and can be regenerated by the smoke; the 12 successful screenshots remain for review.

## T. Files changed

See [FILES_CHANGED.md](FILES_CHANGED.md) for the final complete manifest, including new files and screenshot artifacts.

## U. Git status

Work started clean on `develop` and remains on `develop...origin/develop`. Final manifest: 48 modified existing files and 48 new files (including two report files and 12 screenshots), 96 total. No staged changes, deleted tracked files, commits or pushes.

`git diff --stat` reports 48 tracked files, 711 insertions and 194 deletions; as usual, untracked additions are not included in that command's totals. The complete manifest includes them. `git diff --check` passes. The tracked migration diff is empty, confirming V1–V27 were not edited.

## V. Remaining concerns

- Existing subscriptions have no recoverable historical prices/durations in P5.0 data; these deliberately remain unknown.
- Installations must create and activate genuine commercial packages before new organization provisioning. No default packages or fictional prices are seeded.
- Catalog and organization tables retain the existing bulk-list approach; no request-per-row behavior was introduced. Server-side pagination can be a later scale-driven improvement.
- Extensions are administrative term adjustments, not billing/renewal orders; package changes do not implicitly extend the current term.
- No cloud deployment, installer/update, HKS, e-document, payment or communication work was performed.
- Four pre-existing reporting integration tests remain fixture-dependent and skipped in this environment; these are unrelated to P5.1. Existing Node module-type and Mockito dynamic-agent warnings are non-failing.

## W. P5.1 final gate

PASS — persistent dynamic packages, immutable historical price terms, preserved subscription snapshots/events, unified no-fallback authentication, SUPER_ADMIN separation, compact sidebar, safe opt-in bootstrap, backend/frontend validation and real-backend smoke all satisfy the P5.1 gate. V1–V27 remain unchanged; V28/V29 are the only new migrations. No SMS, WhatsApp, payment, HKS, e-document or unrelated feature was added. Disposable smoke data/schema/profile and failed screenshots were removed; only intentional evidence remains. No commit or push was performed.

## Commands executed

Read-only inspection used `rg`, `rg --files`, `type`, Git status/diffs and local image review, including the adjacent NevAs reference. Local edits used `apply_patch` only. PowerShell was blocked by machine policy, so commands used the available Windows command shell.

Implementation/validation commands:

```text
backend: mvn compile
backend: mvn clean test
backend: mvn -Dtest=P51*Tests,OperationalNotificationPostgresTests test
backend: mvn -Dtest=P51CatalogPostgresTests,P51MigrationPostgresTests test
backend: mvn -Dtest=P51DesktopSmokeTests -Dhalerp.p51.ui-smoke=true test
desktop: npm run typecheck
desktop: npm run test:document-summary
desktop: npm run test:p5
desktop: npm run build
repository: git diff --check
repository: git status --short --branch
repository: git diff --stat
repository: git diff --name-only -- backend/src/main/resources/db/migration
repository: node .tmp-p51-cleanup.cjs (validated disposable paths only; helper removed afterward)
```

Initial validation failures were corrected and rerun, not waived: the notification fixture's dependency on existing data, normalization in the test platform actor, and Windows-specific hidden Electron harness transport/rendering/timing. The isolated smoke explicitly qualifies the Hibernate schema, controls its disposable JWT lifetime, and uses test-only transaction-local search_path so pooled connections cannot lose the disposable schema during native SQL or trigger execution. Production migrations, authentication and token validation were not changed to accommodate this harness correction.
