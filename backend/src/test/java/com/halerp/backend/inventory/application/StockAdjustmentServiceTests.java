package com.halerp.backend.inventory.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.inventory.api.dto.CreateStockAdjustmentRequest;
import com.halerp.backend.inventory.domain.*;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.*;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StockAdjustmentServiceTests {
    private final BranchRepository branchRepository = mock(BranchRepository.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final LotRepository lotRepository = mock(LotRepository.class);
    private final LotNumberRepository lotNumberRepository = mock(LotNumberRepository.class);
    private final InventoryMovementRepository movementRepository = mock(InventoryMovementRepository.class);
    private final StockAdjustmentRepository adjustmentRepository = mock(StockAdjustmentRepository.class);
    private final StockAdjustmentAllocationRepository allocationRepository = mock(StockAdjustmentAllocationRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final AccessControlService accessControl = mock(AccessControlService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final StockAdjustmentService service = new StockAdjustmentService(branchRepository, productRepository,
            lotRepository, lotNumberRepository, movementRepository, adjustmentRepository, allocationRepository,
            currentUser, accessControl, auditService, entityManager);
    private Fixture fixture;

    @BeforeEach
    void setUp() {
        fixture = fixture();
        when(branchRepository.findById(fixture.branchId)).thenReturn(Optional.of(fixture.branch));
        when(productRepository.findById(fixture.productId)).thenReturn(Optional.of(fixture.product));
        when(currentUser.organizationId()).thenReturn(fixture.organizationId);
        when(currentUser.userId()).thenReturn(fixture.userId);
        when(accessControl.branch(fixture.branchId)).thenReturn(true);
        when(entityManager.getReference(AppUser.class, fixture.userId)).thenReturn(fixture.actor);
        when(lotNumberRepository.nextValue()).thenReturn(12L);
        when(adjustmentRepository.saveAndFlush(any())).thenAnswer(invocation -> withId(invocation.getArgument(0)));
        when(lotRepository.saveAndFlush(any())).thenAnswer(invocation -> withId(invocation.getArgument(0)));
        when(allocationRepository.saveAndFlush(any())).thenAnswer(invocation -> withId(invocation.getArgument(0)));
        when(allocationRepository.saveAllAndFlush(any())).thenAnswer(invocation -> {
            List<StockAdjustmentAllocation> rows = invocation.getArgument(0);
            rows.forEach(StockAdjustmentServiceTests::withId); return rows;
        });
    }

    @Test
    void adjustmentInCreatesTruthfulLotPositiveMovementAndOneAudit() {
        var response = service.create(fixture.branchId, request(StockAdjustmentType.ADJUSTMENT_IN, "10.000"));

        ArgumentCaptor<Lot> lotCaptor = ArgumentCaptor.forClass(Lot.class);
        verify(lotRepository).saveAndFlush(lotCaptor.capture());
        assertThat(lotCaptor.getValue().getOriginType()).isEqualTo(LotOriginType.STOCK_ADJUSTMENT);
        assertThat(lotCaptor.getValue().getGoodsReceipt()).isNull();
        assertThat(lotCaptor.getValue().getStockAdjustment()).isNotNull();
        ArgumentCaptor<List<InventoryMovement>> movementCaptor = listCaptor();
        verify(movementRepository).saveAllAndFlush(movementCaptor.capture());
        assertThat(movementCaptor.getValue()).singleElement().satisfies(movement -> {
            assertThat(movement.getMovementType()).isEqualTo(InventoryMovementType.ADJUSTMENT_IN);
            assertThat(movement.getQuantity()).isEqualByComparingTo("10.000");
            assertThat(movement.getReferenceType()).isEqualTo("STOCK_ADJUSTMENT_ALLOCATION");
        });
        assertThat(response.allocations()).hasSize(1);
        assertThat(response.status()).isEqualTo(StockAdjustmentStatus.ACTIVE);
        verify(auditService).record(eq(fixture.organizationId), eq(fixture.branchId),
                eq(AuditEntityType.STOCK_ADJUSTMENT), any(), eq(AuditAction.CREATE), anyMap());
    }

    @Test
    void adjustmentOutConsumesMultipleLotsInDeterministicRepositoryOrder() {
        Lot first = lot("LOT-A"), second = lot("LOT-B");
        UUID firstId = first.getId(), secondId = second.getId();
        LotRemainingProjection firstRemaining = remaining(firstId, "4.000");
        LotRemainingProjection secondRemaining = remaining(secondId, "8.000");
        when(lotRepository.findActiveForAllocation(fixture.branchId, fixture.productId, UnitOfMeasure.KG))
                .thenReturn(List.of(first, second));
        when(movementRepository.summarizeRemainingByLotIds(any())).thenReturn(List.of(firstRemaining, secondRemaining));

        var response = service.create(fixture.branchId, request(StockAdjustmentType.ADJUSTMENT_OUT, "10.000"));

        assertThat(response.allocations()).extracting(row -> row.quantity().toPlainString())
                .containsExactly("4.000", "6.000");
        ArgumentCaptor<List<InventoryMovement>> movementCaptor = listCaptor();
        verify(movementRepository).saveAllAndFlush(movementCaptor.capture());
        assertThat(movementCaptor.getValue()).extracting(InventoryMovement::getQuantity)
                .containsExactly(new BigDecimal("-4.000"), new BigDecimal("-6.000"));
    }

    @Test
    void wasteUsesNegativeWasteMovement() {
        Lot lot = lot("LOT-A");
        UUID lotId = lot.getId();
        LotRemainingProjection remaining = remaining(lotId, "5.000");
        when(lotRepository.findActiveForAllocation(any(), any(), any())).thenReturn(List.of(lot));
        when(movementRepository.summarizeRemainingByLotIds(any())).thenReturn(List.of(remaining));

        service.create(fixture.branchId, request(StockAdjustmentType.WASTE, "2.000"));

        ArgumentCaptor<List<InventoryMovement>> captor = listCaptor(); verify(movementRepository).saveAllAndFlush(captor.capture());
        assertThat(captor.getValue()).singleElement().satisfies(movement -> {
            assertThat(movement.getMovementType()).isEqualTo(InventoryMovementType.WASTE);
            assertThat(movement.getQuantity()).isEqualByComparingTo("-2.000");
        });
    }

    @Test
    void insufficientStockRollsBackBeforeMovementsAndAudit() {
        Lot lot = lot("LOT-A");
        UUID lotId = lot.getId();
        LotRemainingProjection remaining = remaining(lotId, "3.000");
        when(lotRepository.findActiveForAllocation(any(), any(), any())).thenReturn(List.of(lot));
        when(movementRepository.summarizeRemainingByLotIds(any())).thenReturn(List.of(remaining));

        assertThatThrownBy(() -> service.create(fixture.branchId,
                request(StockAdjustmentType.ADJUSTMENT_OUT, "4.000")))
                .isInstanceOf(StockAdjustmentConflictException.class).hasMessageContaining("yeterli stok");
        verify(movementRepository, never()).saveAllAndFlush(any());
        verify(allocationRepository, never()).saveAllAndFlush(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void unitMismatchAndCrossTenantProductAreRejectedWithoutLedgerOrAudit() {
        assertThatThrownBy(() -> service.create(fixture.branchId,
                new CreateStockAdjustmentRequest(fixture.productId, StockAdjustmentType.ADJUSTMENT_IN,
                        BigDecimal.ONE, UnitOfMeasure.PIECE, "Sayım", null)))
                .isInstanceOf(StockAdjustmentConflictException.class);
        Organization other = mock(Organization.class); when(other.getId()).thenReturn(UUID.randomUUID());
        when(fixture.product.getOrganization()).thenReturn(other);
        assertThatThrownBy(() -> service.create(fixture.branchId, request(StockAdjustmentType.ADJUSTMENT_IN, "1.000")))
                .isInstanceOf(AccessDeniedException.class);
        verify(movementRepository, never()).saveAllAndFlush(any()); verifyNoInteractions(auditService);
    }

    private CreateStockAdjustmentRequest request(StockAdjustmentType type, String quantity) {
        return new CreateStockAdjustmentRequest(fixture.productId, type, new BigDecimal(quantity),
                UnitOfMeasure.KG, "Pilot stok sayım farkı", null);
    }
    private Lot lot(String number) {
        Lot lot = mock(Lot.class); UUID id = UUID.randomUUID(); when(lot.getId()).thenReturn(id);
        when(lot.getLotNumber()).thenReturn(number); return lot;
    }
    private static LotRemainingProjection remaining(UUID id, String quantity) {
        LotRemainingProjection row = mock(LotRemainingProjection.class); when(row.getLotId()).thenReturn(id);
        when(row.getRemainingQuantity()).thenReturn(new BigDecimal(quantity)); return row;
    }
    @SuppressWarnings("unchecked") private static ArgumentCaptor<List<InventoryMovement>> listCaptor() {
        return ArgumentCaptor.forClass((Class) List.class);
    }
    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID()); return entity;
    }
    private static Fixture fixture() {
        UUID organizationId = UUID.randomUUID(), branchId = UUID.randomUUID(), productId = UUID.randomUUID(), userId = UUID.randomUUID();
        Organization organization = mock(Organization.class); Company company = mock(Company.class);
        Branch branch = mock(Branch.class); Product product = mock(Product.class); AppUser actor = mock(AppUser.class);
        when(organization.getId()).thenReturn(organizationId); when(organization.isActive()).thenReturn(true);
        when(company.isActive()).thenReturn(true); when(company.getOrganization()).thenReturn(organization);
        when(branch.getId()).thenReturn(branchId); when(branch.getCode()).thenReturn("TRB"); when(branch.getName()).thenReturn("Trabzon");
        when(branch.getCompany()).thenReturn(company); when(branch.isActive()).thenReturn(true);
        when(product.getId()).thenReturn(productId); when(product.getCode()).thenReturn("DOMATES"); when(product.getName()).thenReturn("Domates");
        when(product.getOrganization()).thenReturn(organization); when(product.getDefaultUnit()).thenReturn(UnitOfMeasure.KG); when(product.isActive()).thenReturn(true);
        when(actor.getId()).thenReturn(userId); when(actor.getUsername()).thenReturn("ADMIN");
        return new Fixture(organizationId, branchId, productId, userId, organization, company, branch, product, actor);
    }
    private record Fixture(UUID organizationId, UUID branchId, UUID productId, UUID userId,
                           Organization organization, Company company, Branch branch, Product product, AppUser actor) {}
}
