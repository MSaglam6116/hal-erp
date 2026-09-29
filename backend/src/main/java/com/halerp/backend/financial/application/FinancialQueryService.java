package com.halerp.backend.financial.application;

import com.halerp.backend.businessnumber.persistence.BusinessReferenceRepository;
import com.halerp.backend.businessnumber.persistence.BusinessReferenceRepository.Key;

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
import org.springframework.data.domain.*;
import com.halerp.backend.shared.api.PageResponse;
import com.halerp.backend.shared.application.InvalidDateRangeException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class FinancialQueryService {
    private final CustomerRepository customerRepository;
    private final ProducerRepository producerRepository;
    private final FinancialAccountRepository accountRepository;
    private final FinancialMovementRepository movementRepository;
    private final OrganizationRepository organizationRepository;
    private final BusinessReferenceRepository references;

    public FinancialQueryService(CustomerRepository customerRepository, ProducerRepository producerRepository,
                                 FinancialAccountRepository accountRepository,
                                 FinancialMovementRepository movementRepository,
                                 OrganizationRepository organizationRepository, BusinessReferenceRepository references) {
        this.customerRepository = customerRepository;
        this.producerRepository = producerRepository;
        this.accountRepository = accountRepository;
        this.movementRepository = movementRepository;
        this.organizationRepository = organizationRepository;
        this.references = references;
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
    public FinancialStatementResponse customerStatement(UUID customerId, LocalDate from, LocalDate to,
            FinancialMovementType movementType, int page, int size) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));
        return statement(customer.getOrganization().getId(), FinancialPartyType.CUSTOMER, customerId,
                from, to, movementType, page, size);
    }

    @Transactional(readOnly = true)
    public FinancialStatementResponse producerStatement(UUID producerId, LocalDate from, LocalDate to,
            FinancialMovementType movementType, int page, int size) {
        Producer producer = producerRepository.findById(producerId)
                .orElseThrow(() -> new ProducerNotFoundException(producerId));
        return statement(producer.getOrganization().getId(), FinancialPartyType.PRODUCER, producerId,
                from, to, movementType, page, size);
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
                .map(account -> {
                    var rows = movementRepository.findAllByFinancialAccountIdOrderByMovementDateDescCreatedAtDescIdDesc(account.getId());
                    var labels = references.find(organizationId, rows.stream().map(FinancialMovement::getReferenceId).toList());
                    var reversed = reversedMovementIds(rows);
                    return rows.stream().map(row -> toResponse(row, labels, reversed)).toList();
                })
                .orElse(List.of());
    }

    private FinancialStatementResponse statement(UUID organizationId, FinancialPartyType type, UUID partyId,
            LocalDate from, LocalDate to, FinancialMovementType movementType, int page, int size) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidDateRangeException();
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize,
                Sort.by(Sort.Order.desc("movementDate"), Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return accountRepository.findByOrganizationIdAndPartyTypeAndPartyId(organizationId, type, partyId)
                .map(account -> {
                    BigDecimal opening = movementRepository.calculateOpeningBalance(account.getId(), from).setScale(2);
                    BigDecimal period = movementRepository.calculateStatementMovementTotal(
                            account.getId(), from, to, null).setScale(2);
                    var sourceRows = movementRepository.findStatementMovements(account.getId(), from, to, movementType, pageable);
                    var labels = references.find(organizationId, sourceRows.stream().map(FinancialMovement::getReferenceId).toList());
                    var reversed = reversedMovementIds(sourceRows.getContent());
                    Page<FinancialMovementResponse> rows = sourceRows.map(row -> toResponse(row, labels, reversed));
                    return new FinancialStatementResponse(partyId, type, from, to, movementType, opening,
                            period, opening.add(period).setScale(2), "TRY", PageResponse.from(rows));
                })
                .orElseGet(() -> new FinancialStatementResponse(partyId, type, from, to, movementType,
                        BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2),
                        "TRY", PageResponse.from(Page.empty(pageable))));
    }
    private Set<UUID> reversedMovementIds(Collection<FinancialMovement> rows) {
        List<UUID> ids = rows.stream().map(FinancialMovement::getId).filter(Objects::nonNull).toList();
        return ids.isEmpty() ? Set.of() : Set.copyOf(movementRepository.findReversedMovementIds(ids));
    }
    private static FinancialMovementResponse toResponse(FinancialMovement movement, Map<Key, String> labels,
                                                         Set<UUID> reversedMovementIds) {
        boolean cancellable = (movement.getMovementType() == FinancialMovementType.CUSTOMER_COLLECTION
                || movement.getMovementType() == FinancialMovementType.PRODUCER_PAYMENT)
                && !reversedMovementIds.contains(movement.getId());
        return new FinancialMovementResponse(movement.getId(), movement.getMovementType(), movement.getAmount(),
                movement.getMovementDate(), movement.getReferenceType(), movement.getReferenceId(),
                labels.get(new Key(movement.getReferenceType(), movement.getReferenceId())),
                movement.getDescription(), movement.getReversalOfMovement() == null ? null
                : movement.getReversalOfMovement().getId(), cancellable, movement.getCreatedAt());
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
