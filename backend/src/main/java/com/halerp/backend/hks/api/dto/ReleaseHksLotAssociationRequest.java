package com.halerp.backend.hks.api.dto;

import jakarta.validation.constraints.NotBlank;

public record ReleaseHksLotAssociationRequest(@NotBlank String reason) {}
