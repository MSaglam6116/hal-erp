package com.halerp.backend.financial.application;

import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.financial.domain.FinancialPartyType;
import com.halerp.backend.financial.persistence.*;
import com.halerp.backend.organization.application.OrganizationNotFoundException;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.producer.persistence.ProducerRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class FinancialQueryServiceBulkBalanceTests {
    private final CustomerRepository customerRepository = mock(CustomerRepository.class);
    private final ProducerRepository producerRepository = mock(ProducerRepository.class);
    private final FinancialAccountRepository accountRepository = mock(FinancialAccountRepository.class);
    private final FinancialMovementRepository movementRepository = mock(FinancialMovementRepository.class);
    private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
    private final FinancialQueryService service = new FinancialQueryService(customerRepository, producerRepository,
            accountRepository, movementRepository, organizationRepository,mock(com.halerp.backend.businessnumber.persistence.BusinessReferenceRepository.class));

    @Test
    void mapsCustomerAggregateWithMoneyScale() {
        UUID organizationId = UUID.randomUUID();
        UUID partyId = UUID.randomUUID();
        PartyBalanceProjection row = projection(partyId, "9090");
        when(organizationRepository.existsById(organizationId)).thenReturn(true);
        when(movementRepository.summarizeCustomerBalances(organizationId))
                .thenReturn(List.of(row));

        var response = service.customerBalances(organizationId).getFirst();

        assertThat(response.partyId()).isEqualTo(partyId);
        assertThat(response.partyType()).isEqualTo(FinancialPartyType.CUSTOMER);
        assertThat(response.balance()).isEqualByComparingTo("9090.00").hasScaleOf(2);
        assertThat(response.currency()).isEqualTo("TRY");
    }

    @Test
    void mapsProducerAggregate() {
        UUID organizationId = UUID.randomUUID();
        PartyBalanceProjection row = projection(UUID.randomUUID(), "2900.00");
        when(organizationRepository.existsById(organizationId)).thenReturn(true);
        when(movementRepository.summarizeProducerBalances(organizationId))
                .thenReturn(List.of(row));

        var response = service.producerBalances(organizationId).getFirst();

        assertThat(response.partyType()).isEqualTo(FinancialPartyType.PRODUCER);
        assertThat(response.balance()).isEqualByComparingTo("2900.00");
    }

    @Test
    void preservesDatabaseZeroForPartyWithoutAccount() {
        UUID organizationId = UUID.randomUUID();
        PartyBalanceProjection row = projection(UUID.randomUUID(), "0");
        when(organizationRepository.existsById(organizationId)).thenReturn(true);
        when(movementRepository.summarizeCustomerBalances(organizationId))
                .thenReturn(List.of(row));

        assertThat(service.customerBalances(organizationId).getFirst().balance())
                .isEqualByComparingTo("0.00").hasScaleOf(2);
    }

    @Test
    void rejectsMissingOrganizationBeforeAggregateQuery() {
        UUID organizationId = UUID.randomUUID();
        when(organizationRepository.existsById(organizationId)).thenReturn(false);

        assertThatThrownBy(() -> service.customerBalances(organizationId))
                .isInstanceOf(OrganizationNotFoundException.class);
        verifyNoInteractions(movementRepository);
    }

    private static PartyBalanceProjection projection(UUID partyId, String balance) {
        PartyBalanceProjection row = mock(PartyBalanceProjection.class);
        when(row.getPartyId()).thenReturn(partyId);
        when(row.getBalance()).thenReturn(new BigDecimal(balance));
        return row;
    }
}
