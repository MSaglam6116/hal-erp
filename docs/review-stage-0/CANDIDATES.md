# Candidates for later verification

These are static discovery results, not defect findings. Lack of a desktop caller does not establish an unused endpoint: internal services, scheduled jobs, other clients and intended API-only capabilities require later verification. No feature was exercised.

## Page and route reachability

All 27 sidebar entries resolve to route registrations. No page file lacks an incoming relative import. `OfficialCatalogPage` is embedded by `ProductListPage`; `SaleEInvoiceSection` is embedded by sale details. These must not be called orphaned merely because they lack standalone routes. Shared `AccountDetailPage` and `AccountsListPage` are used by customer/producer wrappers. `PartyDetailWithNotes` wraps party detail plus notes/reminder navigation. Role/subscription gates still require detailed verification. Calendar, password change, report variants and settlement detail use secondary navigation rather than a sidebar entry.

`desktop/src/renderer/shared/export.ts` has no incoming production relative import in this snapshot. Verify whether its CSV helpers are obsolete or externally referenced before proposing removal. Main/preload entrypoints, renderer `main.tsx` and `env.d.ts` are expected import-graph roots, not orphan candidates.

## Endpoints without a mapped desktop caller

| Method | Endpoint | Controller.handler |
| --- | --- | --- |
| GET | /api/branches/{branchId}/consignment-receipts | ConsignmentReceiptController.findByBranch |
| GET | /api/einvoice/accounts/{id} | EInvoiceAccountController.findById |
| PUT | /api/einvoice/accounts/{id} | EInvoiceAccountController.update |
| GET | /api/einvoice/submissions/{id} | EInvoiceSubmissionController.findById |
| GET | /api/hks/accounts/{id} | HksAccountController.findById |
| PUT | /api/hks/accounts/{id} | HksAccountController.update |
| POST | /api/hks/accounts/{accountId}/kunye-allocations | HksKunyeAllocationController.reserve |
| POST | /api/hks/kunye-allocations/{id}/confirm | HksKunyeAllocationController.confirm |
| POST | /api/hks/kunye-allocations/{id}/release | HksKunyeAllocationController.release |
| POST | /api/hks/kunye-allocations/{id}/reverse | HksKunyeAllocationController.reverse |
| GET | /api/hks/kunyes/{kunyeId}/kunye-allocations | HksKunyeAllocationController.findAllByKunye |
| GET | /api/hks/sale-items/{saleItemId}/kunye-allocations | HksKunyeAllocationController.findAllBySaleItem |
| POST | /api/hks/accounts/{accountId}/observations/{observationId}/kunyes/discover | HksKunyeController.discoverFromObservation |
| POST | /api/hks/notifications/{notificationId}/kunye/confirm | HksKunyeController.confirmFromNotification |
| POST | /api/hks/kunyes/{id}/verify | HksKunyeController.verify |
| GET | /api/hks/accounts/{accountId}/kunyes | HksKunyeController.findAll |
| GET | /api/hks/kunyes/{id} | HksKunyeController.findOne |
| POST | /api/hks/accounts/{accountId}/lot-associations | HksLotAssociationController.create |
| POST | /api/hks/lot-associations/{id}/release | HksLotAssociationController.release |
| POST | /api/hks/lot-associations/{id}/correct | HksLotAssociationController.correct |
| GET | /api/hks/kunyes/{kunyeId}/lot-associations | HksLotAssociationController.findAllByKunye |
| GET | /api/hks/lots/{lotId}/hks-associations | HksLotAssociationController.findAllByLot |
| POST | /api/hks/notifications | HksNotificationController.create |
| GET | /api/hks/notifications/{id} | HksNotificationController.get |
| GET | /api/hks/notifications/{id}/history | HksNotificationController.history |
| GET | /api/hks/notifications/{id}/reconciliation-history | HksNotificationController.reconciliations |
| POST | /api/hks/accounts/{accountId}/product-mappings | HksProductMappingController.create |
| GET | /api/hks/accounts/{accountId}/product-mappings | HksProductMappingController.findAll |
| POST | /api/hks/product-mappings/{id}/approve | HksProductMappingController.approve |
| POST | /api/hks/product-mappings/{id}/reject | HksProductMappingController.reject |
| GET | /api/hks/accounts/{accountId}/references/{dataset} | HksReferenceController.get |
| GET | /api/hks/rusum-assessments/{id} | HksRusumAssessmentController.get |
| GET | /api/hks/rusum-assessments | HksRusumAssessmentController.list |
| GET | /api/hks/sale-items/{saleItemId}/rusum-assessments | HksRusumAssessmentController.findAllBySaleItem |
| GET | /api/hks/kunye-allocations/{kunyeAllocationId}/rusum-assessment | HksRusumAssessmentController.findByAllocation |
| POST | /api/hks/kunye-allocations/{kunyeAllocationId}/rusum-assessment/recompute | HksRusumAssessmentController.recompute |
| POST | /api/hks/accounts/{accountId}/rusum-notification-type-classifications | HksRusumAssessmentController.classify |
| GET | /api/hks/accounts/{accountId}/rusum-notification-type-classifications | HksRusumAssessmentController.listClassifications |
| POST | /api/hks/workplace-mappings | HksWorkplaceMappingController.create |
| GET | /api/hks/workplace-mappings | HksWorkplaceMappingController.findAll |
| GET | /api/hks/workplace-mappings/{id} | HksWorkplaceMappingController.findById |
| POST | /api/hks/workplace-mappings/{id}/activate | HksWorkplaceMappingController.activate |
| POST | /api/hks/workplace-mappings/{id}/deactivate | HksWorkplaceMappingController.deactivate |
| POST | /api/hks/workplace-mappings/{id}/remote-verification | HksWorkplaceMappingController.verifyRemote |
| GET | /api/admin/imports | ImportController.list |
| POST | /api/admin/onboarding/financial-openings/{id}/reverse | OnboardingCorrectionController.financial |
| POST | /api/admin/onboarding/inventory-openings/{id}/reverse | OnboardingCorrectionController.inventory |
| POST | /api/organizations | OrganizationController.create |
| GET | /api/organizations | OrganizationController.findAll |
| GET | /api/organizations/{id} | OrganizationController.findById |
| PATCH | /api/organizations/{id}/active | OrganizationController.updateActive |
| GET | /api/platform/organizations/{organizationId}/subscription | PlatformSubscriptionController.find |
| GET | /api/platform/subscription-orders/{id} | PlatformSubscriptionOrderController.get |
| POST | /api/organizations/{organizationId}/product-catalog-options | ProductCatalogController.create |
| PATCH | /api/product-catalog-options/{id}/active | ProductCatalogController.active |
| GET | /api/reports/operational-summary | ReportController.summary |
| GET | /api/subscription/orders/{id} | SubscriptionOrderController.get |
| GET | /api/diagnostics | DiagnosticsController.get |

