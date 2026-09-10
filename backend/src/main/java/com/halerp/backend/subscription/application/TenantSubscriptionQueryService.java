package com.halerp.backend.subscription.application;

import com.halerp.backend.platform.application.EffectivePlatformPriceService;
import com.halerp.backend.platform.domain.*;
import com.halerp.backend.platform.persistence.PlatformProductRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.subscription.api.dto.*;
import com.halerp.backend.subscription.persistence.OrganizationSubscriptionRepository;
import com.halerp.backend.user.domain.UserRole;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.*;

@Service
public class TenantSubscriptionQueryService {
    private final OrganizationSubscriptionRepository subscriptions;
    private final PlatformProductRepository products;
    private final EffectivePlatformPriceService effectivePrices;
    private final CurrentUser currentUser;
    private final Clock clock;

    public TenantSubscriptionQueryService(OrganizationSubscriptionRepository subscriptions,
                                          PlatformProductRepository products,
                                          EffectivePlatformPriceService effectivePrices,
                                          CurrentUser currentUser, Clock clock) {
        this.subscriptions = subscriptions;
        this.products = products;
        this.effectivePrices = effectivePrices;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public TenantSubscriptionOverviewResponse overview() {
        requireCommercialVisibility();
        UUID organizationId = currentUser.organizationId();
        SubscriptionResponse current = subscriptions.findByOrganizationId(organizationId)
                .map(value -> SubscriptionService.response(value, clock.instant())).orElse(null);
        List<PlatformProduct> visible = products
                .findAllByStatusAndVisibleTrueAndDeletedAtIsNullOrderBySortOrderAscSkuAsc(PlatformProductStatus.ACTIVE);
        Map<UUID, PlatformProductPrice> prices = effectivePrices.current(
                visible.stream().map(PlatformProduct::getId).toList());
        List<TenantSubscriptionProductResponse> packages = visible.stream()
                .map(product -> response(product, prices.get(product.getId()))).toList();
        return new TenantSubscriptionOverviewResponse(current, packages);
    }

    private void requireCommercialVisibility() {
        if (!currentUser.hasRole(UserRole.ORG_ADMIN) && !currentUser.hasRole(UserRole.MANAGER)) {
            throw new AccessDeniedException("Access denied");
        }
    }

    private static TenantSubscriptionProductResponse response(PlatformProduct product, PlatformProductPrice price) {
        TenantSubscriptionPriceResponse currentPrice = price == null ? null : new TenantSubscriptionPriceResponse(
                price.getId(), price.getNetAmount(), price.getVatRate(), price.grossAmount(), price.getCurrency(),
                price.getValidFrom(), price.getValidUntil());
        return new TenantSubscriptionProductResponse(product.getId(), product.getSku(), product.getName(),
                product.getShortDescription(), product.getLongDescription(), product.getDurationValue(),
                product.getDurationUnit(), currentPrice);
    }
}
