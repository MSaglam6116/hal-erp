# HKS Phase 1 Implementation

## Phase 1 Scope

Phase 1 implements local domain foundations only: branch operating-mode policy, a separate consignment receipt aggregate, immutable inventory acquisition provenance, tenant-owned HKS account and workplace configuration, encrypted credential storage, safe audit vocabulary, and HAL-owned HKS ports. It contains no WSDL binding, SOAP/HTTP adapter, HKS call, remote verification, synchronization, notification submission, regulatory künye accounting, settlement, statutory rüsum calculation, or e-Transformation behavior.

## Repository Findings

- HAL ERP is a Spring Boot modular monolith. Organization, company, and branch are the tenant hierarchy; branch access is enforced by `CurrentUser`/`AccessControlService` and controller authorization.
- `GoodsReceipt` is a mature purchase aggregate. Completion creates physical lots and inventory movements, then exactly one `PRODUCER_PURCHASE` movement for the producer payable. Reversal appends inventory and financial reversals.
- Inventory is ledger based. `Lot` stores physical provenance and sales consume it through `SaleItemLotAllocation`; this remains separate from future HKS regulatory identity.
- Existing purchase, producer-balance, and profitability reports read purchase/financial structures rather than a generic inbound aggregate. A separate consignment aggregate therefore preserves their semantics.
- UUID entities, optimistic/pessimistic concurrency where appropriate, audit allowlisting, idempotent create submission receipts, PostgreSQL constraints, Flyway migrations, and `ddl-auto=validate` are established conventions and were reused.
- No existing reversible secret-storage facility met the HKS credential requirements, so Phase 1 adds a narrow HKS cipher/key-provider boundary without a built-in key.

## Changes Implemented

1. Added `TRADER_ONLY`, `COMMISSION_AGENT_ONLY`, and `MIXED` branch policy with a validated default business mode.
2. Preserved `GoodsReceipt` as purchase-only and added policy validation without changing its accounting model.
3. Added an independent `ConsignmentReceipt`/item aggregate and draft, update, query, completion, and reversal services/APIs.
4. Added immutable `LotAcquisitionType.PURCHASE`/`CONSIGNMENT` provenance and explicit consignment receipt/item links.
5. Added local HKS account and workplace mapping aggregates, organization-scoped repositories/services, safe administration APIs, and audit events.
6. Added AES-256-GCM credential encryption, versioned deployment key lookup, ciphertext-only persistence, and redacted response/request representations.
7. Added HAL-owned reference/query/command port interfaces with no adapter or runtime binding.
8. Added minimal desktop support for operating-mode administration and the operational local consignment workflow.
9. Separated consignment receipt/reversal quantities from purchase receipt/reversal quantities in the inventory operation summary.

## Operating Mode Model

`Branch.operatingModePolicy` is the minimum administrative layer justified by the current repository. `TRADER_ONLY` requires default `TRADER`; `COMMISSION_AGENT_ONLY` requires default `COMMISSION_AGENT`; `MIXED` permits either default. Existing and new branches default to `TRADER_ONLY`/`TRADER`, preserving historical behavior.

`GoodsReceipt` validates `TRADER`; `ConsignmentReceipt` validates `COMMISSION_AGENT` during draft mutation and completion. Reversal is intentionally not blocked by a later policy change: completed transaction identity and the right to safely reverse history cannot be reinterpreted administratively. Aggregate type is the immutable authoritative business fact. `ProducerType` remains `INDIVIDUAL`/`COMPANY` and has no operating-mode meaning.

## GoodsReceipt Compatibility

`GoodsReceipt` remains the purchase aggregate with required purchase cost, commercial charges, purchase subtotal, producer payable, purchase lot/inventory creation, `PRODUCER_PURCHASE`, and existing financial reversal behavior. It was not generalized, subclassed, or made nullable for consignment. Existing endpoints and request/response shapes remain compatible; a shared item validator was extracted only for stable receiving validations.

## ConsignmentReceipt Model

