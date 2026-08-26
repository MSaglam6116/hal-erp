package com.halerp.backend.inventory.application;

import com.halerp.backend.inventory.api.dto.BranchInventoryResponse;
import com.halerp.backend.inventory.api.dto.LotInventoryResponse;
import com.halerp.backend.inventory.domain.Lot;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.application.BranchNotFoundException;
import com.halerp.backend.organization.persistence.BranchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class InventoryQueryService {
    private final BranchRepository branchRepository;
    private final LotRepository lotRepository;
    private final InventoryMovementRepository movementRepository;

    public InventoryQueryService(BranchRepository branchRepository, LotRepository lotRepository,
                                 InventoryMovementRepository movementRepository) {
        this.branchRepository = branchRepository;
        this.lotRepository = lotRepository;
        this.movementRepository = movementRepository;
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
                lot.getCompany().getId(), lot.getBranch().getId(), lot.getProducer().getId(),
                lot.getProduct().getId(), lot.getGoodsReceipt().getId(), lot.getGoodsReceiptItem().getId(),
                lot.getUnit(), lot.getReceivedAt(), lot.isActive(), totals.getTotalReceived(),
                totals.getTotalOutgoing(), totals.getRemainingQuantity());
    }
}
