## Practical implementation batches

Each confirmed finding is assigned to exactly one primary batch below. This is a proposed scope, not authorization. Expected files come from original finding links/abbreviations resolved against the review inventory; comparison sites may need inspection/tests without edits. No new application file was scanned to derive these paths. Keep unrelated roots distinct even when their fixes share a batch.

### B01 — W0: Audit e-document contract

Findings: **S10-C1**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: AuditService and submission writer metadata; keep providers off.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/audit/application/AuditService.java](../../backend/src/main/java/com/halerp/backend/audit/application/AuditService.java)
- [backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java)

Regression scope: Pending/result/refresh/cancel caller contracts commit audited evidence; unknown sensitive/raw-payload metadata remains rejected.

### B02 — W0: Restore safety and version contract

Findings: **S11-C1;S11-C2**. Migration: No. Implementation risk: High. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Privileged restore/backup tooling and recovery runbook; disposable fixtures first.

Expected existing report-linked sites:

- [docs/production/BACKUP_RESTORE.md](../../docs/production/BACKUP_RESTORE.md)
- [scripts/Backup-HalErp.ps1](../../scripts/Backup-HalErp.ps1)
- [scripts/Restore-HalErp.ps1](../../scripts/Restore-HalErp.ps1)

Regression scope: Old selected archive survives safety backup retention; vanished/changed input prevents target drop; authorized disposable recovery handles failure. | Explicit53 validates current metadata; intentional older expected version works; mismatches have clear pre/post-restore classification.

### B03 — W1: Provider session isolation

Findings: **S9-C1**. Migration: No. Implementation risk: High. Prerequisites: B01. Purpose: Trusted provider scope propagation, cache generation/invalidation and rotation.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceAccountService.java](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceAccountService.java)
- [backend/src/main/java/com/halerp/backend/einvoice/application/port/EInvoiceProviderPort.java](../../backend/src/main/java/com/halerp/backend/einvoice/application/port/EInvoiceProviderPort.java)
- [backend/src/main/java/com/halerp/backend/einvoice/integration/security/EInvoiceCredentials.java](../../backend/src/main/java/com/halerp/backend/einvoice/integration/security/EInvoiceCredentials.java)
- [backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizEInvoiceAdapter.java](../../backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizEInvoiceAdapter.java)
- [backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSessionCache.java](../../backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSessionCache.java)

Regression scope: Two owned tenant accounts with identical usernames and different passwords/endpoints get independent tokens; invalid B credentials never receive A token, including rotation and in-flight login.

Additional reported contract basis: Stage 9 B:27 port carries provider authentication; C:39 rotation/revision and C:43 credential holder contract.

### B04 — W1: Desktop authentication generation

Findings: **1:C1**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: AuthProvider and JSON/blob request identity coherence.

Expected existing report-linked sites:

- [desktop/src/renderer/api/client.ts](../../desktop/src/renderer/api/client.ts)
- [desktop/src/renderer/auth/AuthContext.tsx](../../desktop/src/renderer/auth/AuthContext.tsx)

Regression scope: Delay A /me and 401, log in B, release A responses: B identity/token/branch/entitlement remain coherent.

### B05 — W2: Settlement claim eligibility

Findings: **S5-C4**. Migration: No. Implementation risk: High. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Cancellation/confirmation shared locking and current eligibility; no automatic cash reversal.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java)

Regression scope: Draft settlement then cancel linked sale then confirm without recalc: no payable; both concurrency commit orders stay safe.

### B06 — W2: Settlement review compensation schema

Findings: **S7-C1**. Migration: Yes. Implementation risk: High. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Forward V50 constraint correction with immutable review history and exact compensation.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java)
- [backend/src/main/java/com/halerp/backend/settlement/domain/ProducerConsignmentSettlement.java](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerConsignmentSettlement.java)
- [backend/src/main/resources/db/migration/V50__phase_5f_producer_consignment_settlement.sql](../../backend/src/main/resources/db/migration/V50__phase_5f_producer_consignment_settlement.sql)

Regression scope: Confirm, cancel linked sale, enter review, reverse: exact compensation and claim release commit atomically with review history preserved.

### B07 — W2: Transfer consignment ownership

Findings: **S4-C1**. Migration: Yes. Implementation risk: High. Prerequisites: B05;B06. Purpose: Coherent Java/schema rollout and ancestry reconciliation before re-enabling settlement on repaired history.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/inventory/application/StockTransferService.java](../../backend/src/main/java/com/halerp/backend/inventory/application/StockTransferService.java)
- [backend/src/main/java/com/halerp/backend/inventory/domain/Lot.java](../../backend/src/main/java/com/halerp/backend/inventory/domain/Lot.java)
- [backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java)
- [backend/src/main/java/com/halerp/backend/settlement/persistence/ProducerSettlementLineRepository.java](../../backend/src/main/java/com/halerp/backend/settlement/persistence/ProducerSettlementLineRepository.java)
- [backend/src/main/resources/db/migration/V40__hks_phase_1_domain_foundation.sql](../../backend/src/main/resources/db/migration/V40__hks_phase_1_domain_foundation.sql)

