package com.halerp.backend.settlement.api.dto;

import com.halerp.backend.sale.domain.SaleItemLotAllocation;
import com.halerp.backend.shared.domain.UnitOfMeasure;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.UUID;

/** A physical consignment sale portion not yet claimed by any active settlement line - see HksKunyeAllocation-style eligibility read. */
public record EligibleConsignmentSalePortionResponse(UUID saleItemLotAllocationId, UUID saleId, String saleNumber,
        LocalDate saleDate, UUID productId, String productName, UUID lotId, String lotNumber, UUID producerId,
        BigDecimal quantity, UnitOfMeasure unit, BigDecimal unitPrice, BigDecimal grossProceedsAmount) {
    public static EligibleConsignmentSalePortionResponse from(SaleItemLotAllocation allocation) {
        BigDecimal unitPrice = allocation.getSaleItem().getUnitPrice();
        BigDecimal grossProceeds = allocation.getQuantity().multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
        return new EligibleConsignmentSalePortionResponse(allocation.getId(), allocation.getSaleItem().getSale().getId(),
                allocation.getSaleItem().getSale().getSaleNumber(), allocation.getSaleItem().getSale().getSaleDate(),
                allocation.getSaleItem().getProduct().getId(), allocation.getSaleItem().getProduct().getName(),
                allocation.getLot().getId(), allocation.getLot().getLotNumber(), allocation.getLot().getProducer().getId(),
                allocation.getQuantity(), allocation.getSaleItem().getUnit(), unitPrice, grossProceeds);
    }
}
