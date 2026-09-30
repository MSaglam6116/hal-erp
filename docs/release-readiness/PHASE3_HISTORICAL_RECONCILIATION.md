# Phase 3 — Historical Reconciliation Detection

## Status

**PREPARED / LIVE DATA NOT SCANNED**

This phase inventories and classifies historical-reconciliation candidates. It does not authorize a write, backfill, provider lookup, historical audit fabrication, or repair. The SQL pack must be run later only with a database role that cannot write and under separate operator authorization.

## Baseline

| Stage 12 classification | Count | Live count |
|---|---:|---|
| `DEFINITE_IF_AFFECTED_ROWS_EXIST` | 7 | `LIVE_DATA_NOT_SCANNED` |
| `POTENTIAL` | 21 | `LIVE_DATA_NOT_SCANNED` |
| Total candidates | 28 | `LIVE_DATA_NOT_SCANNED` |

All 28 records below come from the current `final-findings.csv` historical-reconciliation classification. Their remediations are source-level `CLOSED`; that status does not imply historical rows were inspected.

## Complete candidate inventory

The query-section identifier is the `Finding:` header in `scripts/reconciliation/HistoricalReconciliationDetection.sql`. `PROPOSE_ONLY_AFTER_OPERATOR_APPROVAL` means a later process may formulate a proposal from deterministic evidence; it never authorizes a write.

