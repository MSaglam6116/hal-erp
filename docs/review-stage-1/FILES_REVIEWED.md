# Files actually inspected in Stage 1

Authoritative file identities and batch assignments come from Stage 0. Every checked entry below had its entire source text inspected for this Stage. This is not runtime validation or a review of all business behavior in a mixed-purpose file. Files imported or referenced by these sources are not implicitly covered.

Total: **207** files; **129** backend and **78** desktop. **900** other Stage 0 entries remain unreviewed in this Stage.

The full 1,107-entry checklist is in `coverage-checklist.csv`; the inspected subset, source line counts and SHA-256 snapshots are in `reviewed-files.csv`. Stage 0 files have not been rewritten.

| Stage 0 review group | Inspected files | Lines |
| --- | ---: | ---: |
| backend/auth/api | 6 | 74 |
| backend/auth/application | 4 | 295 |
| backend/organization/api | 11 | 309 |
| backend/organization/application | 10 | 429 |
| backend/organization/domain | 5 | 314 |
| backend/organization/persistence | 3 | 87 |
| backend/platform/api | 8 | 249 |
| backend/platform/application | 4 | 273 |
| backend/platform/domain | 1 | 63 |
| backend/platform/persistence | 1 | 14 |
| backend/shared/api | 4 | 547 |
| backend/shared/application | 2 | 74 |
| backend/shared/configuration | 3 | 138 |
| backend/shared/domain | 1 | 10 |
| backend/shared/security | 9 | 530 |
| backend/shared/support | 7 | 362 |
| backend/subscription/api | 12 | 220 |
| backend/subscription/application | 8 | 789 |
| backend/subscription/domain | 8 | 459 |
| backend/subscription/persistence | 3 | 102 |
| backend/user/api | 7 | 111 |
| backend/user/application | 7 | 354 |
| backend/user/domain | 3 | 131 |
| backend/user/persistence | 2 | 50 |
| desktop/definitions/API client | 1 | 47 |
| desktop/definitions/component / context | 2 | 46 |
| desktop/definitions/page | 2 | 56 |
| desktop/definitions/types | 1 | 61 |
| desktop/platform/API client | 1 | 52 |
| desktop/platform/page | 3 | 208 |
| desktop/renderer/api/API client | 1 | 102 |
| desktop/renderer/auth/component / context | 1 | 156 |
| desktop/renderer/auth/types | 1 | 72 |
| desktop/renderer/component / context | 2 | 224 |
| desktop/renderer/routes/component / context | 5 | 347 |
| desktop/renderer/routes/hook | 1 | 29 |
| desktop/renderer/routes/page | 1 | 143 |
| desktop/renderer/routes/shared utility / configuration | 1 | 27 |
| desktop/renderer/shared utility / configuration | 1 | 105 |
| desktop/renderer/shared/component / context | 18 | 587 |
| desktop/renderer/shared/hook | 3 | 43 |
| desktop/renderer/shared/shared utility / configuration | 10 | 420 |
| desktop/renderer/shortcuts/component / context | 1 | 128 |
| desktop/renderer/shortcuts/shared utility / configuration | 1 | 54 |
| desktop/renderer/types | 1 | 21 |
| desktop/shared/shared utility / configuration | 3 | 52 |
| desktop/subscription/API client | 1 | 22 |
| desktop/subscription/component / context | 1 | 6 |
| desktop/subscription/page | 1 | 222 |
| desktop/subscription/shared utility / configuration | 1 | 33 |
| desktop/subscription/types | 1 | 75 |
| desktop/users/API client | 1 | 22 |
| desktop/users/component / context | 3 | 29 |
| desktop/users/page | 6 | 200 |
| desktop/users/shared utility / configuration | 1 | 11 |
| desktop/users/types | 1 | 29 |

## Batch completion

Complete Stage 1 batches: B001, B002, B003, B004, B005, B006, B007, B008, B009, B010, B011, B012, B013, B014, B015, B016, B022, B023, B024, B025, B184, B185, B186, B187, B188, B189, B190, B191, B192, B193, B194, B195, B196, B197, B198, B199, B200, B201, B202, B204, B215, B216, B217, B218, B219, B220, B227, B228, B229, B230, B231.

Supplemental files are individual entries in B017–B021, B146–B149, B170 and B172. Those batches remain partially reviewed; their other files are not covered.

## backend/auth/api

