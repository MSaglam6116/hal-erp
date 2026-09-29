package com.halerp.backend.settlement.api.dto;

import com.halerp.backend.shared.validation.SafeText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReverseProducerSettlementRequest(@NotBlank @Size(max = 500) @SafeText String reason) {}