| Finding | Severity | Remediation | Stage 12 classification | Phase 3 category | Query section | Affected tables/entities | Why historical rows might be affected | Authoritative evidence | Safe / proven bucket | Ambiguous / unknown bucket | Potential operator action | Automatic repair | Live-data check | Provider/legal dependency | Current action |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `Stage2:C1` | Medium | CLOSED | POTENTIAL | AMBIGUOUS_REQUIRES_OPERATOR_EVIDENCE | Stage2:C1 | Commercial rules; audit events | A stale commercial-rule context could have targeted another rule. | Persisted rule ID and append-only audit target | Actual target/action is proven. | Intended screen target is absent. | Compare operator/change records. | NO | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage3:S3-C2` | Medium | CLOSED | POTENTIAL | AMBIGUOUS_REQUIRES_OPERATOR_EVIDENCE | Stage3:S3-C2 | Consignment receipts; audit events | A retained receipt form could save against another route ID. | Persisted receipt and audit identity | Actual receipt/state is proven. | Intended receipt is unknowable locally. | Review actor/time/business evidence. | NO | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage4:S4-C1` | Medium | CLOSED | DEFINITE_IF_AFFECTED_ROWS_EXIST | DETECTABLE_WITH_PROVENANCE_TRAVERSAL | Stage4:S4-C1 | Lots; transfer and consignment provenance | Pre-V57 transferred consignment lots may lack producer ownership. | Immutable `source_lot_id` chain and terminal receipt | Complete acyclic same-scope chain resolving to one producer. | Broken/cyclic/deep/cross-scope/mismatched or non-unique ancestry. | Review `SAFE_PROVEN` proposals; investigate the rest. | PROPOSE_ONLY_AFTER_OPERATOR_APPROVAL | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage4:S4-C3` | Medium | CLOSED | POTENTIAL | AMBIGUOUS_REQUIRES_OPERATOR_EVIDENCE | Stage4:S4-C3 | Stock transfers; audit events | A retained transfer draft could be edited under another route. | Persisted transfer/source/destination and audit target | Actual stored target is proven. | Intended UI transfer is absent. | Compare audit with operator records. | NO | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage4:S4-C4` | Medium | CLOSED | POTENTIAL | AMBIGUOUS_REQUIRES_OPERATOR_EVIDENCE | Stage4:S4-C4 | Transfers; adjustments; audit events | Detail/dialog actions could retain an earlier entity. | Actual audited entity/action/actor | Committed target is proven. | Intended target is not recorded. | Manual incident review. | NO | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage5:S5-C1` | Medium | CLOSED | POTENTIAL | AMBIGUOUS_REQUIRES_OPERATOR_EVIDENCE | Stage5:S5-C1 | Sales; audit events | Complete/cancel could act on stale sale detail. | Sale lifecycle plus audited target | Actual mutation is proven. | Operator-intended sale is unknown. | Review operational and audit evidence. | NO | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage5:S5-C2` | Medium | CLOSED | POTENTIAL | AMBIGUOUS_REQUIRES_OPERATOR_EVIDENCE | Stage5:S5-C2 | Sales; audit events | Draft A could have been submitted to route B. | Persisted sale and update audit | Actual saved sale is proven. | Intended route/draft cannot be reconstructed. | Manual comparison with source documents. | NO | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage5:S5-C3` | Medium | CLOSED | POTENTIAL | PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED | Stage5:S5-C3 | HKS notifications; allocations; sales | Work may have been created/dispatched before authoritative sale gating. | Local sale and notification lifecycle; provider evidence | Local identities/statuses are proven. | Official acceptance/reversal truth is external. | Correlate provider/operator evidence without deleting history. | NO | Required | HKS/provider | LIVE_DATA_NOT_SCANNED |
| `Stage5:S5-C4` | Medium | CLOSED | DEFINITE_IF_AFFECTED_ROWS_EXIST | READ_ONLY_DETECTABLE | Stage5:S5-C4 | Settlements; lines; sale allocations; financial movements | Stale claims may reference a sale that became ineligible. | Sale state, frozen settlement and canonical ledger | DRAFT stale eligibility and posting/reversal counts are detectable. | Confirmed correction policy may require review/compensation. | Review DRAFT; preserve confirmed history. | PROPOSE_ONLY_AFTER_OPERATOR_APPROVAL | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage6:S6-C3` | Medium | CLOSED | POTENTIAL | AMBIGUOUS_REQUIRES_OPERATOR_EVIDENCE | Stage6:S6-C3 | Financial accounts and movements | Stale party context could target a different account. | Canonical account, movement, source, reversal | Actual ledger target/effect is proven. | Intended party is not persisted. | Manual financial/audit investigation. | NO | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage6:S6-C4` | Medium | CLOSED | POTENTIAL | AMBIGUOUS_REQUIRES_OPERATOR_EVIDENCE | Stage6:S6-C4 | Treasury accounts/transfers; audit events | Detail/dialog action could retain an earlier treasury entity. | Actual audited target/action | Committed target is proven. | Intended target is unknown. | Manual treasury/audit review. | NO | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage7:S7-C2` | Medium | CLOSED | POTENTIAL | AMBIGUOUS_REQUIRES_OPERATOR_EVIDENCE | Stage7:S7-C2 | Settlements; lines; audit events | Detail or preview/create context could be mixed. | Frozen settlement values and audited target | Actual settlement/producer/branch is proven. | Intended preview/settlement context is absent. | Manual review; never recalculate frozen history automatically. | NO | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage8:S8-C2` | Medium | CLOSED | POTENTIAL | PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED | Stage8:S8-C2 | Inbound drafts/sources; immutable HKS observations | Terminal receiving evidence may predate the freeze guard. | Observation IDs/hashes/sequence and converted receipt | Persisted local evidence chain is proven. | What external evidence was actually relied on may remain unknown. | Compare immutable provider/operator evidence. | NO | Required | HKS/provider | LIVE_DATA_NOT_SCANNED |
| `Stage8:S8-C3` | Medium | CLOSED | DEFINITE_IF_AFFECTED_ROWS_EXIST | PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED | Stage8:S8-C3 | Rüsum assessments; notifications; workplace mappings | Historical location classification may lack captured authoritative mapping. | Frozen notification/mapping identity and version | Persisted captured mapping reference is proven. | Current mapping cannot establish past regulatory location. | Obtain authoritative historical location evidence. | NO | Required | Regulatory/HKS | LIVE_DATA_NOT_SCANNED |
| `Stage8:S8-C4` | Medium | CLOSED | DEFINITE_IF_AFFECTED_ROWS_EXIST | PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED | Stage8:S8-C4 | Assessments; künye allocations; physical lot bindings; mappings | Historical product selection may not match physical allocation evidence. | Immutable lot binding, sale item, captured mapping | Physical product/unit agreement is locally provable. | Missing/conflicting official mapping requires external evidence. | Investigate without substituting current mapping. | NO | Required | Regulatory/HKS | LIVE_DATA_NOT_SCANNED |
| `Stage8:S8-C5` | Medium | CLOSED | DEFINITE_IF_AFFECTED_ROWS_EXIST | PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED | Stage8:S8-C5 | HKS rüsum assessments; input notifications | Pre-V58 assessments intentionally have null provenance. | V58 provenance pair and tenant-aware notification link | A complete valid pair is `PROVEN`. | Both null is `LEGACY_UNKNOWN`, not corruption. | Preserve unknown or obtain external authoritative evidence. | NO | Required | Regulatory/HKS | LIVE_DATA_NOT_SCANNED |
| `Stage8:S8-C6` | Medium | CLOSED | POTENTIAL | AMBIGUOUS_REQUIRES_OPERATOR_EVIDENCE | Stage8:S8-C6 | Inbound drafts; producers; converted receipts; audit | UI context could select a wrong producer/receipt. | Persisted draft/producer/receipt and audit target | Actual committed linkage is proven. | Operator-intended linkage is not. | Manual receiving-document review. | NO | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage9:S9-C1` | High | CLOSED | POTENTIAL | PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED | Stage9:S9-C1 | Provider session/request evidence | Same username across accounts could have shared session state. | Provider/account transport logs, not canonical rows | No safe local-only determination. | Request/session ownership is absent locally. | Provider/operator log correlation. | NOT_APPLICABLE | Required | Provider | LIVE_DATA_NOT_SCANNED |
| `Stage9:S9-C2` | Medium | CLOSED | DEFINITE_IF_AFFECTED_ROWS_EXIST | PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED | Stage9:S9-C2 | E-document submissions; sales | Multiple historical lifecycles may predate sale reservation uniqueness. | Sale linkage and local lifecycle; provider legal identity | Local multiplicity/current-state anomaly is detectable. | Legal acceptance/disposition is provider-side. | Review provider/legal evidence; never renumber success. | NO | Required | Provider/legal | LIVE_DATA_NOT_SCANNED |
| `Stage9:S9-C3` | Medium | CLOSED | DEFINITE_IF_AFFECTED_ROWS_EXIST | PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED | Stage9:S9-C3 | Submissions; sales; customers | Historical receiver identity may not be bound to the sale customer. | Frozen receiver identity and sale/customer relation | Current mismatch is detectable without exposing values. | Historical customer identity/provider fact may differ. | Provider/legal identity verification. | NO | Required | Provider/legal | LIVE_DATA_NOT_SCANNED |
| `Stage9:S9-C4` | Medium | CLOSED | POTENTIAL | PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED | Stage9:S9-C4 | E-Archive submission cancellation state | Cancellation may have crossed provider boundary before local validation. | V55 local claim/lifecycle plus provider outcome | Local pending/cancelled evidence is factual. | Remote outcome is uncertain. | Provider-side outcome investigation; no blind retry. | NO | Required | Provider/legal | LIVE_DATA_NOT_SCANNED |
| `Stage9:S9-C5` | Medium | CLOSED | POTENTIAL | PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED | Stage9:S9-C5 | E-document submissions and status evidence | Historical SOAP evidence may predate hardened semantic validation. | Local correlation/status fields and provider records | Local persisted lifecycle is factual. | Authentic remote response meaning is external. | Verify provider evidence; preserve legal history. | NO | Required | Provider/legal | LIVE_DATA_NOT_SCANNED |
| `Stage9:S9-C7` | Medium | CLOSED | POTENTIAL | PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED | Stage9:S9-C7 | E-Archive cancellation reason/evidence | Earlier reason contract exceeded persistence capacity. | Local reason presence/length and provider record | Local shape is detectable without exposing reason text. | Lost/truncated provider-side reason cannot be inferred. | Compare operator/provider evidence if necessary. | NO | Required | Provider/legal | LIVE_DATA_NOT_SCANNED |
| `Stage10:S10-C1` | Medium | CLOSED | POTENTIAL | PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED | Stage10:S10-C1 | E-document submissions; audit events | Historical submission/audit correlation may be incomplete. | Local lifecycle and append-only audit; provider evidence | Existing local correlation is factual. | Missing audit does not prove remote failure. | Provider/audit investigation; no fabricated history. | NO | Required | Provider/legal | LIVE_DATA_NOT_SCANNED |
| `Stage10:S10-C3` | Medium | CLOSED | POTENTIAL | READ_ONLY_DETECTABLE | Stage10:S10-C3 | Import batches and rows | Optimistic header counters may disagree with committed row truth. | Persisted row results/imported timestamps | Counter/lifecycle mismatch is deterministic. | Whether a failed/skipped row should import is operator intent. | Propose header/recovery plan only after review. | PROPOSE_ONLY_AFTER_OPERATOR_APPROVAL | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage10:S10-C5` | Medium | CLOSED | POTENTIAL | AMBIGUOUS_REQUIRES_OPERATOR_EVIDENCE | Stage10:S10-C5 | Notes/reminders; audit events | Stale parent/route context could target another entity. | Actual entity/parent and audited action | Committed target is proven. | Intended target/parent is unknown. | Manual operator/audit review. | NO | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage10:S10-C9` | Low | CLOSED | POTENTIAL | NO_LONGER_ACTIONABLE | Stage10:S10-C9 | Opening inventory records; audit events | Older corrections discarded the correction explanation. | Reversal record and any prospective reason metadata | Presence of stored reason evidence is detectable. | Missing historical reason cannot be reconstructed. | Preserve provenance gap; optional future annotation needs new authority. | NOT_APPLICABLE | Required | No | LIVE_DATA_NOT_SCANNED |
| `Stage11:S11-C1` | Medium | CLOSED | POTENTIAL | PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED | Stage11:S11-C1 | Operator backup filesystem/recovery logs | Safety-backup retention could remove a selected restore input. | Operator filesystem and recovery execution evidence | No canonical ERP row can prove the event. | Historical archive lifecycle is external. | Inspect operator records only under later authorization. | NOT_APPLICABLE | Required | Operator/external | LIVE_DATA_NOT_SCANNED |

