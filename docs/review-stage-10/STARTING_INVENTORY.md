# Exact Stage 9 remaining inventory

Derived only from Stage 9 cumulative_state == NOT_REVIEWED: **196 files**. Discovery gives no review credit. Snapshot develop at 4c356e43d14e35093554b36e650d165703e24445.

| Actual review_group | Pending files |
| --- | ---: |
| auxiliary executable / build tooling | 2 |
| backend/(bootstrap)/configuration | 1 |
| backend/audit/api | 2 |
| backend/audit/application | 3 |
| backend/audit/domain | 3 |
| backend/audit/persistence | 1 |
| backend/dashboard/api | 3 |
| backend/dashboard/application | 1 |
| backend/dashboard/persistence | 1 |
| backend/onboarding/api | 8 |
| backend/onboarding/application | 11 |
| backend/onboarding/domain | 8 |
| backend/onboarding/persistence | 3 |
| backend/operational/api | 12 |
| backend/operational/application | 8 |
| backend/operational/domain | 7 |
| backend/operational/persistence | 4 |
| backend/platform/api | 10 |
| backend/platform/application | 5 |
| backend/platform/domain | 4 |
| backend/platform/persistence | 3 |
| backend/report/api | 4 |
| backend/report/application | 6 |
| backend/report/persistence | 1 |
| backend/support/api | 1 |
| backend/support/application | 1 |
| desktop/audit/API client | 1 |
| desktop/audit/page | 1 |
| desktop/audit/shared utility / configuration | 1 |
| desktop/audit/types | 1 |
| desktop/calendar/component / context | 2 |
| desktop/calendar/hook | 1 |
| desktop/calendar/page | 1 |
| desktop/calendar/shared utility / configuration | 1 |
| desktop/dashboard/API client | 1 |
| desktop/dashboard/component / context | 6 |
| desktop/dashboard/page | 1 |
| desktop/dashboard/shared utility / configuration | 1 |
| desktop/dashboard/types | 1 |
| desktop/main/Electron runtime | 1 |
| desktop/onboarding/API client | 1 |
| desktop/onboarding/page | 1 |
| desktop/onboarding/types | 1 |
| desktop/operational/API client | 1 |
| desktop/operational/component / context | 1 |
| desktop/operational/page | 2 |
| desktop/operational/types | 1 |
| desktop/platform/component / context | 2 |
| desktop/platform/page | 5 |
| desktop/platform/shared utility / configuration | 2 |
| desktop/platform/types | 1 |
| desktop/preload/Electron runtime | 1 |
| desktop/renderer/styles/style | 1 |
| desktop/reports/component / context | 2 |
| desktop/reports/page | 2 |
| desktop/reports/shared utility / configuration | 2 |
| desktop/support/page | 2 |
| desktop/support/shared utility / configuration | 1 |
| migration | 13 |
| operations / data tooling | 4 |
| repository configuration / asset | 15 |
| runtime resource | 2 |

## Counts by backend module

| Actual category | Pending files |
| --- | ---: |
| (bootstrap) | 1 |
| audit | 9 |
| dashboard | 5 |
| onboarding | 30 |
| operational | 31 |
| platform | 22 |
| report | 11 |
| support | 2 |

## Counts by desktop feature

| Actual category | Pending files |
| --- | ---: |
| audit | 4 |
| calendar | 5 |
| dashboard | 10 |
| onboarding | 3 |
| operational | 5 |
| platform | 10 |
| reports | 6 |
| support | 3 |

## Counts by migration/resource/runtime category

| Actual category | Pending files |
| --- | ---: |
| Electron runtime | 2 |
| auxiliary executable / build tooling | 2 |
| generic style | 1 |
| migration | 13 |
| operations / data tooling | 4 |
| repository configuration / asset | 15 |
| runtime resource | 2 |

## auxiliary executable / build tooling

- `backend/mvnw.cmd` — B232.
- `desktop/electron.vite.config.ts` — B232.

## backend/(bootstrap)/configuration

