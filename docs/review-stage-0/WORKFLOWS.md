# Major user-facing workflows

These are source-wired paths for later end-to-end review, not claims of successful execution or complete business behavior. Routes below are relative to `/app` except `/login`. Exact endpoint/controller and client associations are in ENDPOINTS.md.

| Workflow | Pages and continuation | Backend modules | Later review boundary |
| --- | --- | --- | --- |
| Tenant access | /login → AppShell company/branch selection → dashboard | auth, shared/security, organization, user, subscription | Session, branch access, roles and subscription gates |
| Platform provisioning | platform/organizations → new → detail → subscriptions | platform, organization, user, subscription, audit | Tenant creation, users, package/pricing and subscription history |
| Subscription purchase | subscription → order/payment report/receipt → platform/subscription-orders → decision | subscription, platform, audit | Tenant order, approval/rejection and entitlement |
| User administration | users → new/detail → access/profile; profile/security | user, auth, shared/security, audit | Roles, branch access, activation, password reset/change |
| Master data | definitions/customers/producers/products → create/detail/edit; embedded official catalog | customer, producer, product, businessnumber, audit | Party risk/status, product selection, images and official variants |
| Organization and commercial setup | definitions/companies/branches; commercial-rules → create/detail/clone | organization, commercial, audit | Branch operating mode, rules, preview, overlaps and activation |
| Trader receiving | receiving → new/edit → detail → inventory/product/lot → producer account | receiving, inventory, commercial, financial, businessnumber, audit | Draft/completion, lots, payable and reversal |
| Consignment and settlement | receiving/consignments → draft/detail → inventory → sales → producer settlements | consignment, inventory, sale, settlement, commercial, financial, hks | Ownership, eligible sales, deductions, settlement confirmation/reversal |
| Sale and documents | sales → new/edit → detail → inventory/customer account; embedded e-invoice section | sale, inventory, customer, commercial, financial, hks, einvoice, audit | Completion/cancellation and cross-module side effects |
| Stock adjustment | inventory/movements → adjustments/new → adjustment detail → lot | inventory, audit | Ledger entries and reversal |
| Branch stock transfer | inventory/transfers → new/edit → detail → source/destination inventory | inventory, organization, audit | Draft, completion, cancellation and reversal |
| Collection/payment | customer/producer account detail → transaction dialog → treasury → reports | financial, treasury, customer, producer, audit | Collection/payment, cancellation, statement and balance linkage |
| Treasury | treasury → new → account detail/opening/statement; transfers → new/detail | treasury, financial, audit | Opening balances, paired transfer and reversal |
| HKS read administration | definitions/hks → account/credentials → connection/reference/query controls | hks | Read-only setup and provider boundaries |
| HKS incoming goods | receiving/hks-incoming → observations/import → inbound draft → resolution/verification → receipt | hks, receiving, consignment, inventory | Remote enrichment and conversion |
| HKS outgoing operations | sale operations → definitions/hks-notifications → attempts/approval/reconciliation/retry | sale, hks, audit | Durable pipeline/source linkage; API-only surfaces listed in candidates |
| E-invoice/e-archive | definitions/einvoice → account/submission/status/invoice/cancel; sales detail → SaleEInvoiceSection | einvoice, sale, customer, organization, audit | Izibiz account/submission and sale routing/issuance; V52/V53 |
| Operational follow-up | party notes → reminders/new/detail/edit → calendar/topbar → notifications | operational, customer, producer, user | Entity association, assignment, status and navigation |
| Reporting | dashboard → reports → variants → source sale/receipt/party/product/treasury | dashboard, report, inventory, financial, sale, receiving, treasury | Visibility, totals, drill-down, CSV/PDF export |
| Audit investigation | audit or platform/audit → filters/context | audit, platform, shared/security | Tenant and platform audit boundaries |
| Pilot import | admin/onboarding → template/upload → rows/decisions → confirm/cancel → reconciliation | onboarding, customer, producer, product, inventory, financial | Opening data lifecycle; correction endpoints separately inventoried |
| Support and desktop lifecycle | support/faq; export controls; unsaved-change dialogs; main/preload | support; desktop main/preload/shared | Diagnostics, mail composition, PDF/CSV and close/navigation guards |

The product brief also names e-Producer Receipt and e-Dispatch. No separately named production module/page/controller for those features was found in this declaration/route inventory. Intended scope remains a later verification question, not a defect finding.

Desktop IPC channels: `app:version`, `app:runtime-config`, `support:export`, `support:compose-mail`, `document:save-pdf`, `document:save-csv`, and `unsaved-changes:set`. They are defined in main/preload source and excluded from backend HTTP counts.

Backup, restore and support-collection scripts are included as delivery tooling. They were not executed.
