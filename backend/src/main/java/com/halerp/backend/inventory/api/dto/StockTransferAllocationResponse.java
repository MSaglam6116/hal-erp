package com.halerp.backend.inventory.api.dto; import java.math.BigDecimal; import java.util.UUID;
public record StockTransferAllocationResponse(UUID id,UUID itemId,UUID productId,String productCode,String productName,BigDecimal quantity,UUID sourceLotId,String sourceLotNumber,UUID destinationLotId,String destinationLotNumber){}
