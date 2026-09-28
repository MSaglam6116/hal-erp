# Stage 8 files actually reviewed

Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.

Checked entries mean completed full-file static inspection. Discovery, searches and supporting excerpts grant no full-file credit. No runtime, provider, legal or database behavior was exercised. Stages 0–7 are unchanged.

**221 newly reviewed files**: 203 backend Java, 5 desktop, 3 stored WSDL resources and 10 HKS SQL migrations. **13,201 full-file physical source lines**. All pending entries in B079–B097 and B154–B156, all three HKS WSDLs in B241, and V40–V49 are covered. Mixed runtime configuration receives only HKS context credit.

1341 lines in these newly credited full files were consulted partially in earlier stages; their first full-file credit is Stage 8.

| Review group | Newly reviewed | Full-file physical lines |
| --- | ---: | ---: |
| backend/hks/api | 59 | 1118 |
| backend/hks/application | 33 | 3863 |
| backend/hks/configuration | 3 | 115 |
| backend/hks/domain | 47 | 2846 |
| backend/hks/integration | 41 | 1860 |
| backend/hks/persistence | 20 | 532 |
| desktop/hks/API client | 1 | 54 |
| desktop/hks/page | 3 | 561 |
| desktop/hks/types | 1 | 66 |
| migration | 10 | 1786 |
| runtime resource | 3 | 400 |

## backend/hks/api

- [x] `backend/src/main/java/com/halerp/backend/hks/api/HksAccountController.java` — B079; 42 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/HksIncomingController.java` — B079; 98 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/HksKunyeAllocationController.java` — B079; 46 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/HksKunyeController.java` — B079; 36 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/HksLotAssociationController.java` — B079; 49 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/HksNotificationController.java` — B079; 67 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/HksProductMappingController.java` — B079; 32 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/HksReadQueryController.java` — B079; 23 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/HksReferenceController.java` — B079; 28 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/HksRusumAssessmentController.java` — B079; 64 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/HksWorkplaceMappingController.java` — B079; 46 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/CancelInboundShipmentRequest.java` — B079; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/ConvertInboundShipmentRequest.java` — B080; 8 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/CorrectHksLotAssociationRequest.java` — B080; 11 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/CreateHksAccountRequest.java` — B080; 13 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/CreateHksKunyeAllocationRequest.java` — B080; 12 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/CreateHksLotAssociationRequest.java` — B080; 12 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/CreateHksNotificationRequest.java` — B080; 18 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/CreateHksProductMappingRequest.java` — B080; 10 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/CreateHksRusumNotificationTypeClassificationRequest.java` — B080; 9 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/CreateHksWorkplaceMappingRequest.java` — B080; 13 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/CreateInboundShipmentDraftRequest.java` — B080; 15 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksAccountResponse.java` — B080; 16 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksConnectionHealthResponse.java` — B080; 10 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksCredentialsRequest.java` — B081; 14 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksIncomingImportRequest.java` — B081; 10 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksIncomingImportResponse.java` — B081; 9 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksIncomingObservationResponse.java` — B081; 13 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksKunyeAllocationResponse.java` — B081; 14 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksKunyeResponse.java` — B081; 16 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksLotAssociationResponse.java` — B081; 14 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksNotificationActionRequest.java` — B081; 6 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksNotificationHistoryResponse.java` — B081; 17 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksNotificationResponse.java` — B081; 25 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksProductMappingResponse.java` — B081; 12 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksQueryRowResponse.java` — B081; 8 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksQueryValueResponse.java` — B082; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksReadQueryRequest.java` — B082; 8 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksReadQueryResponse.java` — B082; 13 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksReconciliationAttemptResponse.java` — B082; 17 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksReferenceEntryResponse.java` — B082; 8 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksReferenceSyncRequest.java` — B082; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksReferenceSyncResponse.java` — B082; 13 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksRusumAssessmentResponse.java` — B082; 46 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksRusumNotificationTypeClassificationResponse.java` — B082; 17 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksSubmissionAttemptResponse.java` — B082; 21 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksWorkplaceMappingResponse.java` — B082; 15 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/HksWriteRuntimeStatusResponse.java` — B082; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/InboundShipmentDraftResponse.java` — B083; 18 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/InboundShipmentLineResponse.java` — B083; 15 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/ReleaseHksKunyeAllocationRequest.java` — B083; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/ReleaseHksLotAssociationRequest.java` — B083; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/ResolveInboundShipmentRequest.java` — B083; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/ReverseHksKunyeAllocationRequest.java` — B083; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/UpdateHksAccountEnabledRequest.java` — B083; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/UpdateHksAccountModeRequest.java` — B083; 10 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/UpdateHksAccountRequest.java` — B083; 10 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/VerifyHksWorkplaceRequest.java` — B083; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/api/dto/VerifyInboundShipmentLineRequest.java` — B083; 17 lines.

