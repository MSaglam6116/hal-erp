package com.halerp.backend.receiving.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.commercial.application.*;
import com.halerp.backend.commercial.persistence.GoodsReceiptChargeRepository;
import com.halerp.backend.financial.application.FinancialLedgerService;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.receiving.api.dto.*;
import com.halerp.backend.receiving.domain.*;
import com.halerp.backend.receiving.persistence.*;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.shared.security.AccessControlService;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GoodsReceiptUpdateServiceTests {
    private final GoodsReceiptRepository receiptRepository = mock(GoodsReceiptRepository.class);
    private final GoodsReceiptItemRepository itemRepository = mock(GoodsReceiptItemRepository.class);
    private final BranchRepository branchRepository = mock(BranchRepository.class);
    private final ProducerRepository producerRepository = mock(ProducerRepository.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final LotRepository lotRepository = mock(LotRepository.class);
    private final InventoryMovementRepository movementRepository = mock(InventoryMovementRepository.class);
    private final GoodsReceiptChargeRepository chargeRepository = mock(GoodsReceiptChargeRepository.class);
    private final CommercialRuleResolver ruleResolver = mock(CommercialRuleResolver.class);
    private final CommercialChargeCalculationService calculationService = mock(CommercialChargeCalculationService.class);
    private final ManualCommercialRuleService manualRuleService = mock(ManualCommercialRuleService.class);
    private final FinancialLedgerService financialLedgerService = mock(FinancialLedgerService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final AccessControlService accessControl = mock(AccessControlService.class);
    private final GoodsReceiptService service = new GoodsReceiptService(receiptRepository, itemRepository,
            branchRepository, producerRepository, productRepository, lotRepository,
            movementRepository, chargeRepository, ruleResolver, calculationService, manualRuleService, financialLedgerService,
            auditService, currentUser, accessControl);

    @Test
    void replacesDraftHeaderProducerAndItemsAndAuditsWithoutOperationalEffects() {
        Fixture fixture = allowDraft();
        Instant createdAt = Instant.parse("2026-08-01T10:00:00Z");
        when(fixture.receipt().getCreatedAt()).thenReturn(createdAt);
        UpdateGoodsReceiptRequest request = request(fixture.producerId(), " mk-002 ", LocalDate.of(2026, 8, 28),
                "Updated note", List.of(item(fixture.productId(), "12.000", "21.0000", "13.000", "1.000", "12.000")));

        GoodsReceiptResponse response = service.update(fixture.receiptId(), request);

        verify(fixture.receipt()).updateDraft(fixture.producer(), request.receiptDate(), "Updated note");
        verify(itemRepository).deleteDraftItemsByReceiptId(fixture.receiptId());
        ArgumentCaptor<List<GoodsReceiptItem>> items = listCaptor();
        verify(itemRepository).saveAll(items.capture());
        assertThat(items.getValue()).singleElement().satisfies(saved -> {
            assertThat(saved.getProduct()).isSameAs(fixture.product());
            assertThat(saved.getQuantity()).isEqualByComparingTo("12.000");
            assertThat(saved.getUnitCost()).isEqualByComparingTo("21.0000");
            assertThat(saved.getGrossWeightKg()).isEqualByComparingTo("13.000");
            assertThat(saved.getTareWeightKg()).isEqualByComparingTo("1.000");
            assertThat(saved.getNetWeightKg()).isEqualByComparingTo("12.000");
        });
        assertThat(response.id()).isEqualTo(fixture.receiptId());
        assertThat(response.createdAt()).isEqualTo(createdAt);
        assertThat(response.status()).isEqualTo(GoodsReceiptStatus.DRAFT);
        verify(auditService).record(eq(fixture.organizationId()), eq(fixture.branchId()),
                eq(AuditEntityType.GOODS_RECEIPT), eq(fixture.receiptId()), eq(AuditAction.UPDATE),
                eq(Map.of("receiptNumber", "MK-002", "itemCount", 1,"manualRuleCount",0)));
        verifyNoInteractions(lotRepository, movementRepository, financialLedgerService,
                chargeRepository, ruleResolver, calculationService);
    }

    @Test
    void rejectsDuplicateProductUnitBeforeReplacingAnything() {
        Fixture fixture = allowDraft();
        var duplicate = item(fixture.productId(), "1.000", "2.0000", null, null, null);
        assertThatThrownBy(() -> service.update(fixture.receiptId(), request(fixture.producerId(), "MK-2",
                LocalDate.now(), null, List.of(duplicate, duplicate))))
                .isInstanceOf(DuplicateReceiptItemException.class);
        verifyNoInteractions(itemRepository, auditService);
    }

    @Test
    void rejectsProductUnitAndWeightMismatch() {
        Fixture fixture = allowDraft();
        var wrongUnit = new CreateGoodsReceiptItemRequest(fixture.productId(), new BigDecimal("1.000"),
                UnitOfMeasure.PIECE, null, null, null, null, new BigDecimal("2.0000"), null);
        assertThatThrownBy(() -> service.update(fixture.receiptId(), request(fixture.producerId(), "MK-2",
                LocalDate.now(), null, List.of(wrongUnit)))).isInstanceOf(ProductUnitMismatchException.class);
        verifyNoInteractions(itemRepository, auditService);

        clearInvocations(itemRepository, auditService, productRepository, producerRepository);
        var invalidWeight = item(fixture.productId(), "1.000", "2.0000", "10.000", "2.000", "7.000");
        assertThatThrownBy(() -> service.update(fixture.receiptId(), request(fixture.producerId(), "MK-2",
                LocalDate.now(), null, List.of(invalidWeight)))).isInstanceOf(InvalidWeightException.class);
        verifyNoInteractions(itemRepository, auditService);
    }

    @Test
    void updatingDraftPreservesOriginalNumberAndDoesNotAllocateOrCheckAnotherNumber() {
        Fixture fixture = allowDraft();
        var response = service.update(fixture.receiptId(), request(fixture.producerId(), "unused",
                LocalDate.now(), null, List.of(item(fixture.productId(), "1", "2", null, null, null))));
        assertThat(response.receiptNumber()).isEqualTo("MK-002");
        verify(receiptRepository, never()).existsByBranchIdAndReceiptNumberAndIdNot(any(), any(), any());
        assertThat(UpdateGoodsReceiptRequest.class.getRecordComponents()).extracting(java.lang.reflect.RecordComponent::getName)
                .doesNotContain("receiptNumber");
    }

    @Test
    void rejectsInactiveOrCrossTenantProducerAndProduct() {
        Fixture fixture = allowDraft();
        when(fixture.producer().isActive()).thenReturn(false);
        assertRejected(fixture, InactiveMasterDataException.class);

        when(fixture.producer().isActive()).thenReturn(true);
        Organization other = mock(Organization.class); when(other.getId()).thenReturn(UUID.randomUUID());
        when(fixture.producer().getOrganization()).thenReturn(other);
        assertRejected(fixture, TenantBoundaryViolationException.class);

        when(fixture.producer().getOrganization()).thenReturn(fixture.organization());
        when(fixture.product().isActive()).thenReturn(false);
        assertRejected(fixture, InactiveMasterDataException.class);

        when(fixture.product().isActive()).thenReturn(true);
        when(fixture.product().getOrganization()).thenReturn(other);
        assertRejected(fixture, TenantBoundaryViolationException.class);
        verifyNoInteractions(itemRepository, auditService);
    }

    @Test
    void completedAndCancelledReceiptsAreRecheckedAfterLock() {
        for (GoodsReceiptStatus status : List.of(GoodsReceiptStatus.COMPLETED, GoodsReceiptStatus.CANCELLED)) {
            reset(receiptRepository, itemRepository, producerRepository, productRepository, auditService, currentUser);
            Fixture fixture = allowDraft(); when(fixture.receipt().getStatus()).thenReturn(status);
            assertThatThrownBy(() -> service.update(fixture.receiptId(), request(fixture.producerId(), "MK-2",
                    LocalDate.now(), null, List.of(item(fixture.productId(), "1", "2", null, null, null)))))
                    .isInstanceOf(InvalidGoodsReceiptStateException.class);
            verify(receiptRepository).findByIdForUpdate(fixture.receiptId());
            verifyNoInteractions(itemRepository, auditService);
        }
    }

    @Test
    void missingReceiptIsNotFoundAndCrossOrganizationReceiptIsForbiddenBeforeMutation() {
        UUID missingId = UUID.randomUUID();
        assertThatThrownBy(() -> service.update(missingId, request(UUID.randomUUID(), "MK-2", LocalDate.now(),
                null, List.of(item(UUID.randomUUID(), "1", "2", null, null, null)))))
                .isInstanceOf(GoodsReceiptNotFoundException.class);
        verifyNoInteractions(itemRepository, auditService);

        Fixture fixture = allowDraft();
        when(currentUser.organizationId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(() -> service.update(fixture.receiptId(), request(fixture.producerId(), "MK-2",
                LocalDate.now(), null, List.of(item(fixture.productId(), "1", "2", null, null, null)))))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        verifyNoInteractions(itemRepository, auditService);
    }

    @Test
    void updateRequestRetainsQuantityCostAndRequiredFieldConstraints() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator(); UUID id = UUID.randomUUID();
            var invalidItem = new CreateGoodsReceiptItemRequest(id, BigDecimal.ZERO, UnitOfMeasure.KG,
                    null, null, null, null, new BigDecimal("1.00001"), null);
            var violations = validator.validate(new UpdateGoodsReceiptRequest(id, null, null,
                    List.of(invalidItem),Set.of()));
            assertThat(violations).extracting(value -> value.getPropertyPath().toString())
                    .contains("receiptDate", "items[0].quantity", "items[0].unitCost");
        }
    }

    @Test
    void draftCancellationAuditsTheActualTransition() {
        Fixture fixture = allowDraft();
        when(fixture.receipt().getStatus()).thenReturn(GoodsReceiptStatus.DRAFT, GoodsReceiptStatus.CANCELLED);
        when(itemRepository.findAllByGoodsReceiptIdOrderById(fixture.receiptId())).thenReturn(List.of());
        when(chargeRepository.findAllByGoodsReceiptIdInOrderByCreatedAtAscIdAsc(List.of(fixture.receiptId())))
                .thenReturn(List.of());

        GoodsReceiptResponse response = service.cancel(fixture.receiptId());

        assertThat(response.status()).isEqualTo(GoodsReceiptStatus.CANCELLED);
        verify(fixture.receipt()).cancel();
        verify(auditService).record(fixture.organizationId(), fixture.branchId(), AuditEntityType.GOODS_RECEIPT,
                fixture.receiptId(), AuditAction.CANCEL,
                Map.of("fromStatus", GoodsReceiptStatus.DRAFT, "toStatus", GoodsReceiptStatus.CANCELLED));
    }

    @Test
    void reversedReceiptCannotTransitionToCancelledOrCauseSideEffects() {
        Fixture fixture = allowDraft();
        when(fixture.receipt().getStatus()).thenReturn(GoodsReceiptStatus.REVERSED);

        assertThatThrownBy(() -> service.cancel(fixture.receiptId()))
                .isInstanceOf(InvalidGoodsReceiptStateException.class);

        verify(fixture.receipt(), never()).cancel();
        verify(receiptRepository, never()).saveAndFlush(any());
        verifyNoInteractions(auditService, movementRepository, financialLedgerService);
    }

    @Test
    void receiptDomainAlsoRejectsReversedToCancelled() {
        Organization organization = mock(Organization.class); Company company = mock(Company.class);
        Branch branch = mock(Branch.class); Producer producer = mock(Producer.class);
        GoodsReceipt receipt = new GoodsReceipt(organization, company, branch, producer, null, LocalDate.now(), null);
        receipt.complete(new BigDecimal("1.00"), BigDecimal.ZERO, new BigDecimal("1.00"));
        receipt.reverse();
        assertThatThrownBy(receipt::cancel).isInstanceOf(IllegalStateException.class);
        assertThat(receipt.getStatus()).isEqualTo(GoodsReceiptStatus.REVERSED);
    }

    private void assertRejected(Fixture fixture, Class<? extends Throwable> type) {
        assertThatThrownBy(() -> service.update(fixture.receiptId(), request(fixture.producerId(), "MK-2",
                LocalDate.now(), null, List.of(item(fixture.productId(), "1", "2", null, null, null)))))
                .isInstanceOf(type);
    }

    private Fixture allowDraft() {
        UUID receiptId = UUID.randomUUID(); UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID(); UUID producerId = UUID.randomUUID(); UUID productId = UUID.randomUUID();
        GoodsReceipt receipt = mock(GoodsReceipt.class); Organization organization = mock(Organization.class);
        Company company = mock(Company.class); Branch branch = mock(Branch.class);
        Producer producer = mock(Producer.class); Product product = mock(Product.class);
        when(receiptRepository.findByIdForUpdate(receiptId)).thenReturn(Optional.of(receipt));
        when(receipt.getId()).thenReturn(receiptId); when(receipt.getStatus()).thenReturn(GoodsReceiptStatus.DRAFT);
        when(receipt.getOrganization()).thenReturn(organization); when(receipt.getCompany()).thenReturn(company);
        when(receipt.getBranch()).thenReturn(branch); when(receipt.getProducer()).thenReturn(mock(Producer.class));
        when(receipt.getReceiptNumber()).thenReturn("MK-002"); when(receipt.getReceiptDate()).thenReturn(LocalDate.now());
        when(receipt.getChargeTotal()).thenReturn(new BigDecimal("0.00"));
        when(organization.getId()).thenReturn(organizationId); when(organization.isActive()).thenReturn(true);
        when(company.getId()).thenReturn(UUID.randomUUID()); when(company.isActive()).thenReturn(true);
        when(branch.getId()).thenReturn(branchId); when(branch.isActive()).thenReturn(true);
        when(currentUser.organizationId()).thenReturn(organizationId);
        when(accessControl.branch(branchId)).thenReturn(true);
        when(producerRepository.findById(producerId)).thenReturn(Optional.of(producer));
        when(producer.getId()).thenReturn(producerId); when(producer.isActive()).thenReturn(true);
        when(producer.getOrganization()).thenReturn(organization);
        when(productRepository.findAllById(any())).thenReturn(List.of(product));
        when(product.getId()).thenReturn(productId); when(product.isActive()).thenReturn(true);
        when(product.getOrganization()).thenReturn(organization); when(product.getDefaultUnit()).thenReturn(UnitOfMeasure.KG);
        return new Fixture(receiptId, organizationId, branchId, producerId, productId, receipt,
                organization, producer, product);
    }

    private static UpdateGoodsReceiptRequest request(UUID producerId, String number, LocalDate date, String notes,
                                                     List<CreateGoodsReceiptItemRequest> items) {
        return new UpdateGoodsReceiptRequest(producerId, date, notes, items,Set.of());
    }
    private static CreateGoodsReceiptItemRequest item(UUID productId, String quantity, String cost,
            String gross, String tare, String net) {
        return new CreateGoodsReceiptItemRequest(productId, new BigDecimal(quantity), UnitOfMeasure.KG, null,
                decimal(gross), decimal(tare), decimal(net), new BigDecimal(cost), "Updated item");
    }
    private static BigDecimal decimal(String value) { return value == null ? null : new BigDecimal(value); }
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ArgumentCaptor<List<GoodsReceiptItem>> listCaptor() {
        return (ArgumentCaptor) ArgumentCaptor.forClass(List.class);
    }
    private record Fixture(UUID receiptId, UUID organizationId, UUID branchId, UUID producerId, UUID productId,
                           GoodsReceipt receipt, Organization organization, Producer producer, Product product) {}
}
