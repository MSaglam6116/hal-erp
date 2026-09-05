package com.halerp.backend.subscription.api.dto;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record ExtendSubscriptionRequest(@NotNull Instant endsAt) {}
