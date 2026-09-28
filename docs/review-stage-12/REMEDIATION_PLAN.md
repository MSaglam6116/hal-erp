# Dependency-aware remediation plan

**Proposed only.** Stage12 authorizes no implementation, configuration enablement, database access or test execution. This plan has **7 waves and 47 small implementation batches**, assigning each of the69 confirmed roots exactly once. Risk validation and policy approval are additional release prerequisites, not secretly promoted confirmed defects. Expected implementation risk is separate from the preserved original finding severity.

## Waves and release gates

| Wave | Batches / exact original finding IDs | Purpose / dependency |
| --- | --- | --- |
| W0 prerequisites and safe recovery | B01: S10-C1. B02: S11-C1, S11-C2. | Correct audit caller/sink contract with provider writes still off; secure restore input/version semantics before relying on recovery for data changes. Prepare historical detection and unresolved policy decisions without live writes. |
| W1 authentication/provider isolation | B03: S9-C1. B04: Stage1 C1. | Isolate backend sessions before any multi-tenant provider validation/enablement; prevent desktop prior-session callbacks. Audit persistence is a provider workflow test prerequisite, not justification to defer High security code design. |
| W2 stock/financial/business integrity | B05: S5-C4. B06: S7-C1. B07: S4-C1. B08: S4-C2. B09: S3-C1. B10: S10-C3, S10-C4. | Current claim eligibility and usable review compensation precede exposing repaired transfers to settlement. Java/schema/data rollout is coordinated. Fix source restoration and DRAFT-only lifecycle. Pair import progress with safe same-batch resume. |
| W3 external lifecycle, identity and evidence | B11: S9-C2. B12: S9-C3. B13: S9-C5. B14: S9-C4, S9-C7. B15: S5-C3. B16: S8-C1. B17: S8-C2. B18: S8-C3. B19: S8-C4. B20: S8-C5. | Explicit local reservations/number transaction, validated external document identity and protocol results before safe cancellation. HKS source gating, frozen incoming proof and correct location/product/provenance before retry/dispatch. No automatic provider enablement. |
| W4 wrong-document UI integrity | B21: Stage2 C1. B22: S3-C2, S3-C4, S3-C5. B23: S4-C3, S4-C4, S4-C5. B24: S5-C1, S5-C2, S5-C5. B25: S6-C3. B26: S6-C4, S6-C5. B27: S7-C2. B28: S8-C6. B29: S10-C5. | Make displayed loaded identity and mutation identity identical. Context and dialog guards cover failed/new-route loads as well as late responses. Operators must not use corrected financial/regulatory recovery through a known wrong-target UI. These UI batches can be developed earlier in parallel if contracts are stable. |
| W5 reporting, audit and recovery usability | B30: S6-C1. B31: S10-C8. B32: S6-C2, S6-C6, S6-C7. B33: S10-C2. B34: S7-C3, S7-C4. B35: S10-C9. B36: S10-C10. B37: S3-C3, S10-C6, S10-C7. B38: S8-C7, S8-C8. B39: S6-C8. | Reconcile scoped reports versus canonical all-type ledger, effective cash and complete exports; make audit/actions/recovery discoverable. Subscription formatter is schema work in its own batch. No amount repair for report-only defects. |
| W6 remaining Low hardening/contract feedback | B40: Stage1 C2, C5. B41: Stage1 C3. B42: Stage1 C4. B43: Stage2 C2, C3, C5. B44: Stage2 C4, C6, C7. B45: S4-C6. B46: S7-C5, S7-C6. B47: S9-C6. | Effective branch/password feedback, missing security audit, bounded login failures, normalized forms, commercial feedback, scope drill-down and type/role/precision presentation. Backend enforcement remains authoritative. |

Waves express release dependencies, not a requirement that all independent Low work wait for every provider change. High-risk financial/schema/provider batches are separate from display-only batches. B02's tooling risk is high because its later execution is intentionally destructive, although S11-C1's recorded defect severity remains Medium.

```mermaid
flowchart TD
  B01["B01 audit metadata; writes off"] --> B03["B03 scoped Izibiz sessions"]
  B01 --> B11["B11 sale reservation and number transaction"]
  B03 --> B11
  B03 --> B13["B13 SOAP evidence validation"]
  B11 --> B12["B12 external legal identity binding"]
  B01 --> B14["B14 archive cancel preflight and width"]
  B03 --> B14
  B12 --> B14
  B13 --> B14
  B02["B02 safe restore contract"] --> DATA["Authorized historical reconciliation"]
  B05["B05 current settlement claims"] --> B07["B07 transfer producer/schema rollout"]
  B06["B06 review reversal constraint"] --> B07
  B07 --> DATA
  UI["W4 verified UI identity"] --> DATA
  B15["B15 current HKS sale state"] --> B16["B16 eligible queue ordering"]
  B18["B18 verified location evidence"] --> B20["B20 assessment provenance"]
  B19["B19 physical product binding"] --> B20
  B14 --> FIXTURE["Authorized fixture/concurrency validation"]
  B16 --> FIXTURE
  B20 --> FIXTURE
  POLICY["Approved legal/provider and uncertainty policies"] --> ENABLE["Separately approved provider enablement"]
  FIXTURE --> ENABLE
```

