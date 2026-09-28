# Backend inventory

Declaration discovery and endpoint wiring only; no implementation has been reviewed. `backend-files.csv` enumerates every production Java file; `java-declarations.csv` includes nested declarations. Package placement determines layer; support means no named architectural layer in the path.

| Module | Api | Application | Domain | Persistence | Integration | Security | Configuration | Support | Total |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| (bootstrap) | 0 | 0 | 0 | 0 | 0 | 0 | 1 | 0 | 1 |
| audit | 2 | 3 | 3 | 1 | 0 | 0 | 0 | 0 | 9 |
| auth | 6 | 4 | 0 | 0 | 0 | 0 | 0 | 0 | 10 |
| businessnumber | 1 | 0 | 0 | 1 | 0 | 0 | 0 | 0 | 2 |
| commercial | 13 | 12 | 10 | 5 | 0 | 0 | 0 | 0 | 40 |
| consignment | 6 | 4 | 3 | 2 | 0 | 0 | 0 | 0 | 15 |
| customer | 6 | 5 | 4 | 2 | 0 | 0 | 0 | 0 | 17 |
| dashboard | 3 | 1 | 0 | 1 | 0 | 0 | 0 | 0 | 5 |
| einvoice | 15 | 11 | 7 | 4 | 27 | 0 | 1 | 0 | 65 |
| financial | 9 | 12 | 8 | 7 | 0 | 0 | 0 | 0 | 36 |
| hks | 59 | 33 | 47 | 20 | 41 | 0 | 3 | 0 | 203 |
| inventory | 17 | 12 | 14 | 14 | 0 | 0 | 0 | 0 | 57 |
| onboarding | 8 | 11 | 8 | 3 | 0 | 0 | 0 | 0 | 30 |
| operational | 12 | 8 | 7 | 4 | 0 | 0 | 0 | 0 | 31 |
| organization | 11 | 10 | 5 | 3 | 0 | 0 | 0 | 0 | 29 |
| platform | 18 | 9 | 5 | 4 | 0 | 0 | 0 | 0 | 36 |
| producer | 4 | 2 | 2 | 1 | 0 | 0 | 0 | 0 | 9 |
| product | 12 | 14 | 5 | 3 | 0 | 0 | 0 | 0 | 34 |
| receiving | 6 | 13 | 3 | 2 | 0 | 0 | 0 | 0 | 24 |
| report | 4 | 6 | 0 | 1 | 0 | 0 | 0 | 0 | 11 |
| sale | 8 | 13 | 4 | 4 | 0 | 0 | 0 | 0 | 29 |
| settlement | 9 | 4 | 5 | 3 | 0 | 0 | 0 | 0 | 21 |
| shared | 4 | 2 | 1 | 0 | 0 | 9 | 3 | 7 | 26 |
| subscription | 12 | 8 | 8 | 3 | 0 | 0 | 0 | 0 | 31 |
| support | 1 | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 2 |
| treasury | 11 | 8 | 7 | 4 | 0 | 0 | 0 | 0 | 30 |
| user | 7 | 7 | 3 | 2 | 0 | 0 | 0 | 0 | 19 |

## (bootstrap)

| Layer | File | Declarations |
| --- | --- | --- |
| configuration | backend/src/main/java/com/halerp/backend/BackendApplication.java | class BackendApplication |

## audit

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/audit/api/AuditController.java | class AuditController |
| api | backend/src/main/java/com/halerp/backend/audit/api/dto/AuditEventResponse.java | record AuditEventResponse |
| application | backend/src/main/java/com/halerp/backend/audit/application/AuditQueryService.java | class AuditQueryService |
| application | backend/src/main/java/com/halerp/backend/audit/application/AuditService.java | class AuditService |
| application | backend/src/main/java/com/halerp/backend/audit/application/InvalidAuditFilterException.java | class InvalidAuditFilterException |
| domain | backend/src/main/java/com/halerp/backend/audit/domain/AuditAction.java | enum AuditAction |
| domain | backend/src/main/java/com/halerp/backend/audit/domain/AuditEntityType.java | enum AuditEntityType |
| domain | backend/src/main/java/com/halerp/backend/audit/domain/AuditEvent.java | class AuditEvent |
| persistence | backend/src/main/java/com/halerp/backend/audit/persistence/AuditEventRepository.java | interface AuditEventRepository |

## auth

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/auth/api/AuthController.java | class AuthController |
| api | backend/src/main/java/com/halerp/backend/auth/api/dto/ChangePasswordRequest.java | record ChangePasswordRequest |
| api | backend/src/main/java/com/halerp/backend/auth/api/dto/LoginRequest.java | record LoginRequest |
| api | backend/src/main/java/com/halerp/backend/auth/api/dto/LoginResponse.java | record LoginResponse |
| api | backend/src/main/java/com/halerp/backend/auth/api/dto/PlatformLoginRequest.java | record PlatformLoginRequest |
| api | backend/src/main/java/com/halerp/backend/auth/api/dto/SessionUserResponse.java | record SessionUserResponse |
| application | backend/src/main/java/com/halerp/backend/auth/application/AuthService.java | class AuthService |
| application | backend/src/main/java/com/halerp/backend/auth/application/InvalidCredentialsException.java | class InvalidCredentialsException |
| application | backend/src/main/java/com/halerp/backend/auth/application/LoginAttemptLimiter.java | class LoginAttemptLimiter; class Entry |
| application | backend/src/main/java/com/halerp/backend/auth/application/TooManyLoginAttemptsException.java | class TooManyLoginAttemptsException |

## businessnumber

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/businessnumber/api/ServerNumberedRequest.java | interface ServerNumberedRequest |
| persistence | backend/src/main/java/com/halerp/backend/businessnumber/persistence/BusinessReferenceRepository.java | class BusinessReferenceRepository; record Key |

## commercial

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/commercial/api/CommercialChargeDefinitionController.java | class CommercialChargeDefinitionController |
| api | backend/src/main/java/com/halerp/backend/commercial/api/dto/CloneCommercialChargeDefinitionRequest.java | record CloneCommercialChargeDefinitionRequest |
| api | backend/src/main/java/com/halerp/backend/commercial/api/dto/CommercialChargeDefinitionResponse.java | record CommercialChargeDefinitionResponse |
| api | backend/src/main/java/com/halerp/backend/commercial/api/dto/CommercialRuleOverlapResponse.java | record CommercialRuleOverlapResponse |
| api | backend/src/main/java/com/halerp/backend/commercial/api/dto/CommercialRulePreviewItemResponse.java | record CommercialRulePreviewItemResponse |
| api | backend/src/main/java/com/halerp/backend/commercial/api/dto/CommercialRulePreviewRequest.java | record CommercialRulePreviewRequest |
| api | backend/src/main/java/com/halerp/backend/commercial/api/dto/CommercialRulePreviewResponse.java | record CommercialRulePreviewResponse |
| api | backend/src/main/java/com/halerp/backend/commercial/api/dto/CreateCommercialChargeDefinitionRequest.java | record CreateCommercialChargeDefinitionRequest |
| api | backend/src/main/java/com/halerp/backend/commercial/api/dto/ExpireCommercialChargeDefinitionRequest.java | record ExpireCommercialChargeDefinitionRequest |
| api | backend/src/main/java/com/halerp/backend/commercial/api/dto/GoodsReceiptChargeResponse.java | record GoodsReceiptChargeResponse |
| api | backend/src/main/java/com/halerp/backend/commercial/api/dto/SaleChargeResponse.java | record SaleChargeResponse |
| api | backend/src/main/java/com/halerp/backend/commercial/api/dto/SelectableManualCommercialRuleResponse.java | record SelectableManualCommercialRuleResponse |
| api | backend/src/main/java/com/halerp/backend/commercial/api/dto/SelectedManualCommercialRuleResponse.java | record SelectedManualCommercialRuleResponse |
| application | backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeCalculation.java | record CommercialChargeCalculation |
| application | backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeCalculationService.java | class CommercialChargeCalculationService |
| application | backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeDefinitionNotFoundException.java | class CommercialChargeDefinitionNotFoundException |
| application | backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeDefinitionService.java | class CommercialChargeDefinitionService; record Values |
| application | backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeTenantBoundaryException.java | class CommercialChargeTenantBoundaryException |
| application | backend/src/main/java/com/halerp/backend/commercial/application/CommercialRuleResolver.java | class CommercialRuleResolver |
| application | backend/src/main/java/com/halerp/backend/commercial/application/DuplicateCommercialChargeCodeException.java | class DuplicateCommercialChargeCodeException |
| application | backend/src/main/java/com/halerp/backend/commercial/application/InactiveCommercialChargeException.java | class InactiveCommercialChargeException |
| application | backend/src/main/java/com/halerp/backend/commercial/application/InactiveCommercialOrganizationException.java | class InactiveCommercialOrganizationException |
| application | backend/src/main/java/com/halerp/backend/commercial/application/InvalidCommercialChargeConfigurationException.java | class InvalidCommercialChargeConfigurationException |
| application | backend/src/main/java/com/halerp/backend/commercial/application/InvalidManualCommercialRuleSelectionException.java | class InvalidManualCommercialRuleSelectionException |
| application | backend/src/main/java/com/halerp/backend/commercial/application/ManualCommercialRuleService.java | class ManualCommercialRuleService |
| domain | backend/src/main/java/com/halerp/backend/commercial/domain/CommercialBaseType.java | enum CommercialBaseType |
| domain | backend/src/main/java/com/halerp/backend/commercial/domain/CommercialCalculationType.java | enum CommercialCalculationType |
| domain | backend/src/main/java/com/halerp/backend/commercial/domain/CommercialChargeDefinition.java | class CommercialChargeDefinition |
| domain | backend/src/main/java/com/halerp/backend/commercial/domain/CommercialChargeType.java | enum CommercialChargeType |
| domain | backend/src/main/java/com/halerp/backend/commercial/domain/CommercialEffect.java | enum CommercialEffect |
| domain | backend/src/main/java/com/halerp/backend/commercial/domain/CommercialTransactionType.java | enum CommercialTransactionType |
| domain | backend/src/main/java/com/halerp/backend/commercial/domain/GoodsReceiptCharge.java | class GoodsReceiptCharge |
| domain | backend/src/main/java/com/halerp/backend/commercial/domain/GoodsReceiptSelectedCommercialRule.java | class GoodsReceiptSelectedCommercialRule |
| domain | backend/src/main/java/com/halerp/backend/commercial/domain/SaleCharge.java | class SaleCharge |
| domain | backend/src/main/java/com/halerp/backend/commercial/domain/SaleSelectedCommercialRule.java | class SaleSelectedCommercialRule |
| persistence | backend/src/main/java/com/halerp/backend/commercial/persistence/CommercialChargeDefinitionRepository.java | interface CommercialChargeDefinitionRepository |
| persistence | backend/src/main/java/com/halerp/backend/commercial/persistence/GoodsReceiptChargeRepository.java | interface GoodsReceiptChargeRepository |
| persistence | backend/src/main/java/com/halerp/backend/commercial/persistence/GoodsReceiptSelectedCommercialRuleRepository.java | interface GoodsReceiptSelectedCommercialRuleRepository |
| persistence | backend/src/main/java/com/halerp/backend/commercial/persistence/SaleChargeRepository.java | interface SaleChargeRepository |
| persistence | backend/src/main/java/com/halerp/backend/commercial/persistence/SaleSelectedCommercialRuleRepository.java | interface SaleSelectedCommercialRuleRepository |

