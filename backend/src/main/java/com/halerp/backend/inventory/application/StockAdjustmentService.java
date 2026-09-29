package com.halerp.backend.inventory.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.inventory.api.dto.*;
import com.halerp.backend.inventory.domain.*;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.onboarding.domain.OpeningInventoryStatus;
import com.halerp.backend.consignment.domain.ConsignmentReceiptStatus;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.product.application.ProductNotFoundException;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.receiving.domain.GoodsReceiptStatus;
import com.halerp.backend.shared.security.*;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class StockAdjustmentService {
    private static final BigDecimal ZERO = new BigDecimal("0.000");
    private static final String REFERENCE = "STOCK_ADJUSTMENT_ALLOCATION";
    private final BranchRepository branchRepository; private final ProductRepository productRepository;
    private final LotRepository lotRepository;
    private final InventoryMovementRepository movementRepository;
    private final StockAdjustmentRepository adjustmentRepository;
    private final StockAdjustmentAllocationRepository allocationRepository;
    private final CurrentUser currentUser; private final AccessControlService accessControl;
    private final AuditService auditService; private final EntityManager entityManager;

    public StockAdjustmentService(BranchRepository branchRepository, ProductRepository productRepository,
            LotRepository lotRepository,
            InventoryMovementRepository movementRepository, StockAdjustmentRepository adjustmentRepository,
            StockAdjustmentAllocationRepository allocationRepository, CurrentUser currentUser,
            AccessControlService accessControl, AuditService auditService, EntityManager entityManager) {
        this.branchRepository = branchRepository; this.productRepository = productRepository;
        this.lotRepository = lotRepository;
        this.movementRepository = movementRepository; this.adjustmentRepository = adjustmentRepository;
        this.allocationRepository = allocationRepository; this.currentUser = currentUser;
        this.accessControl = accessControl; this.auditService = auditService; this.entityManager = entityManager;
    }

    @Transactional
    public StockAdjustmentResponse create(UUID branchId, CreateStockAdjustmentRequest request) {
        Branch branch = branchRepository.findByIdForUpdate(branchId).or(() -> branchRepository.findById(branchId)).orElseThrow(() -> new BranchNotFoundException(branchId));
        Organization organization = branch.getCompany().getOrganization(); Company company = branch.getCompany();
        requireAccess(organization.getId(), branchId); requireActive("Organization", organization.isActive());
        requireActive("Company", company.isActive()); requireActive("Branch", branch.isActive());
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ProductNotFoundException(request.productId()));
        if (!product.getOrganization().getId().equals(organization.getId())) throw new AccessDeniedException("Access denied");
        requireActive("Product", product.isActive());
        if (product.getDefaultUnit() != request.unit()) throw new StockAdjustmentConflictException("Ürün birimi stok düzeltme birimiyle uyuşmuyor.");
        String reason = request.reason().trim(); String notes = trimToNull(request.notes());
        AppUser actor = entityManager.getReference(AppUser.class, currentUser.userId());
        StockAdjustment adjustment = adjustmentRepository.saveAndFlush(new StockAdjustment(organization, company,
                branch, product, request.type(), request.quantity(), request.unit(), reason, notes, actor));
        Instant occurredAt = Instant.now(); List<StockAdjustmentAllocation> allocations;
        if (request.type() == StockAdjustmentType.ADJUSTMENT_IN) {
            Lot lot = lotRepository.saveAndFlush(new Lot(adjustment, null, occurredAt));
            allocations = List.of(allocationRepository.saveAndFlush(
                    new StockAdjustmentAllocation(adjustment, lot, request.quantity())));
        } else {
            allocations = allocateOutgoing(adjustment, branchId, product, request.quantity());
            allocations = allocationRepository.saveAllAndFlush(allocations);
        }
        InventoryMovementType movementType = InventoryMovementType.valueOf(request.type().name());
        List<InventoryMovement> movements = allocations.stream().map(allocation -> new InventoryMovement(
                allocation.getLot(), movementType,
                request.type() == StockAdjustmentType.ADJUSTMENT_IN
                        ? allocation.getQuantity() : allocation.getQuantity().negate(),
                REFERENCE, allocation.getId(), occurredAt)).toList();
        movementRepository.saveAllAndFlush(movements);
        auditService.record(organization.getId(), branchId, AuditEntityType.STOCK_ADJUSTMENT,
                adjustment.getId(), AuditAction.CREATE, Map.of("type", request.type(),
                        "quantity", request.quantity(), "unit", request.unit(), "code", product.getCode()));
        return toResponse(adjustment, allocations);
    }

    @Transactional(readOnly = true)
    public StockAdjustmentResponse findById(UUID id) {
        StockAdjustment adjustment = adjustmentRepository.findById(id)
                .orElseThrow(() -> new StockAdjustmentNotFoundException(id));
        requireAccess(adjustment.getOrganization().getId(), adjustment.getBranch().getId());
        return toResponse(adjustment, allocationRepository.findAllByAdjustmentIdOrderByCreatedAtAscIdAsc(id));
    }

    @Transactional
    public StockAdjustmentResponse reverse(UUID id) {
        StockAdjustment adjustment = adjustmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new StockAdjustmentNotFoundException(id));
        requireAccess(adjustment.getOrganization().getId(), adjustment.getBranch().getId());
        if (adjustment.getStatus() != StockAdjustmentStatus.ACTIVE) {
            throw new StockAdjustmentConflictException("Bu stok düzeltmesi daha önce tersine alınmış.");
        }
        List<StockAdjustmentAllocation> allocations = allocationRepository
                .findAllByAdjustmentIdOrderByCreatedAtAscIdAsc(id);
        validateAllocationTotal(adjustment, allocations);
        Set<UUID> lotIds = allocations.stream().map(allocation -> allocation.getLot().getId())
                .collect(Collectors.toSet());
        List<Lot> lockedLots = lotRepository.findAllByIdForAdjustmentReversal(lotIds);
        if (lockedLots.size() != lotIds.size()) {
            throw new StockAdjustmentConflictException("Stok düzeltmesinin kaynak stok kaydı eksik.");
        }
        Map<UUID, Lot> lotsById = lockedLots.stream().collect(Collectors.toMap(Lot::getId, lot -> lot));
        validateOriginalMovements(adjustment, allocations);
        if (adjustment.getType() == StockAdjustmentType.ADJUSTMENT_IN) {
            validateIncomingReversal(adjustment, allocations, lotsById);
        } else {
            validateRestorationLots(lockedLots);
        }
        InventoryMovementType reversalType = reversalType(adjustment.getType());
        Instant occurredAt = Instant.now();
        List<InventoryMovement> reversals = allocations.stream().map(allocation -> {
            Lot lot = lotsById.get(allocation.getLot().getId());
            BigDecimal quantity = adjustment.getType() == StockAdjustmentType.ADJUSTMENT_IN
                    ? allocation.getQuantity().negate() : allocation.getQuantity();
            return new InventoryMovement(lot, reversalType, quantity, REFERENCE, allocation.getId(), occurredAt);
        }).toList();
        movementRepository.saveAllAndFlush(reversals);
        if (adjustment.getType() == StockAdjustmentType.ADJUSTMENT_IN) {
            lockedLots.getFirst().deactivate();
        }
        adjustment.reverse();
        adjustmentRepository.saveAndFlush(adjustment);
        auditService.record(adjustment.getOrganization().getId(), adjustment.getBranch().getId(),
                AuditEntityType.STOCK_ADJUSTMENT, adjustment.getId(), AuditAction.REVERSE,
                Map.of("type", adjustment.getType(), "quantity", adjustment.getQuantity(),
                        "unit", adjustment.getUnit(), "code", adjustment.getProduct().getCode(),
                        "fromStatus", StockAdjustmentStatus.ACTIVE,
                        "toStatus", StockAdjustmentStatus.REVERSED));
        return toResponse(adjustment, allocations);
    }

    private void validateOriginalMovements(StockAdjustment adjustment,
                                           List<StockAdjustmentAllocation> allocations) {
        InventoryMovementType originalType = InventoryMovementType.valueOf(adjustment.getType().name());
        Set<UUID> allocationIds = allocations.stream().map(StockAdjustmentAllocation::getId)
                .collect(Collectors.toSet());
        List<InventoryMovement> originals = movementRepository
                .findAllByMovementTypeAndReferenceTypeAndReferenceIdIn(originalType, REFERENCE, allocationIds);
        Map<UUID, InventoryMovement> byReference = originals.stream().collect(Collectors.toMap(
                InventoryMovement::getReferenceId, movement -> movement));
        if (originals.size() != allocations.size()) {
            throw new StockAdjustmentConflictException("Stok düzeltmesinin ilk hareket kaydı eksik.");
        }
        for (StockAdjustmentAllocation allocation : allocations) {
            InventoryMovement movement = byReference.get(allocation.getId());
            BigDecimal expected = adjustment.getType() == StockAdjustmentType.ADJUSTMENT_IN
                    ? allocation.getQuantity() : allocation.getQuantity().negate();
            if (movement == null || !movement.getLot().getId().equals(allocation.getLot().getId())
                    || movement.getQuantity().compareTo(expected) != 0) {
                throw new StockAdjustmentConflictException("Stok düzeltmesinin orijinal hareketi allocation ile uyuşmuyor.");
            }
        }
    }

    private void validateIncomingReversal(StockAdjustment adjustment,
                                          List<StockAdjustmentAllocation> allocations,
                                          Map<UUID, Lot> lotsById) {
        if (allocations.size() != 1) {
            throw new StockAdjustmentConflictException("Stok girişinin kaynak kaydı geçersiz.");
        }
        StockAdjustmentAllocation allocation = allocations.getFirst();
        Lot lot = lotsById.get(allocation.getLot().getId());
        if (lot.getOriginType() != LotOriginType.STOCK_ADJUSTMENT || lot.getStockAdjustment() == null
                || !lot.getStockAdjustment().getId().equals(adjustment.getId()) || !lot.isActive()) {
            throw new StockAdjustmentConflictException("Stok girişinin kaynak veya kullanım durumu bilgisi geçersiz.");
        }
        if (movementRepository.countByLotIdIn(Set.of(lot.getId())) != 1L) {
            throw consumedIncomingConflict();
        }
        BigDecimal remaining = movementRepository.summarizeRemainingByLotIds(Set.of(lot.getId())).stream()
                .filter(row -> row.getLotId().equals(lot.getId())).map(LotRemainingProjection::getRemainingQuantity)
                .findFirst().orElse(ZERO);
        if (remaining.compareTo(adjustment.getQuantity()) != 0
                || allocation.getQuantity().compareTo(adjustment.getQuantity()) != 0) {
            throw consumedIncomingConflict();
        }
    }

    private void validateRestorationLots(List<Lot> lots) {
        for (Lot lot : lots) {
            if (!lot.isActive()) {
                throw new StockAdjustmentConflictException("Stok düzeltmesinin etkilendiği lot artık aktif değil.");
            }
            if (lot.getOriginType() == LotOriginType.GOODS_RECEIPT) {
                if (lot.getGoodsReceipt() == null || lot.getGoodsReceipt().getStatus() == GoodsReceiptStatus.REVERSED) {
                    throw new StockAdjustmentConflictException("Tersine alınmış mal kabul lotuna stok geri yüklenemez.");
                }
            } else if (lot.getOriginType() == LotOriginType.CONSIGNMENT_RECEIPT) {
                if (lot.getConsignmentReceipt() == null
                        || lot.getConsignmentReceipt().getStatus() != ConsignmentReceiptStatus.COMPLETED) {
                    throw new StockAdjustmentConflictException("Tersine alınmış emanet giriş lotuna stok geri yüklenemez.");
                }
            } else if (lot.getOriginType() == LotOriginType.OPENING_INVENTORY) {
                if (lot.getOpeningInventory() == null
                        || lot.getOpeningInventory().getStatus() != OpeningInventoryStatus.ACTIVE) {
                    throw new StockAdjustmentConflictException("Tersine alınmış açılış stok lotuna stok geri yüklenemez.");
                }
            } else if (lot.getOriginType() == LotOriginType.STOCK_TRANSFER) {
                if (lot.getStockTransfer() == null
                        || lot.getStockTransfer().getStatus() != StockTransferStatus.COMPLETED) {
                    throw new StockAdjustmentConflictException("Tersine alınmış transfer lotuna stok geri yüklenemez.");
                }
            } else if (lot.getStockAdjustment() == null
                    || lot.getStockAdjustment().getStatus() != StockAdjustmentStatus.ACTIVE) {
                throw new StockAdjustmentConflictException("Tersine alınmış stok girişi lotuna stok geri yüklenemez.");
            }
        }
    }

    private static void validateAllocationTotal(StockAdjustment adjustment,
                                                List<StockAdjustmentAllocation> allocations) {
        BigDecimal total = allocations.stream().map(StockAdjustmentAllocation::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (allocations.isEmpty() || total.compareTo(adjustment.getQuantity()) != 0) {
            throw new StockAdjustmentConflictException("Stok düzeltmesi allocation toplamı orijinal miktarla uyuşmuyor.");
        }
    }

    private static InventoryMovementType reversalType(StockAdjustmentType type) {
        return switch (type) {
            case ADJUSTMENT_IN -> InventoryMovementType.ADJUSTMENT_IN_REVERSAL;
            case ADJUSTMENT_OUT -> InventoryMovementType.ADJUSTMENT_OUT_REVERSAL;
            case WASTE -> InventoryMovementType.WASTE_REVERSAL;
        };
    }

    private static StockAdjustmentConflictException consumedIncomingConflict() {
        return new StockAdjustmentConflictException("Bu stok girişinden daha sonra çıkış yapıldığı için işlem tersine alınamaz. Önce bu stoktan yapılan sonraki işlemleri düzeltin.");
    }

    private List<StockAdjustmentAllocation> allocateOutgoing(StockAdjustment adjustment, UUID branchId,
                                                               Product product, BigDecimal requested) {
        List<Lot> lots = lotRepository.findActiveForAllocation(branchId, product.getId(), adjustment.getUnit());
        Map<UUID, BigDecimal> remaining = movementRepository.summarizeRemainingByLotIds(
                lots.stream().map(Lot::getId).toList()).stream().collect(Collectors.toMap(
                LotRemainingProjection::getLotId, LotRemainingProjection::getRemainingQuantity));
        BigDecimal available = lots.stream().map(lot -> positive(remaining.getOrDefault(lot.getId(), ZERO)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (available.compareTo(requested) < 0) throw new StockAdjustmentConflictException(
                "İşlem için yeterli stok bulunmuyor. Mevcut: " + available.toPlainString()
                        + " " + adjustment.getUnit() + ", istenen: " + requested.toPlainString()
                        + " " + adjustment.getUnit() + ".");
        BigDecimal needed = requested; List<StockAdjustmentAllocation> result = new ArrayList<>();
        for (Lot lot : lots) {
            BigDecimal lotAvailable = positive(remaining.getOrDefault(lot.getId(), ZERO));
            if (lotAvailable.signum() == 0) continue;
            BigDecimal allocated = needed.min(lotAvailable);
            result.add(new StockAdjustmentAllocation(adjustment, lot, allocated)); needed = needed.subtract(allocated);
            if (needed.signum() == 0) break;
        }
        if (needed.signum() != 0) throw new StockAdjustmentConflictException("Stok tahsisi eşzamanlı değişiklik nedeniyle tamamlanamadı.");
        return result;
    }

    private void requireAccess(UUID organizationId, UUID branchId) {
        if (!organizationId.equals(currentUser.organizationId()) || !accessControl.branch(branchId))
            throw new AccessDeniedException("Access denied");
    }
    private static void requireActive(String type, boolean active) {
        if (!active) throw new StockAdjustmentConflictException(type + " is inactive");
    }
    private static BigDecimal positive(BigDecimal value) { return value.signum() > 0 ? value : ZERO; }
    private static String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static StockAdjustmentResponse toResponse(StockAdjustment adjustment,
                                                       List<StockAdjustmentAllocation> allocations) {
        return new StockAdjustmentResponse(adjustment.getId(), adjustment.getBusinessNumber(), adjustment.getBranch().getId(),
                adjustment.getBranch().getCode(), adjustment.getBranch().getName(), adjustment.getProduct().getId(),
                adjustment.getProduct().getCode(), adjustment.getProduct().getName(), adjustment.getType(),
                adjustment.getStatus(),
                adjustment.getQuantity(), adjustment.getUnit(), adjustment.getReason(), adjustment.getNotes(),
                adjustment.getCreatedBy().getId(), adjustment.getCreatedBy().getUsername(), adjustment.getCreatedAt(),
                allocations.stream().map(a -> new StockAdjustmentAllocationResponse(a.getId(), a.getLot().getId(),
                        a.getLot().getLotNumber(), a.getQuantity())).toList());
    }
}