## Dependencies and masked defects

1. S10-C1 can stop pending creation before fiscal send, but routing authentication/lookup precedes it and existing cancellation can write before outcome audit. Correcting audit must not be combined with turning transport on. S9-C1 remains High even while some workflows are blocked.
2. B11 must settle S9-R1 number transaction ownership, all-active history checking and the agreed active-sale schema guard. Fixing only duplicate latest lookup or only adding an index is insufficient. S9-R2 unknown-outcome recovery and S9-Q6 reissue policy must be resolved/accepted before live fiscal writes.
3. B14 needs actual identity retained by B12 and trustworthy response evidence from B13. Align reason width **before** send. Provider cancel and local sale cancel remain distinct operations.
4. B05 must use a consistent lock/reservation protocol for sale cancellation versus claim creation/confirmation. Current order is sale → settlement headers; sort multi-header locks and avoid introducing the reverse order. B06 makes review compensation usable before historical stale payable recovery.
5. B07's data exposure depends on B05/B06: recovered destination producer can make previously excluded sales newly eligible. Restore safety and operator UI guards precede real historical work. The compatible migration alone must not permit old writers to keep generating invalid transferred consignment history.
6. B18/B19 correct the evidence on which B20 compares snapshots. Successful official assessments remain immutable; changed unsent inputs require controlled rejection or an approved supersession contract. Queue unblocking B16 must preserve disabled sale behavior, not enable sale writes to make the queue drain.
7. B10 exposes committed chunks and same-batch recovery together. S10-R2 crash recovery requires proof of no live worker; do not add a general reset that reimports committed rows.
8. B30 and B31 address independent report roots. Canonical ledger queries should be used for reconciliation until both reports are corrected. Branch opening attribution is a business decision, not a reason to continue omitting reversal/settlement sources.

## Prerequisites to decide before implementation

| Contract / risk | Batches affected | Decision needed |
| --- | --- | --- |
| Active sale-document states, retry identity, cancellation/unknown outcome | B11–B14 | Which history blocks new issue, reserved request replay and cancellation coordination; never equate timeout with not sent. |
| External UBL binding and authoritative returned fields | B12–B14 | Validate external input identity and agreed sale association without inventing a tax generator; exact provider wrapper/identity fixtures. |
| Longer archive cancellation explanation | B14 | Choose pre-send300 bound or forward wider/separate evidence storage. |
| Claim confirmation operator approval and lock ordering | B05/B06/B27/B34 | Reject stale claim/revision or recalculate with explicit visible approval; no payable from cancelled sale. |
| Consignment ancestry and destination mode | B07 | Proven owner recovery, unresolved ancestry bucket, permitted commission-capable destination and historical settlement exposure. |
| HKS statutory basis/location/unit/supersession | B18–B20 | Correct code evidence independently of legal rates; do not certify seeded percentages or infer unit conversion from names. |
| R1 trusted service boundaries, R2 historic activity | Applicable service batches | Preserve guarded HTTP paths; add scoped request checks or isolate trusted internal operations, not blanket tenant checks on platform provisioning. |
| Opening/correction explanation, adoption and branch attribution | B10/B30/B35 | Same-batch resume, intentional new adoption and audit-only versus immutable column storage. |

## Practical batch index

The generated index below gives finding IDs, prerequisites, migration choice and implementation risk. [BATCH_DETAILS.md](BATCH_DETAILS.md) contains **exact existing paths from the reports and per-batch regression scenarios**. [remediation-batches.csv](remediation-batches.csv) contains the same fields for scheduling. No unreviewed implementation is inferred from folder scans.

<!-- GENERATED_BATCH_INDEX -->