Regression scope: Direct, single/chained and split consignment transfers retain producer; sale uses actual destination lot and settlement discovers that producer only.

### B08 — W2: Adjustment consignment restoration

Findings: **S4-C2**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Restore source validation while keeping existing lot locks/compensation.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/inventory/application/StockAdjustmentService.java](../../backend/src/main/java/com/halerp/backend/inventory/application/StockAdjustmentService.java)
- [desktop/src/renderer/features/inventory/StockAdjustmentDetailPage.tsx](../../desktop/src/renderer/features/inventory/StockAdjustmentDetailPage.tsx)

Regression scope: Reverse mixed-source adjustment including direct consignment; quantities restore exactly, invalid source rejects atomically.

### B09 — W2: Receipt cancellation state

Findings: **S3-C1**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: DRAFT-only cancellation and truthful audit transition.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptService.java](../../backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptService.java)
- [backend/src/main/java/com/halerp/backend/receiving/domain/GoodsReceipt.java](../../backend/src/main/java/com/halerp/backend/receiving/domain/GoodsReceipt.java)
- [desktop/src/renderer/features/receiving/GoodsReceiptDetailPage.tsx](../../desktop/src/renderer/features/receiving/GoodsReceiptDetailPage.tsx)

Regression scope: Cancellation accepts DRAFT only; REVERSED rejection leaves status, links and audit history unchanged.

### B10 — W2: Import partial-progress recovery

Findings: **S10-C3;S10-C4**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Committed counters plus same-batch desktop resume; no new content-dedup policy.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/onboarding/application/ImportChunkService.java](../../backend/src/main/java/com/halerp/backend/onboarding/application/ImportChunkService.java)
- [backend/src/main/java/com/halerp/backend/onboarding/application/ImportLifecycleService.java](../../backend/src/main/java/com/halerp/backend/onboarding/application/ImportLifecycleService.java)
- [backend/src/main/java/com/halerp/backend/onboarding/domain/ImportBatch.java](../../backend/src/main/java/com/halerp/backend/onboarding/domain/ImportBatch.java)
- [desktop/src/renderer/features/onboarding/OnboardingPage.tsx](../../desktop/src/renderer/features/onboarding/OnboardingPage.tsx)
- [docs/onboarding/PILOT_ONBOARDING.md](../../docs/onboarding/PILOT_ONBOARDING.md)

Regression scope: 101 rows with second-chunk failure reports first100 committed effects; same UUID retry processes only the remaining row. | Reopen FAILED batch and resume same UUID; prior imported rows are not recreated.

### B11 — W3: E-document sale reservation

Findings: **S9-C2**. Migration: Conditional. Implementation risk: High. Prerequisites: B01;B03. Purpose: Locked reservation/request identity and agreed active-sale uniqueness; explicit number transaction.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java)
- [backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java](../../backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java)
- [backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceNumberAllocator.java](../../backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceNumberAllocator.java)
- [backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceSubmissionRepository.java](../../backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceSubmissionRepository.java)
- [backend/src/main/java/com/halerp/backend/sale/application/SaleService.java](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java)
- [backend/src/main/resources/db/migration/V53__einvoice_sale_routing_phase_2.sql](../../backend/src/main/resources/db/migration/V53__einvoice_sale_routing_phase_2.sql)

Regression scope: Barrier simultaneous issue and cancellation: one valid reservation/send, no issue for cancellation committed before reservation; rollback/replay identity is stable.

Additional reported contract basis: Stage 9 S9-R1 numbering transaction ownership; consolidated with confirmed sale reservation rather than counted as another defect.

### B12 — W3: External UBL identity binding

Findings: **S9-C3**. Migration: No required. Implementation risk: High. Prerequisites: B11. Purpose: Bounded safe external-document contract and actual archive identity; no invented tax generator.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java)
- [backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java](../../backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java)
- [backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSoapEnvelopeWriter.java](../../backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSoapEnvelopeWriter.java)

Regression scope: Mismatched UBL identity/type/party/amount under the approved contract rejects before send; actual accepted archive identity is retained for refresh/cancel.

### B13 — W3: Izibiz SOAP response contract

Findings: **S9-C5**. Migration: No. Implementation risk: High. Prerequisites: B03. Purpose: Expected operation namespace, required evidence and routing failure distinctions.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSoapResponseParser.java](../../backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSoapResponseParser.java)

Regression scope: Wrong namespace/wrapper/missing result never caches negative routing or writes SUCCESS/CANCELLED; valid expected empty lookup remains distinct.

