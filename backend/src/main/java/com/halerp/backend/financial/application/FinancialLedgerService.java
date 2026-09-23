package com.halerp.backend.financial.application;

import com.halerp.backend.financial.domain.*;
import com.halerp.backend.financial.persistence.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.*;
import java.time.LocalDate;
import java.util.UUID;

@Service
public class FinancialLedgerService {
    public static final String FINANCIAL_MOVEMENT_REFERENCE = "FINANCIAL_MOVEMENT";

    private final FinancialAccountStore accountStore;
    private final FinancialMovementRepository movementRepository;

    public FinancialLedgerService(FinancialAccountStore accountStore,
                                  FinancialMovementRepository movementRepository) {
        this.accountStore = accountStore;
        this.movementRepository = movementRepository;
    }

    @Transactional
    public FinancialMovement recordMovement(UUID organizationId, FinancialPartyType partyType, UUID partyId,
                                             FinancialMovementType movementType, BigDecimal amount,
                                             LocalDate movementDate, String referenceType, UUID referenceId,
                                             String description) {
        BigDecimal normalized = normalizeAmount(amount);
        validatePartyType(partyType, movementType);
        validateSign(movementType, normalized);
        FinancialAccount account = accountStore.getOrCreate(organizationId, partyType, partyId);
        if (!account.getOrganization().getId().equals(organizationId)
                || account.getPartyType() != partyType || !account.getPartyId().equals(partyId)) {
            throw new FinancialTenantBoundaryException();
        }
        try {
            return movementRepository.saveAndFlush(new FinancialMovement(account, movementType, normalized,
                    movementDate, referenceType, referenceId, trimToNull(description), null));
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateFinancialMovementException();
        }
    }

    @Transactional
    public FinancialMovement reverseMovement(UUID organizationId, FinancialPartyType partyType, UUID partyId,
                                              FinancialMovementType originalType, FinancialMovementType reversalType,
                                              String originalReferenceType, UUID originalReferenceId,
                                              LocalDate movementDate, String description) {
        FinancialMovement original = movementRepository
                .findByMovementTypeAndReferenceTypeAndReferenceId(
                        originalType, originalReferenceType, originalReferenceId)
                .orElseThrow(FinancialReversalConflictException::new);
        FinancialAccount account = original.getFinancialAccount();
        if (!account.getOrganization().getId().equals(organizationId)
                || account.getPartyType() != partyType || !account.getPartyId().equals(partyId)) {
            throw new FinancialTenantBoundaryException();
        }
        BigDecimal reversalAmount = original.getAmount().negate().setScale(2, RoundingMode.HALF_UP);
        validatePartyType(partyType, reversalType);
        validateSign(reversalType, reversalAmount);
        try {
            return movementRepository.saveAndFlush(new FinancialMovement(account, reversalType, reversalAmount,
                    movementDate, FINANCIAL_MOVEMENT_REFERENCE, original.getId(),
                    trimToNull(description), original));
        } catch (DataIntegrityViolationException exception) {
            throw new FinancialReversalConflictException();
        }
    }

    public static BigDecimal normalizeAmount(BigDecimal amount) {
        BigDecimal normalized = amount.setScale(2, RoundingMode.HALF_UP);
        if (normalized.precision() - normalized.scale() > 17) {
            throw new FinancialAmountException("Financial amount exceeds the supported monetary range");
        }
        return normalized;
    }

    private static void validatePartyType(FinancialPartyType partyType, FinancialMovementType type) {
        boolean customerMovement = type.name().startsWith("CUSTOMER_");
        if ((partyType == FinancialPartyType.CUSTOMER) != customerMovement) {
            throw new FinancialTenantBoundaryException();
        }
    }

    private static void validateSign(FinancialMovementType type, BigDecimal amount) {
        if (type == FinancialMovementType.CUSTOMER_OPENING_BALANCE
                || type == FinancialMovementType.CUSTOMER_OPENING_BALANCE_REVERSAL
                || type == FinancialMovementType.PRODUCER_OPENING_BALANCE
                || type == FinancialMovementType.PRODUCER_OPENING_BALANCE_REVERSAL) {
            if (amount.signum() == 0) {
                throw new FinancialAmountException("Opening balance must be non-zero");
            }
            return;
        }
        boolean positive = type == FinancialMovementType.CUSTOMER_SALE
                || type == FinancialMovementType.CUSTOMER_COLLECTION_REVERSAL
                || type == FinancialMovementType.PRODUCER_PURCHASE
                || type == FinancialMovementType.PRODUCER_PAYMENT_REVERSAL
                || type == FinancialMovementType.PRODUCER_SETTLEMENT;
        if ((positive && amount.signum() < 0) || (!positive && amount.signum() > 0)) {
            throw new FinancialAmountException("Financial amount sign does not match movement type");
        }
    }

    private static String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
