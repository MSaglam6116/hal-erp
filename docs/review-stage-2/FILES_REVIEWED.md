# Stage 2 files actually reviewed

Snapshot: develop at `4c356e43d14e35093554b36e650d165703e24445`.

Checked entries below mean the full production file was source-inspected in Stage 2. This does not mean tests passed, runtime behavior was validated, or every downstream business module was reviewed. Stage 1 files are not recounted.

New files: **145** (122 backend, 23 desktop); **5,992 physical source lines**, including blanks/comments and seeded SQL rows. Repeated reads count once.

| Review group | Files | Source lines |
| --- | ---: | ---: |
| backend businessnumber | 2 | 48 |
| backend commercial | 40 | 1179 |
| backend customer | 17 | 432 |
| backend operational request DTO support | 6 | 117 |
| backend producer | 9 | 399 |
| backend product | 34 | 847 |
| backend schema/numbering/catalog SQL | 14 | 1127 |
| desktop definitions | 4 | 205 |
| desktop parties | 1 | 101 |
| desktop products | 5 | 133 |
| desktop receiving | 7 | 689 |
| desktop sales | 6 | 715 |

## backend businessnumber

- [x] `backend/src/main/java/com/halerp/backend/businessnumber/api/ServerNumberedRequest.java` — B026; 15 lines.
- [x] `backend/src/main/java/com/halerp/backend/businessnumber/persistence/BusinessReferenceRepository.java` — B027; 33 lines.

## backend commercial

- [x] `backend/src/main/java/com/halerp/backend/commercial/api/CommercialChargeDefinitionController.java` — B041; 78 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/api/dto/CloneCommercialChargeDefinitionRequest.java` — B041; 17 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/api/dto/CommercialChargeDefinitionResponse.java` — B041; 15 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/api/dto/CommercialRuleOverlapResponse.java` — B041; 11 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/api/dto/CommercialRulePreviewItemResponse.java` — B041; 12 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/api/dto/CommercialRulePreviewRequest.java` — B041; 15 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/api/dto/CommercialRulePreviewResponse.java` — B041; 12 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/api/dto/CreateCommercialChargeDefinitionRequest.java` — B041; 23 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/api/dto/ExpireCommercialChargeDefinitionRequest.java` — B041; 6 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/api/dto/GoodsReceiptChargeResponse.java` — B041; 15 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/api/dto/SaleChargeResponse.java` — B041; 15 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/api/dto/SelectableManualCommercialRuleResponse.java` — B041; 11 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/api/dto/SelectedManualCommercialRuleResponse.java` — B042; 12 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeCalculation.java` — B043; 11 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeCalculationService.java` — B043; 52 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeDefinitionNotFoundException.java` — B043; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeDefinitionService.java` — B043; 247 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/application/CommercialChargeTenantBoundaryException.java` — B043; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/application/CommercialRuleResolver.java` — B043; 39 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/application/DuplicateCommercialChargeCodeException.java` — B043; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/application/InactiveCommercialChargeException.java` — B043; 9 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/application/InactiveCommercialOrganizationException.java` — B043; 9 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/application/InvalidCommercialChargeConfigurationException.java` — B043; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/application/InvalidManualCommercialRuleSelectionException.java` — B043; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/application/ManualCommercialRuleService.java` — B043; 92 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/domain/CommercialBaseType.java` — B044; 6 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/domain/CommercialCalculationType.java` — B044; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/domain/CommercialChargeDefinition.java` — B044; 69 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/domain/CommercialChargeType.java` — B044; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/domain/CommercialEffect.java` — B044; 6 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/domain/CommercialTransactionType.java` — B044; 6 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/domain/GoodsReceiptCharge.java` — B044; 97 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/domain/GoodsReceiptSelectedCommercialRule.java` — B044; 20 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/domain/SaleCharge.java` — B044; 96 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/domain/SaleSelectedCommercialRule.java` — B044; 20 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/persistence/CommercialChargeDefinitionRepository.java` — B045; 75 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/persistence/GoodsReceiptChargeRepository.java` — B045; 11 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/persistence/GoodsReceiptSelectedCommercialRuleRepository.java` — B045; 12 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/persistence/SaleChargeRepository.java` — B045; 11 lines.
- [x] `backend/src/main/java/com/halerp/backend/commercial/persistence/SaleSelectedCommercialRuleRepository.java` — B045; 12 lines.

## backend customer