## consignment

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/consignment/api/ConsignmentReceiptController.java | class ConsignmentReceiptController |
| api | backend/src/main/java/com/halerp/backend/consignment/api/dto/ConsignmentReceiptItemRequest.java | record ConsignmentReceiptItemRequest |
| api | backend/src/main/java/com/halerp/backend/consignment/api/dto/ConsignmentReceiptItemResponse.java | record ConsignmentReceiptItemResponse |
| api | backend/src/main/java/com/halerp/backend/consignment/api/dto/ConsignmentReceiptRequest.java | record ConsignmentReceiptRequest |
| api | backend/src/main/java/com/halerp/backend/consignment/api/dto/ConsignmentReceiptResponse.java | record ConsignmentReceiptResponse |
| api | backend/src/main/java/com/halerp/backend/consignment/api/dto/ReverseConsignmentReceiptRequest.java | record ReverseConsignmentReceiptRequest |
| application | backend/src/main/java/com/halerp/backend/consignment/application/ConsignmentReceiptConflictException.java | class ConsignmentReceiptConflictException |
| application | backend/src/main/java/com/halerp/backend/consignment/application/ConsignmentReceiptNotFoundException.java | class ConsignmentReceiptNotFoundException |
| application | backend/src/main/java/com/halerp/backend/consignment/application/ConsignmentReceiptService.java | class ConsignmentReceiptService |
| application | backend/src/main/java/com/halerp/backend/consignment/application/InvalidConsignmentReceiptStateException.java | class InvalidConsignmentReceiptStateException |
| domain | backend/src/main/java/com/halerp/backend/consignment/domain/ConsignmentReceipt.java | class ConsignmentReceipt |
| domain | backend/src/main/java/com/halerp/backend/consignment/domain/ConsignmentReceiptItem.java | class ConsignmentReceiptItem |
| domain | backend/src/main/java/com/halerp/backend/consignment/domain/ConsignmentReceiptStatus.java | enum ConsignmentReceiptStatus |
| persistence | backend/src/main/java/com/halerp/backend/consignment/persistence/ConsignmentReceiptItemRepository.java | interface ConsignmentReceiptItemRepository |
| persistence | backend/src/main/java/com/halerp/backend/consignment/persistence/ConsignmentReceiptRepository.java | interface ConsignmentReceiptRepository |

## customer

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/customer/api/CustomerController.java | class CustomerController |
| api | backend/src/main/java/com/halerp/backend/customer/api/dto/CreateCustomerRequest.java | record CreateCustomerRequest |
| api | backend/src/main/java/com/halerp/backend/customer/api/dto/CustomerResponse.java | record CustomerResponse |
| api | backend/src/main/java/com/halerp/backend/customer/api/dto/CustomerRiskResponse.java | record CustomerRiskResponse |
| api | backend/src/main/java/com/halerp/backend/customer/api/dto/UpdateCustomerRequest.java | record UpdateCustomerRequest |
| api | backend/src/main/java/com/halerp/backend/customer/api/dto/UpdateCustomerRiskRequest.java | record UpdateCustomerRiskRequest |
| application | backend/src/main/java/com/halerp/backend/customer/application/CustomerNotFoundException.java | class CustomerNotFoundException |
| application | backend/src/main/java/com/halerp/backend/customer/application/CustomerRiskBlockedException.java | class CustomerRiskBlockedException |
| application | backend/src/main/java/com/halerp/backend/customer/application/CustomerRiskService.java | class CustomerRiskService |
| application | backend/src/main/java/com/halerp/backend/customer/application/CustomerService.java | class CustomerService |
| application | backend/src/main/java/com/halerp/backend/customer/application/InvalidCustomerRiskRequestException.java | class InvalidCustomerRiskRequestException |
| domain | backend/src/main/java/com/halerp/backend/customer/domain/Customer.java | class Customer |
| domain | backend/src/main/java/com/halerp/backend/customer/domain/CustomerRiskProfile.java | class CustomerRiskProfile |
| domain | backend/src/main/java/com/halerp/backend/customer/domain/CustomerRiskStatus.java | enum CustomerRiskStatus |
| domain | backend/src/main/java/com/halerp/backend/customer/domain/CustomerType.java | enum CustomerType |
| persistence | backend/src/main/java/com/halerp/backend/customer/persistence/CustomerRepository.java | interface CustomerRepository |
| persistence | backend/src/main/java/com/halerp/backend/customer/persistence/CustomerRiskProfileRepository.java | interface CustomerRiskProfileRepository |

## dashboard

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/dashboard/api/DashboardController.java | class DashboardController |
| api | backend/src/main/java/com/halerp/backend/dashboard/api/dto/DashboardResponse.java | record DashboardResponse; record BranchSummary; record OperationsSummary; record InventorySummary; record FinancialSummary; record TodaySummary |
| api | backend/src/main/java/com/halerp/backend/dashboard/api/dto/DashboardTrendResponse.java | record DashboardTrendResponse; record Point; record TopProduct |
| application | backend/src/main/java/com/halerp/backend/dashboard/application/DashboardQueryService.java | class DashboardQueryService |
| persistence | backend/src/main/java/com/halerp/backend/dashboard/persistence/DashboardTrendRepository.java | class DashboardTrendRepository |

## einvoice

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/EInvoiceAccountController.java | class EInvoiceAccountController |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/EInvoiceSaleController.java | class EInvoiceSaleController |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/EInvoiceSubmissionController.java | class EInvoiceSubmissionController |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/dto/CancelEArchiveInvoiceRequest.java | record CancelEArchiveInvoiceRequest |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/dto/CreateEInvoiceAccountRequest.java | record CreateEInvoiceAccountRequest |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/dto/CreateEInvoiceSubmissionRequest.java | record CreateEInvoiceSubmissionRequest |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/dto/EInvoiceAccountResponse.java | record EInvoiceAccountResponse |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/dto/EInvoiceConnectionTestResponse.java | record EInvoiceConnectionTestResponse |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/dto/EInvoiceCredentialsRequest.java | record EInvoiceCredentialsRequest |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/dto/EInvoiceInvoiceRecordResponse.java | record EInvoiceInvoiceRecordResponse |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/dto/EInvoiceRoutingDecisionResponse.java | record EInvoiceRoutingDecisionResponse |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/dto/EInvoiceSubmissionResponse.java | record EInvoiceSubmissionResponse |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/dto/IssueSaleEInvoiceRequest.java | record IssueSaleEInvoiceRequest |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/dto/UpdateEInvoiceAccountEnabledRequest.java | record UpdateEInvoiceAccountEnabledRequest |
| api | backend/src/main/java/com/halerp/backend/einvoice/api/dto/UpdateEInvoiceAccountRequest.java | record UpdateEInvoiceAccountRequest |
| application | backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceAccountService.java | class EInvoiceAccountService |
| application | backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceConfigurationConflictException.java | class EInvoiceConfigurationConflictException |
| application | backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceConnectionTestService.java | class EInvoiceConnectionTestService |
| application | backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceHealthStateWriter.java | class EInvoiceHealthStateWriter |
| application | backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceInvalidRequestException.java | class EInvoiceInvalidRequestException |
| application | backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceResourceNotFoundException.java | class EInvoiceResourceNotFoundException |
| application | backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionService.java | class EInvoiceSubmissionService |
| application | backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceSubmissionWriter.java | class EInvoiceSubmissionWriter |
| application | backend/src/main/java/com/halerp/backend/einvoice/application/EInvoiceTaxpayerService.java | class EInvoiceTaxpayerService |
| application | backend/src/main/java/com/halerp/backend/einvoice/application/SaleEInvoiceIssuanceService.java | class SaleEInvoiceIssuanceService |
| application | backend/src/main/java/com/halerp/backend/einvoice/application/port/EInvoiceProviderPort.java | interface EInvoiceProviderPort; record SendInvoiceCommand; record InvoiceStatus; record InvoiceRecord; record TaxpayerLookup; record ArchiveSendResult; record ArchiveStatus |
| domain | backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceAccount.java | class EInvoiceAccount |
| domain | backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceAccountHealthStatus.java | enum EInvoiceAccountHealthStatus |
| domain | backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceDocumentType.java | enum EInvoiceDocumentType |
| domain | backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceSubmission.java | class EInvoiceSubmission |
| domain | backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceSubmissionStatus.java | enum EInvoiceSubmissionStatus |
| domain | backend/src/main/java/com/halerp/backend/einvoice/domain/EInvoiceTaxpayerCheck.java | class EInvoiceTaxpayerCheck |
| domain | backend/src/main/java/com/halerp/backend/einvoice/domain/EncryptedEInvoiceCredentials.java | class EncryptedEInvoiceCredentials |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/security/AesGcmEInvoiceSecretCipher.java | class AesGcmEInvoiceSecretCipher |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/security/EInvoiceCredentialVault.java | class EInvoiceCredentialVault |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/security/EInvoiceCredentials.java | record EInvoiceCredentials |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/security/EInvoiceKeyMaterial.java | class EInvoiceKeyMaterial |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/security/EInvoiceKeyProvider.java | interface EInvoiceKeyProvider |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/security/EInvoiceKeyUnavailableException.java | class EInvoiceKeyUnavailableException |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/security/EInvoiceSecretCipher.java | interface EInvoiceSecretCipher |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/security/EnvironmentEInvoiceKeyProvider.java | class EnvironmentEInvoiceKeyProvider |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizArchiveSendResult.java | record IzibizArchiveSendResult |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizArchiveStatusResult.java | record IzibizArchiveStatusResult |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizCheckUserResult.java | record IzibizCheckUserResult |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizEInvoiceAdapter.java | class IzibizEInvoiceAdapter |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizFailureCategory.java | enum IzibizFailureCategory |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizHttpExchange.java | interface IzibizHttpExchange |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizIntegrationException.java | class IzibizIntegrationException |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizInvoiceResult.java | record IzibizInvoiceResult; record Entry |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizInvoiceStatusResult.java | record IzibizInvoiceStatusResult |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizLoginResult.java | record IzibizLoginResult |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSendInvoiceResult.java | record IzibizSendInvoiceResult |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizService.java | enum IzibizService |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSessionCache.java | class IzibizSessionCache; record CachedSession |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSoapClient.java | class IzibizSoapClient |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSoapEnvelopeWriter.java | class IzibizSoapEnvelopeWriter; interface BodyWriter |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizSoapResponseParser.java | class IzibizSoapResponseParser |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizTransport.java | class IzibizTransport |
| configuration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizTransportProperties.java | class IzibizTransportProperties |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/IzibizTransportResponse.java | record IzibizTransportResponse |
| integration | backend/src/main/java/com/halerp/backend/einvoice/integration/soap/JdkIzibizHttpExchange.java | class JdkIzibizHttpExchange |
| persistence | backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceAccountRepository.java | interface EInvoiceAccountRepository |
| persistence | backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceNumberAllocator.java | class EInvoiceNumberAllocator |
| persistence | backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceSubmissionRepository.java | interface EInvoiceSubmissionRepository |
| persistence | backend/src/main/java/com/halerp/backend/einvoice/persistence/EInvoiceTaxpayerCheckRepository.java | interface EInvoiceTaxpayerCheckRepository |

