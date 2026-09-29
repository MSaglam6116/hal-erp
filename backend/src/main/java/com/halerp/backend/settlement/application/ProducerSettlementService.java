package com.halerp.backend.settlement.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.financial.application.FinancialLedgerService;
import com.halerp.backend.financial.application.FinancialReversalConflictException;
import com.halerp.backend.financial.domain.FinancialMovementType;
import com.halerp.backend.financial.domain.FinancialPartyType;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.BusinessMode;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.application.ProducerNotFoundException;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.receiving.application.InactiveMasterDataException;
import com.halerp.backend.receiving.application.TenantBoundaryViolationException;
import com.halerp.backend.sale.domain.SaleItemLotAllocation;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.sale.persistence.SaleItemLotAllocationRepository;
import com.halerp.backend.settlement.api.dto.*;
import com.halerp.backend.settlement.domain.*;
import com.halerp.backend.settlement.persistence.*;
import com.halerp.backend.shared.security.AccessControlService;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/**
 * Producer consignment settlement (icmal): turns eligible physical consignment sale portions (an
 * existing {@code SaleItemLotAllocation} filtered to CONSIGNMENT-acquisition lots - see
 * {@code ProducerSettlementLineRepository#findEligibleAllocationIds}) into a frozen gross-proceeds/
 * commission/deductions/net-payable snapshot, and posts the net payable to the existing financial
 * ledger only at confirmation. Never creates a purchase payable, never posts twice for the same
 * settlement (the existing {@code uk_financial_movements_source} constraint gives this for free),
 * and never lets the same physical sale portion be claimed by two settlements (the database-level
 * {@code uk_producer_settlement_lines_allocation_active} partial unique index gives this for free,
 * regardless of read-time races between concurrent recalculations).
 */
@Service
public class ProducerSettlementService {
    private final ProducerConsignmentSettlementRepository settlements;
    private final ProducerSettlementLineRepository lines;
    private final SettlementDeductionRepository deductions;
    private final SaleItemLotAllocationRepository allocationRepository;
    private final SaleRepository saleRepository;
    private final BranchRepository branchRepository;
    private final ProducerRepository producerRepository;
    private final FinancialLedgerService financialLedgerService;
    private final AuditService auditService;
    private final CurrentUser currentUser;
    private final AccessControlService accessControl;
    private final EntityManager entityManager;