## Category totals

| Phase 3 category | Count |
|---|---:|
| `READ_ONLY_DETECTABLE` | 2 |
| `DETECTABLE_WITH_PROVENANCE_TRAVERSAL` | 1 |
| `AMBIGUOUS_REQUIRES_OPERATOR_EVIDENCE` | 11 |
| `PROVIDER_OR_EXTERNAL_EVIDENCE_REQUIRED` | 13 |
| `NO_LONGER_ACTIONABLE` | 1 |
| Total | 28 |

## Repair decision matrix

| Evidence bucket | Meaning | Phase 3 decision |
|---|---|---|
| `SAFE_PROVEN` | Deterministic authoritative evidence establishes the candidate state. | A correction may be proposed later; no write occurs in Phase 3. |
| `AMBIGUOUS` | Evidence is incomplete, conflicting, or cannot prove operator intent. | Manual investigation; no automated backfill. |
| `UNKNOWN` | Historical evidence is absent. Unknown is preserved as unknown. | No guessed mutation. |
| `EXTERNAL_EVIDENCE_REQUIRED` | Provider/operator authoritative evidence is needed. | No local inference or provider call in Phase 3. |
| `IRRECOVERABLE_PROVENANCE_GAP` | A missing historical fact cannot be safely reconstructed. | Preserve the gap and never fabricate it. |