## financial

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/financial/api/FinancialController.java | class FinancialController |
| api | backend/src/main/java/com/halerp/backend/financial/api/dto/CreateCustomerCollectionRequest.java | record CreateCustomerCollectionRequest |
| api | backend/src/main/java/com/halerp/backend/financial/api/dto/CreateProducerPaymentRequest.java | record CreateProducerPaymentRequest |
| api | backend/src/main/java/com/halerp/backend/financial/api/dto/CustomerCollectionResponse.java | record CustomerCollectionResponse |
| api | backend/src/main/java/com/halerp/backend/financial/api/dto/FinancialBalanceResponse.java | record FinancialBalanceResponse |
| api | backend/src/main/java/com/halerp/backend/financial/api/dto/FinancialMovementResponse.java | record FinancialMovementResponse |
| api | backend/src/main/java/com/halerp/backend/financial/api/dto/FinancialStatementResponse.java | record FinancialStatementResponse |
| api | backend/src/main/java/com/halerp/backend/financial/api/dto/PartyBalanceResponse.java | record PartyBalanceResponse |
| api | backend/src/main/java/com/halerp/backend/financial/api/dto/ProducerPaymentResponse.java | record ProducerPaymentResponse |
| application | backend/src/main/java/com/halerp/backend/financial/application/CollectionNotFoundException.java | class CollectionNotFoundException |
| application | backend/src/main/java/com/halerp/backend/financial/application/DuplicateFinancialMovementException.java | class DuplicateFinancialMovementException |
| application | backend/src/main/java/com/halerp/backend/financial/application/FinancialAmountException.java | class FinancialAmountException |
| application | backend/src/main/java/com/halerp/backend/financial/application/FinancialLedgerService.java | class FinancialLedgerService |
| application | backend/src/main/java/com/halerp/backend/financial/application/FinancialQueryService.java | class FinancialQueryService |
| application | backend/src/main/java/com/halerp/backend/financial/application/FinancialReversalConflictException.java | class FinancialReversalConflictException |
| application | backend/src/main/java/com/halerp/backend/financial/application/FinancialTenantBoundaryException.java | class FinancialTenantBoundaryException |
| application | backend/src/main/java/com/halerp/backend/financial/application/FinancialTransactionService.java | class FinancialTransactionService |
| application | backend/src/main/java/com/halerp/backend/financial/application/InactiveFinancialMasterDataException.java | class InactiveFinancialMasterDataException |
| application | backend/src/main/java/com/halerp/backend/financial/application/InvalidFinancialTransactionStateException.java | class InvalidFinancialTransactionStateException |
| application | backend/src/main/java/com/halerp/backend/financial/application/MissingPurchaseCostException.java | class MissingPurchaseCostException |
| application | backend/src/main/java/com/halerp/backend/financial/application/ProducerPaymentNotFoundException.java | class ProducerPaymentNotFoundException |
| domain | backend/src/main/java/com/halerp/backend/financial/domain/CustomerCollection.java | class CustomerCollection |
| domain | backend/src/main/java/com/halerp/backend/financial/domain/FinancialAccount.java | class FinancialAccount |
| domain | backend/src/main/java/com/halerp/backend/financial/domain/FinancialMovement.java | class FinancialMovement |
| domain | backend/src/main/java/com/halerp/backend/financial/domain/FinancialMovementType.java | enum FinancialMovementType |
| domain | backend/src/main/java/com/halerp/backend/financial/domain/FinancialPartyType.java | enum FinancialPartyType |
| domain | backend/src/main/java/com/halerp/backend/financial/domain/FinancialTransactionStatus.java | enum FinancialTransactionStatus |
| domain | backend/src/main/java/com/halerp/backend/financial/domain/PaymentMethod.java | enum PaymentMethod |
| domain | backend/src/main/java/com/halerp/backend/financial/domain/ProducerPayment.java | class ProducerPayment |
| persistence | backend/src/main/java/com/halerp/backend/financial/persistence/CustomerCollectionRepository.java | interface CustomerCollectionRepository |
| persistence | backend/src/main/java/com/halerp/backend/financial/persistence/DashboardFinancialProjection.java | interface DashboardFinancialProjection |
| persistence | backend/src/main/java/com/halerp/backend/financial/persistence/FinancialAccountRepository.java | interface FinancialAccountRepository |
| persistence | backend/src/main/java/com/halerp/backend/financial/persistence/FinancialAccountStore.java | class FinancialAccountStore |
| persistence | backend/src/main/java/com/halerp/backend/financial/persistence/FinancialMovementRepository.java | interface FinancialMovementRepository |
| persistence | backend/src/main/java/com/halerp/backend/financial/persistence/PartyBalanceProjection.java | interface PartyBalanceProjection |
| persistence | backend/src/main/java/com/halerp/backend/financial/persistence/ProducerPaymentRepository.java | interface ProducerPaymentRepository |

## hks

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/hks/api/HksAccountController.java | class HksAccountController |
| api | backend/src/main/java/com/halerp/backend/hks/api/HksIncomingController.java | class HksIncomingController |
| api | backend/src/main/java/com/halerp/backend/hks/api/HksKunyeAllocationController.java | class HksKunyeAllocationController |
| api | backend/src/main/java/com/halerp/backend/hks/api/HksKunyeController.java | class HksKunyeController |
| api | backend/src/main/java/com/halerp/backend/hks/api/HksLotAssociationController.java | class HksLotAssociationController |
| api | backend/src/main/java/com/halerp/backend/hks/api/HksNotificationController.java | class HksNotificationController |
| api | backend/src/main/java/com/halerp/backend/hks/api/HksProductMappingController.java | class HksProductMappingController |
| api | backend/src/main/java/com/halerp/backend/hks/api/HksReadQueryController.java | class HksReadQueryController |
| api | backend/src/main/java/com/halerp/backend/hks/api/HksReferenceController.java | class HksReferenceController |
| api | backend/src/main/java/com/halerp/backend/hks/api/HksRusumAssessmentController.java | class HksRusumAssessmentController |
| api | backend/src/main/java/com/halerp/backend/hks/api/HksWorkplaceMappingController.java | class HksWorkplaceMappingController |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/CancelInboundShipmentRequest.java | record CancelInboundShipmentRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/ConvertInboundShipmentRequest.java | record ConvertInboundShipmentRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/CorrectHksLotAssociationRequest.java | record CorrectHksLotAssociationRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/CreateHksAccountRequest.java | record CreateHksAccountRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/CreateHksKunyeAllocationRequest.java | record CreateHksKunyeAllocationRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/CreateHksLotAssociationRequest.java | record CreateHksLotAssociationRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/CreateHksNotificationRequest.java | record CreateHksNotificationRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/CreateHksProductMappingRequest.java | record CreateHksProductMappingRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/CreateHksRusumNotificationTypeClassificationRequest.java | record CreateHksRusumNotificationTypeClassificationRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/CreateHksWorkplaceMappingRequest.java | record CreateHksWorkplaceMappingRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/CreateInboundShipmentDraftRequest.java | record CreateInboundShipmentDraftRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksAccountResponse.java | record HksAccountResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksConnectionHealthResponse.java | record HksConnectionHealthResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksCredentialsRequest.java | record HksCredentialsRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksIncomingImportRequest.java | record HksIncomingImportRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksIncomingImportResponse.java | record HksIncomingImportResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksIncomingObservationResponse.java | record HksIncomingObservationResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksKunyeAllocationResponse.java | record HksKunyeAllocationResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksKunyeResponse.java | record HksKunyeResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksLotAssociationResponse.java | record HksLotAssociationResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksNotificationActionRequest.java | record HksNotificationActionRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksNotificationHistoryResponse.java | record HksNotificationHistoryResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksNotificationResponse.java | record HksNotificationResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksProductMappingResponse.java | record HksProductMappingResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksQueryRowResponse.java | record HksQueryRowResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksQueryValueResponse.java | record HksQueryValueResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksReadQueryRequest.java | record HksReadQueryRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksReadQueryResponse.java | record HksReadQueryResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksReconciliationAttemptResponse.java | record HksReconciliationAttemptResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksReferenceEntryResponse.java | record HksReferenceEntryResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksReferenceSyncRequest.java | record HksReferenceSyncRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksReferenceSyncResponse.java | record HksReferenceSyncResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksRusumAssessmentResponse.java | record HksRusumAssessmentResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksRusumNotificationTypeClassificationResponse.java | record HksRusumNotificationTypeClassificationResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksSubmissionAttemptResponse.java | record HksSubmissionAttemptResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksWorkplaceMappingResponse.java | record HksWorkplaceMappingResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/HksWriteRuntimeStatusResponse.java | record HksWriteRuntimeStatusResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/InboundShipmentDraftResponse.java | record InboundShipmentDraftResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/InboundShipmentLineResponse.java | record InboundShipmentLineResponse |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/ReleaseHksKunyeAllocationRequest.java | record ReleaseHksKunyeAllocationRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/ReleaseHksLotAssociationRequest.java | record ReleaseHksLotAssociationRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/ResolveInboundShipmentRequest.java | record ResolveInboundShipmentRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/ReverseHksKunyeAllocationRequest.java | record ReverseHksKunyeAllocationRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/UpdateHksAccountEnabledRequest.java | record UpdateHksAccountEnabledRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/UpdateHksAccountModeRequest.java | record UpdateHksAccountModeRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/UpdateHksAccountRequest.java | record UpdateHksAccountRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/VerifyHksWorkplaceRequest.java | record VerifyHksWorkplaceRequest |
| api | backend/src/main/java/com/halerp/backend/hks/api/dto/VerifyInboundShipmentLineRequest.java | record VerifyInboundShipmentLineRequest |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksAccountService.java | class HksAccountService |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksConfigurationConflictException.java | class HksConfigurationConflictException |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksConnectionHealthService.java | class HksConnectionHealthService |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksDispatchTransactions.java | class HksDispatchTransactions; record Claim; record DispatchSnapshot |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksHealthStateWriter.java | class HksHealthStateWriter |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksIncomingImportService.java | class HksIncomingImportService |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksIncomingObservationWriter.java | class HksIncomingObservationWriter; record WriteResult |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksInvalidRequestException.java | class HksInvalidRequestException |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksKunyeAllocationService.java | class HksKunyeAllocationService |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksKunyeService.java | class HksKunyeService |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksLotAssociationService.java | class HksLotAssociationService |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksModeConfirmationException.java | class HksModeConfirmationException |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksNotificationService.java | class HksNotificationService; record Source |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksProductMappingService.java | class HksProductMappingService |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksReadAuditService.java | class HksReadAuditService |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksReadQueryService.java | class HksReadQueryService |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksReadQueryType.java | enum HksReadQueryType |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksReconciliationService.java | class HksReconciliationService |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksReconciliationTransactions.java | class HksReconciliationTransactions; record Snapshot; record Decision |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksReferenceCacheWriter.java | class HksReferenceCacheWriter |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksReferenceService.java | class HksReferenceService |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksResourceNotFoundException.java | class HksResourceNotFoundException |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksRusumAssessmentService.java | class HksRusumAssessmentService |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksRusumCalculationService.java | class HksRusumCalculationService |
| configuration | backend/src/main/java/com/halerp/backend/hks/application/HksSchedulingConfiguration.java | class HksSchedulingConfiguration |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksSubmissionScheduler.java | class HksSubmissionScheduler |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksSubmissionWorker.java | class HksSubmissionWorker |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksWorkplaceMappingService.java | class HksWorkplaceMappingService; record VerificationTarget |
| application | backend/src/main/java/com/halerp/backend/hks/application/HksWorkplaceVerificationService.java | class HksWorkplaceVerificationService |
| application | backend/src/main/java/com/halerp/backend/hks/application/InboundShipmentEnrichmentService.java | class InboundShipmentEnrichmentService |
| application | backend/src/main/java/com/halerp/backend/hks/application/InboundShipmentWorkflowService.java | class InboundShipmentWorkflowService; record Aggregate; record EnrichmentContext |
| application | backend/src/main/java/com/halerp/backend/hks/application/port/HksCommandGateway.java | interface HksCommandGateway; record CommandRequest; record CommandResult |
| application | backend/src/main/java/com/halerp/backend/hks/application/port/HksQueryGateway.java | interface HksQueryGateway; record QueryRequest; enum ValuePresence; record QueryValue; record QueryRow; record QueryResult |
| application | backend/src/main/java/com/halerp/backend/hks/application/port/HksReferenceGateway.java | interface HksReferenceGateway; record ReferenceQuery; record ReferenceEntry |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/EncryptedHksCredentials.java | class EncryptedHksCredentials |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/EncryptedHksSubmissionPayload.java | record EncryptedHksSubmissionPayload |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksAccount.java | class HksAccount |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksAccountHealthStatus.java | enum HksAccountHealthStatus |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksAccountMode.java | enum HksAccountMode |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksDeliveryCertainty.java | enum HksDeliveryCertainty |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksIncomingObservation.java | class HksIncomingObservation; record RemoteFacts |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksIncomingSourceRole.java | enum HksIncomingSourceRole |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksKunye.java | class HksKunye; interface FieldWriter |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksKunyeAllocation.java | class HksKunyeAllocation |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksKunyeAllocationLotBinding.java | class HksKunyeAllocationLotBinding |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksKunyeAllocationStatus.java | enum HksKunyeAllocationStatus |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksKunyeStatus.java | enum HksKunyeStatus |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksLotAssociation.java | class HksLotAssociation |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksLotAssociationStatus.java | enum HksLotAssociationStatus |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksNotification.java | class HksNotification |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksNotificationPayload.java | record HksNotificationPayload; record Goods; record Notifier; record SecondPerson; record Destination |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksNotificationSourceType.java | enum HksNotificationSourceType |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksNotificationStatus.java | enum HksNotificationStatus |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksNotificationStatusHistory.java | class HksNotificationStatusHistory |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksProductMapping.java | class HksProductMapping |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksProductMappingStatus.java | enum HksProductMappingStatus |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksReconciliationAttempt.java | class HksReconciliationAttempt |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksReconciliationDecision.java | enum HksReconciliationDecision |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksReferenceEntry.java | class HksReferenceEntry |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksReferenceSyncState.java | class HksReferenceSyncState |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksReferenceSyncStatus.java | enum HksReferenceSyncStatus |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksRemoteVerificationStatus.java | enum HksRemoteVerificationStatus |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksRusumAssessment.java | class HksRusumAssessment |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksRusumAssessmentStatus.java | enum HksRusumAssessmentStatus |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksRusumNotificationTypeClassification.java | class HksRusumNotificationTypeClassification |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksRusumOutcome.java | enum HksRusumOutcome |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksRusumRateSchedule.java | class HksRusumRateSchedule |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksRusumSaleLocation.java | enum HksRusumSaleLocation |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksRusumTransactionClassification.java | enum HksRusumTransactionClassification |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksSubmissionAttempt.java | class HksSubmissionAttempt |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksSubmissionOutcome.java | enum HksSubmissionOutcome |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksWorkplaceMapping.java | class HksWorkplaceMapping |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/HksWorkplaceVerificationStatus.java | enum HksWorkplaceVerificationStatus |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/InboundDiscrepancyReason.java | enum InboundDiscrepancyReason |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/InboundReceiptType.java | enum InboundReceiptType |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/InboundResolutionStatus.java | enum InboundResolutionStatus |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/InboundShipmentDraft.java | class InboundShipmentDraft |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/InboundShipmentLine.java | class InboundShipmentLine |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/InboundShipmentSource.java | class InboundShipmentSource |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/InboundShipmentStatus.java | enum InboundShipmentStatus |
| domain | backend/src/main/java/com/halerp/backend/hks/domain/InboundVerificationStatus.java | enum InboundVerificationStatus |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/contract/HksOperation.java | enum HksOperation |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/contract/HksOperationBlockedException.java | class HksOperationBlockedException |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/contract/HksOperationClassification.java | enum HksOperationClassification |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/contract/HksOperationGuard.java | class HksOperationGuard |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/contract/HksService.java | enum HksService |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/security/AesGcmSecretCipher.java | class AesGcmSecretCipher |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/security/EnvironmentHksKeyProvider.java | class EnvironmentHksKeyProvider |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/security/EnvironmentHksSubmissionPayloadKeyProvider.java | class EnvironmentHksSubmissionPayloadKeyProvider |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/security/HksCredentialVault.java | class HksCredentialVault |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/security/HksCredentials.java | record HksCredentials |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/security/HksKeyMaterial.java | class HksKeyMaterial |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/security/HksKeyProvider.java | interface HksKeyProvider |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/security/HksKeyUnavailableException.java | class HksKeyUnavailableException |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/security/HksSubmissionPayloadCipher.java | class HksSubmissionPayloadCipher |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/security/HksSubmissionPayloadKeyProvider.java | interface HksSubmissionPayloadKeyProvider |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/security/HksSubmissionPayloadVault.java | class HksSubmissionPayloadVault; record SealedPayload |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/security/SecretCipher.java | interface SecretCipher |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksBildirimKaydetRequestMapper.java | class HksBildirimKaydetRequestMapper |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksBildirimKaydetResponseParser.java | class HksBildirimKaydetResponseParser |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksFailureCategory.java | enum HksFailureCategory |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksHttpExchange.java | interface HksHttpExchange |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksIntegrationException.java | class HksIntegrationException |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksReadOnlySoapClient.java | class HksReadOnlySoapClient |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksReadOnlyTransport.java | class HksReadOnlyTransport |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksResponseSchema.java | class HksResponseSchema |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapCommandGateway.java | class HksSoapCommandGateway |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapElement.java | record HksSoapElement |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapEnvelopeWriter.java | class HksSoapEnvelopeWriter |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapGatewayAdapter.java | class HksSoapGatewayAdapter |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapRequest.java | record HksSoapRequest |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapRequestFactory.java | class HksSoapRequestFactory; record Field |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapResponse.java | record HksSoapResponse |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksSoapResponseParser.java | class HksSoapResponseParser |
| configuration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksTransportProperties.java | class HksTransportProperties |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksTransportResponse.java | record HksTransportResponse |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteException.java | class HksWriteException |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteHttpExchange.java | interface HksWriteHttpExchange |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteOperationGuard.java | class HksWriteOperationGuard |
| configuration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteProperties.java | class HksWriteProperties |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteSoapClient.java | class HksWriteSoapClient |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/HksWriteTransport.java | class HksWriteTransport |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/JdkHksHttpExchange.java | class JdkHksHttpExchange |
| integration | backend/src/main/java/com/halerp/backend/hks/integration/soap/JdkHksWriteHttpExchange.java | class JdkHksWriteHttpExchange |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksAccountRepository.java | interface HksAccountRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksIncomingObservationRepository.java | interface HksIncomingObservationRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksKunyeAllocationLotBindingRepository.java | interface HksKunyeAllocationLotBindingRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksKunyeAllocationRepository.java | interface HksKunyeAllocationRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksKunyeRepository.java | interface HksKunyeRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksLotAssociationRepository.java | interface HksLotAssociationRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksNotificationRepository.java | interface HksNotificationRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksNotificationStatusHistoryRepository.java | interface HksNotificationStatusHistoryRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksProductMappingRepository.java | interface HksProductMappingRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksReconciliationAttemptRepository.java | interface HksReconciliationAttemptRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksReferenceEntryRepository.java | interface HksReferenceEntryRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksReferenceSyncStateRepository.java | interface HksReferenceSyncStateRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksRusumAssessmentRepository.java | interface HksRusumAssessmentRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksRusumNotificationTypeClassificationRepository.java | interface HksRusumNotificationTypeClassificationRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksRusumRateScheduleRepository.java | interface HksRusumRateScheduleRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksSubmissionAttemptRepository.java | interface HksSubmissionAttemptRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/HksWorkplaceMappingRepository.java | interface HksWorkplaceMappingRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/InboundShipmentDraftRepository.java | interface InboundShipmentDraftRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/InboundShipmentLineRepository.java | interface InboundShipmentLineRepository |
| persistence | backend/src/main/java/com/halerp/backend/hks/persistence/InboundShipmentSourceRepository.java | interface InboundShipmentSourceRepository |

