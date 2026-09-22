package com.halerp.backend.consignment.api.dto;

import com.halerp.backend.shared.validation.SafeText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReverseConsignmentReceiptRequest(
        @NotBlank @Size(max = 500) @SafeText String reason
) {}
