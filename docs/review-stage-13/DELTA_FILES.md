# Verified delta files

The current comparison has exactly two real production changes. Both were fully inspected. Context files cited elsewhere retain their historical coverage state and receive no Stage 13 delta credit.

| File | Review group | Current lines | Changed behavior surface |
|---|---|---:|---|
| `backend/src/main/java/com/halerp/backend/audit/application/AuditService.java` | backend/audit/application | 145 | Adds six explicit e-document metadata keys and typed/bounded validation while retaining the whitelist, tenant check, and MANDATORY audit transaction. |
| `backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java` | backend/einvoice/application | 110 | Bounds the already-whitelisted `failureCategory` before persistence/audit. Audit shapes for create, send result, refresh, and cancellation were reconciled with the sink. |

The other 18 originally proposed paths are **not deltas**: each matches its latest Stage 11 ledger SHA exactly. Their normalized current content also equals the historical Git blob. They were consulted only where the prompt required a bounded current-source check. See [DELTA_COMPARISON.md](DELTA_COMPARISON.md) and [expected-delta-provenance.json](expected-delta-provenance.json).
