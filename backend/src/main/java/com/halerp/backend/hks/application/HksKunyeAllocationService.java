package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleItem;
import com.halerp.backend.sale.domain.SaleItemLotAllocation;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleItemLotAllocationRepository;
import com.halerp.backend.sale.persistence.SaleItemRepository;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Reserves, confirms, releases and reverses regulatory quantity allocations of a {@link SaleItem}
 * against an {@link HksKunye}. Never creates or modifies stock, {@code SaleItemLotAllocation}, or
 * financial movements, and never calls {@code SaleService} - it is a fully decoupled regulatory
 * bookkeeping layer that reads the sale's current status but never mutates it and never triggers
 * physical allocation.
 *
 * <p>The künye row itself is the shared resource locked for every mutation (not the physical
 * {@code Lot}), because one künye's capacity is derived across every lot it is associated with -
 * locking a single lot would not prevent concurrent over-allocation through a different lot
 * covered by the same künye.</p>
 *
 * <p><strong>Cross-module lock order</strong> (with {@code HksLotAssociationService}, whose
 * {@code release()}/{@code correct()} also mutate {@code HksLotAssociation} rows this service reads
 * at confirmation time): this service's own {@code HksKunyeAllocation} row is always locked first,
 * then (in {@link #confirm(UUID)}/{@link #reverse(UUID, ReverseHksKunyeAllocationRequest)}) the
 * {@code Sale} row, then - only in {@link #confirm(UUID)} - any relevant {@code HksLotAssociation}
 * row(s), locked in ascending-id order. {@code HksLotAssociationService} locks a single
 * {@code HksLotAssociation} row first and then the {@code HksKunye} row; since neither service ever
 * locks {@code HksKunye} and {@code HksKunyeAllocation}/{@code Sale} in the same transaction, the
 * combined order {@code HksKunyeAllocation < Sale < HksLotAssociation < HksKunye} is acyclic and
 * therefore deadlock-free. See {@link #allocatePhysicalBindings} for why {@code confirm()} needs the
 * {@code HksLotAssociation} lock at all.</p>
 */
@Service
public class HksKunyeAllocationService {
    private final HksKunyeAllocationRepository repository;
    private final HksKunyeRepository kunyeRepository;
    private final HksLotAssociationRepository lotAssociationRepository;
    private final HksAccountRepository accountRepository;
    private final HksWorkplaceMappingRepository workplaceMappingRepository;
    private final SaleItemRepository saleItemRepository;
    private final SaleItemLotAllocationRepository saleItemLotAllocationRepository;
    private final HksKunyeAllocationLotBindingRepository bindingRepository;
    private final SaleRepository saleRepository;
    private final HksRusumCalculationService rusumCalculation;
    private final CurrentUser currentUser;
    private final EntityManager entityManager;
    private final AuditService auditService;

    public HksKunyeAllocationService(HksKunyeAllocationRepository repository, HksKunyeRepository kunyeRepository,
            HksLotAssociationRepository lotAssociationRepository, HksAccountRepository accountRepository,
            HksWorkplaceMappingRepository workplaceMappingRepository, SaleItemRepository saleItemRepository,
            SaleItemLotAllocationRepository saleItemLotAllocationRepository,
            HksKunyeAllocationLotBindingRepository bindingRepository, SaleRepository saleRepository,
            HksRusumCalculationService rusumCalculation,
            CurrentUser currentUser, EntityManager entityManager, AuditService auditService) {
        this.repository = repository;
        this.kunyeRepository = kunyeRepository;
        this.lotAssociationRepository = lotAssociationRepository;
        this.accountRepository = accountRepository;
        this.workplaceMappingRepository = workplaceMappingRepository;
        this.saleItemRepository = saleItemRepository;
        this.saleItemLotAllocationRepository = saleItemLotAllocationRepository;
        this.bindingRepository = bindingRepository;
        this.saleRepository = saleRepository;
        this.rusumCalculation = rusumCalculation;
        this.currentUser = currentUser;
        this.entityManager = entityManager;
        this.auditService = auditService;
    }

    @Transactional
    public HksKunyeAllocationResponse reserve(UUID accountId, CreateHksKunyeAllocationRequest request) {
        UUID organizationId = currentUser.organizationId();
        HksAccount account = accountRepository.findByIdAndOrganizationId(accountId, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        SaleItem saleItem = saleItemRepository.findByIdAndSale_Organization_Id(request.saleItemId(), organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        if (saleItem.getSale().getStatus() == SaleStatus.CANCELLED) {
            throw new HksInvalidRequestException("Cannot allocate regulatory quantity against a cancelled sale");
        }
        // Lock the künye - the resource shared across every lot it is associated with - before
        // reading or reasoning about its capacity, per the Phase 5C concurrency discipline.
        HksKunye kunye = kunyeRepository.findForUpdate(request.kunyeId(), organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        if (!kunye.getAccount().getId().equals(accountId)) throw new HksResourceNotFoundException();
        requireWorkplaceCoverage(organizationId, accountId, saleItem.getSale().getBranch().getId());
        requireMatchingUnit(request.unit(), saleItem);

        Optional<HksKunyeAllocation> existing = repository.findOccupyingByOrganizationIdAndAccountIdAndKunyeIdAndSaleItemId(
                organizationId, accountId, kunye.getId(), saleItem.getId());
        if (existing.isPresent()) {
            HksKunyeAllocation current = existing.get();
            if (current.getAllocatedQuantity().compareTo(request.quantity()) == 0 && current.getAllocatedUnit() == request.unit()) {
                return response(current);
            }
            throw new HksConfigurationConflictException(
                    "An active allocation already exists between this sale item and künye with different terms");
        }

        BigDecimal capacity = provableCapacity(organizationId, kunye);
        if (capacity.signum() <= 0) {
            throw new HksInvalidRequestException(
                    "No provable regulatory capacity evidence exists for this künye; allocation is blocked");
        }
        BigDecimal occupied = repository.sumOccupyingQuantityForKunye(organizationId, accountId, kunye.getId());
        if (occupied.add(request.quantity()).compareTo(capacity) > 0) {
            throw new HksInvalidRequestException("Allocation would exceed this künye's locally provable regulatory capacity");
        }

        AppUser actor = entityManager.getReference(AppUser.class, currentUser.userId());
        HksKunyeAllocation allocation = new HksKunyeAllocation(account.getOrganization(), account, saleItem, kunye,
                request.quantity(), request.unit(), actor);
        try { allocation = repository.saveAndFlush(allocation); }
        catch (DataIntegrityViolationException exception) {
            throw new HksConfigurationConflictException("This sale item/künye allocation already exists");
        }
        audit(organizationId, saleItem.getSale().getBranch().getId(), allocation, AuditAction.CREATE);
        return response(allocation);
    }

    @Transactional
    public HksKunyeAllocationResponse confirm(UUID id) {
        UUID organizationId = currentUser.organizationId();
        HksKunyeAllocation allocation = repository.findForUpdate(id, organizationId).orElseThrow(HksResourceNotFoundException::new);
        // Lock the sale row itself (SaleService.complete()/cancel() do the same) so a concurrent
        // cancellation cannot race an unlocked status read here: confirmation can never silently
        // diverge from the sale's true, currently-committed lifecycle state.
        Sale sale = saleRepository.findByIdForUpdate(allocation.getSaleItem().getSale().getId())
                .orElseThrow(HksResourceNotFoundException::new);
        if (sale.getStatus() != SaleStatus.COMPLETED) {
            throw new HksInvalidRequestException("The underlying sale must be completed before its regulatory allocation can be confirmed");
        }
        List<HksKunyeAllocationLotBinding> bindings = allocatePhysicalBindings(organizationId, allocation);
        allocation.confirm(Instant.now());
        repository.saveAndFlush(allocation);
        bindingRepository.saveAll(bindings);
        audit(organizationId, sale.getBranch().getId(), allocation, AuditAction.CONFIRM);
        return response(allocation);
    }

    @Transactional
    public HksKunyeAllocationResponse release(UUID id, ReleaseHksKunyeAllocationRequest request) {
        UUID organizationId = currentUser.organizationId();
        HksKunyeAllocation allocation = repository.findForUpdate(id, organizationId).orElseThrow(HksResourceNotFoundException::new);
        AppUser actor = entityManager.getReference(AppUser.class, currentUser.userId());
        allocation.release(actor, request.reason(), Instant.now());
        repository.saveAndFlush(allocation);
        audit(organizationId, allocation.getSaleItem().getSale().getBranch().getId(), allocation, AuditAction.CANCEL);
        return response(allocation);
    }

    @Transactional
    public HksKunyeAllocationResponse reverse(UUID id, ReverseHksKunyeAllocationRequest request) {
        UUID organizationId = currentUser.organizationId();
        HksKunyeAllocation allocation = repository.findForUpdate(id, organizationId).orElseThrow(HksResourceNotFoundException::new);
        // Lock the sale row itself, same as confirm() above, and never automatically: reversal only
        // ever follows an actual, already-committed sale cancellation, checked against a locked
        // read - it is never triggered by a Phase 4 HksNotification outcome (including
        // UNKNOWN_OUTCOME), since nothing in this service subscribes to notification state.
        Sale sale = saleRepository.findByIdForUpdate(allocation.getSaleItem().getSale().getId())
                .orElseThrow(HksResourceNotFoundException::new);
        if (sale.getStatus() != SaleStatus.CANCELLED) {
            throw new HksInvalidRequestException("Reversal requires the underlying sale to be cancelled");
        }
        AppUser actor = entityManager.getReference(AppUser.class, currentUser.userId());
        Instant now = Instant.now();
        allocation.reverse(actor, request.reason(), now);
        repository.saveAndFlush(allocation);
        // Phase 5E: a cancelled sale must not leave an active, unsupported local rüsum assessment.
        // This never re-derives or overwrites the original calculation snapshot - only its status.
        rusumCalculation.reverseForAllocation(organizationId, allocation.getId(), request.reason(), now);
        audit(organizationId, sale.getBranch().getId(), allocation, AuditAction.REVERSE);
        return response(allocation);
    }

    @Transactional(readOnly = true)
    public List<HksKunyeAllocationResponse> findAllByKunye(UUID kunyeId) {
        UUID organizationId = currentUser.organizationId();
        if (kunyeRepository.findByIdAndOrganizationId(kunyeId, organizationId).isEmpty()) throw new HksResourceNotFoundException();
        return repository.findAllByOrganizationIdAndKunyeIdOrderByCreatedAtDesc(organizationId, kunyeId)
                .stream().map(HksKunyeAllocationService::response).toList();
    }

    @Transactional(readOnly = true)
    public List<HksKunyeAllocationResponse> findAllBySaleItem(UUID saleItemId) {
        UUID organizationId = currentUser.organizationId();
        if (saleItemRepository.findByIdAndSale_Organization_Id(saleItemId, organizationId).isEmpty()) throw new HksResourceNotFoundException();
        return repository.findAllByOrganizationIdAndSaleItemIdOrderByCreatedAtDesc(organizationId, saleItemId)
                .stream().map(HksKunyeAllocationService::response).toList();
    }

    private void requireWorkplaceCoverage(UUID organizationId, UUID accountId, UUID branchId) {
        if (!workplaceMappingRepository.existsByOrganizationIdAndAccountIdAndBranchIdAndActiveTrue(organizationId, accountId, branchId)) {
            throw new HksInvalidRequestException("No active HKS workplace mapping links this account to the sale's branch");
        }
    }

    private void requireMatchingUnit(UnitOfMeasure requested, SaleItem saleItem) {
        if (requested != saleItem.getUnit()) {
            throw new HksInvalidRequestException("Allocation unit " + requested + " does not match the sale item's unit "
                    + saleItem.getUnit() + "; unit conversion is not supported");
        }
    }

    /**
     * Never trusts {@code HksKunye.initialQuantity} alone as a live balance: the ceiling is the
     * lesser of the remote declared quantity (when ever observed) and the physical evidence
     * actually on hand across every lot associated with this künye. Zero physical evidence means
     * zero provable capacity, not unlimited capacity.
     */
    private BigDecimal provableCapacity(UUID organizationId, HksKunye kunye) {
        BigDecimal fromAssociations = lotAssociationRepository.sumActiveQuantityForKunye(organizationId, kunye.getId());
        if (kunye.getInitialQuantity() == null) return fromAssociations;
        return fromAssociations.min(kunye.getInitialQuantity());
    }

    /**
     * A RESERVED allocation is only intent; confirmation is the point where it must be verified
     * against what {@code SaleService.complete()} actually drew from physical lots, and where that
     * proof is made permanent as {@link HksKunyeAllocationLotBinding} rows.
     *
     * <p>A single physical lot may legitimately be ACTIVE-associated with more than one künye
     * (many-to-many). Checking only "is this lot eligible" or capping against an aggregate
     * per-sale-item total is <em>not</em> sufficient: two künyes sharing one eligible lot could
     * each independently pass an aggregate check while both claiming the very same delivered
     * quantity (verified by a counterexample: Lot A 10kg eligible for both K1 and K2, Lot B 10kg
     * eligible for neither - confirming K1 for 10kg and then K2 for 10kg passes any per-künye or
     * whole-sale-item aggregate check, yet the same 10kg of Lot A backs both).
     *
     * <p>Nor is "this lot is ACTIVE-associated with this künye" alone sufficient once an association
     * carries its own bounded {@code associatedQuantity}: a künye ACTIVE-associated with only 3kg of
     * a 10kg lot has at most 3kg of provable coverage from that lot, no matter how much of that lot's
     * physical quantity the sale actually drew, and no matter how much <em>other</em>, lot-unrelated
     * capacity that künye holds elsewhere (verified by a counterexample: künye K1 is associated with
     * only 3kg of Lot A and separately with 20kg of Lot B; a sale physically fulfills 10kg entirely
     * from Lot A; K1's künye-wide capacity of 23kg would wrongly let a naive check confirm the full
     * 10kg, when only 3kg of it is actually backed by Lot A evidence). So every draw is capped by
     * <strong>two</strong> independent ceilings: (1) the physical row's own unclaimed quantity
     * (shared across every künye that might draw from it - closes the first counterexample), and (2)
     * this künye's own ACTIVE association quantity for that exact lot, minus whatever this künye has
     * already bound against that lot across any other sale item (closes the second counterexample).
     *
     * <p>This method walks this sale item's physical rows in a fixed, deterministic order (by id),
     * and for each row whose lot has an ACTIVE association with this künye, draws only
     * {@code min(unclaimed row quantity, unclaimed künye/lot association quantity, remaining need)}.
     * If the total drawn this way does not cover the requested quantity, confirmation is rejected
     * rather than approximated. The resulting bindings are immutable evidence: a later
     * release/correction of the {@code HksLotAssociation} that made a row eligible can never
     * retroactively invalidate this confirmation's already-recorded proof, and reversing this
     * allocation later never deletes or rewrites these rows either (see
     * {@link HksKunyeAllocationLotBindingRepository#sumBoundQuantityForPhysicalRow} /
     * {@code #sumBoundQuantityForKunyeAndLot}, both of which stop counting a binding once its
     * allocation is REVERSED without touching the binding row itself).</p>
     *
     * <p><strong>Locking:</strong> every ACTIVE {@code HksLotAssociation} this sale item's physical
     * rows could draw on is looked up once (unlocked), then re-locked one by one via
     * {@code HksLotAssociationRepository.findForUpdate} in ascending-id order - a fixed global order
     * shared by every caller that ever needs more than one such lock, so two confirmations racing
     * over overlapping association sets can never deadlock. Locking closes the exact race this
     * method must not lose to: {@code HksLotAssociationService.release()}/{@code correct()} also
     * lock the association row (first, before their own künye-capacity check) before mutating it, so
     * whichever transaction - this confirmation or a concurrent release/correction of the very same
     * association - acquires the row lock first is fully serialized ahead of the other. If release()
     * wins the race, this method observes the row's now-committed non-ACTIVE status once its own
     * lock is granted and correctly treats that lot as no longer eligible (never using a
     * mid-flight-invalidated quantity); if this method wins, the association is locked for the
     * duration of this transaction and release()/correct() cannot proceed until this confirmation
     * commits, so it always sees this confirmation's binding already recorded. No lock on
     * {@code HksKunye} is taken here since only the pinpoint per-(künye,lot) capacity - never
     * künye-wide capacity - is re-derived at confirmation time.</p>
     *
     * <p>Evaluated while this service already holds the sale row's lock (acquired in
     * {@link #confirm(UUID)} before this method runs), so two concurrent confirmations against sale
     * items of the same sale are also serialized through that.</p>
     */
    private List<HksKunyeAllocationLotBinding> allocatePhysicalBindings(UUID organizationId, HksKunyeAllocation allocation) {
        UUID accountId = allocation.getAccount().getId();
        UUID kunyeId = allocation.getKunye().getId();
        List<SaleItemLotAllocation> physicalAllocations = saleItemLotAllocationRepository
                .findAllBySaleItemIdIn(List.of(allocation.getSaleItem().getId())).stream()
                .sorted(Comparator.comparing(SaleItemLotAllocation::getId))
                .toList();

        // Discover every candidate (künye, lot) association up front (unlocked), then lock them all
        // in a fixed ascending-id order before trusting any of their quantities or statuses - see
        // the locking discussion above.
        //
        // Each discovered candidate is immediately detached from the persistence context after its
        // id is extracted. Without this, the entity stays managed at whatever version this unlocked
        // read observed; if a concurrent release()/correct() then commits a change to that exact row
        // before the locked re-fetch below runs, Hibernate finds the FOR UPDATE query's fresh row
        // conflicting with the still-managed (now stale) instance from this read and throws
        // ObjectOptimisticLockingFailureException ("Query result contains conflicting version of
        // entity already held in persistence context") - a real defect, not a business outcome to
        // paper over: it would fire even when this method should cleanly treat the row as no longer
        // ACTIVE. Detaching here means the later findForUpdate() always loads a fresh, unconflicted
        // managed instance under lock, exactly as if this were the first time this row was ever read
        // in this transaction.
        Map<UUID, UUID> candidateAssociationIdByLotId = new LinkedHashMap<>();
        for (SaleItemLotAllocation physical : physicalAllocations) {
            UUID lotId = physical.getLot().getId();
            if (candidateAssociationIdByLotId.containsKey(lotId)) continue;
            lotAssociationRepository.findByOrganizationIdAndAccountIdAndKunyeIdAndLotIdAndStatus(
                            organizationId, accountId, kunyeId, lotId, HksLotAssociationStatus.ACTIVE)
                    .ifPresent(candidate -> {
                        candidateAssociationIdByLotId.put(lotId, candidate.getId());
                        entityManager.detach(candidate);
                    });
        }
        Map<UUID, HksLotAssociation> lockedAssociationByLotId = new LinkedHashMap<>();
        candidateAssociationIdByLotId.entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .forEach(entry -> lotAssociationRepository.findForUpdate(entry.getValue(), organizationId)
                        .filter(locked -> locked.getStatus() == HksLotAssociationStatus.ACTIVE)
                        .ifPresent(locked -> lockedAssociationByLotId.put(entry.getKey(), locked)));

        BigDecimal remainingNeeded = allocation.getAllocatedQuantity();
        Map<UUID, BigDecimal> consumedThisCallByLotId = new LinkedHashMap<>();
        List<HksKunyeAllocationLotBinding> bindings = new ArrayList<>();
        for (SaleItemLotAllocation physical : physicalAllocations) {
            if (remainingNeeded.signum() <= 0) break;
            UUID lotId = physical.getLot().getId();
            HksLotAssociation association = lockedAssociationByLotId.get(lotId);
            if (association == null) continue;

            BigDecimal alreadyBoundOnRow = bindingRepository.sumBoundQuantityForPhysicalRow(organizationId, physical.getId());
            BigDecimal availableOnRow = physical.getQuantity().subtract(alreadyBoundOnRow);
            if (availableOnRow.signum() <= 0) continue;

            BigDecimal alreadyBoundForKunyeLot = bindingRepository
                    .sumBoundQuantityForKunyeAndLot(organizationId, kunyeId, lotId)
                    .add(consumedThisCallByLotId.getOrDefault(lotId, BigDecimal.ZERO));
            BigDecimal availableForKunyeLot = association.getAssociatedQuantity().subtract(alreadyBoundForKunyeLot);
            if (availableForKunyeLot.signum() <= 0) continue;

            BigDecimal draw = availableOnRow.min(availableForKunyeLot).min(remainingNeeded);
            bindings.add(new HksKunyeAllocationLotBinding(allocation.getOrganization(), allocation.getAccount(),
                    allocation, physical, draw));
            remainingNeeded = remainingNeeded.subtract(draw);
            consumedThisCallByLotId.merge(lotId, draw, BigDecimal::add);
        }
        if (remainingNeeded.signum() > 0) {
            throw new HksInvalidRequestException(
                    "Insufficient unclaimed physical lot quantity, within künye-associated lot evidence limits, "
                            + "is available to confirm this allocation");
        }
        return bindings;
    }

    private void audit(UUID organizationId, UUID branchId, HksKunyeAllocation allocation, AuditAction action) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("saleItemId", allocation.getSaleItem().getId());
        metadata.put("kunyeId", allocation.getKunye().getId());
        metadata.put("allocationStatus", allocation.getStatus());
        if (action == AuditAction.CREATE) {
            metadata.put("quantity", allocation.getAllocatedQuantity());
            metadata.put("unit", allocation.getAllocatedUnit());
        }
        if (allocation.getReleaseReason() != null) metadata.put("releaseReason", allocation.getReleaseReason());
        auditService.record(organizationId, branchId, AuditEntityType.HKS_KUNYE_ALLOCATION, allocation.getId(), action, metadata);
    }

    private static HksKunyeAllocationResponse response(HksKunyeAllocation allocation) {
        return new HksKunyeAllocationResponse(allocation.getId(), allocation.getOrganization().getId(),
                allocation.getAccount().getId(), allocation.getKunye().getId(), allocation.getSaleItem().getId(),
                allocation.getAllocatedQuantity(), allocation.getAllocatedUnit(), allocation.getStatus(),
                allocation.getReviewReason(), allocation.getConfirmedAt(), allocation.getReleasedAt(),
                allocation.getReleasedBy() == null ? null : allocation.getReleasedBy().getId(),
                allocation.getReleaseReason(), allocation.getCreatedBy().getId(),
                allocation.getCreatedAt(), allocation.getUpdatedAt());
    }
}
