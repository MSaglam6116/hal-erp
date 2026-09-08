package com.halerp.backend.financial.application;

import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.financial.domain.*;
import com.halerp.backend.financial.persistence.*;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FinancialStatementServiceTests {
    private final CustomerRepository customers = mock(CustomerRepository.class);
    private final ProducerRepository producers = mock(ProducerRepository.class);
    private final FinancialAccountRepository accounts = mock(FinancialAccountRepository.class);
    private final FinancialMovementRepository movements = mock(FinancialMovementRepository.class);
    private final FinancialQueryService service = new FinancialQueryService(customers, producers, accounts,
            movements, mock(OrganizationRepository.class),mock(com.halerp.backend.businessnumber.persistence.BusinessReferenceRepository.class));

    @Test
    void customerStatementUsesDatabaseAggregatesAndInclusivePeriodFilter() {
        UUID partyId = UUID.randomUUID(), organizationId = UUID.randomUUID(), accountId = UUID.randomUUID();
        LocalDate from = LocalDate.of(2026, 8, 1), to = LocalDate.of(2026, 8, 31);
        Customer customer = party(customerId -> customers.findById(customerId), partyId, organizationId);
        FinancialAccount account = account(accountId);
        when(customers.findById(partyId)).thenReturn(Optional.of(customer));
        when(accounts.findByOrganizationIdAndPartyTypeAndPartyId(organizationId, FinancialPartyType.CUSTOMER, partyId))
                .thenReturn(Optional.of(account));
        when(movements.calculateOpeningBalance(accountId, from)).thenReturn(new BigDecimal("125.00"));
        when(movements.calculateStatementMovementTotal(accountId, from, to, null))
                .thenReturn(new BigDecimal("75.00"));
        when(movements.findStatementMovements(eq(accountId), eq(from), eq(to),
                eq(FinancialMovementType.CUSTOMER_SALE), any(Pageable.class))).thenReturn(Page.empty());

        var result = service.customerStatement(partyId, from, to, FinancialMovementType.CUSTOMER_SALE, 0, 25);

        assertThat(result.openingBalance()).isEqualByComparingTo("125.00");
        assertThat(result.periodMovementTotal()).isEqualByComparingTo("75.00");
        assertThat(result.closingBalance()).isEqualByComparingTo("200.00");
        assertThat(result.from()).isEqualTo(from);
        assertThat(result.to()).isEqualTo(to);
    }

    @Test
    void producerWithoutAccountReturnsZeroStatementAndBoundedPage() {
        UUID partyId = UUID.randomUUID(), organizationId = UUID.randomUUID();
        Producer producer = mock(Producer.class); Organization organization = mock(Organization.class);
        when(producer.getOrganization()).thenReturn(organization); when(organization.getId()).thenReturn(organizationId);
        when(producers.findById(partyId)).thenReturn(Optional.of(producer));
        when(accounts.findByOrganizationIdAndPartyTypeAndPartyId(organizationId, FinancialPartyType.PRODUCER, partyId))
                .thenReturn(Optional.empty());

        var result = service.producerStatement(partyId, null, LocalDate.of(2026, 8, 31), null, -2, 500);

        assertThat(result.closingBalance()).isEqualByComparingTo("0.00");
        assertThat(result.movements().number()).isZero();
        assertThat(result.movements().size()).isEqualTo(100);
        verifyNoInteractions(movements);
    }

    @Test
    void rejectsInvertedPeriodBeforeLedgerQueries() {
        UUID partyId = UUID.randomUUID(), organizationId = UUID.randomUUID();
        Customer customer = mock(Customer.class); Organization organization = mock(Organization.class);
        when(customer.getOrganization()).thenReturn(organization); when(organization.getId()).thenReturn(organizationId);
        when(customers.findById(partyId)).thenReturn(Optional.of(customer));

        assertThatThrownBy(() -> service.customerStatement(partyId, LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 8, 31), null, 0, 25)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(movements);
    }

    private Customer party(java.util.function.Function<UUID, Optional<Customer>> ignored, UUID id, UUID organizationId) {
        Customer customer = mock(Customer.class); Organization organization = mock(Organization.class);
        when(customer.getOrganization()).thenReturn(organization); when(organization.getId()).thenReturn(organizationId);
        return customer;
    }

    private FinancialAccount account(UUID id) {
        FinancialAccount account = mock(FinancialAccount.class); when(account.getId()).thenReturn(id); return account;
    }
}