## Detection design notes

- **V57 transferred consignment:** the recursive query starts only from historical `STOCK_TRANSFER` + `CONSIGNMENT` lots with null producer ownership. Traversal is bounded at 64 edges and rejects cycles, missing sources, depth overflow, organization/product/acquisition mismatch, and non-unique or absent producer identity. Only one complete producer-backed `CONSIGNMENT_RECEIPT` chain is `SAFE_PROVEN`; the query emits evidence, never a write.
- **V58 HKS provenance:** assessments are classified as `PROVEN`, `LEGACY_UNKNOWN`, or `INCOHERENT`. Both provenance fields being null is the intentional legacy-unknown bucket. The query neither finds a newer notification nor computes a guessed hash.
- **HKS location/product/rate:** persisted immutable evidence is kept separate from mutable current mappings. Missing historical regulatory evidence remains unknown and requires external evidence; this pack does not certify rates, units, codes, or legal meaning.
- **Financial/settlement history:** settlement snapshots and canonical financial movements are authoritative. The pack detects stale eligibility and exposes posting/reversal evidence but never uses a historical report aggregation as financial truth or creates compensation.
- **Missing audit/reason evidence:** historical explanations that were never stored are provenance gaps. No backdated audit or invented correction reason is proposed.
- **E-document history:** local lifecycle/correlation anomalies are identified without exposing legal identities. Successful external documents are never renumbered or rewritten, and uncertain provider truth stays external-evidence-required.
- **Import history:** batch counters are reconciled only to persisted row states. Nothing is re-imported, and operator intent for skipped/failed rows is not guessed.

## Safety and execution record

- Live database scanned: **NO**
- Candidate row counts: **LIVE_DATA_NOT_SCANNED**
- Detection SQL executed: **NO**
- External database calls: **NONE**
- Provider calls: **NONE**
- Historical repair: **NONE**
- Production code changes: **NONE**
- Migration changes: **NONE**; V59 remains latest