`ConsignmentReceipt` is a separate aggregate with UUID identity, organization/company/branch, producer, immutable receipt number, receipt date, notes, items, and `DRAFT`/`COMPLETED`/`REVERSED` lifecycle metadata. Items carry product, `BigDecimal` quantity and optional physical weights, unit, and notes; they have no unit cost, purchase subtotal, commercial charge, or producer payable field. Creation uses the existing idempotent create-submission mechanism.

## Consignment Completion Semantics

Completion locks and reloads the receipt/branch, validates tenant ownership, access, active organization/company/branch/producer/product data, product units, item integrity, and commission-agent policy. It then creates one physical `Lot` per item with `CONSIGNMENT_RECEIPT` origin and `CONSIGNMENT` acquisition type, appends positive `CONSIGNMENT_RECEIPT` inventory movements, transitions the receipt, and audits safe metadata in one local transaction.

The service has no financial ledger dependency. It creates no `PRODUCER_PURCHASE`, payable, settlement/icmal, statutory rüsum, or HKS operation.

## Consignment Reversal Semantics

Reversal locks the completed receipt and its lots. It rejects reversal when expected lots or original receipt movements are missing, a lot is inactive, any non-receipt movement exists, or ledger remaining quantity differs from received quantity. A successful reversal appends a negative `CONSIGNMENT_RECEIPT_REVERSAL` linked to the original movement, deactivates the physical lots, records actor/time/reason, and audits the transition. It deletes no completed history and creates no financial movement or fake producer-purchase reversal.

## Lot Provenance

`LotAcquisitionType` is an immutable, non-updatable property independent from `LotOriginType`:

- goods receipt, stock adjustment, opening inventory: `PURCHASE`;
- consignment receipt: `CONSIGNMENT`;
- stock transfer: inherits the source lot acquisition type.

The migration backfills all pre-Phase-1 lots to `PURCHASE`, because all existing supported inbound inventory had purchase-compatible semantics. Database origin checks enforce the correct aggregate links and acquisition value. No HKS künye field was added to `Lot`.

## HKS Account Configuration

`HksAccount` is organization-owned and stores a label, optional operator-defined environment profile, `READ_ONLY`/`READ_WRITE` domain mode, enabled flag, local health placeholders, credential/key versions, timestamps, and optimistic version. New accounts are `READ_ONLY`, disabled, and `NOT_CHECKED`. `READ_WRITE` is configuration state only; Phase 1 has no command adapter capable of using it.

Company ownership was not added because the current repository and WSDL evidence do not establish that scope. This follows the Phase 0 decision to avoid unproven duplication.

## Secret Encryption Architecture

The API accepts `UserName`, `Password`, and `ServicePassword` only when configuring or rotating credentials. `HksCredentialVault` encodes the three values into one versioned secret envelope and `AesGcmSecretCipher` encrypts it using AES-256-GCM with a fresh 96-bit nonce, a 128-bit authentication tag, and format-specific authenticated additional data. Byte buffers and temporary key material are cleared where the Java representation permits.

Persistence contains only ciphertext, nonce, format version, key version, credential version, and update time. Responses return configuration booleans and safe versions/timestamps only. They never return plaintext, ciphertext, or nonce. Credential-bearing records override `toString()` with redacted representations. Audit metadata is allowlisted and contains no credential material. The global integrity-error log also omits database row diagnostics because those diagnostics can include encrypted columns.

## Production Key Provider Requirements

`EnvironmentHksKeyProvider` resolves:

- `halerp.hks.encryption.active-key-version` as a positive integer;
- `halerp.hks.encryption.keys.<version>` as a Base64-encoded 32-byte AES key.

Deployment must inject both through its approved external secret mechanism (for example an environment-to-Spring property binding or secret-mounted configuration outside the repository). No value or fallback key is committed. Missing, malformed, or wrong-length configuration fails closed with HTTP 503 for credential operations. Old versions must remain available while any row references them; rotation changes the active version and credentials are resealed through the explicit rotation endpoint. Test keys exist only in test code/dynamic test configuration.

