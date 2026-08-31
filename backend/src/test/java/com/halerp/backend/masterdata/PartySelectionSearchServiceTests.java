package com.halerp.backend.masterdata;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.customer.application.CustomerRiskService;
import com.halerp.backend.customer.application.CustomerService;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.producer.application.ProducerService;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PartySelectionSearchServiceTests {
    @Test
    void customerSearchIsTenantScopedActiveAndBounded() {
        UUID organizationId = UUID.randomUUID();
        CustomerRepository customers = mock(CustomerRepository.class);
        OrganizationRepository organizations = mock(OrganizationRepository.class);
        CurrentUser current = mock(CurrentUser.class);
        CustomerRiskService risks = mock(CustomerRiskService.class);
        when(current.organizationId()).thenReturn(organizationId);
        when(organizations.existsById(organizationId)).thenReturn(true);
        when(customers.searchForSelection(any(), any(), any(), any())).thenReturn(List.of());
        CustomerService service = new CustomerService(customers, organizations, current, mock(AuditService.class), risks);

        service.searchForSelection(organizationId, "  müşteri  ", true, 500);

        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(customers).searchForSelection(eq(organizationId), eq("müşteri"), eq(true), page.capture());
        assertThat(page.getValue().getPageSize()).isEqualTo(50);

        when(current.organizationId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(() -> service.searchForSelection(organizationId, "", true, 20))
                .isInstanceOf(AccessDeniedException.class);
        verify(customers, times(1)).searchForSelection(any(), any(), any(), any());
    }

    @Test
    void producerSearchUsesMinimumLimitAndBoundsQueryLength() {
        UUID organizationId = UUID.randomUUID();
        ProducerRepository producers = mock(ProducerRepository.class);
        OrganizationRepository organizations = mock(OrganizationRepository.class);
        CurrentUser current = mock(CurrentUser.class);
        when(current.organizationId()).thenReturn(organizationId);
        when(organizations.existsById(organizationId)).thenReturn(true);
        when(producers.searchForSelection(any(), any(), any(), any())).thenReturn(List.of());
        ProducerService service = new ProducerService(producers, organizations, current, mock(AuditService.class));

        service.searchForSelection(organizationId, "x".repeat(150), true, 0);

        ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(producers).searchForSelection(eq(organizationId), query.capture(), eq(true), page.capture());
        assertThat(query.getValue()).hasSize(100);
        assertThat(page.getValue().getPageSize()).isEqualTo(1);
    }
}