### B14 — W3: Archive cancellation preflight

Findings: **S9-C4;S9-C7**. Migration: Conditional. Implementation risk: High. Prerequisites: B01;B03;B12;B13. Purpose: Pre-send state/reservation/reason width and uncertainty evidence.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/einvoice/api/dto/CancelEArchiveInvoiceRequest.java](../../backend/src/main/java/com/halerp/backend/einvoice/api/dto/CancelEArchiveInvoiceRequest.java)
- [backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java)
- [backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java)
- [backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceSubmission.java](../../backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceSubmission.java)
- [backend/src/main/resources/db/migration/V52__einvoice_izibiz_phase_1.sql](../../backend/src/main/resources/db/migration/V52__einvoice_izibiz_phase_1.sql)

Regression scope: PENDING/RETRY_WAIT/CANCELLED and duplicate concurrent cancel produce no new invalid send; valid SUCCESS cancellation commits one outcome. | 300/301/500 boundaries: any accepted reason fits storage before send; no provider success followed by deterministic width rollback.

### B15 — W3: HKS current sale eligibility

Findings: **S5-C3**. Migration: No. Implementation risk: High. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Fresh COMPLETED source validation and coordinated final gate; official cancellation remains separate.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/hks/application/HksDispatchTransactions.java](../../backend/src/main/java/com/halerp/backend/hks/application/HksDispatchTransactions.java)
- [backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java)

Regression scope: Cancel a bound completed sale before create/prepare/final marker: no sale notification send; other gates remain fail-closed.

### B16 — W3: HKS worker source gating

Findings: **S8-C1**. Migration: No. Implementation risk: Medium. Prerequisites: B15. Purpose: Candidate and predecessor filtering; preserve general/sale default-off separation.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/hks/application/HksDispatchTransactions.java](../../backend/src/main/java/com/halerp/backend/hks/application/HksDispatchTransactions.java)
- [backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java)
- [backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteProperties.java](../../backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteProperties.java)
- [backend/src/main/java/com/halerp/backend/hks/persistence/HksNotificationRepository.java](../../backend/src/main/java/com/halerp/backend/hks/persistence/HksNotificationRepository.java)

Regression scope: General incoming enabled/sale disabled with an earlier SALE: incoming is claimable and sale remains unclaimed.

### B17 — W3: Incoming terminal evidence

Findings: **S8-C2**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Terminal checks before child updates and after remote enrichment.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/hks/application/InboundShipmentWorkflowService.java](../../backend/src/main/java/com/halerp/backend/hks/application/InboundShipmentWorkflowService.java)
- [backend/src/main/java/com/halerp/backend/hks/domain/InboundShipmentDraft.java](../../backend/src/main/java/com/halerp/backend/hks/domain/InboundShipmentDraft.java)
- [backend/src/main/java/com/halerp/backend/hks/domain/InboundShipmentLine.java](../../backend/src/main/java/com/halerp/backend/hks/domain/InboundShipmentLine.java)
- [backend/src/main/resources/db/migration/V42__hks_phase_3_incoming_goods.sql](../../backend/src/main/resources/db/migration/V42__hks_phase_3_incoming_goods.sql)

Regression scope: Converted/cancelled verify/enrich is rejected with header/children/source links unchanged and no needless remote lookup.

### B18 — W3: HKS rüsum location evidence

Findings: **S8-C3**. Migration: Conditional. Implementation risk: High. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Canonical verified location classification; legal rate approval remains external.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/hks/application/HksReferenceService.java](../../backend/src/main/java/com/halerp/backend/hks/application/HksReferenceService.java)
- [backend/src/main/java/com/halerp/backend/hks/application/HksRusumCalculationService.java](../../backend/src/main/java/com/halerp/backend/hks/application/HksRusumCalculationService.java)
- [backend/src/main/java/com/halerp/backend/hks/application/HksWorkplaceVerificationService.java](../../backend/src/main/java/com/halerp/backend/hks/application/HksWorkplaceVerificationService.java)
- [backend/src/main/java/com/halerp/backend/hks/integration/contract/HksOperation.java](../../backend/src/main/java/com/halerp/backend/hks/integration/contract/HksOperation.java)

Regression scope: Known inside/outside/unknown fixtures use verified canonical evidence and never turn missing data into outside-hall.

### B19 — W3: HKS physical product identity

Findings: **S8-C4**. Migration: No. Implementation risk: High. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Official product/variant/unit mapping bound to actual source allocations.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/hks/application/HksKunyeAllocationService.java](../../backend/src/main/java/com/halerp/backend/hks/application/HksKunyeAllocationService.java)
- [backend/src/main/java/com/halerp/backend/hks/application/HksLotAssociationService.java](../../backend/src/main/java/com/halerp/backend/hks/application/HksLotAssociationService.java)
- [backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java)
- [backend/src/main/java/com/halerp/backend/product/domain/Product.java](../../backend/src/main/java/com/halerp/backend/product/domain/Product.java)
- [docs/domain/HKS_KUNYE_MODEL.md](../../docs/domain/HKS_KUNYE_MODEL.md)