- `backend/src/main/java/com/halerp/backend/BackendApplication.java` — B127.

## backend/audit/api

- `backend/src/main/java/com/halerp/backend/audit/api/AuditController.java` — B117.
- `backend/src/main/java/com/halerp/backend/audit/api/dto/AuditEventResponse.java` — B117.

## backend/audit/application

- `backend/src/main/java/com/halerp/backend/audit/application/AuditQueryService.java` — B118.
- `backend/src/main/java/com/halerp/backend/audit/application/AuditService.java` — B118.
- `backend/src/main/java/com/halerp/backend/audit/application/InvalidAuditFilterException.java` — B118.

## backend/audit/domain

- `backend/src/main/java/com/halerp/backend/audit/domain/AuditAction.java` — B119.
- `backend/src/main/java/com/halerp/backend/audit/domain/AuditEntityType.java` — B119.
- `backend/src/main/java/com/halerp/backend/audit/domain/AuditEvent.java` — B119.

## backend/audit/persistence

- `backend/src/main/java/com/halerp/backend/audit/persistence/AuditEventRepository.java` — B120.

## backend/dashboard/api

- `backend/src/main/java/com/halerp/backend/dashboard/api/DashboardController.java` — B111.
- `backend/src/main/java/com/halerp/backend/dashboard/api/dto/DashboardResponse.java` — B111.
- `backend/src/main/java/com/halerp/backend/dashboard/api/dto/DashboardTrendResponse.java` — B111.

## backend/dashboard/application

- `backend/src/main/java/com/halerp/backend/dashboard/application/DashboardQueryService.java` — B112.

## backend/dashboard/persistence

- `backend/src/main/java/com/halerp/backend/dashboard/persistence/DashboardTrendRepository.java` — B113.

## backend/onboarding/api

- `backend/src/main/java/com/halerp/backend/onboarding/api/ImportController.java` — B121.
- `backend/src/main/java/com/halerp/backend/onboarding/api/OnboardingCorrectionController.java` — B121.
- `backend/src/main/java/com/halerp/backend/onboarding/api/dto/ImportBatchResponse.java` — B121.
- `backend/src/main/java/com/halerp/backend/onboarding/api/dto/ImportDecisionRequest.java` — B121.
- `backend/src/main/java/com/halerp/backend/onboarding/api/dto/ImportPageResponse.java` — B121.
- `backend/src/main/java/com/halerp/backend/onboarding/api/dto/ImportRowResponse.java` — B121.
- `backend/src/main/java/com/halerp/backend/onboarding/api/dto/OnboardingReconciliationResponse.java` — B121.
- `backend/src/main/java/com/halerp/backend/onboarding/api/dto/OpeningCorrectionRequest.java` — B121.

## backend/onboarding/application

- `backend/src/main/java/com/halerp/backend/onboarding/application/ImportBatchService.java` — B122.
- `backend/src/main/java/com/halerp/backend/onboarding/application/ImportChunkService.java` — B122.
- `backend/src/main/java/com/halerp/backend/onboarding/application/ImportCoordinator.java` — B122.
- `backend/src/main/java/com/halerp/backend/onboarding/application/ImportLifecycleService.java` — B122.
- `backend/src/main/java/com/halerp/backend/onboarding/application/ImportRowValidator.java` — B122.
- `backend/src/main/java/com/halerp/backend/onboarding/application/OnboardingImportException.java` — B122.
- `backend/src/main/java/com/halerp/backend/onboarding/application/OnboardingReconciliationService.java` — B122.
- `backend/src/main/java/com/halerp/backend/onboarding/application/OpeningCorrectionService.java` — B122.
- `backend/src/main/java/com/halerp/backend/onboarding/application/PilotCsvParser.java` — B122.
- `backend/src/main/java/com/halerp/backend/onboarding/application/PilotProvisioningRunner.java` — B122.
- `backend/src/main/java/com/halerp/backend/onboarding/application/PilotProvisioningService.java` — B122.

