# Per-finding historical-data classification

This ledger-derived appendix classifies all69 roots; it does not assert affected rows exist or authorize data queries. **D** means definite reconciliation if affected rows exist; **P** means potential; **N** means no data repair established. NO DATA REPAIR does not mean a blocked valid operation needs no later retry, or that missing audit can be fabricated. Detect using owned source/history and authoritative operator/provider evidence, not guessed intent.

| Original finding | Classification | Consequence / detection basis |
| --- | --- | --- |
| Stage 1 C1 | NO_DATA_REPAIR | A previous login can replace the displayed identity or terminate a newer login; backend token checks still apply. |
| Stage 1 C2 | NO_DATA_REPAIR | Administration reports an inactive branch as accessible; operational bypass is not established. |
| Stage 1 C3 | NO_DATA_REPAIR | Authorized sensitive changes lose application actor/action history, without an established authorization bypass. |
| Stage 1 C4 | NO_DATA_REPAIR | Fresh diverse failure keys exceed the advertised limit and increase cleanup work; no outage was measured. |
| Stage 1 C5 | NO_DATA_REPAIR | UI promises/accepts input the authoritative backend rejects. |
| Stage 2 C1 | POTENTIAL | An operator can change the status/expiry of another owned rule while viewing the old rule. |
| Stage 2 C2 | NO_DATA_REPAIR | Normal producer choices receive a misleading risk warning. |
| Stage 2 C3 | NO_DATA_REPAIR | Backend rejects hidden invalid fields the operator cannot see. |
| Stage 2 C4 | NO_DATA_REPAIR | A removed invalid rule can be re-added and then rejected at save/completion. |
| Stage 2 C5 | NO_DATA_REPAIR | Reopening or changing risk displays stale reasons/values. |
| Stage 2 C6 | NO_DATA_REPAIR | Operators are guided toward unsupported commercial edits/selection semantics. |
| Stage 2 C7 | NO_DATA_REPAIR | Valid large documents cannot preview rules even though production evaluation accepts them. |
| Stage 3 S3-C1 | NO_DATA_REPAIR | Already reversed history changes to CANCELLED with a false audit transition; original compensation remains. |
| Stage 3 S3-C2 | POTENTIAL | An owned B draft can be overwritten with A input after route/load failure. |
| Stage 3 S3-C3 | NO_DATA_REPAIR | Later matching receipts cannot be discovered. |
| Stage 3 S3-C4 | NO_DATA_REPAIR | UI permits inputs rejected by the documented no-conversion contract. |
| Stage 3 S3-C5 | NO_DATA_REPAIR | Post-submit edits are discarded as though saved. |
| Stage 4 S4-C1 | DEFINITE_IF_AFFECTED_ROWS_EXIST | Physical stock is conserved but consumed destination lots cannot satisfy producer settlement eligibility, including chained transfers. |
| Stage 4 S4-C2 | NO_DATA_REPAIR | Valid outgoing/waste compensation is blocked and transaction fails safely. |
| Stage 4 S4-C3 | POTENTIAL | An owned transfer B can receive A draft fields. |
| Stage 4 S4-C4 | POTENTIAL | Operator can complete/cancel/reverse the wrong owned stock document; normal ledger invariants still run. |
| Stage 4 S4-C5 | NO_DATA_REPAIR | Post-submit unsaved changes are lost. |
| Stage 4 S4-C6 | NO_DATA_REPAIR | Drill-down balance/history refers to a different scope. |
| Stage 5 S5-C1 | POTENTIAL | Wrong sale lifecycle action or old legal submission refresh/cancel can remain actionable. |
| Stage 5 S5-C2 | POTENTIAL | A different owned draft is overwritten. |
| Stage 5 S5-C3 | POTENTIAL | A locally CANCELLED sale with retained confirmed allocation can still reach provider dispatch when enabled. |
| Stage 5 S5-C4 | DEFINITE_IF_AFFECTED_ROWS_EXIST | Cancelled proceeds can generate producer payable from a stale draft. |
| Stage 5 S5-C5 | NO_DATA_REPAIR | 403/outage looks like absent documents and retry/admin workflow is obscured. |
| Stage 6 S6-C1 | NO_DATA_REPAIR | Branch receivable/payable/risk reports and their CSV/headline consumers omit valid financial effects; canonical ledger is intact. |
| Stage 6 S6-C2 | NO_DATA_REPAIR | Correct ledger amounts receive blank/missing labels, filters and exports. |
| Stage 6 S6-C3 | POTENTIAL | Both ledgers can atomically post to the wrong owned party. |
| Stage 6 S6-C4 | POTENTIAL | Opening/status/reversal and statement/header identity can diverge and act on the wrong owned record. |
| Stage 6 S6-C5 | NO_DATA_REPAIR | Statement and export display stale closing balance after a correct opening. |
| Stage 6 S6-C6 | NO_DATA_REPAIR | Already-cancelled original appears cancellable if its reversal is filtered or on another page; backend rejects safely. |
| Stage 6 S6-C7 | NO_DATA_REPAIR | Large exports omit movements while displaying full summaries. |
| Stage 6 S6-C8 | NO_DATA_REPAIR | Lookup failure masquerades as an empty successful selector. |
| Stage 7 S7-C1 | NO_DATA_REPAIR | Reversal flush fails and fully rolls back before claim release/financial compensation; recovery is blocked, not partially posted. |
| Stage 7 S7-C2 | POTENTIAL | Operator may confirm/reverse a wrong record or create against a context different from the preview. |
| Stage 7 S7-C3 | NO_DATA_REPAIR | Valid negative/zero draft outcomes or invalid inputs surface generic 500s; failed writes are safe. |
| Stage 7 S7-C4 | NO_DATA_REPAIR | Changes to producer payable inputs lose operator/change history. |
| Stage 7 S7-C5 | NO_DATA_REPAIR | Operators reach unusable 403 actions; backend authorization remains intact. |
| Stage 7 S7-C6 | NO_DATA_REPAIR | Displayed line arithmetic appears inconsistent with correctly computed gross. |
| Stage 8 S8-C1 | NO_DATA_REPAIR | A due disabled sale notification blocks later eligible incoming work on the account. |
| Stage 8 S8-C2 | POTENTIAL | Stored HKS proof can change after its local receipt snapshot is frozen. |
| Stage 8 S8-C3 | DEFINITE_IF_AFFECTED_ROWS_EXIST | The wrong configured local rate/classification is selected without verification; statutory values are not certified. |
| Stage 8 S8-C4 | DEFINITE_IF_AFFECTED_ROWS_EXIST | An internally approved mapping may describe a different product despite matching submitted IDs/quantity. |
| Stage 8 S8-C5 | DEFINITE_IF_AFFECTED_ROWS_EXIST | Frozen exemption/rate/base can contradict the replacement payload. |
| Stage 8 S8-C6 | POTENTIAL | B can be resolved/converted using A producer override while satisfying ordinary tenant checks. |
| Stage 8 S8-C7 | NO_DATA_REPAIR | UI presents wrong retry/reconciliation proof; backend still rejects an unsafe retry. |
| Stage 8 S8-C8 | NO_DATA_REPAIR | Old account results appear/export beneath new criteria. |
| Stage 9 S9-C1 | POTENTIAL | An owned second account with the same username can reuse another account bearer before its password is authenticated; all session-backed operations are affected. |
| Stage 9 S9-C2 | DEFINITE_IF_AFFECTED_ROWS_EXIST | Simultaneous issue requests can create/send separate legal identities for one sale, and cancellation can pass the unchecked reservation window. |
| Stage 9 S9-C3 | DEFINITE_IF_AFFECTED_ROWS_EXIST | HAL can associate/cancel/status a legal document whose identity/content differs from its recorded sale document. |
| Stage 9 S9-C4 | POTENTIAL | Pending/failed/already-cancelled documents can cause invalid or repeated remote cancel calls before local rejection. |
| Stage 9 S9-C5 | POTENTIAL | Unrelated XML can be cached as not-taxpayer or treated as successful issuance/cancellation. |
| Stage 9 S9-C6 | NO_DATA_REPAIR | Archive/cancelled history has misleading labels/actions. |
| Stage 9 S9-C7 | POTENTIAL | Accepted provider cancellation can be followed by local rollback, leaving legal/local outcomes unreconciled. |
| Stage 10 S10-C1 | POTENTIAL | Pending issuance rolls back before fiscal send; result/refresh/cancel persistence can roll back after provider outcome. |
| Stage 10 S10-C2 | NO_DATA_REPAIR | Real business audit rows can crash audit administration. |
| Stage 10 S10-C3 | POTENTIAL | Zero-progress failure presentation conceals real opening effects and can induce duplicate new-batch adoption. |
| Stage 10 S10-C4 | NO_DATA_REPAIR | Supported safe recovery is unreachable and encourages new batch replay. |
| Stage 10 S10-C5 | POTENTIAL | Wrong reminder or old-parent note can be mutated under a misleading current display. |
| Stage 10 S10-C6 | NO_DATA_REPAIR | Next-page action cannot advance. |
| Stage 10 S10-C7 | NO_DATA_REPAIR | Older orders/downloads cannot be reached. |
| Stage 10 S10-C8 | NO_DATA_REPAIR | Operational summary overstates effective cash after cancellation while canonical treasury/dashboard remain correct. |
| Stage 10 S10-C9 | POTENTIAL | Quantity compensation is correct but its operator explanation is lost. |
| Stage 10 S10-C10 | NO_DATA_REPAIR | Later order creation fails safely on colliding references; no order overwrite. |
| Stage 11 S11-C1 | POTENTIAL | Target can be dropped/recreated before restore discovers missing input; separate safety backup remains recoverable. |
| Stage 11 S11-C2 | NO_DATA_REPAIR | A successful current restore is reported as failed; valid restored data remain intact. |

