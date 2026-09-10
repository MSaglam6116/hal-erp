package com.halerp.backend.subscription.api.dto;

import java.util.List;

public record TenantSubscriptionOverviewResponse(
        SubscriptionResponse currentSubscription,
        List<TenantSubscriptionProductResponse> packages
) {}
