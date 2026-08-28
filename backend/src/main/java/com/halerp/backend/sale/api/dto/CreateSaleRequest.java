package com.halerp.backend.sale.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.Set;

public record CreateSaleRequest(
        @NotNull UUID customerId,
        @NotBlank @Size(max = 100) String saleNumber,
        @NotNull LocalDate saleDate,
        @Size(max = 1000) String notes,
        @NotEmpty List<@Valid CreateSaleItemRequest> items,
        Set<UUID> selectedManualCommercialRuleIds
) {}