## Candidate-specific detection strategy

### Stage 2 C1

**POTENTIAL**. Review actual mutation UUID/actor/source audit and independent operator intent. Route display mismatch is not normally stored, so SQL alone cannot prove the intended target. Correct only proven mistakes through supported editable-draft or compensating lifecycle flows.

### Stage 3 S3-C2

**POTENTIAL**. Review actual mutation UUID/actor/source audit and independent operator intent. Route display mismatch is not normally stored, so SQL alone cannot prove the intended target. Correct only proven mistakes through supported editable-draft or compensating lifecycle flows.

### Stage 4 S4-C1

**DEFINITE_IF_AFFECTED_ROWS_EXIST**. Owned CONSIGNMENT/STOCK_TRANSFER null-producer lots → bounded sourceLot ancestry → actual consumed allocations/current sale state/claim history; backfill only proven same-tenant producer, quarantine ambiguity.

### Stage 4 S4-C3

**POTENTIAL**. Review actual mutation UUID/actor/source audit and independent operator intent. Route display mismatch is not normally stored, so SQL alone cannot prove the intended target. Correct only proven mistakes through supported editable-draft or compensating lifecycle flows.

### Stage 4 S4-C4

**POTENTIAL**. Review actual mutation UUID/actor/source audit and independent operator intent. Route display mismatch is not normally stored, so SQL alone cannot prove the intended target. Correct only proven mistakes through supported editable-draft or compensating lifecycle flows.