## backend/onboarding/domain

- `backend/src/main/java/com/halerp/backend/onboarding/domain/ImportBatch.java` — B123.
- `backend/src/main/java/com/halerp/backend/onboarding/domain/ImportBatchStatus.java` — B123.
- `backend/src/main/java/com/halerp/backend/onboarding/domain/ImportDecision.java` — B123.
- `backend/src/main/java/com/halerp/backend/onboarding/domain/ImportRow.java` — B123.
- `backend/src/main/java/com/halerp/backend/onboarding/domain/ImportRowResult.java` — B123.
- `backend/src/main/java/com/halerp/backend/onboarding/domain/ImportType.java` — B123.
- `backend/src/main/java/com/halerp/backend/onboarding/domain/OpeningInventoryRecord.java` — B123.
- `backend/src/main/java/com/halerp/backend/onboarding/domain/OpeningInventoryStatus.java` — B123.

## backend/onboarding/persistence

- `backend/src/main/java/com/halerp/backend/onboarding/persistence/ImportBatchRepository.java` — B124.
- `backend/src/main/java/com/halerp/backend/onboarding/persistence/ImportRowRepository.java` — B124.
- `backend/src/main/java/com/halerp/backend/onboarding/persistence/OpeningInventoryRecordRepository.java` — B124.

## backend/operational/api

- `backend/src/main/java/com/halerp/backend/operational/api/OperationalNoteController.java` — B107.
- `backend/src/main/java/com/halerp/backend/operational/api/OperationalNotificationController.java` — B107.
- `backend/src/main/java/com/halerp/backend/operational/api/OperationalReminderController.java` — B107.
- `backend/src/main/java/com/halerp/backend/operational/api/dto/NoteRequest.java` — B107.
- `backend/src/main/java/com/halerp/backend/operational/api/dto/NoteResponse.java` — B107.
- `backend/src/main/java/com/halerp/backend/operational/api/dto/OperationalNotificationPageResponse.java` — B107.
- `backend/src/main/java/com/halerp/backend/operational/api/dto/OperationalNotificationResponse.java` — B107.
- `backend/src/main/java/com/halerp/backend/operational/api/dto/ReminderAssigneeResponse.java` — B107.
- `backend/src/main/java/com/halerp/backend/operational/api/dto/ReminderPageResponse.java` — B107.
- `backend/src/main/java/com/halerp/backend/operational/api/dto/ReminderRequest.java` — B107.
- `backend/src/main/java/com/halerp/backend/operational/api/dto/ReminderResponse.java` — B107.
- `backend/src/main/java/com/halerp/backend/operational/api/dto/ReminderSummaryResponse.java` — B107.

## backend/operational/application

- `backend/src/main/java/com/halerp/backend/operational/application/InvalidOperationalRequestException.java` — B108.
- `backend/src/main/java/com/halerp/backend/operational/application/OperationalConflictException.java` — B108.
- `backend/src/main/java/com/halerp/backend/operational/application/OperationalEntityAccess.java` — B108.
- `backend/src/main/java/com/halerp/backend/operational/application/OperationalEntityAccessService.java` — B108.
- `backend/src/main/java/com/halerp/backend/operational/application/OperationalNotFoundException.java` — B108.
- `backend/src/main/java/com/halerp/backend/operational/application/OperationalNoteService.java` — B108.
- `backend/src/main/java/com/halerp/backend/operational/application/OperationalNotificationService.java` — B108.
- `backend/src/main/java/com/halerp/backend/operational/application/OperationalReminderService.java` — B108.

## backend/operational/domain

- `backend/src/main/java/com/halerp/backend/operational/domain/NotificationSeverity.java` — B109.
- `backend/src/main/java/com/halerp/backend/operational/domain/OperationalEntityType.java` — B109.
- `backend/src/main/java/com/halerp/backend/operational/domain/OperationalNote.java` — B109.
- `backend/src/main/java/com/halerp/backend/operational/domain/OperationalNotificationCategory.java` — B109.
- `backend/src/main/java/com/halerp/backend/operational/domain/OperationalReminder.java` — B109.
- `backend/src/main/java/com/halerp/backend/operational/domain/ReminderPriority.java` — B109.
- `backend/src/main/java/com/halerp/backend/operational/domain/ReminderStatus.java` — B109.

