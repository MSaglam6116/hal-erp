package com.halerp.backend.receiving.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.Set;

public record CreateGoodsReceiptRequest(
        @NotNull UUID producerId,
        @NotBlank @Size(max = 100) String receiptNumber,
        @NotNull LocalDate receiptDate,
        @Size(max = 1000) String notes,
        @NotEmpty List<@Valid CreateGoodsReceiptItemRequest> items,
        Set<UUID> selectedManualCommercialRuleIds
) {}
