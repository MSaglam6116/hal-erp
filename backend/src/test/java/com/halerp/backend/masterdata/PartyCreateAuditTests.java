package com.halerp.backend.masterdata;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.customer.api.dto.CreateCustomerRequest;
import com.halerp.backend.customer.application.*;
import com.halerp.backend.customer.domain.*;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.producer.api.dto.CreateProducerRequest;
import com.halerp.backend.producer.application.ProducerService;
import com.halerp.backend.producer.domain.*;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class PartyCreateAuditTests {
    final CustomerRepository customers = mock(CustomerRepository.class);
    final ProducerRepository producers = mock(ProducerRepository.class);
    final OrganizationRepository organizations = mock(OrganizationRepository.class);
    final CurrentUser current = mock(CurrentUser.class);
    final AuditService audit = mock(AuditService.class);
    final CustomerService customerService = new CustomerService(customers, organizations, current, audit, mock(CustomerRiskService.class));
    final ProducerService producerService = new ProducerService(producers, organizations, current, audit);
    final UUID orgId = UUID.randomUUID();
    final CreateCustomerRequest customerRequest = new CreateCustomerRequest(CustomerType.COMPANY, " Customer ", null,null,null,null,null,null,null,null);
    final CreateProducerRequest producerRequest = new CreateProducerRequest(ProducerType.COMPANY, " Producer ", null,null,null,null,null,null,null,null);

    PartyCreateAuditTests() {
        var org = new Organization("Test", "TEST");
        ReflectionTestUtils.setField(org, "id", orgId);
        when(current.organizationId()).thenReturn(orgId);
        when(organizations.findById(orgId)).thenReturn(Optional.of(org));
        when(customers.saveAndFlush(any())).thenAnswer(call -> persisted(call.getArgument(0), "MUS-000001"));
        when(producers.saveAndFlush(any())).thenAnswer(call -> persisted(call.getArgument(0), "URE-000001"));
    }

    @Test void customerCreateAuditsExactlyOnceAfterNumberAssignment() {
        var created = customerService.create(orgId, customerRequest);
        verify(audit).record(orgId, null, AuditEntityType.CUSTOMER, created.id(), AuditAction.CREATE,
                Map.of("businessNumber", "MUS-000001", "entityLabel", "Customer"));
        verifyNoMoreInteractions(audit);
    }

    @Test void producerCreateAuditsExactlyOnceAfterNumberAssignment() {
        var created = producerService.create(orgId, producerRequest);
        verify(audit).record(orgId, null, AuditEntityType.PRODUCER, created.id(), AuditAction.CREATE,
                Map.of("businessNumber", "URE-000001", "entityLabel", "Producer"));
        verifyNoMoreInteractions(audit);
    }

    @Test void failedPersistenceNeverPublishesCreateAudit() {
        doThrow(new IllegalStateException("failed")).when(customers).saveAndFlush(any());
        doThrow(new IllegalStateException("failed")).when(producers).saveAndFlush(any());
        assertThatThrownBy(() -> customerService.create(orgId, customerRequest)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> producerService.create(orgId, producerRequest)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(audit);
    }

    @Test void auditFailurePropagatesToTheBusinessTransaction() {
        doThrow(new IllegalStateException("audit failed")).when(audit).record(any(), any(), any(), any(), any(), any());
        assertThatThrownBy(() -> customerService.create(orgId, customerRequest)).hasMessage("audit failed");
        assertThatThrownBy(() -> producerService.create(orgId, producerRequest)).hasMessage("audit failed");
    }

    @Test void crossTenantCreationIsRejectedBeforePersistenceOrAudit() {
        assertThatThrownBy(() -> customerService.create(UUID.randomUUID(), customerRequest)).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThatThrownBy(() -> producerService.create(UUID.randomUUID(), producerRequest)).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        verifyNoInteractions(customers, producers, audit);
    }

    private static Object persisted(Object value, String number) {
        ReflectionTestUtils.setField(value, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(value, "businessNumber", number);
        return value;
    }
}