## backend/operational/persistence

- `backend/src/main/java/com/halerp/backend/operational/persistence/OperationalNoteRepository.java` — B110.
- `backend/src/main/java/com/halerp/backend/operational/persistence/OperationalNotificationProjection.java` — B110.
- `backend/src/main/java/com/halerp/backend/operational/persistence/OperationalNotificationRepository.java` — B110.
- `backend/src/main/java/com/halerp/backend/operational/persistence/OperationalReminderRepository.java` — B110.

## backend/platform/api

- `backend/src/main/java/com/halerp/backend/platform/api/PlatformAuditController.java` — B017.
- `backend/src/main/java/com/halerp/backend/platform/api/PlatformDashboardController.java` — B017.
- `backend/src/main/java/com/halerp/backend/platform/api/PlatformPaymentSettingsController.java` — B017.
- `backend/src/main/java/com/halerp/backend/platform/api/PlatformProductController.java` — B017.
- `backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformPaymentSettingsRequest.java` — B017.
- `backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformPaymentSettingsResponse.java` — B017.
- `backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformPriceRequest.java` — B018.
- `backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformPriceResponse.java` — B018.
- `backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformProductRequest.java` — B018.
- `backend/src/main/java/com/halerp/backend/platform/api/dto/PlatformProductResponse.java` — B018.

## backend/platform/application

- `backend/src/main/java/com/halerp/backend/platform/application/EffectivePlatformPriceService.java` — B019.
- `backend/src/main/java/com/halerp/backend/platform/application/PlatformCatalogException.java` — B019.
- `backend/src/main/java/com/halerp/backend/platform/application/PlatformCatalogService.java` — B019.
- `backend/src/main/java/com/halerp/backend/platform/application/PlatformDashboardService.java` — B019.
- `backend/src/main/java/com/halerp/backend/platform/application/PlatformPaymentSettingsService.java` — B019.

## backend/platform/domain

- `backend/src/main/java/com/halerp/backend/platform/domain/PlatformPaymentSettings.java` — B020.
- `backend/src/main/java/com/halerp/backend/platform/domain/PlatformProduct.java` — B020.
- `backend/src/main/java/com/halerp/backend/platform/domain/PlatformProductPrice.java` — B020.
- `backend/src/main/java/com/halerp/backend/platform/domain/PlatformProductStatus.java` — B020.

## backend/platform/persistence

- `backend/src/main/java/com/halerp/backend/platform/persistence/PlatformPaymentSettingsRepository.java` — B021.
- `backend/src/main/java/com/halerp/backend/platform/persistence/PlatformProductPriceRepository.java` — B021.
- `backend/src/main/java/com/halerp/backend/platform/persistence/PlatformProductRepository.java` — B021.

## backend/report/api

- `backend/src/main/java/com/halerp/backend/report/api/ProfitabilityReportController.java` — B114.
- `backend/src/main/java/com/halerp/backend/report/api/ReportController.java` — B114.
- `backend/src/main/java/com/halerp/backend/report/api/dto/OperationalReportSummary.java` — B114.
- `backend/src/main/java/com/halerp/backend/report/api/dto/ReportPageResponse.java` — B114.

## backend/report/application

- `backend/src/main/java/com/halerp/backend/report/application/AdvancedReportService.java` — B115.
- `backend/src/main/java/com/halerp/backend/report/application/InvalidReportRequestException.java` — B115.
- `backend/src/main/java/com/halerp/backend/report/application/OperationalReportService.java` — B115.
- `backend/src/main/java/com/halerp/backend/report/application/ProfitabilityReportService.java` — B115.
- `backend/src/main/java/com/halerp/backend/report/application/ReportExportLimitException.java` — B115.
- `backend/src/main/java/com/halerp/backend/report/application/SafeCsvWriter.java` — B115.

