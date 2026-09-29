package com.halerp.backend.inventory.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.inventory.domain.*;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.receiving.domain.*;
import com.halerp.backend.consignment.domain.ConsignmentReceipt;
import com.halerp.backend.consignment.domain.ConsignmentReceiptStatus;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.*;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StockAdjustmentReversalServiceTests {
    private final BranchRepository branchRepository = mock(BranchRepository.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final LotRepository lotRepository = mock(LotRepository.class);
    private final InventoryMovementRepository movementRepository = mock(InventoryMovementRepository.class);
    private final StockAdjustmentRepository adjustmentRepository = mock(StockAdjustmentRepository.class);
    private final StockAdjustmentAllocationRepository allocationRepository = mock(StockAdjustmentAllocationRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final AccessControlService accessControl = mock(AccessControlService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final StockAdjustmentService service = new StockAdjustmentService(branchRepository, productRepository,
            lotRepository, movementRepository, adjustmentRepository, allocationRepository,
            currentUser, accessControl, auditService, entityManager);
    private Organization organization; private Company company; private Branch branch;
    private Product product; private AppUser actor; private UUID organizationId; private UUID branchId;

    @BeforeEach
    void setUp() {
        organizationId = UUID.randomUUID(); branchId = UUID.randomUUID();
        organization = mock(Organization.class); company = mock(Company.class); branch = mock(Branch.class);
        product = mock(Product.class); actor = mock(AppUser.class);
        when(organization.getId()).thenReturn(organizationId); when(company.getOrganization()).thenReturn(organization);
        when(branch.getId()).thenReturn(branchId); when(branch.getCode()).thenReturn("TRB");
        when(branch.getName()).thenReturn("Trabzon"); when(branch.getCompany()).thenReturn(company);
        when(product.getId()).thenReturn(UUID.randomUUID()); when(product.getCode()).thenReturn("DOMATES");
        when(product.getName()).thenReturn("Domates"); when(actor.getId()).thenReturn(UUID.randomUUID());
        when(actor.getUsername()).thenReturn("ADMIN"); when(currentUser.organizationId()).thenReturn(organizationId);
        when(accessControl.branch(branchId)).thenReturn(true);
        when(adjustmentRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void untouchedIncomingReversesToZeroAndDeactivatesHistoricalLot() {
        StockAdjustment adjustment = adjustment(StockAdjustmentType.ADJUSTMENT_IN, "10.000");
        Lot lot = new Lot(adjustment, "ADJ-LOT", Instant.parse("2026-08-01T10:00:00Z")); withId(lot);
        StockAdjustmentAllocation allocation = allocation(adjustment, lot, "10.000");
        arrange(adjustment, List.of(allocation), List.of(lot), List.of(original(allocation,
                InventoryMovementType.ADJUSTMENT_IN, "10.000")));
        when(movementRepository.countByLotIdIn(Set.of(lot.getId()))).thenReturn(1L);
        LotRemainingProjection remaining = remaining(lot.getId(), "10.000");
        when(movementRepository.summarizeRemainingByLotIds(Set.of(lot.getId())))
                .thenReturn(List.of(remaining));

        var response = service.reverse(adjustment.getId());

        assertThat(response.status()).isEqualTo(StockAdjustmentStatus.REVERSED);
        assertThat(lot.isActive()).isFalse();
        InventoryMovement reversal = capturedMovements().getFirst();
        assertThat(reversal.getMovementType()).isEqualTo(InventoryMovementType.ADJUSTMENT_IN_REVERSAL);
        assertThat(reversal.getQuantity()).isEqualByComparingTo("-10.000");
        assertThat(reversal.getReferenceId()).isEqualTo(allocation.getId());
        verify(auditService).record(eq(organizationId), eq(branchId), eq(AuditEntityType.STOCK_ADJUSTMENT),
                eq(adjustment.getId()), eq(AuditAction.REVERSE), anyMap());
    }

    @Test
    void incomingWithAnyDownstreamHistoryIsRejectedWithoutWrites() {
        StockAdjustment adjustment = adjustment(StockAdjustmentType.ADJUSTMENT_IN, "10.000");
        Lot lot = new Lot(adjustment, "ADJ-LOT", Instant.now()); withId(lot);
        StockAdjustmentAllocation allocation = allocation(adjustment, lot, "10.000");
        arrange(adjustment, List.of(allocation), List.of(lot), List.of(original(allocation,
                InventoryMovementType.ADJUSTMENT_IN, "10.000")));
        when(movementRepository.countByLotIdIn(any())).thenReturn(2L);

        assertThatThrownBy(() -> service.reverse(adjustment.getId()))
                .isInstanceOf(StockAdjustmentConflictException.class).hasMessageContaining("daha sonra çıkış");
        assertThat(adjustment.getStatus()).isEqualTo(StockAdjustmentStatus.ACTIVE);
        verify(movementRepository, never()).saveAllAndFlush(any()); verifyNoInteractions(auditService);
    }

    @Test
    void fullyConsumedIncomingIsRejectedByAuthoritativeBalance() {
        StockAdjustment adjustment = adjustment(StockAdjustmentType.ADJUSTMENT_IN, "10.000");
        Lot lot = new Lot(adjustment, "ADJ-LOT", Instant.now()); withId(lot);
        StockAdjustmentAllocation allocation = allocation(adjustment, lot, "10.000");
        arrange(adjustment, List.of(allocation), List.of(lot), List.of(original(allocation,
                InventoryMovementType.ADJUSTMENT_IN, "10.000")));
        when(movementRepository.countByLotIdIn(any())).thenReturn(1L);
        LotRemainingProjection zero = remaining(lot.getId(), "0.000");
        when(movementRepository.summarizeRemainingByLotIds(any())).thenReturn(List.of(zero));

        assertThatThrownBy(() -> service.reverse(adjustment.getId()))
                .isInstanceOf(StockAdjustmentConflictException.class).hasMessageContaining("daha sonra çıkış");
        verify(movementRepository, never()).saveAllAndFlush(any()); verifyNoInteractions(auditService);
    }

    @Test
    void consumedThenRestoredIncomingStillRejectsBecauseDownstreamHistoryRemains() {
        StockAdjustment adjustment = adjustment(StockAdjustmentType.ADJUSTMENT_IN, "10.000");
        Lot lot = new Lot(adjustment, "ADJ-LOT", Instant.now()); withId(lot);
        StockAdjustmentAllocation allocation = allocation(adjustment, lot, "10.000");
        arrange(adjustment, List.of(allocation), List.of(lot), List.of(original(allocation,
                InventoryMovementType.ADJUSTMENT_IN, "10.000")));
        when(movementRepository.countByLotIdIn(any())).thenReturn(3L);

        assertThatThrownBy(() -> service.reverse(adjustment.getId()))
                .isInstanceOf(StockAdjustmentConflictException.class).hasMessageContaining("daha sonra çıkış");
        verify(movementRepository, never()).saveAllAndFlush(any()); verifyNoInteractions(auditService);
    }

    @Test
    void outgoingRestoresExactOriginalLotsWithoutRerunningFifo() {
        StockAdjustment adjustment = adjustment(StockAdjustmentType.ADJUSTMENT_OUT, "7.000");
        Lot first = receiptLot("LOT-A"), second = receiptLot("LOT-B");
        StockAdjustmentAllocation a = allocation(adjustment, first, "4.000");
        StockAdjustmentAllocation b = allocation(adjustment, second, "3.000");
        arrange(adjustment, List.of(a, b), List.of(first, second), List.of(
                original(a, InventoryMovementType.ADJUSTMENT_OUT, "-4.000"),
                original(b, InventoryMovementType.ADJUSTMENT_OUT, "-3.000")));

        service.reverse(adjustment.getId());

        List<InventoryMovement> movements = capturedMovements();
        assertThat(movements).extracting(InventoryMovement::getLot).containsExactly(first, second);
        assertThat(movements).extracting(InventoryMovement::getQuantity)
                .containsExactly(new BigDecimal("4.000"), new BigDecimal("3.000"));
        assertThat(movements).allMatch(row -> row.getMovementType() == InventoryMovementType.ADJUSTMENT_OUT_REVERSAL);
        verify(lotRepository, never()).findActiveForAllocation(any(), any(), any());
    }

    @Test
    void wasteRestoresExactLotWithExplicitMovementType() {
        StockAdjustment adjustment = adjustment(StockAdjustmentType.WASTE, "3.000");
        Lot lot = receiptLot("LOT-A"); StockAdjustmentAllocation allocation = allocation(adjustment, lot, "3.000");
        arrange(adjustment, List.of(allocation), List.of(lot), List.of(
                original(allocation, InventoryMovementType.WASTE, "-3.000")));

        service.reverse(adjustment.getId());

        InventoryMovement reversal = capturedMovements().getFirst();
        assertThat(reversal.getMovementType()).isEqualTo(InventoryMovementType.WASTE_REVERSAL);
        assertThat(reversal.getQuantity()).isEqualByComparingTo("3.000");
    }

    @Test
    void outgoingAdjustmentRestoresCompletedConsignmentReceiptLotAtomically() {
        StockAdjustment adjustment = adjustment(StockAdjustmentType.ADJUSTMENT_OUT, "2.000");
        Lot lot = consignmentReceiptLot("CONS-A");
        StockAdjustmentAllocation allocation = allocation(adjustment, lot, "2.000");
        arrange(adjustment, List.of(allocation), List.of(lot), List.of(
                original(allocation, InventoryMovementType.ADJUSTMENT_OUT, "-2.000")));

        service.reverse(adjustment.getId());

        assertThat(capturedMovements().getFirst().getQuantity()).isEqualByComparingTo("2.000");
        assertThat(adjustment.getStatus()).isEqualTo(StockAdjustmentStatus.REVERSED);
        verify(auditService).record(eq(organizationId), eq(branchId), eq(AuditEntityType.STOCK_ADJUSTMENT),
                eq(adjustment.getId()), eq(AuditAction.REVERSE), anyMap());
    }

    @Test
    void reversedConsignmentSourceRejectsRestorationBeforeAnyWrite() {
        StockAdjustment adjustment = adjustment(StockAdjustmentType.ADJUSTMENT_OUT, "2.000");
        Lot lot = consignmentReceiptLot("CONS-A");
        when(lot.getConsignmentReceipt().getStatus()).thenReturn(ConsignmentReceiptStatus.REVERSED);
        StockAdjustmentAllocation allocation = allocation(adjustment, lot, "2.000");
        arrange(adjustment, List.of(allocation), List.of(lot), List.of(
                original(allocation, InventoryMovementType.ADJUSTMENT_OUT, "-2.000")));

        assertThatThrownBy(() -> service.reverse(adjustment.getId()))
                .isInstanceOf(StockAdjustmentConflictException.class);
        verify(movementRepository, never()).saveAllAndFlush(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void secondReversalIsRejectedBeforeLotsLedgerOrAudit() {
        StockAdjustment adjustment = adjustment(StockAdjustmentType.ADJUSTMENT_OUT, "1.000");
        adjustment.reverse(); when(adjustmentRepository.findByIdForUpdate(adjustment.getId())).thenReturn(Optional.of(adjustment));

        assertThatThrownBy(() -> service.reverse(adjustment.getId()))
                .isInstanceOf(StockAdjustmentConflictException.class).hasMessageContaining("daha önce");
        verifyNoInteractions(allocationRepository, lotRepository, movementRepository, auditService);
    }

    @Test
    void crossTenantAdjustmentIsRejectedAfterAdjustmentLock() {
        StockAdjustment adjustment = adjustment(StockAdjustmentType.ADJUSTMENT_OUT, "1.000");
        when(adjustmentRepository.findByIdForUpdate(adjustment.getId())).thenReturn(Optional.of(adjustment));
        when(currentUser.organizationId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(() -> service.reverse(adjustment.getId()))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        verifyNoInteractions(allocationRepository, lotRepository, movementRepository, auditService);
    }

    private StockAdjustment adjustment(StockAdjustmentType type, String quantity) {
        StockAdjustment adjustment = new StockAdjustment(organization, company, branch, product, type,
                new BigDecimal(quantity), UnitOfMeasure.KG, "Sayım", null, actor);
        return withId(adjustment);
    }
    private StockAdjustmentAllocation allocation(StockAdjustment adjustment, Lot lot, String quantity) {
        return withId(new StockAdjustmentAllocation(adjustment, lot, new BigDecimal(quantity)));
    }
    private Lot receiptLot(String number) {
        Lot lot = mock(Lot.class); GoodsReceipt receipt = mock(GoodsReceipt.class);
        when(lot.getId()).thenReturn(UUID.randomUUID()); when(lot.getLotNumber()).thenReturn(number);
        when(lot.getOrganization()).thenReturn(organization); when(lot.getCompany()).thenReturn(company);
        when(lot.getBranch()).thenReturn(branch); when(lot.getProduct()).thenReturn(product);
        when(lot.getUnit()).thenReturn(UnitOfMeasure.KG); when(lot.isActive()).thenReturn(true);
        when(lot.getOriginType()).thenReturn(LotOriginType.GOODS_RECEIPT); when(lot.getGoodsReceipt()).thenReturn(receipt);
        when(receipt.getStatus()).thenReturn(GoodsReceiptStatus.COMPLETED); return lot;
    }
    private Lot consignmentReceiptLot(String number) {
        Lot lot = mock(Lot.class); ConsignmentReceipt receipt = mock(ConsignmentReceipt.class);
        when(lot.getId()).thenReturn(UUID.randomUUID()); when(lot.getLotNumber()).thenReturn(number);
        when(lot.getOrganization()).thenReturn(organization); when(lot.getCompany()).thenReturn(company);
        when(lot.getBranch()).thenReturn(branch); when(lot.getProduct()).thenReturn(product);
        when(lot.getUnit()).thenReturn(UnitOfMeasure.KG); when(lot.isActive()).thenReturn(true);
        when(lot.getOriginType()).thenReturn(LotOriginType.CONSIGNMENT_RECEIPT);
        when(lot.getConsignmentReceipt()).thenReturn(receipt);
        when(receipt.getStatus()).thenReturn(ConsignmentReceiptStatus.COMPLETED);
        return lot;
    }
    private void arrange(StockAdjustment adjustment, List<StockAdjustmentAllocation> allocations,
                         List<Lot> lots, List<InventoryMovement> originals) {
        when(adjustmentRepository.findByIdForUpdate(adjustment.getId())).thenReturn(Optional.of(adjustment));
        when(allocationRepository.findAllByAdjustmentIdOrderByCreatedAtAscIdAsc(adjustment.getId())).thenReturn(allocations);
        when(lotRepository.findAllByIdForAdjustmentReversal(any())).thenReturn(lots);
        when(movementRepository.findAllByMovementTypeAndReferenceTypeAndReferenceIdIn(any(), any(), any()))
                .thenReturn(originals);
    }
    private InventoryMovement original(StockAdjustmentAllocation allocation, InventoryMovementType type,
                                       String quantity) {
        InventoryMovement movement = mock(InventoryMovement.class);
        when(movement.getReferenceId()).thenReturn(allocation.getId()); when(movement.getLot()).thenReturn(allocation.getLot());
        when(movement.getQuantity()).thenReturn(new BigDecimal(quantity)); when(movement.getMovementType()).thenReturn(type);
        return movement;
    }
    private static LotRemainingProjection remaining(UUID lotId, String quantity) {
        LotRemainingProjection row = mock(LotRemainingProjection.class); when(row.getLotId()).thenReturn(lotId);
        when(row.getRemainingQuantity()).thenReturn(new BigDecimal(quantity)); return row;
    }
    @SuppressWarnings("unchecked") private List<InventoryMovement> capturedMovements() {
        ArgumentCaptor<List<InventoryMovement>> captor = ArgumentCaptor.forClass((Class) List.class);
        verify(movementRepository).saveAllAndFlush(captor.capture()); return captor.getValue();
    }
    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID()); return entity;
    }
}
