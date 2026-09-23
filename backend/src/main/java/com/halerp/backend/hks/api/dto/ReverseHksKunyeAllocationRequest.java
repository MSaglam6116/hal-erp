package com.halerp.backend.hks.api.dto;

import jakarta.validation.constraints.NotBlank;

public record ReverseHksKunyeAllocationRequest(@NotBlank String reason) {}
