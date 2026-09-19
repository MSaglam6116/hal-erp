package com.halerp.backend.sale.api.dto;

import com.halerp.backend.shared.validation.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.Set;

public record UpdateSaleRequest(
        @NotNull UUID customerId,
        @NotNull LocalDate saleDate,
        @Size(max = 1000) @SafeText String notes,
        @NotEmpty List<@Valid CreateSaleItemRequest> items,
        Set<UUID> selectedManualCommercialRuleIds
) implements com.halerp.backend.businessnumber.api.ServerNumberedRequest {}
