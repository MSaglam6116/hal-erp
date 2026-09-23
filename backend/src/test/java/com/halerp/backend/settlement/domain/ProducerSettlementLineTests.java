package com.halerp.backend.settlement.domain;

import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleItem;
import com.halerp.backend.sale.domain.SaleItemLotAllocation;
import com.halerp.backend.user.domain.AppUser;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProducerSettlementLineTests {
    private final UUID organizationId = UUID.randomUUID();
    private final Organization organization = mock(Organization.class);
    private final Company company = mock(Company.class);
    private final Branch branch = mock(Branch.class);
    private final Producer producer = mock(Producer.class);
    private final AppUser actor = mock(AppUser.class);
    private final ProducerConsignmentSettlement settlement;

    {
        when(organization.getId()).thenReturn(organizationId);
        when(company.getOrganization()).thenReturn(organization);
        when(branch.getCompany()).thenReturn(company);
        when(producer.getOrganization()).thenReturn(organization);
        settlement = new ProducerConsignmentSettlement(organization, company, branch, producer, LocalDate.now(),
                new BigDecimal("10"), null, null, actor);
    }

    @Test void computesGrossProceedsAsQuantityTimesUnitPrice() {
        SaleItemLotAllocation allocation = allocation(new BigDecimal("6.000"), organizationId);

        ProducerSettlementLine line = new ProducerSettlementLine(settlement, allocation, new BigDecimal("100.0000"));

        assertThat(line.getGrossProceedsAmount()).isEqualByComparingTo("600.00");
        assertThat(line.isActive()).isTrue();
    }

    @Test void rejectsTenantMismatch() {
        SaleItemLotAllocation allocation = allocation(new BigDecimal("6.000"), UUID.randomUUID());
        assertThatThrownBy(() -> new ProducerSettlementLine(settlement, allocation, new BigDecimal("100.0000")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void rejectsANegativeUnitPrice() {
        SaleItemLotAllocation allocation = allocation(new BigDecimal("6.000"), organizationId);
        assertThatThrownBy(() -> new ProducerSettlementLine(settlement, allocation, new BigDecimal("-1")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void deactivateIsIdempotent() {
        SaleItemLotAllocation allocation = allocation(new BigDecimal("6.000"), organizationId);
        ProducerSettlementLine line = new ProducerSettlementLine(settlement, allocation, new BigDecimal("100.0000"));

        line.deactivate();
        line.deactivate();

        assertThat(line.isActive()).isFalse();
    }

    private SaleItemLotAllocation allocation(BigDecimal quantity, UUID saleOrganizationId) {
        Organization saleOrganization = mock(Organization.class);
        when(saleOrganization.getId()).thenReturn(saleOrganizationId);
        Sale sale = mock(Sale.class);
        when(sale.getOrganization()).thenReturn(saleOrganization);
        SaleItem saleItem = mock(SaleItem.class);
        when(saleItem.getSale()).thenReturn(sale);
        SaleItemLotAllocation allocation = mock(SaleItemLotAllocation.class);
        when(allocation.getSaleItem()).thenReturn(saleItem);
        when(allocation.getQuantity()).thenReturn(quantity);
        return allocation;
    }
}
