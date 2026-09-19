package com.halerp.backend.treasury.api.dto;

import com.halerp.backend.shared.validation.*;
import jakarta.validation.constraints.*; import java.math.BigDecimal; import java.time.LocalDate;
public record TreasuryOpeningBalanceRequest(@NotNull @DecimalMin(value="0.00",inclusive=false) BigDecimal amount,@NotNull LocalDate date,@NotBlank @Size(max=500) @SafeText String reason) {}