## backend/report/persistence

- `backend/src/main/java/com/halerp/backend/report/persistence/TransactionReportProjection.java` — B116.

## backend/support/api

- `backend/src/main/java/com/halerp/backend/support/api/DiagnosticsController.java` — B125.

## backend/support/application

- `backend/src/main/java/com/halerp/backend/support/application/ApplicationInfoContributor.java` — B126.

## desktop/audit/API client

- `desktop/src/renderer/features/audit/api.ts` — B128.

## desktop/audit/page

- `desktop/src/renderer/features/audit/AuditPage.tsx` — B129.

## desktop/audit/shared utility / configuration

- `desktop/src/renderer/features/audit/presentation.ts` — B130.

## desktop/audit/types

- `desktop/src/renderer/features/audit/types.ts` — B131.

## desktop/calendar/component / context

- `desktop/src/renderer/features/calendar/DayNotes.tsx` — B132.
- `desktop/src/renderer/features/calendar/MonthGrid.tsx` — B132.

## desktop/calendar/hook

- `desktop/src/renderer/features/calendar/useRangeReminders.ts` — B133.

## desktop/calendar/page

- `desktop/src/renderer/features/calendar/CalendarPage.tsx` — B134.

## desktop/calendar/shared utility / configuration

- `desktop/src/renderer/features/calendar/calendarMath.ts` — B135.

## desktop/dashboard/API client

- `desktop/src/renderer/features/dashboard/api.ts` — B141.

## desktop/dashboard/component / context

- `desktop/src/renderer/features/dashboard/components/BarList.tsx` — B142.
- `desktop/src/renderer/features/dashboard/components/MetricCard.tsx` — B142.
- `desktop/src/renderer/features/dashboard/components/OverviewSection.tsx` — B142.
- `desktop/src/renderer/features/dashboard/components/QuickActions.tsx` — B142.
- `desktop/src/renderer/features/dashboard/components/RecentActivity.tsx` — B142.
- `desktop/src/renderer/features/dashboard/components/TrendChart.tsx` — B142.

## desktop/dashboard/page

- `desktop/src/renderer/features/dashboard/DashboardPage.tsx` — B143.

## desktop/dashboard/shared utility / configuration

- `desktop/src/renderer/features/dashboard/presentation.ts` — B144.

## desktop/dashboard/types

- `desktop/src/renderer/features/dashboard/types.ts` — B145.

## desktop/main/Electron runtime

- `desktop/src/main/index.ts` — B161.

## desktop/onboarding/API client

- `desktop/src/renderer/features/onboarding/api.ts` — B162.

## desktop/onboarding/page

- `desktop/src/renderer/features/onboarding/OnboardingPage.tsx` — B163.

## desktop/onboarding/types

- `desktop/src/renderer/features/onboarding/types.ts` — B164.

## desktop/operational/API client

- `desktop/src/renderer/features/operational/api.ts` — B165.

## desktop/operational/component / context

- `desktop/src/renderer/features/operational/NotesSection.tsx` — B166.

## desktop/operational/page

- `desktop/src/renderer/features/operational/NotificationsPage.tsx` — B167.
- `desktop/src/renderer/features/operational/ReminderPages.tsx` — B167.

## desktop/operational/types

- `desktop/src/renderer/features/operational/types.ts` — B168.

## desktop/platform/component / context

- `desktop/src/renderer/features/platform/PlatformDialog.tsx` — B171.
- `desktop/src/renderer/features/platform/PlatformProductsPanel.tsx` — B171.

## desktop/platform/page

- `desktop/src/renderer/features/platform/PlatformAuditPage.tsx` — B172.
- `desktop/src/renderer/features/platform/PlatformDashboardPage.tsx` — B172.
- `desktop/src/renderer/features/platform/PlatformPaymentSettingsPage.tsx` — B172.
- `desktop/src/renderer/features/platform/PlatformSubscriptionOrdersPage.tsx` — B172.
- `desktop/src/renderer/features/platform/PlatformSubscriptionsPage.tsx` — B172.

