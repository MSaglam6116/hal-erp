package com.halerp.backend.inventory.api.dto;

import com.halerp.backend.shared.validation.*; import jakarta.validation.Valid; import jakarta.validation.constraints.*; import java.time.LocalDate; import java.util.*;
public record StockTransferRequest(@NotNull UUID sourceBranchId,@NotNull UUID destinationBranchId,@NotNull LocalDate transferDate,@Size(max=1000) @SafeText String notes,@NotEmpty List<@Valid StockTransferItemRequest> items) implements com.halerp.backend.businessnumber.api.ServerNumberedRequest {}