## inventory

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/inventory/api/InventoryAdjustmentController.java | class InventoryAdjustmentController |
| api | backend/src/main/java/com/halerp/backend/inventory/api/InventoryController.java | class InventoryController |
| api | backend/src/main/java/com/halerp/backend/inventory/api/StockTransferController.java | class StockTransferController |
| api | backend/src/main/java/com/halerp/backend/inventory/api/dto/BranchInventoryResponse.java | record BranchInventoryResponse |
| api | backend/src/main/java/com/halerp/backend/inventory/api/dto/CreateStockAdjustmentRequest.java | record CreateStockAdjustmentRequest |
| api | backend/src/main/java/com/halerp/backend/inventory/api/dto/InventoryMovementResponse.java | record InventoryMovementResponse |
| api | backend/src/main/java/com/halerp/backend/inventory/api/dto/InventoryOperationSummaryResponse.java | record InventoryOperationSummaryResponse |
| api | backend/src/main/java/com/halerp/backend/inventory/api/dto/LotInventoryResponse.java | record LotInventoryResponse |
| api | backend/src/main/java/com/halerp/backend/inventory/api/dto/ProductLotInventoryResponse.java | record ProductLotInventoryResponse |
| api | backend/src/main/java/com/halerp/backend/inventory/api/dto/StockAdjustmentAllocationResponse.java | record StockAdjustmentAllocationResponse |
| api | backend/src/main/java/com/halerp/backend/inventory/api/dto/StockAdjustmentResponse.java | record StockAdjustmentResponse |
| api | backend/src/main/java/com/halerp/backend/inventory/api/dto/StockTransferAllocationResponse.java | record StockTransferAllocationResponse |
| api | backend/src/main/java/com/halerp/backend/inventory/api/dto/StockTransferItemRequest.java | record StockTransferItemRequest |
| api | backend/src/main/java/com/halerp/backend/inventory/api/dto/StockTransferItemResponse.java | record StockTransferItemResponse |
| api | backend/src/main/java/com/halerp/backend/inventory/api/dto/StockTransferListResponse.java | record StockTransferListResponse |
| api | backend/src/main/java/com/halerp/backend/inventory/api/dto/StockTransferRequest.java | record StockTransferRequest |
| api | backend/src/main/java/com/halerp/backend/inventory/api/dto/StockTransferResponse.java | record StockTransferResponse |
| application | backend/src/main/java/com/halerp/backend/inventory/application/InvalidInventoryMovementFilterException.java | class InvalidInventoryMovementFilterException |
| application | backend/src/main/java/com/halerp/backend/inventory/application/InventoryMovementQueryService.java | class InventoryMovementQueryService; record Source |
| application | backend/src/main/java/com/halerp/backend/inventory/application/InventoryOperationSummaryService.java | class InventoryOperationSummaryService |
| application | backend/src/main/java/com/halerp/backend/inventory/application/InventoryQueryService.java | class InventoryQueryService |
| application | backend/src/main/java/com/halerp/backend/inventory/application/InventoryTenantBoundaryException.java | class InventoryTenantBoundaryException |
| application | backend/src/main/java/com/halerp/backend/inventory/application/LotNotFoundException.java | class LotNotFoundException |
| application | backend/src/main/java/com/halerp/backend/inventory/application/StockAdjustmentConflictException.java | class StockAdjustmentConflictException |
| application | backend/src/main/java/com/halerp/backend/inventory/application/StockAdjustmentNotFoundException.java | class StockAdjustmentNotFoundException |
| application | backend/src/main/java/com/halerp/backend/inventory/application/StockAdjustmentService.java | class StockAdjustmentService |
| application | backend/src/main/java/com/halerp/backend/inventory/application/StockTransferConflictException.java | class StockTransferConflictException |
| application | backend/src/main/java/com/halerp/backend/inventory/application/StockTransferNotFoundException.java | class StockTransferNotFoundException |
| application | backend/src/main/java/com/halerp/backend/inventory/application/StockTransferService.java | class StockTransferService; record Scope |
| domain | backend/src/main/java/com/halerp/backend/inventory/domain/InventoryMovement.java | class InventoryMovement |
| domain | backend/src/main/java/com/halerp/backend/inventory/domain/InventoryMovementType.java | enum InventoryMovementType |
| domain | backend/src/main/java/com/halerp/backend/inventory/domain/InventoryOperationBucket.java | enum InventoryOperationBucket |
| domain | backend/src/main/java/com/halerp/backend/inventory/domain/Lot.java | class Lot |
| domain | backend/src/main/java/com/halerp/backend/inventory/domain/LotAcquisitionType.java | enum LotAcquisitionType |
| domain | backend/src/main/java/com/halerp/backend/inventory/domain/LotOriginType.java | enum LotOriginType |
| domain | backend/src/main/java/com/halerp/backend/inventory/domain/StockAdjustment.java | class StockAdjustment |
| domain | backend/src/main/java/com/halerp/backend/inventory/domain/StockAdjustmentAllocation.java | class StockAdjustmentAllocation |
| domain | backend/src/main/java/com/halerp/backend/inventory/domain/StockAdjustmentStatus.java | enum StockAdjustmentStatus |
| domain | backend/src/main/java/com/halerp/backend/inventory/domain/StockAdjustmentType.java | enum StockAdjustmentType |
| domain | backend/src/main/java/com/halerp/backend/inventory/domain/StockTransfer.java | class StockTransfer |
| domain | backend/src/main/java/com/halerp/backend/inventory/domain/StockTransferAllocation.java | class StockTransferAllocation |
| domain | backend/src/main/java/com/halerp/backend/inventory/domain/StockTransferItem.java | class StockTransferItem |
| domain | backend/src/main/java/com/halerp/backend/inventory/domain/StockTransferStatus.java | enum StockTransferStatus |
| persistence | backend/src/main/java/com/halerp/backend/inventory/persistence/BranchInventoryProjection.java | interface BranchInventoryProjection |
| persistence | backend/src/main/java/com/halerp/backend/inventory/persistence/DashboardInventoryProjection.java | interface DashboardInventoryProjection |
| persistence | backend/src/main/java/com/halerp/backend/inventory/persistence/InventoryMovementRepository.java | interface InventoryMovementRepository |
| persistence | backend/src/main/java/com/halerp/backend/inventory/persistence/InventoryOperationSummaryProjection.java | interface InventoryOperationSummaryProjection |
| persistence | backend/src/main/java/com/halerp/backend/inventory/persistence/LotInventoryProjection.java | interface LotInventoryProjection |
| persistence | backend/src/main/java/com/halerp/backend/inventory/persistence/LotRemainingProjection.java | interface LotRemainingProjection |
| persistence | backend/src/main/java/com/halerp/backend/inventory/persistence/LotRepository.java | interface LotRepository |
| persistence | backend/src/main/java/com/halerp/backend/inventory/persistence/ProductLotInventoryProjection.java | interface ProductLotInventoryProjection |
| persistence | backend/src/main/java/com/halerp/backend/inventory/persistence/StockAdjustmentAllocationRepository.java | interface StockAdjustmentAllocationRepository |
| persistence | backend/src/main/java/com/halerp/backend/inventory/persistence/StockAdjustmentRepository.java | interface StockAdjustmentRepository |
| persistence | backend/src/main/java/com/halerp/backend/inventory/persistence/StockTransferAllocationRepository.java | interface StockTransferAllocationRepository |
| persistence | backend/src/main/java/com/halerp/backend/inventory/persistence/StockTransferItemCountProjection.java | interface StockTransferItemCountProjection |
| persistence | backend/src/main/java/com/halerp/backend/inventory/persistence/StockTransferItemRepository.java | interface StockTransferItemRepository |
| persistence | backend/src/main/java/com/halerp/backend/inventory/persistence/StockTransferRepository.java | interface StockTransferRepository |

