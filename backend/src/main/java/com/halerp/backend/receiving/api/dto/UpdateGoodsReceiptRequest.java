package com.halerp.backend.receiving.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.Set;

public record UpdateGoodsReceiptRequest(
        @NotNull UUID producerId,
        @NotBlank @Size(max = 100) String receiptNumber,
        @NotNull LocalDate receiptDate,
        @Size(max = 1000) String notes,
        @NotEmpty List<@Valid CreateGoodsReceiptItemRequest> items,
        Set<UUID> selectedManualCommercialRuleIds
) {}
