# Business identifier inventory and implementation decisions

Inventory baseline: `1f30fd350027858ccc13c1097c531b763a02bfa7` (V29). Examined domain entities, request/response DTOs, creation/update/import services, migrations, desktop forms/lists/details, reports/CSV, audit and tests before implementation. Read-only aggregate preflight found no rows in the seven existing operational-reference tables in the configured database. No business data was changed by the inspection.

## Classification

| Module / fields | Class | Decision |
| --- | --- | --- |
| Organization `code`, platform provisioning `organizationCode`, login organization code | SEMANTIC | Preserve globally unique tenant/login identity; never renumber. |
| Company name/legal name; company UUID | SEMANTIC / TECHNICAL | Name identifies company to people; no artificial company number. |
| Branch `code` | SEMANTIC | Preserve routing, imports and company-scoped branch identity. |
| Tenant/platform usernames, roles | SEMANTIC | Preserve authentication identities and authorization. |
| Company/party TCKN, VKN, phone, email, address | EXTERNAL | Preserve user-supplied identity/contact information. |
| Customer / producer | AUTO (new `businessNumber`) | Stable human-readable card reference, independent of tax identity/name. |
| Product `code` / imported product code | SEMANTIC | SKU is a catalog/import matching key, not an operational document number. |
| Product categories/varieties/grades, units | SEMANTIC | Lookup names and domain classifications, not sequences. |
| Goods receipt `receiptNumber` | AUTO | Remove manual create/edit requirement. |
| Lot `lotNumber` | AUTO | Replace separate global lot allocator; retain all legacy lot labels. |
| Sale `saleNumber` | AUTO | Remove manual create/edit requirement. |
| Collection / producer payment (new `businessNumber`) | AUTO | Independent receipt/payment reference. |
| Collection/payment existing optional `referenceNumber` | EXTERNAL | Preserve as optional external document/bank reference; not unique by design. |
| Stock adjustment (new `businessNumber`) | AUTO | Human-readable correction/waste/reversal source identifier. |
| Stock transfer `transferNumber` | AUTO | Shared organization sequence across both branches. |
| Treasury transfer `referenceNumber` | AUTO | Internal account-transfer document identifier (unlike optional payment external reference). |
| Treasury account `code` | SEMANTIC | Explicit account mnemonic (TRB-KASA, ZIRAAT-TRY, POS-01); already immutable. |
| Inventory/financial/treasury ledger `referenceType`, `referenceId`, reversal links | TECHNICAL | Retain UUID provenance; present source document reference, not a new ledger-row sequence. |
| Treasury opening balance | TECHNICAL / SEMANTIC | Account code + date + opening movement identifies it; no standalone document-number input. |
| Commercial rule `code`, cloned rule code, charge-code snapshots | SEMANTIC | Preserve business-rule lookup and historical snapshot meaning. |
| Operational note/reminder title/content and linked entity | SEMANTIC / TECHNICAL | Titles/source document already identify them; no useful additional number. |
| Notifications, delivery attempts | TECHNICAL | No business numbering. |
| Import batch UUID, original filename, CSV row number | TECHNICAL / EXTERNAL | File name + source row retain import provenance; no artificial sequence. |
| Imported party | AUTO | Normal party creation assigns number; existing matches retain number. Current CSV contract has no party legacy-code field. |
| Imported product/branch code | SEMANTIC | Preserve existing required matching keys, duplicate/match decisions. |
| Opening inventory / opening financial import record | TECHNICAL | Preserve import row provenance; generated lot reference identifies physical stock. |
| Platform product/package SKU, family, price currency | SEMANTIC | Preserve accepted P5.1 catalog; no package numbering added. |
| Subscription product SKU/name/duration/price snapshots | SEMANTIC / TECHNICAL | Preserve immutable commercial history and organization-based presentation. |
| Subscription/price/event UUIDs, platform/tenant audit UUIDs/entityId, support diagnostics IDs | TECHNICAL | Keep internal UUID traceability; no business sequences. |
| API page `number`, pagination/row indices, Java/TypeScript numeric types, HTTP status/error codes | TECHNICAL | Page position, numeric values and protocol classifications are not record identifiers. |
| Document items, stock allocations, selected-rule joins, user-branch joins, financial accounts/risk profiles | TECHNICAL | Keep UUID relationships; never substitute business numbers as foreign keys. |
| Producer settlement, legal invoice/e-document/HKS/external invoice numbers | NOT IMPLEMENTED / EXTERNAL | No settlement document module exists in this baseline; no new subsystem or legal numbering introduced. |

## Stable prefix mapping