### Stage 5 S5-C1

**POTENTIAL**. Review actual mutation UUID/actor/source audit and independent operator intent. Route display mismatch is not normally stored, so SQL alone cannot prove the intended target. Correct only proven mistakes through supported editable-draft or compensating lifecycle flows.

### Stage 5 S5-C2

**POTENTIAL**. Review actual mutation UUID/actor/source audit and independent operator intent. Route display mismatch is not normally stored, so SQL alone cannot prove the intended target. Correct only proven mistakes through supported editable-draft or compensating lifecycle flows.

### Stage 5 S5-C3

**POTENTIAL**. Use the original scenario and owned immutable source links; no affected production state is assumed. Compare operator/provider evidence before choosing any correction.

### Stage 5 S5-C4

**DEFINITE_IF_AFFECTED_ROWS_EXIST**. Join active settlement claims to current sale status and frozen/header/net/original financial movement; separate draft recalculation from posted review/exact compensation.

### Stage 6 S6-C3

**POTENTIAL**. Review actual mutation UUID/actor/source audit and independent operator intent. Route display mismatch is not normally stored, so SQL alone cannot prove the intended target. Correct only proven mistakes through supported editable-draft or compensating lifecycle flows.

### Stage 6 S6-C4

**POTENTIAL**. Review actual mutation UUID/actor/source audit and independent operator intent. Route display mismatch is not normally stored, so SQL alone cannot prove the intended target. Correct only proven mistakes through supported editable-draft or compensating lifecycle flows.

