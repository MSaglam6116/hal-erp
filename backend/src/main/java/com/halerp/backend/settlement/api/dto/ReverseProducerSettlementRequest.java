package com.halerp.backend.settlement.api.dto;

import jakarta.validation.constraints.NotBlank;

public record ReverseProducerSettlementRequest(@NotBlank String reason) {}