- [x] `backend/src/main/java/com/halerp/backend/customer/api/CustomerController.java` — B032; 59 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/api/dto/CreateCustomerRequest.java` — B032; 19 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/api/dto/CustomerResponse.java` — B032; 13 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/api/dto/CustomerRiskResponse.java` — B032; 5 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/api/dto/UpdateCustomerRequest.java` — B032; 17 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/api/dto/UpdateCustomerRiskRequest.java` — B032; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/application/CustomerNotFoundException.java` — B033; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/application/CustomerRiskBlockedException.java` — B033; 2 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/application/CustomerRiskService.java` — B033; 18 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/application/CustomerService.java` — B033; 113 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/application/InvalidCustomerRiskRequestException.java` — B033; 2 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/domain/Customer.java` — B034; 89 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/domain/CustomerRiskProfile.java` — B034; 27 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/domain/CustomerRiskStatus.java` — B034; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/domain/CustomerType.java` — B034; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/persistence/CustomerRepository.java` — B035; 43 lines.
- [x] `backend/src/main/java/com/halerp/backend/customer/persistence/CustomerRiskProfileRepository.java` — B035; 5 lines.

## backend operational request DTO support

- [x] `backend/src/main/java/com/halerp/backend/receiving/api/dto/CreateGoodsReceiptItemRequest.java` — B046; 21 lines.
- [x] `backend/src/main/java/com/halerp/backend/receiving/api/dto/CreateGoodsReceiptRequest.java` — B046; 22 lines.
- [x] `backend/src/main/java/com/halerp/backend/receiving/api/dto/UpdateGoodsReceiptRequest.java` — B046; 19 lines.
- [x] `backend/src/main/java/com/halerp/backend/sale/api/dto/CreateSaleItemRequest.java` — B062; 17 lines.
- [x] `backend/src/main/java/com/halerp/backend/sale/api/dto/CreateSaleRequest.java` — B062; 19 lines.
- [x] `backend/src/main/java/com/halerp/backend/sale/api/dto/UpdateSaleRequest.java` — B062; 19 lines.

## backend producer

- [x] `backend/src/main/java/com/halerp/backend/producer/api/ProducerController.java` — B028; 62 lines.
- [x] `backend/src/main/java/com/halerp/backend/producer/api/dto/CreateProducerRequest.java` — B028; 22 lines.
- [x] `backend/src/main/java/com/halerp/backend/producer/api/dto/ProducerResponse.java` — B028; 13 lines.
- [x] `backend/src/main/java/com/halerp/backend/producer/api/dto/UpdateProducerRequest.java` — B028; 17 lines.
- [x] `backend/src/main/java/com/halerp/backend/producer/application/ProducerNotFoundException.java` — B029; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/producer/application/ProducerService.java` — B029; 118 lines.
- [x] `backend/src/main/java/com/halerp/backend/producer/domain/Producer.java` — B030; 111 lines.
- [x] `backend/src/main/java/com/halerp/backend/producer/domain/ProducerType.java` — B030; 6 lines.
- [x] `backend/src/main/java/com/halerp/backend/producer/persistence/ProducerRepository.java` — B031; 43 lines.

## backend product

- [x] `backend/src/main/java/com/halerp/backend/product/api/OfficialCatalogController.java` — B036; 32 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/api/ProductCatalogController.java` — B036; 8 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/api/ProductController.java` — B036; 54 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/api/ProductMediaController.java` — B036; 8 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/api/dto/CreateProductRequest.java` — B036; 17 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/api/dto/OfficialCatalogProductResponse.java` — B036; 10 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/api/dto/ProductCatalogOptionPageResponse.java` — B036; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/api/dto/ProductCatalogOptionRequest.java` — B036; 6 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/api/dto/ProductCatalogOptionResponse.java` — B036; 4 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/api/dto/ProductPageResponse.java` — B036; 4 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/api/dto/ProductResponse.java` — B036; 12 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/api/dto/UpdateProductRequest.java` — B036; 16 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/application/DuplicateProductCodeException.java` — B037; 9 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/application/InvalidProductImageException.java` — B037; 2 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/application/OfficialCatalogMaterializationService.java` — B037; 88 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/application/OfficialCatalogService.java` — B037; 104 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/application/ProductCatalogException.java` — B037; 2 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/application/ProductCatalogService.java` — B037; 20 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/application/ProductImageNotFoundException.java` — B037; 2 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/application/ProductImageResource.java` — B037; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/application/ProductMediaService.java` — B037; 23 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/application/ProductMediaStorageException.java` — B037; 2 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/application/ProductNotFoundException.java` — B037; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/application/ProductService.java` — B037; 143 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/application/ProductTextNormalizer.java` — B038; 11 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/application/ProductUnitChangeConflictException.java` — B038; 7 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/domain/OfficialProduct.java` — B039; 22 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/domain/OfficialProductVariant.java` — B039; 38 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/domain/Product.java` — B039; 91 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/domain/ProductCatalogOption.java` — B039; 27 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/domain/ProductCatalogOptionType.java` — B039; 3 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/persistence/OfficialProductVariantRepository.java` — B040; 12 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/persistence/ProductCatalogOptionRepository.java` — B040; 14 lines.
- [x] `backend/src/main/java/com/halerp/backend/product/persistence/ProductRepository.java` — B040; 43 lines.

