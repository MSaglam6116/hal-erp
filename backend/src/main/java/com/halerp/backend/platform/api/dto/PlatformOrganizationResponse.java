package com.halerp.backend.platform.api.dto;

import com.halerp.backend.subscription.api.dto.SubscriptionResponse;

import java.time.Instant;
import java.util.UUID;

public record PlatformOrganizationResponse(
        UUID id, String code, String name, boolean active, long branchCount, long userCount,
        SubscriptionResponse subscription, Instant createdAt, Instant updatedAt
) {}