## desktop/platform/shared utility / configuration

- `desktop/src/renderer/features/platform/presentation.ts` — B173.
- `desktop/src/renderer/features/platform/shared.ts` — B173.

## desktop/platform/types

- `desktop/src/renderer/features/platform/types.ts` — B174.

## desktop/preload/Electron runtime

- `desktop/src/preload/index.ts` — B175.

## desktop/renderer/styles/style

- `desktop/src/renderer/styles/app.css` — B203.

## desktop/reports/component / context

- `desktop/src/renderer/features/reports/components/ProfitabilityChart.tsx` — B205.
- `desktop/src/renderer/features/reports/components/ReportSummaryStrip.tsx` — B205.

## desktop/reports/page

- `desktop/src/renderer/features/reports/ReportTablePage.tsx` — B206.
- `desktop/src/renderer/features/reports/ReportsPage.tsx` — B206.

## desktop/reports/shared utility / configuration

- `desktop/src/renderer/features/reports/catalog.ts` — B207.
- `desktop/src/renderer/features/reports/presentation.ts` — B207.

## desktop/support/page

- `desktop/src/renderer/features/support/SupportFaqPage.tsx` — B221.
- `desktop/src/renderer/features/support/SupportPage.tsx` — B221.

## desktop/support/shared utility / configuration

- `desktop/src/renderer/features/support/supportContact.ts` — B222.

## migration

- `backend/src/main/resources/db/migration/V11__users_and_authorization.sql` — B233.
- `backend/src/main/resources/db/migration/V13__audit_events.sql` — B233.
- `backend/src/main/resources/db/migration/V18__user_security_version.sql` — B233.
- `backend/src/main/resources/db/migration/V1__initial_schema.sql` — B233.
- `backend/src/main/resources/db/migration/V24__operational_notes_and_reminders.sql` — B234.
- `backend/src/main/resources/db/migration/V25__pilot_onboarding_and_import.sql` — B234.
- `backend/src/main/resources/db/migration/V27__platform_administration_and_subscriptions.sql` — B234.
- `backend/src/main/resources/db/migration/V28__platform_product_catalog_and_subscription_history.sql` — B234.
- `backend/src/main/resources/db/migration/V29__protect_catalog_first_sale_and_commercial_snapshots.sql` — B234.
- `backend/src/main/resources/db/migration/V2__organization_structure.sql` — B234.
- `backend/src/main/resources/db/migration/V34__subscription_duration_units.sql` — B235.
- `backend/src/main/resources/db/migration/V35__subscription_bank_transfer_orders.sql` — B235.
- `backend/src/main/resources/db/migration/V38__harden_subscription_orders.sql` — B235.

## operations / data tooling

- `scripts/Backup-HalErp.ps1` — B238.
- `scripts/Collect-SupportBundle.ps1` — B238.
- `scripts/Restore-HalErp.ps1` — B238.
- `scripts/extract-official-catalog.py` — B238.

## repository configuration / asset

- `.gitignore` — B239.
- `AGENTS.md` — B239.
- `backend/.env.example` — B239.
- `backend/.gitattributes` — B239.
- `backend/.gitignore` — B239.
- `backend/.mvn/wrapper/maven-wrapper.properties` — B239.
- `backend/mvnw` — B239.
- `backend/pom.xml` — B239.
- `desktop/.env.example` — B239.
- `desktop/.gitignore` — B239.
- `desktop/config.example.json` — B239.
- `desktop/index.html` — B239.
- `desktop/package-lock.json` — B240.
- `desktop/package.json` — B240.
- `desktop/tsconfig.json` — B240.

## runtime resource

- `backend/src/main/resources/application-prod.yaml` — B241.
- `backend/src/main/resources/application.yaml` — B241.