## backend schema/numbering/catalog SQL

- [x] `backend/src/main/resources/db/migration/V10__commercial_calculation_foundation.sql` — B233; 98 lines.
- [x] `backend/src/main/resources/db/migration/V12__dynamic_commercial_rules.sql` — B233; 66 lines.
- [x] `backend/src/main/resources/db/migration/V19__draft_manual_commercial_rule_selections.sql` — B233; 20 lines.
- [x] `backend/src/main/resources/db/migration/V23__customer_risk_management.sql` — B234; 13 lines.
- [x] `backend/src/main/resources/db/migration/V26__product_catalog_v2.sql` — B234; 77 lines.
- [x] `backend/src/main/resources/db/migration/V30__organization_business_numbering.sql` — B234; 154 lines.
- [x] `backend/src/main/resources/db/migration/V31__legacy_receiving_lot_counter.sql` — B234; 22 lines.
- [x] `backend/src/main/resources/db/migration/V32__official_product_catalog.sql` — B235; 40 lines.
- [x] `backend/src/main/resources/db/migration/V33__seed_official_teblig_catalog.sql` — B235; 459 lines.
- [x] `backend/src/main/resources/db/migration/V36__official_catalog_default_active.sql` — B235; 36 lines.
- [x] `backend/src/main/resources/db/migration/V37__complete_official_catalog_materialization.sql` — B235; 56 lines.
- [x] `backend/src/main/resources/db/migration/V3__producer_and_product.sql` — B235; 48 lines.
- [x] `backend/src/main/resources/db/migration/V51__treasury_account_business_number.sql` — B236; 12 lines.
- [x] `backend/src/main/resources/db/migration/V6__customer.sql` — B237; 26 lines.

## desktop definitions

- [x] `desktop/src/renderer/features/definitions/CustomerRiskPanel.tsx` — B147; 6 lines.
- [x] `desktop/src/renderer/features/definitions/CommercialRulePages.tsx` — B148; 59 lines.
- [x] `desktop/src/renderer/features/definitions/PartyPages.tsx` — B148; 75 lines.
- [x] `desktop/src/renderer/features/definitions/ProductPages.tsx` — B148; 65 lines.

## desktop parties

- [x] `desktop/src/renderer/features/parties/PartySelector.tsx` — B169; 101 lines.

## desktop products

- [x] `desktop/src/renderer/features/products/catalog.ts` — B176; 20 lines.
- [x] `desktop/src/renderer/features/products/OfficialCatalogGroups.tsx` — B177; 26 lines.
- [x] `desktop/src/renderer/features/products/ProductSelector.tsx` — B177; 19 lines.
- [x] `desktop/src/renderer/features/products/ProductThumbnail.tsx` — B177; 8 lines.
- [x] `desktop/src/renderer/features/products/OfficialCatalogPage.tsx` — B178; 60 lines.

## desktop receiving

- [x] `desktop/src/renderer/features/receiving/api.ts` — B179; 49 lines.
- [x] `desktop/src/renderer/features/receiving/components/GoodsReceiptForm.tsx` — B180; 191 lines.
- [x] `desktop/src/renderer/features/receiving/components/ReceiptItemsEditor.tsx` — B180; 169 lines.
- [x] `desktop/src/renderer/features/receiving/EditGoodsReceiptPage.tsx` — B181; 60 lines.
- [x] `desktop/src/renderer/features/receiving/NewGoodsReceiptPage.tsx` — B181; 29 lines.
- [x] `desktop/src/renderer/features/receiving/format.ts` — B182; 4 lines.
- [x] `desktop/src/renderer/features/receiving/types.ts` — B183; 187 lines.

## desktop sales

- [x] `desktop/src/renderer/features/sales/api.ts` — B208; 24 lines.
- [x] `desktop/src/renderer/features/sales/components/SaleForm.tsx` — B209; 243 lines.
- [x] `desktop/src/renderer/features/sales/components/SaleItemsEditor.tsx` — B209; 161 lines.
- [x] `desktop/src/renderer/features/sales/EditSalePage.tsx` — B210; 80 lines.
- [x] `desktop/src/renderer/features/sales/NewSalePage.tsx` — B210; 63 lines.
- [x] `desktop/src/renderer/features/sales/types.ts` — B211; 144 lines.

## Context and incomplete caller inspections

See [context-files.csv](context-files.csv) for exact ranges/purpose. Partial callers retain cumulative `NOT_REVIEWED`; previously inspected Stage 1 files retain their prior state. V29 was consulted only to identify an unrelated subscription-catalog migration and was excluded.

The cumulative checklist is an overlay on the unchanged Stage 1 record and unchanged Stage 0 inventory. Unlisted/discovered files were not promoted to reviewed.
