package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.inventory.domain.Lot;
import com.halerp.backend.inventory.persistence.LotRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Creates and maintains the quantity-aware coverage link between a physical {@link Lot} and a
 * regulatory {@link HksKunye}. Never creates or modifies stock, financial movements, or receipt
 * completion, and never allocates sale quantities. All mutation is serialized by locking the
 * {@code Lot} row first, which already exists for every association attempt (unlike künye
 * discovery in Phase 5A), so no insert-race retry is needed here.
 *
 * <p><strong>Cross-module lock order</strong> with {@code HksKunyeAllocationService}: {@link
 * #release(UUID, ReleaseHksLotAssociationRequest)}/{@link #correct(UUID, CorrectHksLotAssociationRequest)}
 * lock the target {@code HksLotAssociation} row first and the {@code HksKunye} row second.
 * {@code HksKunyeAllocationService.confirm()} locks its own {@code HksKunyeAllocation} row, then the
 * {@code Sale} row, then any relevant {@code HksLotAssociation} row(s) it depends on - it never locks
 * {@code HksKunye}. This keeps the combined order acyclic: whichever of the two services locks a
 * given {@code HksLotAssociation} row first is fully serialized ahead of the other, so a release or
 * downward correction can never observe or invalidate a confirmation's already-recorded physical
 * evidence mid-flight, and vice versa.</p>
 */
@Service
public class HksLotAssociationService {
    private final HksLotAssociationRepository repository;
    private final HksKunyeRepository kunyeRepository;
    private final HksKunyeAllocationRepository kunyeAllocationRepository;
    private final HksKunyeAllocationLotBindingRepository kunyeAllocationBindingRepository;
    private final LotRepository lotRepository;
    private final HksAccountRepository accountRepository;
    private final HksWorkplaceMappingRepository workplaceMappingRepository;
    private final CurrentUser currentUser;
    private final EntityManager entityManager;
    private final AuditService auditService;

    public HksLotAssociationService(HksLotAssociationRepository repository, HksKunyeRepository kunyeRepository,
            HksKunyeAllocationRepository kunyeAllocationRepository,
            HksKunyeAllocationLotBindingRepository kunyeAllocationBindingRepository,
            LotRepository lotRepository, HksAccountRepository accountRepository,
            HksWorkplaceMappingRepository workplaceMappingRepository, CurrentUser currentUser,
            EntityManager entityManager, AuditService auditService) {
        this.repository = repository;
        this.kunyeRepository = kunyeRepository;
        this.kunyeAllocationRepository = kunyeAllocationRepository;
        this.kunyeAllocationBindingRepository = kunyeAllocationBindingRepository;
        this.lotRepository = lotRepository;
        this.accountRepository = accountRepository;
        this.workplaceMappingRepository = workplaceMappingRepository;
        this.currentUser = currentUser;
        this.entityManager = entityManager;
        this.auditService = auditService;
    }

    @Transactional
    public HksLotAssociationResponse create(UUID accountId, CreateHksLotAssociationRequest request) {
        UUID organizationId = currentUser.organizationId();
        HksAccount account = accountRepository.findByIdAndOrganizationId(accountId, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        HksKunye kunye = kunyeRepository.findByIdAndOrganizationId(request.kunyeId(), organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        if (!kunye.getAccount().getId().equals(accountId)) throw new HksResourceNotFoundException();
        Lot lot = lotRepository.findForUpdate(request.lotId(), organizationId).orElseThrow(HksResourceNotFoundException::new);
        requireWorkplaceCoverage(organizationId, accountId, lot);
        requireMatchingUnit(request.unit(), lot);
        if (repository.existsByOrganizationIdAndAccountIdAndKunyeIdAndLotIdAndStatus(
                organizationId, accountId, kunye.getId(), lot.getId(), HksLotAssociationStatus.ACTIVE)) {
            throw new HksConfigurationConflictException("An active association already exists between this künye and lot");
        }
        requireWithinLotCapacity(organizationId, lot, request.quantity(), null);
        AppUser actor = entityManager.getReference(AppUser.class, currentUser.userId());
        HksLotAssociation association = new HksLotAssociation(account.getOrganization(), account, kunye, lot,
                request.quantity(), request.unit(), null, actor);
        try { association = repository.saveAndFlush(association); }
        catch (DataIntegrityViolationException exception) {
            throw new HksConfigurationConflictException("This künye/lot association already exists");
        }
        audit(organizationId, lot.getBranch().getId(), association.getId(), AuditAction.CREATE, association, null);
        return response(association);
    }

    @Transactional
    public HksLotAssociationResponse release(UUID id, ReleaseHksLotAssociationRequest request) {
        UUID organizationId = currentUser.organizationId();
        HksLotAssociation association = repository.findForUpdate(id, organizationId).orElseThrow(HksResourceNotFoundException::new);
        // Lock the künye too (Phase 5C's reserve() locks the same künye row before computing
        // capacity), so releasing coverage can never race a concurrent regulatory allocation into
        // an over-allocated state: whichever operation acquires this lock first is fully applied
        // before the other reads künye-wide capacity.
        HksKunye kunye = kunyeRepository.findForUpdate(association.getKunye().getId(), organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        requireCapacityStillCoversOccupiedAllocations(organizationId, kunye, association.getAssociatedQuantity());
        AppUser actor = entityManager.getReference(AppUser.class, currentUser.userId());
        association.release(actor, request.reason(), Instant.now());
        repository.saveAndFlush(association);
        audit(organizationId, association.getLot().getBranch().getId(), association.getId(), AuditAction.CANCEL, association, null);
        return response(association);
    }

    @Transactional
    public HksLotAssociationResponse correct(UUID id, CorrectHksLotAssociationRequest request) {
        UUID organizationId = currentUser.organizationId();
        HksLotAssociation previous = repository.findForUpdate(id, organizationId).orElseThrow(HksResourceNotFoundException::new);
        Lot lot = lotRepository.findForUpdate(previous.getLot().getId(), organizationId).orElseThrow(HksResourceNotFoundException::new);
        requireMatchingUnit(request.unit(), lot);
        requireWithinLotCapacity(organizationId, lot, request.quantity(), previous.getId());
        // Same cross-phase safeguard as release(): a downward correction reduces this künye's
        // active coverage just like a release does, so it must not silently drop below whatever
        // Phase 5C has already allocated against this künye.
        HksKunye kunye = kunyeRepository.findForUpdate(previous.getKunye().getId(), organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        BigDecimal reduction = previous.getAssociatedQuantity().subtract(request.quantity());
        if (reduction.signum() > 0) {
            requireCapacityStillCoversOccupiedAllocations(organizationId, kunye, reduction);
            requireNewQuantityStillCoversConfirmedBindingsForThisLot(organizationId, previous, request.quantity());
        }
        AppUser actor = entityManager.getReference(AppUser.class, currentUser.userId());
        previous.supersedeWithCorrection(actor, request.reason(), Instant.now());
        HksLotAssociation corrected = new HksLotAssociation(previous.getOrganization(), previous.getAccount(),
                previous.getKunye(), lot, request.quantity(), request.unit(), previous, actor);
        try {
            repository.saveAndFlush(previous);
            corrected = repository.saveAndFlush(corrected);
        } catch (DataIntegrityViolationException exception) {
            throw new HksConfigurationConflictException("This correction conflicts with an existing association");
        }
        audit(organizationId, lot.getBranch().getId(), previous.getId(), AuditAction.REVERSE, previous, null);
        audit(organizationId, lot.getBranch().getId(), corrected.getId(), AuditAction.CREATE, corrected, previous.getId());
        return response(corrected);
    }

    @Transactional(readOnly = true)
    public List<HksLotAssociationResponse> findAllByKunye(UUID kunyeId) {
        UUID organizationId = currentUser.organizationId();
        if (kunyeRepository.findByIdAndOrganizationId(kunyeId, organizationId).isEmpty()) throw new HksResourceNotFoundException();
        return repository.findAllByOrganizationIdAndKunyeIdOrderByCreatedAtDesc(organizationId, kunyeId)
                .stream().map(HksLotAssociationService::response).toList();
    }

    @Transactional(readOnly = true)
    public List<HksLotAssociationResponse> findAllByLot(UUID lotId) {
        UUID organizationId = currentUser.organizationId();
        if (lotRepository.findByIdAndOrganizationId(lotId, organizationId).isEmpty()) throw new HksResourceNotFoundException();
        return repository.findAllByOrganizationIdAndLotIdOrderByCreatedAtDesc(organizationId, lotId)
                .stream().map(HksLotAssociationService::response).toList();
    }

    private void requireWorkplaceCoverage(UUID organizationId, UUID accountId, Lot lot) {
        if (!workplaceMappingRepository.existsByOrganizationIdAndAccountIdAndBranchIdAndActiveTrue(
                organizationId, accountId, lot.getBranch().getId())) {
            throw new HksInvalidRequestException("No active HKS workplace mapping links this account to the lot's branch");
        }
    }

    private void requireMatchingUnit(UnitOfMeasure requested, Lot lot) {
        if (requested != lot.getUnit()) {
            throw new HksInvalidRequestException("Association unit " + requested + " does not match the lot's physical unit "
                    + lot.getUnit() + "; unit conversion is not supported");
        }
    }

    private void requireWithinLotCapacity(UUID organizationId, Lot lot, BigDecimal additionalQuantity, UUID excludeAssociationId) {
        BigDecimal existingActive = repository.sumActiveQuantityForLot(organizationId, lot.getId(), excludeAssociationId);
        BigDecimal projected = existingActive.add(additionalQuantity);
        if (projected.compareTo(lot.getReceivedQuantity()) > 0) {
            throw new HksInvalidRequestException(
                    "Associated quantity would exceed the lot's physical received quantity");
        }
    }

    /**
     * Recomputes this künye's provable capacity as if {@code activeQuantityBeingRemoved} were
     * already removed from its active lot coverage, and rejects the release/correction if that
     * would drop capacity below what Phase 5C's HksKunyeAllocation has already reserved/confirmed
     * against this künye. Must be called only while holding the künye's pessimistic lock.
     */
    private void requireCapacityStillCoversOccupiedAllocations(UUID organizationId, HksKunye kunye,
            BigDecimal activeQuantityBeingRemoved) {
        BigDecimal remainingActiveSum = repository.sumActiveQuantityForKunye(organizationId, kunye.getId())
                .subtract(activeQuantityBeingRemoved);
        BigDecimal projectedCapacity = kunye.getInitialQuantity() == null
                ? remainingActiveSum
                : remainingActiveSum.min(kunye.getInitialQuantity());
        BigDecimal occupied = kunyeAllocationRepository.sumOccupyingQuantityForKunye(
                organizationId, kunye.getAccount().getId(), kunye.getId());
        if (occupied.compareTo(projectedCapacity) > 0) {
            throw new HksConfigurationConflictException(
                    "Releasing or correcting this association would drop the künye's provable capacity "
                            + "below its already-occupied regulatory allocations");
        }
    }

    /**
     * Phase 5D cross-phase check: a downward correction must never leave an ACTIVE association
     * asserting <em>less</em> quantity than what has already been permanently CONFIRMED against it
     * for this exact künye/lot pair (see {@code HksKunyeAllocationLotBindingRepository
     * #sumBoundQuantityForKunyeAndLot}). This is intentionally asymmetric with {@code release()},
     * which is allowed to drop coverage to zero unconditionally: a RELEASED row makes no ongoing
     * claim at all, so it can never contradict history, whereas a corrected row remains ACTIVE and
     * would otherwise assert a smaller ceiling than the amount already proven against it - an
     * internally-contradictory live record, not merely a historical one. Existing bindings are
     * never touched or invalidated either way; this only blocks the correction itself.
     */
    private void requireNewQuantityStillCoversConfirmedBindingsForThisLot(UUID organizationId,
            HksLotAssociation previous, BigDecimal newQuantity) {
        BigDecimal alreadyConfirmedBound = kunyeAllocationBindingRepository.sumBoundQuantityForKunyeAndLot(
                organizationId, previous.getKunye().getId(), previous.getLot().getId());
        if (newQuantity.compareTo(alreadyConfirmedBound) < 0) {
            throw new HksConfigurationConflictException(
                    "This correction would reduce the association below physical evidence already "
                            + "confirmed against this exact künye/lot pair");
        }
    }

    private void audit(UUID organizationId, UUID branchId, UUID associationId, AuditAction action,
                       HksLotAssociation association, UUID correctsAssociationId) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("lotId", association.getLot().getId());
        metadata.put("kunyeId", association.getKunye().getId());
        metadata.put("associationStatus", association.getStatus());
        if (action == AuditAction.CREATE) {
            metadata.put("quantity", association.getAssociatedQuantity());
            metadata.put("unit", association.getAssociatedUnit());
        }
        if (association.getReleaseReason() != null) metadata.put("releaseReason", association.getReleaseReason());
        if (correctsAssociationId != null) metadata.put("correctsAssociationId", correctsAssociationId);
        auditService.record(organizationId, branchId, AuditEntityType.HKS_LOT_ASSOCIATION, associationId, action, metadata);
    }

    private static HksLotAssociationResponse response(HksLotAssociation association) {
        return new HksLotAssociationResponse(association.getId(), association.getOrganization().getId(),
                association.getAccount().getId(), association.getKunye().getId(), association.getLot().getId(),
                association.getAssociatedQuantity(), association.getAssociatedUnit(), association.getStatus(),
                association.getCorrects() == null ? null : association.getCorrects().getId(),
                association.getReleasedAt(), association.getReleasedBy() == null ? null : association.getReleasedBy().getId(),
                association.getReleaseReason(), association.getCreatedBy().getId(),
                association.getCreatedAt(), association.getUpdatedAt());
    }
}