## backend/hks/application

- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksAccountService.java` — B084; 137 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksConfigurationConflictException.java` — B084; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksConnectionHealthService.java` — B084; 39 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksDispatchTransactions.java` — B084; 300 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksHealthStateWriter.java` — B084; 44 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksIncomingImportService.java` — B084; 61 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksIncomingObservationWriter.java` — B084; 158 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksInvalidRequestException.java` — B084; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksKunyeAllocationService.java` — B084; 396 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksKunyeService.java` — B084; 161 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksLotAssociationService.java` — B084; 257 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksModeConfirmationException.java` — B084; 6 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java` — B085; 334 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksProductMappingService.java` — B085; 113 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksReadAuditService.java` — B085; 26 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksReadQueryService.java` — B085; 107 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksReadQueryType.java` — B085; 19 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksReconciliationService.java` — B085; 121 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksReconciliationTransactions.java` — B085; 73 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksReferenceCacheWriter.java` — B085; 112 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksReferenceService.java` — B085; 102 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksResourceNotFoundException.java` — B085; 6 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksRusumAssessmentService.java` — B085; 143 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksRusumCalculationService.java` — B085; 250 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksSubmissionScheduler.java` — B086; 21 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksSubmissionWorker.java` — B086; 60 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksWorkplaceMappingService.java` — B086; 138 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksWorkplaceVerificationService.java` — B086; 54 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/InboundShipmentEnrichmentService.java` — B086; 49 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/InboundShipmentWorkflowService.java` — B086; 462 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/port/HksCommandGateway.java` — B086; 38 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/port/HksQueryGateway.java` — B086; 48 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/application/port/HksReferenceGateway.java` — B086; 18 lines.

## backend/hks/configuration

- [x] `backend/src/main/java/com/halerp/backend/hks/application/HksSchedulingConfiguration.java` — B087; 8 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksTransportProperties.java` — B087; 54 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteProperties.java` — B087; 53 lines.

## backend/hks/domain

- [x] `backend/src/main/java/com/halerp/backend/hks/domain/EncryptedHksCredentials.java` — B088; 22 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/EncryptedHksSubmissionPayload.java` — B088; 20 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksAccount.java` — B088; 108 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksAccountHealthStatus.java` — B088; 4 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksAccountMode.java` — B088; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksDeliveryCertainty.java` — B088; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksIncomingObservation.java` — B088; 155 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksIncomingSourceRole.java` — B088; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksKunye.java` — B088; 244 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksKunyeAllocation.java` — B088; 159 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksKunyeAllocationLotBinding.java` — B088; 71 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksKunyeAllocationStatus.java` — B088; 14 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksKunyeStatus.java` — B089; 11 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksLotAssociation.java` — B089; 140 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksLotAssociationStatus.java` — B089; 8 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksNotification.java` — B089; 292 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksNotificationPayload.java` — B089; 103 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksNotificationSourceType.java` — B089; 15 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksNotificationStatus.java` — B089; 13 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksNotificationStatusHistory.java` — B089; 47 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksProductMapping.java` — B089; 67 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksProductMappingStatus.java` — B089; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksReconciliationAttempt.java` — B089; 46 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksReconciliationDecision.java` — B089; 10 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksReferenceEntry.java` — B090; 74 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksReferenceSyncState.java` — B090; 60 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksReferenceSyncStatus.java` — B090; 8 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksRemoteVerificationStatus.java` — B090; 9 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksRusumAssessment.java` — B090; 282 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksRusumAssessmentStatus.java` — B090; 26 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksRusumNotificationTypeClassification.java` — B090; 74 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksRusumOutcome.java` — B090; 19 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksRusumRateSchedule.java` — B090; 85 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksRusumSaleLocation.java` — B090; 12 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksRusumTransactionClassification.java` — B090; 25 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksSubmissionAttempt.java` — B090; 101 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksSubmissionOutcome.java` — B091; 16 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksWorkplaceMapping.java` — B091; 102 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/HksWorkplaceVerificationStatus.java` — B091; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/InboundDiscrepancyReason.java` — B091; 12 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/InboundReceiptType.java` — B091; 6 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/InboundResolutionStatus.java` — B091; 8 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/InboundShipmentDraft.java` — B091; 166 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/InboundShipmentLine.java` — B091; 134 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/InboundShipmentSource.java` — B091; 35 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/InboundShipmentStatus.java` — B091; 10 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/domain/InboundVerificationStatus.java` — B091; 6 lines.

## backend/hks/integration

- [x] `backend/src/main/java/com/halerp/backend/hks/integration/contract/HksOperation.java` — B092; 73 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/contract/HksOperationBlockedException.java` — B092; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/contract/HksOperationClassification.java` — B092; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/contract/HksOperationGuard.java` — B092; 26 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/contract/HksService.java` — B092; 28 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/security/AesGcmSecretCipher.java` — B092; 58 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/security/EnvironmentHksKeyProvider.java` — B092; 44 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/security/EnvironmentHksSubmissionPayloadKeyProvider.java` — B092; 44 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/security/HksCredentialVault.java` — B092; 57 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/security/HksCredentials.java` — B092; 11 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/security/HksKeyMaterial.java` — B092; 22 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/security/HksKeyProvider.java` — B092; 6 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/security/HksKeyUnavailableException.java` — B093; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/security/HksSubmissionPayloadCipher.java` — B093; 65 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/security/HksSubmissionPayloadKeyProvider.java` — B093; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/security/HksSubmissionPayloadVault.java` — B093; 55 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/security/SecretCipher.java` — B093; 8 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksBildirimKaydetRequestMapper.java` — B093; 89 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksBildirimKaydetResponseParser.java` — B093; 158 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksFailureCategory.java` — B093; 14 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksHttpExchange.java` — B093; 9 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksIntegrationException.java` — B093; 27 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksReadOnlySoapClient.java` — B093; 52 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksReadOnlyTransport.java` — B093; 46 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksResponseSchema.java` — B094; 62 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapCommandGateway.java` — B094; 23 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapElement.java` — B094; 24 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapEnvelopeWriter.java` — B094; 89 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapGatewayAdapter.java` — B094; 89 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapRequest.java` — B094; 13 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapRequestFactory.java` — B094; 103 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapResponse.java` — B094; 28 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapResponseParser.java` — B094; 200 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksTransportResponse.java` — B094; 10 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteException.java` — B094; 30 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteHttpExchange.java` — B094; 9 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteOperationGuard.java` — B095; 12 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteSoapClient.java` — B095; 71 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteTransport.java` — B095; 54 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/JdkHksHttpExchange.java` — B095; 56 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/integration/soap/JdkHksWriteHttpExchange.java` — B095; 69 lines.

## backend/hks/persistence

- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksAccountRepository.java` — B096; 19 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksIncomingObservationRepository.java` — B096; 33 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksKunyeAllocationLotBindingRepository.java` — B096; 64 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksKunyeAllocationRepository.java` — B096; 44 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksKunyeRepository.java` — B096; 27 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksLotAssociationRepository.java` — B096; 53 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksNotificationRepository.java` — B096; 58 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksNotificationStatusHistoryRepository.java` — B096; 10 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksProductMappingRepository.java` — B096; 18 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksReconciliationAttemptRepository.java` — B096; 10 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksReferenceEntryRepository.java` — B096; 19 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksReferenceSyncStateRepository.java` — B096; 20 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksRusumAssessmentRepository.java` — B097; 28 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksRusumNotificationTypeClassificationRepository.java` — B097; 15 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksRusumRateScheduleRepository.java` — B097; 24 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksSubmissionAttemptRepository.java` — B097; 20 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/HksWorkplaceMappingRepository.java` — B097; 22 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/InboundShipmentDraftRepository.java` — B097; 20 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/InboundShipmentLineRepository.java` — B097; 17 lines.
- [x] `backend/src/main/java/com/halerp/backend/hks/persistence/InboundShipmentSourceRepository.java` — B097; 11 lines.