Regression scope: Tomato actual allocation with cucumber approved mapping is rejected; correct direct/transferred bindings remain accepted.

### B20 — W3: Rüsum snapshot provenance

Findings: **S8-C5**. Migration: Conditional. Implementation risk: High. Prerequisites: B18;B19. Purpose: Same-input replay versus materially changed unsent replacement with preserved evidence.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java)
- [backend/src/main/java/com/halerp/backend/hks/application/HksRusumCalculationService.java](../../backend/src/main/java/com/halerp/backend/hks/application/HksRusumCalculationService.java)
- [backend/src/main/resources/db/migration/V48__hks_phase_5d_sale_notification_source.sql](../../backend/src/main/resources/db/migration/V48__hks_phase_5d_sale_notification_source.sql)

Regression scope: Same inputs replay one assessment; changed exemption/base/evidence cannot silently reuse it or overwrite successful history.

### B21 — W4: Commercial detail identity

Findings: **2:C1**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Verified loaded rule and captured mutation dialog identity.

Expected existing report-linked sites:

- [desktop/src/renderer/App.tsx](../../desktop/src/renderer/App.tsx)
- [desktop/src/renderer/features/definitions/CommercialRulePages.tsx](../../desktop/src/renderer/features/definitions/CommercialRulePages.tsx)
- [desktop/src/renderer/routes/AppShell.tsx](../../desktop/src/renderer/routes/AppShell.tsx)

Regression scope: A to B route with slow/failed B load never enables A-derived mutation of B.

### B22 — W4: Consignment form identity/pending/unit

Findings: **S3-C2;S3-C4;S3-C5**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: One form contract: route identity, product unit and submission revision.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/receiving/application/ReceivingItemValidator.java](../../backend/src/main/java/com/halerp/backend/receiving/application/ReceivingItemValidator.java)
- [desktop/src/renderer/App.tsx](../../desktop/src/renderer/App.tsx)
- [desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx)
- [desktop/src/renderer/routes/AppShell.tsx](../../desktop/src/renderer/routes/AppShell.tsx)
- [desktop/src/renderer/shared/UnsavedChangesContext.tsx](../../desktop/src/renderer/shared/UnsavedChangesContext.tsx)

Regression scope: Delayed, failed and reordered A/B loads cannot submit A fields to B. | Product selection fixes unit; forged incompatible API unit fails without any lot creation. | Typing/line edits during delayed save are prevented or survive as dirty, never silently discarded.

### B23 — W4: Inventory document identity/pending

Findings: **S4-C3;S4-C4;S4-C5**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Transfer form and transfer/adjustment detail targets; shared state pattern remains separate sites.

Expected existing report-linked sites:

- [desktop/src/renderer/App.tsx](../../desktop/src/renderer/App.tsx)
- [desktop/src/renderer/features/inventory/StockAdjustmentDetailPage.tsx](../../desktop/src/renderer/features/inventory/StockAdjustmentDetailPage.tsx)
- [desktop/src/renderer/features/inventory/StockTransferDetailPage.tsx](../../desktop/src/renderer/features/inventory/StockTransferDetailPage.tsx)
- [desktop/src/renderer/features/inventory/StockTransferFormPage.tsx](../../desktop/src/renderer/features/inventory/StockTransferFormPage.tsx)
- [desktop/src/renderer/routes/AppShell.tsx](../../desktop/src/renderer/routes/AppShell.tsx)

Regression scope: A/B route reordering or failed B load never enables an A-derived PUT B. | Change route with confirmation open and fail the new load; no wrong-document mutation occurs. | Delayed save cannot discard accepted later field/item edits.

### B24 — W4: Sale and embedded document identity

Findings: **S5-C1;S5-C2;S5-C5**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Parent/embedded identity, edit guards and existing role/error contract.

Expected existing report-linked sites:

- [desktop/src/renderer/App.tsx](../../desktop/src/renderer/App.tsx)
- [desktop/src/renderer/features/einvoice/SaleEInvoiceSection.tsx](../../desktop/src/renderer/features/einvoice/SaleEInvoiceSection.tsx)
- [desktop/src/renderer/features/sales/EditSalePage.tsx](../../desktop/src/renderer/features/sales/EditSalePage.tsx)
- [desktop/src/renderer/features/sales/SaleDetailPage.tsx](../../desktop/src/renderer/features/sales/SaleDetailPage.tsx)

Regression scope: A to B with failed/reordered loads and open invoice cancel dialog never acts on an identity different from displayed B. | Failed/late B load cannot submit A draft to B; accepted save belongs to its captured identity. | Initial 403/network failure is visible and retryable; non-admin sale roles do not trigger unusable protected actions.