## onboarding

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/onboarding/api/ImportController.java | class ImportController |
| api | backend/src/main/java/com/halerp/backend/onboarding/api/OnboardingCorrectionController.java | class OnboardingCorrectionController |
| api | backend/src/main/java/com/halerp/backend/onboarding/api/dto/ImportBatchResponse.java | record ImportBatchResponse |
| api | backend/src/main/java/com/halerp/backend/onboarding/api/dto/ImportDecisionRequest.java | record ImportDecisionRequest |
| api | backend/src/main/java/com/halerp/backend/onboarding/api/dto/ImportPageResponse.java | record ImportPageResponse |
| api | backend/src/main/java/com/halerp/backend/onboarding/api/dto/ImportRowResponse.java | record ImportRowResponse |
| api | backend/src/main/java/com/halerp/backend/onboarding/api/dto/OnboardingReconciliationResponse.java | record OnboardingReconciliationResponse; record RowTotals; record InventoryTotals |
| api | backend/src/main/java/com/halerp/backend/onboarding/api/dto/OpeningCorrectionRequest.java | record OpeningCorrectionRequest |
| application | backend/src/main/java/com/halerp/backend/onboarding/application/ImportBatchService.java | class ImportBatchService |
| application | backend/src/main/java/com/halerp/backend/onboarding/application/ImportChunkService.java | class ImportChunkService |
| application | backend/src/main/java/com/halerp/backend/onboarding/application/ImportCoordinator.java | class ImportCoordinator |
| application | backend/src/main/java/com/halerp/backend/onboarding/application/ImportLifecycleService.java | class ImportLifecycleService |
| application | backend/src/main/java/com/halerp/backend/onboarding/application/ImportRowValidator.java | class ImportRowValidator; record Lookup; record Validation |
| application | backend/src/main/java/com/halerp/backend/onboarding/application/OnboardingImportException.java | class OnboardingImportException |
| application | backend/src/main/java/com/halerp/backend/onboarding/application/OnboardingReconciliationService.java | class OnboardingReconciliationService |
| application | backend/src/main/java/com/halerp/backend/onboarding/application/OpeningCorrectionService.java | class OpeningCorrectionService |
| application | backend/src/main/java/com/halerp/backend/onboarding/application/PilotCsvParser.java | class PilotCsvParser; record ParsedCsv; record ParsedRow |
| application | backend/src/main/java/com/halerp/backend/onboarding/application/PilotProvisioningRunner.java | class PilotProvisioningRunner |
| application | backend/src/main/java/com/halerp/backend/onboarding/application/PilotProvisioningService.java | class PilotProvisioningService; record ProvisioningCommand; record ProvisioningResult |
| domain | backend/src/main/java/com/halerp/backend/onboarding/domain/ImportBatch.java | class ImportBatch |
| domain | backend/src/main/java/com/halerp/backend/onboarding/domain/ImportBatchStatus.java | enum ImportBatchStatus |
| domain | backend/src/main/java/com/halerp/backend/onboarding/domain/ImportDecision.java | enum ImportDecision |
| domain | backend/src/main/java/com/halerp/backend/onboarding/domain/ImportRow.java | class ImportRow |
| domain | backend/src/main/java/com/halerp/backend/onboarding/domain/ImportRowResult.java | enum ImportRowResult |
| domain | backend/src/main/java/com/halerp/backend/onboarding/domain/ImportType.java | enum ImportType |
| domain | backend/src/main/java/com/halerp/backend/onboarding/domain/OpeningInventoryRecord.java | class OpeningInventoryRecord |
| domain | backend/src/main/java/com/halerp/backend/onboarding/domain/OpeningInventoryStatus.java | enum OpeningInventoryStatus |
| persistence | backend/src/main/java/com/halerp/backend/onboarding/persistence/ImportBatchRepository.java | interface ImportBatchRepository |
| persistence | backend/src/main/java/com/halerp/backend/onboarding/persistence/ImportRowRepository.java | interface ImportRowRepository |
| persistence | backend/src/main/java/com/halerp/backend/onboarding/persistence/OpeningInventoryRecordRepository.java | interface OpeningInventoryRecordRepository |

## operational

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/operational/api/OperationalNoteController.java | class OperationalNoteController |
| api | backend/src/main/java/com/halerp/backend/operational/api/OperationalNotificationController.java | class OperationalNotificationController |
| api | backend/src/main/java/com/halerp/backend/operational/api/OperationalReminderController.java | class OperationalReminderController |
| api | backend/src/main/java/com/halerp/backend/operational/api/dto/NoteRequest.java | record NoteRequest |
| api | backend/src/main/java/com/halerp/backend/operational/api/dto/NoteResponse.java | record NoteResponse |
| api | backend/src/main/java/com/halerp/backend/operational/api/dto/OperationalNotificationPageResponse.java | record OperationalNotificationPageResponse |
| api | backend/src/main/java/com/halerp/backend/operational/api/dto/OperationalNotificationResponse.java | record OperationalNotificationResponse |
| api | backend/src/main/java/com/halerp/backend/operational/api/dto/ReminderAssigneeResponse.java | record ReminderAssigneeResponse |
| api | backend/src/main/java/com/halerp/backend/operational/api/dto/ReminderPageResponse.java | record ReminderPageResponse |
| api | backend/src/main/java/com/halerp/backend/operational/api/dto/ReminderRequest.java | record ReminderRequest |
| api | backend/src/main/java/com/halerp/backend/operational/api/dto/ReminderResponse.java | record ReminderResponse |
| api | backend/src/main/java/com/halerp/backend/operational/api/dto/ReminderSummaryResponse.java | record ReminderSummaryResponse |
| application | backend/src/main/java/com/halerp/backend/operational/application/InvalidOperationalRequestException.java | class InvalidOperationalRequestException |
| application | backend/src/main/java/com/halerp/backend/operational/application/OperationalConflictException.java | class OperationalConflictException |
| application | backend/src/main/java/com/halerp/backend/operational/application/OperationalEntityAccess.java | record OperationalEntityAccess |
| application | backend/src/main/java/com/halerp/backend/operational/application/OperationalEntityAccessService.java | class OperationalEntityAccessService |
| application | backend/src/main/java/com/halerp/backend/operational/application/OperationalNotFoundException.java | class OperationalNotFoundException |
| application | backend/src/main/java/com/halerp/backend/operational/application/OperationalNoteService.java | class OperationalNoteService |
| application | backend/src/main/java/com/halerp/backend/operational/application/OperationalNotificationService.java | class OperationalNotificationService |
| application | backend/src/main/java/com/halerp/backend/operational/application/OperationalReminderService.java | class OperationalReminderService |
| domain | backend/src/main/java/com/halerp/backend/operational/domain/NotificationSeverity.java | enum NotificationSeverity |
| domain | backend/src/main/java/com/halerp/backend/operational/domain/OperationalEntityType.java | enum OperationalEntityType |
| domain | backend/src/main/java/com/halerp/backend/operational/domain/OperationalNote.java | class OperationalNote |
| domain | backend/src/main/java/com/halerp/backend/operational/domain/OperationalNotificationCategory.java | enum OperationalNotificationCategory |
| domain | backend/src/main/java/com/halerp/backend/operational/domain/OperationalReminder.java | class OperationalReminder |
| domain | backend/src/main/java/com/halerp/backend/operational/domain/ReminderPriority.java | enum ReminderPriority |
| domain | backend/src/main/java/com/halerp/backend/operational/domain/ReminderStatus.java | enum ReminderStatus |
| persistence | backend/src/main/java/com/halerp/backend/operational/persistence/OperationalNoteRepository.java | interface OperationalNoteRepository |
| persistence | backend/src/main/java/com/halerp/backend/operational/persistence/OperationalNotificationProjection.java | interface OperationalNotificationProjection |
| persistence | backend/src/main/java/com/halerp/backend/operational/persistence/OperationalNotificationRepository.java | interface OperationalNotificationRepository |
| persistence | backend/src/main/java/com/halerp/backend/operational/persistence/OperationalReminderRepository.java | interface OperationalReminderRepository |

