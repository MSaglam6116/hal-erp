package com.halerp.backend.receiving.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.commercial.application.*;
import com.halerp.backend.commercial.persistence.GoodsReceiptChargeRepository;
import com.halerp.backend.financial.application.FinancialLedgerService;
import com.halerp.backend.financial.domain.*;
import com.halerp.backend.inventory.domain.*;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.receiving.domain.*;
import com.halerp.backend.receiving.persistence.*;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.security.access.AccessDeniedException;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GoodsReceiptReversalServiceTests {
    private final GoodsReceiptRepository receiptRepository = mock(GoodsReceiptRepository.class);
    private final GoodsReceiptItemRepository itemRepository = mock(GoodsReceiptItemRepository.class);
    private final BranchRepository branchRepository = mock(BranchRepository.class);
    private final ProducerRepository producerRepository = mock(ProducerRepository.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final LotRepository lotRepository = mock(LotRepository.class);
    private final LotNumberRepository lotNumberRepository = mock(LotNumberRepository.class);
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
            branchRepository, producerRepository, productRepository, lotRepository, lotNumberRepository,
            movementRepository, chargeRepository, ruleResolver, calculationService, manualRuleService, financialLedgerService,
            auditService, currentUser, accessControl);

    @Test
    void reversesUnconsumedReceiptWithCompensatingLedgersAndPreservedSnapshot() {
        Fixture fixture = completedFixture("10.000");
        when(fixture.receipt().getStatus()).thenReturn(GoodsReceiptStatus.COMPLETED, GoodsReceiptStatus.REVERSED);
        when(fixture.producer().isActive()).thenReturn(false);
        when(fixture.product().isActive()).thenReturn(false);

        var response = service.reverse(fixture.receiptId());

        verify(fixture.receipt()).reverse();
        assertThat(response.status()).isEqualTo(GoodsReceiptStatus.REVERSED);
        assertThat(response.purchaseSubtotal()).isEqualByComparingTo("200.00");
        assertThat(response.chargeTotal()).isEqualByComparingTo("-10.00");
        assertThat(response.producerPayableAmount()).isEqualByComparingTo("190.00");
        assertThat(response.items()).hasSize(1);
        verify(chargeRepository).findAllByGoodsReceiptIdInOrderByCreatedAtAscIdAsc(List.of(fixture.receiptId()));

        ArgumentCaptor<List<InventoryMovement>> movementCaptor = inventoryCaptor();
        verify(movementRepository).saveAllAndFlush(movementCaptor.capture());
        assertThat(movementCaptor.getValue()).singleElement().satisfies(reversal -> {
            assertThat(reversal.getMovementType()).isEqualTo(InventoryMovementType.GOODS_RECEIPT_REVERSAL);
            assertThat(reversal.getQuantity()).isEqualByComparingTo("-10.000");
            assertThat(reversal.getReferenceType()).isEqualTo("INVENTORY_MOVEMENT");
            assertThat(reversal.getReferenceId()).isEqualTo(fixture.originalMovementId());
        });
        verify(fixture.lot()).deactivate();
        verify(lotRepository).saveAllAndFlush(List.of(fixture.lot()));
        verify(financialLedgerService).reverseMovement(fixture.organizationId(), FinancialPartyType.PRODUCER,
                fixture.producerId(), FinancialMovementType.PRODUCER_PURCHASE,
                FinancialMovementType.PRODUCER_PURCHASE_REVERSAL, "GOODS_RECEIPT", fixture.receiptId(),
                fixture.receiptDate(), "Producer purchase reversal MK-1");
        verify(auditService).record(fixture.organizationId(), fixture.branchId(), AuditEntityType.GOODS_RECEIPT,
                fixture.receiptId(), AuditAction.REVERSE, Map.of("fromStatus", GoodsReceiptStatus.COMPLETED,
                        "toStatus", GoodsReceiptStatus.REVERSED, "receiptNumber", "MK-1", "itemCount", 1));
        verifyNoInteractions(ruleResolver, calculationService, producerRepository, productRepository);
        verify(itemRepository, never()).deleteAll(any());
        verify(lotRepository, never()).deleteAll(any());
        verify(movementRepository, never()).deleteAll(any());
    }

    @Test
    void rejectsDraftCancelledAndSecondReversalBeforeLedgerWrites() {
        for (GoodsReceiptStatus status : List.of(GoodsReceiptStatus.DRAFT, GoodsReceiptStatus.CANCELLED,
                GoodsReceiptStatus.REVERSED)) {
            resetRepositories();
            Fixture fixture = completedFixture("10.000");
            when(fixture.receipt().getStatus()).thenReturn(status);
            assertThatThrownBy(() -> service.reverse(fixture.receiptId()))
                    .isInstanceOf(InvalidGoodsReceiptStateException.class);
            verifyNoInteractions(movementRepository, financialLedgerService, auditService);
        }
    }

    @Test
    void rejectsPartiallyOrFullyConsumedLotWithoutAnySideEffect() {
        for (String remaining : List.of("9.000", "0.000")) {
            resetRepositories();
            Fixture fixture = completedFixture(remaining);
            when(movementRepository.existsByLotIdInAndMovementTypeNot(any(),
                    eq(InventoryMovementType.GOODS_RECEIPT))).thenReturn(true);
            assertReversalConflict(fixture);
        }
    }

    @Test
    void rejectsLedgerBalanceMismatchEvenWithoutRecordedNonReceiptType() {
        Fixture fixture = completedFixture("9.000");
        assertReversalConflict(fixture);
    }

    @Test
    void rejectsMultiLotReceiptWhenAnyLotWasConsumed() {
        Fixture fixture = completedFixture("10.000");
        GoodsReceiptItem secondItem = mock(GoodsReceiptItem.class); UUID secondItemId = UUID.randomUUID();
        Lot secondLot = lot(fixture, secondItem, secondItemId, "5.000");
        when(itemRepository.findAllByGoodsReceiptIdOrderById(fixture.receiptId()))
                .thenReturn(List.of(fixture.item(), secondItem));
        when(lotRepository.findAllByGoodsReceiptIdForReversal(fixture.receiptId()))
                .thenReturn(List.of(fixture.lot(), secondLot));
        when(movementRepository.existsByLotIdInAndMovementTypeNot(any(),
                eq(InventoryMovementType.GOODS_RECEIPT))).thenReturn(true);
        assertReversalConflict(fixture);
    }

    @Test
    void missingAndCrossTenantReceiptAreRejected() {
        UUID missing = UUID.randomUUID();
        assertThatThrownBy(() -> service.reverse(missing)).isInstanceOf(GoodsReceiptNotFoundException.class);
        Fixture fixture = completedFixture("10.000");
        when(currentUser.organizationId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(() -> service.reverse(fixture.receiptId())).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(movementRepository, financialLedgerService, auditService);
    }

    @Test
    void reversalLotLockUsesSameProductThenFifoOrderAsSaleAllocation() throws Exception {
        var method = LotRepository.class.getMethod("findAllByGoodsReceiptIdForReversal", UUID.class);
        assertThat(method.getAnnotation(Lock.class).value()).isEqualTo(LockModeType.PESSIMISTIC_WRITE);
        String query = method.getAnnotation(org.springframework.data.jpa.repository.Query.class).value();
        assertThat(query).contains("lot.product.id asc", "lot.receivedAt asc", "lot.id asc");
    }

    private void assertReversalConflict(Fixture fixture) {
        assertThatThrownBy(() -> service.reverse(fixture.receiptId()))
                .isInstanceOf(GoodsReceiptReversalConflictException.class);
        verify(movementRepository, never()).saveAllAndFlush(any());
        verifyNoInteractions(financialLedgerService, auditService);
        verify(fixture.lot(), never()).deactivate();
    }

    private Fixture completedFixture(String remaining) {
        UUID receiptId = UUID.randomUUID(); UUID organizationId = UUID.randomUUID(); UUID branchId = UUID.randomUUID();
        UUID producerId = UUID.randomUUID(); UUID itemId = UUID.randomUUID(); UUID lotId = UUID.randomUUID();
        UUID originalId = UUID.randomUUID(); LocalDate receiptDate = LocalDate.of(2026, 8, 28);
        GoodsReceipt receipt = mock(GoodsReceipt.class); Organization organization = mock(Organization.class);
        Company company = mock(Company.class); Branch branch = mock(Branch.class); Producer producer = mock(Producer.class);
        Product product = mock(Product.class); GoodsReceiptItem item = mock(GoodsReceiptItem.class); Lot lot = mock(Lot.class);
        InventoryMovement original = mock(InventoryMovement.class); LotRemainingProjection balance = mock(LotRemainingProjection.class);
        when(receiptRepository.findByIdForUpdate(receiptId)).thenReturn(Optional.of(receipt));
        when(receipt.getId()).thenReturn(receiptId); when(receipt.getStatus()).thenReturn(GoodsReceiptStatus.COMPLETED);
        when(receipt.getOrganization()).thenReturn(organization); when(receipt.getCompany()).thenReturn(company);
        when(receipt.getBranch()).thenReturn(branch); when(receipt.getProducer()).thenReturn(producer);
        when(receipt.getReceiptNumber()).thenReturn("MK-1"); when(receipt.getReceiptDate()).thenReturn(receiptDate);
        when(receipt.getPurchaseSubtotal()).thenReturn(new BigDecimal("200.00"));
        when(receipt.getChargeTotal()).thenReturn(new BigDecimal("-10.00"));
        when(receipt.getProducerPayableAmount()).thenReturn(new BigDecimal("190.00"));
        when(organization.getId()).thenReturn(organizationId); when(company.getId()).thenReturn(UUID.randomUUID());
        when(branch.getId()).thenReturn(branchId); when(producer.getId()).thenReturn(producerId);
        when(currentUser.organizationId()).thenReturn(organizationId); when(accessControl.branch(branchId)).thenReturn(true);
        when(item.getId()).thenReturn(itemId); when(item.getProduct()).thenReturn(product);
        when(item.getQuantity()).thenReturn(new BigDecimal("10.000")); when(item.getUnit()).thenReturn(UnitOfMeasure.KG);
        when(item.getUnitCost()).thenReturn(new BigDecimal("20.0000"));
        when(itemRepository.findAllByGoodsReceiptIdOrderById(receiptId)).thenReturn(List.of(item));
        when(lot.getId()).thenReturn(lotId); when(lot.isActive()).thenReturn(true);
        when(lot.getGoodsReceiptItem()).thenReturn(item);
        when(lot.getReceivedQuantity()).thenReturn(new BigDecimal("10.000")); when(lot.getUnit()).thenReturn(UnitOfMeasure.KG);
        when(lot.getOrganization()).thenReturn(organization); when(lot.getCompany()).thenReturn(company);
        when(lot.getBranch()).thenReturn(branch); when(lot.getProduct()).thenReturn(product);
        when(lotRepository.findAllByGoodsReceiptIdForReversal(receiptId)).thenReturn(List.of(lot));
        when(balance.getLotId()).thenReturn(lotId); when(balance.getRemainingQuantity()).thenReturn(new BigDecimal(remaining));
        when(movementRepository.summarizeRemainingByLotIds(List.of(lotId))).thenReturn(List.of(balance));
        when(original.getId()).thenReturn(originalId); when(original.getLot()).thenReturn(lot);
        when(original.getQuantity()).thenReturn(new BigDecimal("10.000")); when(original.getReferenceId()).thenReturn(itemId);
        when(movementRepository.findAllByMovementTypeAndReferenceTypeAndReferenceIdIn(
                InventoryMovementType.GOODS_RECEIPT, "GOODS_RECEIPT_ITEM", Set.of(itemId)))
                .thenReturn(List.of(original));
        when(chargeRepository.findAllByGoodsReceiptIdInOrderByCreatedAtAscIdAsc(any())).thenReturn(List.of());
        return new Fixture(receiptId, organizationId, branchId, producerId, itemId, originalId, receiptDate,
                receipt, organization, company, branch, producer, product, item, lot);
    }

    private Lot lot(Fixture fixture, GoodsReceiptItem item, UUID itemId, String quantity) {
        Lot lot = mock(Lot.class); when(item.getId()).thenReturn(itemId);
        when(lot.getId()).thenReturn(UUID.randomUUID()); when(lot.isActive()).thenReturn(true);
        when(lot.getGoodsReceiptItem()).thenReturn(item);
        when(lot.getReceivedQuantity()).thenReturn(new BigDecimal(quantity)); when(lot.getUnit()).thenReturn(UnitOfMeasure.KG);
        when(lot.getOrganization()).thenReturn(fixture.organization()); when(lot.getCompany()).thenReturn(fixture.company());
        when(lot.getBranch()).thenReturn(fixture.branch()); when(lot.getProduct()).thenReturn(fixture.product());
        return lot;
    }

    private void resetRepositories() {
        reset(receiptRepository, itemRepository, lotRepository, movementRepository, chargeRepository,
                financialLedgerService, auditService, currentUser, accessControl);
    }
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ArgumentCaptor<List<InventoryMovement>> inventoryCaptor() {
        return (ArgumentCaptor) ArgumentCaptor.forClass(List.class);
    }
    private record Fixture(UUID receiptId, UUID organizationId, UUID branchId, UUID producerId, UUID itemId,
            UUID originalMovementId, LocalDate receiptDate, GoodsReceipt receipt, Organization organization,
            Company company, Branch branch, Producer producer, Product product, GoodsReceiptItem item, Lot lot) {}
}
