package com.halerp.backend.subscription.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectSubscriptionOrderRequest(@NotBlank @Size(max = 1000) String reason) {}