### B25 — W4: Current-account party identity

Findings: **S6-C3**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Customer/producer route and dialog identity across collection/payment.

Expected existing report-linked sites:

- [desktop/src/renderer/App.tsx](../../desktop/src/renderer/App.tsx)
- [desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx](../../desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx)

Regression scope: A to B or customer to producer while a dialog is open cannot post against a different displayed party.

### B26 — W4: Treasury detail identity/refresh

Findings: **S6-C4;S6-C5**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Account/statement/transfer verified target and post-opening invalidation.

Expected existing report-linked sites:

- [desktop/src/renderer/App.tsx](../../desktop/src/renderer/App.tsx)
- [desktop/src/renderer/features/treasury/TreasuryPages.tsx](../../desktop/src/renderer/features/treasury/TreasuryPages.tsx)
- [desktop/src/renderer/features/treasury/TreasuryStatementSection.tsx](../../desktop/src/renderer/features/treasury/TreasuryStatementSection.tsx)
- [desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx](../../desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx)

Regression scope: Slow/failed/reordered account/transfer A to B cannot open/post/reverse old identity or mix header and statement. | Opening success refreshes header, statement opening/closing and exported summary together.

### B27 — W4: Settlement UI context

Findings: **S7-C2**. Migration: No. Implementation risk: Medium. Prerequisites: B05. Purpose: Loaded settlement identity plus producer/branch/cutoff preview coherence.

Expected existing report-linked sites:

- [desktop/src/renderer/App.tsx](../../desktop/src/renderer/App.tsx)
- [desktop/src/renderer/features/settlement/SettlementPages.tsx](../../desktop/src/renderer/features/settlement/SettlementPages.tsx)

Regression scope: A/B detail and producer/branch/cutoff preview changes never allow a retained preview/dialog to mutate the new context.

### B28 — W4: Incoming HKS UI identity

Findings: **S8-C6**. Migration: No. Implementation risk: Medium. Prerequisites: B17. Purpose: Draft/account/branch and producer override ownership in renderer state.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/hks/application/InboundShipmentWorkflowService.java](../../backend/src/main/java/com/halerp/backend/hks/application/InboundShipmentWorkflowService.java)
- [desktop/src/renderer/features/hks/HksIncomingPage.tsx](../../desktop/src/renderer/features/hks/HksIncomingPage.tsx)

Regression scope: Draft A override then B/account/branch switch cannot refresh/convert with the stale producer selection.

### B29 — W4: Reminder/shared note identity

Findings: **S10-C5**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Route and shared parent identity; one shared note fix covers its callers.

Expected existing report-linked sites:

- [desktop/src/renderer/App.tsx](../../desktop/src/renderer/App.tsx)
- [desktop/src/renderer/features/operational/NotesSection.tsx](../../desktop/src/renderer/features/operational/NotesSection.tsx)
- [desktop/src/renderer/features/operational/ReminderPages.tsx](../../desktop/src/renderer/features/operational/ReminderPages.tsx)

Regression scope: Reminder A/B and notes parent A/B with open dialogs, failed/late loads cannot save/complete/cancel/archive the wrong displayed context.

### B30 — W5: Branch financial report attribution

Findings: **S6-C1**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: All affected scoped report queries/headlines/CSV; keep opening attribution policy explicit.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/financial/application/FinancialLedgerService.java](../../backend/src/main/java/com/halerp/backend/financial/application/FinancialLedgerService.java)
- [backend/src/main/java/com/halerp/backend/report/application/AdvancedReportService.java](../../backend/src/main/java/com/halerp/backend/report/application/AdvancedReportService.java)

Regression scope: Sale/receipt/cash and settlement originals plus reversals reconcile by branch and CSV while org-wide totals remain canonical.

### B31 — W5: Effective operational cash

Findings: **S10-C8**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Original/reversal cash semantics distinct from B30 source scoping.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/financial/persistence/FinancialMovementRepository.java](../../backend/src/main/java/com/halerp/backend/financial/persistence/FinancialMovementRepository.java)
- [backend/src/main/java/com/halerp/backend/report/api/ReportController.java](../../backend/src/main/java/com/halerp/backend/report/api/ReportController.java)
- [backend/src/main/java/com/halerp/backend/report/application/OperationalReportService.java](../../backend/src/main/java/com/halerp/backend/report/application/OperationalReportService.java)

Regression scope: Collection/payment plus same-period cancellation yields zero effective summary and matches canonical cash/dashboard.

### B32 — W5: Financial statement contracts

Findings: **S6-C2;S6-C6;S6-C7**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: All-type enum, authoritative row cancellation eligibility and complete-or-explicit-limit export.

Expected existing report-linked sites:

