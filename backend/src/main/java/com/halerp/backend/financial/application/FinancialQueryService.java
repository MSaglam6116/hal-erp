package com.halerp.backend.financial.application;

import com.halerp.backend.customer.application.CustomerNotFoundException;
import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.financial.api.dto.*;
import com.halerp.backend.financial.domain.*;
import com.halerp.backend.financial.persistence.*;
import com.halerp.backend.producer.application.ProducerNotFoundException;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.organization.application.OrganizationNotFoundException;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class FinancialQueryService {
    private final CustomerRepository customerRepository;
    private final ProducerRepository producerRepository;
    private final FinancialAccountRepository accountRepository;
    private final FinancialMovementRepository movementRepository;
    private final OrganizationRepository organizationRepository;

    public FinancialQueryService(CustomerRepository customerRepository, ProducerRepository producerRepository,
                                 FinancialAccountRepository accountRepository,
                                 FinancialMovementRepository movementRepository,
                                 OrganizationRepository organizationRepository) {
        this.customerRepository = customerRepository;
        this.producerRepository = producerRepository;
        this.accountRepository = accountRepository;
        this.movementRepository = movementRepository;
        this.organizationRepository = organizationRepository;
    }

    @Transactional(readOnly = true)
    public FinancialBalanceResponse customerBalance(UUID customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));
        return balance(customer.getOrganization().getId(), FinancialPartyType.CUSTOMER, customerId);
    }
    @Transactional(readOnly = true)
    public List<FinancialMovementResponse> customerMovements(UUID customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));
        return movements(customer.getOrganization().getId(), FinancialPartyType.CUSTOMER, customerId);
    }
    @Transactional(readOnly = true)
    public FinancialBalanceResponse producerBalance(UUID producerId) {
        Producer producer = producerRepository.findById(producerId)
                .orElseThrow(() -> new ProducerNotFoundException(producerId));
        return balance(producer.getOrganization().getId(), FinancialPartyType.PRODUCER, producerId);
    }
    @Transactional(readOnly = true)
    public List<FinancialMovementResponse> producerMovements(UUID producerId) {
        Producer producer = producerRepository.findById(producerId)
                .orElseThrow(() -> new ProducerNotFoundException(producerId));
        return movements(producer.getOrganization().getId(), FinancialPartyType.PRODUCER, producerId);
    }

    @Transactional(readOnly = true)
    public List<PartyBalanceResponse> customerBalances(UUID organizationId) {
        requireOrganization(organizationId);
        return movementRepository.summarizeCustomerBalances(organizationId).stream()
                .map(row -> partyBalance(row, FinancialPartyType.CUSTOMER)).toList();
    }

    @Transactional(readOnly = true)
    public List<PartyBalanceResponse> producerBalances(UUID organizationId) {
        requireOrganization(organizationId);
        return movementRepository.summarizeProducerBalances(organizationId).stream()
                .map(row -> partyBalance(row, FinancialPartyType.PRODUCER)).toList();
    }

    private FinancialBalanceResponse balance(UUID organizationId, FinancialPartyType type, UUID partyId) {
        BigDecimal balance = accountRepository.findByOrganizationIdAndPartyTypeAndPartyId(
                        organizationId, type, partyId)
                .map(account -> movementRepository.calculateBalance(account.getId()))
                .orElse(BigDecimal.ZERO).setScale(2);
        return new FinancialBalanceResponse(partyId, type, balance, "TRY");
    }
    private List<FinancialMovementResponse> movements(UUID organizationId, FinancialPartyType type, UUID partyId) {
        return accountRepository.findByOrganizationIdAndPartyTypeAndPartyId(organizationId, type, partyId)
                .map(account -> movementRepository
                        .findAllByFinancialAccountIdOrderByMovementDateDescCreatedAtDescIdDesc(account.getId()).stream()
                        .map(FinancialQueryService::toResponse).toList())
                .orElse(List.of());
    }
    private static FinancialMovementResponse toResponse(FinancialMovement movement) {
        return new FinancialMovementResponse(movement.getId(), movement.getMovementType(), movement.getAmount(),
                movement.getMovementDate(), movement.getReferenceType(), movement.getReferenceId(),
                movement.getDescription(), movement.getReversalOfMovement() == null ? null
                : movement.getReversalOfMovement().getId(), movement.getCreatedAt());
    }

    private void requireOrganization(UUID organizationId) {
        if (!organizationRepository.existsById(organizationId)) {
            throw new OrganizationNotFoundException(organizationId);
        }
    }

    private static PartyBalanceResponse partyBalance(PartyBalanceProjection row, FinancialPartyType type) {
        return new PartyBalanceResponse(row.getPartyId(), type, row.getBalance().setScale(2), "TRY");
    }
}
