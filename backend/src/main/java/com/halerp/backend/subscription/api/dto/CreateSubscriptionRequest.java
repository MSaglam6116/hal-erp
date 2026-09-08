package com.halerp.backend.subscription.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record CreateSubscriptionRequest(
        @NotNull UUID productId,
        @NotNull Instant startsAt
) {}