- [x] `B007` [backend/src/main/java/com/halerp/backend/auth/api/AuthController.java](../../backend/src/main/java/com/halerp/backend/auth/api/AuthController.java) — entire source inspected, Stage 1 scope.
- [x] `B007` [backend/src/main/java/com/halerp/backend/auth/api/dto/ChangePasswordRequest.java](../../backend/src/main/java/com/halerp/backend/auth/api/dto/ChangePasswordRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B007` [backend/src/main/java/com/halerp/backend/auth/api/dto/LoginRequest.java](../../backend/src/main/java/com/halerp/backend/auth/api/dto/LoginRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B007` [backend/src/main/java/com/halerp/backend/auth/api/dto/LoginResponse.java](../../backend/src/main/java/com/halerp/backend/auth/api/dto/LoginResponse.java) — entire source inspected, Stage 1 scope.
- [x] `B007` [backend/src/main/java/com/halerp/backend/auth/api/dto/PlatformLoginRequest.java](../../backend/src/main/java/com/halerp/backend/auth/api/dto/PlatformLoginRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B007` [backend/src/main/java/com/halerp/backend/auth/api/dto/SessionUserResponse.java](../../backend/src/main/java/com/halerp/backend/auth/api/dto/SessionUserResponse.java) — entire source inspected, Stage 1 scope.

## backend/auth/application

- [x] `B008` [backend/src/main/java/com/halerp/backend/auth/application/AuthService.java](../../backend/src/main/java/com/halerp/backend/auth/application/AuthService.java) — entire source inspected, Stage 1 scope.
- [x] `B008` [backend/src/main/java/com/halerp/backend/auth/application/InvalidCredentialsException.java](../../backend/src/main/java/com/halerp/backend/auth/application/InvalidCredentialsException.java) — entire source inspected, Stage 1 scope.
- [x] `B008` [backend/src/main/java/com/halerp/backend/auth/application/LoginAttemptLimiter.java](../../backend/src/main/java/com/halerp/backend/auth/application/LoginAttemptLimiter.java) — entire source inspected, Stage 1 scope.
- [x] `B008` [backend/src/main/java/com/halerp/backend/auth/application/TooManyLoginAttemptsException.java](../../backend/src/main/java/com/halerp/backend/auth/application/TooManyLoginAttemptsException.java) — entire source inspected, Stage 1 scope.

## backend/organization/api

- [x] `B009` [backend/src/main/java/com/halerp/backend/organization/api/BranchController.java](../../backend/src/main/java/com/halerp/backend/organization/api/BranchController.java) — entire source inspected, Stage 1 scope.
- [x] `B009` [backend/src/main/java/com/halerp/backend/organization/api/CompanyController.java](../../backend/src/main/java/com/halerp/backend/organization/api/CompanyController.java) — entire source inspected, Stage 1 scope.
- [x] `B009` [backend/src/main/java/com/halerp/backend/organization/api/OrganizationController.java](../../backend/src/main/java/com/halerp/backend/organization/api/OrganizationController.java) — entire source inspected, Stage 1 scope.
- [x] `B009` [backend/src/main/java/com/halerp/backend/organization/api/dto/BranchResponse.java](../../backend/src/main/java/com/halerp/backend/organization/api/dto/BranchResponse.java) — entire source inspected, Stage 1 scope.
- [x] `B009` [backend/src/main/java/com/halerp/backend/organization/api/dto/CompanyResponse.java](../../backend/src/main/java/com/halerp/backend/organization/api/dto/CompanyResponse.java) — entire source inspected, Stage 1 scope.
- [x] `B009` [backend/src/main/java/com/halerp/backend/organization/api/dto/CreateBranchRequest.java](../../backend/src/main/java/com/halerp/backend/organization/api/dto/CreateBranchRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B009` [backend/src/main/java/com/halerp/backend/organization/api/dto/CreateCompanyRequest.java](../../backend/src/main/java/com/halerp/backend/organization/api/dto/CreateCompanyRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B009` [backend/src/main/java/com/halerp/backend/organization/api/dto/CreateOrganizationRequest.java](../../backend/src/main/java/com/halerp/backend/organization/api/dto/CreateOrganizationRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B009` [backend/src/main/java/com/halerp/backend/organization/api/dto/OrganizationResponse.java](../../backend/src/main/java/com/halerp/backend/organization/api/dto/OrganizationResponse.java) — entire source inspected, Stage 1 scope.
- [x] `B009` [backend/src/main/java/com/halerp/backend/organization/api/dto/UpdateActiveRequest.java](../../backend/src/main/java/com/halerp/backend/organization/api/dto/UpdateActiveRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B009` [backend/src/main/java/com/halerp/backend/organization/api/dto/UpdateOperatingModeRequest.java](../../backend/src/main/java/com/halerp/backend/organization/api/dto/UpdateOperatingModeRequest.java) — entire source inspected, Stage 1 scope.

## backend/organization/application

- [x] `B010` [backend/src/main/java/com/halerp/backend/organization/application/BranchNotFoundException.java](../../backend/src/main/java/com/halerp/backend/organization/application/BranchNotFoundException.java) — entire source inspected, Stage 1 scope.
- [x] `B010` [backend/src/main/java/com/halerp/backend/organization/application/BranchService.java](../../backend/src/main/java/com/halerp/backend/organization/application/BranchService.java) — entire source inspected, Stage 1 scope.
- [x] `B010` [backend/src/main/java/com/halerp/backend/organization/application/CompanyNotFoundException.java](../../backend/src/main/java/com/halerp/backend/organization/application/CompanyNotFoundException.java) — entire source inspected, Stage 1 scope.
- [x] `B010` [backend/src/main/java/com/halerp/backend/organization/application/CompanyService.java](../../backend/src/main/java/com/halerp/backend/organization/application/CompanyService.java) — entire source inspected, Stage 1 scope.
- [x] `B010` [backend/src/main/java/com/halerp/backend/organization/application/DuplicateBranchCodeException.java](../../backend/src/main/java/com/halerp/backend/organization/application/DuplicateBranchCodeException.java) — entire source inspected, Stage 1 scope.
- [x] `B010` [backend/src/main/java/com/halerp/backend/organization/application/DuplicateOrganizationCodeException.java](../../backend/src/main/java/com/halerp/backend/organization/application/DuplicateOrganizationCodeException.java) — entire source inspected, Stage 1 scope.
- [x] `B010` [backend/src/main/java/com/halerp/backend/organization/application/OperatingModeViolationException.java](../../backend/src/main/java/com/halerp/backend/organization/application/OperatingModeViolationException.java) — entire source inspected, Stage 1 scope.
- [x] `B010` [backend/src/main/java/com/halerp/backend/organization/application/OrganizationNotFoundException.java](../../backend/src/main/java/com/halerp/backend/organization/application/OrganizationNotFoundException.java) — entire source inspected, Stage 1 scope.
- [x] `B010` [backend/src/main/java/com/halerp/backend/organization/application/OrganizationService.java](../../backend/src/main/java/com/halerp/backend/organization/application/OrganizationService.java) — entire source inspected, Stage 1 scope.
- [x] `B010` [backend/src/main/java/com/halerp/backend/organization/application/OrganizationStructureConflictException.java](../../backend/src/main/java/com/halerp/backend/organization/application/OrganizationStructureConflictException.java) — entire source inspected, Stage 1 scope.

## backend/organization/domain

- [x] `B011` [backend/src/main/java/com/halerp/backend/organization/domain/Branch.java](../../backend/src/main/java/com/halerp/backend/organization/domain/Branch.java) — entire source inspected, Stage 1 scope.
- [x] `B011` [backend/src/main/java/com/halerp/backend/organization/domain/BusinessMode.java](../../backend/src/main/java/com/halerp/backend/organization/domain/BusinessMode.java) — entire source inspected, Stage 1 scope.
- [x] `B011` [backend/src/main/java/com/halerp/backend/organization/domain/Company.java](../../backend/src/main/java/com/halerp/backend/organization/domain/Company.java) — entire source inspected, Stage 1 scope.
- [x] `B011` [backend/src/main/java/com/halerp/backend/organization/domain/OperatingModePolicy.java](../../backend/src/main/java/com/halerp/backend/organization/domain/OperatingModePolicy.java) — entire source inspected, Stage 1 scope.
- [x] `B011` [backend/src/main/java/com/halerp/backend/organization/domain/Organization.java](../../backend/src/main/java/com/halerp/backend/organization/domain/Organization.java) — entire source inspected, Stage 1 scope.

## backend/organization/persistence

- [x] `B012` [backend/src/main/java/com/halerp/backend/organization/persistence/BranchRepository.java](../../backend/src/main/java/com/halerp/backend/organization/persistence/BranchRepository.java) — entire source inspected, Stage 1 scope.
- [x] `B012` [backend/src/main/java/com/halerp/backend/organization/persistence/CompanyRepository.java](../../backend/src/main/java/com/halerp/backend/organization/persistence/CompanyRepository.java) — entire source inspected, Stage 1 scope.
- [x] `B012` [backend/src/main/java/com/halerp/backend/organization/persistence/OrganizationRepository.java](../../backend/src/main/java/com/halerp/backend/organization/persistence/OrganizationRepository.java) — entire source inspected, Stage 1 scope.

## backend/platform/api

- [x] `B017` [backend/src/main/java/com/halerp/backend/platform/api/PlatformAuthController.java](../../backend/src/main/java/com/halerp/backend/platform/api/PlatformAuthController.java) — entire source inspected, Stage 1 scope.
- [x] `B017` [backend/src/main/java/com/halerp/backend/platform/api/PlatformOrganizationController.java](../../backend/src/main/java/com/halerp/backend/platform/api/PlatformOrganizationController.java) — entire source inspected, Stage 1 scope.
- [x] `B017` [backend/src/main/java/com/halerp/backend/platform/api/PlatformSubscriptionController.java](../../backend/src/main/java/com/halerp/backend/platform/api/PlatformSubscriptionController.java) — entire source inspected, Stage 1 scope.
- [x] `B017` [backend/src/main/java/com/halerp/backend/platform/api/PlatformSubscriptionOrderController.java](../../backend/src/main/java/com/halerp/backend/platform/api/PlatformSubscriptionOrderController.java) — entire source inspected, Stage 1 scope.
- [x] `B017` [backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformOrganizationDetailResponse.java](../../backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformOrganizationDetailResponse.java) — entire source inspected, Stage 1 scope.
- [x] `B017` [backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformOrganizationResponse.java](../../backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformOrganizationResponse.java) — entire source inspected, Stage 1 scope.
- [x] `B018` [backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformProvisioningRequest.java](../../backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformProvisioningRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B018` [backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformProvisioningResponse.java](../../backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformProvisioningResponse.java) — entire source inspected, Stage 1 scope.

## backend/platform/application

- [x] `B019` [backend/src/main/java/com/halerp/backend/platform/application/PlatformAdminInitializer.java](../../backend/src/main/java/com/halerp/backend/platform/application/PlatformAdminInitializer.java) — entire source inspected, Stage 1 scope.
- [x] `B019` [backend/src/main/java/com/halerp/backend/platform/application/PlatformOrganizationService.java](../../backend/src/main/java/com/halerp/backend/platform/application/PlatformOrganizationService.java) — entire source inspected, Stage 1 scope.
- [x] `B019` [backend/src/main/java/com/halerp/backend/platform/application/PlatformProvisioningConflictException.java](../../backend/src/main/java/com/halerp/backend/platform/application/PlatformProvisioningConflictException.java) — entire source inspected, Stage 1 scope.
- [x] `B019` [backend/src/main/java/com/halerp/backend/platform/application/PlatformProvisioningService.java](../../backend/src/main/java/com/halerp/backend/platform/application/PlatformProvisioningService.java) — entire source inspected, Stage 1 scope.

## backend/platform/domain

- [x] `B020` [backend/src/main/java/com/halerp/backend/platform/domain/PlatformUser.java](../../backend/src/main/java/com/halerp/backend/platform/domain/PlatformUser.java) — entire source inspected, Stage 1 scope.

## backend/platform/persistence

- [x] `B021` [backend/src/main/java/com/halerp/backend/platform/persistence/PlatformUserRepository.java](../../backend/src/main/java/com/halerp/backend/platform/persistence/PlatformUserRepository.java) — entire source inspected, Stage 1 scope.

## backend/shared/api

- [x] `B001` [backend/src/main/java/com/halerp/backend/shared/api/ApiErrorResponse.java](../../backend/src/main/java/com/halerp/backend/shared/api/ApiErrorResponse.java) — entire source inspected, Stage 1 scope.
- [x] `B001` [backend/src/main/java/com/halerp/backend/shared/api/GlobalExceptionHandler.java](../../backend/src/main/java/com/halerp/backend/shared/api/GlobalExceptionHandler.java) — entire source inspected, Stage 1 scope.
- [x] `B001` [backend/src/main/java/com/halerp/backend/shared/api/PageResponse.java](../../backend/src/main/java/com/halerp/backend/shared/api/PageResponse.java) — entire source inspected, Stage 1 scope.
- [x] `B001` [backend/src/main/java/com/halerp/backend/shared/api/UniqueFieldMessages.java](../../backend/src/main/java/com/halerp/backend/shared/api/UniqueFieldMessages.java) — entire source inspected, Stage 1 scope.

## backend/shared/application

- [x] `B002` [backend/src/main/java/com/halerp/backend/shared/application/CreateSubmissionService.java](../../backend/src/main/java/com/halerp/backend/shared/application/CreateSubmissionService.java) — entire source inspected, Stage 1 scope.
- [x] `B002` [backend/src/main/java/com/halerp/backend/shared/application/InvalidDateRangeException.java](../../backend/src/main/java/com/halerp/backend/shared/application/InvalidDateRangeException.java) — entire source inspected, Stage 1 scope.

## backend/shared/configuration

- [x] `B003` [backend/src/main/java/com/halerp/backend/shared/security/CorsProperties.java](../../backend/src/main/java/com/halerp/backend/shared/security/CorsProperties.java) — entire source inspected, Stage 1 scope.
- [x] `B003` [backend/src/main/java/com/halerp/backend/shared/security/JwtProperties.java](../../backend/src/main/java/com/halerp/backend/shared/security/JwtProperties.java) — entire source inspected, Stage 1 scope.
- [x] `B003` [backend/src/main/java/com/halerp/backend/shared/security/SecurityConfig.java](../../backend/src/main/java/com/halerp/backend/shared/security/SecurityConfig.java) — entire source inspected, Stage 1 scope.

## backend/shared/domain

- [x] `B004` [backend/src/main/java/com/halerp/backend/shared/domain/UnitOfMeasure.java](../../backend/src/main/java/com/halerp/backend/shared/domain/UnitOfMeasure.java) — entire source inspected, Stage 1 scope.

## backend/shared/security

- [x] `B005` [backend/src/main/java/com/halerp/backend/shared/security/AccessControlService.java](../../backend/src/main/java/com/halerp/backend/shared/security/AccessControlService.java) — entire source inspected, Stage 1 scope.
- [x] `B005` [backend/src/main/java/com/halerp/backend/shared/security/AccountType.java](../../backend/src/main/java/com/halerp/backend/shared/security/AccountType.java) — entire source inspected, Stage 1 scope.
- [x] `B005` [backend/src/main/java/com/halerp/backend/shared/security/AuthenticatedUserPrincipal.java](../../backend/src/main/java/com/halerp/backend/shared/security/AuthenticatedUserPrincipal.java) — entire source inspected, Stage 1 scope.
- [x] `B005` [backend/src/main/java/com/halerp/backend/shared/security/CurrentUser.java](../../backend/src/main/java/com/halerp/backend/shared/security/CurrentUser.java) — entire source inspected, Stage 1 scope.
- [x] `B005` [backend/src/main/java/com/halerp/backend/shared/security/JwtAuthenticationFilter.java](../../backend/src/main/java/com/halerp/backend/shared/security/JwtAuthenticationFilter.java) — entire source inspected, Stage 1 scope.
- [x] `B005` [backend/src/main/java/com/halerp/backend/shared/security/JwtTokenService.java](../../backend/src/main/java/com/halerp/backend/shared/security/JwtTokenService.java) — entire source inspected, Stage 1 scope.
- [x] `B005` [backend/src/main/java/com/halerp/backend/shared/security/RestAccessDeniedHandler.java](../../backend/src/main/java/com/halerp/backend/shared/security/RestAccessDeniedHandler.java) — entire source inspected, Stage 1 scope.
- [x] `B005` [backend/src/main/java/com/halerp/backend/shared/security/RestAuthenticationEntryPoint.java](../../backend/src/main/java/com/halerp/backend/shared/security/RestAuthenticationEntryPoint.java) — entire source inspected, Stage 1 scope.
- [x] `B005` [backend/src/main/java/com/halerp/backend/shared/security/SubscriptionEnforcementFilter.java](../../backend/src/main/java/com/halerp/backend/shared/security/SubscriptionEnforcementFilter.java) — entire source inspected, Stage 1 scope.

## backend/shared/support

- [x] `B006` [backend/src/main/java/com/halerp/backend/shared/validation/InputRules.java](../../backend/src/main/java/com/halerp/backend/shared/validation/InputRules.java) — entire source inspected, Stage 1 scope.
- [x] `B006` [backend/src/main/java/com/halerp/backend/shared/validation/PasswordPolicy.java](../../backend/src/main/java/com/halerp/backend/shared/validation/PasswordPolicy.java) — entire source inspected, Stage 1 scope.
- [x] `B006` [backend/src/main/java/com/halerp/backend/shared/validation/SafeText.java](../../backend/src/main/java/com/halerp/backend/shared/validation/SafeText.java) — entire source inspected, Stage 1 scope.
- [x] `B006` [backend/src/main/java/com/halerp/backend/shared/validation/ValidEmail.java](../../backend/src/main/java/com/halerp/backend/shared/validation/ValidEmail.java) — entire source inspected, Stage 1 scope.
- [x] `B006` [backend/src/main/java/com/halerp/backend/shared/validation/ValidPhone.java](../../backend/src/main/java/com/halerp/backend/shared/validation/ValidPhone.java) — entire source inspected, Stage 1 scope.
- [x] `B006` [backend/src/main/java/com/halerp/backend/shared/validation/ValidTaxNumber.java](../../backend/src/main/java/com/halerp/backend/shared/validation/ValidTaxNumber.java) — entire source inspected, Stage 1 scope.
- [x] `B006` [backend/src/main/java/com/halerp/backend/shared/validation/ValidTcKn.java](../../backend/src/main/java/com/halerp/backend/shared/validation/ValidTcKn.java) — entire source inspected, Stage 1 scope.

## backend/subscription/api

- [x] `B022` [backend/src/main/java/com/halerp/backend/subscription/api/OrganizationSubscriptionController.java](../../backend/src/main/java/com/halerp/backend/subscription/api/OrganizationSubscriptionController.java) — entire source inspected, Stage 1 scope.
- [x] `B022` [backend/src/main/java/com/halerp/backend/subscription/api/SubscriptionOrderController.java](../../backend/src/main/java/com/halerp/backend/subscription/api/SubscriptionOrderController.java) — entire source inspected, Stage 1 scope.
- [x] `B022` [backend/src/main/java/com/halerp/backend/subscription/api/dto/ChangeSubscriptionProductRequest.java](../../backend/src/main/java/com/halerp/backend/subscription/api/dto/ChangeSubscriptionProductRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B022` [backend/src/main/java/com/halerp/backend/subscription/api/dto/CreateSubscriptionOrderRequest.java](../../backend/src/main/java/com/halerp/backend/subscription/api/dto/CreateSubscriptionOrderRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B022` [backend/src/main/java/com/halerp/backend/subscription/api/dto/CreateSubscriptionRequest.java](../../backend/src/main/java/com/halerp/backend/subscription/api/dto/CreateSubscriptionRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B022` [backend/src/main/java/com/halerp/backend/subscription/api/dto/ExtendSubscriptionRequest.java](../../backend/src/main/java/com/halerp/backend/subscription/api/dto/ExtendSubscriptionRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B022` [backend/src/main/java/com/halerp/backend/subscription/api/dto/RejectSubscriptionOrderRequest.java](../../backend/src/main/java/com/halerp/backend/subscription/api/dto/RejectSubscriptionOrderRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B022` [backend/src/main/java/com/halerp/backend/subscription/api/dto/SubscriptionOrderResponse.java](../../backend/src/main/java/com/halerp/backend/subscription/api/dto/SubscriptionOrderResponse.java) — entire source inspected, Stage 1 scope.
- [x] `B022` [backend/src/main/java/com/halerp/backend/subscription/api/dto/SubscriptionResponse.java](../../backend/src/main/java/com/halerp/backend/subscription/api/dto/SubscriptionResponse.java) — entire source inspected, Stage 1 scope.
- [x] `B022` [backend/src/main/java/com/halerp/backend/subscription/api/dto/TenantSubscriptionOverviewResponse.java](../../backend/src/main/java/com/halerp/backend/subscription/api/dto/TenantSubscriptionOverviewResponse.java) — entire source inspected, Stage 1 scope.
- [x] `B022` [backend/src/main/java/com/halerp/backend/subscription/api/dto/TenantSubscriptionPriceResponse.java](../../backend/src/main/java/com/halerp/backend/subscription/api/dto/TenantSubscriptionPriceResponse.java) — entire source inspected, Stage 1 scope.
- [x] `B022` [backend/src/main/java/com/halerp/backend/subscription/api/dto/TenantSubscriptionProductResponse.java](../../backend/src/main/java/com/halerp/backend/subscription/api/dto/TenantSubscriptionProductResponse.java) — entire source inspected, Stage 1 scope.

## backend/subscription/application

- [x] `B023` [backend/src/main/java/com/halerp/backend/subscription/application/InvalidSubscriptionRequestException.java](../../backend/src/main/java/com/halerp/backend/subscription/application/InvalidSubscriptionRequestException.java) — entire source inspected, Stage 1 scope.
- [x] `B023` [backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionConflictException.java](../../backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionConflictException.java) — entire source inspected, Stage 1 scope.
- [x] `B023` [backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionNotFoundException.java](../../backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionNotFoundException.java) — entire source inspected, Stage 1 scope.
- [x] `B023` [backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionOrderException.java](../../backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionOrderException.java) — entire source inspected, Stage 1 scope.
- [x] `B023` [backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionOrderService.java](../../backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionOrderService.java) — entire source inspected, Stage 1 scope.
- [x] `B023` [backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionReceiptStorage.java](../../backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionReceiptStorage.java) — entire source inspected, Stage 1 scope.
- [x] `B023` [backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionService.java](../../backend/src/main/java/com/halerp/backend/subscription/application/SubscriptionService.java) — entire source inspected, Stage 1 scope.
- [x] `B023` [backend/src/main/java/com/halerp/backend/subscription/application/TenantSubscriptionQueryService.java](../../backend/src/main/java/com/halerp/backend/subscription/application/TenantSubscriptionQueryService.java) — entire source inspected, Stage 1 scope.

## backend/subscription/domain

- [x] `B024` [backend/src/main/java/com/halerp/backend/subscription/domain/OrganizationSubscription.java](../../backend/src/main/java/com/halerp/backend/subscription/domain/OrganizationSubscription.java) — entire source inspected, Stage 1 scope.
- [x] `B024` [backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionAccessStatus.java](../../backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionAccessStatus.java) — entire source inspected, Stage 1 scope.
- [x] `B024` [backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionDurationUnit.java](../../backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionDurationUnit.java) — entire source inspected, Stage 1 scope.
- [x] `B024` [backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionEvent.java](../../backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionEvent.java) — entire source inspected, Stage 1 scope.
- [x] `B024` [backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionOrder.java](../../backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionOrder.java) — entire source inspected, Stage 1 scope.
- [x] `B024` [backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionOrderStatus.java](../../backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionOrderStatus.java) — entire source inspected, Stage 1 scope.
- [x] `B024` [backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionPeriod.java](../../backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionPeriod.java) — entire source inspected, Stage 1 scope.
- [x] `B024` [backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionStatus.java](../../backend/src/main/java/com/halerp/backend/subscription/domain/SubscriptionStatus.java) — entire source inspected, Stage 1 scope.

## backend/subscription/persistence

- [x] `B025` [backend/src/main/java/com/halerp/backend/subscription/persistence/OrganizationSubscriptionRepository.java](../../backend/src/main/java/com/halerp/backend/subscription/persistence/OrganizationSubscriptionRepository.java) — entire source inspected, Stage 1 scope.
- [x] `B025` [backend/src/main/java/com/halerp/backend/subscription/persistence/SubscriptionEventRepository.java](../../backend/src/main/java/com/halerp/backend/subscription/persistence/SubscriptionEventRepository.java) — entire source inspected, Stage 1 scope.
- [x] `B025` [backend/src/main/java/com/halerp/backend/subscription/persistence/SubscriptionOrderRepository.java](../../backend/src/main/java/com/halerp/backend/subscription/persistence/SubscriptionOrderRepository.java) — entire source inspected, Stage 1 scope.

## backend/user/api

- [x] `B013` [backend/src/main/java/com/halerp/backend/user/api/UserController.java](../../backend/src/main/java/com/halerp/backend/user/api/UserController.java) — entire source inspected, Stage 1 scope.
- [x] `B013` [backend/src/main/java/com/halerp/backend/user/api/dto/CreateUserRequest.java](../../backend/src/main/java/com/halerp/backend/user/api/dto/CreateUserRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B013` [backend/src/main/java/com/halerp/backend/user/api/dto/ResetPasswordRequest.java](../../backend/src/main/java/com/halerp/backend/user/api/dto/ResetPasswordRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B013` [backend/src/main/java/com/halerp/backend/user/api/dto/UpdateUserAccessRequest.java](../../backend/src/main/java/com/halerp/backend/user/api/dto/UpdateUserAccessRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B013` [backend/src/main/java/com/halerp/backend/user/api/dto/UpdateUserProfileRequest.java](../../backend/src/main/java/com/halerp/backend/user/api/dto/UpdateUserProfileRequest.java) — entire source inspected, Stage 1 scope.
- [x] `B013` [backend/src/main/java/com/halerp/backend/user/api/dto/UserBranchResponse.java](../../backend/src/main/java/com/halerp/backend/user/api/dto/UserBranchResponse.java) — entire source inspected, Stage 1 scope.
- [x] `B013` [backend/src/main/java/com/halerp/backend/user/api/dto/UserResponse.java](../../backend/src/main/java/com/halerp/backend/user/api/dto/UserResponse.java) — entire source inspected, Stage 1 scope.

## backend/user/application

- [x] `B014` [backend/src/main/java/com/halerp/backend/user/application/BootstrapAdminInitializer.java](../../backend/src/main/java/com/halerp/backend/user/application/BootstrapAdminInitializer.java) — entire source inspected, Stage 1 scope.
- [x] `B014` [backend/src/main/java/com/halerp/backend/user/application/DuplicateUsernameException.java](../../backend/src/main/java/com/halerp/backend/user/application/DuplicateUsernameException.java) — entire source inspected, Stage 1 scope.
- [x] `B014` [backend/src/main/java/com/halerp/backend/user/application/InvalidPasswordException.java](../../backend/src/main/java/com/halerp/backend/user/application/InvalidPasswordException.java) — entire source inspected, Stage 1 scope.
- [x] `B014` [backend/src/main/java/com/halerp/backend/user/application/InvalidUserBranchException.java](../../backend/src/main/java/com/halerp/backend/user/application/InvalidUserBranchException.java) — entire source inspected, Stage 1 scope.
- [x] `B014` [backend/src/main/java/com/halerp/backend/user/application/UserAccessConflictException.java](../../backend/src/main/java/com/halerp/backend/user/application/UserAccessConflictException.java) — entire source inspected, Stage 1 scope.
- [x] `B014` [backend/src/main/java/com/halerp/backend/user/application/UserNotFoundException.java](../../backend/src/main/java/com/halerp/backend/user/application/UserNotFoundException.java) — entire source inspected, Stage 1 scope.
- [x] `B014` [backend/src/main/java/com/halerp/backend/user/application/UserService.java](../../backend/src/main/java/com/halerp/backend/user/application/UserService.java) — entire source inspected, Stage 1 scope.

## backend/user/domain

- [x] `B015` [backend/src/main/java/com/halerp/backend/user/domain/AppUser.java](../../backend/src/main/java/com/halerp/backend/user/domain/AppUser.java) — entire source inspected, Stage 1 scope.
- [x] `B015` [backend/src/main/java/com/halerp/backend/user/domain/UserBranchAccess.java](../../backend/src/main/java/com/halerp/backend/user/domain/UserBranchAccess.java) — entire source inspected, Stage 1 scope.
- [x] `B015` [backend/src/main/java/com/halerp/backend/user/domain/UserRole.java](../../backend/src/main/java/com/halerp/backend/user/domain/UserRole.java) — entire source inspected, Stage 1 scope.

## backend/user/persistence

- [x] `B016` [backend/src/main/java/com/halerp/backend/user/persistence/AppUserRepository.java](../../backend/src/main/java/com/halerp/backend/user/persistence/AppUserRepository.java) — entire source inspected, Stage 1 scope.
- [x] `B016` [backend/src/main/java/com/halerp/backend/user/persistence/UserBranchAccessRepository.java](../../backend/src/main/java/com/halerp/backend/user/persistence/UserBranchAccessRepository.java) — entire source inspected, Stage 1 scope.

## desktop/definitions/API client

- [x] `B146` [desktop/src/renderer/features/definitions/api.ts](../../desktop/src/renderer/features/definitions/api.ts) — entire source inspected, Stage 1 scope.

## desktop/definitions/component / context

- [x] `B147` [desktop/src/renderer/features/definitions/DefinitionsTabs.tsx](../../desktop/src/renderer/features/definitions/DefinitionsTabs.tsx) — entire source inspected, Stage 1 scope.
- [x] `B147` [desktop/src/renderer/features/definitions/shared.tsx](../../desktop/src/renderer/features/definitions/shared.tsx) — entire source inspected, Stage 1 scope.

## desktop/definitions/page

- [x] `B148` [desktop/src/renderer/features/definitions/DefinitionsLandingPage.tsx](../../desktop/src/renderer/features/definitions/DefinitionsLandingPage.tsx) — entire source inspected, Stage 1 scope.
- [x] `B148` [desktop/src/renderer/features/definitions/OrganizationStructurePages.tsx](../../desktop/src/renderer/features/definitions/OrganizationStructurePages.tsx) — entire source inspected, Stage 1 scope.

## desktop/definitions/types

- [x] `B149` [desktop/src/renderer/features/definitions/types.ts](../../desktop/src/renderer/features/definitions/types.ts) — entire source inspected, Stage 1 scope.

## desktop/platform/API client

- [x] `B170` [desktop/src/renderer/features/platform/api.ts](../../desktop/src/renderer/features/platform/api.ts) — entire source inspected, Stage 1 scope.

## desktop/platform/page

- [x] `B172` [desktop/src/renderer/features/platform/PlatformOrganizationCreatePage.tsx](../../desktop/src/renderer/features/platform/PlatformOrganizationCreatePage.tsx) — entire source inspected, Stage 1 scope.
- [x] `B172` [desktop/src/renderer/features/platform/PlatformOrganizationDetailPage.tsx](../../desktop/src/renderer/features/platform/PlatformOrganizationDetailPage.tsx) — entire source inspected, Stage 1 scope.
- [x] `B172` [desktop/src/renderer/features/platform/PlatformOrganizationsPage.tsx](../../desktop/src/renderer/features/platform/PlatformOrganizationsPage.tsx) — entire source inspected, Stage 1 scope.

## desktop/renderer/api/API client

- [x] `B184` [desktop/src/renderer/api/client.ts](../../desktop/src/renderer/api/client.ts) — entire source inspected, Stage 1 scope.

## desktop/renderer/auth/component / context

- [x] `B185` [desktop/src/renderer/auth/AuthContext.tsx](../../desktop/src/renderer/auth/AuthContext.tsx) — entire source inspected, Stage 1 scope.

## desktop/renderer/auth/types

- [x] `B186` [desktop/src/renderer/auth/types.ts](../../desktop/src/renderer/auth/types.ts) — entire source inspected, Stage 1 scope.

## desktop/renderer/component / context

- [x] `B187` [desktop/src/renderer/App.tsx](../../desktop/src/renderer/App.tsx) — entire source inspected, Stage 1 scope.
- [x] `B187` [desktop/src/renderer/main.tsx](../../desktop/src/renderer/main.tsx) — entire source inspected, Stage 1 scope.

## desktop/renderer/routes/component / context

- [x] `B188` [desktop/src/renderer/routes/AppShell.tsx](../../desktop/src/renderer/routes/AppShell.tsx) — entire source inspected, Stage 1 scope.
- [x] `B188` [desktop/src/renderer/routes/CalendarMenu.tsx](../../desktop/src/renderer/routes/CalendarMenu.tsx) — entire source inspected, Stage 1 scope.
- [x] `B190` [desktop/src/renderer/routes/NotificationBell.tsx](../../desktop/src/renderer/routes/NotificationBell.tsx) — entire source inspected, Stage 1 scope.
- [x] `B190` [desktop/src/renderer/routes/ProfileMenu.tsx](../../desktop/src/renderer/routes/ProfileMenu.tsx) — entire source inspected, Stage 1 scope.
- [x] `B190` [desktop/src/renderer/routes/QuickCreateMenu.tsx](../../desktop/src/renderer/routes/QuickCreateMenu.tsx) — entire source inspected, Stage 1 scope.

## desktop/renderer/routes/hook

- [x] `B192` [desktop/src/renderer/routes/usePendingCounts.ts](../../desktop/src/renderer/routes/usePendingCounts.ts) — entire source inspected, Stage 1 scope.

## desktop/renderer/routes/page

- [x] `B189` [desktop/src/renderer/routes/LoginPage.tsx](../../desktop/src/renderer/routes/LoginPage.tsx) — entire source inspected, Stage 1 scope.

## desktop/renderer/routes/shared utility / configuration

- [x] `B191` [desktop/src/renderer/routes/createMenu.ts](../../desktop/src/renderer/routes/createMenu.ts) — entire source inspected, Stage 1 scope.

## desktop/renderer/shared utility / configuration

- [x] `B200` [desktop/src/renderer/navigation.ts](../../desktop/src/renderer/navigation.ts) — entire source inspected, Stage 1 scope.

## desktop/renderer/shared/component / context

- [x] `B193` [desktop/src/renderer/shared/BusinessNumberField.tsx](../../desktop/src/renderer/shared/BusinessNumberField.tsx) — entire source inspected, Stage 1 scope.
- [x] `B193` [desktop/src/renderer/shared/ConfirmDialog.tsx](../../desktop/src/renderer/shared/ConfirmDialog.tsx) — entire source inspected, Stage 1 scope.
- [x] `B193` [desktop/src/renderer/shared/DetailCard.tsx](../../desktop/src/renderer/shared/DetailCard.tsx) — entire source inspected, Stage 1 scope.
- [x] `B193` [desktop/src/renderer/shared/DocumentSummary.tsx](../../desktop/src/renderer/shared/DocumentSummary.tsx) — entire source inspected, Stage 1 scope.
- [x] `B193` [desktop/src/renderer/shared/EmptyState.tsx](../../desktop/src/renderer/shared/EmptyState.tsx) — entire source inspected, Stage 1 scope.
- [x] `B193` [desktop/src/renderer/shared/ErrorBoundary.tsx](../../desktop/src/renderer/shared/ErrorBoundary.tsx) — entire source inspected, Stage 1 scope.
- [x] `B193` [desktop/src/renderer/shared/ExportMenu.tsx](../../desktop/src/renderer/shared/ExportMenu.tsx) — entire source inspected, Stage 1 scope.
- [x] `B193` [desktop/src/renderer/shared/InfoTip.tsx](../../desktop/src/renderer/shared/InfoTip.tsx) — entire source inspected, Stage 1 scope.
- [x] `B193` [desktop/src/renderer/shared/KeyFigures.tsx](../../desktop/src/renderer/shared/KeyFigures.tsx) — entire source inspected, Stage 1 scope.
- [x] `B193` [desktop/src/renderer/shared/MoreMenu.tsx](../../desktop/src/renderer/shared/MoreMenu.tsx) — entire source inspected, Stage 1 scope.
- [x] `B193` [desktop/src/renderer/shared/PasswordInput.tsx](../../desktop/src/renderer/shared/PasswordInput.tsx) — entire source inspected, Stage 1 scope.
- [x] `B193` [desktop/src/renderer/shared/PrintLetterhead.tsx](../../desktop/src/renderer/shared/PrintLetterhead.tsx) — entire source inspected, Stage 1 scope.
- [x] `B194` [desktop/src/renderer/shared/PrintSignatures.tsx](../../desktop/src/renderer/shared/PrintSignatures.tsx) — entire source inspected, Stage 1 scope.
- [x] `B194` [desktop/src/renderer/shared/RefreshButton.tsx](../../desktop/src/renderer/shared/RefreshButton.tsx) — entire source inspected, Stage 1 scope.
- [x] `B194` [desktop/src/renderer/shared/StatusBadge.tsx](../../desktop/src/renderer/shared/StatusBadge.tsx) — entire source inspected, Stage 1 scope.
- [x] `B194` [desktop/src/renderer/shared/UnsavedChangesContext.tsx](../../desktop/src/renderer/shared/UnsavedChangesContext.tsx) — entire source inspected, Stage 1 scope.
- [x] `B194` [desktop/src/renderer/shared/UnsavedChangesDialog.tsx](../../desktop/src/renderer/shared/UnsavedChangesDialog.tsx) — entire source inspected, Stage 1 scope.
- [x] `B196` [desktop/src/renderer/shared/notifications.tsx](../../desktop/src/renderer/shared/notifications.tsx) — entire source inspected, Stage 1 scope.

## desktop/renderer/shared/hook

- [x] `B198` [desktop/src/renderer/shared/useCreateSubmission.ts](../../desktop/src/renderer/shared/useCreateSubmission.ts) — entire source inspected, Stage 1 scope.
- [x] `B198` [desktop/src/renderer/shared/usePopover.ts](../../desktop/src/renderer/shared/usePopover.ts) — entire source inspected, Stage 1 scope.
- [x] `B198` [desktop/src/renderer/shared/useSubmissionLock.ts](../../desktop/src/renderer/shared/useSubmissionLock.ts) — entire source inspected, Stage 1 scope.

## desktop/renderer/shared/shared utility / configuration

- [x] `B195` [desktop/src/renderer/shared/createSubmission.ts](../../desktop/src/renderer/shared/createSubmission.ts) — entire source inspected, Stage 1 scope.
- [x] `B195` [desktop/src/renderer/shared/dateRanges.ts](../../desktop/src/renderer/shared/dateRanges.ts) — entire source inspected, Stage 1 scope.
- [x] `B195` [desktop/src/renderer/shared/documentMath.ts](../../desktop/src/renderer/shared/documentMath.ts) — entire source inspected, Stage 1 scope.
- [x] `B195` [desktop/src/renderer/shared/export.ts](../../desktop/src/renderer/shared/export.ts) — entire source inspected, Stage 1 scope.
- [x] `B195` [desktop/src/renderer/shared/exportDocument.ts](../../desktop/src/renderer/shared/exportDocument.ts) — entire source inspected, Stage 1 scope.
- [x] `B195` [desktop/src/renderer/shared/format.ts](../../desktop/src/renderer/shared/format.ts) — entire source inspected, Stage 1 scope.
- [x] `B197` [desktop/src/renderer/shared/rememberedState.ts](../../desktop/src/renderer/shared/rememberedState.ts) — entire source inspected, Stage 1 scope.
- [x] `B197` [desktop/src/renderer/shared/stockError.ts](../../desktop/src/renderer/shared/stockError.ts) — entire source inspected, Stage 1 scope.
- [x] `B197` [desktop/src/renderer/shared/unit.ts](../../desktop/src/renderer/shared/unit.ts) — entire source inspected, Stage 1 scope.
- [x] `B199` [desktop/src/renderer/shared/validation.ts](../../desktop/src/renderer/shared/validation.ts) — entire source inspected, Stage 1 scope.

## desktop/renderer/shortcuts/component / context

- [x] `B201` [desktop/src/renderer/shortcuts/KeyboardShortcutsContext.tsx](../../desktop/src/renderer/shortcuts/KeyboardShortcutsContext.tsx) — entire source inspected, Stage 1 scope.

## desktop/renderer/shortcuts/shared utility / configuration

- [x] `B202` [desktop/src/renderer/shortcuts/shortcutDefinitions.ts](../../desktop/src/renderer/shortcuts/shortcutDefinitions.ts) — entire source inspected, Stage 1 scope.

## desktop/renderer/types

- [x] `B204` [desktop/src/renderer/env.d.ts](../../desktop/src/renderer/env.d.ts) — entire source inspected, Stage 1 scope.

## desktop/shared/shared utility / configuration

- [x] `B215` [desktop/src/shared/documentExport.ts](../../desktop/src/shared/documentExport.ts) — entire source inspected, Stage 1 scope.
- [x] `B215` [desktop/src/shared/mailto.ts](../../desktop/src/shared/mailto.ts) — entire source inspected, Stage 1 scope.
- [x] `B215` [desktop/src/shared/unsavedChanges.ts](../../desktop/src/shared/unsavedChanges.ts) — entire source inspected, Stage 1 scope.

## desktop/subscription/API client

- [x] `B216` [desktop/src/renderer/features/subscription/api.ts](../../desktop/src/renderer/features/subscription/api.ts) — entire source inspected, Stage 1 scope.

## desktop/subscription/component / context

- [x] `B217` [desktop/src/renderer/features/subscription/SubscriptionStatusBadge.tsx](../../desktop/src/renderer/features/subscription/SubscriptionStatusBadge.tsx) — entire source inspected, Stage 1 scope.

## desktop/subscription/page

- [x] `B218` [desktop/src/renderer/features/subscription/SubscriptionPage.tsx](../../desktop/src/renderer/features/subscription/SubscriptionPage.tsx) — entire source inspected, Stage 1 scope.

## desktop/subscription/shared utility / configuration

- [x] `B219` [desktop/src/renderer/features/subscription/presentation.ts](../../desktop/src/renderer/features/subscription/presentation.ts) — entire source inspected, Stage 1 scope.

## desktop/subscription/types

- [x] `B220` [desktop/src/renderer/features/subscription/types.ts](../../desktop/src/renderer/features/subscription/types.ts) — entire source inspected, Stage 1 scope.

## desktop/users/API client

- [x] `B227` [desktop/src/renderer/features/users/api.ts](../../desktop/src/renderer/features/users/api.ts) — entire source inspected, Stage 1 scope.

## desktop/users/component / context

- [x] `B228` [desktop/src/renderer/features/users/components/BranchAccessList.tsx](../../desktop/src/renderer/features/users/components/BranchAccessList.tsx) — entire source inspected, Stage 1 scope.
- [x] `B228` [desktop/src/renderer/features/users/components/RoleBadge.tsx](../../desktop/src/renderer/features/users/components/RoleBadge.tsx) — entire source inspected, Stage 1 scope.
- [x] `B228` [desktop/src/renderer/features/users/components/UserStatusBadge.tsx](../../desktop/src/renderer/features/users/components/UserStatusBadge.tsx) — entire source inspected, Stage 1 scope.

## desktop/users/page

- [x] `B229` [desktop/src/renderer/features/users/NewUserPage.tsx](../../desktop/src/renderer/features/users/NewUserPage.tsx) — entire source inspected, Stage 1 scope.
- [x] `B229` [desktop/src/renderer/features/users/PasswordChangePage.tsx](../../desktop/src/renderer/features/users/PasswordChangePage.tsx) — entire source inspected, Stage 1 scope.
- [x] `B229` [desktop/src/renderer/features/users/UserAccessEditPage.tsx](../../desktop/src/renderer/features/users/UserAccessEditPage.tsx) — entire source inspected, Stage 1 scope.
- [x] `B229` [desktop/src/renderer/features/users/UserDetailPage.tsx](../../desktop/src/renderer/features/users/UserDetailPage.tsx) — entire source inspected, Stage 1 scope.
- [x] `B229` [desktop/src/renderer/features/users/UserProfileEditPage.tsx](../../desktop/src/renderer/features/users/UserProfileEditPage.tsx) — entire source inspected, Stage 1 scope.
- [x] `B229` [desktop/src/renderer/features/users/UsersListPage.tsx](../../desktop/src/renderer/features/users/UsersListPage.tsx) — entire source inspected, Stage 1 scope.

## desktop/users/shared utility / configuration

- [x] `B230` [desktop/src/renderer/features/users/shared.ts](../../desktop/src/renderer/features/users/shared.ts) — entire source inspected, Stage 1 scope.

## desktop/users/types

- [x] `B231` [desktop/src/renderer/features/users/types.ts](../../desktop/src/renderer/features/users/types.ts) — entire source inspected, Stage 1 scope.
