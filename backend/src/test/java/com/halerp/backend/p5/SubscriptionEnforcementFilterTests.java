package com.halerp.backend.p5;

import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.shared.security.SubscriptionEnforcementFilter;
import com.halerp.backend.subscription.domain.SubscriptionStatus;
import com.halerp.backend.subscription.persistence.OrganizationSubscriptionRepository;
import com.halerp.backend.user.domain.UserRole;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class SubscriptionEnforcementFilterTests {
    private static final Instant NOW = Instant.parse("2026-03-01T12:00:00Z");
    private final OrganizationSubscriptionRepository subscriptions = mock(OrganizationSubscriptionRepository.class);
    private final SubscriptionEnforcementFilter filter = new SubscriptionEnforcementFilter(
            subscriptions, Clock.fixed(NOW, ZoneOffset.UTC));
    private UUID organizationId;

    @BeforeEach
    void authenticateTenant() {
        organizationId = UUID.randomUUID();
        AuthenticatedUserPrincipal principal = new AuthenticatedUserPrincipal(UUID.randomUUID(), organizationId,
                "ORG-ADMIN", Set.of(UserRole.ORG_ADMIN));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_ORG_ADMIN"))));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void activeSubscriptionAllowsTenantRequest() throws Exception {
        OrganizationSubscriptionRepository.SubscriptionAccessView access =
                access(SubscriptionStatus.ACTIVE, NOW.plusSeconds(1));
        when(subscriptions.findAccessByOrganizationId(organizationId)).thenReturn(Optional.of(access));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request("GET", "/api/dashboard"), response, chain);

        verify(chain).doFilter(any(), eq(response));
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void suspendedExpiredAndCancelledSubscriptionsAreRejected() throws Exception {
        assertBlocked(SubscriptionStatus.SUSPENDED, NOW.plusSeconds(3600), "SUSPENDED");
        assertBlocked(SubscriptionStatus.ACTIVE, NOW, "EXPIRED");
        assertBlocked(SubscriptionStatus.CANCELLED, NOW.plusSeconds(3600), "CANCELLED");
    }

    @Test
    void missingSubscriptionIsRejected() throws Exception {
        when(subscriptions.findAccessByOrganizationId(organizationId)).thenReturn(Optional.empty());
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request("POST", "/api/sales"), response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).isEqualTo("application/json;charset=UTF-8");
        assertThat(response.getContentAsString()).contains("Organization subscription is not usable: MISSING");
        verifyNoInteractions(chain);
    }

    @Test
    void nonRootContextPathStillEnforcesSubscription() throws Exception {
        when(subscriptions.findAccessByOrganizationId(organizationId)).thenReturn(Optional.empty());
        MockHttpServletRequest request = request("GET", "/hal/api/dashboard");
        request.setContextPath("/hal");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        verifyNoInteractions(chain);
    }

    @Test
    void subscriptionRecoveryEndpointsRemainAvailableWhenSubscriptionIsBlocked() throws Exception {
        for (String path : List.of("/api/subscription/status", "/api/subscription/overview",
                "/api/subscription/orders", "/api/subscription/orders/00000000-0000-0000-0000-000000000001")) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilter(request("GET", path), response, chain);

            verify(chain).doFilter(any(), eq(response));
            assertThat(response.getStatus()).isEqualTo(200);
        }
        verifyNoInteractions(subscriptions);
    }

    @Test
    void platformPrincipalBypassesTenantSubscriptionLookup() throws Exception {
        AuthenticatedUserPrincipal principal = AuthenticatedUserPrincipal.platform(UUID.randomUUID(), "PLATFORM");
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request("GET", "/api/platform/organizations"), response, chain);

        verify(chain).doFilter(any(), eq(response));
        verifyNoInteractions(subscriptions);
        assertThat(response.getStatus()).isEqualTo(200);
    }

    private void assertBlocked(SubscriptionStatus configuredStatus, Instant endsAt, String reason) throws Exception {
        reset(subscriptions);
        OrganizationSubscriptionRepository.SubscriptionAccessView access = access(configuredStatus, endsAt);
        when(subscriptions.findAccessByOrganizationId(organizationId)).thenReturn(Optional.of(access));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request("GET", "/api/dashboard"), response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("Organization subscription is not usable: " + reason);
        verifyNoInteractions(chain);
    }

    private static OrganizationSubscriptionRepository.SubscriptionAccessView access(
            SubscriptionStatus status, Instant endsAt) {
        OrganizationSubscriptionRepository.SubscriptionAccessView access =
                mock(OrganizationSubscriptionRepository.SubscriptionAccessView.class);
        when(access.getStatus()).thenReturn(status);
        when(access.getEndsAt()).thenReturn(endsAt);
        return access;
    }

    private static MockHttpServletRequest request(String method, String path) {
        return new MockHttpServletRequest(method, path);
    }
}
