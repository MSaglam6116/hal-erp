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
import com.halerp.backend.treasury.application.TreasuryLedgerService;
import com.halerp.backend.treasury.application.TreasuryConflictException;
import com.halerp.backend.treasury.domain.*;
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
    private final TreasuryLedgerService treasuryLedgerService = mock(TreasuryLedgerService.class);
    private final FinancialTransactionService service = new FinancialTransactionService(collectionRepository,
            paymentRepository, branchRepository, customerRepository, producerRepository, ledgerService, auditService,
            treasuryLedgerService);

    @Test
    void successfulCollectionWritesExactlyOneAuditEventAfterLedgerMutation() {
        UUID organizationId = UUID.randomUUID(); UUID branchId = UUID.randomUUID(); UUID customerId = UUID.randomUUID();
        UUID collectionId = UUID.randomUUID(); LocalDate date = LocalDate.of(2026, 8, 28);
        Organization organization = mock(Organization.class); Company company = mock(Company.class);
        Branch branch = mock(Branch.class); Customer customer = mock(Customer.class);
        CustomerCollection collection = mock(CustomerCollection.class);
        UUID treasuryAccountId = UUID.randomUUID(); TreasuryAccount treasuryAccount = mock(TreasuryAccount.class);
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
        when(treasuryAccount.getId()).thenReturn(treasuryAccountId); when(treasuryAccount.getCode()).thenReturn("KASA");
        when(treasuryLedgerService.requireBusinessAccount(treasuryAccountId, branchId, PaymentMethod.CASH)).thenReturn(treasuryAccount);
        when(collection.getTreasuryAccount()).thenReturn(treasuryAccount);

        service.createCollection(customerId, new CreateCustomerCollectionRequest(branchId, treasuryAccountId, new BigDecimal("100.00"),
                date, PaymentMethod.CASH, "AUD-1", null));

        InOrder order = inOrder(ledgerService, treasuryLedgerService, auditService);
        order.verify(ledgerService).recordMovement(eq(organizationId), eq(FinancialPartyType.CUSTOMER), eq(customerId),
                eq(FinancialMovementType.CUSTOMER_COLLECTION), eq(new BigDecimal("-100.00")), eq(date),
                eq("CUSTOMER_COLLECTION"), eq(collectionId), anyString());
        order.verify(treasuryLedgerService).recordBusinessMovement(eq(treasuryAccountId),eq(branchId),eq(PaymentMethod.CASH),
                eq(TreasuryMovementType.CUSTOMER_COLLECTION),eq(new BigDecimal("100.00")),eq(date),
                eq(TreasuryReferenceType.CUSTOMER_COLLECTION),eq(collectionId),anyString());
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
        verifyNoInteractions(ledgerService, treasuryLedgerService, auditService);
    }

    @Test void collectionCancellationUsesExactOriginalTreasuryAccountBeforePartyReversal() {
        UUID id=UUID.randomUUID(), accountId=UUID.randomUUID(), branchId=UUID.randomUUID(), orgId=UUID.randomUUID(), customerId=UUID.randomUUID();
        CustomerCollection collection=mock(CustomerCollection.class); TreasuryAccount account=mock(TreasuryAccount.class);
        Branch branch=mock(Branch.class); Company company=mock(Company.class); Organization organization=mock(Organization.class); Customer customer=mock(Customer.class);
        when(collectionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(collection)); when(collection.getId()).thenReturn(id); when(collection.getStatus()).thenReturn(FinancialTransactionStatus.COMPLETED);
        when(collection.getTreasuryAccount()).thenReturn(account); when(account.getId()).thenReturn(accountId); when(collection.getBranch()).thenReturn(branch); when(branch.getId()).thenReturn(branchId);when(collection.getCompany()).thenReturn(company);when(company.getId()).thenReturn(UUID.randomUUID());
        when(collection.getOrganization()).thenReturn(organization);when(organization.getId()).thenReturn(orgId);when(collection.getCustomer()).thenReturn(customer);when(customer.getId()).thenReturn(customerId);
        when(collection.getPaymentMethod()).thenReturn(PaymentMethod.CASH);when(collection.getAmount()).thenReturn(new BigDecimal("1000.00"));when(collection.getCollectionDate()).thenReturn(LocalDate.of(2026,8,29));when(collectionRepository.saveAndFlush(collection)).thenReturn(collection);
        service.cancelCollection(id);
        InOrder order=inOrder(treasuryLedgerService,ledgerService,auditService);
        order.verify(treasuryLedgerService).recordBusinessMovement(eq(accountId),eq(branchId),eq(PaymentMethod.CASH),eq(TreasuryMovementType.CUSTOMER_COLLECTION_REVERSAL),eq(new BigDecimal("-1000.00")),any(),eq(TreasuryReferenceType.CUSTOMER_COLLECTION),eq(id),anyString());
        order.verify(ledgerService).reverseMovement(eq(orgId),eq(FinancialPartyType.CUSTOMER),eq(customerId),any(),any(),anyString(),eq(id),any(),anyString());
        order.verify(auditService).record(eq(orgId),eq(branchId),any(),eq(id),eq(AuditAction.CANCEL),anyMap());
    }

    @Test void failedTreasuryCollectionReversalDoesNotTouchPartyLedgerOrAudit() {
        UUID id=UUID.randomUUID();CustomerCollection collection=mock(CustomerCollection.class);TreasuryAccount account=mock(TreasuryAccount.class);Branch branch=mock(Branch.class);
        when(collectionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(collection));when(collection.getStatus()).thenReturn(FinancialTransactionStatus.COMPLETED);when(collection.getTreasuryAccount()).thenReturn(account);when(account.getId()).thenReturn(UUID.randomUUID());when(collection.getBranch()).thenReturn(branch);when(branch.getId()).thenReturn(UUID.randomUUID());when(collection.getPaymentMethod()).thenReturn(PaymentMethod.CASH);when(collection.getAmount()).thenReturn(new BigDecimal("1000"));when(collection.getCollectionDate()).thenReturn(LocalDate.now());doThrow(new TreasuryConflictException("Seçilen Treasury hesabında yeterli bakiye bulunmuyor.")).when(treasuryLedgerService).recordBusinessMovement(any(),any(),any(),any(),any(),any(),any(),any(),any());
        assertThatThrownBy(()->service.cancelCollection(id)).isInstanceOf(TreasuryConflictException.class);verifyNoInteractions(ledgerService,auditService);verify(collection,never()).cancel();
    }

    @Test void legacyCollectionCancellationPreservesPartyReversalWithoutFabricatingTreasury() {
        UUID id=UUID.randomUUID(), branchId=UUID.randomUUID(), orgId=UUID.randomUUID(), customerId=UUID.randomUUID();CustomerCollection collection=mock(CustomerCollection.class);Branch branch=mock(Branch.class);Company company=mock(Company.class);Organization organization=mock(Organization.class);Customer customer=mock(Customer.class);
        when(collectionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(collection));when(collection.getId()).thenReturn(id);when(collection.getStatus()).thenReturn(FinancialTransactionStatus.COMPLETED);when(collection.getTreasuryAccount()).thenReturn(null);when(collection.getBranch()).thenReturn(branch);when(branch.getId()).thenReturn(branchId);when(collection.getCompany()).thenReturn(company);when(company.getId()).thenReturn(UUID.randomUUID());when(collection.getOrganization()).thenReturn(organization);when(organization.getId()).thenReturn(orgId);when(collection.getCustomer()).thenReturn(customer);when(customer.getId()).thenReturn(customerId);when(collection.getCollectionDate()).thenReturn(LocalDate.now());when(collectionRepository.saveAndFlush(collection)).thenReturn(collection);
        service.cancelCollection(id);verifyNoInteractions(treasuryLedgerService);verify(ledgerService).reverseMovement(any(),any(),any(),any(),any(),anyString(),eq(id),any(),anyString());verify(collection).cancel();
    }
}
