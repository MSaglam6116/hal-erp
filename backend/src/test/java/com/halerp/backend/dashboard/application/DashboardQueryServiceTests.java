package com.halerp.backend.dashboard.application;

import com.halerp.backend.financial.persistence.*;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.receiving.domain.GoodsReceiptStatus;
import com.halerp.backend.receiving.persistence.GoodsReceiptRepository;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class DashboardQueryServiceTests {
    private final BranchRepository branchRepository = mock(BranchRepository.class);
    private final GoodsReceiptRepository receiptRepository = mock(GoodsReceiptRepository.class);
    private final SaleRepository saleRepository = mock(SaleRepository.class);
    private final InventoryMovementRepository inventoryRepository = mock(InventoryMovementRepository.class);
    private final FinancialMovementRepository financialRepository = mock(FinancialMovementRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final DashboardQueryService service = new DashboardQueryService(branchRepository, receiptRepository,
            saleRepository, inventoryRepository, financialRepository, currentUser);

    @Test
    void mapsAllAdministratorAggregates() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        allow(branchId, organizationId, UserRole.ORG_ADMIN);
        DashboardInventoryProjection inventoryRow = inventory(18, 15, 3);
        DashboardFinancialProjection customerRow = financial("9390", 4);
        DashboardFinancialProjection producerRow = financial("3100.00", 2);
        when(receiptRepository.countByBranchIdAndStatus(branchId, GoodsReceiptStatus.DRAFT)).thenReturn(2L);
        when(saleRepository.countByBranchIdAndStatus(branchId, SaleStatus.DRAFT)).thenReturn(3L);
        when(inventoryRepository.summarizeDashboardByBranch(branchId)).thenReturn(inventoryRow);
        when(financialRepository.summarizeCustomerDashboard(organizationId)).thenReturn(customerRow);
        when(financialRepository.summarizeProducerDashboard(organizationId)).thenReturn(producerRow);

        var response = service.getDashboard(branchId);

        assertThat(response.operations().draftGoodsReceiptCount()).isEqualTo(2);
        assertThat(response.operations().draftSaleCount()).isEqualTo(3);
        assertThat(response.inventory().rowCount()).isEqualTo(18);
        assertThat(response.inventory().positiveRowCount()).isEqualTo(15);
        assertThat(response.inventory().zeroRowCount()).isEqualTo(3);
        assertThat(response.financials().customerPositiveBalanceTotal()).isEqualByComparingTo("9390.00").hasScaleOf(2);
        assertThat(response.financials().customerPositiveBalanceCount()).isEqualTo(4);
        assertThat(response.financials().producerPositiveBalanceTotal()).isEqualByComparingTo("3100.00").hasScaleOf(2);
        assertThat(response.financials().producerPositiveBalanceCount()).isEqualTo(2);
        verify(financialRepository).summarizeCustomerDashboard(organizationId);
        verify(financialRepository).summarizeProducerDashboard(organizationId);
        verify(financialRepository, times(2)).summarizeEffectiveMovements(eq(organizationId), any(), any(), any());
    }

    @Test
    void salesRoleOnlyQueriesSalesAndInventory() {
        UUID organizationId = UUID.randomUUID(); UUID branchId = UUID.randomUUID();
        allow(branchId, organizationId, UserRole.SALES);
        DashboardInventoryProjection inventoryRow = inventory(1, 1, 0);
        when(inventoryRepository.summarizeDashboardByBranch(branchId)).thenReturn(inventoryRow);

        var response = service.getDashboard(branchId);

        assertThat(response.operations().draftGoodsReceiptCount()).isNull();
        assertThat(response.operations().draftSaleCount()).isEqualTo(0);
        assertThat(response.inventory()).isNotNull();
        assertThat(response.financials()).isNull();
        verifyNoInteractions(receiptRepository, financialRepository);
    }

    @Test
    void dailyCollectionsAndPaymentsIncludeTheirReversalsInTheSameAggregate() {
        UUID organizationId = UUID.randomUUID(), branchId = UUID.randomUUID();
        allow(branchId, organizationId, UserRole.ORG_ADMIN);
        var inventory = inventory(0,0,0);
        var zero = financial("0",0);
        when(inventoryRepository.summarizeDashboardByBranch(branchId)).thenReturn(inventory);
        when(financialRepository.summarizeCustomerDashboard(organizationId)).thenReturn(zero);
        when(financialRepository.summarizeProducerDashboard(organizationId)).thenReturn(zero);
        var today = java.time.LocalDate.now();
        var collections = java.util.List.of(com.halerp.backend.financial.domain.FinancialMovementType.CUSTOMER_COLLECTION,
                com.halerp.backend.financial.domain.FinancialMovementType.CUSTOMER_COLLECTION_REVERSAL);
        var payments = java.util.List.of(com.halerp.backend.financial.domain.FinancialMovementType.PRODUCER_PAYMENT,
                com.halerp.backend.financial.domain.FinancialMovementType.PRODUCER_PAYMENT_REVERSAL);
        when(financialRepository.summarizeEffectiveMovements(organizationId, collections, today, today))
                .thenReturn(new BigDecimal("-400"));
        when(financialRepository.summarizeEffectiveMovements(organizationId, payments, today, today))
                .thenReturn(new BigDecimal("-1000"));
        var result = service.getDashboard(branchId);
        assertThat(result.today().customerCollections()).isEqualByComparingTo("400");
        assertThat(result.today().producerPayments()).isEqualByComparingTo("1000");
        verify(financialRepository).summarizeEffectiveMovements(organizationId, collections, today, today);
        verify(financialRepository).summarizeEffectiveMovements(organizationId, payments, today, today);
        verify(financialRepository, never()).summarizeMovementType(any(), any(), any(), any());
    }

    @Test
    void receivingRoleOnlyQueriesReceiptsAndInventory() {
        UUID organizationId = UUID.randomUUID(); UUID branchId = UUID.randomUUID();
        allow(branchId, organizationId, UserRole.RECEIVING);
        DashboardInventoryProjection inventoryRow = inventory(0, 0, 0);
        when(inventoryRepository.summarizeDashboardByBranch(branchId)).thenReturn(inventoryRow);

        var response = service.getDashboard(branchId);

        assertThat(response.operations().draftGoodsReceiptCount()).isEqualTo(0);
        assertThat(response.operations().draftSaleCount()).isNull();
        assertThat(response.inventory()).isNotNull();
        assertThat(response.financials()).isNull();
        verifyNoInteractions(saleRepository, financialRepository);
    }

    @Test
    void cashierRoleDoesNotQueryOrganizationWideFinancials() {
        UUID organizationId = UUID.randomUUID(); UUID branchId = UUID.randomUUID();
        allow(branchId, organizationId, UserRole.CASHIER);

        var response = service.getDashboard(branchId);

        assertThat(response.operations().draftGoodsReceiptCount()).isNull();
        assertThat(response.operations().draftSaleCount()).isNull();
        assertThat(response.inventory()).isNull();
        assertThat(response.financials()).isNull();
        verifyNoInteractions(receiptRepository, saleRepository, inventoryRepository, financialRepository);
    }

    @Test
    void managerGetsOperationalDashboardWithoutOrganizationWideFinancialQueries() {
        UUID organizationId = UUID.randomUUID(); UUID branchId = UUID.randomUUID();
        allow(branchId, organizationId, UserRole.MANAGER);
        DashboardInventoryProjection inventoryRow = inventory(2, 1, 1);
        when(inventoryRepository.summarizeDashboardByBranch(branchId)).thenReturn(inventoryRow);

        var response = service.getDashboard(branchId);

        assertThat(response.operations().draftGoodsReceiptCount()).isZero();
        assertThat(response.operations().draftSaleCount()).isZero();
        assertThat(response.inventory()).isNotNull();
        assertThat(response.financials()).isNull();
        assertThat(response.today().customerCollections()).isNull();
        assertThat(response.today().producerPayments()).isNull();
        verifyNoInteractions(financialRepository);
    }

    @Test
    void rejectsCrossOrganizationBranchBeforeDashboardQueries() {
        UUID branchId = UUID.randomUUID();
        Branch otherBranch = branch(branchId, UUID.randomUUID());
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(otherBranch));
        when(currentUser.organizationId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.getDashboard(branchId)).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(receiptRepository, saleRepository, inventoryRepository, financialRepository);
    }

    private void allow(UUID branchId, UUID organizationId, UserRole role) {
        Branch allowedBranch = branch(branchId, organizationId);
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(allowedBranch));
        when(currentUser.organizationId()).thenReturn(organizationId);
        when(currentUser.hasRole(any())).thenAnswer(invocation -> invocation.getArgument(0) == role);
    }

    private static Branch branch(UUID branchId, UUID organizationId) {
        Organization organization = mock(Organization.class); Company company = mock(Company.class); Branch branch = mock(Branch.class);
        when(organization.getId()).thenReturn(organizationId); when(company.getOrganization()).thenReturn(organization);
        when(branch.getId()).thenReturn(branchId); when(branch.getCode()).thenReturn("TRB"); when(branch.getName()).thenReturn("Trabzon Hal Şubesi"); when(branch.getCompany()).thenReturn(company);
        return branch;
    }

    private static DashboardInventoryProjection inventory(long rows, long positive, long zero) {
        DashboardInventoryProjection projection = mock(DashboardInventoryProjection.class);
        when(projection.getRowCount()).thenReturn(rows); when(projection.getPositiveRowCount()).thenReturn(positive); when(projection.getZeroRowCount()).thenReturn(zero);
        return projection;
    }

    private static DashboardFinancialProjection financial(String total, long count) {
        DashboardFinancialProjection projection = mock(DashboardFinancialProjection.class);
        when(projection.getPositiveBalanceTotal()).thenReturn(new BigDecimal(total)); when(projection.getPositiveBalanceCount()).thenReturn(count);
        return projection;
    }
}
