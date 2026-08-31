package com.halerp.backend.onboarding.api.dto;

import com.halerp.backend.onboarding.domain.ImportType;
import java.math.BigDecimal;
import java.util.*;

public record OnboardingReconciliationResponse(Map<ImportType,RowTotals> imports,
        BigDecimal customerOpeningBalanceTotal,BigDecimal producerOpeningBalanceTotal,
        List<InventoryTotals> openingInventory,String treasuryNote){
    public record RowTotals(long imported,long matched,long skipped,long invalid){}
    public record InventoryTotals(String unit,BigDecimal totalQuantity,BigDecimal knownCostQuantity,BigDecimal unknownCostQuantity){}
}
