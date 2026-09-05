package com.halerp.backend.platform.api.dto;

import com.halerp.backend.subscription.api.dto.SubscriptionResponse;

import java.util.UUID;

public record PlatformProvisioningResponse(
        UUID organizationId, UUID companyId, UUID branchId, UUID adminUserId,
        SubscriptionResponse subscription
) {}