    public ProducerSettlementService(ProducerConsignmentSettlementRepository settlements,
            ProducerSettlementLineRepository lines, SettlementDeductionRepository deductions,
            SaleItemLotAllocationRepository allocationRepository, SaleRepository saleRepository,
            BranchRepository branchRepository,
            ProducerRepository producerRepository, FinancialLedgerService financialLedgerService,
            AuditService auditService, CurrentUser currentUser, AccessControlService accessControl,
            EntityManager entityManager) {
        this.settlements = settlements;
        this.lines = lines;
        this.deductions = deductions;
        this.allocationRepository = allocationRepository;
        this.saleRepository = saleRepository;
        this.branchRepository = branchRepository;
        this.producerRepository = producerRepository;
        this.financialLedgerService = financialLedgerService;
        this.auditService = auditService;
        this.currentUser = currentUser;
        this.accessControl = accessControl;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public List<EligibleConsignmentSalePortionResponse> findEligible(UUID branchId, UUID producerId, LocalDate cutoffDate) {
        Branch branch = branchRepository.findById(branchId).orElseThrow(() -> new BranchNotFoundException(branchId));
        requireBranchAccess(branch);
        UUID organizationId = branch.getCompany().getOrganization().getId();
        loadProducer(producerId, organizationId);
        List<UUID> ids = lines.findEligibleAllocationIds(organizationId, branchId, producerId, cutoffDate);
        if (ids.isEmpty()) return List.of();
        return allocationRepository.findAllByIdIn(ids).stream().map(EligibleConsignmentSalePortionResponse::from).toList();
    }

    @Transactional
    public ProducerSettlementResponse createDraft(UUID branchId, CreateProducerSettlementRequest request) {
        Branch branch = branchRepository.findByIdForUpdate(branchId).orElseThrow(() -> new BranchNotFoundException(branchId));
        requireBranchAccess(branch);
        validateActiveHierarchy(branch);
        branch.requireAllowed(BusinessMode.COMMISSION_AGENT);
        Producer producer = loadProducer(request.producerId(), branch.getCompany().getOrganization().getId());
        AppUser actor = entityManager.getReference(AppUser.class, currentUser.userId());
        ProducerConsignmentSettlement settlement;
        try {
            settlement = new ProducerConsignmentSettlement(branch.getCompany().getOrganization(),
                    branch.getCompany(), branch, producer, request.cutoffDate(), request.commissionRatePercent(),
                    request.commissionFixedAmount(), request.notes(), actor);
        } catch (IllegalArgumentException exception) {
            throw new InvalidProducerSettlementStateException(exception.getMessage());
        }
        settlements.saveAndFlush(settlement);
        auditService.record(settlement.getOrganization().getId(), branchId, AuditEntityType.PRODUCER_CONSIGNMENT_SETTLEMENT,
                settlement.getId(), AuditAction.CREATE, Map.of("settlementNumber", settlement.getSettlementNumber()));
        recalculateLinesAndTotals(settlement);
        return toResponse(settlement);
    }

    @Transactional
    public ProducerSettlementResponse updateDraftAndRecalculate(UUID id, UpdateProducerSettlementDraftRequest request) {
        ProducerConsignmentSettlement settlement = getForUpdate(id);
        requireSettlementAccess(settlement);
        requireDraft(settlement, "edited");
        List<String> changedFields = changedDraftFields(settlement, request);
        try {
            settlement.updateDraftInputs(request.cutoffDate(), request.commissionRatePercent(), request.commissionFixedAmount(),
                    request.notes());
        } catch (IllegalArgumentException exception) {
            throw new InvalidProducerSettlementStateException(exception.getMessage());
        }
        settlements.saveAndFlush(settlement);
        recalculateLinesAndTotals(settlement);
        auditDraftChange(settlement, changedFields);
        return toResponse(settlement);
    }

    @Transactional
    public ProducerSettlementResponse recalculate(UUID id) {
        ProducerConsignmentSettlement settlement = getForUpdate(id);
        requireSettlementAccess(settlement);
        requireDraft(settlement, "recalculated");
        recalculateLinesAndTotals(settlement);
        auditDraftChange(settlement, List.of("calculation"));
        return toResponse(settlement);
    }

    @Transactional
    public ProducerSettlementResponse addDeduction(UUID id, AddSettlementDeductionRequest request) {
        ProducerConsignmentSettlement settlement = getForUpdate(id);
        requireSettlementAccess(settlement);
        requireDraft(settlement, "given a new deduction");
        SettlementDeduction deduction;
        try {
            deduction = new SettlementDeduction(settlement, request.category(), request.description(), request.amount());
        } catch (IllegalArgumentException exception) {
            throw new InvalidProducerSettlementStateException(exception.getMessage());
        }
        deductions.saveAndFlush(deduction);
        recalculateTotalsOnly(settlement);
        auditService.record(settlement.getOrganization().getId(), settlement.getBranch().getId(),
                AuditEntityType.PRODUCER_CONSIGNMENT_SETTLEMENT, settlement.getId(), AuditAction.UPDATE,
                Map.of("settlementNumber", settlement.getSettlementNumber(), "entityId", deduction.getId(),
                        "changedFields", List.of("deductions"), "grossProceedsAmount", settlement.getGrossProceedsAmount(),
                        "commissionAmount", settlement.getCommissionAmount(), "netPayableAmount", settlement.getNetPayableAmount()));
        return toResponse(settlement);
    }

    @Transactional
    public ProducerSettlementResponse removeDeduction(UUID id, UUID deductionId) {
        ProducerConsignmentSettlement settlement = getForUpdate(id);
        requireSettlementAccess(settlement);
        requireDraft(settlement, "have a deduction removed");
        SettlementDeduction deduction = deductions.findByIdAndSettlement_Id(deductionId, id)
                .orElseThrow(() -> new InvalidProducerSettlementStateException("Deduction not found on this settlement"));
        deductions.delete(deduction);
        deductions.flush();
        recalculateTotalsOnly(settlement);
        auditService.record(settlement.getOrganization().getId(), settlement.getBranch().getId(),
                AuditEntityType.PRODUCER_CONSIGNMENT_SETTLEMENT, settlement.getId(), AuditAction.UPDATE,
                Map.of("settlementNumber", settlement.getSettlementNumber(), "entityId", deductionId,
                        "changedFields", List.of("deductions"), "grossProceedsAmount", settlement.getGrossProceedsAmount(),
                        "commissionAmount", settlement.getCommissionAmount(), "netPayableAmount", settlement.getNetPayableAmount()));
        return toResponse(settlement);
    }

    @Transactional
    public ProducerSettlementResponse confirm(UUID id) {
        List<UUID> candidateSaleIds = lines.findActiveSaleIdsBySettlementId(id);
        List<Sale> lockedSales = candidateSaleIds.isEmpty() ? List.of()
                : saleRepository.findAllByIdForUpdateOrderById(candidateSaleIds);
        ProducerConsignmentSettlement settlement = getForUpdate(id);
        requireSettlementAccess(settlement);
        if (settlement.getStatus() == ProducerSettlementStatus.CONFIRMED) return toResponse(settlement);
        requireDraft(settlement, "confirmed");
        validateLockedSaleClaims(settlement, candidateSaleIds, lockedSales);
        if (settlement.getGrossProceedsAmount().signum() <= 0) {
            throw new InvalidProducerSettlementStateException(
                    "A settlement with no attributable gross proceeds cannot be confirmed");
        }
        if (settlement.getNetPayableAmount().signum() <= 0) {
            throw new InvalidProducerSettlementStateException(
                    "A settlement with a zero or negative net payable cannot be confirmed");
        }
        AppUser actor = entityManager.getReference(AppUser.class, currentUser.userId());
        Instant now = Instant.now();
        settlement.confirm(actor, now);
        settlements.saveAndFlush(settlement);
        try {
            financialLedgerService.recordMovement(settlement.getOrganization().getId(), FinancialPartyType.PRODUCER,
                    settlement.getProducer().getId(), FinancialMovementType.PRODUCER_SETTLEMENT,
                    settlement.getNetPayableAmount(), settlement.getCutoffDate(), "PRODUCER_SETTLEMENT", settlement.getId(),
                    "Producer consignment settlement " + settlement.getSettlementNumber());
        } catch (DataIntegrityViolationException exception) {
            throw ProducerSettlementConflictException.confirmation();
        }
        auditService.record(settlement.getOrganization().getId(), settlement.getBranch().getId(),
                AuditEntityType.PRODUCER_CONSIGNMENT_SETTLEMENT, settlement.getId(), AuditAction.CONFIRM,
                Map.of("settlementNumber", settlement.getSettlementNumber(), "netPayableAmount", settlement.getNetPayableAmount(),
                        "grossProceedsAmount", settlement.getGrossProceedsAmount(), "commissionAmount", settlement.getCommissionAmount()));
        return toResponse(settlement);
    }

    @Transactional
    public ProducerSettlementResponse reverse(UUID id, ReverseProducerSettlementRequest request) {
        ProducerConsignmentSettlement settlement = getForUpdate(id);
        requireSettlementAccess(settlement);
        if (settlement.getStatus() == ProducerSettlementStatus.REVERSED) return toResponse(settlement);
        if (settlement.getStatus() != ProducerSettlementStatus.CONFIRMED
                && settlement.getStatus() != ProducerSettlementStatus.NEEDS_REVIEW) {
            throw new InvalidProducerSettlementStateException("Only a CONFIRMED or NEEDS_REVIEW settlement can be reversed");
        }
        AppUser actor = entityManager.getReference(AppUser.class, currentUser.userId());
        Instant now = Instant.now();
        settlement.reverse(actor, now, request.reason());
        settlements.saveAndFlush(settlement);
        List<ProducerSettlementLine> activeLines = lines.findAllBySettlement_IdOrderByCreatedAtAsc(id).stream()
                .filter(ProducerSettlementLine::isActive).toList();
        activeLines.forEach(ProducerSettlementLine::deactivate);
        lines.saveAll(activeLines);
        try {
            financialLedgerService.reverseMovement(settlement.getOrganization().getId(), FinancialPartyType.PRODUCER,
                    settlement.getProducer().getId(), FinancialMovementType.PRODUCER_SETTLEMENT,
                    FinancialMovementType.PRODUCER_SETTLEMENT_REVERSAL, "PRODUCER_SETTLEMENT", settlement.getId(),
                    now.atZone(ZoneId.systemDefault()).toLocalDate(),
                    "Producer settlement reversal " + settlement.getSettlementNumber() + ": " + request.reason());
        } catch (DataIntegrityViolationException | FinancialReversalConflictException exception) {
            throw ProducerSettlementConflictException.reversal();
        }
        auditService.record(settlement.getOrganization().getId(), settlement.getBranch().getId(),
                AuditEntityType.PRODUCER_CONSIGNMENT_SETTLEMENT, settlement.getId(), AuditAction.REVERSE,
                Map.of("settlementNumber", settlement.getSettlementNumber()));
        return toResponse(settlement);
    }

    /**
     * Called from {@code SaleService#cancel} when a COMPLETED sale is cancelled: any CONFIRMED
     * settlement whose lines reference one of its allocations is flagged NEEDS_REVIEW rather than
     * silently corrected - the already-posted producer payable may or may not still be warranted,
     * and this phase implements no automatic compensating correction. A DRAFT settlement needs no
     * DRAFT settlements are recalculated immediately while the cancelling sale lock is still held,
     * so a stale claim cannot later be confirmed as payable.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void flagForCancelledAllocations(Set<UUID> saleItemLotAllocationIds, String reason) {
        if (saleItemLotAllocationIds.isEmpty()) return;
        List<UUID> settlementIds = lines.findAllBySaleItemLotAllocation_IdInAndActiveTrue(saleItemLotAllocationIds).stream()
                .map(line -> line.getSettlement().getId()).distinct().sorted().toList();
        for (UUID settlementId : settlementIds) {
            settlements.findForUpdate(settlementId, currentUser.organizationId()).ifPresent(settlement -> {
                if (settlement.getStatus() == ProducerSettlementStatus.DRAFT) {
                    recalculateLinesAndTotals(settlement);
                    auditDraftChange(settlement, List.of("saleEligibility", "calculation"));
                } else if (settlement.getStatus() == ProducerSettlementStatus.CONFIRMED) {
                    settlement.flagNeedsReview(reason, Instant.now());
                    settlements.saveAndFlush(settlement);
                    auditService.record(settlement.getOrganization().getId(), settlement.getBranch().getId(),
                            AuditEntityType.PRODUCER_CONSIGNMENT_SETTLEMENT, settlement.getId(), AuditAction.UPDATE,
                            Map.of("settlementNumber", settlement.getSettlementNumber(), "fromStatus",
                                    ProducerSettlementStatus.CONFIRMED, "toStatus", ProducerSettlementStatus.NEEDS_REVIEW));
                }
            });
        }
    }

    @Transactional(readOnly = true)
    public ProducerSettlementResponse get(UUID id) {
        ProducerConsignmentSettlement settlement = settlements.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(() -> new ProducerSettlementNotFoundException(id));
        requireSettlementAccess(settlement);
        return toResponse(settlement);
    }

    @Transactional(readOnly = true)
    public List<ProducerSettlementResponse> findByBranch(UUID branchId) {
        Branch branch = branchRepository.findById(branchId).orElseThrow(() -> new BranchNotFoundException(branchId));
        requireBranchAccess(branch);
        return settlements.findAllByOrganizationIdAndBranch_IdOrderByCutoffDateDescCreatedAtDesc(
                        currentUser.organizationId(), branchId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ProducerSettlementResponse> findByProducer(UUID producerId) {
        UUID organizationId = currentUser.organizationId();
        loadProducer(producerId, organizationId);
        return settlements.findAllByOrganizationIdAndProducer_IdOrderByCutoffDateDescCreatedAtDesc(organizationId, producerId)
                .stream().filter(settlement -> accessControl.branch(settlement.getBranch().getId())).map(this::toResponse).toList();
    }

    private void recalculateLinesAndTotals(ProducerConsignmentSettlement settlement) {
        lines.deleteAllBySettlement_Id(settlement.getId());
        List<UUID> eligibleIds = lines.findEligibleAllocationIds(settlement.getOrganization().getId(),
                settlement.getBranch().getId(), settlement.getProducer().getId(), settlement.getCutoffDate());
        List<SaleItemLotAllocation> allocations = eligibleIds.isEmpty() ? List.of() : allocationRepository.findAllByIdIn(eligibleIds);
        List<ProducerSettlementLine> newLines = allocations.stream()
                .map(allocation -> new ProducerSettlementLine(settlement, allocation, allocation.getSaleItem().getUnitPrice()))
                .toList();
        try {
            lines.saveAll(newLines);
            lines.flush();
        } catch (DataIntegrityViolationException exception) {
            throw ProducerSettlementConflictException.recalculation();
        }
        recalculateTotalsOnly(settlement);
    }

    private void recalculateTotalsOnly(ProducerConsignmentSettlement settlement) {
        BigDecimal gross = lines.findAllBySettlement_IdOrderByCreatedAtAsc(settlement.getId()).stream()
                .filter(ProducerSettlementLine::isActive)
                .map(ProducerSettlementLine::getGrossProceedsAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal commission = computeCommission(settlement, gross);
        BigDecimal deductionsTotal = deductions.findAllBySettlement_IdOrderByCreatedAtAsc(settlement.getId()).stream()
                .map(SettlementDeduction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        settlement.applyCalculation(gross, commission, deductionsTotal);
        settlements.saveAndFlush(settlement);
    }

    private static BigDecimal computeCommission(ProducerConsignmentSettlement settlement, BigDecimal gross) {
        if (settlement.getCommissionRatePercent() != null) {
            return gross.multiply(settlement.getCommissionRatePercent())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        }
        if (settlement.getCommissionFixedAmount() != null) {
            return settlement.getCommissionFixedAmount().setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.ZERO.setScale(2);
    }

    private void validateLockedSaleClaims(ProducerConsignmentSettlement settlement, List<UUID> candidateSaleIds,
            List<Sale> lockedSales) {
        List<UUID> authoritativeSaleIds = lines.findActiveSaleIdsBySettlementId(settlement.getId());
        if (!authoritativeSaleIds.equals(candidateSaleIds) || lockedSales.size() != authoritativeSaleIds.size()) {
            throw new ProducerSettlementConflictException(
                    "Producer settlement claims changed while confirmation was being prepared");
        }
        if (authoritativeSaleIds.isEmpty()) {
            throw new InvalidProducerSettlementStateException(
                    "A settlement with no current eligible sale claim cannot be confirmed");
        }
        if (lines.countInvalidActiveClaims(settlement.getId(), settlement.getOrganization().getId(),
                settlement.getBranch().getId(), settlement.getProducer().getId()) != 0) {
            throw new ProducerSettlementConflictException(
                    "Producer settlement contains a claim with invalid producer or lot ownership");
        }
        for (Sale sale : lockedSales) {
            if (!sale.getOrganization().getId().equals(settlement.getOrganization().getId())
                    || !sale.getBranch().getId().equals(settlement.getBranch().getId())) {
                throw new ProducerSettlementConflictException("Producer settlement contains an invalid sale claim");
            }
            if (sale.getStatus() != SaleStatus.COMPLETED) {
                throw new InvalidProducerSettlementStateException(
                        "Producer settlement contains a sale that is no longer eligible");
            }
        }
    }

    private void auditDraftChange(ProducerConsignmentSettlement settlement, List<String> changedFields) {
        auditService.record(settlement.getOrganization().getId(), settlement.getBranch().getId(),
                AuditEntityType.PRODUCER_CONSIGNMENT_SETTLEMENT, settlement.getId(), AuditAction.UPDATE,
                Map.of("settlementNumber", settlement.getSettlementNumber(), "changedFields", changedFields,
                        "lineCount", lines.findAllBySettlement_IdOrderByCreatedAtAsc(settlement.getId()).stream()
                                .filter(ProducerSettlementLine::isActive).count(),
                        "grossProceedsAmount", settlement.getGrossProceedsAmount(),
                        "commissionAmount", settlement.getCommissionAmount(),
                        "netPayableAmount", settlement.getNetPayableAmount()));
    }

    private static List<String> changedDraftFields(ProducerConsignmentSettlement settlement,
            UpdateProducerSettlementDraftRequest request) {
        List<String> changed = new ArrayList<>();
        if (!Objects.equals(settlement.getCutoffDate(), request.cutoffDate())) changed.add("cutoffDate");
        if (!Objects.equals(settlement.getCommissionRatePercent(), request.commissionRatePercent())) changed.add("commissionRatePercent");
        if (!Objects.equals(settlement.getCommissionFixedAmount(), request.commissionFixedAmount())) changed.add("commissionFixedAmount");
        String notes = request.notes() == null || request.notes().isBlank() ? null : request.notes().trim();
        if (!Objects.equals(settlement.getNotes(), notes)) changed.add("notes");
        if (changed.isEmpty()) changed.add("calculation");
        return List.copyOf(changed);
    }

    private ProducerConsignmentSettlement getForUpdate(UUID id) {
        return settlements.findForUpdate(id, currentUser.organizationId())
                .orElseThrow(() -> new ProducerSettlementNotFoundException(id));
    }

    private static void requireDraft(ProducerConsignmentSettlement settlement, String action) {
        if (settlement.getStatus() != ProducerSettlementStatus.DRAFT) {
            throw new InvalidProducerSettlementStateException("Only a DRAFT settlement can be " + action);
        }
    }

    private void requireSettlementAccess(ProducerConsignmentSettlement settlement) {
        if (!settlement.getOrganization().getId().equals(currentUser.organizationId())
                || !accessControl.branch(settlement.getBranch().getId())) {
            throw new AccessDeniedException("Access denied");
        }
    }

    private void requireBranchAccess(Branch branch) {
        if (!branch.getCompany().getOrganization().getId().equals(currentUser.organizationId())
                || !accessControl.branch(branch.getId())) {
            throw new AccessDeniedException("Access denied");
        }
    }

    private static void validateActiveHierarchy(Branch branch) {
        if (!branch.isActive()) throw new InactiveMasterDataException("Branch", branch.getId());
        if (!branch.getCompany().isActive()) throw new InactiveMasterDataException("Company", branch.getCompany().getId());
        if (!branch.getCompany().getOrganization().isActive()) {
            throw new InactiveMasterDataException("Organization", branch.getCompany().getOrganization().getId());
        }
    }

    private Producer loadProducer(UUID id, UUID organizationId) {
        Producer producer = producerRepository.findById(id).orElseThrow(() -> new ProducerNotFoundException(id));
        if (!producer.getOrganization().getId().equals(organizationId)) {
            throw new TenantBoundaryViolationException("Producer does not belong to this organization");
        }
        if (!producer.isActive()) throw new InactiveMasterDataException("Producer", id);
        return producer;
    }

    private ProducerSettlementResponse toResponse(ProducerConsignmentSettlement settlement) {
        List<ProducerSettlementLineResponse> lineResponses = lines.findAllBySettlement_IdOrderByCreatedAtAsc(settlement.getId())
                .stream().map(ProducerSettlementLineResponse::from).toList();
        List<SettlementDeductionResponse> deductionResponses = deductions.findAllBySettlement_IdOrderByCreatedAtAsc(settlement.getId())
                .stream().map(SettlementDeductionResponse::from).toList();
        return ProducerSettlementResponse.from(settlement, lineResponses, deductionResponses);
    }
}
