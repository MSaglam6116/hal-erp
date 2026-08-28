package com.halerp.backend.inventory.application;

import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.inventory.domain.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class InventoryQueryServiceTests {
    private final BranchRepository branchRepository = mock(BranchRepository.class);
    private final LotRepository lotRepository = mock(LotRepository.class);
    private final InventoryMovementRepository movementRepository = mock(InventoryMovementRepository.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final InventoryQueryService service = new InventoryQueryService(
            branchRepository, lotRepository, movementRepository, productRepository);

    @Test
    void returnsLedgerAggregatedPositiveLots() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Branch branch = branch(organizationId);
        Product product = product(organizationId);
        ProductLotInventoryProjection row = projection(branchId, productId);
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(branch));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(movementRepository.summarizePositiveLots(branchId, productId, UnitOfMeasure.KG))
                .thenReturn(List.of(row));

        var result = service.getProductLots(branchId, productId, UnitOfMeasure.KG);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().lotId()).isEqualTo(row.getLotId());
        assertThat(result.getFirst().remainingQuantity()).isEqualByComparingTo("7.500");
    }

    @Test
    void rejectsProductFromAnotherOrganizationBeforeLedgerQuery() {
        UUID branchId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Branch branch = branch(UUID.randomUUID());
        Product product = product(UUID.randomUUID());
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(branch));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> service.getProductLots(branchId, productId, null))
                .isInstanceOf(InventoryTenantBoundaryException.class);
        verifyNoInteractions(movementRepository);
    }

    @Test
    void adjustmentOriginLotDetailDoesNotRequireGoodsReceiptOrProducer() {
        UUID lotId = UUID.randomUUID();
        Lot lot = mock(Lot.class); Organization organization = mock(Organization.class);
        Company company = mock(Company.class); Branch branch = mock(Branch.class); Product product = mock(Product.class);
        StockAdjustment adjustment = mock(StockAdjustment.class); LotInventoryProjection totals = mock(LotInventoryProjection.class);
        when(lot.getId()).thenReturn(lotId); when(lot.getLotNumber()).thenReturn("ADJ-2026-TRB-000012");
        when(lot.getOrganization()).thenReturn(organization); when(lot.getCompany()).thenReturn(company);
        when(lot.getBranch()).thenReturn(branch); when(lot.getProduct()).thenReturn(product);
        when(lot.getOriginType()).thenReturn(LotOriginType.STOCK_ADJUSTMENT); when(lot.getStockAdjustment()).thenReturn(adjustment);
        when(lot.getUnit()).thenReturn(UnitOfMeasure.KG); when(adjustment.getId()).thenReturn(UUID.randomUUID());
        when(organization.getId()).thenReturn(UUID.randomUUID()); when(company.getId()).thenReturn(UUID.randomUUID());
        when(branch.getId()).thenReturn(UUID.randomUUID()); when(product.getId()).thenReturn(UUID.randomUUID());
        when(totals.getTotalReceived()).thenReturn(new BigDecimal("10.000")); when(totals.getTotalOutgoing()).thenReturn(BigDecimal.ZERO);
        when(totals.getRemainingQuantity()).thenReturn(new BigDecimal("10.000"));
        when(lotRepository.findById(lotId)).thenReturn(Optional.of(lot)); when(movementRepository.summarizeByLot(lotId)).thenReturn(totals);

        var response = service.getLotInventory(lotId);

        assertThat(response.originType()).isEqualTo(LotOriginType.STOCK_ADJUSTMENT);
        assertThat(response.goodsReceiptId()).isNull(); assertThat(response.producerId()).isNull();
        assertThat(response.stockAdjustmentId()).isEqualTo(adjustment.getId());
    }

    private static Branch branch(UUID organizationId) {
        Organization organization = mock(Organization.class);
        Company company = mock(Company.class);
        Branch branch = mock(Branch.class);
        when(organization.getId()).thenReturn(organizationId);
        when(company.getOrganization()).thenReturn(organization);
        when(branch.getCompany()).thenReturn(company);
        return branch;
    }

    private static Product product(UUID organizationId) {
        Organization organization = mock(Organization.class);
        Product product = mock(Product.class);
        when(organization.getId()).thenReturn(organizationId);
        when(product.getOrganization()).thenReturn(organization);
        return product;
    }

    private static ProductLotInventoryProjection projection(UUID branchId, UUID productId) {
        ProductLotInventoryProjection row = mock(ProductLotInventoryProjection.class);
        when(row.getLotId()).thenReturn(UUID.randomUUID());
        when(row.getLotNumber()).thenReturn("LOT-001");
        when(row.getProductId()).thenReturn(productId);
        when(row.getBranchId()).thenReturn(branchId);
        when(row.getGoodsReceiptId()).thenReturn(UUID.randomUUID());
        when(row.getGoodsReceiptItemId()).thenReturn(UUID.randomUUID());
        when(row.getUnit()).thenReturn(UnitOfMeasure.KG);
        when(row.getReceivedAt()).thenReturn(Instant.parse("2026-08-01T09:00:00Z"));
        when(row.getActive()).thenReturn(true);
        when(row.getTotalReceived()).thenReturn(new BigDecimal("10.000"));
        when(row.getTotalOutgoing()).thenReturn(new BigDecimal("2.500"));
        when(row.getRemainingQuantity()).thenReturn(new BigDecimal("7.500"));
        return row;
    }
}
