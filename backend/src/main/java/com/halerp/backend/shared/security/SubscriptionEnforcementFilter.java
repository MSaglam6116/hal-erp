package com.halerp.backend.shared.security;

import com.halerp.backend.subscription.domain.SubscriptionAccessStatus;
import com.halerp.backend.subscription.domain.SubscriptionStatus;
import com.halerp.backend.subscription.persistence.OrganizationSubscriptionRepository;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;

@Component
public class SubscriptionEnforcementFilter extends OncePerRequestFilter {
    private final OrganizationSubscriptionRepository subscriptions;
    private final Clock clock;

    public SubscriptionEnforcementFilter(OrganizationSubscriptionRepository subscriptions, Clock clock) {
        this.subscriptions = subscriptions;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = applicationPath(request);
        if (request.getDispatcherType() == DispatcherType.ERROR || "OPTIONS".equals(request.getMethod())) return true;
        if (!path.startsWith("/api/")) return true;
        if ("POST".equals(request.getMethod())
                && ("/api/auth/login".equals(path) || "/api/platform/auth/login".equals(path))) return true;
        return "/api/auth/me".equals(path) || "/api/auth/change-password".equals(path)
                || "/api/subscription/status".equals(path) || "/api/subscription/overview".equals(path)
                || "/api/subscription/orders".equals(path) || path.startsWith("/api/subscription/orders/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !(authentication.getPrincipal() instanceof AuthenticatedUserPrincipal principal)
                || principal.accountType() == AccountType.PLATFORM) {
            filterChain.doFilter(request, response);
            return;
        }
        Instant now = clock.instant();
        var access = subscriptions.findAccessByOrganizationId(principal.organizationId());
        SubscriptionAccessStatus status = access.map(value -> accessStatus(value.getStatus(), value.getEndsAt(), now))
                .orElse(null);
        if (status == SubscriptionAccessStatus.ACTIVE) {
            filterChain.doFilter(request, response);
            return;
        }
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json;charset=UTF-8");
        String reason = status == null ? "MISSING" : status.name();
        response.getWriter().write("{\"status\":403,\"error\":\"Forbidden\",\"message\":\"Organization subscription is not usable: "
                + reason + "\"}");
    }

    private static String applicationPath(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        return contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)
                ? path.substring(contextPath.length()) : path;
    }

    private static SubscriptionAccessStatus accessStatus(SubscriptionStatus status, Instant endsAt, Instant now) {
        if (status == SubscriptionStatus.CANCELLED) return SubscriptionAccessStatus.CANCELLED;
        if (status == SubscriptionStatus.SUSPENDED) return SubscriptionAccessStatus.SUSPENDED;
        if (endsAt != null && !now.isBefore(endsAt)) return SubscriptionAccessStatus.EXPIRED;
        return SubscriptionAccessStatus.ACTIVE;
    }
}