## HKS Workplace Mapping

`HksWorkplaceMapping` explicitly relates organization, HKS account, HAL branch, opaque external workplace type/ID, optional display snapshot, verification status, active state, approving user/time, and timestamps/version. Creation is always inactive/unverified. An authorized organization administrator must explicitly activate it; Phase 1 activation is local approval, not a remote verification claim. External numeric identities are strings, never Java enums or seeded real HKS IDs.

## HKS Port Boundaries

`HksReferenceGateway`, `HksQueryGateway`, and `HksCommandGateway` define HAL-owned future integration seams. They use HAL-owned method contracts and have no Spring implementation, generated provider DTO, SOAP/HTTP client, endpoint configuration, worker, or network bean. The command port cannot execute in Phase 1.

## Tenant Isolation

Every HKS table stores `organization_id`. Repositories query by both resource ID and the current organization, deliberately avoiding global-ID fallback. Services derive the tenant from `CurrentUser`, enforce organization and branch access, and return the same not-found behavior for out-of-tenant identifiers. The database uses `(id, organization_id)` account uniqueness plus a composite account/mapping foreign key, organization-scoped uniqueness/indexes, and triggers that verify branch and approving-user ownership. Consignment rows likewise carry explicit tenant/company/branch ownership and database triggers validate company, branch, producer, products, and actor users.

## Audit

The audit vocabulary adds `CONSIGNMENT_RECEIPT`, `HKS_ACCOUNT`, `HKS_WORKPLACE_MAPPING`, and `CREDENTIAL_ROTATE`. It records operating-policy changes, consignment create/update/complete/reverse, HKS account create/update/credential rotation/mode/enable changes, and workplace create/activate/deactivate. New metadata keys are explicitly allowlisted. Passwords, service passwords, usernames, ciphertext, nonce, keys, raw payloads, and external IDs are not audit metadata.

## Database Migration

`V40__hks_phase_1_domain_foundation.sql` is the next migration after V39. It:

- adds and constrains branch operating-mode/default columns;
- creates `consignment_receipts` and `consignment_receipt_items`, indexes, tenant triggers, lifecycle/quantity/unit checks, and the `EMK` business number type;
- adds immutable lot acquisition provenance and optional consignment source links, backfills historical rows through the `PURCHASE` default, and extends lot/movement checks;
- creates `hks_accounts` with encrypted-envelope columns only, organization-scoped uniqueness/indexes, safe defaults, and envelope-shape checks;
- creates `hks_workplace_mappings` with a composite tenant account FK, duplicate-edge uniqueness, lookup indexes, lifecycle checks, and tenant trigger;
- extends audit database constraints for the new safe vocabulary.

No previous migration was modified. Hibernate remains `ddl-auto=validate`. Migration rehearsal covers a populated V38 schema upgraded through V39/V40, backfill values, empty new tables, validation, and idempotent re-migration, plus clean-schema migrations exercised by the maintained suite.

## API Changes

- `PATCH /api/branches/{id}/operating-mode` for organization administrators.
- `POST/GET /api/branches/{branchId}/consignment-receipts`, search, and tenant-checked detail/update/complete/reverse endpoints using existing receiving roles.
- `POST/GET/PUT /api/hks/accounts`, explicit credential rotation, mode, and enabled endpoints for organization administrators; all responses are redacted.
- `POST/GET /api/hks/workplace-mappings` plus explicit activate/deactivate endpoints for organization administrators.

There are no HKS connection-test, sync, query, submit, or remote verification endpoints.

## UI Changes

The desktop application now exposes the usable local consignment feature: distinct “Satın Alma / Normal Mal Kabul” and “Komisyon / Emanet Mal Kabul” navigation/actions, consignment list/create/edit/detail/complete/reverse screens, and physical quantity/weight entry without cost/payable fields. Inventory lot/movement views and operational summaries display purchase versus consignment provenance separately. Branch administration includes the operating policy/default controls and warns that policy changes do not reinterpret completed transactions.

