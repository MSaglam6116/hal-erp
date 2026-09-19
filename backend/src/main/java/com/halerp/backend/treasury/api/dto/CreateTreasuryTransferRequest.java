package com.halerp.backend.treasury.api.dto;

import com.halerp.backend.shared.validation.*; import jakarta.validation.constraints.*; import java.math.BigDecimal; import java.time.LocalDate; import java.util.UUID; public record CreateTreasuryTransferRequest(@NotNull UUID sourceAccountId,@NotNull UUID destinationAccountId,@NotNull@DecimalMin(value="0",inclusive=false)@DecimalMax("1000000000") @Digits(integer=17,fraction=2)BigDecimal amount,@NotNull LocalDate transferDate,@Size(max=500)@SafeText String notes) implements com.halerp.backend.businessnumber.api.ServerNumberedRequest {}
