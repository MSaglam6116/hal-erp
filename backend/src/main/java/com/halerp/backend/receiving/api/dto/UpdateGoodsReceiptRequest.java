package com.halerp.backend.receiving.api.dto;

import com.halerp.backend.shared.validation.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.Set;

public record UpdateGoodsReceiptRequest(
        @NotNull UUID producerId,
        @NotNull LocalDate receiptDate,
        @Size(max = 1000) @SafeText String notes,
        @NotEmpty List<@Valid CreateGoodsReceiptItemRequest> items,
        Set<UUID> selectedManualCommercialRuleIds
) implements com.halerp.backend.businessnumber.api.ServerNumberedRequest {}
