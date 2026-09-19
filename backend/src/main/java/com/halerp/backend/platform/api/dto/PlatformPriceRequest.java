package com.halerp.backend.platform.api.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record PlatformPriceRequest(
        @NotNull @DecimalMin("0") @DecimalMax("1000000000") @Digits(integer = 17, fraction = 2) BigDecimal netAmount,
        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal vatRate,
        @NotBlank @Pattern(regexp = "TRY") String currency,
        @NotNull LocalDate validFrom, LocalDate validUntil) {}
