package com.halerp.backend.financial.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.financial.api.dto.CreateCustomerCollectionRequest;
import com.halerp.backend.financial.domain.*;
import com.halerp.backend.financial.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.persistence.ProducerRepository;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FinancialTransactionAuditTests {
    private final CustomerCollectionRepository collectionRepository = mock(CustomerCollectionRepository.class);
    private final ProducerPaymentRepository paymentRepository = mock(ProducerPaymentRepository.class);
    private final BranchRepository branchRepository = mock(BranchRepository.class);
    private final CustomerRepository customerRepository = mock(CustomerRepository.class);
    private final ProducerRepository producerRepository = mock(ProducerRepository.class);
    private final FinancialLedgerService ledgerService = mock(FinancialLedgerService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final FinancialTransactionService service = new FinancialTransactionService(collectionRepository,
            paymentRepository, branchRepository, customerRepository, producerRepository, ledgerService, auditService);

    @Test
    void successfulCollectionWritesExactlyOneAuditEventAfterLedgerMutation() {
        UUID organizationId = UUID.randomUUID(); UUID branchId = UUID.randomUUID(); UUID customerId = UUID.randomUUID();
        UUID collectionId = UUID.randomUUID(); LocalDate date = LocalDate.of(2026, 8, 28);
        Organization organization = mock(Organization.class); Company company = mock(Company.class);
        Branch branch = mock(Branch.class); Customer customer = mock(Customer.class);
        CustomerCollection collection = mock(CustomerCollection.class);
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(branch));
        when(branch.isActive()).thenReturn(true); when(branch.getId()).thenReturn(branchId); when(branch.getCompany()).thenReturn(company);
        when(company.isActive()).thenReturn(true); when(company.getOrganization()).thenReturn(organization);
        when(organization.isActive()).thenReturn(true); when(organization.getId()).thenReturn(organizationId);
        when(customerRepository.findById(customerId)).thenReturn(Optional.of(customer));
        when(customer.isActive()).thenReturn(true); when(customer.getOrganization()).thenReturn(organization);
        when(collectionRepository.saveAndFlush(any())).thenReturn(collection);
        when(collection.getId()).thenReturn(collectionId); when(collection.getOrganization()).thenReturn(organization);
        when(collection.getCompany()).thenReturn(company); when(collection.getBranch()).thenReturn(branch);
        when(collection.getCustomer()).thenReturn(customer); when(customer.getId()).thenReturn(customerId);
        when(collection.getAmount()).thenReturn(new BigDecimal("100.00")); when(collection.getCollectionDate()).thenReturn(date);
        when(collection.getPaymentMethod()).thenReturn(PaymentMethod.CASH); when(collection.getStatus()).thenReturn(FinancialTransactionStatus.COMPLETED);
        when(collection.getReferenceNumber()).thenReturn("AUD-1");

        service.createCollection(customerId, new CreateCustomerCollectionRequest(branchId, new BigDecimal("100.00"),
                date, PaymentMethod.CASH, "AUD-1", null));

        InOrder order = inOrder(ledgerService, auditService);
        order.verify(ledgerService).recordMovement(eq(organizationId), eq(FinancialPartyType.CUSTOMER), eq(customerId),
                eq(FinancialMovementType.CUSTOMER_COLLECTION), eq(new BigDecimal("-100.00")), eq(date),
                eq("CUSTOMER_COLLECTION"), eq(collectionId), anyString());
        order.verify(auditService).record(eq(organizationId), eq(branchId), eq(AuditEntityType.CUSTOMER_COLLECTION),
                eq(collectionId), eq(AuditAction.CREATE), anyMap());
        verifyNoMoreInteractions(auditService);
    }

    @Test
    void rejectedRepeatedCancellationDoesNotAudit() {
        UUID id = UUID.randomUUID(); CustomerCollection collection = mock(CustomerCollection.class);
        when(collectionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(collection));
        when(collection.getStatus()).thenReturn(FinancialTransactionStatus.CANCELLED);
        assertThatThrownBy(() -> service.cancelCollection(id))
                .isInstanceOf(InvalidFinancialTransactionStateException.class);
        verifyNoInteractions(ledgerService, auditService);
    }
}
