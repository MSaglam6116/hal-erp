package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.consignment.persistence.ConsignmentReceiptRepository;
import com.halerp.backend.hks.api.dto.CreateHksNotificationRequest;
import com.halerp.backend.hks.api.dto.HksNotificationResponse;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.security.HksSubmissionPayloadVault;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.inventory.domain.Lot;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.product.domain.OfficialProduct;
import com.halerp.backend.product.domain.OfficialProductVariant;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.receiving.persistence.GoodsReceiptRepository;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleItem;
import com.halerp.backend.sale.domain.SaleItemLotAllocation;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Phase 5D: eligibility gate for creating a SALE_KUNYE_ALLOCATION HksNotification from a
 * Phase 5C HksKunyeAllocation. Never treats RESERVED, missing physical evidence, or a
 * declared/allocated quantity mismatch as sufficient to enqueue a durable HKS command - only a
 * CONFIRMED allocation with at least one immutable HksKunyeAllocationLotBinding, whose payload
 * quantity exactly matches, is eligible. Notification creation itself is still only the DRAFT
 * start of the existing Phase 4 outbox lifecycle, never proof of actual HKS delivery.
 */
class HksNotificationSaleSourceEligibilityTests {
    private final HksNotificationRepository notifications = mock(HksNotificationRepository.class);
    private final HksSubmissionAttemptRepository attempts = mock(HksSubmissionAttemptRepository.class);
    private final HksNotificationStatusHistoryRepository history = mock(HksNotificationStatusHistoryRepository.class);
    private final HksReconciliationAttemptRepository reconciliations = mock(HksReconciliationAttemptRepository.class);
    private final HksAccountRepository accounts = mock(HksAccountRepository.class);
    private final HksProductMappingRepository productMappings = mock(HksProductMappingRepository.class);
    private final HksWorkplaceMappingRepository workplaceMappings = mock(HksWorkplaceMappingRepository.class);
    private final HksReferenceEntryRepository references = mock(HksReferenceEntryRepository.class);
    private final GoodsReceiptRepository goodsReceipts = mock(GoodsReceiptRepository.class);
    private final ConsignmentReceiptRepository consignments = mock(ConsignmentReceiptRepository.class);
    private final InboundShipmentDraftRepository inboundDrafts = mock(InboundShipmentDraftRepository.class);
    private final HksKunyeAllocationRepository kunyeAllocations = mock(HksKunyeAllocationRepository.class);
    private final HksKunyeAllocationLotBindingRepository kunyeAllocationBindings = mock(HksKunyeAllocationLotBindingRepository.class);
    private final HksRusumCalculationService rusumCalculation = mock(HksRusumCalculationService.class);
    private final HksSubmissionPayloadVault payloadVault = mock(HksSubmissionPayloadVault.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final AuditService audit = mock(AuditService.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final SaleRepository sales = mock(SaleRepository.class);

    private final HksNotificationService service = new HksNotificationService(notifications, attempts, history,
            reconciliations, accounts, productMappings, workplaceMappings, references, goodsReceipts, consignments,
            inboundDrafts, kunyeAllocations, kunyeAllocationBindings, rusumCalculation, payloadVault, currentUser, audit,
            entityManager, sales);

    private final UUID organizationId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();
    private final Organization organization = mock(Organization.class);
    private final HksAccount account = mock(HksAccount.class);

    private void stubCommonTenant() {
        when(organization.getId()).thenReturn(organizationId);
        when(currentUser.organizationId()).thenReturn(organizationId);
        // HksNotificationService.create() builds the new HksNotification with current.organization()
        // (the entity reference), not current.organizationId() (the UUID) - both must resolve to the
        // same tenant, or HksNotification's own tenant-context constructor check rejects it.
        when(currentUser.organization()).thenReturn(organization);
        when(currentUser.userId()).thenReturn(UUID.randomUUID());
        when(account.getId()).thenReturn(accountId);
        when(account.getOrganization()).thenReturn(organization);
        when(accounts.findByIdForUpdate(accountId, organizationId)).thenReturn(Optional.of(account));
        when(entityManager.getReference(eq(AppUser.class), any())).thenReturn(mock(AppUser.class));
    }

    @Test void createRejectsWhenAllocationIsNotConfirmed() {
        stubCommonTenant();
        HksKunyeAllocation allocation = allocation(HksKunyeAllocationStatus.RESERVED, account, new BigDecimal("5.000"));
        when(kunyeAllocations.findForUpdate(allocation.getId(), organizationId)).thenReturn(Optional.of(allocation));

        assertThatThrownBy(() -> service.create(request(allocation.getId(), new BigDecimal("5.000"))))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(notifications, never()).saveAndFlush(any());
    }

    @Test void createRejectsWhenConfirmedAllocationHasNoPhysicalBindingEvidence() {
        stubCommonTenant();
        HksKunyeAllocation allocation = allocation(HksKunyeAllocationStatus.CONFIRMED, account, new BigDecimal("5.000"));
        when(kunyeAllocations.findForUpdate(allocation.getId(), organizationId)).thenReturn(Optional.of(allocation));
        when(kunyeAllocationBindings.findAllByOrganizationIdAndKunyeAllocationIdOrderByCreatedAtAsc(
                organizationId, allocation.getId())).thenReturn(List.of());

        assertThatThrownBy(() -> service.create(request(allocation.getId(), new BigDecimal("5.000"))))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(notifications, never()).saveAndFlush(any());
    }

    @Test void createRejectsWhenConfirmedAllocationHasOnlyPartialPhysicalBindingEvidence() {
        // Verifies the FULL recorded quantity, not merely that some binding row exists: a 5kg
        // allocation with only 2kg of recorded evidence must still be rejected.
        stubCommonTenant();
        HksKunyeAllocation allocation = allocation(HksKunyeAllocationStatus.CONFIRMED, account, new BigDecimal("5.000"));
        when(kunyeAllocations.findForUpdate(allocation.getId(), organizationId)).thenReturn(Optional.of(allocation));
        HksKunyeAllocationLotBinding partialBinding = binding(allocation, "2.000");
        when(kunyeAllocationBindings.findAllByOrganizationIdAndKunyeAllocationIdOrderByCreatedAtAsc(
                organizationId, allocation.getId())).thenReturn(List.of(partialBinding));

        assertThatThrownBy(() -> service.create(request(allocation.getId(), new BigDecimal("5.000"))))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(notifications, never()).saveAndFlush(any());
    }

    @Test void createRejectsWhenAllocationBelongsToADifferentAccount() {
        stubCommonTenant();
        HksAccount otherAccount = mock(HksAccount.class);
        when(otherAccount.getId()).thenReturn(UUID.randomUUID());
        HksKunyeAllocation allocation = allocation(HksKunyeAllocationStatus.CONFIRMED, otherAccount, new BigDecimal("5.000"));
        when(kunyeAllocations.findForUpdate(allocation.getId(), organizationId)).thenReturn(Optional.of(allocation));

        assertThatThrownBy(() -> service.create(request(allocation.getId(), new BigDecimal("5.000"))))
                .isInstanceOf(HksResourceNotFoundException.class);
        verify(notifications, never()).saveAndFlush(any());
    }

    @Test void createRejectsWhenNotifiedQuantityDoesNotMatchTheConfirmedAllocationQuantity() {
        stubCommonTenant();
        HksKunyeAllocation allocation = allocation(HksKunyeAllocationStatus.CONFIRMED, account, new BigDecimal("5.000"));
        when(kunyeAllocations.findForUpdate(allocation.getId(), organizationId)).thenReturn(Optional.of(allocation));
        HksKunyeAllocationLotBinding fullBinding = binding(allocation, "5.000");
        when(kunyeAllocationBindings.findAllByOrganizationIdAndKunyeAllocationIdOrderByCreatedAtAsc(
                organizationId, allocation.getId())).thenReturn(List.of(fullBinding));

        // Payload declares 4kg but the confirmed allocation is for 5kg.
        assertThatThrownBy(() -> service.create(request(allocation.getId(), new BigDecimal("4.000"))))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(notifications, never()).saveAndFlush(any());
    }

    @Test void createRejectsAConfirmedAllocationWhoseAuthoritativeSaleIsCancelled() {
        stubCommonTenant();
        HksKunyeAllocation allocation = allocation(HksKunyeAllocationStatus.CONFIRMED, account,
                new BigDecimal("5.000"));
        when(kunyeAllocations.findForUpdate(allocation.getId(), organizationId)).thenReturn(Optional.of(allocation));
        when(allocation.getSaleItem().getSale().getStatus()).thenReturn(SaleStatus.CANCELLED);

        assertThatThrownBy(() -> service.create(request(allocation.getId(), new BigDecimal("5.000"))))
                .isInstanceOf(HksInvalidRequestException.class);

        verify(notifications, never()).saveAndFlush(any());
        verifyNoInteractions(payloadVault);
    }

    @Test void createSucceedsForAConfirmedAllocationWithMatchingQuantityAndBindingEvidence() {
        stubCommonTenant();
        HksKunyeAllocation allocation = allocation(HksKunyeAllocationStatus.CONFIRMED, account, new BigDecimal("5.000"));
        when(kunyeAllocations.findForUpdate(allocation.getId(), organizationId)).thenReturn(Optional.of(allocation));
        HksKunyeAllocationLotBinding fullBinding = binding(allocation, "5.000");
        when(kunyeAllocationBindings.findAllByOrganizationIdAndKunyeAllocationIdOrderByCreatedAtAsc(
                organizationId, allocation.getId())).thenReturn(List.of(fullBinding));

        HksProductMapping productMapping = mock(HksProductMapping.class);
        UUID productMappingId = UUID.randomUUID();
        when(productMapping.getId()).thenReturn(productMappingId);
        when(productMapping.getAccount()).thenReturn(account);
        when(productMapping.getOrganization()).thenReturn(organization);
        when(productMapping.getStatus()).thenReturn(HksProductMappingStatus.APPROVED);
        when(productMapping.getHksProductId()).thenReturn("1");
        when(productMapping.getHksVarietyId()).thenReturn(null);
        when(productMapping.getHksQuantityUnitId()).thenReturn("2");
        when(productMapping.getVersion()).thenReturn(1L);
        Product physicalProduct = allocation.getSaleItem().getProduct();
        OfficialProductVariant physicalVariant = physicalProduct.getOfficialVariant();
        OfficialProduct physicalOfficialProduct = physicalVariant.getProduct();
        when(productMapping.getOfficialProduct()).thenReturn(physicalOfficialProduct);
        when(productMapping.getOfficialVariant()).thenReturn(physicalVariant);
        when(productMappings.findForUpdate(productMappingId, organizationId)).thenReturn(Optional.of(productMapping));

        when(references.existsByOrganizationIdAndAccountIdAndDatasetAndExternalIdAndParentExternalIdAndCurrentlyObservedTrue(
                organizationId, accountId, "BILDIRIM_TURLERI", "3", "")).thenReturn(true);

        HksSubmissionPayloadVault.SealedPayload sealed = new HksSubmissionPayloadVault.SealedPayload(
                new EncryptedHksSubmissionPayload(new byte[20], new byte[12], (short) 1, 1),
                "a".repeat(64), (short) 1);
        when(payloadVault.seal(any())).thenReturn(sealed);
        when(notifications.findByOrganizationIdAndBusinessCommandKey(eq(organizationId), any())).thenReturn(Optional.empty());
        when(notifications.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        HksRusumAssessment assessment = mock(HksRusumAssessment.class);
        when(assessment.getOutcome()).thenReturn(HksRusumOutcome.CALCULATED);
        when(assessment.getCalculatedAmount()).thenReturn(new BigDecimal("0.05"));
        when(rusumCalculation.assessNewAllocationNotification(eq(allocation), any(HksNotificationPayload.class),
                isNull(), eq(productMapping), any(HksNotification.class))).thenReturn(assessment);

        HksNotificationResponse response = service.create(request(allocation.getId(), new BigDecimal("5.000"), productMappingId));

        assertThat(response.status()).isEqualTo(HksNotificationStatus.DRAFT);
        assertThat(response.sourceType()).isEqualTo(HksNotificationSourceType.SALE_KUNYE_ALLOCATION);
        assertThat(response.sourceId()).isEqualTo(allocation.getId());
        verify(notifications).saveAndFlush(any());
        verify(history).save(any());

        OfficialProductVariant unrelatedVariant = mock(OfficialProductVariant.class);
        when(unrelatedVariant.getId()).thenReturn(UUID.randomUUID());
        when(productMapping.getOfficialVariant()).thenReturn(unrelatedVariant);
        assertThatThrownBy(() -> service.create(request(allocation.getId(), new BigDecimal("5.000"), productMappingId)))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(notifications, times(1)).saveAndFlush(any());
    }

    private HksKunyeAllocation allocation(HksKunyeAllocationStatus status, HksAccount owningAccount, BigDecimal allocatedQuantity) {
        Organization saleOrg = organization;
        Company company = mock(Company.class);
        when(company.getOrganization()).thenReturn(saleOrg);
        Branch branch = mock(Branch.class);
        when(branch.getId()).thenReturn(UUID.randomUUID());
        when(branch.getCompany()).thenReturn(company);
        Sale sale = mock(Sale.class);
        UUID saleId = UUID.randomUUID();
        when(sale.getId()).thenReturn(saleId);
        when(sale.getOrganization()).thenReturn(saleOrg);
        when(sale.getBranch()).thenReturn(branch);
        when(sale.getStatus()).thenReturn(SaleStatus.COMPLETED);
        when(sales.findByIdForUpdate(saleId)).thenReturn(Optional.of(sale));
        SaleItem saleItem = mock(SaleItem.class);
        when(saleItem.getId()).thenReturn(UUID.randomUUID());
        when(saleItem.getSale()).thenReturn(sale);
        when(saleItem.getUnit()).thenReturn(com.halerp.backend.shared.domain.UnitOfMeasure.KG);
        Product product = mock(Product.class);
        when(product.getId()).thenReturn(UUID.randomUUID());
        OfficialProduct officialProduct = mock(OfficialProduct.class);
        when(officialProduct.getId()).thenReturn(UUID.randomUUID());
        OfficialProductVariant variant = mock(OfficialProductVariant.class);
        when(variant.getId()).thenReturn(UUID.randomUUID());
        when(variant.getProduct()).thenReturn(officialProduct);
        when(variant.initialCommercialUnit()).thenReturn(com.halerp.backend.shared.domain.UnitOfMeasure.KG);
        when(product.getOfficialVariant()).thenReturn(variant);
        when(saleItem.getProduct()).thenReturn(product);
        HksKunyeAllocation allocation = mock(HksKunyeAllocation.class);
        when(allocation.getId()).thenReturn(UUID.randomUUID());
        when(allocation.getAccount()).thenReturn(owningAccount);
        when(allocation.getStatus()).thenReturn(status);
        when(allocation.getAllocatedQuantity()).thenReturn(allocatedQuantity);
        when(allocation.getAllocatedUnit()).thenReturn(com.halerp.backend.shared.domain.UnitOfMeasure.KG);
        when(allocation.getSaleItem()).thenReturn(saleItem);
        return allocation;
    }

    private CreateHksNotificationRequest request(UUID allocationId, BigDecimal declaredQuantity) {
        return request(allocationId, declaredQuantity, UUID.randomUUID());
    }

    private CreateHksNotificationRequest request(UUID allocationId, BigDecimal declaredQuantity, UUID productMappingId) {
        HksNotificationPayload.Goods goods = new HksNotificationPayload.Goods(
                null, null, null, "1", declaredQuantity, null, null, "2", null, null, null, null);
        HksNotificationPayload payload = new HksNotificationPayload(goods, "3", null, null, null, null, null);
        return new CreateHksNotificationRequest(accountId, HksNotificationSourceType.SALE_KUNYE_ALLOCATION,
                allocationId, 1, productMappingId, null, null, payload);
    }

    private HksKunyeAllocationLotBinding binding(HksKunyeAllocation allocation, String quantity) {
        HksKunyeAllocationLotBinding binding = mock(HksKunyeAllocationLotBinding.class);
        SaleItemLotAllocation physical = mock(SaleItemLotAllocation.class);
        Lot lot = mock(Lot.class);
        SaleItem saleItem = allocation.getSaleItem();
        Product product = saleItem.getProduct();
        var unit = allocation.getAllocatedUnit();
        when(binding.getBoundQuantity()).thenReturn(new BigDecimal(quantity));
        when(binding.getSaleItemLotAllocation()).thenReturn(physical);
        when(physical.getSaleItem()).thenReturn(saleItem);
        when(physical.getLot()).thenReturn(lot);
        when(lot.getProduct()).thenReturn(product);
        when(lot.getUnit()).thenReturn(unit);
        return binding;
    }
}