No HKS account/settings UI was added. The restricted administrator API is sufficient for the Phase 1 configuration foundation, and avoiding an additional desktop credential surface is the minimum safe choice. There are no HKS sync, connection-test, remote query, or submission controls.

## Reporting Impact

Purchase, producer payable/balance, profitability, and Müstahsil purchase report semantics remain unchanged because consignment uses neither `goods_receipts` nor purchase financial movements and has no fabricated purchase cost. The operational inventory summary adds distinct consignment receipt and consignment reversal buckets so physical custody changes are visible without inflating purchase receipt totals. Full custody-stock and commission settlement reporting remains deferred.

## Tests Added

- operating policy combinations/default validation and post-completion interpretation invariants;
- unchanged purchase completion/reversal and purchase acquisition provenance;
- consignment draft/item validation, completion, lot/movement provenance, zero purchase movement, safe reversal, unsafe-consumption rejection, and tenant boundaries;
- migration upgrade/backfill/Flyway validation and a PostgreSQL comparison of purchase versus consignment financial effects;
- AES-GCM round trip/non-deterministic ciphertext, missing/wrong/versioned key behavior, redacted DTOs and `toString()`, `READ_ONLY` default, audit safety, organization-scoped account lookup, workplace activation, and cross-tenant rejection;
- desktop route/menu/type/build coverage and maintained regressions.

## Full Test Results

Final verification was performed from the Phase 1 working tree on 2026-09-21:

- `mvn compile` (backend): PASS; 564 main source files compiled.
- targeted Phase 1/regression command covering operating mode, organization structure, lot provenance, GoodsReceipt update/reversal, consignment, HKS account/workplace/security, API redaction, and inventory summary: PASS; 43 tests, 0 failures, 0 errors, 0 skipped.
- `mvn -Dtest=PreHksRemediationPostgresTests test` (backend): PASS; 12 tests, 0 failures, 0 errors, 0 skipped. The populated V38 rehearsal applied V39/V40, backfilled historical lots to `PURCHASE` and branches to trader defaults, kept new Phase 1 tables empty, validated 41 known migrations in the rehearsal configuration, and confirmed repeat migration count 0.
- `mvn clean test` (backend): PASS; 507 tests, 0 failures, 0 errors, 1 intentional skip; Maven `BUILD SUCCESS`; total time 23:44. This clean run included maintained GoodsReceipt, inventory, sale, financial, producer-balance, report, idempotency, security/tenant, PostgreSQL, clean-schema, upgrade-schema, and Flyway validation coverage.
- `npm run typecheck` (desktop): PASS.
- `npm run build` (desktop): PASS; 3 main-process modules, 1 preload module, and 204 renderer modules built.
- all 14 maintained desktop regression scripts (`test:document-summary`, `test:receipt-weights`, `test:unsaved-changes`, `test:p5`, `test:navigation`, `test:create-menu`, `test:report-catalog`, `test:mailto`, `test:calendar`, `test:validation`, `test:business-numbering`, `test:official-catalog`, `test:tenant-subscription`, and `test:subscription-purchase`): PASS; 104 checks, 0 failures, 0 skips.

An earlier `mvn -q -Dmaven.test.skip=true package` attempt could not resolve a plugin through the configured corporate Nexus host (`artifact-server3.etiya.com`) because of DNS/network resolution. This was an infrastructure dependency-resolution failure, not a compile or test failure; subsequent normal Maven compilation and the complete clean test build succeeded from available dependencies.

## Security Review

PASS. Final searches of the affected production tree and diff found no SOAP implementation, WSDL runtime binding, `BildirimKaydet`, HKS HTTP client, endpoint call, gateway adapter/bean, or executable HKS network path. No `HksKunye`, `HksNotification`, submission outbox, settlement/icmal, or statutory rüsum implementation exists. The sole `outbox` match in HKS production code is a Phase 4 deferral note on the non-executable `HksCommandGateway` port.

