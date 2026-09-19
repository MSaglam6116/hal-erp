package com.halerp.backend.subscription.api.dto;

import com.halerp.backend.shared.validation.*;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectSubscriptionOrderRequest(@NotBlank @Size(max = 1000) @SafeText String reason) {}
