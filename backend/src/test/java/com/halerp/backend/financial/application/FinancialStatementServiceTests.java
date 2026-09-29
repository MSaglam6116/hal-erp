package com.halerp.backend.financial.application;

import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.businessnumber.persistence.BusinessReferenceRepository;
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
    private final BusinessReferenceRepository references = mock(BusinessReferenceRepository.class);
    private final FinancialQueryService service = new FinancialQueryService(customers, producers, accounts,
            movements, mock(OrganizationRepository.class), references);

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

    @Test
    void cancellationEligibilityUsesPersistedReversalStateOutsideTheVisiblePage() {
        UUID partyId = UUID.randomUUID(), organizationId = UUID.randomUUID(), accountId = UUID.randomUUID();
        Customer customer = party(ignored -> Optional.empty(), partyId, organizationId);
        FinancialAccount account = account(accountId);
        FinancialMovement activeCollection = movement(FinancialMovementType.CUSTOMER_COLLECTION);
        FinancialMovement reversedCollection = movement(FinancialMovementType.CUSTOMER_COLLECTION);
        FinancialMovement reversedPayment = movement(FinancialMovementType.PRODUCER_PAYMENT);
        FinancialMovement unrelated = movement(FinancialMovementType.CUSTOMER_SALE);
        List<FinancialMovement> visibleRows = List.of(activeCollection, reversedCollection, reversedPayment, unrelated);
        UUID reversedCollectionId = reversedCollection.getId(), reversedPaymentId = reversedPayment.getId();
        when(customers.findById(partyId)).thenReturn(Optional.of(customer));
        when(accounts.findByOrganizationIdAndPartyTypeAndPartyId(organizationId, FinancialPartyType.CUSTOMER, partyId))
                .thenReturn(Optional.of(account));
        when(movements.calculateOpeningBalance(accountId, null)).thenReturn(BigDecimal.ZERO);
        when(movements.calculateStatementMovementTotal(accountId, null, null, null)).thenReturn(BigDecimal.ZERO);
        when(movements.findStatementMovements(eq(accountId), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(visibleRows));
        when(references.find(eq(organizationId), anyCollection())).thenReturn(Map.of());
        when(movements.findReversedMovementIds(anyCollection()))
                .thenReturn(List.of(reversedCollectionId, reversedPaymentId));

        var result = service.customerStatement(partyId, null, null, null, 0, 25);

        assertThat(result.movements().content()).extracting(row -> row.cancellable())
                .containsExactly(true, false, false, false);
        verify(movements).findReversedMovementIds(argThat(ids -> ids.containsAll(visibleRows.stream()
                .map(FinancialMovement::getId).toList())));
    }

    private Customer party(java.util.function.Function<UUID, Optional<Customer>> ignored, UUID id, UUID organizationId) {
        Customer customer = mock(Customer.class); Organization organization = mock(Organization.class);
        when(customer.getOrganization()).thenReturn(organization); when(organization.getId()).thenReturn(organizationId);
        return customer;
    }

    private FinancialAccount account(UUID id) {
        FinancialAccount account = mock(FinancialAccount.class); when(account.getId()).thenReturn(id); return account;
    }

    private FinancialMovement movement(FinancialMovementType type) {
        FinancialMovement movement = mock(FinancialMovement.class);
        when(movement.getId()).thenReturn(UUID.randomUUID());
        when(movement.getMovementType()).thenReturn(type);
        when(movement.getAmount()).thenReturn(BigDecimal.ONE);
        when(movement.getMovementDate()).thenReturn(LocalDate.of(2026, 9, 1));
        when(movement.getReferenceType()).thenReturn(type.name());
        when(movement.getReferenceId()).thenReturn(UUID.randomUUID());
        return movement;
    }
}
