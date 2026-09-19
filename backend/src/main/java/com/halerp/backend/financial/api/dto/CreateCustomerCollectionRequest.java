package com.halerp.backend.financial.api.dto;

import com.halerp.backend.shared.validation.*;

import com.halerp.backend.financial.domain.PaymentMethod;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreateCustomerCollectionRequest(
        @NotNull UUID branchId,
        @NotNull UUID treasuryAccountId,
        @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("1000000000") @Digits(integer = 17, fraction = 2) BigDecimal amount,
        @NotNull LocalDate collectionDate,
        @NotNull PaymentMethod paymentMethod,
        @Size(max = 100) @SafeText String referenceNumber,
        @Size(max = 500) @SafeText String notes
) implements com.halerp.backend.businessnumber.api.ServerNumberedRequest {}