## organization

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/organization/api/BranchController.java | class BranchController |
| api | backend/src/main/java/com/halerp/backend/organization/api/CompanyController.java | class CompanyController |
| api | backend/src/main/java/com/halerp/backend/organization/api/OrganizationController.java | class OrganizationController |
| api | backend/src/main/java/com/halerp/backend/organization/api/dto/BranchResponse.java | record BranchResponse |
| api | backend/src/main/java/com/halerp/backend/organization/api/dto/CompanyResponse.java | record CompanyResponse |
| api | backend/src/main/java/com/halerp/backend/organization/api/dto/CreateBranchRequest.java | record CreateBranchRequest |
| api | backend/src/main/java/com/halerp/backend/organization/api/dto/CreateCompanyRequest.java | record CreateCompanyRequest |
| api | backend/src/main/java/com/halerp/backend/organization/api/dto/CreateOrganizationRequest.java | record CreateOrganizationRequest |
| api | backend/src/main/java/com/halerp/backend/organization/api/dto/OrganizationResponse.java | record OrganizationResponse |
| api | backend/src/main/java/com/halerp/backend/organization/api/dto/UpdateActiveRequest.java | record UpdateActiveRequest |
| api | backend/src/main/java/com/halerp/backend/organization/api/dto/UpdateOperatingModeRequest.java | record UpdateOperatingModeRequest |
| application | backend/src/main/java/com/halerp/backend/organization/application/BranchNotFoundException.java | class BranchNotFoundException |
| application | backend/src/main/java/com/halerp/backend/organization/application/BranchService.java | class BranchService |
| application | backend/src/main/java/com/halerp/backend/organization/application/CompanyNotFoundException.java | class CompanyNotFoundException |
| application | backend/src/main/java/com/halerp/backend/organization/application/CompanyService.java | class CompanyService |
| application | backend/src/main/java/com/halerp/backend/organization/application/DuplicateBranchCodeException.java | class DuplicateBranchCodeException |
| application | backend/src/main/java/com/halerp/backend/organization/application/DuplicateOrganizationCodeException.java | class DuplicateOrganizationCodeException |
| application | backend/src/main/java/com/halerp/backend/organization/application/OperatingModeViolationException.java | class OperatingModeViolationException |
| application | backend/src/main/java/com/halerp/backend/organization/application/OrganizationNotFoundException.java | class OrganizationNotFoundException |
| application | backend/src/main/java/com/halerp/backend/organization/application/OrganizationService.java | class OrganizationService |
| application | backend/src/main/java/com/halerp/backend/organization/application/OrganizationStructureConflictException.java | class OrganizationStructureConflictException |
| domain | backend/src/main/java/com/halerp/backend/organization/domain/Branch.java | class Branch |
| domain | backend/src/main/java/com/halerp/backend/organization/domain/BusinessMode.java | enum BusinessMode |
| domain | backend/src/main/java/com/halerp/backend/organization/domain/Company.java | class Company |
| domain | backend/src/main/java/com/halerp/backend/organization/domain/OperatingModePolicy.java | enum OperatingModePolicy |
| domain | backend/src/main/java/com/halerp/backend/organization/domain/Organization.java | class Organization |
| persistence | backend/src/main/java/com/halerp/backend/organization/persistence/BranchRepository.java | interface BranchRepository; interface OrganizationBranchCount |
| persistence | backend/src/main/java/com/halerp/backend/organization/persistence/CompanyRepository.java | interface CompanyRepository |
| persistence | backend/src/main/java/com/halerp/backend/organization/persistence/OrganizationRepository.java | interface OrganizationRepository |

## platform

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/platform/api/PlatformAuditController.java | class PlatformAuditController |
| api | backend/src/main/java/com/halerp/backend/platform/api/PlatformAuthController.java | class PlatformAuthController |
| api | backend/src/main/java/com/halerp/backend/platform/api/PlatformDashboardController.java | class PlatformDashboardController |
| api | backend/src/main/java/com/halerp/backend/platform/api/PlatformOrganizationController.java | class PlatformOrganizationController |
| api | backend/src/main/java/com/halerp/backend/platform/api/PlatformPaymentSettingsController.java | class PlatformPaymentSettingsController |
| api | backend/src/main/java/com/halerp/backend/platform/api/PlatformProductController.java | class PlatformProductController; record StatusRequest |
| api | backend/src/main/java/com/halerp/backend/platform/api/PlatformSubscriptionController.java | class PlatformSubscriptionController |
| api | backend/src/main/java/com/halerp/backend/platform/api/PlatformSubscriptionOrderController.java | class PlatformSubscriptionOrderController |
| api | backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformOrganizationDetailResponse.java | record PlatformOrganizationDetailResponse; record CompanySummary; record BranchSummary |
| api | backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformOrganizationResponse.java | record PlatformOrganizationResponse |
| api | backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformPaymentSettingsRequest.java | record PlatformPaymentSettingsRequest |
| api | backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformPaymentSettingsResponse.java | record PlatformPaymentSettingsResponse |
| api | backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformPriceRequest.java | record PlatformPriceRequest |
| api | backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformPriceResponse.java | record PlatformPriceResponse |
| api | backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformProductRequest.java | record PlatformProductRequest |
| api | backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformProductResponse.java | record PlatformProductResponse |
| api | backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformProvisioningRequest.java | record PlatformProvisioningRequest |
| api | backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformProvisioningResponse.java | record PlatformProvisioningResponse |
| application | backend/src/main/java/com/halerp/backend/platform/application/EffectivePlatformPriceService.java | class EffectivePlatformPriceService |
| application | backend/src/main/java/com/halerp/backend/platform/application/PlatformAdminInitializer.java | class PlatformAdminInitializer |
| application | backend/src/main/java/com/halerp/backend/platform/application/PlatformCatalogException.java | class PlatformCatalogException |
| application | backend/src/main/java/com/halerp/backend/platform/application/PlatformCatalogService.java | class PlatformCatalogService; record Assignment; record AssignmentPreview |
| application | backend/src/main/java/com/halerp/backend/platform/application/PlatformDashboardService.java | class PlatformDashboardService; record RecentOrganization; record DashboardResponse |
| application | backend/src/main/java/com/halerp/backend/platform/application/PlatformOrganizationService.java | class PlatformOrganizationService |
| application | backend/src/main/java/com/halerp/backend/platform/application/PlatformPaymentSettingsService.java | class PlatformPaymentSettingsService |
| application | backend/src/main/java/com/halerp/backend/platform/application/PlatformProvisioningConflictException.java | class PlatformProvisioningConflictException |
| application | backend/src/main/java/com/halerp/backend/platform/application/PlatformProvisioningService.java | class PlatformProvisioningService |
| domain | backend/src/main/java/com/halerp/backend/platform/domain/PlatformPaymentSettings.java | class PlatformPaymentSettings |
| domain | backend/src/main/java/com/halerp/backend/platform/domain/PlatformProduct.java | class PlatformProduct |
| domain | backend/src/main/java/com/halerp/backend/platform/domain/PlatformProductPrice.java | class PlatformProductPrice |
| domain | backend/src/main/java/com/halerp/backend/platform/domain/PlatformProductStatus.java | enum PlatformProductStatus |
| domain | backend/src/main/java/com/halerp/backend/platform/domain/PlatformUser.java | class PlatformUser |
| persistence | backend/src/main/java/com/halerp/backend/platform/persistence/PlatformPaymentSettingsRepository.java | interface PlatformPaymentSettingsRepository |
| persistence | backend/src/main/java/com/halerp/backend/platform/persistence/PlatformProductPriceRepository.java | interface PlatformProductPriceRepository |
| persistence | backend/src/main/java/com/halerp/backend/platform/persistence/PlatformProductRepository.java | interface PlatformProductRepository |
| persistence | backend/src/main/java/com/halerp/backend/platform/persistence/PlatformUserRepository.java | interface PlatformUserRepository |

## producer

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/producer/api/ProducerController.java | class ProducerController |
| api | backend/src/main/java/com/halerp/backend/producer/api/dto/CreateProducerRequest.java | record CreateProducerRequest |
| api | backend/src/main/java/com/halerp/backend/producer/api/dto/ProducerResponse.java | record ProducerResponse |
| api | backend/src/main/java/com/halerp/backend/producer/api/dto/UpdateProducerRequest.java | record UpdateProducerRequest |
| application | backend/src/main/java/com/halerp/backend/producer/application/ProducerNotFoundException.java | class ProducerNotFoundException |
| application | backend/src/main/java/com/halerp/backend/producer/application/ProducerService.java | class ProducerService |
| domain | backend/src/main/java/com/halerp/backend/producer/domain/Producer.java | class Producer |
| domain | backend/src/main/java/com/halerp/backend/producer/domain/ProducerType.java | enum ProducerType |
| persistence | backend/src/main/java/com/halerp/backend/producer/persistence/ProducerRepository.java | interface ProducerRepository |

## product

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/product/api/OfficialCatalogController.java | class OfficialCatalogController |
| api | backend/src/main/java/com/halerp/backend/product/api/ProductCatalogController.java | class ProductCatalogController |
| api | backend/src/main/java/com/halerp/backend/product/api/ProductController.java | class ProductController |
| api | backend/src/main/java/com/halerp/backend/product/api/ProductMediaController.java | class ProductMediaController |
| api | backend/src/main/java/com/halerp/backend/product/api/dto/CreateProductRequest.java | record CreateProductRequest |
| api | backend/src/main/java/com/halerp/backend/product/api/dto/OfficialCatalogProductResponse.java | record OfficialCatalogProductResponse; record Variant |
| api | backend/src/main/java/com/halerp/backend/product/api/dto/ProductCatalogOptionPageResponse.java | record ProductCatalogOptionPageResponse |
| api | backend/src/main/java/com/halerp/backend/product/api/dto/ProductCatalogOptionRequest.java | record ProductCatalogOptionRequest |
| api | backend/src/main/java/com/halerp/backend/product/api/dto/ProductCatalogOptionResponse.java | record ProductCatalogOptionResponse |
| api | backend/src/main/java/com/halerp/backend/product/api/dto/ProductPageResponse.java | record ProductPageResponse |
| api | backend/src/main/java/com/halerp/backend/product/api/dto/ProductResponse.java | record ProductResponse |
| api | backend/src/main/java/com/halerp/backend/product/api/dto/UpdateProductRequest.java | record UpdateProductRequest |
| application | backend/src/main/java/com/halerp/backend/product/application/DuplicateProductCodeException.java | class DuplicateProductCodeException |
| application | backend/src/main/java/com/halerp/backend/product/application/InvalidProductImageException.java | class InvalidProductImageException |
| application | backend/src/main/java/com/halerp/backend/product/application/OfficialCatalogMaterializationService.java | class OfficialCatalogMaterializationService; record MissingVariant |
| application | backend/src/main/java/com/halerp/backend/product/application/OfficialCatalogService.java | class OfficialCatalogService |
| application | backend/src/main/java/com/halerp/backend/product/application/ProductCatalogException.java | class ProductCatalogException |
| application | backend/src/main/java/com/halerp/backend/product/application/ProductCatalogService.java | class ProductCatalogService |
| application | backend/src/main/java/com/halerp/backend/product/application/ProductImageNotFoundException.java | class ProductImageNotFoundException |
| application | backend/src/main/java/com/halerp/backend/product/application/ProductImageResource.java | record ProductImageResource |
| application | backend/src/main/java/com/halerp/backend/product/application/ProductMediaService.java | class ProductMediaService; record Image |
| application | backend/src/main/java/com/halerp/backend/product/application/ProductMediaStorageException.java | class ProductMediaStorageException |
| application | backend/src/main/java/com/halerp/backend/product/application/ProductNotFoundException.java | class ProductNotFoundException |
| application | backend/src/main/java/com/halerp/backend/product/application/ProductService.java | class ProductService |
| application | backend/src/main/java/com/halerp/backend/product/application/ProductTextNormalizer.java | class ProductTextNormalizer |
| application | backend/src/main/java/com/halerp/backend/product/application/ProductUnitChangeConflictException.java | class ProductUnitChangeConflictException |
| domain | backend/src/main/java/com/halerp/backend/product/domain/OfficialProduct.java | class OfficialProduct |
| domain | backend/src/main/java/com/halerp/backend/product/domain/OfficialProductVariant.java | class OfficialProductVariant |
| domain | backend/src/main/java/com/halerp/backend/product/domain/Product.java | class Product |
| domain | backend/src/main/java/com/halerp/backend/product/domain/ProductCatalogOption.java | class ProductCatalogOption |
| domain | backend/src/main/java/com/halerp/backend/product/domain/ProductCatalogOptionType.java | enum ProductCatalogOptionType |
| persistence | backend/src/main/java/com/halerp/backend/product/persistence/OfficialProductVariantRepository.java | interface OfficialProductVariantRepository |
| persistence | backend/src/main/java/com/halerp/backend/product/persistence/ProductCatalogOptionRepository.java | interface ProductCatalogOptionRepository |
| persistence | backend/src/main/java/com/halerp/backend/product/persistence/ProductRepository.java | interface ProductRepository |