### Stage 7 S7-C2

**POTENTIAL**. Review actual mutation UUID/actor/source audit and independent operator intent. Route display mismatch is not normally stored, so SQL alone cannot prove the intended target. Correct only proven mistakes through supported editable-draft or compensating lifecycle flows.

### Stage 8 S8-C2

**POTENTIAL**. Compare terminal inbound child proof/version to the frozen local receipt source evidence; do not alter a completed stock receipt merely to match later mutable HKS evidence.

### Stage 8 S8-C3

**DEFINITE_IF_AFFECTED_ROWS_EXIST**. Compare retained assessment/location/mapping/product input proof to actual allocation and notification version. Preserve submitted official history; authoritative regulatory/operator disposition precedes any supersession/reversal.

### Stage 8 S8-C4

**DEFINITE_IF_AFFECTED_ROWS_EXIST**. Compare retained assessment/location/mapping/product input proof to actual allocation and notification version. Preserve submitted official history; authoritative regulatory/operator disposition precedes any supersession/reversal.

### Stage 8 S8-C5

**DEFINITE_IF_AFFECTED_ROWS_EXIST**. Compare retained assessment/location/mapping/product input proof to actual allocation and notification version. Preserve submitted official history; authoritative regulatory/operator disposition precedes any supersession/reversal.

### Stage 8 S8-C6

**POTENTIAL**. Review actual mutation UUID/actor/source audit and independent operator intent. Route display mismatch is not normally stored, so SQL alone cannot prove the intended target. Correct only proven mistakes through supported editable-draft or compensating lifecycle flows.

### Stage 9 S9-C1

**POTENTIAL**. Trusted account/session operation correlation and provider-side authorized history, if available. Equal usernames are not incident proof. Retire legacy cache and apply incident policy only to supported affected operations.

### Stage 9 S9-C2

**DEFINITE_IF_AFFECTED_ROWS_EXIST**. All submission histories grouped by owned sale; local IDs/type/account versus authoritative actual external document/provider identity. Reconcile active/uncertain duplicates/misbinding before constraint or resend; no deletion/renumbering.

### Stage 9 S9-C3

**DEFINITE_IF_AFFECTED_ROWS_EXIST**. All submission histories grouped by owned sale; local IDs/type/account versus authoritative actual external document/provider identity. Reconcile active/uncertain duplicates/misbinding before constraint or resend; no deletion/renumbering.

### Stage 9 S9-C4

**POTENTIAL**. Match operation/correlation/response evidence and local status/audit outcome; accepted, failed-before-send and uncertain must remain distinct. Do not blind replay or fabricate legal success from incomplete local metadata.

### Stage 9 S9-C5

**POTENTIAL**. Match operation/correlation/response evidence and local status/audit outcome; accepted, failed-before-send and uncertain must remain distinct. Do not blind replay or fabricate legal success from incomplete local metadata.

### Stage 9 S9-C7

**POTENTIAL**. Match operation/correlation/response evidence and local status/audit outcome; accepted, failed-before-send and uncertain must remain distinct. Do not blind replay or fabricate legal success from incomplete local metadata.

### Stage 10 S10-C1

**POTENTIAL**. Match operation/correlation/response evidence and local status/audit outcome; accepted, failed-before-send and uncertain must remain distinct. Do not blind replay or fabricate legal success from incomplete local metadata.

### Stage 10 S10-C3

**POTENTIAL**. Persisted imported/skipped row flags and IMPORT_ROW sources against header counters; compare candidate new-batch replay with approved file/operator intent. Recompute progress, resume same UUID, compensate only proven accidental adoption.

### Stage 10 S10-C5

**POTENTIAL**. Review actual mutation UUID/actor/source audit and independent operator intent. Route display mismatch is not normally stored, so SQL alone cannot prove the intended target. Correct only proven mistakes through supported editable-draft or compensating lifecycle flows.

### Stage 10 S10-C9

**POTENTIAL**. Find correction history lacking a retained explanation; append a clearly dated authorized later annotation only from trustworthy evidence. Never invent an original reason or rewrite the compensated movement.

### Stage 11 S11-C1

**POTENTIAL**. Named restore outcome, archive/hash metadata and surviving safety backup from a suspected incident; preserve files/app stopped and rehearse recovery in a disposable DB before real restore.