- [desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx](../../desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx)
- [desktop/src/renderer/features/currentAccounts/components/FinancialMovementTable.tsx](../../desktop/src/renderer/features/currentAccounts/components/FinancialMovementTable.tsx)
- [desktop/src/renderer/features/currentAccounts/format.ts](../../desktop/src/renderer/features/currentAccounts/format.ts)
- [desktop/src/renderer/features/currentAccounts/types.ts](../../desktop/src/renderer/features/currentAccounts/types.ts)
- [desktop/src/renderer/features/treasury/TreasuryStatementSection.tsx](../../desktop/src/renderer/features/treasury/TreasuryStatementSection.tsx)

Regression scope: All opening/settlement/reversal movement types render/filter/export without altering balances. | Original with off-page/filtered reversal has no cancel action; direct repeat remains rejected. | 10,001+ rows export completely or produce an explicit incomplete/limit error without a misleading full-period CSV.

### B33 — W5: Audit frontend action coverage

Findings: **S10-C2**. Migration: No. Implementation risk: Low. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Current enums and unknown-value fallback; no historical row rewrite.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/audit/domain/AuditAction.java](../../backend/src/main/java/com/halerp/backend/audit/domain/AuditAction.java)
- [desktop/src/renderer/features/audit/AuditPage.tsx](../../desktop/src/renderer/features/audit/AuditPage.tsx)
- [desktop/src/renderer/features/audit/presentation.ts](../../desktop/src/renderer/features/audit/presentation.ts)

Regression scope: Every backend audit action plus unknown future value renders and filters without crashing.

### B34 — W5: Settlement validation/audit

Findings: **S7-C3;S7-C4**. Migration: No. Implementation risk: Medium. Prerequisites: B01. Purpose: Typed expected errors and transaction-bound draft input audit using approved metadata.

Expected existing report-linked sites:

- [AGENTS.md](../../AGENTS.md)
- [backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java](../../backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java)
- [backend/src/main/java/com/halerp/backend/settlement/domain/ProducerConsignmentSettlement.java](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerConsignmentSettlement.java)
- [backend/src/main/java/com/halerp/backend/shared/api/GlobalExceptionHandler.java](../../backend/src/main/java/com/halerp/backend/shared/api/GlobalExceptionHandler.java)
- [desktop/src/renderer/features/settlement/SettlementPages.tsx](../../desktop/src/renderer/features/settlement/SettlementPages.tsx)
- [docs/domain/TRADER_COMMISSION_AGENT_ANALYSIS.md](../../docs/domain/TRADER_COMMISSION_AGENT_ANALYSIS.md)

Regression scope: Zero/net-negative confirmation and invalid commission/deduction produce controlled errors with no partial claim/ledger changes. | Update/recalc/remove record trusted actor and changed inputs once; failed mutation commits neither data nor audit.

### B35 — W5: Opening correction explanation

Findings: **S10-C9**. Migration: Conditional. Implementation risk: Low. Prerequisites: B01. Purpose: Bounded reason evidence, preserving strict untouched-stock reversal.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/onboarding/api/dto/OpeningCorrectionRequest.java](../../backend/src/main/java/com/halerp/backend/onboarding/api/dto/OpeningCorrectionRequest.java)
- [backend/src/main/java/com/halerp/backend/onboarding/application/OpeningCorrectionService.java](../../backend/src/main/java/com/halerp/backend/onboarding/application/OpeningCorrectionService.java)
- [backend/src/main/java/com/halerp/backend/onboarding/domain/OpeningInventoryRecord.java](../../backend/src/main/java/com/halerp/backend/onboarding/domain/OpeningInventoryRecord.java)

Regression scope: Untouched opening correction preserves actor/date/reason; consumed stock rejects and repeat compensation is prevented.

### B36 — W5: Subscription formatter

Findings: **S10-C10**. Migration: Yes. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: New forward width-safe function; existing refs and sequence unchanged.

Expected existing report-linked sites:

- [backend/src/main/resources/db/migration/V35__subscription_bank_transfer_orders.sql](../../backend/src/main/resources/db/migration/V35__subscription_bank_transfer_orders.sql)

Regression scope: 999999/1000000 and later counters generate distinct intact references, existing references remain unchanged.

### B37 — W5: Business/admin pagination

Findings: **S3-C3;S10-C6;S10-C7**. Migration: No. Implementation risk: Low. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Separate consignment/reminder/subscription paging sites, not a shared backend defect.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/consignment/application/ConsignmentReceiptService.java](../../backend/src/main/java/com/halerp/backend/consignment/application/ConsignmentReceiptService.java)
- [desktop/src/renderer/features/operational/ReminderPages.tsx](../../desktop/src/renderer/features/operational/ReminderPages.tsx)
- [desktop/src/renderer/features/platform/PlatformSubscriptionOrdersPage.tsx](../../desktop/src/renderer/features/platform/PlatformSubscriptionOrdersPage.tsx)
- [desktop/src/renderer/features/platform/api.ts](../../desktop/src/renderer/features/platform/api.ts)
- [desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx](../../desktop/src/renderer/features/receiving/ConsignmentReceiptPages.tsx)

