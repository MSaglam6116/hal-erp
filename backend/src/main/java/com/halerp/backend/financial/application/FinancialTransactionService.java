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
import com.halerp.backend.treasury.application.TreasuryLedgerService;
import com.halerp.backend.treasury.domain.*;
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
    private final TreasuryLedgerService treasuryLedgerService;

    public FinancialTransactionService(CustomerCollectionRepository collectionRepository,
            ProducerPaymentRepository paymentRepository, BranchRepository branchRepository,
            CustomerRepository customerRepository, ProducerRepository producerRepository,
            FinancialLedgerService ledgerService, AuditService auditService, TreasuryLedgerService treasuryLedgerService) {
        this.collectionRepository = collectionRepository; this.paymentRepository = paymentRepository;
        this.branchRepository = branchRepository; this.customerRepository = customerRepository;
        this.producerRepository = producerRepository; this.ledgerService = ledgerService;
        this.auditService = auditService;
        this.treasuryLedgerService = treasuryLedgerService;
    }

    @Transactional
    public CustomerCollectionResponse createCollection(UUID customerId, CreateCustomerCollectionRequest request) {
        Branch branch = activeBranch(request.branchId());
        Organization organization = branch.getCompany().getOrganization();
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));
        requireParty(organization.getId(), customer.getOrganization().getId(), customer.isActive(), "Customer");
        BigDecimal amount = positiveAmount(request.amount());
        TreasuryAccount treasuryAccount = treasuryLedgerService.requireBusinessAccount(
                request.treasuryAccountId(), branch.getId(), request.paymentMethod());
        CustomerCollection collection = collectionRepository.saveAndFlush(new CustomerCollection(
                organization, branch.getCompany(), branch, customer, amount, request.collectionDate(),
                request.paymentMethod(), trimToNull(request.referenceNumber()), trimToNull(request.notes()), treasuryAccount));
        ledgerService.recordMovement(organization.getId(), FinancialPartyType.CUSTOMER, customerId,
                FinancialMovementType.CUSTOMER_COLLECTION, amount.negate(), request.collectionDate(),
                "CUSTOMER_COLLECTION", collection.getId(), "Customer collection");
        treasuryLedgerService.recordBusinessMovement(treasuryAccount.getId(), branch.getId(), request.paymentMethod(),
                TreasuryMovementType.CUSTOMER_COLLECTION, amount, request.collectionDate(),
                TreasuryReferenceType.CUSTOMER_COLLECTION, collection.getId(), "Müşteri tahsilatı");
        auditService.record(organization.getId(), branch.getId(), AuditEntityType.CUSTOMER_COLLECTION,
                collection.getId(), AuditAction.CREATE,
                financialMetadata(collection.getBusinessNumber(), collection.getReferenceNumber(), amount, treasuryAccount.getCode()));
        return toResponse(collection);
    }

    @Transactional
    public CustomerCollectionResponse cancelCollection(UUID id) {
        CustomerCollection collection = collectionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CollectionNotFoundException(id));
        if (collection.getStatus() != FinancialTransactionStatus.COMPLETED) {
            throw new InvalidFinancialTransactionStateException("Only a COMPLETED collection can be cancelled");
        }
        TreasuryAccount treasuryAccount = collection.getTreasuryAccount();
        if (treasuryAccount != null) treasuryLedgerService.recordBusinessMovement(treasuryAccount.getId(),
                collection.getBranch().getId(), collection.getPaymentMethod(),
                TreasuryMovementType.CUSTOMER_COLLECTION_REVERSAL, collection.getAmount().negate(),
                collection.getCollectionDate(), TreasuryReferenceType.CUSTOMER_COLLECTION, collection.getId(),
                "Müşteri tahsilatı iptali");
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
        TreasuryAccount treasuryAccount = treasuryLedgerService.requireBusinessAccount(
                request.treasuryAccountId(), branch.getId(), request.paymentMethod());
        ProducerPayment payment = paymentRepository.saveAndFlush(new ProducerPayment(
                organization, branch.getCompany(), branch, producer, amount, request.paymentDate(),
                request.paymentMethod(), trimToNull(request.referenceNumber()), trimToNull(request.notes()), treasuryAccount));
        ledgerService.recordMovement(organization.getId(), FinancialPartyType.PRODUCER, producerId,
                FinancialMovementType.PRODUCER_PAYMENT, amount.negate(), request.paymentDate(),
                "PRODUCER_PAYMENT", payment.getId(), "Producer payment");
        treasuryLedgerService.recordBusinessMovement(treasuryAccount.getId(), branch.getId(), request.paymentMethod(),
                TreasuryMovementType.PRODUCER_PAYMENT, amount.negate(), request.paymentDate(),
                TreasuryReferenceType.PRODUCER_PAYMENT, payment.getId(), "Müstahsil ödemesi");
        auditService.record(organization.getId(), branch.getId(), AuditEntityType.PRODUCER_PAYMENT,
                payment.getId(), AuditAction.CREATE, financialMetadata(payment.getBusinessNumber(), payment.getReferenceNumber(), amount, treasuryAccount.getCode()));
        return toResponse(payment);
    }

    @Transactional
    public ProducerPaymentResponse cancelPayment(UUID id) {
        ProducerPayment payment = paymentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ProducerPaymentNotFoundException(id));
        if (payment.getStatus() != FinancialTransactionStatus.COMPLETED) {
            throw new InvalidFinancialTransactionStateException("Only a COMPLETED producer payment can be cancelled");
        }
        TreasuryAccount treasuryAccount = payment.getTreasuryAccount();
        if (treasuryAccount != null) treasuryLedgerService.recordBusinessMovement(treasuryAccount.getId(),
                payment.getBranch().getId(), payment.getPaymentMethod(), TreasuryMovementType.PRODUCER_PAYMENT_REVERSAL,
                payment.getAmount(), payment.getPaymentDate(), TreasuryReferenceType.PRODUCER_PAYMENT,
                payment.getId(), "Müstahsil ödemesi iptali");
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
    private static Map<String, Object> financialMetadata(String businessNumber, String referenceNumber, BigDecimal amount, String treasuryAccountCode) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("businessNumber", businessNumber);
        if (referenceNumber != null) metadata.put("referenceNumber", referenceNumber);
        metadata.put("amount", amount);
        metadata.put("treasuryAccountCode", treasuryAccountCode);
        return metadata;
    }
    private static CustomerCollectionResponse toResponse(CustomerCollection c) {
        return new CustomerCollectionResponse(c.getId(), c.getBusinessNumber(), c.getOrganization().getId(), c.getCompany().getId(),
                c.getBranch().getId(), c.getCustomer().getId(), treasuryId(c.getTreasuryAccount()), treasuryCode(c.getTreasuryAccount()), treasuryName(c.getTreasuryAccount()), c.getAmount(), c.getCollectionDate(),
                c.getPaymentMethod(), c.getReferenceNumber(), c.getNotes(), c.getStatus(), c.getCreatedAt(), c.getUpdatedAt());
    }
    private static ProducerPaymentResponse toResponse(ProducerPayment p) {
        return new ProducerPaymentResponse(p.getId(), p.getBusinessNumber(), p.getOrganization().getId(), p.getCompany().getId(),
                p.getBranch().getId(), p.getProducer().getId(), treasuryId(p.getTreasuryAccount()), treasuryCode(p.getTreasuryAccount()), treasuryName(p.getTreasuryAccount()), p.getAmount(), p.getPaymentDate(),
                p.getPaymentMethod(), p.getReferenceNumber(), p.getNotes(), p.getStatus(), p.getCreatedAt(), p.getUpdatedAt());
    }
    private static UUID treasuryId(TreasuryAccount account) { return account == null ? null : account.getId(); }
    private static String treasuryCode(TreasuryAccount account) { return account == null ? null : account.getCode(); }
    private static String treasuryName(TreasuryAccount account) { return account == null ? null : account.getName(); }
}
