package com.halerp.backend.financial.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.customer.application.CustomerNotFoundException;
import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.financial.api.dto.*;
import com.halerp.backend.financial.domain.*;
import com.halerp.backend.financial.persistence.*;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.application.ProducerNotFoundException;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class FinancialTransactionService {
    private final CustomerCollectionRepository collectionRepository;
    private final ProducerPaymentRepository paymentRepository;
    private final BranchRepository branchRepository;
    private final CustomerRepository customerRepository;
    private final ProducerRepository producerRepository;
    private final FinancialLedgerService ledgerService;
    private final AuditService auditService;

    public FinancialTransactionService(CustomerCollectionRepository collectionRepository,
            ProducerPaymentRepository paymentRepository, BranchRepository branchRepository,
            CustomerRepository customerRepository, ProducerRepository producerRepository,
            FinancialLedgerService ledgerService, AuditService auditService) {
        this.collectionRepository = collectionRepository; this.paymentRepository = paymentRepository;
        this.branchRepository = branchRepository; this.customerRepository = customerRepository;
        this.producerRepository = producerRepository; this.ledgerService = ledgerService;
        this.auditService = auditService;
    }

    @Transactional
    public CustomerCollectionResponse createCollection(UUID customerId, CreateCustomerCollectionRequest request) {
        Branch branch = activeBranch(request.branchId());
        Organization organization = branch.getCompany().getOrganization();
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));
        requireParty(organization.getId(), customer.getOrganization().getId(), customer.isActive(), "Customer");
        BigDecimal amount = positiveAmount(request.amount());
        CustomerCollection collection = collectionRepository.saveAndFlush(new CustomerCollection(
                organization, branch.getCompany(), branch, customer, amount, request.collectionDate(),
                request.paymentMethod(), trimToNull(request.referenceNumber()), trimToNull(request.notes())));
        ledgerService.recordMovement(organization.getId(), FinancialPartyType.CUSTOMER, customerId,
                FinancialMovementType.CUSTOMER_COLLECTION, amount.negate(), request.collectionDate(),
                "CUSTOMER_COLLECTION", collection.getId(), "Customer collection");
        auditService.record(organization.getId(), branch.getId(), AuditEntityType.CUSTOMER_COLLECTION,
                collection.getId(), AuditAction.CREATE,
                financialMetadata(collection.getReferenceNumber(), amount));
        return toResponse(collection);
    }

    @Transactional
    public CustomerCollectionResponse cancelCollection(UUID id) {
        CustomerCollection collection = collectionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CollectionNotFoundException(id));
        if (collection.getStatus() != FinancialTransactionStatus.COMPLETED) {
            throw new InvalidFinancialTransactionStateException("Only a COMPLETED collection can be cancelled");
        }
        ledgerService.reverseMovement(collection.getOrganization().getId(), FinancialPartyType.CUSTOMER,
                collection.getCustomer().getId(), FinancialMovementType.CUSTOMER_COLLECTION,
                FinancialMovementType.CUSTOMER_COLLECTION_REVERSAL, "CUSTOMER_COLLECTION", collection.getId(),
                collection.getCollectionDate(), "Customer collection cancellation");
        collection.cancel();
        collectionRepository.saveAndFlush(collection);
        auditService.record(collection.getOrganization().getId(), collection.getBranch().getId(),
                AuditEntityType.CUSTOMER_COLLECTION, collection.getId(), AuditAction.CANCEL,
                Map.of("fromStatus", FinancialTransactionStatus.COMPLETED,
                        "toStatus", FinancialTransactionStatus.CANCELLED));
        return toResponse(collection);
    }

    @Transactional
    public ProducerPaymentResponse createPayment(UUID producerId, CreateProducerPaymentRequest request) {
        Branch branch = activeBranch(request.branchId());
        Organization organization = branch.getCompany().getOrganization();
        Producer producer = producerRepository.findById(producerId)
                .orElseThrow(() -> new ProducerNotFoundException(producerId));
        requireParty(organization.getId(), producer.getOrganization().getId(), producer.isActive(), "Producer");
        BigDecimal amount = positiveAmount(request.amount());
        ProducerPayment payment = paymentRepository.saveAndFlush(new ProducerPayment(
                organization, branch.getCompany(), branch, producer, amount, request.paymentDate(),
                request.paymentMethod(), trimToNull(request.referenceNumber()), trimToNull(request.notes())));
        ledgerService.recordMovement(organization.getId(), FinancialPartyType.PRODUCER, producerId,
                FinancialMovementType.PRODUCER_PAYMENT, amount.negate(), request.paymentDate(),
                "PRODUCER_PAYMENT", payment.getId(), "Producer payment");
        auditService.record(organization.getId(), branch.getId(), AuditEntityType.PRODUCER_PAYMENT,
                payment.getId(), AuditAction.CREATE, financialMetadata(payment.getReferenceNumber(), amount));
        return toResponse(payment);
    }

    @Transactional
    public ProducerPaymentResponse cancelPayment(UUID id) {
        ProducerPayment payment = paymentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ProducerPaymentNotFoundException(id));
        if (payment.getStatus() != FinancialTransactionStatus.COMPLETED) {
            throw new InvalidFinancialTransactionStateException("Only a COMPLETED producer payment can be cancelled");
        }
        ledgerService.reverseMovement(payment.getOrganization().getId(), FinancialPartyType.PRODUCER,
                payment.getProducer().getId(), FinancialMovementType.PRODUCER_PAYMENT,
                FinancialMovementType.PRODUCER_PAYMENT_REVERSAL, "PRODUCER_PAYMENT", payment.getId(),
                payment.getPaymentDate(), "Producer payment cancellation");
        payment.cancel();
        paymentRepository.saveAndFlush(payment);
        auditService.record(payment.getOrganization().getId(), payment.getBranch().getId(),
                AuditEntityType.PRODUCER_PAYMENT, payment.getId(), AuditAction.CANCEL,
                Map.of("fromStatus", FinancialTransactionStatus.COMPLETED,
                        "toStatus", FinancialTransactionStatus.CANCELLED));
        return toResponse(payment);
    }

    private Branch activeBranch(UUID id) {
        Branch branch = branchRepository.findById(id).orElseThrow(() -> new BranchNotFoundException(id));
        Company company = branch.getCompany(); Organization organization = company.getOrganization();
        if (!branch.isActive()) throw new InactiveFinancialMasterDataException("Branch", branch.getId());
        if (!company.isActive()) throw new InactiveFinancialMasterDataException("Company", company.getId());
        if (!organization.isActive()) throw new InactiveFinancialMasterDataException("Organization", organization.getId());
        return branch;
    }
    private static void requireParty(UUID expected, UUID actual, boolean active, String type) {
        if (!expected.equals(actual)) throw new FinancialTenantBoundaryException();
        if (!active) throw new InactiveFinancialMasterDataException(type, actual);
    }
    private static BigDecimal positiveAmount(BigDecimal amount) {
        BigDecimal value = FinancialLedgerService.normalizeAmount(amount);
        if (value.signum() <= 0) throw new FinancialAmountException("Transaction amount must be positive");
        return value;
    }
    private static String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static Map<String, Object> financialMetadata(String referenceNumber, BigDecimal amount) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        if (referenceNumber != null) metadata.put("referenceNumber", referenceNumber);
        metadata.put("amount", amount);
        return metadata;
    }
    private static CustomerCollectionResponse toResponse(CustomerCollection c) {
        return new CustomerCollectionResponse(c.getId(), c.getOrganization().getId(), c.getCompany().getId(),
                c.getBranch().getId(), c.getCustomer().getId(), c.getAmount(), c.getCollectionDate(),
                c.getPaymentMethod(), c.getReferenceNumber(), c.getNotes(), c.getStatus(), c.getCreatedAt(), c.getUpdatedAt());
    }
    private static ProducerPaymentResponse toResponse(ProducerPayment p) {
        return new ProducerPaymentResponse(p.getId(), p.getOrganization().getId(), p.getCompany().getId(),
                p.getBranch().getId(), p.getProducer().getId(), p.getAmount(), p.getPaymentDate(),
                p.getPaymentMethod(), p.getReferenceNumber(), p.getNotes(), p.getStatus(), p.getCreatedAt(), p.getUpdatedAt());
    }
}
