package com.halerp.backend.subscription.api.dto;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
public record ChangeSubscriptionProductRequest(@NotNull UUID productId) {}