## receiving

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/receiving/api/GoodsReceiptController.java | class GoodsReceiptController |
| api | backend/src/main/java/com/halerp/backend/receiving/api/dto/CreateGoodsReceiptItemRequest.java | record CreateGoodsReceiptItemRequest |
| api | backend/src/main/java/com/halerp/backend/receiving/api/dto/CreateGoodsReceiptRequest.java | record CreateGoodsReceiptRequest |
| api | backend/src/main/java/com/halerp/backend/receiving/api/dto/GoodsReceiptItemResponse.java | record GoodsReceiptItemResponse |
| api | backend/src/main/java/com/halerp/backend/receiving/api/dto/GoodsReceiptResponse.java | record GoodsReceiptResponse |
| api | backend/src/main/java/com/halerp/backend/receiving/api/dto/UpdateGoodsReceiptRequest.java | record UpdateGoodsReceiptRequest |
| application | backend/src/main/java/com/halerp/backend/receiving/application/DuplicateReceiptItemException.java | class DuplicateReceiptItemException |
| application | backend/src/main/java/com/halerp/backend/receiving/application/DuplicateReceiptNumberException.java | class DuplicateReceiptNumberException |
| application | backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptNotFoundException.java | class GoodsReceiptNotFoundException |
| application | backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptReversalConflictException.java | class GoodsReceiptReversalConflictException |
| application | backend/src/main/java/com/halerp/backend/receiving/application/GoodsReceiptService.java | class GoodsReceiptService |
| application | backend/src/main/java/com/halerp/backend/receiving/application/InactiveMasterDataException.java | class InactiveMasterDataException |
| application | backend/src/main/java/com/halerp/backend/receiving/application/InboundReceiptItemData.java | interface InboundReceiptItemData |
| application | backend/src/main/java/com/halerp/backend/receiving/application/InvalidGoodsReceiptStateException.java | class InvalidGoodsReceiptStateException |
| application | backend/src/main/java/com/halerp/backend/receiving/application/InvalidWeightException.java | class InvalidWeightException |
| application | backend/src/main/java/com/halerp/backend/receiving/application/ProductUnitMismatchException.java | class ProductUnitMismatchException |
| application | backend/src/main/java/com/halerp/backend/receiving/application/ReceiptCompletionConflictException.java | class ReceiptCompletionConflictException |
| application | backend/src/main/java/com/halerp/backend/receiving/application/ReceivingItemValidator.java | class ReceivingItemValidator; record ItemKey |
| application | backend/src/main/java/com/halerp/backend/receiving/application/TenantBoundaryViolationException.java | class TenantBoundaryViolationException |
| domain | backend/src/main/java/com/halerp/backend/receiving/domain/GoodsReceipt.java | class GoodsReceipt |
| domain | backend/src/main/java/com/halerp/backend/receiving/domain/GoodsReceiptItem.java | class GoodsReceiptItem |
| domain | backend/src/main/java/com/halerp/backend/receiving/domain/GoodsReceiptStatus.java | enum GoodsReceiptStatus |
| persistence | backend/src/main/java/com/halerp/backend/receiving/persistence/GoodsReceiptItemRepository.java | interface GoodsReceiptItemRepository |
| persistence | backend/src/main/java/com/halerp/backend/receiving/persistence/GoodsReceiptRepository.java | interface GoodsReceiptRepository |

## report

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/report/api/ProfitabilityReportController.java | class ProfitabilityReportController |
| api | backend/src/main/java/com/halerp/backend/report/api/ReportController.java | class ReportController |
| api | backend/src/main/java/com/halerp/backend/report/api/dto/OperationalReportSummary.java | record OperationalReportSummary |
| api | backend/src/main/java/com/halerp/backend/report/api/dto/ReportPageResponse.java | record ReportPageResponse |
| application | backend/src/main/java/com/halerp/backend/report/application/AdvancedReportService.java | class AdvancedReportService |
| application | backend/src/main/java/com/halerp/backend/report/application/InvalidReportRequestException.java | class InvalidReportRequestException |
| application | backend/src/main/java/com/halerp/backend/report/application/OperationalReportService.java | class OperationalReportService |
| application | backend/src/main/java/com/halerp/backend/report/application/ProfitabilityReportService.java | class ProfitabilityReportService |
| application | backend/src/main/java/com/halerp/backend/report/application/ReportExportLimitException.java | class ReportExportLimitException |
| application | backend/src/main/java/com/halerp/backend/report/application/SafeCsvWriter.java | class SafeCsvWriter |
| persistence | backend/src/main/java/com/halerp/backend/report/persistence/TransactionReportProjection.java | interface TransactionReportProjection |

## sale

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/sale/api/SaleController.java | class SaleController |
| api | backend/src/main/java/com/halerp/backend/sale/api/dto/CreateSaleItemRequest.java | record CreateSaleItemRequest |
| api | backend/src/main/java/com/halerp/backend/sale/api/dto/CreateSaleRequest.java | record CreateSaleRequest |
| api | backend/src/main/java/com/halerp/backend/sale/api/dto/LastPriceResponse.java | record LastPriceResponse |
| api | backend/src/main/java/com/halerp/backend/sale/api/dto/SaleAllocationResponse.java | record SaleAllocationResponse |
| api | backend/src/main/java/com/halerp/backend/sale/api/dto/SaleItemResponse.java | record SaleItemResponse |
| api | backend/src/main/java/com/halerp/backend/sale/api/dto/SaleResponse.java | record SaleResponse |
| api | backend/src/main/java/com/halerp/backend/sale/api/dto/UpdateSaleRequest.java | record UpdateSaleRequest |
| application | backend/src/main/java/com/halerp/backend/sale/application/DuplicateSaleItemException.java | class DuplicateSaleItemException |
| application | backend/src/main/java/com/halerp/backend/sale/application/DuplicateSaleNumberException.java | class DuplicateSaleNumberException |
| application | backend/src/main/java/com/halerp/backend/sale/application/InactiveSaleMasterDataException.java | class InactiveSaleMasterDataException |
| application | backend/src/main/java/com/halerp/backend/sale/application/InsufficientStockException.java | class InsufficientStockException |
| application | backend/src/main/java/com/halerp/backend/sale/application/InvalidSaleAmountException.java | class InvalidSaleAmountException |
| application | backend/src/main/java/com/halerp/backend/sale/application/InvalidSaleStateException.java | class InvalidSaleStateException |
| application | backend/src/main/java/com/halerp/backend/sale/application/SaleCancellationConflictException.java | class SaleCancellationConflictException |
| application | backend/src/main/java/com/halerp/backend/sale/application/SaleCompletionConflictException.java | class SaleCompletionConflictException |
| application | backend/src/main/java/com/halerp/backend/sale/application/SaleLastPriceService.java | class SaleLastPriceService |
| application | backend/src/main/java/com/halerp/backend/sale/application/SaleNotFoundException.java | class SaleNotFoundException |
| application | backend/src/main/java/com/halerp/backend/sale/application/SaleProductUnitMismatchException.java | class SaleProductUnitMismatchException |
| application | backend/src/main/java/com/halerp/backend/sale/application/SaleService.java | class SaleService; record ItemKey; record CalculatedItem |
| application | backend/src/main/java/com/halerp/backend/sale/application/SaleTenantBoundaryViolationException.java | class SaleTenantBoundaryViolationException |
| domain | backend/src/main/java/com/halerp/backend/sale/domain/Sale.java | class Sale |
| domain | backend/src/main/java/com/halerp/backend/sale/domain/SaleItem.java | class SaleItem |
| domain | backend/src/main/java/com/halerp/backend/sale/domain/SaleItemLotAllocation.java | class SaleItemLotAllocation |
| domain | backend/src/main/java/com/halerp/backend/sale/domain/SaleStatus.java | enum SaleStatus |
| persistence | backend/src/main/java/com/halerp/backend/sale/persistence/LastPriceProjection.java | interface LastPriceProjection |
| persistence | backend/src/main/java/com/halerp/backend/sale/persistence/SaleItemLotAllocationRepository.java | interface SaleItemLotAllocationRepository |
| persistence | backend/src/main/java/com/halerp/backend/sale/persistence/SaleItemRepository.java | interface SaleItemRepository |
| persistence | backend/src/main/java/com/halerp/backend/sale/persistence/SaleRepository.java | interface SaleRepository |

## settlement

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/settlement/api/ProducerSettlementController.java | class ProducerSettlementController |
| api | backend/src/main/java/com/halerp/backend/settlement/api/dto/AddSettlementDeductionRequest.java | record AddSettlementDeductionRequest |
| api | backend/src/main/java/com/halerp/backend/settlement/api/dto/CreateProducerSettlementRequest.java | record CreateProducerSettlementRequest |
| api | backend/src/main/java/com/halerp/backend/settlement/api/dto/EligibleConsignmentSalePortionResponse.java | record EligibleConsignmentSalePortionResponse |
| api | backend/src/main/java/com/halerp/backend/settlement/api/dto/ProducerSettlementLineResponse.java | record ProducerSettlementLineResponse |
| api | backend/src/main/java/com/halerp/backend/settlement/api/dto/ProducerSettlementResponse.java | record ProducerSettlementResponse |
| api | backend/src/main/java/com/halerp/backend/settlement/api/dto/ReverseProducerSettlementRequest.java | record ReverseProducerSettlementRequest |
| api | backend/src/main/java/com/halerp/backend/settlement/api/dto/SettlementDeductionResponse.java | record SettlementDeductionResponse |
| api | backend/src/main/java/com/halerp/backend/settlement/api/dto/UpdateProducerSettlementDraftRequest.java | record UpdateProducerSettlementDraftRequest |
| application | backend/src/main/java/com/halerp/backend/settlement/application/InvalidProducerSettlementStateException.java | class InvalidProducerSettlementStateException |
| application | backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementConflictException.java | class ProducerSettlementConflictException |
| application | backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementNotFoundException.java | class ProducerSettlementNotFoundException |
| application | backend/src/main/java/com/halerp/backend/settlement/application/ProducerSettlementService.java | class ProducerSettlementService |
| domain | backend/src/main/java/com/halerp/backend/settlement/domain/ProducerConsignmentSettlement.java | class ProducerConsignmentSettlement |
| domain | backend/src/main/java/com/halerp/backend/settlement/domain/ProducerSettlementLine.java | class ProducerSettlementLine |
| domain | backend/src/main/java/com/halerp/backend/settlement/domain/ProducerSettlementStatus.java | enum ProducerSettlementStatus |
| domain | backend/src/main/java/com/halerp/backend/settlement/domain/SettlementDeduction.java | class SettlementDeduction |
| domain | backend/src/main/java/com/halerp/backend/settlement/domain/SettlementDeductionCategory.java | enum SettlementDeductionCategory |
| persistence | backend/src/main/java/com/halerp/backend/settlement/persistence/ProducerConsignmentSettlementRepository.java | interface ProducerConsignmentSettlementRepository |
| persistence | backend/src/main/java/com/halerp/backend/settlement/persistence/ProducerSettlementLineRepository.java | interface ProducerSettlementLineRepository |
| persistence | backend/src/main/java/com/halerp/backend/settlement/persistence/SettlementDeductionRepository.java | interface SettlementDeductionRepository |

