package com.halerp.backend.hks.api.dto;

import com.halerp.backend.hks.domain.InboundDiscrepancyReason;
import com.halerp.backend.shared.validation.SafeText;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record VerifyInboundShipmentLineRequest(
        @DecimalMin("0") @Digits(integer = 16, fraction = 3) BigDecimal measuredGrossWeight,
        @DecimalMin("0") @Digits(integer = 16, fraction = 3) BigDecimal measuredTareWeight,
        @DecimalMin("0") @Digits(integer = 16, fraction = 3) BigDecimal measuredNetWeight,
        @NotNull @DecimalMin("0") @Digits(integer = 16, fraction = 3) BigDecimal acceptedQuantity,
        @DecimalMin("0") @Digits(integer = 16, fraction = 3) BigDecimal rejectedQuantity,
        InboundDiscrepancyReason discrepancyReason,
        @Size(max = 500) @SafeText String note
) {}
