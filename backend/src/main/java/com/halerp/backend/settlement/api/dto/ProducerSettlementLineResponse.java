package com.halerp.backend.settlement.api.dto;

import com.halerp.backend.sale.domain.SaleItemLotAllocation;
import com.halerp.backend.settlement.domain.ProducerSettlementLine;
import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.math.BigDecimal;
import java.util.UUID;

public record ProducerSettlementLineResponse(UUID id, UUID saleItemLotAllocationId, UUID saleId, String saleNumber,
        UUID saleItemId, UUID productId, String productName, UUID lotId, String lotNumber,
        UUID consignmentReceiptId, UUID consignmentReceiptItemId, BigDecimal quantity, UnitOfMeasure unit,
        BigDecimal unitPrice, BigDecimal grossProceedsAmount, boolean active) {
    public static ProducerSettlementLineResponse from(ProducerSettlementLine line) {
        SaleItemLotAllocation allocation = line.getSaleItemLotAllocation();
        return new ProducerSettlementLineResponse(line.getId(), allocation.getId(),
                allocation.getSaleItem().getSale().getId(), allocation.getSaleItem().getSale().getSaleNumber(),
                allocation.getSaleItem().getId(), allocation.getSaleItem().getProduct().getId(),
                allocation.getSaleItem().getProduct().getName(), allocation.getLot().getId(),
                allocation.getLot().getLotNumber(),
                allocation.getLot().getConsignmentReceipt() == null ? null : allocation.getLot().getConsignmentReceipt().getId(),
                allocation.getLot().getConsignmentReceiptItem() == null ? null : allocation.getLot().getConsignmentReceiptItem().getId(),
                line.getQuantity(), allocation.getSaleItem().getUnit(), line.getUnitPrice(), line.getGrossProceedsAmount(),
                line.isActive());
    }
}
