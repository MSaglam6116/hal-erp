package com.halerp.backend.inventory.application;

import com.halerp.backend.inventory.domain.*;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.receiving.domain.GoodsReceipt;
import com.halerp.backend.sale.domain.*;
import com.halerp.backend.sale.persistence.SaleItemLotAllocationRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class InventoryMovementQueryServiceTests {
    private final InventoryMovementRepository movementRepository = mock(InventoryMovementRepository.class);
    private final BranchRepository branchRepository = mock(BranchRepository.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final LotRepository lotRepository = mock(LotRepository.class);
    private final SaleItemLotAllocationRepository allocationRepository = mock(SaleItemLotAllocationRepository.class);
    private final StockAdjustmentAllocationRepository adjustmentAllocationRepository = mock(StockAdjustmentAllocationRepository.class);
    private final StockTransferAllocationRepository transferAllocationRepository = mock(StockTransferAllocationRepository.class);
    private final InventoryMovementQueryService service = new InventoryMovementQueryService(movementRepository,
            branchRepository, productRepository, lotRepository, allocationRepository, adjustmentAllocationRepository,
            transferAllocationRepository);

    @Test
    void branchHistoryUsesDatabaseFiltersStableOrderingAndBoundedPagination() {
        Fixture fixture = fixture();
        when(movementRepository.searchHistory(eq(fixture.branchId()), eq(fixture.productId()),
                eq(fixture.lotId()), eq(InventoryMovementType.SALE_RETURN), eq("SALE_MOVEMENT_REVERSAL"),
                eq(fixture.from()), eq(fixture.to()),eq(""), any())).thenReturn(Page.empty());

        service.branchHistory(fixture.branchId(), fixture.from(), fixture.to(), fixture.productId(), fixture.lotId(),
                InventoryMovementType.SALE_RETURN, " sale_movement_reversal ","", -2, 500);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(movementRepository).searchHistory(any(), any(), any(), any(), any(), any(), any(),eq(""), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(100);
        assertThat(pageable.getValue().getSort().toString())
                .isEqualTo("occurredAt: DESC,createdAt: DESC,id: DESC");
    }

    @Test
    void productHistoryValidatesBranchOrganizationAndLotScope() {
        Fixture fixture = fixture();
        when(movementRepository.searchHistory(any(), any(), any(), any(), any(), any(), any(),eq(""), any()))
                .thenReturn(Page.empty());
        service.productHistory(fixture.productId(), fixture.branchId(), null, null,
                fixture.lotId(), InventoryMovementType.GOODS_RECEIPT, 0, 25);
        verify(movementRepository).searchHistory(fixture.branchId(), fixture.productId(), fixture.lotId(),
                InventoryMovementType.GOODS_RECEIPT, null, null, null,"", PageRequest.of(0, 25,
                        Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));

        Organization other = mock(Organization.class); when(other.getId()).thenReturn(UUID.randomUUID());
        when(fixture.product().getOrganization()).thenReturn(other);
        assertThatThrownBy(() -> service.productHistory(fixture.productId(), fixture.branchId(), null, null,
                null, null, 0, 25)).isInstanceOf(InventoryTenantBoundaryException.class);
    }

    @Test
    void lotHistoryIncludesInactiveZeroBalanceLotAndUsesItsBranch() {
        Fixture fixture = fixture();
        when(fixture.lot().isActive()).thenReturn(false);
        InventoryMovement movement = movement(fixture, InventoryMovementType.GOODS_RECEIPT_REVERSAL,
                new BigDecimal("-10.000"), "INVENTORY_MOVEMENT", UUID.randomUUID());
        when(movementRepository.searchHistory(any(), any(), any(), any(), any(), any(), any(),eq(""), any()))
                .thenReturn(new PageImpl<>(List.of(movement)));

        var result = service.lotHistory(fixture.lotId(), null, null, null, 0, 25);

        assertThat(result.getContent()).singleElement().satisfies(row -> {
            assertThat(row.movementType()).isEqualTo(InventoryMovementType.GOODS_RECEIPT_REVERSAL);
            assertThat(row.quantity()).isEqualByComparingTo("-10.000");
            assertThat(row.sourceType()).isEqualTo("GOODS_RECEIPT");
            assertThat(row.sourceId()).isEqualTo(fixture.receiptId());
        });
        verify(movementRepository).searchHistory(eq(fixture.branchId()), eq(fixture.productId()),
                eq(fixture.lotId()), isNull(), isNull(), isNull(), isNull(),eq(""), any());
    }

    @Test
    void resolvesSaleAndSaleReturnSourcesWithTwoBoundedBatchQueries() {
        Fixture fixture = fixture(); UUID allocationId = UUID.randomUUID(); UUID originalId = UUID.randomUUID();
        InventoryMovement saleMovement = movement(fixture, InventoryMovementType.SALE,
                new BigDecimal("-2.000"), "SALE_ITEM_ALLOCATION", allocationId);
        InventoryMovement returnMovement = movement(fixture, InventoryMovementType.SALE_RETURN,
                new BigDecimal("2.000"), "SALE_MOVEMENT_REVERSAL", originalId);
        InventoryMovement original = mock(InventoryMovement.class);
        when(original.getId()).thenReturn(originalId); when(original.getMovementType()).thenReturn(InventoryMovementType.SALE);
        when(original.getReferenceType()).thenReturn("SALE_ITEM_ALLOCATION"); when(original.getReferenceId()).thenReturn(allocationId);
        when(movementRepository.searchHistory(any(), any(), any(), any(), any(), any(), any(),eq(""), any()))
                .thenReturn(new PageImpl<>(List.of(saleMovement, returnMovement)));
        when(movementRepository.findAllByIdIn(Set.of(originalId))).thenReturn(List.of(original));
        Sale sale = mock(Sale.class); SaleItem item = mock(SaleItem.class); SaleItemLotAllocation allocation = mock(SaleItemLotAllocation.class);
        UUID saleId = UUID.randomUUID(); when(sale.getId()).thenReturn(saleId); when(sale.getSaleNumber()).thenReturn("SAT-1");
        when(item.getSale()).thenReturn(sale); when(allocation.getId()).thenReturn(allocationId); when(allocation.getSaleItem()).thenReturn(item);
        when(allocationRepository.findAllByIdIn(Set.of(allocationId))).thenReturn(List.of(allocation));

        var result = service.lotHistory(fixture.lotId(), null, null, null, 0, 25);

        assertThat(result.getContent()).allSatisfy(row -> {
            assertThat(row.sourceType()).isEqualTo("SALE"); assertThat(row.sourceId()).isEqualTo(saleId);
            assertThat(row.sourceNumber()).isEqualTo("SAT-1");
        });
        verify(movementRepository, times(1)).findAllByIdIn(any());
        verify(allocationRepository, times(1)).findAllByIdIn(any());
    }

    @Test
    void resolvesManualAdjustmentSourceWithOneBoundedBatchQuery() {
        Fixture fixture = fixture(); UUID allocationId = UUID.randomUUID(); UUID adjustmentId = UUID.randomUUID();
        InventoryMovement movement = movement(fixture, InventoryMovementType.ADJUSTMENT_OUT,
                new BigDecimal("-2.000"), "STOCK_ADJUSTMENT_ALLOCATION", allocationId);
        when(movementRepository.searchHistory(any(), any(), any(), any(), any(), any(), any(),eq(""), any()))
                .thenReturn(new PageImpl<>(List.of(movement)));
        StockAdjustment adjustment = mock(StockAdjustment.class);
        when(adjustment.getId()).thenReturn(adjustmentId); when(adjustment.getBusinessNumber()).thenReturn("SDZ-000001");
        StockAdjustmentAllocation allocation = mock(StockAdjustmentAllocation.class);
        when(allocation.getId()).thenReturn(allocationId); when(allocation.getAdjustment()).thenReturn(adjustment);
        when(adjustmentAllocationRepository.findAllByIdIn(Set.of(allocationId))).thenReturn(List.of(allocation));

        var row = service.lotHistory(fixture.lotId(), null, null, null, 0, 25).getContent().getFirst();

        assertThat(row.sourceType()).isEqualTo("STOCK_ADJUSTMENT");
        assertThat(row.sourceId()).isEqualTo(adjustmentId);
        assertThat(row.sourceNumber()).isEqualTo("SDZ-000001");
        verify(adjustmentAllocationRepository).findAllByIdIn(Set.of(allocationId));
    }

    @Test
    void invalidDateRangeIsRejectedBeforeMovementQuery() {
        Fixture fixture = fixture();
        assertThatThrownBy(() -> service.branchHistory(fixture.branchId(), fixture.to(), fixture.from(),
                null, null, null, null,"", 0, 25))
                .isInstanceOf(InvalidInventoryMovementFilterException.class);
        verify(movementRepository, never()).searchHistory(any(), any(), any(), any(), any(), any(), any(),eq(""), any());
    }

    private Fixture fixture() {
        UUID organizationId = UUID.randomUUID(), branchId = UUID.randomUUID(), productId = UUID.randomUUID();
        UUID lotId = UUID.randomUUID(), receiptId = UUID.randomUUID();
        Organization organization = mock(Organization.class); Company company = mock(Company.class);
        Branch branch = mock(Branch.class); Product product = mock(Product.class); Lot lot = mock(Lot.class);
        GoodsReceipt receipt = mock(GoodsReceipt.class);
        when(organization.getId()).thenReturn(organizationId); when(company.getOrganization()).thenReturn(organization);
        when(branch.getId()).thenReturn(branchId); when(branch.getCode()).thenReturn("TRB"); when(branch.getName()).thenReturn("Trabzon"); when(branch.getCompany()).thenReturn(company);
        when(product.getId()).thenReturn(productId); when(product.getCode()).thenReturn("DOMATES"); when(product.getName()).thenReturn("Domates"); when(product.getOrganization()).thenReturn(organization);
        when(lot.getId()).thenReturn(lotId); when(lot.getLotNumber()).thenReturn("LOT-1"); when(lot.getBranch()).thenReturn(branch); when(lot.getProduct()).thenReturn(product); when(lot.getGoodsReceipt()).thenReturn(receipt);
        when(receipt.getId()).thenReturn(receiptId); when(receipt.getReceiptNumber()).thenReturn("MK-1");
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(branch)); when(productRepository.findById(productId)).thenReturn(Optional.of(product)); when(lotRepository.findById(lotId)).thenReturn(Optional.of(lot));
        return new Fixture(branchId, productId, lotId, receiptId, branch, product, lot,
                Instant.parse("2026-08-01T00:00:00Z"), Instant.parse("2026-08-31T23:59:59Z"));
    }

    private static InventoryMovement movement(Fixture fixture, InventoryMovementType type, BigDecimal quantity,
                                                String referenceType, UUID referenceId) {
        InventoryMovement movement = mock(InventoryMovement.class); when(movement.getId()).thenReturn(UUID.randomUUID());
        when(movement.getBranch()).thenReturn(fixture.branch()); when(movement.getProduct()).thenReturn(fixture.product()); when(movement.getLot()).thenReturn(fixture.lot());
        when(movement.getMovementType()).thenReturn(type); when(movement.getQuantity()).thenReturn(quantity); when(movement.getUnit()).thenReturn(UnitOfMeasure.KG);
        when(movement.getReferenceType()).thenReturn(referenceType); when(movement.getReferenceId()).thenReturn(referenceId);
        when(movement.getOccurredAt()).thenReturn(Instant.parse("2026-08-10T10:00:00Z")); when(movement.getCreatedAt()).thenReturn(Instant.parse("2026-08-10T10:00:01Z"));
        return movement;
    }

    private record Fixture(UUID branchId, UUID productId, UUID lotId, UUID receiptId, Branch branch,
                           Product product, Lot lot, Instant from, Instant to) {}
}