## desktop/hks/API client

- [x] `desktop/src/renderer/features/hks/api.ts` — B154; 54 lines.

## desktop/hks/page

- [x] `desktop/src/renderer/features/hks/HksIncomingPage.tsx` — B155; 196 lines.
- [x] `desktop/src/renderer/features/hks/HksNotificationQueuePage.tsx` — B155; 149 lines.
- [x] `desktop/src/renderer/features/hks/HksReadOnlyPage.tsx` — B155; 216 lines.

## desktop/hks/types

- [x] `desktop/src/renderer/features/hks/types.ts` — B156; 66 lines.

## migration

- [x] `backend/src/main/resources/db/migration/V40__hks_phase_1_domain_foundation.sql` — B235; 303 lines.
- [x] `backend/src/main/resources/db/migration/V41__hks_phase_2_read_only_core.sql` — B235; 145 lines.
- [x] `backend/src/main/resources/db/migration/V42__hks_phase_3_incoming_goods.sql` — B235; 310 lines.
- [x] `backend/src/main/resources/db/migration/V43__hks_phase_4_durable_write_pipeline.sql` — B236; 332 lines.
- [x] `backend/src/main/resources/db/migration/V44__hks_phase_5a_kunye_domain_foundation.sql` — B236; 81 lines.
- [x] `backend/src/main/resources/db/migration/V45__hks_phase_5b_lot_association.sql` — B236; 76 lines.
- [x] `backend/src/main/resources/db/migration/V46__hks_phase_5c_kunye_allocation.sql` — B236; 90 lines.
- [x] `backend/src/main/resources/db/migration/V47__hks_phase_5c_kunye_allocation_lot_binding.sql` — B236; 71 lines.
- [x] `backend/src/main/resources/db/migration/V48__hks_phase_5d_sale_notification_source.sql` — B236; 125 lines.
- [x] `backend/src/main/resources/db/migration/V49__hks_phase_5e_rusum_assessment.sql` — B236; 253 lines.