## API members with no qualified reference outside their defining file

This is a text-reference candidate list, not a dead-code proof; aliases, destructuring and same-file callers require follow-up.

| Function | Definition | Endpoint |
| --- | --- | --- |
| authApi.platformLogin | desktop/src/renderer/api/client.ts:94 | POST /api/platform/auth/login |
| currentAccountsApi.customerMovements | desktop/src/renderer/features/currentAccounts/api.ts:22 | GET /api/customers/${id}/financial-movements |
| currentAccountsApi.producerMovements | desktop/src/renderer/features/currentAccounts/api.ts:25 | GET /api/producers/${id}/financial-movements |
| platformApi.organization | desktop/src/renderer/features/platform/api.ts:30 | GET /api/platform/organizations/${id} |
| platformApi.subscriptions | desktop/src/renderer/features/platform/api.ts:37 | GET /api/platform/subscriptions |
| productCatalogApi.options | desktop/src/renderer/features/products/catalog.ts:16 | GET /api/organizations/${organizationId}/product-catalog-options?type=${type}${active===undefined?'': |
| productCatalogApi.uploadImage | desktop/src/renderer/features/products/catalog.ts:17 | PUT /api/products/${id}/image |
| productCatalogApi.removeImage | desktop/src/renderer/features/products/catalog.ts:18 | DELETE /api/products/${id}/image |
| receivingApi.listReceipts | desktop/src/renderer/features/receiving/api.ts:8 | GET /api/branches/${branchId}/goods-receipts |
| salesApi.listSales | desktop/src/renderer/features/sales/api.ts:5 | GET /api/branches/${branchId}/sales |
| settlementApi.listByBranch | desktop/src/renderer/features/settlement/api.ts:17 | GET /api/settlement/branches/${branchId}/producer-settlements |
| settlementApi.updateDraft | desktop/src/renderer/features/settlement/api.ts:21 | PUT /api/settlement/producer-settlements/${id} |

## Duplicate or overlapping surfaces

- Party/product reads recur across definitions, currentAccounts, receiving and sales API files, products/catalog.ts and PartySelector.tsx. Compare contracts and intended ownership before consolidation.
- shared/export.ts, shared/exportDocument.ts, shared/ExportMenu.tsx, cross-process src/shared/documentExport.ts and main-process export handlers overlap in export concerns; they are not established duplicates.
- Customer/producer wrappers deliberately share account components. Verify intended specialization.
- Tenant and platform subscription/order controllers have distinct administrative surfaces for related records. Verify boundaries and repeated logic later.
- Trader and consignment receipts have parallel document flows with different business meaning. Compare shared concerns without treating them as interchangeable.
- HKS künye/allocation/rüsum and mapping endpoints include surfaces with no desktop caller. Trace internal pipeline usage and intended access later.

Full cross references: api-callers.csv, frontend-files.csv, navigation-targets.csv and endpoints.csv.