## shared

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/shared/api/ApiErrorResponse.java | record ApiErrorResponse; record FieldError |
| api | backend/src/main/java/com/halerp/backend/shared/api/GlobalExceptionHandler.java | class GlobalExceptionHandler |
| api | backend/src/main/java/com/halerp/backend/shared/api/PageResponse.java | record PageResponse |
| api | backend/src/main/java/com/halerp/backend/shared/api/UniqueFieldMessages.java | class UniqueFieldMessages; record Entry |
| application | backend/src/main/java/com/halerp/backend/shared/application/CreateSubmissionService.java | class CreateSubmissionService |
| application | backend/src/main/java/com/halerp/backend/shared/application/InvalidDateRangeException.java | class InvalidDateRangeException |
| domain | backend/src/main/java/com/halerp/backend/shared/domain/UnitOfMeasure.java | enum UnitOfMeasure |
| security | backend/src/main/java/com/halerp/backend/shared/security/AccessControlService.java | class AccessControlService; record BranchScope |
| security | backend/src/main/java/com/halerp/backend/shared/security/AccountType.java | enum AccountType |
| security | backend/src/main/java/com/halerp/backend/shared/security/AuthenticatedUserPrincipal.java | record AuthenticatedUserPrincipal |
| configuration | backend/src/main/java/com/halerp/backend/shared/security/CorsProperties.java | record CorsProperties |
| security | backend/src/main/java/com/halerp/backend/shared/security/CurrentUser.java | class CurrentUser |
| security | backend/src/main/java/com/halerp/backend/shared/security/JwtAuthenticationFilter.java | class JwtAuthenticationFilter |
| configuration | backend/src/main/java/com/halerp/backend/shared/security/JwtProperties.java | record JwtProperties |
| security | backend/src/main/java/com/halerp/backend/shared/security/JwtTokenService.java | class JwtTokenService; record IssuedToken |
| security | backend/src/main/java/com/halerp/backend/shared/security/RestAccessDeniedHandler.java | class RestAccessDeniedHandler |
| security | backend/src/main/java/com/halerp/backend/shared/security/RestAuthenticationEntryPoint.java | class RestAuthenticationEntryPoint |
| configuration | backend/src/main/java/com/halerp/backend/shared/security/SecurityConfig.java | class SecurityConfig |
| security | backend/src/main/java/com/halerp/backend/shared/security/SubscriptionEnforcementFilter.java | class SubscriptionEnforcementFilter |
| support | backend/src/main/java/com/halerp/backend/shared/validation/InputRules.java | class InputRules |
| support | backend/src/main/java/com/halerp/backend/shared/validation/PasswordPolicy.java | class PasswordPolicy |
| support | backend/src/main/java/com/halerp/backend/shared/validation/SafeText.java | interface SafeText; class Validator |
| support | backend/src/main/java/com/halerp/backend/shared/validation/ValidEmail.java | interface ValidEmail; class Validator |
| support | backend/src/main/java/com/halerp/backend/shared/validation/ValidPhone.java | interface ValidPhone; class Validator |
| support | backend/src/main/java/com/halerp/backend/shared/validation/ValidTaxNumber.java | interface ValidTaxNumber; class Validator |
| support | backend/src/main/java/com/halerp/backend/shared/validation/ValidTcKn.java | interface ValidTcKn; class Validator |

## subscription

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/subscription/api/OrganizationSubscriptionController.java | class OrganizationSubscriptionController |
| api | backend/src/main/java/com/halerp/backend/subscription/api/SubscriptionOrderController.java | class SubscriptionOrderController |
| api | backend/src/main/java/com/halerp/backend/subscription/api/dto/ChangeSubscriptionProductRequest.java | record ChangeSubscriptionProductRequest |
| api | backend/src/main/java/com/halerp/backend/subscription/api/dto/CreateSubscriptionOrderRequest.java | record CreateSubscriptionOrderRequest |
| api | backend/src/main/java/com/halerp/backend/subscription/api/dto/CreateSubscriptionRequest.java | record CreateSubscriptionRequest |
| api | backend/src/main/java/com/halerp/backend/subscription/api/dto/ExtendSubscriptionRequest.java | record ExtendSubscriptionRequest |
| api | backend/src/main/java/com/halerp/backend/subscription/api/dto/RejectSubscriptionOrderRequest.java | record RejectSubscriptionOrderRequest |
| api | backend/src/main/java/com/halerp/backend/subscription/api/dto/SubscriptionOrderResponse.java | record SubscriptionOrderResponse |
| api | backend/src/main/java/com/halerp/backend/subscription/api/dto/SubscriptionResponse.java | record SubscriptionResponse |
| api | backend/src/main/java/com/halerp/backend/subscription/api/dto/TenantSubscriptionOverviewResponse.java | record TenantSubscriptionOverviewResponse |
| api | backend/src/main/java/com/halerp/backend/subscription/api/dto/TenantSubscriptionPriceResponse.java | record TenantSubscriptionPriceResponse |
| api | backend/src/main/java/com/halerp/backend/subscription/api/dto/TenantSubscriptionProductResponse.java | record TenantSubscriptionProductResponse |
| application | backend/src/main/java/com/halerp/backend/subscription/application/InvalidSubscriptionRequestException.java | class InvalidSubscriptionRequestException |
| application | backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionConflictException.java | class SubscriptionConflictException |
| application | backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionNotFoundException.java | class SubscriptionNotFoundException |
| application | backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionOrderException.java | class SubscriptionOrderException |
| application | backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionOrderService.java | class SubscriptionOrderService |
| application | backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionReceiptStorage.java | class SubscriptionReceiptStorage; record ValidatedFile; record StoredReceipt; record ReceiptResource |
| application | backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionService.java | class SubscriptionService |
| application | backend/src/main/java/com/halerp/backend/subscription/application/TenantSubscriptionQueryService.java | class TenantSubscriptionQueryService |
| domain | backend/src/main/java/com/halerp/backend/subscription/domain/OrganizationSubscription.java | class OrganizationSubscription |
| domain | backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionAccessStatus.java | enum SubscriptionAccessStatus |
| domain | backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionDurationUnit.java | enum SubscriptionDurationUnit |
| domain | backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionEvent.java | class SubscriptionEvent |
| domain | backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionOrder.java | class SubscriptionOrder; record Receipt |
| domain | backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionOrderStatus.java | enum SubscriptionOrderStatus |
| domain | backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionPeriod.java | class SubscriptionPeriod |
| domain | backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionStatus.java | enum SubscriptionStatus |
| persistence | backend/src/main/java/com/halerp/backend/subscription/persistence/OrganizationSubscriptionRepository.java | interface OrganizationSubscriptionRepository; interface SubscriptionAccessView |
| persistence | backend/src/main/java/com/halerp/backend/subscription/persistence/SubscriptionEventRepository.java | interface SubscriptionEventRepository |
| persistence | backend/src/main/java/com/halerp/backend/subscription/persistence/SubscriptionOrderRepository.java | interface SubscriptionOrderRepository |

## support

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/support/api/DiagnosticsController.java | class DiagnosticsController; record DiagnosticsResponse |
| application | backend/src/main/java/com/halerp/backend/support/application/ApplicationInfoContributor.java | class ApplicationInfoContributor |

## treasury

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/treasury/api/TreasuryController.java | class TreasuryController |
| api | backend/src/main/java/com/halerp/backend/treasury/api/TreasuryStatementController.java | class TreasuryStatementController |
| api | backend/src/main/java/com/halerp/backend/treasury/api/TreasuryTransferController.java | class TreasuryTransferController |
| api | backend/src/main/java/com/halerp/backend/treasury/api/dto/CreateTreasuryAccountRequest.java | record CreateTreasuryAccountRequest |
| api | backend/src/main/java/com/halerp/backend/treasury/api/dto/CreateTreasuryTransferRequest.java | record CreateTreasuryTransferRequest |
| api | backend/src/main/java/com/halerp/backend/treasury/api/dto/TreasuryAccountResponse.java | record TreasuryAccountResponse |
| api | backend/src/main/java/com/halerp/backend/treasury/api/dto/TreasuryActiveRequest.java | record TreasuryActiveRequest |
| api | backend/src/main/java/com/halerp/backend/treasury/api/dto/TreasuryMovementResponse.java | record TreasuryMovementResponse |
| api | backend/src/main/java/com/halerp/backend/treasury/api/dto/TreasuryOpeningBalanceRequest.java | record TreasuryOpeningBalanceRequest |
| api | backend/src/main/java/com/halerp/backend/treasury/api/dto/TreasuryStatementResponse.java | record TreasuryStatementResponse |
| api | backend/src/main/java/com/halerp/backend/treasury/api/dto/TreasuryTransferResponse.java | record TreasuryTransferResponse |
| application | backend/src/main/java/com/halerp/backend/treasury/application/TreasuryAccountService.java | class TreasuryAccountService |
| application | backend/src/main/java/com/halerp/backend/treasury/application/TreasuryConflictException.java | class TreasuryConflictException |
| application | backend/src/main/java/com/halerp/backend/treasury/application/TreasuryLedgerService.java | class TreasuryLedgerService |
| application | backend/src/main/java/com/halerp/backend/treasury/application/TreasuryNotFoundException.java | class TreasuryNotFoundException |
| application | backend/src/main/java/com/halerp/backend/treasury/application/TreasuryQueryService.java | class TreasuryQueryService |
| application | backend/src/main/java/com/halerp/backend/treasury/application/TreasuryRequestException.java | class TreasuryRequestException |
| application | backend/src/main/java/com/halerp/backend/treasury/application/TreasuryTenantBoundaryException.java | class TreasuryTenantBoundaryException |
| application | backend/src/main/java/com/halerp/backend/treasury/application/TreasuryTransferService.java | class TreasuryTransferService |
| domain | backend/src/main/java/com/halerp/backend/treasury/domain/TreasuryAccount.java | class TreasuryAccount |
| domain | backend/src/main/java/com/halerp/backend/treasury/domain/TreasuryAccountType.java | enum TreasuryAccountType |
| domain | backend/src/main/java/com/halerp/backend/treasury/domain/TreasuryMovement.java | class TreasuryMovement |
| domain | backend/src/main/java/com/halerp/backend/treasury/domain/TreasuryMovementType.java | enum TreasuryMovementType |
| domain | backend/src/main/java/com/halerp/backend/treasury/domain/TreasuryReferenceType.java | enum TreasuryReferenceType |
| domain | backend/src/main/java/com/halerp/backend/treasury/domain/TreasuryTransfer.java | class TreasuryTransfer |
| domain | backend/src/main/java/com/halerp/backend/treasury/domain/TreasuryTransferStatus.java | enum TreasuryTransferStatus |
| persistence | backend/src/main/java/com/halerp/backend/treasury/persistence/TreasuryAccountRepository.java | interface TreasuryAccountRepository |
| persistence | backend/src/main/java/com/halerp/backend/treasury/persistence/TreasuryBalanceProjection.java | interface TreasuryBalanceProjection |
| persistence | backend/src/main/java/com/halerp/backend/treasury/persistence/TreasuryMovementRepository.java | interface TreasuryMovementRepository |
| persistence | backend/src/main/java/com/halerp/backend/treasury/persistence/TreasuryTransferRepository.java | interface TreasuryTransferRepository |

## user

| Layer | File | Declarations |
| --- | --- | --- |
| api | backend/src/main/java/com/halerp/backend/user/api/UserController.java | class UserController |
| api | backend/src/main/java/com/halerp/backend/user/api/dto/CreateUserRequest.java | record CreateUserRequest |
| api | backend/src/main/java/com/halerp/backend/user/api/dto/ResetPasswordRequest.java | record ResetPasswordRequest |
| api | backend/src/main/java/com/halerp/backend/user/api/dto/UpdateUserAccessRequest.java | record UpdateUserAccessRequest |
| api | backend/src/main/java/com/halerp/backend/user/api/dto/UpdateUserProfileRequest.java | record UpdateUserProfileRequest |
| api | backend/src/main/java/com/halerp/backend/user/api/dto/UserBranchResponse.java | record UserBranchResponse |
| api | backend/src/main/java/com/halerp/backend/user/api/dto/UserResponse.java | record UserResponse |
| application | backend/src/main/java/com/halerp/backend/user/application/BootstrapAdminInitializer.java | class BootstrapAdminInitializer |
| application | backend/src/main/java/com/halerp/backend/user/application/DuplicateUsernameException.java | class DuplicateUsernameException |
| application | backend/src/main/java/com/halerp/backend/user/application/InvalidPasswordException.java | class InvalidPasswordException |
| application | backend/src/main/java/com/halerp/backend/user/application/InvalidUserBranchException.java | class InvalidUserBranchException |
| application | backend/src/main/java/com/halerp/backend/user/application/UserAccessConflictException.java | class UserAccessConflictException |
| application | backend/src/main/java/com/halerp/backend/user/application/UserNotFoundException.java | class UserNotFoundException |
| application | backend/src/main/java/com/halerp/backend/user/application/UserService.java | class UserService |
| domain | backend/src/main/java/com/halerp/backend/user/domain/AppUser.java | class AppUser |
| domain | backend/src/main/java/com/halerp/backend/user/domain/UserBranchAccess.java | class UserBranchAccess |
| domain | backend/src/main/java/com/halerp/backend/user/domain/UserRole.java | enum UserRole |
| persistence | backend/src/main/java/com/halerp/backend/user/persistence/AppUserRepository.java | interface AppUserRepository; interface OrganizationUserCount |
| persistence | backend/src/main/java/com/halerp/backend/user/persistence/UserBranchAccessRepository.java | interface UserBranchAccessRepository |

