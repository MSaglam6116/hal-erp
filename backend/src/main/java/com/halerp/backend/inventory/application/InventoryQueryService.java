package com.halerp.backend.inventory.application;

import com.halerp.backend.inventory.api.dto.BranchInventoryResponse;
import com.halerp.backend.inventory.api.dto.LotInventoryResponse;
import com.halerp.backend.inventory.api.dto.ProductLotInventoryResponse;
import com.halerp.backend.inventory.domain.Lot;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.product.application.ProductNotFoundException;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class InventoryQueryService {
    private final BranchRepository branchRepository;
    private final LotRepository lotRepository;
    private final InventoryMovementRepository movementRepository;
    private final ProductRepository productRepository;

    public InventoryQueryService(BranchRepository branchRepository, LotRepository lotRepository,
                                 InventoryMovementRepository movementRepository,
                                 ProductRepository productRepository) {
        this.branchRepository = branchRepository;
        this.lotRepository = lotRepository;
        this.movementRepository = movementRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<BranchInventoryResponse> getBranchInventory(UUID branchId) {
        if (!branchRepository.existsById(branchId)) throw new BranchNotFoundException(branchId);
        return movementRepository.summarizeByBranch(branchId).stream()
                .map(row -> new BranchInventoryResponse(row.getProductId(), row.getProductCode(),
                        row.getProductName(), row.getUnit(), row.getTotalQuantity()))
                .toList();
    }

    @Transactional(readOnly = true)
    public LotInventoryResponse getLotInventory(UUID lotId) {
        Lot lot = lotRepository.findById(lotId).orElseThrow(() -> new LotNotFoundException(lotId));
        LotInventoryProjection totals = movementRepository.summarizeByLot(lotId);
        return new LotInventoryResponse(lot.getId(), lot.getLotNumber(), lot.getOrganization().getId(),
                lot.getCompany().getId(), lot.getBranch().getId(),
                lot.getProducer() == null ? null : lot.getProducer().getId(), lot.getProduct().getId(),
                lot.getGoodsReceipt() == null ? null : lot.getGoodsReceipt().getId(),
                lot.getGoodsReceiptItem() == null ? null : lot.getGoodsReceiptItem().getId(),
                lot.getConsignmentReceipt() == null ? null : lot.getConsignmentReceipt().getId(),
                lot.getConsignmentReceiptItem() == null ? null : lot.getConsignmentReceiptItem().getId(),
                lot.getOriginType(), lot.getAcquisitionType(),
                lot.getStockAdjustment() == null ? null : lot.getStockAdjustment().getId(),
                lot.getStockTransfer() == null ? null : lot.getStockTransfer().getId(),
                lot.getSourceLot() == null ? null : lot.getSourceLot().getId(),
                lot.getStockTransfer() == null ? null : lot.getStockTransfer().getTransferNumber(),
                lot.getOpeningInventory() == null ? null : lot.getOpeningInventory().getId(),
                lot.getOpeningUnitCost() != null,
                lot.getStockTransfer() == null ? null : lot.getStockTransfer().getSourceBranch().getCode(),
                lot.getStockTransfer() == null ? null : lot.getStockTransfer().getDestinationBranch().getCode(),
                lot.getSourceLot() == null ? null : lot.getSourceLot().getLotNumber(),
                lot.getUnit(), lot.getReceivedAt(), lot.isActive(), totals.getTotalReceived(),
                totals.getTotalOutgoing(), totals.getRemainingQuantity());
    }

    @Transactional(readOnly = true)
    public List<ProductLotInventoryResponse> getProductLots(UUID branchId, UUID productId,
                                                            UnitOfMeasure unit) {
        var branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new BranchNotFoundException(branchId));
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));
        UUID branchOrganizationId = branch.getCompany().getOrganization().getId();
        if (!product.getOrganization().getId().equals(branchOrganizationId)) {
            throw new InventoryTenantBoundaryException("Product does not belong to the branch organization");
        }
        return movementRepository.summarizePositiveLots(branchId, productId, unit).stream()
                .map(row -> new ProductLotInventoryResponse(
                        row.getLotId(), row.getLotNumber(), row.getProductId(), row.getBranchId(),
                        row.getGoodsReceiptId(), row.getGoodsReceiptItemId(),
                        row.getConsignmentReceiptId(), row.getConsignmentReceiptItemId(),
                        row.getOriginType(), row.getAcquisitionType(),
                        row.getStockAdjustmentId(), row.getStockTransferId(), row.getSourceLotId(),
                        row.getOpeningInventoryId(), row.getOpeningCostKnown(), row.getUnit(),
                        row.getReceivedAt(), row.getActive(), row.getTotalReceived(),
                        row.getTotalOutgoing(), row.getRemainingQuantity()))
                .toList();
    }
}
