package com.halerp.backend.hks.api.dto;

import jakarta.validation.constraints.NotBlank;

public record ReleaseHksKunyeAllocationRequest(@NotBlank String reason) {}