| Batch | Wave | Finding IDs | Migration | Implementation risk | Prerequisites | Scope / details |
| --- | --- | --- | --- | --- | --- | --- |
| B01 | 0 | S10-C1 | No | Medium | none | [Audit e-document contract](BATCH_DETAILS.md#b01--w0-audit-e-document-contract) |
| B02 | 0 | S11-C1;S11-C2 | No | High | none | [Restore safety and version contract](BATCH_DETAILS.md#b02--w0-restore-safety-and-version-contract) |
| B03 | 1 | S9-C1 | No | High | B01 | [Provider session isolation](BATCH_DETAILS.md#b03--w1-provider-session-isolation) |
| B04 | 1 | 1:C1 | No | Medium | none | [Desktop authentication generation](BATCH_DETAILS.md#b04--w1-desktop-authentication-generation) |
| B05 | 2 | S5-C4 | No | High | none | [Settlement claim eligibility](BATCH_DETAILS.md#b05--w2-settlement-claim-eligibility) |
| B06 | 2 | S7-C1 | Yes | High | none | [Settlement review compensation schema](BATCH_DETAILS.md#b06--w2-settlement-review-compensation-schema) |
| B07 | 2 | S4-C1 | Yes | High | B05;B06 | [Transfer consignment ownership](BATCH_DETAILS.md#b07--w2-transfer-consignment-ownership) |
| B08 | 2 | S4-C2 | No | Medium | none | [Adjustment consignment restoration](BATCH_DETAILS.md#b08--w2-adjustment-consignment-restoration) |
| B09 | 2 | S3-C1 | No | Medium | none | [Receipt cancellation state](BATCH_DETAILS.md#b09--w2-receipt-cancellation-state) |
| B10 | 2 | S10-C3;S10-C4 | No | Medium | none | [Import partial-progress recovery](BATCH_DETAILS.md#b10--w2-import-partial-progress-recovery) |
| B11 | 3 | S9-C2 | Conditional | High | B01;B03 | [E-document sale reservation](BATCH_DETAILS.md#b11--w3-e-document-sale-reservation) |
| B12 | 3 | S9-C3 | No required | High | B11 | [External UBL identity binding](BATCH_DETAILS.md#b12--w3-external-ubl-identity-binding) |
| B13 | 3 | S9-C5 | No | High | B03 | [Izibiz SOAP response contract](BATCH_DETAILS.md#b13--w3-izibiz-soap-response-contract) |
| B14 | 3 | S9-C4;S9-C7 | Conditional | High | B01;B03;B12;B13 | [Archive cancellation preflight](BATCH_DETAILS.md#b14--w3-archive-cancellation-preflight) |
| B15 | 3 | S5-C3 | No | High | none | [HKS current sale eligibility](BATCH_DETAILS.md#b15--w3-hks-current-sale-eligibility) |
| B16 | 3 | S8-C1 | No | Medium | B15 | [HKS worker source gating](BATCH_DETAILS.md#b16--w3-hks-worker-source-gating) |
| B17 | 3 | S8-C2 | No | Medium | none | [Incoming terminal evidence](BATCH_DETAILS.md#b17--w3-incoming-terminal-evidence) |
| B18 | 3 | S8-C3 | Conditional | High | none | [HKS rüsum location evidence](BATCH_DETAILS.md#b18--w3-hks-rüsum-location-evidence) |
| B19 | 3 | S8-C4 | No | High | none | [HKS physical product identity](BATCH_DETAILS.md#b19--w3-hks-physical-product-identity) |
| B20 | 3 | S8-C5 | Conditional | High | B18;B19 | [Rüsum snapshot provenance](BATCH_DETAILS.md#b20--w3-rüsum-snapshot-provenance) |
| B21 | 4 | 2:C1 | No | Medium | none | [Commercial detail identity](BATCH_DETAILS.md#b21--w4-commercial-detail-identity) |
| B22 | 4 | S3-C2;S3-C4;S3-C5 | No | Medium | none | [Consignment form identity/pending/unit](BATCH_DETAILS.md#b22--w4-consignment-form-identitypendingunit) |
| B23 | 4 | S4-C3;S4-C4;S4-C5 | No | Medium | none | [Inventory document identity/pending](BATCH_DETAILS.md#b23--w4-inventory-document-identitypending) |
| B24 | 4 | S5-C1;S5-C2;S5-C5 | No | Medium | none | [Sale and embedded document identity](BATCH_DETAILS.md#b24--w4-sale-and-embedded-document-identity) |
| B25 | 4 | S6-C3 | No | Medium | none | [Current-account party identity](BATCH_DETAILS.md#b25--w4-current-account-party-identity) |
| B26 | 4 | S6-C4;S6-C5 | No | Medium | none | [Treasury detail identity/refresh](BATCH_DETAILS.md#b26--w4-treasury-detail-identityrefresh) |
| B27 | 4 | S7-C2 | No | Medium | B05 | [Settlement UI context](BATCH_DETAILS.md#b27--w4-settlement-ui-context) |
| B28 | 4 | S8-C6 | No | Medium | B17 | [Incoming HKS UI identity](BATCH_DETAILS.md#b28--w4-incoming-hks-ui-identity) |
| B29 | 4 | S10-C5 | No | Medium | none | [Reminder/shared note identity](BATCH_DETAILS.md#b29--w4-remindershared-note-identity) |
| B30 | 5 | S6-C1 | No | Medium | none | [Branch financial report attribution](BATCH_DETAILS.md#b30--w5-branch-financial-report-attribution) |
| B31 | 5 | S10-C8 | No | Medium | none | [Effective operational cash](BATCH_DETAILS.md#b31--w5-effective-operational-cash) |
| B32 | 5 | S6-C2;S6-C6;S6-C7 | No | Medium | none | [Financial statement contracts](BATCH_DETAILS.md#b32--w5-financial-statement-contracts) |
| B33 | 5 | S10-C2 | No | Low | none | [Audit frontend action coverage](BATCH_DETAILS.md#b33--w5-audit-frontend-action-coverage) |
| B34 | 5 | S7-C3;S7-C4 | No | Medium | B01 | [Settlement validation/audit](BATCH_DETAILS.md#b34--w5-settlement-validationaudit) |
| B35 | 5 | S10-C9 | Conditional | Low | B01 | [Opening correction explanation](BATCH_DETAILS.md#b35--w5-opening-correction-explanation) |
| B36 | 5 | S10-C10 | Yes | Medium | none | [Subscription formatter](BATCH_DETAILS.md#b36--w5-subscription-formatter) |
| B37 | 5 | S3-C3;S10-C6;S10-C7 | No | Low | none | [Business/admin pagination](BATCH_DETAILS.md#b37--w5-businessadmin-pagination) |
| B38 | 5 | S8-C7;S8-C8 | No | Low | none | [HKS read/proof UI ordering](BATCH_DETAILS.md#b38--w5-hks-readproof-ui-ordering) |
| B39 | 5 | S6-C8 | No | Low | none | [Transfer selector error recovery](BATCH_DETAILS.md#b39--w5-transfer-selector-error-recovery) |
| B40 | 6 | 1:C2;1:C5 | No | Low | none | [User access/password presentation](BATCH_DETAILS.md#b40--w6-user-accesspassword-presentation) |
| B41 | 6 | 1:C3 | No | Low | B01 | [Missing security audit](BATCH_DETAILS.md#b41--w6-missing-security-audit) |
| B42 | 6 | 1:C4 | No | Medium | none | [Bounded login limiter](BATCH_DETAILS.md#b42--w6-bounded-login-limiter) |
| B43 | 6 | 2:C2;2:C3;2:C5 | No | Low | none | [Party/risk form normalization](BATCH_DETAILS.md#b43--w6-partyrisk-form-normalization) |
| B44 | 6 | 2:C4;2:C6;2:C7 | No | Low | none | [Commercial UX/preview contract](BATCH_DETAILS.md#b44--w6-commercial-uxpreview-contract) |
| B45 | 6 | S4-C6 | No | Low | none | [Scoped inventory drill-down](BATCH_DETAILS.md#b45--w6-scoped-inventory-drill-down) |
| B46 | 6 | S7-C5;S7-C6 | No | Low | none | [Settlement UI roles/price](BATCH_DETAILS.md#b46--w6-settlement-ui-rolesprice) |
| B47 | 6 | S9-C6 | No | Low | none | [E-document admin history](BATCH_DETAILS.md#b47--w6-e-document-admin-history) |

<!-- END_GENERATED_BATCH_INDEX -->

## Protections every change must preserve

- Backend role/tenant/branch authorization independently of navigation visibility; trusted platform/internal operations must retain their intended scope.
- Lifecycle/header/lot/customer/account pessimistic locks, deterministic FIFO and deterministic multi-account lock ordering. A UI revision fix does not replace database contention protection.
- BigDecimal quantities/money, established quantity/price/line rounding, exact original financial/stock compensations and actual consumed lot provenance.
- Append-only operational and financial history, source/original-reversal uniqueness, same-batch import source identity and active settlement claim uniqueness.
- One local transaction for stock/financial/status/audit; collection/payment party and treasury movements commit or roll back together. Keep MANDATORY audit, correct its approved metadata contract rather than swallowing failures.
- Default-off HKS transport/dispatch/scheduler/sale gates and Izibiz transport. Approval/account/final worker gates stay layered. No provider call inside stock/financial critical transactions.
- Required deployment keys, authenticated random-nonce secret encryption, no fallback encryption secrets, secret-free DTO/audit/logs and bounded sanitized errors.
- Electron context isolation, sandbox, webSecurity, denied popups and narrow frozen native APIs/user dialogs; risk verification must not expose generic Node/filesystem/command capabilities.
- Flyway validate/clean-disabled and Hibernate validate; immutable applied SQL; no destructive schema-generation shortcut.
- Historical activity/reversal rules and deliberate opening semantics unless the owner explicitly changes them. Snapshot values must not be recomputed from new master/commercial terms on reversal.

These protections come from the stage protection sections; they are preservation constraints, not claims of executed runtime validation. The [regression plan](REGRESSION_TEST_PLAN.md) requires failure injection and concurrency to validate them after authorized changes.