Regression scope: More than 100 matching receipts are reachable with accurate counts and filter resets. | More than25 reminders advance next/previous; real filter changes reset to page zero. | More than25 platform orders remain discoverable/downloadable across pages.

### B38 — W5: HKS read/proof UI ordering

Findings: **S8-C7;S8-C8**. Migration: No. Implementation risk: Low. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Result/attempt keys and export context without changing backend retry proof.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java](../../backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java)
- [desktop/src/renderer/features/hks/HksNotificationQueuePage.tsx](../../desktop/src/renderer/features/hks/HksNotificationQueuePage.tsx)
- [desktop/src/renderer/features/hks/HksReadOnlyPage.tsx](../../desktop/src/renderer/features/hks/HksReadOnlyPage.tsx)

Regression scope: A/B delayed attempt histories never display or authorize UI retry from another notification proof. | Account/query A to B with late A response cannot replace B or relabel A export as B.

### B39 — W5: Transfer selector error recovery

Findings: **S6-C8**. Migration: No. Implementation risk: Low. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Visible loading/error/retry for account choices.

Expected existing report-linked sites:

- [desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx](../../desktop/src/renderer/features/treasury/TreasuryTransferPages.tsx)

Regression scope: Failed account lookup is retryable and cannot appear as an empty successful account list.

### B40 — W6: User access/password presentation

Findings: **1:C2;1:C5**. Migration: No. Implementation risk: Low. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Effective branches and password feedback; keep backend policy authoritative.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/shared/validation/PasswordPolicy.java](../../backend/src/main/java/com/halerp/backend/shared/validation/PasswordPolicy.java)
- [backend/src/main/java/com/halerp/backend/user/application/UserService.java](../../backend/src/main/java/com/halerp/backend/user/application/UserService.java)
- [desktop/src/renderer/features/users/NewUserPage.tsx](../../desktop/src/renderer/features/users/NewUserPage.tsx)
- [desktop/src/renderer/features/users/UserDetailPage.tsx](../../desktop/src/renderer/features/users/UserDetailPage.tsx)
- [desktop/src/renderer/features/users/UsersListPage.tsx](../../desktop/src/renderer/features/users/UsersListPage.tsx)
- [desktop/src/renderer/shared/validation.ts](../../desktop/src/renderer/shared/validation.ts)

Regression scope: Deactivate an assigned branch/company; list, detail and me agree on effective access without deleting assignments. | Unicode byte-boundary, common/sequence/control and minimum-length fixtures produce matching client/server feedback.

### B41 — W6: Missing security audit

Findings: **1:C3**. Migration: No. Implementation risk: Low. Prerequisites: B01. Purpose: Tenant active/platform password events; trusted metadata, no credentials.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/auth/application/AuthService.java](../../backend/src/main/java/com/halerp/backend/auth/application/AuthService.java)
- [backend/src/main/java/com/halerp/backend/organization/api/OrganizationController.java](../../backend/src/main/java/com/halerp/backend/organization/api/OrganizationController.java)
- [backend/src/main/java/com/halerp/backend/organization/application/OrganizationService.java](../../backend/src/main/java/com/halerp/backend/organization/application/OrganizationService.java)

Regression scope: Each authorized active/password change records one trusted actor/transition; rejected changes record no false success.

### B42 — W6: Bounded login limiter

Findings: **1:C4**. Migration: No. Implementation risk: Medium. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Admission/cleanup bound with effective aggregate throttling.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/auth/application/LoginAttemptLimiter.java](../../backend/src/main/java/com/halerp/backend/auth/application/LoginAttemptLimiter.java)

Regression scope: More than the configured fresh-key capacity under parallel failures stays bounded and retains rejection protection.

### B43 — W6: Party/risk form normalization

Findings: **2:C2;2:C3;2:C5**. Migration: No. Implementation risk: Low. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Producer risk presentation, hidden identity clearing and risk baseline.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/customer/api/dto/CreateCustomerRequest.java](../../backend/src/main/java/com/halerp/backend/customer/api/dto/CreateCustomerRequest.java)
- [backend/src/main/java/com/halerp/backend/producer/api/dto/CreateProducerRequest.java](../../backend/src/main/java/com/halerp/backend/producer/api/dto/CreateProducerRequest.java)
- [backend/src/main/java/com/halerp/backend/producer/api/dto/ProducerResponse.java](../../backend/src/main/java/com/halerp/backend/producer/api/dto/ProducerResponse.java)
- [desktop/src/renderer/features/definitions/CustomerRiskPanel.tsx](../../desktop/src/renderer/features/definitions/CustomerRiskPanel.tsx)
- [desktop/src/renderer/features/definitions/PartyPages.tsx](../../desktop/src/renderer/features/definitions/PartyPages.tsx)
- [desktop/src/renderer/features/parties/PartySelector.tsx](../../desktop/src/renderer/features/parties/PartySelector.tsx)

