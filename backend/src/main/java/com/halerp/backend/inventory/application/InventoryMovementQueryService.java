package com.halerp.backend.inventory.application;

import com.halerp.backend.inventory.api.dto.InventoryMovementResponse;
import com.halerp.backend.inventory.domain.*;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.product.application.ProductNotFoundException;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.sale.domain.SaleItemLotAllocation;
import com.halerp.backend.sale.persistence.SaleItemLotAllocationRepository;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class InventoryMovementQueryService {
    private static final String GOODS_RECEIPT_ITEM = "GOODS_RECEIPT_ITEM";
    private static final String SALE_ITEM_ALLOCATION = "SALE_ITEM_ALLOCATION";
    private static final String SALE_MOVEMENT_REVERSAL = "SALE_MOVEMENT_REVERSAL";
    private static final String STOCK_ADJUSTMENT_ALLOCATION = "STOCK_ADJUSTMENT_ALLOCATION";
    private static final String STOCK_TRANSFER_ALLOCATION = "STOCK_TRANSFER_ALLOCATION";

    private final InventoryMovementRepository movementRepository;
    private final BranchRepository branchRepository;
    private final ProductRepository productRepository;
    private final LotRepository lotRepository;
    private final SaleItemLotAllocationRepository allocationRepository;
    private final StockAdjustmentAllocationRepository adjustmentAllocationRepository;
    private final StockTransferAllocationRepository transferAllocationRepository;

    public InventoryMovementQueryService(InventoryMovementRepository movementRepository,
                                         BranchRepository branchRepository,
                                         ProductRepository productRepository,
                                         LotRepository lotRepository,
                                         SaleItemLotAllocationRepository allocationRepository,
                                         StockAdjustmentAllocationRepository adjustmentAllocationRepository,
                                         StockTransferAllocationRepository transferAllocationRepository) {
        this.movementRepository = movementRepository;
        this.branchRepository = branchRepository;
        this.productRepository = productRepository;
        this.lotRepository = lotRepository;
        this.allocationRepository = allocationRepository;
        this.adjustmentAllocationRepository = adjustmentAllocationRepository;
        this.transferAllocationRepository = transferAllocationRepository;
    }

    @Transactional(readOnly = true)
    public Page<InventoryMovementResponse> branchHistory(UUID branchId, Instant from, Instant to,
            UUID productId, UUID lotId, InventoryMovementType movementType, String referenceType,
            String search, int page, int size) {
        var branch = branchRepository.findById(branchId).orElseThrow(() -> new BranchNotFoundException(branchId));
        if (productId != null) validateProduct(productId, branch.getCompany().getOrganization().getId());
        if (lotId != null) validateLot(lotId, branchId);
        return search(branchId, productId, lotId, movementType, referenceType, from, to, search, page, size);
    }

    @Transactional(readOnly = true)
    public Page<InventoryMovementResponse> productHistory(UUID productId, UUID branchId, Instant from, Instant to,
            UUID lotId, InventoryMovementType movementType, int page, int size) {
        var branch = branchRepository.findById(branchId).orElseThrow(() -> new BranchNotFoundException(branchId));
        validateProduct(productId, branch.getCompany().getOrganization().getId());
        if (lotId != null) validateLotProduct(lotId, branchId, productId);
        return search(branchId, productId, lotId, movementType, null, from, to, "", page, size);
    }

    @Transactional(readOnly = true)
    public Page<InventoryMovementResponse> lotHistory(UUID lotId, Instant from, Instant to,
            InventoryMovementType movementType, int page, int size) {
        Lot lot = lotRepository.findById(lotId).orElseThrow(() -> new LotNotFoundException(lotId));
        return search(lot.getBranch().getId(), lot.getProduct().getId(), lotId,
                movementType, null, from, to, "", page, size);
    }

    private Page<InventoryMovementResponse> search(UUID branchId, UUID productId, UUID lotId,
            InventoryMovementType movementType, String referenceType, Instant from, Instant to,
            String search, int page, int size) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidInventoryMovementFilterException("Movement start time must not be after end time");
        }
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        String normalizedReference = referenceType == null || referenceType.isBlank()
                ? null : referenceType.trim().toUpperCase(Locale.ROOT);
        Page<InventoryMovement> movements = movementRepository.searchHistory(branchId, productId, lotId,
                movementType, normalizedReference, from, to, search == null ? "" : search.trim(), pageable);
        Map<UUID, Source> sources = new HashMap<>(resolveSaleSources(movements.getContent()));
        sources.putAll(resolveAdjustmentSources(movements.getContent()));
        sources.putAll(resolveTransferSources(movements.getContent()));
        return movements.map(movement -> toResponse(movement, sources.get(movement.getId())));
    }

    private Map<UUID, Source> resolveTransferSources(List<InventoryMovement> movements) {
        Map<UUID, UUID> refs = movements.stream().filter(m -> STOCK_TRANSFER_ALLOCATION.equals(m.getReferenceType()))
                .collect(Collectors.toMap(InventoryMovement::getId, InventoryMovement::getReferenceId));
        if (refs.isEmpty()) return Map.of();
        Map<UUID, StockTransferAllocation> rows = transferAllocationRepository.findAllByIdIn(new HashSet<>(refs.values()))
                .stream().collect(Collectors.toMap(StockTransferAllocation::getId, Function.identity()));
        Map<UUID, Source> result = new HashMap<>(); refs.forEach((movementId, allocationId) -> {
            StockTransferAllocation allocation = rows.get(allocationId);
            if (allocation != null) { StockTransfer transfer = allocation.getItem().getTransfer();
                result.put(movementId, new Source("STOCK_TRANSFER", transfer.getId(), transfer.getTransferNumber())); }
        }); return result;
    }

    private Map<UUID, Source> resolveAdjustmentSources(List<InventoryMovement> movements) {
        Map<UUID, UUID> movementToAllocation = movements.stream()
                .filter(movement -> STOCK_ADJUSTMENT_ALLOCATION.equals(movement.getReferenceType()))
                .collect(Collectors.toMap(InventoryMovement::getId, InventoryMovement::getReferenceId));
        if (movementToAllocation.isEmpty()) return Map.of();
        Map<UUID, StockAdjustmentAllocation> allocations = adjustmentAllocationRepository
                .findAllByIdIn(new HashSet<>(movementToAllocation.values())).stream()
                .collect(Collectors.toMap(StockAdjustmentAllocation::getId, Function.identity()));
        Map<UUID, Source> result = new HashMap<>();
        movementToAllocation.forEach((movementId, allocationId) -> {
            StockAdjustmentAllocation allocation = allocations.get(allocationId);
            if (allocation != null) {
                StockAdjustment adjustment = allocation.getAdjustment();
                result.put(movementId, new Source("STOCK_ADJUSTMENT", adjustment.getId(),
                        adjustment.getBusinessNumber()));
            }
        });
        return result;
    }

    private Map<UUID, Source> resolveSaleSources(List<InventoryMovement> movements) {
        Map<UUID, UUID> movementToAllocation = new HashMap<>();
        for (InventoryMovement movement : movements) {
            if (movement.getMovementType() == InventoryMovementType.SALE
                    && SALE_ITEM_ALLOCATION.equals(movement.getReferenceType())) {
                movementToAllocation.put(movement.getId(), movement.getReferenceId());
            }
        }
        Set<UUID> reversalIds = movements.stream()
                .filter(movement -> movement.getMovementType() == InventoryMovementType.SALE_RETURN
                        && SALE_MOVEMENT_REVERSAL.equals(movement.getReferenceType()))
                .map(InventoryMovement::getReferenceId).collect(Collectors.toSet());
        Map<UUID, InventoryMovement> originals = reversalIds.isEmpty() ? Map.of()
                : movementRepository.findAllByIdIn(reversalIds).stream()
                .collect(Collectors.toMap(InventoryMovement::getId, Function.identity()));
        for (InventoryMovement movement : movements) {
            if (movement.getMovementType() != InventoryMovementType.SALE_RETURN) continue;
            InventoryMovement original = originals.get(movement.getReferenceId());
            if (original != null && original.getMovementType() == InventoryMovementType.SALE
                    && SALE_ITEM_ALLOCATION.equals(original.getReferenceType())) {
                movementToAllocation.put(movement.getId(), original.getReferenceId());
            }
        }
        if (movementToAllocation.isEmpty()) return Map.of();
        Map<UUID, SaleItemLotAllocation> allocations = allocationRepository
                .findAllByIdIn(new HashSet<>(movementToAllocation.values())).stream()
                .collect(Collectors.toMap(SaleItemLotAllocation::getId, Function.identity()));
        Map<UUID, Source> result = new HashMap<>();
        movementToAllocation.forEach((movementId, allocationId) -> {
            SaleItemLotAllocation allocation = allocations.get(allocationId);
            if (allocation != null) {
                var sale = allocation.getSaleItem().getSale();
                result.put(movementId, new Source("SALE", sale.getId(), sale.getSaleNumber()));
            }
        });
        return result;
    }

    private void validateProduct(UUID productId, UUID organizationId) {
        var product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));
        if (!product.getOrganization().getId().equals(organizationId)) {
            throw new InventoryTenantBoundaryException("Product does not belong to the branch organization");
        }
    }

    private void validateLot(UUID lotId, UUID branchId) {
        Lot lot = lotRepository.findById(lotId).orElseThrow(() -> new LotNotFoundException(lotId));
        if (!lot.getBranch().getId().equals(branchId)) {
            throw new InventoryTenantBoundaryException("Lot does not belong to the selected branch");
        }
    }

    private void validateLotProduct(UUID lotId, UUID branchId, UUID productId) {
        Lot lot = lotRepository.findById(lotId).orElseThrow(() -> new LotNotFoundException(lotId));
        if (!lot.getBranch().getId().equals(branchId) || !lot.getProduct().getId().equals(productId)) {
            throw new InventoryTenantBoundaryException("Lot does not belong to the selected branch and product");
        }
    }

    private static InventoryMovementResponse toResponse(InventoryMovement movement, Source resolvedSource) {
        Lot lot = movement.getLot();
        Source source = resolvedSource;
        if (source == null && lot != null
                && (movement.getMovementType() == InventoryMovementType.GOODS_RECEIPT
                || movement.getMovementType() == InventoryMovementType.GOODS_RECEIPT_REVERSAL)) {
            var receipt = lot.getGoodsReceipt();
            source = new Source("GOODS_RECEIPT", receipt.getId(), receipt.getReceiptNumber());
        }
        if (source == null && lot != null
                && (movement.getMovementType() == InventoryMovementType.CONSIGNMENT_RECEIPT
                || movement.getMovementType() == InventoryMovementType.CONSIGNMENT_RECEIPT_REVERSAL)) {
            var receipt = lot.getConsignmentReceipt();
            source = new Source("CONSIGNMENT_RECEIPT", receipt.getId(), receipt.getReceiptNumber());
        }
        if (source == null && lot != null && (movement.getMovementType() == InventoryMovementType.OPENING_INVENTORY
                || movement.getMovementType() == InventoryMovementType.OPENING_INVENTORY_REVERSAL)) {
            var opening = lot.getOpeningInventory();
            if (opening != null) source = new Source("OPENING_INVENTORY", opening.getId(), opening.getAdoptionDate().toString());
        }
        return new InventoryMovementResponse(movement.getId(), movement.getBranch().getId(),
                movement.getBranch().getCode(), movement.getBranch().getName(), movement.getProduct().getId(),
                movement.getProduct().getCode(), movement.getProduct().getName(), lot == null ? null : lot.getId(),
                lot == null ? null : lot.getLotNumber(), movement.getMovementType(), movement.getQuantity(),
                movement.getUnit(), movement.getOccurredAt(), movement.getCreatedAt(), movement.getReferenceType(),
                movement.getReferenceId(), source == null ? null : source.type(),
                source == null ? null : source.id(), source == null ? null : source.number());
    }

    private record Source(String type, UUID id, String number) {}
}
