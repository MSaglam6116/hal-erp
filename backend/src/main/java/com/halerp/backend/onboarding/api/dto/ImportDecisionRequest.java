package com.halerp.backend.onboarding.api.dto;

import com.halerp.backend.onboarding.domain.ImportDecision;
import jakarta.validation.constraints.NotNull;

public record ImportDecisionRequest(@NotNull ImportDecision decision) {}
