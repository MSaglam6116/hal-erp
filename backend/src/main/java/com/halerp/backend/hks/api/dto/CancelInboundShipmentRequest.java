package com.halerp.backend.hks.api.dto;

import com.halerp.backend.shared.validation.SafeText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelInboundShipmentRequest(@NotBlank @Size(max = 500) @SafeText String reason) {}
