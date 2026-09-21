package com.halerp.backend.inventory.application;

import com.halerp.backend.inventory.domain.InventoryMovementType;
import com.halerp.backend.inventory.domain.InventoryOperationBucket;
import com.halerp.backend.inventory.persistence.InventoryMovementRepository;
import com.halerp.backend.inventory.persistence.InventoryOperationSummaryProjection;
import com.halerp.backend.organization.persistence.BranchRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class InventoryOperationSummaryServiceTests {
    private final InventoryMovementRepository movements = mock(InventoryMovementRepository.class);
    private final BranchRepository branches = mock(BranchRepository.class);
    private final InventoryOperationSummaryService service = new InventoryOperationSummaryService(movements, branches);

    @Test
    void everyMovementTypeHasAnExplicitOperationalBucket() {
        assertThat(Arrays.stream(InventoryMovementType.values()).map(InventoryOperationBucket::from))
                .hasSize(InventoryMovementType.values().length);
        assertThat(InventoryOperationBucket.from(InventoryMovementType.GOODS_RECEIPT)).isEqualTo(InventoryOperationBucket.RECEIVED);
        assertThat(InventoryOperationBucket.from(InventoryMovementType.GOODS_RECEIPT_REVERSAL)).isEqualTo(InventoryOperationBucket.GOODS_RECEIPT_REVERSED);
        assertThat(InventoryOperationBucket.from(InventoryMovementType.CONSIGNMENT_RECEIPT)).isEqualTo(InventoryOperationBucket.CONSIGNMENT_RECEIVED);
        assertThat(InventoryOperationBucket.from(InventoryMovementType.CONSIGNMENT_RECEIPT_REVERSAL)).isEqualTo(InventoryOperationBucket.CONSIGNMENT_RECEIPT_REVERSED);
        assertThat(InventoryOperationBucket.from(InventoryMovementType.SALE)).isEqualTo(InventoryOperationBucket.SOLD);
        assertThat(InventoryOperationBucket.from(InventoryMovementType.SALE_RETURN)).isEqualTo(InventoryOperationBucket.SALE_RETURNED);
        assertThat(InventoryOperationBucket.from(InventoryMovementType.STOCK_TRANSFER_IN_REVERSAL)).isEqualTo(InventoryOperationBucket.TRANSFER_IN_REVERSED);
        assertThat(InventoryOperationBucket.from(InventoryMovementType.STOCK_TRANSFER_OUT_REVERSAL)).isEqualTo(InventoryOperationBucket.TRANSFER_OUT_REVERSED);
        assertThat(InventoryOperationBucket.from(InventoryMovementType.OPENING_INVENTORY)).isEqualTo(InventoryOperationBucket.OPENING_INVENTORY);
        assertThat(InventoryOperationBucket.from(InventoryMovementType.OPENING_INVENTORY_REVERSAL)).isEqualTo(InventoryOperationBucket.OPENING_INVENTORY_REVERSED);
    }

    @Test
    void usesIstanbulInclusiveBusinessDatesNormalizedSearchAndBoundedGroupedPage() {
        UUID branchId = UUID.randomUUID(); when(branches.existsById(branchId)).thenReturn(true);
        when(movements.operationSummary(any(), any(), any(), any(), any(), any())).thenReturn(Page.empty());

        service.summarize(branchId, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 31), null,
                " domates ", -1, 500);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> to = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(movements).operationSummary(eq(branchId), eq(new UUID(0L, 0L)), eq("DOMATES"), from.capture(), to.capture(), pageable.capture());
        assertThat(from.getValue()).isEqualTo(Instant.parse("2026-07-31T21:00:00Z"));
        assertThat(to.getValue()).isEqualTo(Instant.parse("2026-08-31T21:00:00Z"));
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(100);
    }

    @Test
    void mapsSqlAggregateWithoutLoadingMovementsOrChangingQuantities() {
        UUID branchId = UUID.randomUUID(), productId = UUID.randomUUID();
        when(branches.existsById(branchId)).thenReturn(true);
        InventoryOperationSummaryProjection row = mock(InventoryOperationSummaryProjection.class);
        when(row.getProductId()).thenReturn(productId); when(row.getProductCode()).thenReturn("DOMATES");
        when(row.getProductName()).thenReturn("Domates"); when(row.getUnit()).thenReturn("KG");
        when(row.getOpeningStock()).thenReturn(new BigDecimal("100.000"));
        when(row.getReceived()).thenReturn(new BigDecimal("50.000")); when(row.getSold()).thenReturn(new BigDecimal("30.000"));
        when(row.getPeriodNetMovement()).thenReturn(new BigDecimal("20.000"));
        when(row.getClosingStock()).thenReturn(new BigDecimal("120.000")); when(row.getCurrentStock()).thenReturn(new BigDecimal("140.000"));
        when(movements.operationSummary(any(), any(), any(), any(), any(), any())).thenReturn(new PageImpl<>(List.of(row)));

        var result = service.summarize(branchId, null, null, productId, null, 0, 25).getContent().getFirst();

        assertThat(result.openingStock()).isEqualByComparingTo("100.000");
        assertThat(result.received()).isEqualByComparingTo("50.000");
        assertThat(result.sold()).isEqualByComparingTo("30.000");
        assertThat(result.periodNetMovement()).isEqualByComparingTo("20.000");
        assertThat(result.closingStock()).isEqualByComparingTo("120.000");
        assertThat(result.currentStock()).isEqualByComparingTo("140.000");
        verify(movements, never()).findAll();
        verify(movements, never()).save(any());
    }

    @Test
    void rejectsInvalidRangeBeforeQuery() {
        assertThatThrownBy(() -> service.summarize(UUID.randomUUID(), LocalDate.of(2026, 8, 2),
                LocalDate.of(2026, 8, 1), null, null, 0, 25))
                .isInstanceOf(InvalidInventoryMovementFilterException.class);
        verifyNoInteractions(movements, branches);
    }
}