## runtime resource

- [x] `backend/src/main/resources/hks/wsdl/BildirimService.wsdl` — B241; 242 lines.
- [x] `backend/src/main/resources/hks/wsdl/GenelService.wsdl` — B241; 1 lines.
- [x] `backend/src/main/resources/hks/wsdl/UrunService.wsdl` — B241; 157 lines.

## Partial/context coverage

**754 unique physical context lines**: 14 previously reviewed files / 691 lines, and 4 pending boundary files / 63 lines. Inclusive merged ranges and purposes are in [context-files.csv](context-files.csv). Previously reviewed files receive no new credit. Pending boundary files remain NOT_REVIEWED, even when a short supporting file was read entirely.

HKS-specific Java configuration is fully inspected. Only the HKS block of mixed application.yaml was consulted; unrelated mixed configuration and application-prod.yaml remain for their inventory batches. Later V50/V52 mention HKS patterns but do not alter HKS tables; only those references were read. No full e-invoice review began.

All WSDL text was inspected in complete, nonoverlapping character chunks to avoid truncating minified schemas. Physical counts remain BildirimService 242, GenelService 1 and UrunService 157 lines; readability breaks are not counted as new lines. [xml-read-events.jsonl](xml-read-events.jsonl) records the character coverage and original hashes. The external schema import described by GenelService was not fetched.

**163 supporting business-document lines**, excluded from production totals and coverage:

- `docs/domain/HKS_KUNYE_MODEL.md` — 151-211 (61 lines).
- `docs/domain/HKS_TARGET_ARCHITECTURE.md` — 313-332;425-439;455-474 (55 lines).
- `docs/domain/REGULATORY_ASSUMPTIONS.md` — 94-140 (47 lines).

Counts include physical blanks/comments and long statements. SHA-256 identifies each inspected source. Raw read events alone do not declare review completion: truncated output was reread in smaller sections before ledger credit; rereads and searches do not inflate counts. Administrative reads of Stage 0–7 records are excluded.

**Cumulative: 840 / 1107 fully reviewed; 267 NOT_REVIEWED.** [coverage-checklist.csv](coverage-checklist.csv) preserves every Stage 0 identity/batch and Stage 1–7 field; only Stage 8 full inspections advance cumulative_state. [reviewed-files.csv](reviewed-files.csv) contains only this Stage’s new credit.