All sequences are **organization-scoped**, never branch-scoped or platform-global. Padding is minimum width six, not a numeric ceiling. Lots use one sequence regardless of receipt, adjustment, transfer or opening-import origin.

| Entity / screen | Type | Prefix | Example | Reason |
| --- | --- | --- | --- | --- |
| Sales | SALE | STS | STS-000001 | Satış |
| Goods receiving | GOODS_RECEIPT | MKB | MKB-000001 | Mal kabul |
| Lots | LOT | LOT | LOT-000001 | Existing recognizable stock-traceability term |
| Customers | CUSTOMER | MUS | MUS-000001 | Müşteri |
| Producers | PRODUCER | URE | URE-000001 | Üretici / müstahsil card |
| Collections | CUSTOMER_COLLECTION | THS | THS-000001 | Tahsilat |
| Producer payments | PRODUCER_PAYMENT | ODM | ODM-000001 | Ödeme |
| Stock adjustments / waste | STOCK_ADJUSTMENT | SDZ | SDZ-000001 | Stok düzeltme |
| Stock transfers | STOCK_TRANSFER | STR | STR-000001 | Stok transferi |
| Treasury transfers | TREASURY_TRANSFER | KTR | KTR-000001 | Kasa / hesap transferi |

## Design

One database-backed numbering subsystem: persistent type/prefix mapping, organization/type counters, atomic PostgreSQL `INSERT ... ON CONFLICT ... DO UPDATE ... RETURNING`, and a shared insert/update trigger. Domain services no longer accept caller-selected operational numbers. Hibernate reads trigger-generated values on insert; UUIDs and transactions remain unchanged. There is no preview/reservation HTTP endpoint, client counter, runtime MAX query, scheduler, or separate per-module allocator.

Committed counters are never decremented or deleted, and cancellation/reversal does not touch them. Allocation is in the document transaction: rolled-back creations have no assigned persistent reference; gaps are allowed and no gapless/legal numbering guarantee is made. Direct controlled legacy inserts preserve supplied identifiers and advance the same counter when parseable. Existing duplicate organization-scoped document references block migration with an actionable error; operators must investigate historical ambiguity rather than silently renumber documents. No ordinary application API permits legacy-number assignment.

## Closure verification

- V30 is preserved. V31 is a forward-only correction recognizing historical receiving lots such as `2026-MAIN-000104`, in addition to `LOT-104` and the former prefixed year/branch formats. It raises counters with `greatest(existing, historical)` without changing any assigned label. It does not renumber records already assigned by V30.
- Ten automatic types use organization-wide uniqueness, including inactive, cancelled and reversed records. Legacy labels that cannot be parsed remain unchanged. Historical organization-scoped duplicates abort/roll back V30; an operator must investigate and explicitly approve any repair before deployment can continue.
- The PostgreSQL integration suite uses disposable schemas for migration, concurrency and immutability tests. Runtime HTTP fixtures roll back. The existing committed P41 race/import fixture teardown removes only verified P41 organizations and temporarily releases its counter guard inside one locked cleanup transaction; application code never has a counter-reset/delete path.
- `BusinessReferenceRepository` deduplicates source UUIDs, includes organization predicates on every union branch, and uses batches of at most 100 IDs. Paged statements take one source-label query; the legacy unpaged endpoint is also bounded per query.
- Jackson and real HTTP tests distinguish the external collection/payment `referenceNumber` from the generated `businessNumber`, reject forged automatic fields on create/update, and verify persistence, searches, statements and CSV exports.
- Desktop AST tests inspect all renderer TSX inputs, explicitly allow number search filters, require every automatic field to be inside its form, preserve the external bank/document input, and check document payloads and printable source labels. These tests use the Babel parser already supplied by the existing React/Vite toolchain; no dependency was added.
- Read-only source review covered sale/receipt create and draft-edit forms; party create/edit/detail/list and current-account screens; collection/payment dialogs; stock adjustment create/detail and movement filters; stock transfer create/edit/list/detail; treasury transfer create/list/detail; treasury statements; reports, print/PDF pages and audit summaries. SKU, login, tax/contact and external-reference forms remain intentionally user-controlled.
- Current imports have no legacy operational-number input. New parties and opening-inventory lots receive the same automatic references as native creation; explicit matching retains the existing UUID and number. Semantic product/branch codes remain matching keys. Controlled database legacy inserts preserve supplied historical labels and advance parseable counters; this is not exposed as an ordinary API.

V1–V29 and P5.1 platform/subscription architecture remain unchanged. Validation totals and the complete changed-file manifest are recorded in the closure report.
