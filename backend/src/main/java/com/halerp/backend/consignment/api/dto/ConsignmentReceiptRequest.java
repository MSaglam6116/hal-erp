package com.halerp.backend.consignment.api.dto;

import com.halerp.backend.businessnumber.api.ServerNumberedRequest;
import com.halerp.backend.shared.validation.SafeText;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ConsignmentReceiptRequest(
        @NotNull UUID producerId,
        @NotNull LocalDate receiptDate,
        @Size(max = 1000) @SafeText String notes,
        @NotEmpty List<@Valid ConsignmentReceiptItemRequest> items
) implements ServerNumberedRequest {}
