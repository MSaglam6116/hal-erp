package com.halerp.backend.commercial.api.dto;

import com.halerp.backend.commercial.domain.CommercialTransactionType;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

public record CommercialRulePreviewRequest(
        @NotNull CommercialTransactionType transactionType,
        @NotNull LocalDate transactionDate,
        @NotNull @DecimalMin("0.00") @DecimalMax("99999999999999999.99") @Digits(integer = 17, fraction = 2) BigDecimal baseAmount,
        Set<UUID> selectedManualCommercialRuleIds
) {}
