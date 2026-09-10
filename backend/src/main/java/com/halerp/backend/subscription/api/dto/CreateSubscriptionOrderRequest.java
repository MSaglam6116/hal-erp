package com.halerp.backend.subscription.api.dto;

import jakarta.validation.constraints.*;

import java.util.UUID;

public record CreateSubscriptionOrderRequest(
        @NotNull UUID productId,
        @Size(max = 1000) String tenantNote
) {}