Regression scope: Producer options show no fabricated risk; customer WARNING/BLOCKED remain visible. | Switch individual/company types with old invalid identity; only the visible applicable identity is submitted. | Cancel edits, reopen, set NORMAL and reopen again: values reflect the server baseline.

### B44 — W6: Commercial UX/preview contract

Findings: **2:C4;2:C6;2:C7**. Migration: No. Implementation risk: Low. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Manual chip eligibility/guidance and preview amount bound; production calculation unchanged.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/commercial/api/dto/CommercialRulePreviewRequest.java](../../backend/src/main/java/com/halerp/backend/commercial/api/dto/CommercialRulePreviewRequest.java)
- [backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeDefinitionService.java](../../backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeDefinitionService.java)
- [backend/src/main/java/com/halerp/backend/commercial/application/ManualCommercialRuleService.java](../../backend/src/main/java/com/halerp/backend/commercial/application/ManualCommercialRuleService.java)
- [backend/src/main/java/com/halerp/backend/sale/api/dto/CreateSaleItemRequest.java](../../backend/src/main/java/com/halerp/backend/sale/api/dto/CreateSaleItemRequest.java)
- [backend/src/main/java/com/halerp/backend/sale/application/SaleService.java](../../backend/src/main/java/com/halerp/backend/sale/application/SaleService.java)
- [desktop/src/renderer/features/definitions/CommercialRulePages.tsx](../../desktop/src/renderer/features/definitions/CommercialRulePages.tsx)
- [desktop/src/renderer/features/receiving/components/GoodsReceiptForm.tsx](../../desktop/src/renderer/features/receiving/components/GoodsReceiptForm.tsx)
- [desktop/src/renderer/features/sales/components/SaleForm.tsx](../../desktop/src/renderer/features/sales/components/SaleForm.tsx)

Regression scope: Expired/inactive persisted chip can be removed but cannot be re-added; valid choices remain usable. | Clone/manual guidance describes the actual immutable terms and available new-rule path. | Valid base above the old preview ceiling produces the same signed rounded effects as production.

### B45 — W6: Scoped inventory drill-down

Findings: **S4-C6**. Migration: No. Implementation risk: Low. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Carry authorized branch from summary to detail.

Expected existing report-linked sites:

- [desktop/src/renderer/features/inventory/InventoryOperationSummaryPage.tsx](../../desktop/src/renderer/features/inventory/InventoryOperationSummaryPage.tsx)
- [desktop/src/renderer/features/inventory/InventoryProductDetailPage.tsx](../../desktop/src/renderer/features/inventory/InventoryProductDetailPage.tsx)

Regression scope: Summary branch B with global branch A opens detail/history scoped to B.

### B46 — W6: Settlement UI roles/price

Findings: **S7-C5;S7-C6**. Migration: No. Implementation risk: Low. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Role-appropriate current-account links/actions and four-decimal unit price.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/settlement/api/ProducerSettlementController.java](../../backend/src/main/java/com/halerp/backend/settlement/api/ProducerSettlementController.java)
- [backend/src/main/java/com/halerp/backend/settlement/domain/ProducerSettlementLine.java](../../backend/src/main/java/com/halerp/backend/settlement/domain/ProducerSettlementLine.java)
- [desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx](../../desktop/src/renderer/features/currentAccounts/components/AccountDetailPage.tsx)
- [desktop/src/renderer/features/settlement/SettlementPages.tsx](../../desktop/src/renderer/features/settlement/SettlementPages.tsx)
- [desktop/src/renderer/shared/format.ts](../../desktop/src/renderer/shared/format.ts)
- [docs/review-stage-6/README.md](../../docs/review-stage-6/README.md)

Regression scope: Manager/cashier sees no unusable settlement entry/actions; ORG_ADMIN retains the complete flow. | Four-decimal price and fractional allocation display reconcile visibly to stored gross under approved rounding policy.

### B47 — W6: E-document admin history

Findings: **S9-C6**. Migration: No. Implementation risk: Low. Prerequisites: none beyond agreed contract and safety conditions. Purpose: Document-type/status-aware history, descriptions and supported actions.

Expected existing report-linked sites:

- [backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java](../../backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java)
- [desktop/src/renderer/features/einvoice/EInvoiceTestPage.tsx](../../desktop/src/renderer/features/einvoice/EInvoiceTestPage.tsx)

Regression scope: Mixed EFATURA/EARSIV/CANCELLED fixtures have correct labels/type-appropriate actions.
