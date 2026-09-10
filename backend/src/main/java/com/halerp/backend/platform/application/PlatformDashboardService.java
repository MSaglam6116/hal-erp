package com.halerp.backend.platform.application;

import com.halerp.backend.audit.api.dto.AuditEventResponse;
import com.halerp.backend.audit.application.AuditQueryService;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.subscription.api.dto.SubscriptionResponse;
import com.halerp.backend.subscription.application.SubscriptionService;
import com.halerp.backend.subscription.domain.SubscriptionOrderStatus;
import com.halerp.backend.subscription.domain.SubscriptionStatus;
import com.halerp.backend.subscription.persistence.OrganizationSubscriptionRepository;
import com.halerp.backend.subscription.persistence.SubscriptionOrderRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
public class PlatformDashboardService {
    private final OrganizationRepository organizations;
    private final OrganizationSubscriptionRepository subscriptions;
    private final AuditQueryService audit;
    private final SubscriptionOrderRepository orders;
    private final CurrentUser currentUser;
    private final Clock clock;
    public PlatformDashboardService(OrganizationRepository organizations, OrganizationSubscriptionRepository subscriptions,
                                    SubscriptionOrderRepository orders, AuditQueryService audit,
                                    CurrentUser currentUser, Clock clock) {
        this.organizations = organizations; this.subscriptions = subscriptions; this.orders = orders;
        this.audit = audit; this.currentUser = currentUser; this.clock = clock;
    }
    @Transactional(readOnly = true)
    public DashboardResponse summary() {
        if (!currentUser.isPlatformAdmin()) throw new AccessDeniedException("Access denied");
        Instant now = clock.instant(), until = now.plus(Duration.ofDays(30));
        return new DashboardResponse(organizations.countByActiveTrue(),
                subscriptions.countForDashboard(SubscriptionStatus.ACTIVE, true, now),
                subscriptions.countExpiring(now, until), subscriptions.countForDashboard(SubscriptionStatus.SUSPENDED, false, now),
                orders.countByStatus(SubscriptionOrderStatus.PAYMENT_REPORTED),
                subscriptions.findExpiring(now, until, PageRequest.of(0, 8)).stream().map(s -> SubscriptionService.response(s, now)).toList(),
                organizations.findTop8ByOrderByCreatedAtDescIdDesc().stream().map(o -> new RecentOrganization(o.getId(), o.getCode(), o.getName(), o.isActive(), o.getCreatedAt())).toList(),
                audit.searchPlatform(null, 0, 8).getContent(), now);
    }
    public record RecentOrganization(UUID id, String code, String name, boolean active, Instant createdAt) {}
    public record DashboardResponse(long activeOrganizations, long activeSubscriptions, long expiringSoon, long suspended,
            long pendingSubscriptionOrders,
            List<SubscriptionResponse> upcomingExpirations, List<RecentOrganization> recentOrganizations,
            List<AuditEventResponse> recentActions, Instant asOf) {}
}
