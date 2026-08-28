package com.halerp.backend.inventory.api.dto; import com.halerp.backend.shared.domain.UnitOfMeasure; import java.math.BigDecimal; import java.util.UUID;
public record StockTransferItemResponse(UUID id,UUID productId,String productCode,String productName,BigDecimal quantity,UnitOfMeasure unit,String notes){}
