package com.halerp.backend.subscription.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateSubscriptionRequest(
        @NotBlank @Size(max = 50) String planCode,
        @NotNull Instant startsAt,
        @NotNull Instant endsAt
) {}
