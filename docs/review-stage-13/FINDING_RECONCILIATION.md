# Historical finding reconciliation

Only the six explicitly required/delta-intersecting historical roots were re-evaluated. All other Stage 12 roots are carried forward OPEN without a claim of manual re-review.

## S3-C1 — Low — OPEN

**Current evidence:** backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptService.java, cancel, lines 378-392; backend/src/main/java/com/halerp/backend/receiving/domain/GoodsReceipt.java, cancel/reverse, lines 91-96.

**Reason:** The service rejects only COMPLETED and CANCELLED, the aggregate sets CANCELLED without a DRAFT guard, and the audit still hard-codes fromStatus=DRAFT. REVERSED remains admissible.

**Remediation implication:** B09 remains applicable: require DRAFT in service/domain and audit the captured prior state.

## S4-C1 — Medium — OPEN

**Current evidence:** backend/src/main/java/com/halerp/backend/inventory/domain/Lot.java, consignment and transfer constructors, lines 88-102 and 112-118; backend/src/main/resources/db/migration/V40__hks_phase_1_domain_foundation.sql lines 148-162; backend/src/main/java/com/halerp/backend/settlement/persistence/ProducerSettlementLineRepository.java, findEligibleAllocationIds, lines 31-49.

**Reason:** The destination lot copies acquisitionType and sourceLot but not producer; V40 requires producer_id NULL for STOCK_TRANSFER; settlement filters the actual destination lot by producer_id and does not traverse ancestry.

**Remediation implication:** B07 remains applicable and still requires coordinated Java, new-migration, and historical-chain reconciliation.

## S9-C2 — Medium — OPEN

**Current evidence:** backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java, issue/getSale, lines 64-108; backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java, createPending, lines 31-50; backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceSubmissionRepository.java lines 17-21; backend/src/main/resources/db/migration/V53__einvoice_sale_routing_phase_2.sql lines 18-33; backend/src/main/java/com/halerp/backend/sale/application/SaleService.java, cancel, lines 285-324.

**Reason:** The sale/latest lookup is unlocked, createPending checks invoice number only, the sale index is nonunique, and no sale lifecycle recheck or per-sale reservation serializes issue against a second issue or cancellation.

**Remediation implication:** B11 remains applicable; the audit fix only removes an earlier blocker and does not add issuance atomicity.

## S9-C4 — Medium — OPEN

**Current evidence:** backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java, cancelArchiveInvoice, lines 107-117; backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceSubmission.java, cancel, lines 94-103; backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java, recordCancellation, lines 89-98.

**Reason:** Only document type is checked locally before provider.cancelArchiveInvoice. SUCCESS/current-state validation occurs later inside writer.recordCancellation, after the remote mutation.

**Remediation implication:** B14 remains applicable: reserve/validate an allowed cancellation before the provider call and reconcile the result afterward.

## S9-C7 — Medium — OPEN

**Current evidence:** backend/src/main/java/com/halerp/backend/einvoice/api/dto/CancelEArchiveInvoiceRequest.java line 7; backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceSubmission.java field/cancel lines 28 and 94-103; backend/src/main/resources/db/migration/V52__einvoice_izibiz_phase_1.sql line 53; backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java, cancelArchiveInvoice, lines 107-117.

**Reason:** The API and audit contract accept 500 safe-text characters, while JPA and V52 store 300. The provider call still precedes the oversized local write.

**Remediation implication:** B14 remains applicable; align the pre-send request/domain/schema contract. The S10-C1 audit correction does not fix storage width.

## S10-C1 — Medium — FIXED_IN_CURRENT_SOURCE

**Current evidence:** backend/src/main/java/com/halerp/backend/audit/application/AuditService.java, record/safeMetadata/safeMetadataValue, lines 21-68 and 82-129; backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java, createPending/recordSendAttempt/recordStatus/recordCancellation, lines 31-98.

**Reason:** Create emits invoiceNumber (String, nonblank, safe text, max 16) and documentType (Enum converted to enum-name text, max 10); send-result emits status (Enum, max 20), attemptCount (nonnegative Integer), and optional failureCategory (writer-enforced [A-Z][A-Z0-9_]*, max 60, therefore safe text); refresh emits status plus statusCode (String, safe text, max 10); cancellation emits reason (String, safe text, max 500). Every key is whitelisted. Unknown keys still throw, record still validates authenticated organization ownership, and Propagation.MANDATORY still makes audit part of the caller transaction.

**Remediation implication:** B01 is complete in current source. This unblocks later e-document paths but does not resolve S9-C1/C2/C4/C7 or provider behavior.