Credential review confirmed that API input accepts secrets only for create/rotation, while `HksAccountResponse` exposes configuration booleans, versions, and timestamps only. No response DTO contains username, plaintext, ciphertext, or nonce. Credential-bearing values have redacted `toString()` methods; audit metadata contains only allowlisted non-secret fields; integrity-error logging omits row diagnostics; and tests verify that API/error/log output does not contain supplied credential values.

Persistence contains only the authenticated encrypted envelope (`credential_ciphertext`, `credential_nonce`, format/key/credential versions, and timestamps), never plaintext credential columns. AES-256-GCM uses a fresh 96-bit nonce and authenticated additional data. Production code contains no key value or fallback: it resolves a deployment-owned Base64 32-byte key by explicit version and fails closed when configuration is missing or invalid. HKS repositories and services remain organization-scoped, and database composite constraints/triggers reinforce tenant ownership.

## Backward Compatibility

- Existing `GoodsReceipt` IDs, APIs, costs, charges, lot creation, financial postings, reversal, and reports retain purchase meaning.
- Historical branches are backfilled as trader-only; historical lots are `PURCHASE` and are not reinterpreted.
- Existing inventory and sale allocation remain physical-lot based. Transfer lots inherit provenance; no HKS identity is folded into lots.
- Existing sales, customer collections, producer payments/balances, treasury, commercial rule semantics, subscriptions, and e-document boundaries are unchanged.
- Consignment physical stock is visible to existing lot-based allocation, but no purchase cost is invented. Legal proceeds/settlement treatment remains unavailable until its later designed phase.

## Phase 0 Deviations

NONE. The implementation uses the Phase 0 separate-aggregate, physical/regulatory separation, read-only-first, encrypted credential, tenant isolation, and deferred-integration decisions. The optional company ownership for HKS accounts remains absent because no repository or contract evidence justified it.

## Deferred to Phase 2

WSDL bindings, SOAP clients, real HKS reads, reference/product synchronization and mapping against live IDs, registered-person and reference-künye queries, incoming/outgoing notification queries, `TopluKunye`, `BildirimEtiket`, remote workplace verification, connection health checks, sanitized raw response evidence, and transport-level read-only enforcement around an actual adapter.

## Deferred to Phase 3+

- Phase 3: HKS’den Gelenler, `InboundShipmentDraft`, incoming grouping, physical discrepancy/acceptance workflow, and verified conversion into purchase or consignment receipts.
- Phase 4: `BildirimKaydet`, notification outbox, asynchronous submission worker, retry/unknown-outcome/reconciliation, and HKS reversal coordination.
- Phase 5: `HksKunye`, lot association, separate künye allocation, regulatory quantity reservation/consumption, sale notification, commission settlement/icmal, and statutory rüsum obligation/rule engine.
- Phase 6: production transport hardening, load/concurrency/recovery testing, monitoring, retention, and rollout controls.
- Separate roadmap: e-Fatura, e-Arşiv, e-İrsaliye, and e-Müstahsil Makbuzu/provider integrations.

## Known Risks / Open Questions

- Whether HKS credentials legally/operationally belong at organization or company scope requires official confirmation before live access.
- Official environment/endpoint profiles and account concurrency/session policies remain unknown; `environmentProfile` is local descriptive metadata only.
- External workplace cardinality is unproven. Phase 1 prevents duplicate mapping edges but allows the same external workplace identity on multiple local branches until official behavior is confirmed.
- Consignment stock ownership, sale proceeds, partial/multi-receipt settlement, returns, commission, accounting recognition, and statutory rüsum rules require domain/accounting/legal confirmation before Phase 5.
- Existing sale allocation is physical FIFO and can consume a consignment lot. This is intentional physical inventory behavior, but producer settlement and regulatory künye accounting are not inferred from it in Phase 1.
- Production operations must provision and retain versioned external AES keys before administrators can store or rotate credentials; missing configuration deliberately blocks those operations.
